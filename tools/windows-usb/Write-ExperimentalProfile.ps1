[CmdletBinding()]
param([string]$OutputDirectory = '')
$ErrorActionPreference = 'Stop'
if (!$OutputDirectory) { $OutputDirectory = Join-Path $PSScriptRoot '..\..\.work\windows-usb-build' }
New-Item -ItemType Directory -Force $OutputDirectory | Out-Null
$OutputDirectory = (Resolve-Path $OutputDirectory).Path
# Cached PnP identity and installed-driver behavior inform this LAB profile.
# Endpoint addresses, high speed and packet size are choices, not hardware captures.
[byte[]]$profile = @(
    18,1,0,2,255,255,255,64,184,4,38,5,0,1,0,0,0,1,
    9,2,32,0,1,1,0,128,50,
    9,4,0,0,2,255,255,255,0,
    7,5,2,2,0,2,0, 7,5,129,2,0,2,0
)
$path = Join-Path $OutputDirectory 'epson-experimental-profile.bin'
[IO.File]::WriteAllBytes($path,$profile)
[ordered]@{
    status = 'experimental; not captured from hardware; enumeration unverified'
    cachedPnpFacts = @{ vid='04B8'; pid='0526'; bcdDevice='0100'; class='FF/FF/FF' }
    driverEvidence = 'First interface; first bulk IN and OUT; optional strings may be zero'
    laboratoryChoices = @{ usb='2.0 high speed'; in='81'; out='02'; maxPacket=512; powerMilliamp=100; strings=0 }
    sha256 = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
} | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'epson-experimental-profile.json') -Encoding utf8
Write-Output $path
