# Read-only USB inventory. Does not open endpoints, install drivers, or change USB modes.
# Output intentionally excludes serials, instance paths and user-assigned device names.
[CmdletBinding()]
param([string]$EpsonRoot = 'C:\EpsonRC70')
$ErrorActionPreference = 'Stop'
$infPath = Join-Path $EpsonRoot 'Controller\Drivers\Win10_x64\eprobot1x64.inf'
$infText = Get-Content -LiteralPath $infPath -Raw
$expected = @([regex]::Matches($infText, 'USB\\VID_[0-9A-F]{4}&PID_[0-9A-F]{4}') |
    ForEach-Object { $_.Value.ToUpperInvariant() } | Sort-Object -Unique)
if ($expected.Count -eq 0) { throw 'No USB hardware identity found in installed Epson INF.' }
$devices = @(Get-PnpDevice -PresentOnly | Where-Object {
    $_.InstanceId -match '^USB\\VID_(04B8|04E8)&PID_[0-9A-F]{4}'
})
$inventory = @($devices | ForEach-Object {
    $identity = [regex]::Match($_.InstanceId, '^USB\\VID_[0-9A-F]{4}&PID_[0-9A-F]{4}').Value.ToUpperInvariant()
    $service = Get-PnpDeviceProperty -InstanceId $_.InstanceId -KeyName 'DEVPKEY_Device_Service'
    [ordered]@{
        hardwareIdentity = $identity
        deviceClass = $_.Class
        status = $_.Status
        service = [string]$service.Data
        matchesInstalledEpsonIdentity = $expected -contains $identity
    }
})
$matching = @($inventory | Where-Object { $_.matchesInstalledEpsonIdentity })
[ordered]@{
    observedAtUtc = [DateTime]::UtcNow.ToString('o')
    method = 'Read-only Windows PnP and installed INF inventory; no controller connection attempted'
    epsonInfSha256 = (Get-FileHash -LiteralPath $infPath -Algorithm SHA256).Hash
    expectedHardwareIdentities = $expected
    presentDevices = $inventory
    matchingEpsonIdentityPresent = $matching.Count -gt 0
    nativeUsbControllerVerified = $false
    limitation = 'Matching an ID alone does not establish descriptors, endpoints, transport, negotiation or execution compatibility.'
} | ConvertTo-Json -Depth 6
