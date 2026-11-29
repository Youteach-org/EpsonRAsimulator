# Closer camera zoom

The user reports that the maximum zoom is still insufficient. The previous 0.075 minimum distance factor was still present; it had not been reverted by the fine-jog fix.

Reduced the orbit minimum distance factor to 0.025, allowing one third of the previous minimum camera-to-target distance. With the existing home pose this is approximately 38.5 mm instead of 115.5 mm. Set the camera near clipping plane to 5 mm so nearby small parts remain visible. Initial view and maximum zoom-out distance remain unchanged.

Drag sensitivity now scales with camera-to-target distance relative to the home distance, down to 2.5% at maximum close-up. Both orbit and pan use accumulated fractional input, avoiding lost slow gestures due to rounding. Pinch retains the library's proportional/exponential zoom. Tests cover slow accumulated movement, both directions, resetting gesture origins, and normal sensitivity when zoomed out.

The user also reported slow Z guide expansion and disabled J controls while carrying. A device capture showed an attached fuse at Z=68.9 and the eventual range 49.4–518.6 mm. Range generation now combines IK and collision checking, stops at the first obstacle, and publishes each certified segment. Z is calculated before X/Y while carrying, rather than competing with two complete geometric searches. Partial limits explicitly show “ampliando…”. J sliders are enabled with an attached part; the existing runtime attachment following and swept collision guard remain active. HOME and reset restrictions are unchanged.

Tests now cover the full Z range over 500 mm, raising the fuse to Z=450 mm, and a joint movement while keeping the attachment. The Compose regression requires an upward guide over 500 mm within five seconds after the fine step, then lifts to 450 mm using the Z slider.

Validation checkpoint, 2026-11-29: the full build succeeds; JVM reports contain 755 tests with zero failures/errors. The device test previously timed out at a 68 mm partial guide. Its wait now explicitly advances Compose frames, matching the other v2 Compose tests, but this corrected test has not yet run successfully: the earlier attempt was blocked by approval-review quota and the resumed tablet connection is offline. No claim of a passing full-height UI test or measured five-second guide availability is made at this checkpoint.

Z now also searches upward before downward, so downward obstacle refinement cannot delay the first upward segments. Latest build evidence: `evidence/2026-11-29/resume-build.log`.
