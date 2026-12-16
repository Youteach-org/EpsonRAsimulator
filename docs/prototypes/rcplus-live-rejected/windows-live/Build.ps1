param([string]$EpsonRoot='C:\EpsonRC70',[string]$OutputDirectory="$PSScriptRoot\out")
$ErrorActionPreference='Stop'
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
$compiler=Join-Path $env:WINDIR 'Microsoft.NET\Framework\v4.0.30319\csc.exe'
$source=Join-Path $PSScriptRoot 'LiveHost.cs'
$assembly=Join-Path $EpsonRoot 'exe\RCAPINet.dll'
$exe=Join-Path $OutputDirectory 'LiveHost.exe'
& $compiler /nologo /platform:x86 "/r:$assembly" "/out:$exe" $source
if($LASTEXITCODE -ne 0){throw 'Live host compilation failed'}
& $exe --self-test
if($LASTEXITCODE -ne 0){throw 'Live host self-test failed'}
