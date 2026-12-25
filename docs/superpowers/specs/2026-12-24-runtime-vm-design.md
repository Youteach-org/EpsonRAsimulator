# SPEL source runtime migration

## Objective and current boundary

Execute bounded compiled source instructions through the existing canonical TaskRuntime and SimulationCoordinator. Preserve the current motion owner, collision checks, lifecycle reducers, peer identity checks and USB transport. Do not introduce a second robot model, interpreter thread, or live controller path.

Today EpsonStructuredSource expands For and no-argument calls; EpsonSourceProgramController duplicates conditional continuations and resolves all Cartesian trajectories at task start. TaskProgram allows only forward skips. TaskRuntime.evaluateCanonicalTask runs until blocked without a quantum. These properties cannot support sensor-dependent loop counts, call frames, or motion coordinates computed during execution safely.

## Verified language semantics

Evidence is the installed Epson help extracted under `.work/spel-help/Content/html`:

- `cmd_for.htm`: For counter may be Integer or Real; positive/negative Step; Next leaves the incremented counter after the final iteration. Exit For is the supported structured exit. The page does not conclusively establish whether changing bound/step variables inside the loop changes subsequent comparisons; verify this specific behavior before claiming exact controller compatibility.
- `cmd_do.htm`: pre-test Do While/Until and post-test Loop While/Until; unconditional Do/Loop; Exit Do exits the innermost Do.
- `cmd_function.htm`, `cmd_call.htm`: parameters default to ByVal; ByRef must be specified in declaration and call; array arguments require ByRef. Functions have optional `As type` return type. Calls may omit Call and parentheses.
- `PF_ActivePart.htm`: actual example declares `Function PF_Robot(PartID As Integer) As Integer` and assigns `PF_Robot = PF_CALLBACK_SUCCESS` before Fend. Therefore function-name assignment is the return slot; Fend/Exit Function unwinds the function.
- `cmd_return.htm`: Return belongs to GoSub, not function return. Do not implement `Return expression` as SPEL syntax.
- `cmd_integer.htm`, `cmd_global.htm`: array bounds are inclusive and zero-based, up to three dimensions. Integer is signed 16-bit. Local numeric arrays allow 2000 elements; ordinary global/module numeric arrays 100000; preserved numeric globals 4000. Global values reset on entry from the Run/Operator window, except Preserve; project changes clear Preserve.
- `cmd_redim.htm`: dimensions count is fixed; Preserve retains existing values; ByRef array cannot be redimensioned. Allocation limits still apply.

## Minimal runtime interfaces

Retain existing SimAction variants. Add separate absolute-address instructions rather than relaxing the old relative Jump contract: `JumpTo(targetIndex)`, `BranchTo(condition, falseTargetIndex)`, then `CallFunction(functionId, arguments, resultDestination)` and `ExitFunction`. Validate targets at program load, function boundaries and call signatures at compile time.

Add immutable function metadata to TaskProgram with entry/end instruction indexes, parameter descriptors, local slots and return type. SimTaskState holds bounded call frames with return PC, caller result destination, locals and references. References identify storage cells, never Kotlin closures or mutable captured objects. Expression function calls lower to explicit CallFunction instructions and temporary slots, so calls that wait or move remain suspendable.

Introduce typed scalar/array storage with scope-qualified slots and checked lvalues. An array carries declared type, shape and bounded values. Evaluate indices once, check integral nonnegative indices before linearization, and use checked multiplication before allocating. ByVal copies the scalar value; ByRef binds the cell with exact declared type and dimensions. Resolve case-insensitive names at compile time. Keep frame-local storage separate from program globals; the existing `function:variable` map cannot represent recursive frames correctly.

For the first loop increment use explicit loop-state instructions or hidden temporaries, capturing initial bound and step at entry as a documented subset pending the controller-semantic check above. Reject zero/non-finite step. Preserve signed direction and typed checked assignment at Next. Do/Loop compiles to branches and backward jumps without expanding its body. Exit resolves against a lexical loop stack.

## Runtime motion and configuration

Add a runtime motion action containing typed expression ASTs and point references. TaskRuntime marks it waiting; TrainingMotionRuntime resolves it from the current joint state, selected tool/frame/points, numeric environment and one I/O snapshot. Extract the existing CartesianJogPath/CartesianLinearPath code into a pure planner. Validate the complete current motion before creating its first JointMotion; dynamic trajectories cannot all be validated before program start.

Store the resulting bounded sample list and cursor as pending motion state. Advance the instruction PC only after the final sample. The program remains immutable and source indexes do not change. Planning failure aborts before motion starts, with failureMessage; prior program I/O remains as actually executed. A paused/resumed action keeps its evaluated target and plan. Stop, disconnect, task replacement and collision cancellation clear pending plans. Reserve robot/gripper ownership before starting any program with reachable motion instructions, including called functions and loops.

Speed, SpeedS, SpeedR, Accel, AccelS, AccelR, CP, Motor and Power must be real per-task/controller configuration reducers consumed by the planner, not ignored successful statements. Implement configuration only when its simulator effect is defined and tested. CP requires bounded lookahead and collision-safe blending; until implemented reject CP On explicitly. Acceleration requires a time profile, not merely multiplying duration. Motor Off cancels/rejects motion according to the documented controller policy. Preserve existing owner checks for outputs, including every bit touched by Out.

## Scheduling, limits and ownership

- Compile: retain 4096 source lines/instructions initially, 128 functions, 16 syntax nesting, expression 128 nodes/64 depth. All original functions and zero-iteration bodies are validated.
- Evaluate: 256 executed instructions per task per coordinator evaluation. Exhaustion yields with RUNNING and unchanged next PC; it is not program failure. No implicit wall-clock delay or CPU spin.
- Share a bounded budget through TrainingMotionRuntime's satisfied-gripper recursion/reconciliation; otherwise backward loops can bypass the quantum. Paused/stopped clock must not cause a background interpreter spin.
- Stack: at most 32 frames; recursion can be initially rejected, then admitted only with this runtime cap. Failure produces ABORTED, clears waiting state, and releases owned motion through the normal coordinator.
- Storage: checked bounded aggregate allocation; do not allocate by unchecked upper-bound products. Preserve Epson maxima above or explicitly diagnose a stricter simulator limit.
- Per-motion samples retain the current planner/action cap of 4096; bound planning work and do not run unbounded IK on the owner thread. Expensive asynchronous planning, if later introduced, must use a state/owner generation and discard stale completion after stop/reload/pose change.
- Peer/program identity checks remain `owner === peer` and task.program identity. Never resolve pending execution from a changed file snapshot or let reconnect inherit authority over another peer's active task.

## Staged delivery and acceptance

1. Quantum and structured runtime loops: add cancellation/fairness tests before backward flow; loop bodies with I/O and numeric assignments; static paths continue unchanged. Sensor changes must alter a Do predicate after a yield. Validate malformed/overflowing loop inputs without partial start.
2. Function bytecode and frames: signatures, ByVal scalar arguments, function return slots and nested calls; then ByRef and arrays. Test repeated calls, shadowed names, early Exit Function, calls that wait, stack overflow and stepping/breakpoints.
3. Scoped globals and arrays: inclusive bounds, multidimensional indexing, alias updates, reset/preserve lifetimes, allocation overflow and Redim semantics. No UI/model state stores live references to mutable arrays.
4. Runtime motion/configuration: computed JA/XY/P(index), branches/loops with different preceding poses, current tools/local frames and speed settings. Test IK failure before motion, cancellation while planning/waiting, pause/resume target stability, collision ownership, and final PC only after last sample.
5. Acceleration/rotation/CP behavior: verify actual motion profiles and orientation changes; publish supported semantics, not parsing-only support.
6. USB soak independently: stable session, reconnect/disconnect cancellation and stale peer rejection; language VM does not change packet transport or ownership.

Each stage runs focused host tests and the applicable existing protocol/runtime suites. Architecture inspection was read-only; implementation subsequently received an explicit single-worker Gradle test/build lane. Hardware remains outside this agent's scope. Required executable cases include an infinite no-wait loop that returns control within one quantum; two tasks each getting a turn; a stop after the first quantum; false first pre-test and one-iteration post-test loops; nested Exit; invalid jump targets; dynamic motion following changed numeric input; atomic Out failure and reserved gripper overlap.

## Stage 1 implemented boundary

`JumpTo`/`BranchTo` use absolute validated instruction indexes. `TaskExecutionBudget` is evaluation-local, per task, and shared through gripper reconciliation. Ownership checks scan the entire action list because a backedge can revisit an earlier output instruction.

The existing static For expander remains in use for compatible statically known Integer loops. Do/Loop, Exit Do/For and unresolved/Real For loops compile to a numeric/I/O-only `ActionBlock`; its targets relocate after final static path assembly, including nested conditional arms and repeated static calls. Runtime-loop functions accept assignments, conditions, constant-address I/O and constant-duration waits. They reject motion/configuration and calls in their bodies until the next stages. Ordinary static callers can call a runtime loop helper. For captures bound and step on entry, checks nonzero step at runtime, and leaves the final incremented counter.

Next-stage refinement: bounded inlining can supply ByVal parameters and function-name return slots before general frames. Each call site needs its own local namespace and reset instructions executed on every invocation, with argument expressions evaluated before callee locals reset. Recursion and ByRef remain explicit rejections until independently implemented. This must not be described as general call-frame support.

## Compiled-only object feasibility

Current Epson .obj bytes are not executable input to this source interpreter. Accept source uploads or an established authorized Epson execution/translation interface with a documented contract. Do not advertise compiled-only support without such an interface. Do not investigate, defeat, weaken or bypass cryptographic protections or protected encoding; stop that route if required. The source VM and USB stability work remain independently deliverable.
