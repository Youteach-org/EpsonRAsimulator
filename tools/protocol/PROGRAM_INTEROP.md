# Native source-program interoperability test

`run_jvm_program_probe.py` verifies the installed Epson COM client against the
same Kotlin controller/runtime used by Android. This is not a full RC+ GUI test.

Build the Kotlin main and unit-test classes, then compile
`LoopbackNegotiationProbe.cs` as x86 with `/link:<Interop.WBProxy70Lib.dll>`.
For file-only mode also compile `JvmProtocolProbe.java`.

Run from the repository with:

```text
python tools/protocol/run_jvm_program_probe.py --java <java.exe> --classpath <main-classes;test-classes;kotlin-stdlib.jar> --probe <LoopbackNegotiationProbe.exe> --mode program --output <evidence.json>
```

The script generates its own `.work/NativeProgramProbe.prg`, including padding
to exercise multiple transfer blocks. It runs only on loopback ports 11001 and
11003, with bounded lifetimes. It does not launch the user's RC+ GUI or project.
The program switches simulated output 73 on, calls a waiting function, then
switches it off. The native client opens, starts, halts, resumes, observes actual
completion, starts again and aborts. The host separately verifies exact received
bytes and real runtime I/O/task transitions. Any missing proof fails the script.

## Implemented scope

- Atomic in-memory file imports: at most 1 MiB/file, 64 files and 4 MiB total.
  No controller path is resolved on Windows or Android's filesystem. Files are
  volatile for the app session. Disconnect discards incomplete transfers.
- An independent source subset: `Function`/`Fend`, `Call` without arguments,
  `Wait`, `Wait Sw(n) = On/Off`, `Speed 1..100`, `On`/`Off`, local Integer/Real,
  arithmetic, bounded For/Next and six-axis `Go JA(...)` / `Go XY(...)`.
  Speed changes carry through no-argument calls,
  including helpers containing only Speed. Configuration-only entry points reject.
- The controller validates all `.prg` sources before opening; unsupported syntax,
  recursive calls, invalid joint values and excessive expansion reject the open.
- Motion uses the existing runtime's trajectories, ownership and collision checks.
  Native start success means accepted start; actual status indicates completion.
- Halt/resume/abort apply only to the requesting session's task. Disconnect stops
  that task without clearing a latched collision. Abort does not reset outputs.

This does not implement compiled `.obj` execution, project manifests/identity,
branches, general runtime expressions, point tables/tool selection, linear Move,
motor/power commands, or the complete controller configuration. Source files must
be supplied; a compiled-only project cannot run. Do not treat this test as proof
that arbitrary existing SPEL+ programs or the full RC+ interface work.

## USB runtime verification

`EpsonUsbRuntimeFixture` on the test classpath hosts the real runtime on loopback
11002 for the signed USB/IP exporter. Its optional argument is lifetime in seconds
(1..3600, default 900). It prints actual joint values and motion ownership; runtime
tick failures terminate the fixture. RC+ selects its USB profile. GUI literal
`Print 123` and `Go JA(5,-5,10,5,5,10)` have been verified through this path.

`UsbSourceProgramProbe.cs` is a separate x86 native USB lifecycle probe. Before
running, verify the only present Epson USB controller is the owned USB/IP device,
disconnect the GUI, and detach/reimport that virtual port for a fresh session.
Never run it with a physical controller attached. Compile with the installed Epson
interop and run `--isolated-usb-lab` with a 20-second external timeout. It checks
the simulator model/serial before writing its own `.work/UsbProgramProbe.prg` and
transferring it. It finds the source task by name because earlier manual motions
can occupy preceding task slots. Successful native execution does not verify the
GUI Run window or compiled-project downloads by itself. The Android-backed path remains
unverified while ADB is unavailable.

The separate GUI `RAUsbLab` test now completes build/project download and starts
`main` from the Run window with actual joint motion on the Windows fixture.
8C returns 82-byte 8D metadata only for committed files (1103 when absent),
preserving uploaded attributes, size, checksum and timestamps across sessions.
193 parameter 0 maps to source `main`; other numbered entries are rejected.
The GUI transfers .obj files but execution still requires supported .prg source.
GUI task notifications, speed/power and pause/stop behavior remain unverified.

The same GUI build/download/main sequence is now verified on SM-T970 Android 13,
with RC+ on USB and the adapter forwarding through ADB to the Android server.
Android displayed the exact target [5,-5,10,5,5,10] after main started from RC+.
An Android-only three-second idle cutoff was reproduced and fixed by configuring
a bounded five-minute wait before RC+ connects. All four Epson connection
instrumentation tests pass on-device. This does not expand the source subset.

## RC+ GUI controls on Android (latest: 2026-12-20)

The source scope above now includes Speed and input waits. RC+ Pause, Continue,
Stop and the pre-run speed factor were exercised through its USB profile on
SM-T970, using the signed Windows USB/IP adapter and ADB cable to Android.
No Windows runtime executed the acceptance program.

Use [UsbMultiDestination.prg](examples/UsbMultiDestination.prg) in an isolated C4
project. It calls a subroutine, checks input 7 is off, changes all six joints
through two distinct destinations, waits and returns to zero at a different
speed. Outputs 73/74 mark running/completed. In Android, input waits use the
shared simulated input state; Epson I/O monitor writes are not implemented.

Pause froze all six displayed joint values; Continue resumed and finished at
zero. The first Stop test exposed a missing AbortAll(1) mode. After correction,
Stop left the first destination unchanged beyond the remaining cycle duration,
did not execute the second/return destinations, and RC+ enabled Start again.

Speed is an approximate simulator motion-duration scale, not Epson servo timing:
the source Speed and GUI factor multiply, each 1..100, on the baseline 2-second
joint move (subject to runtime trajectory limits). Waits are not scaled. GUI
factor changes are accepted only with no active task, matching the tested Run
window. Direct command-window Go retains its existing duration. The later grid
increment below extends source expressions and Cartesian Go. Motor/power, linear
Move and compiled-only programs remain unsupported.

Details: [acceptance report](../../docs/superpowers/reports/2026-12-20-android-task-controls.md).

## Variables, loops and Cartesian grid (latest)

[UsbInspectionGrid.prg](examples/UsbInspectionGrid.prg) was compiled, transferred
and started from the RC+ GUI USB connection on Android. Two nested loops calculate
six 10 mm-spaced inspection destinations, preserving tool orientation. Output 73
is pulsed at each destination and 74 marks completion in the simulated runtime.
This is an inspection-position sequence, not object pickup or a physical sensor.

Supported deterministic source subset:

- Function-local Integer and Real declarations at the beginning of the function;
  assignment, numeric literals, parentheses, unary signs and `+ - * /` precedence.
  Names are case-insensitive; locals initialize to zero on each invocation.
- Integer values must be integral and within -32768..32767; implicit fractional
  conversion is deliberately rejected. Real assignments narrow to finite Float.
  No global variables, arrays, parameters or input-dependent arithmetic.
- Integer `For counter = start To end [Step step]` / `Next [counter]`, including
  nested and descending loops. End and step are evaluated once; zero step rejects.
  Source expansion is bounded to 16384 visits and 4096 emitted instructions.
  All original call graphs are validated, including zero-iteration loop bodies.
- `Go XY(x,y,z,u,v,w)` requires six coordinates in the simulator Z-up base frame,
  millimetres and degrees, with rotation Rz(u)*Ry(v)*Rx(w). It uses the currently
  mounted simulator tool. It is joint-interpolated point-to-point positioning,
  **not linear Move**, and is not calibrated to physical Epson base/tool frames.
- At start, at most 32 Cartesian endpoints are solved from the current pose and
  preceding targets. Failed IK rejects before task/I/O mutation. Collision checks
  still run during motion; no endpoint solver guarantees a collision-free path.

Locals and loops are expanded before execution; this is not a general SPEL VM.
The GUI still transfers .obj files, but Android executes supported .prg source.
See [grid acceptance](../../docs/superpowers/reports/2026-12-20-android-grid.md).
