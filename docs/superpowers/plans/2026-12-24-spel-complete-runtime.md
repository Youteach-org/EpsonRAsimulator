# SPEL runtime completion workstream

User requests all remaining capabilities, preserving their program, fast USB
installation and GitHub synchronization. This is active scope, not a claim that
all items are implemented. Only RAUsbLab and Android are test targets.

Retain canonical task state, motion ownership, cancellation and immutable I/O.
Dynamic control/data require bounded execution instead of static expansion.
Computed moves must validate each target and IK before accepting movement.
Unknown native operations must not return fabricated success. Never bypass
cryptographic protections to obtain compiled-project compatibility.

- [x] Byte output: Out(port) read and atomic Out port,value; gripper ownership,
  static bounded ports, runtime payload and invalid-write rollback.
- [x] Dynamic numeric/I/O loops: runtime conditions, pause/cancellation fairness
  and budgets; Android USB For/Do and pause/resume accepted. Calls and runtime
  motion inside loops remain in their respective following stages.
- [ ] Parameters/results: typed call frames, scoped lifetime, arity and depth.
  Bounded scalar ByVal calls/results/Exit Function are implemented and accepted
  in Android USB; ByRef, recursion and general frames remain open.
- [ ] Globals/arrays: types, bounds, initialization and lifetime.
- [ ] Computed motions: runtime coordinates/points, checked IK/tool/Local and ownership.
- [ ] Acceleration/CP/SpeedR: actual planner semantics, not syntax-only acceptance.
  AccelS and SpeedR/AccelR with Move ROT are accepted on Android; timing has
  documented chord-rounding discontinuities. CP and Accel% remain open.
- [ ] Motor/power/configuration: simulated state and verified RC+ UI operations.
- [ ] Compiled-only: establish documented/non-protected format feasibility;
  receiving .obj must not be confused with executing it.
- [ ] Native I/O Monitor: verified batch operations and channel counts.
  Byte batches and whole snapshots are accepted on Android; native GUI inventory
  still needs StandardIO channel metadata. Word reads verified on Windows.
- [ ] USB recovery: suppress unavailable-backend import churn, retain state/no replay;
  physical cable faults remain distinct from software defects.

Each increment needs regression tests, review, build, fast ADB digest-checked
installation, actual RC+ USB Android acceptance and evidence saved to GitHub.
Continue into dependency-ready tasks after each milestone. Hardware work can be
marked complete only after actual execution.

Initial ownership: root source parsing/integration/hardware; byte-output agent
canonical runtime/ownership; language agent migration design/review; USB agent
recovery tools/tests and native I/O feasibility. No user program modifications.
