# Runtime scalar function arguments and returns

## Implemented behavior

The numeric/I/O runtime source path accepts `Function name(parameters) As Integer/Real`, explicit/default scalar ByVal parameters, `Call name(arguments)`, nested function calls in numeric expressions, function-name return assignment, and `Exit Function`. Calls can appear inside dynamic loops and can suspend on existing constant-duration/input waits.

This is bounded call-site inlining, not general runtime call frames. Each inlined call site receives a separate local namespace. Local and return slots reset whenever execution reaches that call; arguments capture left-to-right before callee reset. Callee writes do not modify caller variables. Integer/Real parameter and return assignments use the existing checked types. Internal DOUBLE temporaries preserve values before parameter validation instead of rounding an invalid Integer argument into range.

Pure predicates retain one immutable I/O snapshot per branch instruction. Predicates containing function calls use ordered captures around those calls and retain the existing eager And/Or semantics. Out arguments now split on balanced top-level commas, so `Out 9, add(1,2)` parses correctly.

The controller's current native start API has no argument payload. It explicitly rejects direct starts of parameterized functions; call them from a no-argument entry function.

## Bounds and unsupported forms

- At most 32 parameters and 32 call levels; recursion and ByRef reject before execution.
- At most 4096 emitted actions per runtime function and 16384 aggregate runtime actions during compilation.
- A separate shared 16384 expansion-visit budget counts every function entry and source statement, including empty functions. This closes zero-action exponential fanout that an emitted-action limit alone cannot constrain.
- Existing source budgets remain: 4096 lines, 128 functions, 16 block nesting, bounded expressions and numeric storage, and cooperative 256-instruction execution quanta.
- Only scalar Integer/Real declarations and returns are added here. Arrays, globals, ByRef, recursion, general call frames, variable I/O addresses/wait durations, and motion/configuration inside runtime functions remain separate work.
- `Return expression` is not introduced: Epson Return is the GoSub form. Function returns use the documented function-name slot and Fend/Exit Function.

## Verification

The initial function suite reproduced three failures because these source forms were rejected. The implementation passed those cases: input-valued invocation arguments, repeated loop calls with fresh locals, caller/callee isolation, nested returns with early Exit Function, and a suspended callee retaining its captured argument.

Additional regressions cover nested calls in Out, eager ordered predicate side effects, exact pre-conversion Integer validation, parameterized entry rejection, pure-predicate snapshot atomicity under single stepping, undefined/void/recursive/ByRef/arity rejection, and empty-function fanout rejection. The checked-in `tools/protocol/examples/UsbFunctionCalls.prg` is read directly by an acceptance test and finishes with output byte 52 and the expected accumulated total.

Final combined verification: 1014 tests, 1013 passed, one skipped, zero failures/errors; `:app:assembleDebug` succeeded. Frozen APK: `.work/runtime-functions-motion-validated.apk`, SHA-256 `7852DF0EF93F522C968763DEB98D3848214FB70DC90B49085D32DC7944DD4E9A`. This includes the latest guarded motion fixture, quantization test, overflow checks, and native I/O inventory tests. No hardware was operated by this implementation agent.
