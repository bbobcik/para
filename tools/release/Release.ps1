#requires -Version 7.4
param(
    [Parameter(Mandatory)][ValidateSet('check', 'upload', 'status', 'publish', 'verify')][string]$Action,
    [Parameter(Mandatory)][string]$Directory,
    [Parameter(Mandatory)][string]$Digest
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/Portal.ps1"

$directory = (Resolve-Path -LiteralPath $Directory).ProviderPath
$inventory = Get-ReleaseInventory $directory $Digest
if ($Action -eq 'check') {
    Write-Output "Validated bundle structure and $($inventory.Count) delivery files."
    return
}
if ($Action -eq 'verify') {
    Test-CentralDelivery $inventory
    return
}
$identity = Get-Content -LiteralPath (Join-Path $directory 'candidate.sha256') -First 1
if ($identity -cnotmatch '^Para ([0-9]+\.[0-9]+\.[0-9]+) ([0-9a-f]{40})$') {
    throw 'Only a commit-bound release candidate can be deployed.'
}
$version = $Matches[1]
$commit = $Matches[2]
$root = (Resolve-Path "$PSScriptRoot/../..").ProviderPath
if ($Action -in 'upload', 'publish') {
    foreach ($name in 'GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE','GIT_OBJECT_DIRECTORY','GIT_ALTERNATE_OBJECT_DIRECTORIES','GIT_COMMON_DIR') {
        if (Test-Path "Env:$name") { throw "Unset $name before releasing." }
    }
    $PSNativeCommandUseErrorActionPreference = $true
    if ((git -C $root rev-parse HEAD) -cne $commit -or (git -C $root status --porcelain)) {
        throw 'Use the clean release commit.'
    }
    if ((Get-Content -LiteralPath "$root/gradle.properties") -cnotcontains "version=$version") {
        throw 'The committed version differs from the candidate.'
    }
    $tag = "refs/tags/v$version"
    $remote = @(git -C $root ls-remote https://github.com/bbobcik/para.git refs/heads/main $tag "$tag^{}")
    if ($Action -eq 'upload' -and ($remote.Count -ne 1 -or $remote[0] -cne "$commit`trefs/heads/main")) {
        throw 'Expected an untagged release at the head of main.'
    }
    if ($Action -eq 'publish' -and $remote -cnotcontains "$commit`t$tag^{}") {
        throw 'The remote annotated release tag must point to the candidate commit.'
    }
}
Invoke-ParaDeployment $Action $directory $Digest.ToLowerInvariant() $version $commit
