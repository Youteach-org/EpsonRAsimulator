[CmdletBinding()]
param([Parameter(Mandatory=$true)][string]$PackageDirectory)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath $PackageDirectory).Path
$drivers = Join-Path $root '{tmp}'
$devnode = Join-Path $root '{app}\devnode.exe'
$identity = [Security.Principal.WindowsIdentity]::GetCurrent()
if (!(New-Object Security.Principal.WindowsPrincipal($identity)).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw 'Run this reviewed script through the normal Windows administrator prompt.'
}
$sign = 'C:\Program Files (x86)\Windows Kits\10\bin\10.0.26100.0\x64\signtool.exe'
foreach ($name in @('usbip2_ude','usbip2_filter')) {
    $sys = Join-Path $drivers "$name.sys"
    $cat = Join-Path $drivers "$name.cat"
    $signature = Get-AuthenticodeSignature -LiteralPath $sys
    if ($signature.Status -ne 'Valid' -or $signature.SignerCertificate.Subject -notmatch '^CN=Microsoft Windows Hardware Compatibility Publisher,') {
        throw "Microsoft hardware signature required: $name"
    }
    & $sign verify /kp /c $cat $sys
    if ($LASTEXITCODE) { throw "Kernel signing policy verification failed: $name" }
    & $sign verify /kp /c $cat (Join-Path $drivers "$name.inf")
    if ($LASTEXITCODE) { throw "Catalog does not validate INF: $name" }
}
if ((Get-AuthenticodeSignature -LiteralPath $devnode).Status -ne 'Valid') { throw 'Signed devnode utility required' }
$log = Join-Path (Split-Path $root) 'install-result.txt'
Start-Transcript -LiteralPath $log -Force
try {
    & pnputil.exe /add-driver (Join-Path $drivers 'usbip2_filter.inf') /install
    if ($LASTEXITCODE -notin @(0,3010)) { throw "Filter installation failed: $LASTEXITCODE" }
    & $devnode install (Join-Path $drivers 'usbip2_ude.inf') 'ROOT\USBIP_WIN2\UDE'
    if ($LASTEXITCODE -notin @(0,3010)) { throw "Virtual host installation failed: $LASTEXITCODE" }
    Write-Output 'Driver installation commands completed. Verify PnP before attaching the simulator.'
} finally { Stop-Transcript }
