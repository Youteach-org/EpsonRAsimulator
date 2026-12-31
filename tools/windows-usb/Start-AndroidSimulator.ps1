param(
    [Parameter(Mandatory=$true)][string]$Adb,
    [Parameter(Mandatory=$true)][string]$Serial
)
$ErrorActionPreference='Stop'
# Launch explicitly: Android Monkey's cleanup resets rotation and releases its lock.
# Do not change any user orientation settings here.
# Reuse the current activity so reopening an active lab does not create a new scene.
& $Adb -s $Serial shell am start --activity-single-top -n mx.youteachtk.epsonrasimulator/.MainActivity
if($LASTEXITCODE -ne 0){throw 'Could not launch Epson RA Simulator'}
