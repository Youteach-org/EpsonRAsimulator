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
- [ ] Full globals/arrays: broader types, persistence and dynamic allocation.
  Bounded Global Integer/Real scalars and 1-3D static arrays are implemented, with
  canonical storage, runtime bounds and native Run initialization. Both Android
  fixtures passed via RC+ USB, including Pause/Continue. Numeric Preserve,
  local arrays and Redim/UBound are now implemented; actual Android Run61/62 and
  process-restart/re-upload Run63 passed. Module globals and broader source types
  remain open. Negative allocation also passed on Android via RC+ USB21:34:58;
  positive fixture restored/compiled21:35:41. See preserved-inventory report.
- [x] Computed motions: runtime coordinates/point definitions, checked IK/tool/Local
  and ownership. Accepted on Android via RC+ USB; computed point-number syntax
  remains unsupported.
- [ ] Acceleration/CP/SpeedR: actual planner semantics, not syntax-only acceptance.
  AccelS and SpeedR/AccelR with Move ROT are accepted on Android; timing has
  documented chord-rounding discontinuities. CP and Accel% remain open.
- [ ] Motor/power/configuration: simulated state and verified RC+ UI operations.
- [ ] Compiled-only: establish documented/non-protected format feasibility;
  receiving .obj must not be confused with executing it.
- [x] Native I/O Monitor reads: verified batch operations and channel counts.
  Byte batches and whole snapshots are accepted on Android. StandardIO metadata
  is implemented and accepted by native Windows COM in commit 59f538e; Android
  GUI row population is accepted on Android USB: input bit4095/output word255,
  byte9=52 and word4=13312 verified. Batch editing/writes remain unsupported.
- [ ] USB recovery: suppress unavailable-backend import churn, retain state/no replay;
  physical cable faults remain distinct from software defects.

Each increment needs regression tests, review, build, fast ADB digest-checked
installation, actual RC+ USB Android acceptance and evidence saved to GitHub.
Continue into dependency-ready tasks after each milestone. Hardware work can be
marked complete only after actual execution.

Current acceptance fixtures for computed motion and shared data:
`UsbComputedMotion.prg` exercises all six joints in parameterized loop calls and
runtime Cartesian points; `UsbGlobalArrayRoute.prg` shares a two-dimensional
joint table and visit counters between functions. `UsbArrayBoundsGuard.prg`
must abort at a runtime out-of-range index before any subsequent motion or
success output. ComputedMotion is Android-accepted at 20:08:11; both global-array
fixtures are implemented and Android-accepted at 20:30:28. Positive fixture
restored and compiled at 20:31:24. Earlier USB reset excluded from passing runs.

Initial ownership: root source parsing/integration/hardware; byte-output agent
canonical runtime/ownership; language agent migration design/review; USB agent
recovery tools/tests and native I/O feasibility. No user program modifications.
