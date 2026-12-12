Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Get-ReleaseInventory {
    param([string]$Directory, [string]$Digest)

    $bundle = Join-Path $Directory 'central.zip'
    if ($Digest -notmatch '^[a-f0-9]{64}$' -or (Get-FileHash -LiteralPath $bundle).Hash -ne $Digest) {
        throw 'Bundle SHA-256 differs from the signing record.'
    }
    $archive = [IO.Compression.ZipFile]::OpenRead($bundle)
    try {
        $items = @{}
        foreach ($entry in $archive.Entries) {
            $name = $entry.FullName
            if ($name -cnotmatch '^cz/auderis/para/[a-zA-Z0-9./-]+$' -or $name.Contains('..')) {
                throw "Unexpected bundle path $name"
            }
            if ($name -match '\.(md5|sha1|sha256|sha512)$') { continue }
            $stream = $entry.Open()
            try {
                $items.Add($name, [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($stream)))
            } finally {
                $stream.Dispose()
            }
        }
        if ($items.Count -ne 66 -or $archive.Entries.Count -ne 198) { throw 'Incomplete release bundle.' }
        $manifest = Get-Content -LiteralPath (Join-Path $Directory 'candidate.sha256')
        if ($manifest.Count -ne 34) { throw 'Incomplete candidate manifest.' }
        foreach ($line in $manifest[1..33]) {
            $hash, $path = $line -split '  ', 2
            if ($items[$path] -ne $hash -or !$items.ContainsKey("$path.asc")) {
                throw "Missing or modified payload $path"
            }
        }
        return $items
    } finally {
        $archive.Dispose()
    }
}

function Test-CentralDelivery {
    param([hashtable]$Inventory)
    $client = [Net.Http.HttpClient]::new()
    $client.Timeout = [TimeSpan]::FromSeconds(60)
    try {
        foreach ($path in ($Inventory.Keys | Sort-Object)) {
            $uri = "https://repo.maven.apache.org/maven2/$path"
            $bytes = $client.GetByteArrayAsync($uri).GetAwaiter().GetResult()
            if ([Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($bytes)) -ne $Inventory[$path]) {
                throw "Central digest mismatch for $path"
            }
        }
        Write-Output "Verified $($Inventory.Count) Central payloads and signatures."
    } finally {
        $client.Dispose()
    }
}

function Invoke-PortalRequest {
    param([string]$Route, [string]$Bundle)
    if (!$env:PARA_CENTRAL_TOKEN) { throw 'Supply the base64 Central user token through PARA_CENTRAL_TOKEN.' }
    $request = @{
        Method = 'Post'
        Uri = "https://central.sonatype.com/api/v1/publisher/$Route"
        Headers = @{ Authorization = "Bearer $env:PARA_CENTRAL_TOKEN" }
        MaximumRedirection = 0
        TimeoutSec = 180
    }
    if ($Bundle) { $request.Form = @{ bundle = Get-Item -LiteralPath $Bundle } }
    Invoke-RestMethod @request
}

function Invoke-ParaDeployment {
    param([string]$Action, [string]$Directory, [string]$Digest, [string]$Version, [string]$Commit)

    $deploymentName = "para-$Version-$Commit-$Digest"
    $record = Join-Path $Directory 'deployment.id'
    if ($Action -eq 'upload') {
        if (Test-Path -LiteralPath $record) { throw 'Already uploaded. Check status.' }
        if (!$env:PARA_CENTRAL_TOKEN) { throw 'Missing Central token.' }
        # A dropped connection can hide a successful upload. Never retry it automatically.
        $intent = Join-Path $Directory 'upload.started'
        [IO.File]::Open($intent, [IO.FileMode]::CreateNew).Dispose()
        $route = "upload?name=$deploymentName&publishingType=USER_MANAGED"
        $id = [guid](Invoke-PortalRequest $route (Join-Path $Directory 'central.zip'))
        Set-Content -LiteralPath $record -Value $id.ToString() -NoNewline
        Write-Output "Recorded deployment $id"
    }
    $id = [guid](Get-Content -LiteralPath $record -Raw)
    $published = $false
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        $status = Invoke-PortalRequest "status?id=$id"
        if ($status.deploymentId -ne $id.ToString() -or $status.deploymentName -cne $deploymentName) {
            throw 'Portal deployment identity mismatch.'
        }
        $state = $status.deploymentState
        Write-Output "$id $state"
        if ($state -eq 'FAILED') { throw 'Validation failed. Review the deployment in Central Portal.' }
        if ($Action -eq 'status' -or $state -eq 'PUBLISHED') { return }
        if ($state -eq 'VALIDATED' -and !$published) {
            if ($Action -ne 'publish') { return }
            [IO.File]::Open((Join-Path $Directory 'publish.started'), [IO.FileMode]::CreateNew).Dispose()
            Invoke-PortalRequest "deployment/$id" | Out-Null
            $published = $true
        }
        Start-Sleep -Seconds 10
    }
    throw "Polling limit reached. Resume with status for $id."
}
