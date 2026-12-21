# Point tables and Local frames

Execute inline with TDD and independent review. Use only RAUsbLab and the owned
reference controller under .work. Native SavePoints generated a verified 2.0.0
text fixture: PointN blocks, XYZUVW, local index and posture/undefined flags.

Implement a strict bounded parser; reject unsupported flags rather than guessing.
At open, snapshot/parse uploaded .pts files atomically. robot1.pts is the default;
LoadPoints selects another uploaded table, optionally Merge. Source point writes
override only the per-start table. Never access host files using controller names.

Local n, XY(...) defines base-relative rigid frames; /n on points/Go/Move selects
the frame. Compose frame * point pose for both translation and orientation before
IK. Undefined frames/points reject the whole start before I/O or task mutation.
Keep frames per-start, bounded 1..15; base /0 is identity. Support point labels.

- [x] Red tests: real fixture, malformed tables, snapshot, Local composition.
- [x] Parser and source/runtime integration, regression and review.
- [x] New task: triangular inspection using imported points in a tilted Local.
- [x] Build/install, compile/run RC+ USB Android, record evidence and push GitHub.


Review ledger: label preservation and exact count header reproduced RED then fixed.
Native reference confirms label preservation after coordinate assignment.
Final automated suite: 877 discovered / 876 pass / 1 optional skip, exit 0;
log .work/pts-final.log. Actual Android acceptance remains pending.
Review exclusions: physical behavior is outside this simulator-only task; native
Merge and Local syntax checked against Epson's reference. USB GUI evidence must
be collected separately and is not inferred from review or JVM tests.


Acceptance complete: RC+ GUI USB compiled/transferred at 23:41:15 and ran the
imported-point Local triangle on Android, 23:41:59 to 23:42:11, 2026-12-20 Mexico
City time. Joint samples, final scene and 55-second local video captured. See
2026-12-20-android-point-tables.md. Earlier pending checkpoints are historical.
