# Compiled-object and native batch I/O feasibility

Date: 2026-12-24. Read-only review of repository source, existing local interop
inventory, and extracted installed Epson RC+ 7.0 help. No controller calls,
UI changes, execution probes, or protocol implementations were performed.

## Compiled-only projects

**Current hard gap:** uploading an Epson `.obj` does not execute it. In
`EpsonSourceProgramController.kt`, `compile` selects `.prg` files and requires a
nonempty source set; its class contract explicitly excludes object interpretation.
Existing transfer acceptance in `tools/protocol/PROGRAM_INTEROP.md` likewise
separates uploaded objects from execution of supported source.

Only the first 32 bytes of the owned lab fixtures
`.work/rcplus-usb-projects/RAUsbLab/Main.obj` and `RAUsbLab.obj` were read. Both
2536-byte files begin with ASCII `OBJ 0200,LM:` followed by a timestamp. This
identifies a vendor object header; it does not establish an instruction set,
section layout, linking rules, execution semantics, or whether payload protection
exists. No payload decoding, protection analysis, or reconstruction was attempted.

The installed help documents the producer/consumer workflow, not an object-format
specification:

- `spel_overview.htm`: ASCII SPEL+ source is compiled to executable objects and
  runs in the controller.
- `project_build_cmd.htm`: Build compiles changed source, links other objects,
  and sends resulting files to the controller.
- `vbg_BuildProject.htm`: the official .NET Spel API builds the `.sprj` named by
  `Project`; `vbg_Start.htm` starts main/main1..main7 through program numbers 0..7.
- `Simulator_VirtualController.htm`: Epson's simulator executes programs using
  an Epson virtual controller with its own robot/layout configuration.
- `VBG_Introduction.htm`: RC+ API is an Epson option for .NET applications, also
  providing a LabVIEW library. This is not documentation of an embeddable Android
  object interpreter.

No executable format, VM instruction specification, or Android runtime SDK was
found in the reviewed help and installed API example material. This is a bounded
search result, not a claim that no vendor specification exists. The evidenced
vendor path is RC+ Build/Start with its controller or virtual controller; that
would be a separate Windows execution architecture, not native Android `.obj`
compatibility. Native support needs a vendor specification/supported runtime
integration. Supported `.prg` remains this application's execution input.

## Native I/O Monitor batch

Existing local `.work/com-methods.txt` records these installed interop signatures:

```
Int32 SpelGetIoIN(Int32 ByteNo, Int32 Count, System.Object ByRef Value)
Int32 SpelGetIoOUT(Int32 ByteNo, Int32 Count, System.Object ByRef Value)
Int32 SpelGetIoINW(Int32 WordNo, Int32 Count, System.Object ByRef Value)
Int32 SpelGetIoOUTW(Int32 WordNo, Int32 Count, System.Object ByRef Value)
Int32 SpelGetAllIo(System.Object ByRef InAllData, System.Object ByRef OutAllData)
```

These signatures establish method parameter types, not the returned object's
array element type, array bounds, response opcode, byte ordering, count encoding,
or native Monitor channel configuration. No `SpelGetIoIN/OUT` wire specification
was found in the reviewed installed help/API examples.

Public-facing Spel API help documents scalar `In(port)` as an integer 0..255,
`Out(port)` as a byte read/write, and `InW(port)` as an integer 0..65535
(`vbg_In.htm`, `vbg_Out.htm`, `vbg_InW.htm`). These scalar contracts do not define
the COM batch response format. `Simulator_RestrictionExecution.htm` documents
virtual I/O and Monitor input editing for Epson's own virtual controller; it does
not establish compatibility for this application's native Monitor endpoint.

The existing [single-bit evidence](2026-12-24-native-bit-io.md) records batch
request opcode `0x214` but explicitly leaves response/batch semantics unestablished.
`EpsonIoProtocolTest.kt` still checks that this opcode is unsupported. Native batch
support remains a hard evidence gap; no response bytes or successful handlers
were invented during this review.

## Evidence locations

Installed help source: `C:/EpsonRC70/help/english/erc70e.chm`; the named topics
above were read from its existing extraction at
`.work/spel-help/Content/html/`. Installed API examples searched:
`C:/EpsonRC70/API/`. Vendor binaries, help text, and private fixtures were not
copied into this report or added to source control.

## Subsequent isolated interoperability evidence

After this read-only review, separately authorized synthetic loopback experiments
established an accepted byte-batch response contract in the installed COM client.
See [native byte-batch evidence](2026-12-24-native-batch-io.md). This narrows the
batch response gap; it does not establish complete native Monitor behavior or
change the compiled-object finding above.
