param([string]$EpsonRoot='C:\EpsonRC70',[string]$Adb="$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",[string]$Serial)
$ErrorActionPreference='Stop'
& "$PSScriptRoot\Build.ps1" -EpsonRoot $EpsonRoot
$deviceArgs=@()
if($Serial){$deviceArgs=@('-s',$Serial)}
& $Adb @deviceArgs get-state
if($LASTEXITCODE -ne 0){throw 'Conecta una tablet autorizada por USB; usa -Serial si hay varios dispositivos.'}
$token=[Guid]::NewGuid().ToString('N')
$env:EPSON_RC_ROOT=$EpsonRoot
$hostProcess=Start-Process -FilePath "$PSScriptRoot\out\LiveHost.exe" -ArgumentList @('--serve',$token) -WindowStyle Hidden -PassThru -RedirectStandardOutput "$PSScriptRoot\out\host.log" -RedirectStandardError "$PSScriptRoot\out\host-error.log"
try {
    & $Adb @deviceArgs reverse tcp:8765 tcp:8765
    if($LASTEXITCODE -ne 0){throw 'No se pudo establecer el enlace USB.'}
    & $Adb @deviceArgs shell am start -n mx.youteachtk.epsonrasimulator/.RemoteRcActivity --es bridge_token $token
    if($LASTEXITCODE -ne 0){throw 'Instala la version RA con RC+ en vivo.'}
    Write-Host 'RC+ en vivo: esperando API. El programa y la ESP32 se controlan desde RC+.'
    Write-Host 'Pulsa Enter para cerrar este puente y retirar su enlace USB.'
    Read-Host | Out-Null
} finally {
    if(!$hostProcess.HasExited){Stop-Process -Id $hostProcess.Id}
    & $Adb @deviceArgs reverse --remove tcp:8765
}
