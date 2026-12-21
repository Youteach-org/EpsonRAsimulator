# Android USB: variables, loops and Cartesian inspection grid

## Implemented

Local Integer/Real variables, assignments, bounded arithmetic and nested For/Next
with optional Step now feed Go JA/XY, Speed, Wait and output/input-wait operands.
Go XY resolves the active tool's Cartesian endpoint through existing C4 IK, then
uses the shared runtime's joint trajectory, ownership and collision checks.
Unknown statements, variables, invalid arithmetic and excessive expansion reject.
An unreachable Cartesian target rejects start before task or I/O changes.

Review caught calls inside zero-iteration loops bypassing call-graph validation.
A failing regression reproduced it; original calls now validate before the
expanded program is returned. Independent review confirmed the correction.

## Actual GUI-to-Android acceptance

Only owned RAUsbLab was changed. RC+ 7.5.3 selected **USB**, using the existing
signed Windows USB/IP adapter and ADB cable to SM-T970 Android 13. The Python
exporter forwards to Android; no Windows JVM runtime executed the program.

Installed APK: `.work/usbip-package/android-grid-final.apk`.
SHA256: `38DB5AE8F75EDB91C4260F5367D9866884525C684E9EBA713C272EB64D536B76`.

On 2026-12-20 local Mexico City time:

- 22:33:36: RC+ transferred Main.prg and project files, then reported
  `Compilación completa, sin errores`.
- 22:34:20: GUI Start launched the new inspection-grid program on Android.
- The initial Go JA moved all six joints to [20,-20,35,20,25,-15]. Two nested
  loops then calculated six positions spanning 20 x 10 mm at constant height
  and orientation. Android displayed changing joint values during these moves.
- 22:34:52: RC+ reported all tasks stopped naturally and re-enabled Start.
  Android ended at displayed [17.0,-20.9,36.2,25.0,25.8,-21.4] degrees,
  unchanged in subsequent samples.
- 22:35:40: restarted from the final pose; 22:35:49 GUI Stop canceled the cycle.
  Android stopped at displayed [19.9,-20.0,34.9,20.1,25.0,-15.1].

Selected on-device samples (rounded display values, not exact endpoint telemetry):

| Local time | J1 | J2 | J3 | J4 | J5 | J6 |
|---|---:|---:|---:|---:|---:|---:|
|22:34:26|20.0|-20.0|35.0|20.0|25.0|-15.0|
|22:34:33|19.2|-19.4|34.1|21.4|25.6|-16.9|
|22:34:37|18.0|-18.6|33.2|23.0|26.2|-19.0|
|22:34:45|19.2|-22.3|38.2|22.2|24.6|-17.8|
|22:34:49|18.1|-21.5|37.0|23.8|25.3|-19.9|
|22:34:53|17.0|-20.9|36.2|25.0|25.8|-21.4|

Private local evidence: `.work/grid-android-samples.json`,
`.work/usbip-package/ra-grid-proof.mp4` (55-second tablet screen recording),
and `.work/usbip-package/ra-grid-final.png`. Captures remain local.

## Regression and limits

`:app:testDebugUnitTest :app:assembleDebug` succeeded: 864 discovered tests,
863 passed, zero failures/errors, one optional private-capture test skipped.
The mounted-tool grid test checks all six endpoint positions within 0.03 mm,
orientation matrices, and FINISHED status after the real collision-checked runtime.
Tests also cover descending nested loops, arithmetic/scopes, malformed programs,
unknown/recursive skipped calls and atomic rejection of unreachable Go XY.

The example is `tools/protocol/examples/UsbInspectionGrid.prg`. Go XY is
point-to-point, not linear Move. It uses simulator base/tool coordinates, not a
validated physical Epson calibration. Global variables, branches, point tables,
input-dependent calculations and compiled-only projects remain unsupported.
Full subset and bounds: `tools/protocol/PROGRAM_INTEROP.md`.
