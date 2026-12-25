# Typed variable storage and global array integration

**Implemented source subset:** project-wide `Global Integer` and `Global Real` scalars and arrays with one to three dimensions, inclusive zero-based bounds, runtime indices, assignments, conditions, byte output, calls, and calculated motion operands. Module globals, local arrays, Preserve syntax/durable persistence, Redim, UBound and other typed source declarations remain unsupported. The broader type model described below is not a claim that those types are accepted in source.

## Verified language evidence

The installed Epson help was read from `.work/spel-help/Content/html/`:

- `cmd_global.htm`: globals can be used throughout a project; ordinary globals clear when a function is started from the Run/Operator window; Preserve retains values, including across controller power-off, and project changes clear them.
- `variables.htm`: function-local, program-module, and project-global namespaces are distinct; arrays have up to three dimensions and initialize to zero/empty; preserved variables clear when their type or number of dimensions changes.
- `cmd_integer.htm`, `cmd_real.htm`, `cmd_string.htm`, `cmd_redim.htm`: each dimension uses inclusive upper bounds, so an upper bound of zero allocates one element. Multidimensional element counts multiply `(upper + 1)` across dimensions. Numeric/string element budgets differ.
- `data_types.htm`: signed and unsigned integer widths, including Int64 and UInt64; Real is single precision, Double is double precision; strings contain at most 255 ASCII characters. Some help pages disagree about physical byte sizes, so the model makes no controller-memory-layout claim.

The lifecycle wording is specifically: “They are cleared whenever a function is started from the Run window or Operator window unless they are declared with the Preserve option.” Opening a window or project is not that event. ENTRY_POINT_START denotes this explicit function-start operation only; it must not be dispatched for ordinary task creation, function calls, pause/resume, or status queries. The verified native Run path is opcode 0x193 (SpelRunRemote for main); the separate 0x1c2 task-start path must not acquire an arbitrary global-reset side effect.

## Implemented API

`runtime/data/SpelValue.kt` defines exact integral values using BigInteger, floating values, booleans, and text. `SpelVariableType` checks Byte/UByte, Integer/Short/UShort, Long/Int32/UInt32, Int64/UInt64, Real, Double, Boolean, and String. Integer ranges are checked without conversion through Double. Real assignments normalize through Float32. Explicit assignments to floating types may round as expected for those types. Boolean and text assignments require their own typed values; no undocumented implicit conversion is assumed.

`SpelValue.toExactDouble()` is a bridge for the current numeric expression evaluator. It accepts exactly representable integral values and rejects precision loss. For example, 2^53 and 2^63 are representable; 2^53+1, maximum signed Int64, and maximum UInt64 cannot silently become different Double values. Future exact 64-bit arithmetic still needs a typed expression evaluator.

`SpelVariableStore(lifetime)` owns one immutable namespace:

- `declare(vararg SpelVariableDeclaration(name, type, upperBounds))` validates all names, ranks, products, duplicates, and aggregate budgets before allocating element lists.
- Empty bounds represent a scalar; one to three bounds represent an array. Names are ASCII identifiers of at most 32 characters, case-insensitive, and String names require the final `$`. Declaration bounds are copied and made unmodifiable.
- `read(name, indices)` checks exact rank and every inclusive bound.
- `write(name, value, indices)` and `writeAll(writes)` validate all addresses and typed values before creating a replacement snapshot. Batch duplicates have ordinary sequential last-write-wins behavior, but a later invalid write prevents publication of the entire batch.
- `reset(event)` makes lifecycle effects explicit. Resetting values retains the declaration schema; replacing a project's schema remains the coordinator's responsibility.

Element budgets per namespace are:

| Lifetime | Numeric/Boolean cells | String cells |
|---|---:|---:|
| LOCAL | 2,000 | 200 |
| GLOBAL | 100,000 | 10,000 |
| PRESERVED | 4,000 | 400 |

Scalars conservatively count as one cell. These budgets therefore bound aggregate storage, rather than allowing unlimited scalar allocations beside an array budget. Multiplication is guarded by division before multiplication; dimensions near Int.MAX_VALUE fail before allocation. A one-cell array is distinct from a scalar. Strings currently enforce seven-bit ASCII and 255 characters; extended code-page behavior has not been implemented.

| Reset event | LOCAL | GLOBAL | PRESERVED |
|---|---|---|---|
| FUNCTION_ENTRY | clear | retain | retain |
| ENTRY_POINT_START | clear | clear | retain |
| CONTROLLER_RESTART | clear | clear | retain |
| PROJECT_CHANGE | clear | clear | clear |

CONTROLLER_RESTART models a logical lifecycle transition only. No process restart, file write, SRAM access, or durable persistence happens automatically.

## Concrete integration sequence

1. Give the canonical runtime state one project-global namespace and one preserved namespace; give each function/call frame its own local namespace. Module variables need a separate program-file namespace and verified reset policy. Do not flatten globals into each task's copied numericValues map: that would produce stale cross-task reads and competing copies.
2. Compile variable references to explicit namespace/frame identifiers and index-expression ASTs. Preserve user names separately from the compiler's currently mangled function/call identifiers, which can exceed the model's 32-character source-name limit.
3. Evaluate every subscript and assignment expression once against one immutable runtime snapshot. Check that numeric subscripts are finite whole numbers before converting to Int. Use store read/write and publish the new canonical state atomically; a bad index/type/value should abort that action without changing I/O or the store.
4. For initial numeric integration, bridge only values accepted by toExactDouble. Do not advertise exact Int64/UInt64 source arithmetic until the expression evaluator can preserve it. String and Boolean expression/coercion rules require their own typed AST integration.
5. Trigger ordinary-global reset from the native Run/Operator entry-point lifecycle, not every internal task spawn or helper call. FUNCTION_ENTRY resets only the callee's local frame, never the caller's frame. Existing recursion, action, task, and source budgets must also bound the total number of simultaneously live namespaces.
6. Identify project/schema changes explicitly. Install new declarations when changing projects; do not mutate preserved data as a side effect of a read-only parser probe. Documented type/rank changes require clearing the affected preserved values. Redim and multidimensional Preserve-copy semantics need a separate verified implementation.
7. Add a bounded, validated snapshot format and atomic persistence integration before claiming Preserve survives app/process restart. The current immutable model supplies only logical retention.
8. Add source-to-runtime, cross-function/cross-task visibility, lifecycle, save/reload, and native Android/RC+ tests after wiring. Until then, these are data-model capabilities, not uploaded-source language support.

## Verification

`SpelVariableStoreTest` contains eleven focused cases covering inclusive three-dimensional addressing, scalar versus zero-bound arrays, atomic invalid batches, aggregate budgets, overflow-safe allocation, all integer range endpoints, exact Double bridging, Real rounding, strict Boolean/string typing, defensive shape copying, case-insensitive names, and lifecycle resets. Missing-API RED was observed before implementation. The model eleven tests and three paging tests passed. Source acceptance was first observed RED before wiring; the initial integrated full suite passed. Review regressions reproduced mutable-list aliasing and tab-header Global placement before fixes. Final full-suite/APK build succeeded: 1058 tests, 1057 passed, one skipped, zero failures/errors. This includes eleven source cases, four canonical-global cases, three paging cases and two exact guarded USB examples. `git diff --check` passed.


## Executable first-cut integration

The canonical `TaskRuntimeState.globalVariables` owns the project store. Task load/start, evaluation, single step, conditions, byte output, motion configuration and deferred planning all use this store; values are not copied into per-task locals. Two waiting tasks demonstrate that later reads see earlier writes while retained snapshots remain unchanged.

`Global Integer` uses signed 16-bit whole values; `Global Real` normalizes to Float32. Source declaration dimensions are constant non-negative upper bounds; indices are finite whole numbers checked at execution time. Up to three dimensions and the existing aggregate numeric-cell budget are enforced before allocation. Source declarations count toward the existing 4096-line source budget. Function-local Global declarations are rejected using the same whitespace grammar as function headers. Loading canonical actions recursively snapshots numeric expressions, conditions and subscript lists.

The verified native Run opcode 0x193 explicitly resets ordinary globals when starting main. Named TaskStart 0x1c2 retains them. Closing/reopening unchanged source does not reset them. An exact length-delimited project-content identity is computed with the established SHA-256 library; it is a compact identity, not a cryptographic security mechanism. A changed project gets a new schema on its next valid start. Open/compile is read-only with respect to runtime state. Global installation accompanies successful task load/reload and is rejected while other tasks are active. Preserve and durable process lifetime are not implemented.

Indices and expression operands are captured left-to-right across function calls. Array target indices are captured before RHS function calls; bounds/type validation and publication happen at the final write. **Atomicity covers that individual store write, not a whole source statement including earlier function calls.** If an RHS function changes an output and the eventual target index is invalid, its prior output effect remains; the write aborts and following instructions do not execute. This deterministic subset policy is tested, but the corresponding Epson side-effect evaluation order has not yet been independently verified.

`SpelValuePages` stores immutable 256-cell pages. An update copies only touched pages plus the page-index list (391 references for the largest 100000-cell array), rather than cloning 100000 cells per assignment. Structural-sharing tests check page identity, immutable publication, invalid batches and retained snapshots. The namespace map itself still has copy-on-write cost proportional to the number of separately declared variables; source-line and declaration budgets bound it.

Host acceptance uses the exact `UsbGlobalArrayRoute.prg` and `UsbArrayBoundsGuard.prg` fixtures. The positive fixture shares global route arrays through two helpers, visits four calculated joint poses and returns to its first pose with output byte9=52. The negative fixture leaves byte9=2, aborts an out-of-range write and never executes its following motion. Both run with the school gripper mounted and collision protection enabled, starting at zero joints with an otherwise empty workcell. Android/RC+ validation is tracked separately by the root agent.


## Actual Android acceptance, 20:32

Implementation 6d4e6bd APK installed using fast ADB (1.328s overall, remote hash
matched). RC+ compiled/loaded the positive fixture over USB. Run 20:28:14-20:28:58
included Pause/Continue. Two Android observations retained identical joints
(22.1,-19.0,34.0,23.1,27.1,-18.1), then returned to (20,-20,35,20,25,-15).
Native RC+ Monitor verified byte9=52 and word4=13312. This fixture initializes
counters explicitly; native Run reset is covered by host tests rather than
independently isolated by this hardware fixture.

Negative fixture compiled 20:30:04, ran 20:30:28: byte9=2, unchanged Android pose,
no following GO and no active task. Monitor briefly displayed Not Responding,
then recovered without intervention. Positive fixture restored and successfully
compiled/loaded at 20:31:24, not rerun. Only owned RAUsbLab was modified.

An earlier attempt at 20:22 was interrupted by USB reset and is not counted as
passing. adbd logged Connection reset by peer, DISCONNECTED then CONFIGURED;
charging remained reported. Evidence cannot distinguish cable/port/driver cause.
Bridge recovery and RC+ reconnect preserved pose without app restart or task
replay. Overall USB stability remains open despite the subsequent passing run.
