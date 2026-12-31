# SPEL point access and administration

**Goal:** Add coordinate reads/writes, distance and point lifecycle operations to
the existing source runtime, then execute a different measured inspection task
from RC+ USB on Android.

**Design:** Reuse ordered MotionQuery lowering and canonical per-task points.
New EpsonPointAccessParser and TaskPointOperations separate syntax from pure
point state operations; Here queries use the existing pose synchronization gate.
Preserve Local/configuration/labels on coordinate edits. Validate coordinate
writes before committing; PDel preserves native partial deletion before an
invalid upper endpoint. Use the installed native Virtual reference
to settle ambiguous point/Local/delete semantics. No new dependency or protocol.

The alternative of translating queries to fixed compile-time values would read
stale points after movement or edits. A second point store would break existing
LoadPoints/Local/Here consistency. The shared runtime approach is selected.

**Constraints:** USB remains default; no wireless fallback. Original programs
untouched; only owned RAUsbLab changes. Keep horizontal lock, fast ADB install,
all motion/limit/collision checks and bounded source/runtime budgets. Only
simulation endpoints. Native probes/raw evidence remain ignored in .work.

- [x] Establish native semantics for CX..CW, Dist, PDef, PDel and ClearPoints.
- [x] RED source/runtime tests: six coordinate mappings and metadata retention;
  Dist geometry/Local handling; Here after motion; point existence and inclusive
  deletion; invalid access fails before later I/O or mutation.
- [x] Implement parser, ordered query operands and pure point operations; GREEN.
- [x] Add a distinct measured inspection task with computed coordinate edits,
  distance guards, point deletion/recreation and a unique completion marker.
- [x] Independent review, full JVM regression and APK build; correct findings.
- [x] Fast install, RC+ GUI compile/run on real Android, observe changing joints,
  expected result bytes and final pose, verify horizontal lock.
- [x] Update compatibility/HANDOFF/evidence for GitHub synchronization.

Files: EpsonPointAccessParser.kt (new), TaskPointOperations.kt (new),
EpsonNumericExpression.kt, EpsonStructuredSource.kt, EpsonRuntimeSourceCompiler.kt,
TaskMotionModels.kt, TaskFrameOperations.kt and RuntimeMotionPlanner.kt.
Tests: EpsonPointAccessTest.kt and a new guarded fixture integration test.

Review focus: nested calls evaluate once in source order; query point arguments
are recursively snapshotted; Here waits for motion; malformed setters cannot
mutate temporary expressions; reversed/invalid-first ranges preserve prior points;
ClearPoints does not erase imported tables, Local or Tool configuration.

Ruling from native evidence: keep existing simulator coordinate bounds
of +/-2000 mm and +/-360 degrees; native accepts broader raw coordinates.
Only the new point-access functions/setters use native fractional P(expr)
truncation; older motion/definition indexing retains its existing subset policy.
PDel equal endpoints succeed, and an invalid upper endpoint retains deletions
through999 before aborting. See the point-access reference report.
