# Runtime Loops Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Execute runtime Do/Loop and dynamic For/Next without source unrolling or unbounded coordinator work.

**Architecture:** Add an execution quantum before backward control flow. Compile structured loop markers through the existing source pipeline, resolve branch labels after final action emission, and keep existing relative jumps unchanged. Initial loop bodies accept only actions whose semantics are already evaluated at runtime; runtime motion/configuration follows the separate VM stage.

**Tech Stack:** Kotlin pure reducers; existing host JVM tests and protocol source fixtures.

**Spec:** `docs/superpowers/specs/2026-12-24-runtime-vm-design.md`

## Global Constraints

- Do not edit runtime files until the Out runtime agent hands them off; do not edit parser/controller until root hands them off.
- No hardware, Gradle, transport changes, cryptanalysis or protected object decoding.
- 256 executed instructions per task per evaluation; retain 4096 compiled instruction limit and expression budgets.
- Existing static program and source behavior remains covered by its current tests.
- Do not claim arbitrary runtime loop motion until runtime planning is implemented.

## Review Focus

- Infinite no-wait loops must yield and stop promptly.
- A satisfied gripper or repeated reconciliation must not reset the same evaluation's quantum indefinitely.
- Expressions reading Sw/In must be evaluated after each loop backedge, not frozen at upload.
- Branch targets must refer to final instruction positions despite conditional expansion and inlined calls.
- Unsupported body configuration/motion must fail explicitly at open, not reuse a stale seed or silently freeze changed variables.

## Files and responsibilities

All Kotlin paths below are relative to `app/src/main/java/mx/youteachtk/epsonrasimulator/`; tests use the corresponding package beneath `app/src/test/java/`.

- `runtime/task/TaskModels.kt`: JumpTo/BranchTo and validated absolute targets; optional execution result budget metadata.
- `runtime/task/TaskRuntime.kt`: budget-aware canonical evaluation and single-step/backward PC behavior.
- `runtime/motion/TrainingMotionRuntime.kt`: propagate reconciliation budget through satisfied-gripper recursion.
- `epson/protocol/EpsonStructuredSource.kt`: parse Do/Loop, Exit Do/For, dynamic For metadata and emit structured loop markers, without body expansion.
- `epson/protocol/EpsonSourceProgramController.kt`: represent loops during compile; resolve labels only after final actions have been emitted; reject unsupported loop-body planning constructs explicitly.
- `runtime/task/TaskRuntimeLoopTest.kt` (new): budget, target, lifecycle and single-step tests.
- `epson/protocol/EpsonRuntimeLoopTest.kt` (new): uploaded source loop semantics, sensor changes and fail-closed cases.

## Task 1: Cooperative execution before backward branches

**Interfaces:** Keep `TaskRuntime.evaluate(state, ioState, timeMillis)` public contract compatible. Introduce internal budget parameter/result or one evaluation-local budget object that is never persisted into immutable domain state. Count every executed canonical instruction, including zero-duration waits and output actions. Exhaustion preserves RUNNING; blocked actions preserve WAITING.

- [ ] Add focused tests with >256 immediate actions asserting execution stops at quantum and resumes at next PC with exact I/O state.
- [ ] Run focused test through the existing non-Gradle host harness; confirm failure before implementation.
- [ ] Implement quantum in canonical evaluate, preserving breakpoint suppression and single-step semantics. Ensure task order provides each task a quantum.
- [ ] Pass remaining budget across TrainingMotionRuntime evaluate recursion. Test many already-satisfied gripper actions and multiple runnable tasks.
- [ ] Run existing TaskRuntime and lifecycle tests plus new budget cases. Review diff without committing unrelated work.

## Task 2: Validated backward control flow

**Interfaces:** `SimAction.JumpTo(targetIndex: Int, sourceRange: SourceRange? = null)` and `BranchTo(condition: DigitalInputCondition, falseTargetIndex: Int, sourceRange: SourceRange? = null)`. Targets lie in `0..actions.size`; old relative skip validation remains unchanged. Both new actions are canonical-only.

- [ ] Test backward counter loop, infinite self-jump yielding at 256, out-of-range target rejection, false branch to end, breakpoint re-entry and stop after first quantum.
- [ ] Add actions to TaskProgram validation, legacy rejection, currentWaitIsSatisfied, executeCanonicalActionOnce and evaluateCanonicalTask exhaustive whens.
- [ ] Ensure numeric predicate failure becomes ABORTED with failureMessage and no partially updated I/O.
- [ ] Run focused runtime suites, including existing Out numeric failure and ownership tests after handoff.

## Task 3: Structured runtime loops in uploaded source

**Interfaces:** Preserve `EpsonStructuredSource.expand(snapshot): Expanded`. Add typed loop descriptors to Expanded and unforgeable internal markers emitted only after source parsing. `Instruction`/`Step` gain structured loop forms. Final resolver maintains lexical loop labels and patches absolute targets after body actions are emitted; never calculate PCs from source line counts.

- [ ] Test Do While, Do Until, Loop While, Loop Until, unconditional Do/Loop and nested Exit Do. A sensor changed after one quantum must change the next condition result.
- [ ] Parse matching terminators and exits with a bounded lexical stack. Reject combined pre/post conditions if not supported and report malformed nesting.
- [ ] Initially support runtime numeric assignments, If, Out/On/Off and waits with already supported static address/duration semantics in loop bodies. Reject motion/configuration that depends on iteration until runtime motion stage; do not silently use static folding.
- [ ] Stop conditional tail duplication inside loop compilation: compile each arm once with labels, then a single common continuation. Keep the old resolver for static programs if necessary to minimize changes.
- [ ] Compile For initial value, hidden bound/step cells, sign-aware condition, body, checked increment and backedge; zero Step fails before entering. Preserve final incremented counter. Record bound/step capture subset explicitly until verified against controller semantics.
- [ ] Test variable/sensor bounds, ascending/descending/zero-trip loops, step zero, overflow, nested loops, Exit For and invalid called function even in unreachable body.
- [ ] Run focused source/runtime host suites and existing uploaded motion regression tests. Document remaining runtime-motion limitation accurately.

## Task 4: Integration handoff

- [ ] Review parser/runtime Out changes independently after both owners finish.
- [ ] Verify loop backedges cannot repeat partial byte writes or escape reserved gripper-output checks.
- [ ] Report exact completed cases and remaining VM stages to root; continue with frame/runtime-motion work only after file ownership is assigned.
