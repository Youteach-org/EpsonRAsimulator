# Runtime computed motion

Runtime loops and bounded ByVal calls can now execute Go JA/XY, Move XY or named/Pn points, point definitions, Tool/TLSet, Local, LoadPoints, Speed/SpeedS/AccelS/SpeedR/AccelR and Move ROT. Each instruction evaluates numeric operands from the current task and I/O snapshot. A helper called in a loop receives a fresh argument capture; callers of runtime helpers also compile as runtime code so later planning uses the actual pose and current task configuration.

Generic runtime actions contain typed motion operations and numeric expressions, never source/parser/protocol objects. A reusable pure planner handles both static and deferred Cartesian paths. Source-program start snapshots uploaded point tables and the current TCP. Tool, Local, point and speed updates live in the task environment and are shared across its inlined calls.

Planning occurs once on entering a motion instruction. Every generated segment validates before the first segment moves. Invalid joint targets are rejected rather than clamped. At most 4096 Cartesian segments are retained; existing path sampling/IK bounds, instruction quantum and source compilation budgets remain in force. The pending segment cursor retains the source program counter until the final segment. Pause/resume retains its captured target. Single-step runs the complete source motion, then halts before the next instruction. Cancellation clears the plan and motion ownership while preserving the last joint state.

Reachable deferred motions reserve robot/gripper ownership before any task output executes. Coordinator segment slicing and time-profile collision sampling also apply to deferred paths. Existing per-chord millisecond quantization still applies; this change does not claim continuous acceleration across chord boundaries.

Validation includes loop/call targets, input snapshot under pause, rejection of invalid targets, runtime Tool/Local/Pn updates, guarded execution of tools/protocol/examples/UsbComputedMotion.prg, whole-source-instruction single-step, operand-list defensive copying, output ownership before writes and collision cancellation/disconnect cleanup. Final suite and APK evidence will be appended after verification.

Unsupported language features remain explicit: recursion, ByRef, general dynamic I/O addresses/delays, computed point indices, full variable/global arrays until the next source integration stage, and compiled-only objects. No protected encoding or cryptography was inspected or bypassed.

Collision review found that the source controller previously rejected ABORT and skipped disconnect cleanup while collisionStop was set. Only the owning peer can now abort/disconnect through StopTask; RESUME and wrong-peer requests remain rejected. The mid-path collision regression first failed at the ABORT assertion before the fix. Android acceptance remains pending with the parent agent.

## Android acceptance

Checkpoint 34c9505 was installed with normal fast ADB push: 56,194,061 bytes,
1.422s total (1.148s copy, 46.7 MB/s), matching remote SHA256 and pm install
Success. Evidence `.work/computed-motion-fast-transfer.json`.

Only owned RAUsbLab was changed. RC+ compiled and loaded UsbComputedMotion
20:07:10–20:07:11 without errors, then ran main 20:07:45–20:08:11 through its USB
connection to Android. Demo and Enclosure were off; school gripper was mounted.
Captures `.work/computed-motion-0.png` through `-4.png` show actual joint/scene
changes, including intermediate (44.9,-7.6,22.6,57.3,49.9,-52.3), and final
(20,-20,35,20,25,-15). The native RC+ I/O Monitor read output byte9=52 and the
equivalent word4=13312, confirming the final success instruction executed.
Screenshots stay private in ignored `.work`; no user programs were modified.

Final verification: Gradle :app:testDebugUnitTest :app:assembleDebug completed successfully (session 96318). XML: 191 suites, 1038 tests, 1037 passed, 1 skipped, 0 failures/errors. EpsonRuntimeMotionTest has all 8 tests passing, including both ABORT and disconnect collision paths. The run includes SpelVariableStoreTest (11), native inventory/config/word I/O and all prior call/loop/profile/collision tests. Frozen APK: .work/runtime-computed-motion-validated.apk. Android acceptance remains pending.
