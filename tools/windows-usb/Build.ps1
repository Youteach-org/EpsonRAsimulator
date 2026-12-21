[CmdletBinding()]
param([switch]$TestsOnly,
    [string]$WdkRoot = '',
    [string]$SdkRoot = 'C:\Program Files (x86)\Windows Kits\10',
    [string]$SdkVersion = '10.0.26100.0')
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (!$WdkRoot) { $WdkRoot = Join-Path $repo '.work\wdk\package\c' }
$vswhere = 'C:\Program Files (x86)\Microsoft Visual Studio\Installer\vswhere.exe'
$vs = & $vswhere -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
if (!$vs) { throw 'C++ Build Tools are required.' }
$vc = (Get-ChildItem (Join-Path $vs 'VC\Tools\MSVC') -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName
$cl = Join-Path $vc 'bin\Hostx64\x64\cl.exe'
$link = Join-Path $vc 'bin\Hostx64\x64\link.exe'
$out = Join-Path $repo '.work\windows-usb-build'
New-Item -ItemType Directory -Force $out | Out-Null
$savedInclude = $env:INCLUDE; $savedLib = $env:LIB
try {
    $env:INCLUDE = "$vc\include;$SdkRoot\Include\$SdkVersion\ucrt;$SdkRoot\Include\$SdkVersion\shared;$SdkRoot\Include\$SdkVersion\um"
    $env:LIB = "$vc\lib\x64;$SdkRoot\Lib\$SdkVersion\ucrt\x64;$SdkRoot\Lib\$SdkVersion\um\x64"
    & $cl /nologo /W4 /WX /TC (Join-Path $PSScriptRoot 'tests\core_test.c') "/Fe$out\core_test.exe" "/Fo$out\core_test.obj"
    if ($LASTEXITCODE) { throw 'Shared core test compilation failed.' }
    & "$out\core_test.exe"
    if ($LASTEXITCODE) { throw 'Shared core tests failed.' }
    $profile = & (Join-Path $PSScriptRoot 'Write-ExperimentalProfile.ps1') -OutputDirectory $out
    & "$out\core_test.exe" $profile
    if ($LASTEXITCODE) { throw 'Experimental descriptor profile validation failed.' }
    $csc = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe'
    & $csc /nologo /warnaserror+ "/out:$out\BrokerTests.exe" (Join-Path $PSScriptRoot 'broker\Relay.cs') (Join-Path $PSScriptRoot 'tests\BrokerTests.cs')
    if ($LASTEXITCODE) { throw 'Broker test compilation failed.' }
    & "$out\BrokerTests.exe"
    if ($LASTEXITCODE) { throw 'Broker tests failed.' }
    & $csc /nologo /warnaserror+ "/out:$out\RobtTests.exe" (Join-Path $PSScriptRoot 'broker\Relay.cs') (Join-Path $PSScriptRoot 'broker\RobtBridge.cs') (Join-Path $PSScriptRoot 'tests\RobtTests.cs')
    if ($LASTEXITCODE) { throw 'USB envelope test compilation failed.' }
    & "$out\RobtTests.exe"
    if ($LASTEXITCODE) { throw 'USB envelope tests failed.' }
    & $csc /nologo /warnaserror+ "/out:$out\RASimUsbBroker.exe" (Join-Path $PSScriptRoot 'broker\Relay.cs') (Join-Path $PSScriptRoot 'broker\RobtBridge.cs') (Join-Path $PSScriptRoot 'broker\Program.cs')
    if ($LASTEXITCODE) { throw 'Broker compilation failed.' }
    if ($TestsOnly) { return }
    $env:INCLUDE = "$WdkRoot\Include\$SdkVersion\km;$WdkRoot\Include\wdf\kmdf\1.15;$WdkRoot\Include\$SdkVersion\km\ude\1.0;$env:INCLUDE"
    $env:LIB = "$WdkRoot\Lib\$SdkVersion\km\x64;$WdkRoot\Lib\wdf\kmdf\x64\1.15;$WdkRoot\Lib\$SdkVersion\km\x64\ude\1.0;$env:LIB"
    & $cl /nologo /c /O2 /W4 /WX /kernel /GS /D_AMD64_ /DAMD64 /D_WIN64 /D_WIN32_WINNT=0x0A00 /DNTDDI_VERSION=0x0A000000 /DKMDF_VERSION_MAJOR=1 /DKMDF_VERSION_MINOR=15 /DPOOL_NX_OPTIN=1 "/Fo$out\adapter.obj" (Join-Path $PSScriptRoot 'driver\adapter.c')
    if ($LASTEXITCODE) { throw 'Kernel compilation failed.' }
    & $link /nologo /driver /subsystem:native /entry:FxDriverEntry /nodefaultlib /machine:x64 /dynamicbase /nxcompat "/out:$out\RASimUde.sys" "$out\adapter.obj" ntoskrnl.lib hal.lib BufferOverflowK.lib wdfldr.lib wdfdriverentry.lib udecxstub.lib
    if ($LASTEXITCODE) { throw 'Kernel link failed.' }
    $inf = Join-Path $PSScriptRoot 'driver\RASimUde.inf'
    & "$WdkRoot\tools\$SdkVersion\x64\infverif.exe" /w $inf
    if ($LASTEXITCODE) { throw 'INF validation failed.' }
    Copy-Item -LiteralPath $inf -Destination $out
    Write-Output "Unsigned development driver built: $out\RASimUde.sys (not installed or runtime-verified)"
} finally { $env:INCLUDE = $savedInclude; $env:LIB = $savedLib }
