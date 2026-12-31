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

Acceptance results follow after hardware execution. Original user programs are
untouched; the owned RAUsbLab is the only RC+ project used for acceptance.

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

Physical acceptance is pending at this checkpoint: fast push could not start
because ADB was offline. Restarting the existing native-backend daemon under
the usual user recovered the device as unauthorized. No key rotation or revoke
was performed. Android permission is required before installing/testing this
APK. The owned RAUsbLab already contains UsbToolFrameInspection; it has not been
compiled/executed against the new Android APK yet. Do not treat unit success as
physical acceptance.
