# Local administration and winding completion

**Goal:** Complete the requested Local and winding blocks in the existing Android runtime, then execute a different isolated RC+ USB task on Android.

**Design:** Retain the canonical per-task point/tool/Local environment and existing motion/collision coordinator. Add point-valued Local and LJM expressions, winding reads and setters, Local calibration/clear operations, and automatic least-joint selection. Scalar reads of current posture must execute at the coordinator boundary; no compile-time capture. Preserve native expression order, immutable state and failure-before-mutation behavior. Validate exact semantics with the owned virtual Epson reference before accepting edge cases.

**Constraints:** Only RAUsbLab may change on Windows. Original programs remain untouched. USB default, wireless manual, simulation only. Keep horizontal lock using the single-top launcher. Vendor files and raw probes remain ignored. Root owns build/hardware/commits; parallel workers own pure Local calibration and winding planning helpers.

- [x] Measure Local read/calibration/clear, J4Flag/J6Flag and LJM/AutoLJM behavior in the owned reference; close all reference processes afterward.
- [x] Local helper: define/read/clear and two-pair/three-point calibration, with degenerate geometry and range tests; observe RED then implement.
- [x] Winding helper: least-joint posture selection and continuous winding-boundary crossing; preserve branch, physical-limit and collision constraints; observe RED then implement.
- [x] Source/runtime integration: point constructors, ordered scalar queries, setters, dynamic Local indices and calibration forms; negative tests preserve state and suppress later motion/output.
- [x] New acceptance task: calibrated fixture path plus least-joint selection and a continuous winding crossing; verify final pose and distinct I/O marker in guarded runtime tests.
- [x] Run focused and full regression/build, independent review, install fast, and verify horizontal lock.
- [x] Compile/run from RC+ on real Android and verify motion plus final I/O. GUI compiled22:32:13, ran22:32:38-22:33:06; tablet motion/final pose and RC+ bytes58/11/11 verified, horizontal lock preserved.
- [x] Update compatibility, HANDOFF and exact acceptance status for the authorized GitHub synchronization.

See [acceptance status](../reports/2026-12-30-local-admin-acceptance.md).

Review focus: BaseU position/orientation split; undefined/cleared frames; singular or degenerate calibration; current pose queries after motion; no 360-degree jump hidden in a linear segment; safe bounded LJM selection; no motion replay on reconnection.
