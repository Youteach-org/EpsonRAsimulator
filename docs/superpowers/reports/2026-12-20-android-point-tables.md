# Point-table import and Local frames

## Acceptance completed on Android through RC+ USB

On 2026-12-20, after the user disconnected/reconnected the same cable and port,
ADB responded again. The already-installed final APK was used without another
installation. Started Android port 10001, forwarded 11002 through ADB and imported
the existing USB/IP adapter. RC+ selected its USB profile and identified the
simulated C4-A601S. No Windows robot runtime or physical robot executed the task.

Observed RC+ GUI times (Mexico City):

- 23:41:15: transferred Main.prg and robot1.pts plus project artifacts; reported
  `Compilación completa, sin errores` and successful project load on Android.
- 23:41:59: GUI Start/confirmation launched main.
- 23:42:11: all tasks stopped naturally; Start became enabled again, with no error.

The source defines the mounted TCP, Local 1 with translation and XYZ rotation,
then LoadPoints robot1.pts. It approaches P1, traverses P1-P2-P3-P1 and returns to
P0. No source Pn assignments exist, so the run depends on the imported table.
All four imported points carry Local 1. The triangle's local coordinates are
(0,0,15), (25,0,15), (12,20,15); P0 is (0,0,0). This exercises a tilted plane,
not the previous base-frame rectangle.

Android UI samples, read asynchronously (rounded displayed joints, not exact TCP
metrology):

| Read time | J1 | J2 | J3 | J4 | J5 | J6 |
|---|---:|---:|---:|---:|---:|---:|
|23:42:08|17.8|-25.9|44.1|25.7|23.2|-21.0|
|23:42:12|20.1|-20.9|35.2|20.0|25.0|-15.0|
|23:42:15|20.0|-20.0|35.0|20.0|25.0|-15.0|
|23:42:22|20.0|-20.0|35.0|20.0|25.0|-15.0|

The final Android scene was visually checked. Local evidence remains ignored:
`.work/triangle-android-samples.json`,
`.work/usbip-package/ra-local-triangle-proof.mp4` (55-second capture, 9,401,718 bytes),
`.work/usbip-package/ra-local-triangle-final.png`.
RC+ remains in the isolated RAUsbLab project, connected by USB with the task
finished. The user's program was not changed. This verifies this source subset
and cycle, not complete SPEL compatibility or a permanent fix for USB dropouts.

The chronological recovery checkpoints below were superseded by this acceptance.


## Implementation and automated verification

Native SavePoints in the owned `.work/reference-controller` generated the v2.0.0
fixtures. No physical controller or user program was opened. Record ordinal and
actual point number differ; the parser uses nNumber. Local uses full rigid
composition, including orientation. Uploaded tables are parsed atomically at
open; start uses that snapshot and resolves the complete trajectory before I/O.

LoadPoints/optional Merge, imported labels, source point overrides and /n are
implemented with bounded input and explicit rejection of unsupported flags.
The exact supported subset is in PROGRAM_INTEROP.md.

TDD: initial import/Local tests failed, then passed. LoadPoints/labels tests
failed, then passed. Independent review found source assignments erased labels;
a failing regression reproduced this and the fix retains labels. A native
reference sequence PLabel 1,"Inspection", P1=XY(...), SavePoints confirmed the
label survives assignment. A malformed count-header acceptance was also reproduced
and fixed. No unresolved code-review findings remain.

Final Gradle command: :app:testDebugUnitTest :app:assembleDebug, max-workers=1,
768 MiB Gradle heap, 192 MiB test heap via ignored .work/low-memory.gradle.
Result: **877 discovered, 876 passed, zero failures/errors, one optional private
capture test skipped**. The complete triangle runs to FINISHED with the mounted
school gripper, through runtime collision checks. Tests also cover rotated Local
orientation, undefined frames, replace/merge, point-number mapping, snapshotting,
failed reopen invalidation, reset between entries and labels after reassignment.

The first test attempt exhausted Windows commit memory. Only the verified owned
Kotlin compiler daemon and hung Gradle stop client were stopped; reduced build
memory resolved it. Windows memory/security settings were not changed.

## Android and RC+ acceptance status

The initial points/Local APK installed successfully on SM-T970. ADB then became
offline again. The reviewed final APK is `.work/usbip-package/android-points-final.apk`.
The final APK installed successfully after the user restarted the tablet. Its
SHA256 is A0089BEBCF67F89CEFF7FDA87951EE6CDD7259566619FF1EA91A94AB844721C8.
ADB disconnected again before the server could start. RC+ USB triangle acceptance
is still pending at this checkpoint. Automated Windows runtime tests are not counted as Android proof.

The isolated RAUsbLab source is UsbLocalTriangle: define mounted TCP and a tilted
Local 1, LoadPoints robot1.pts, approach P1, trace P1-P2-P3-P1, withdraw to P0.
There are no source Pn assignments. Only RAUsbLab and the owned reference were
changed, not the user's program. Acceptance evidence will be appended after the
actual GUI compile/transfer/run completes.


Native file envelope check: LoadPoints accepted the original SavePoints file
and recovered all four points. Removing the envelope or zeroing its machine field
caused native rejection. Therefore the repository supplies readable body-only
`.pts.txt` data plus a no-motion SavePoints generator, not a modified file presented
as ready for native RC+. RAUsbLab uses the valid original generated file privately.

USB recovery: installation succeeded twice after physical reconnect/restart,
then the connection dropped during small shell commands as well as APK transfer.
ADB NATIVE, LIBUSB and LIBADBUSB were tried; no proven root cause. Windows kept
showing the Samsung ADB interface. PnP restart was denied by Windows permissions.
No driver/security/power configuration was changed. User was asked to try another
physical USB port. These symptoms are not attributed to application code without
evidence.

Same-port follow-up: user has no alternate physical USB port. An isolated Google
platform-tools 36.0.2 copy under .work/adb-36-test was compared with installed
37.0.3. Neither native nor libusb recovered the tablet; libusb reported
LIBUSB_ERROR_IO while reading the USB serial. This does not establish a 37.0.3
regression or a cable/driver root cause. SDK binaries were not replaced, and the
37.0.3 NATIVE server was restored after comparison. No Android motion or RC+ run
was possible. A request is pending to allow the Windows administrator prompt for
restarting only the Samsung ADB interface, whose ordinary PnP restart was denied.

Authorized interface-restart follow-up: pnputil /restart-device was launched via
Windows RunAs for the verified SAMSUNG Android ADB Interface only. The elevated
process exited 0; PnP reported that interface OK. ADB still listed no devices,
including after restarting the restored 37.0.3 NATIVE server. The permitted
interface restart was therefore completed but did not recover Android access.
No other USB device, driver installation or Windows setting was changed.
