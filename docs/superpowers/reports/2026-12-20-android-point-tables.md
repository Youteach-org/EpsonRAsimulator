# Point-table import and Local frames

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
Its final installation and RC+ USB triangle acceptance are still pending at this
checkpoint. Automated Windows runtime tests are not counted as Android proof.

The isolated RAUsbLab source is UsbLocalTriangle: define mounted TCP and a tilted
Local 1, LoadPoints robot1.pts, approach P1, trace P1-P2-P3-P1, withdraw to P0.
There are no source Pn assignments. Only RAUsbLab and the owned reference were
changed, not the user's program. Acceptance evidence will be appended after the
actual GUI compile/transfer/run completes.
