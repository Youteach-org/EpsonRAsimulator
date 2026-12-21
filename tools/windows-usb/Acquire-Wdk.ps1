# Extracts official build dependencies into ignored workspace storage only.
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$destination = Join-Path $repo '.work\wdk'
New-Item -ItemType Directory -Force $destination | Out-Null
$package = Join-Path $destination 'wdk.nupkg'
$expected = 'C393D03DFB640B5C92F546B32F6770EF68CD3AAF691956E7D66D8E2C28A1B55E'
if (!(Test-Path -LiteralPath $package)) {
    Invoke-WebRequest 'https://api.nuget.org/v3-flatcontainer/microsoft.windows.wdk.x64/10.0.26100.6584/microsoft.windows.wdk.x64.10.0.26100.6584.nupkg' -OutFile $package
}
if ((Get-FileHash -LiteralPath $package -Algorithm SHA256).Hash -ne $expected) {
    throw 'WDK package does not match the pinned package hash. No extraction performed.'
}
Expand-Archive -LiteralPath $package -DestinationPath (Join-Path $destination 'package') -Force
Write-Output 'WDK 10.0.26100.6584 extracted locally. No driver installed or security setting changed.'
