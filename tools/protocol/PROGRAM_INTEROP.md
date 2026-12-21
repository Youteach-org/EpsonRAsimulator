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
  literal `Wait`, literal `On`/`Off`, and literal six-axis `Go JA(...)`.
- The controller validates all `.prg` sources before opening; unsupported syntax,
  recursive calls, invalid joint values and excessive expansion reject the open.
- Motion uses the existing runtime's trajectories, ownership and collision checks.
  Native start success means accepted start; actual status indicates completion.
- Halt/resume/abort apply only to the requesting session's task. Disconnect stops
  that task without clearing a latched collision. Abort does not reset outputs.

This does not implement compiled `.obj` execution, project manifests/identity,
variables, branches, loops, Cartesian movement, points/tools, motor/power commands,
or the complete hardware/pose/bootstrap required by the GUI. Source files must
be supplied; a compiled-only project cannot run. Do not treat this test as proof
that arbitrary existing SPEL+ programs or the full RC+ interface work.
