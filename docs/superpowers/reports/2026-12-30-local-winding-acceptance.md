# Local conversion and winding acceptance — 2026-12-30

## Implemented behavior

The existing Kotlin point evaluator now executes ordered Local, coordinate and
configuration modifiers on each point term. @n transforms coordinates between
defined frames; /n relabels. Arithmetic retains the left point's metadata and
applies trailing modifiers to the right term, matching the isolated native
measurements. Here captures the current Tool TCP and both winding flags at the
coordinator boundary. No asynchronous pose guess or compile-time capture is used.

Source /J4F and /J6F and imported .pts accept native metadata 0..127. Analytic IK
selects a matching equivalent within the unchanged C4 limits. High stored flags
do not authorize unreachable motion. Linear paths continue to reject winding or
posture changes; Go selects a requested configuration before a linear segment.

## Regression evidence

Initial focused tests reproduced five nonzero-winding failures, then passed
after the implementation. Six Local conversion and two source-winding tests
failed before parser/evaluator changes; those cases then passed. Additional
tests cover undefined source/destination frames without overwriting a point,
native tilted-frame numeric results, source-order precedence and the new guarded
UsbTiltedFixtureInspection task.

A 96-case exact-boundary sweep exposed 26 IK reconstruction failures, including
wrong 360-degree equivalents caused by atan2 roundoff and missed -360 solutions.
Candidate reconstruction now canonicalizes values within 1e-10 degrees of an
exact winding boundary or physical joint limit, before strict limit and flag
checks. Raw Here/capture classification remains exact, and the existing forward
kinematics agreement check remains active. All 96 cases passed in the corrected
focused run, as did neighboring angles 1e-6 degrees away and an out-of-limit
J4 request. Focused C4 validation: 13 tests passed.

The task uses two differently tilted Local frames, captures Here@1/Here@2,
changes J4/J6 winding, performs TLV/TLW rotations and returns to the captured
nonprincipal pose. It sets output byte 9 = 57 only after every motion completes.

Full regression/APK build completed successfully in 1m 9s: 1135 tests discovered,
1134 passed, 1 skipped, 0 failures/errors. APK SHA256:
31CA695E564421D6BEF978A89C10B1C70046FDB910A7612B798C268D87B90DD7.
Fast USB push transferred 56,624,559 bytes in 1.029s (52.5 MB/s); `pm install -r`
returned Success. No uninstall or data wipe was performed. Rotation settings
remained accelerometer_rotation=0/user_rotation=1 after opening the new build.

## RC+ USB and Android acceptance

The installed build ran on the connected Android tablet, with RC+ 7.5.3 set to
USB and the bridge forwarding to the Android runtime. The actual RC+ GUI
completed compilation without errors at 20:55:58. The isolated task started at
20:56:34 and RC+ reported all tasks stopped at 20:57:06. Times are local UTC-6.

Android UI samples showed changing joints throughout the run, including
(20,-20,35,85.1,-25,94.3), (20,-20,35,-98.6,-25,-87.1), the tilted-frame segment
(18.1,-22.3,38.5,16.2,-26.9,-9.8), and the return through
(20,-20,35,140.9,-25,149.3). Samples are intermediate observations, not claims
about exact segment endpoints. A screenshot also confirmed the visible robot
in Visual Lab during remote execution.

The final Android observation at 20:57:20 was exactly the expected displayed
joints (20,-20,35,190,-25,210), with RC+ SIM active. The native RC+ I/O monitor
showed output byte 9 = 57, written only after the final motion. No tasks remained
running. The exporter log contained the accepted USB import at 20:55:03 and no
new EOF/disconnection during this acceptance run. This does not establish a
permanent repair of earlier intermittent USB faults.

Android rotation remained accelerometer_rotation=0/user_rotation=1 (horizontal
lock). No orientation override, uninstall or data wipe was used. Only the owned
RAUsbLab/Main.prg changed; it matches the repository example after normalizing
line endings. Its SHA256 is
2CAF36C096FE8236E9A4C10293917DAFA1F076CF5E6CE9BDC1325287C86D2025.
Original user programs were untouched.

Raw evidence is kept in ignored .work/local-winding-running-*.xml,
local-winding-motion-samples.txt, local-winding-running.png,
local-winding-final.xml and local-winding-usb.*.log. Native semantic measurements
are documented separately in [the reference report](2026-12-30-local-winding-reference.md).

## Remaining limits

No full SPEL parity claim. Local(n), multi-point calibration, J4Flag/J6Flag
functions/statements, LJM and continuous-path winding transitions remain outside
this increment. Ambiguous singular configurations are conservatively rejected.
All tested motion is simulation-only; no physical robot is connected.
