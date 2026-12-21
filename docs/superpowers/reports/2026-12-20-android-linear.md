# Android USB linear Move, points and TCP frames

## Implemented and checked

Added Move XY/Pn, source point definitions, TLSet/Tool and SpeedS. The bounded
planner resolves the complete program before starting, reuses existing C4 IK,
and subdivides joint interpolation to follow the straight TCP line. Translation
with rotating orientation is covered, as are Tool 0 and configuration via Call.
Collision, motion ownership and task controls stay in the shared runtime.

An independent review found stale TCP use after redefining the selected tool.
The regression failed first; selected-tool tracking fixes it, and the final
review reported no further important findings.

Full Gradle build and JVM suite: 869 discovered, 868 passed, zero failures/errors,
one optional private-capture test omitted. Tests check line deviation under
0.04 mm throughout sampled joint interpolation, endpoint orientation, tool frame
selection/redefinition, atomic rejection and completed collision-checked cycles.

## Actual RC+ GUI -> USB -> Android proof

Installed APK: `.work/usbip-package/android-linear-final.apk`.
SHA256: `BC45B76B0B8247CF0CD9326BE836563283DEA28A908179281EB242DA49FF10E9`.

The user reconnected SM-T970 after its screen/device had turned off. ADB detected
it and installation succeeded. RC+ showed communication loss; its point editor
temporarily stopped responding after opening offline, then closed without edits.
The existing USB/IP device reimported automatically once Android's server started.
No physical robot or user project was used. RAUsbLab is the only changed project.

RC+ 7.5.3 GUI, local Mexico City time on 2026-12-20:

- 22:53:15: `Compilación completa, sin errores`, after transferring the new
  Main.prg and project files to Android.
- 22:54:05: GUI Start launched the rectangle program. Source setup defined
  tool 1 matching the mounted gripper and P0..P4. Move approached 15 mm, traced
  a 30 x 20 mm rectangle at SpeedS 10, and withdrew along Z to P0.
- 22:54:20: RC+ reported all tasks stopped naturally and enabled Start again.
  Android returned to displayed [20,-20,35,20,25,-15] degrees, stable afterward.

Observed Android display samples (not exact Cartesian telemetry):

| Time | J1 | J2 | J3 | J4 | J5 | J6 |
|---|---:|---:|---:|---:|---:|---:|
|22:54:11|18.8|-20.4|38.8|26.3|22.5|-23.1|
|22:54:15|15.6|-24.3|45.0|32.2|21.6|-29.1|
|22:54:19|19.6|-23.6|42.7|24.5|21.0|-19.4|
|22:54:22|20.0|-20.0|35.0|20.0|25.0|-15.0|

Local evidence: `.work/linear-android-samples.json`,
`.work/usbip-package/ra-linear-proof.mp4` (50-second tablet screen recording),
`.work/usbip-package/ra-linear-final.png`. Captures remain local.
The reusable source is `tools/protocol/examples/UsbLinearInspection.prg`.

## Remaining scope

This adds source-defined points and TCP frames, not `.pts` imports, named points,
dynamic P(expr), Local or persistent controller calibration. TCP selection does
not replace the mounted CAD tool. Source remains a bounded independent subset;
native .obj execution, acceleration/blending, SpeedR and general SPEL support
remain outside this increment. The exact limits are in PROGRAM_INTEROP.md.

Syntax reference: [Epson SPEL+ language reference](https://download.epson.biz/robots/ww/data/pdf/en/SPEL%2BRef75.pdf).
