# Point expressions and C4 configuration validation

The implemented point expression parser supports bounded point
references, XY coordinates, addition/subtraction, XYZUVW relative/absolute
adjustments, local markers and explicit /R /L /A /B /F /NF flags. The C4 solver
enumerates analytic branches, checks joint limits, validates candidates using
forward kinematics and picks the nearest matching candidate. Linear paths must
retain the requested branch; they cannot silently switch configuration.

Reference evidence: isolated owned Epson virtual C4, no physical controller or
original user project. Hand/Elbow/Wrist(JA(...)) measured seven joint tuples,
including both hands, elbows and wrists. Wrist classification depends on hand,
so J5 sign alone is insufficient. Test fixtures retain only numeric observations,
not vendor code or binaries. .pts imports now retain all three posture flags.

Native arithmetic probe also established that P1+XY(...):X(99) adjusts the RHS
point before adding it: with P1.X=10, result X=109. This case must remain covered.

Hardware acceptance, build results and precise limits are recorded below.

## Executed acceptance — 2026-12-30 (UTC-6)

Full regression and debug APK build passed: 1108 JVM tests, 1107 passed,
1 skipped, 0 failures/errors. Fast ADB push: 56,624,124 bytes in 0.947 seconds
(57.0 MB/s); pm install returned Success.
APK SHA256: 455F737231776A5B6E3755E6877B40FBD32F3B4EFB2D850F2721364B371F88F0.

Owned RAUsbLab/Main.prg contained UsbPointStaircase. Native RC+ USB compilation
completed without errors at 19:46:51. Run initiated from the RC+ UI at 19:47:15
and finished at 19:47:58. The task changes wrist F -> NF -> F, elbow A -> B -> A,
then traverses calculated elevated points with Tool1/Local1 and returns to P0.
It uses point addition/subtraction, relative adjustments, absolute X assignment,
a runtime loop and explicit R/A/F flags. No collision protections were disabled.

Android samples showed motion, including (20,-20,35,-11.6,17.4,-36.3) during the
configuration sequence and (19.1,-22.4,39.7,23.5,23.1,-19.8) during traversal.
Final pose was (20,-20,35,20,25,-15). Native RC+ I/O monitor confirmed byte9=55,
no running tasks, USB still selected. Raw samples remain ignored under
.work/staircase-*.xml. No transport EOF after import at 19:46:04 during this run.
The earlier idle USB loss remains a separate unresolved issue, not fixed here.

Hardware acceptance exercised right-arm configurations and both elbow/wrist
branches. Left-arm solving was covered by numeric native-reference calibration
and automated FK tests, not a separate Android motion task. Negative/singular
cases were automated tests, not additional physical Android runs.

Known limits: flags omitted from source retain the older nearest-seed behavior,
whereas native XY defaults to /R/A/NF/J4F0/J6F0. Singular requested configurations
are conservatively rejected. Nonzero winding flags, Here, @local conversion,
TL offsets, point multiplication and additional axes remain unsupported. Original
user projects and Emotions were not modified. No physical robot was connected.
