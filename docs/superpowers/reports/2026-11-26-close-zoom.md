# Closer camera zoom

## Axis rollback — 2026-11-29

The user confirmed that the new axis calculation is substantially slower. Its full-height device test still failed. The fused/sequential range implementation and upward-first search have been removed, restoring `CertifiedCartesianAxis`, `KinematicAxisRange`, and `CartesianJogPanel` exactly from `71c9983`. The earlier fine-step fix remains. A subsequent experimental voxel-clearance optimization was also removed and is not part of the delivered change.

The larger zoom, distance-scaled camera gestures, and enabled J sliders while carrying are retained. The delayed full-height XYZ range remains unresolved; previous sections below describe the investigation, not the delivered axis implementation. The restored device regression checks the known short +Z lift only.

The rollback build passed all 755 JVM tests (zero failures/errors). Build evidence: `evidence/2026-11-29/restore-build.log`. Restored APK SHA-256: `2317de5282b7047b8e835b4422fa67a40c214d27545b0c7cca299bebf4bb539e`. Installation is pending USB reconnection at this checkpoint; the first attempt found no ADB device.

Installation completed after USB reconnection on 2026-11-29: SM-T970 `R52R10FE27X`, `adb install -r` returned `Success`, and `am start -W` returned `Status: ok` (cold launch 1440 ms, PID 31011). App data was preserved. This verifies installation and launch, not resolution of the original full-height guide delay.

The user reports that the maximum zoom is still insufficient. The previous 0.075 minimum distance factor was still present; it had not been reverted by the fine-jog fix.

Reduced the orbit minimum distance factor to 0.025, allowing one third of the previous minimum camera-to-target distance. With the existing home pose this is approximately 38.5 mm instead of 115.5 mm. Set the camera near clipping plane to 5 mm so nearby small parts remain visible. Initial view and maximum zoom-out distance remain unchanged.

Drag sensitivity now scales with camera-to-target distance relative to the home distance, down to 2.5% at maximum close-up. Both orbit and pan use accumulated fractional input, avoiding lost slow gestures due to rounding. Pinch retains the library's proportional/exponential zoom. Tests cover slow accumulated movement, both directions, resetting gesture origins, and normal sensitivity when zoomed out.

The user also reported slow Z guide expansion and disabled J controls while carrying. A device capture showed an attached fuse at Z=68.9 and the eventual range 49.4–518.6 mm. Range generation now combines IK and collision checking, stops at the first obstacle, and publishes each certified segment. Z is calculated before X/Y while carrying, rather than competing with two complete geometric searches. Partial limits explicitly show “ampliando…”. J sliders are enabled with an attached part; the existing runtime attachment following and swept collision guard remain active. HOME and reset restrictions are unchanged.

Tests now cover the full Z range over 500 mm, raising the fuse to Z=450 mm, and a joint movement while keeping the attachment. The Compose regression requires an upward guide over 500 mm within five seconds after the fine step, then lifts to 450 mm using the Z slider.

Validation checkpoint, 2026-11-29: the full build succeeds; JVM reports contain 755 tests with zero failures/errors. The device test previously timed out at a 68 mm partial guide. Its wait now explicitly advances Compose frames, matching the other v2 Compose tests, but this corrected test has not yet run successfully: the earlier attempt was blocked by approval-review quota and the resumed tablet connection is offline. No claim of a passing full-height UI test or measured five-second guide availability is made at this checkpoint.

Z now also searches upward before downward, so downward obstacle refinement cannot delay the first upward segments. Latest build evidence: `evidence/2026-11-29/resume-build.log`.
