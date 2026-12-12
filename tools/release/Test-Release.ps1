#requires -Version 7.4
param([Parameter(Mandatory)][string]$Candidate)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/Portal.ps1"

# Override only transport. No request in this process can reach the publisher.
function Invoke-PortalRequest {
    param([string]$Route, [string]$Bundle)
    if ($Route -ceq "upload?name=$script:expectedName&publishingType=USER_MANAGED") {
        if (!(Test-Path -LiteralPath $Bundle)) { throw 'Missing staged file.' }
        return $script:deployment
    }
    if ($Route -ceq "status?id=$script:deployment") {
        return @{
            deploymentId = $script:deployment.ToString()
            deploymentName = $script:expectedName
            deploymentState = $script:state
        }
    }
    if ($Route -ceq "deployment/$script:deployment") {
        $script:state = 'PUBLISHED'
        return
    }
    throw "Unexpected Portal route $Route"
}

function Assert-Rejection {
    param([scriptblock]$Operation, [string]$Expected)
    try { & $Operation } catch {
        if ($_.Exception.Message.Contains($Expected)) { return }
        throw
    }
    throw "Expected rejection containing $Expected"
}

$area = [IO.Directory]::CreateTempSubdirectory('para-release-').FullName
$previousHome = $env:GNUPGHOME
$previousToken = $env:PARA_CENTRAL_TOKEN
try {
    $env:PARA_CENTRAL_TOKEN = 'offline'
    $env:GNUPGHOME = (New-Item -ItemType Directory -Path "$area/gpg").FullName
    $prepared = Join-Path $area 'prepared'
    $hash = (Get-FileHash -LiteralPath $Candidate).Hash
    $archive = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Candidate).ProviderPath)
    try {
        $reader = [IO.StreamReader]::new($archive.GetEntry('candidate.sha256').Open())
        try { $identity = $reader.ReadLine() } finally { $reader.Dispose() }
    } finally { $archive.Dispose() }
    if ($identity -cnotmatch '^Para ([0-9]+\.[0-9]+\.[0-9]+) local$') {
        throw 'Rehearse with a local candidate only.'
    }
    $version = $Matches[1]
    $diagnostic = java "$PSScriptRoot/Candidate.java" prepare $prepared $version local $Candidate 2>&1
    if ($LASTEXITCODE -ne 2 -or "$diagnostic" -notlike '*<candidate-sha256> <fingerprint>*' -or (Test-Path $prepared)) {
        throw 'Incomplete signing arguments must print usage before creating the output directory.'
    }
    gpg --no-options --batch --pinentry-mode loopback --passphrase '' --quick-generate-key 'Para test <test@example.invalid>' ed25519 sign 1d
    if ($LASTEXITCODE) { throw 'Disposable key generation failed.' }
    $keys = gpg --no-options --batch --with-colons --list-secret-keys
    $fingerprint = (($keys | Where-Object { $_ -like 'fpr:*' } | Select-Object -First 1) -split ':')[9]
    java "$PSScriptRoot/Candidate.java" prepare $prepared $version local $Candidate $hash $fingerprint
    if ($LASTEXITCODE) { throw 'Signing failed.' }
    $digest = Get-Content "$prepared/bundle.sha256" -Raw
    & "$PSScriptRoot/Release.ps1" check $prepared $digest
    Assert-Rejection { Get-ReleaseInventory $prepared ('0' * 64) } 'differs from the signing record'
    Assert-Rejection { & "$PSScriptRoot/Release.ps1" upload $prepared $digest } 'commit-bound'

    $deployment = [guid]::NewGuid()
    $expectedName = "para-$version-local-$digest"
    $state = 'VALIDATED'
    Invoke-ParaDeployment upload $prepared $digest $version local
    Assert-Rejection { Invoke-ParaDeployment upload $prepared $digest $version local } 'Already uploaded'
    Assert-Rejection { Invoke-ParaDeployment publish $prepared $digest $version wrong } 'identity mismatch'
    $state = 'FAILED'
    Assert-Rejection { Invoke-ParaDeployment publish $prepared $digest $version local } 'Validation failed'
    $state = 'VALIDATED'
    Invoke-ParaDeployment publish $prepared $digest $version local
    if ($state -ne 'PUBLISHED') { throw 'Promotion was skipped.' }
    Write-Output 'Offline rehearsal passed.'
} finally {
    if ($env:GNUPGHOME -eq (Join-Path $area 'gpg')) {
        gpgconf --homedir $env:GNUPGHOME --kill gpg-agent
    }
    $env:GNUPGHOME = $previousHome
    $env:PARA_CENTRAL_TOKEN = $previousToken
    $tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
    if ([IO.Path]::GetDirectoryName($area) -eq [IO.Path]::TrimEndingDirectorySeparator($tempRoot) -and
            [IO.Path]::GetFileName($area).StartsWith('para-release-')) {
        Remove-Item -LiteralPath $area -Recurse -Force
    }
}
