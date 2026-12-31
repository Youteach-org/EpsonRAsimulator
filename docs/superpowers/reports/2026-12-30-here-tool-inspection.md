# Here and tool-frame inspection — 2026-12-30

Here captures the current active TCP and point posture at execution time through
the simulation coordinator. Captures reserve the robot coordinator even without
motion, preventing an unrelated task from racing the observation. Here returns
base-frame coordinates (Local0); /n remains a relabel, not @local conversion.
Principal winding is supported; unsupported winding/ambiguous singular captures
reject explicitly. The native measured zero-joint posture captures native flags.

TLX/TLY/TLZ translate in the point axes; TLU/TLV/TLW rotate about local Z/Y/X.
Each operation postmultiplies in source order, retaining source metadata. Native
numeric reference tests verify orientation, order, Local preservation and active
TCP composition. See here-tool-reference report for measurements.

XY now defaults to native R/A/NF/J4F0/J6F0 in both static and runtime paths.
Tests verify a prior opposite wrist does not override those defaults. Examples
with intentionally Flip trajectories now declare /R/A/F explicitly.

Original user programs are untouched; the owned RAUsbLab is the only RC+ project
used for acceptance. The physical acceptance below is separate from unit tests.

The final-action single-step capture case was reproduced with a failing test:
Here left the task HALTED and retained its motion owner. The coordinator now
marks a completed final capture FINISHED and releases ownership. The regression
test checks both status and ownership. This correction does not bypass motion,
collision, configuration or execution-budget checks.

## Final software validation

Full regression/APK: BUILD SUCCESSFUL, 1117 tests:1116 passed,1 skipped,
0 failures/errors. Includes native defaults, execution-time TCP capture, Local
metadata, numeric native tool-rotation observations, guarded tool inspection,
and final-action single-step ownership release.
APK SHA256: 53023FB2770A222001EC1EBDDAFBC998C98DEBF6C7AFB55878D72D1222414C55.

## Physical RC+ USB / Android acceptance

The earlier offline/unauthorized installation block was recovered with the
usual native-backend ADB daemon and user permission. Fast push transferred
56,624,559 bytes in 0.945 s (57.1 MB/s); `pm install` returned Success. No uninstall
or data wipe was performed. The installed APK hash is the one recorded above.

On December 30 (UTC-6), the actual RC+ GUI compiled the owned RAUsbLab project
over USB at 20:31:53 without errors. Main ran from 20:32:27 to 20:32:42.
The task sets Tool1, goes to a six-joint posture, captures P0=Here, moves 12 mm
along TLZ, traverses a 10 by 8 mm TLX/TLY rectangle, rotates +8/-8 degrees about
TLU and returns with Move P0. This is execution in the tablet's runtime, not
Windows-only protocol emulation or the local Demo button.

Android joint samples (degrees, displayed precision):

| Local time | J1 | J2 | J3 | J4 | J5 | J6 |
| --- | --- | --- | --- | --- | --- | --- |
| Before | 0.0 | 0.0 | 0.0 | 0.0 | 0.0 | 0.0 |
| 20:32:33 | 12.4 | -12.4 | 21.6 | 13.2 | -16.9 | -10.4 |
| 20:32:37 | 19.8 | -23.1 | 38.8 | 18.5 | -25.5 | -12.7 |
| 20:32:41 | 19.8 | -22.9 | 38.3 | 19.0 | -25.6 | -16.8 |
| After | 20.0 | -20.0 | 35.0 | 20.0 | -25.0 | -15.0 |

RC+ reported no active tasks, and its native byte-output monitor read port9=56,
the final statement of UsbToolFrameInspection. No new exporter EOF occurred
during this run after the successful import at 20:29:42. Earlier EOFs were
before the Android listener was started. This does not certify permanent USB
stability. TLV/TLW have native numerical and software coverage, not motion
acceptance in this particular hardware task.

## Rotation-preserving launch

The app manifest does not force portrait or landscape. The previous automation
used Monkey to open the app. [AOSP Monkey cleanup](https://android.googlesource.com/platform/development/+/refs/heads/main/cmds/monkey/src/com/android/commands/monkey/Monkey.java#742)
injects a reset to ROTATION_0 and releases the rotation lock. Do not use Monkey
for launching this app. The user's requested landscape lock was restored;
accelerometer_rotation=0 and user_rotation=1 remained unchanged through the
hardware task and explicit activity launch.

The initial replacement using plain `am start -n` preserved rotation but created
a new MainActivity at the app home screen, losing the transient scene and
closing its server after the successful first run. That was an automation
launch issue, not a spontaneous USB failure. The launcher now passes
`--activity-single-top`, which [reuses the top activity](https://developer.android.com/reference/android/content/Intent#FLAG_ACTIVITY_SINGLE_TOP).
The device confirmed delivery to the current instance and retained Visual Lab.
No app rebuild or manifest orientation override was necessary.

After restoring the server, RC+ compiled again at 20:36:13 and ran main from
20:36:59 to 20:37:14. Android again returned to (20,-20,35,20,-25,-15), and the
native monitor again read port9=56. The corrected launcher was then invoked on
that nonzero final pose: all six displayed joints, the RC+ SIM indicator and
rotation settings 0/1 remained unchanged. RC+ kept its USB session and continued
reading output56. No new exporter EOF followed the 20:35:40 import through this
final check. No task is left running.

Raw XML samples, screenshots and transport logs stay in ignored `.work`.
Remaining limits: principal winding only, conservative singular-motion rejection,
no @local conversion, extra axes or full SPEL parity.
