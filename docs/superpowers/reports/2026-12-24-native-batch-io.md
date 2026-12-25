# Native byte-batch I/O evidence

2026-12-24. Installed x86 Epson COM client connected only to our owned synthetic
`127.0.0.1:11101` listener. No physical/reference controller, active RC+ GUI,
project, authentication operation, or cryptographic operation was involved.

## Measured request and response

`SpelGetIoIN(ByteNo, Count, out Value)` and `SpelGetIoOUT(...)` emitted opcode
`0x214`, declared length 0 and minimum body DWORD 0. For ByteNo 0, 1, 7 and
Count 1, 2, 8, the parameter was `(ByteNo << 16) | (selector << 8) | Count`,
where selector is 2 for input and 5 for output. Additional requests at ByteNo
0/511 and Count 255 confirmed the same packed fields. These observations do not
establish a physical controller's supported address range.

Controlled responses used opcode `0x215` and ascending payload bytes A1..A8:

| Response parameter | Declared payload bytes | Returned COM array |
| --- | --- | --- |
| 0 | 8 | Empty `System.Byte[]` |
| 1 | 1 | A1 |
| 2 | 2 | A1 A2 |
| 2 | 8 | A1 A2 |
| 8 | 8 | A1 A2 A3 A4 A5 A6 A7 A8 |

All calls returned status 0, rank-one arrays with lower bound 0. Response
parameter determined returned byte count independently of the requested count
in these bounded experiments. Short payloads retained the observed four-byte
wire minimum. No experiment supplied a count larger than its response payload.

This establishes an accepted response contract in the installed client, not a
claim that an arbitrary successful acknowledgement represents canonical runtime
state. Runtime integration must read its actual I/O snapshot, return exactly
the requested count, and reject invalid ranges or unavailable channels.

## Reproduction

Compile `tools/protocol/LoopbackBatchIoProbe.cs` as x86 with the installed
`C:/EpsonRC70/exe/Interop.WBProxy70Lib.dll` reference; vendor binaries are not
redistributed. The probe requires `--owned-loopback` and fixes its endpoint to
127.0.0.1:11101. It opens no project and performs only input/output batch reads.

```
python tools/protocol/run_loopback_batch_io_probe.py --probe <compiled-probe.exe> --output <new-evidence.json> --reply-count 2 --payload-length 8
```

The harness binds that address before launching the child, fails on an occupied
port, bounds socket/frame/child lifetimes, preserves existing evidence files,
and supplies the explicit experimental response. Retained private observations:
`.work/batch-io-reply-{0-8,1-1,2-2,2-8,8-8}.json`,
`.work/batch-limits-255.json`; retained harness replay:
`.work/batch-repro-2-8.json` (native exit 0, no fixture errors).

## Scope

This evidence covers byte input/output batch reads only. It does not establish
word batches, native write batches, channel-count discovery, or complete native
RC+ I/O Monitor behavior. Unsupported request forms must remain rejected.

## Runtime integration

`EpsonIoProtocol` now handles only the verified byte-read selectors 2 and 5 for
opcode 0x214. It validates zero request data, the minimum-body shape, a nonzero
byte count, and the simulator's byte ports 0..511 without allowing the range to
cross its end. The optional range callback rejects by default; no independent
single-bit read fallback can create a mixed snapshot. A callback result whose
length differs from Count is rejected rather than padded into apparent data.

`runtimeIoProtocol` checks that every requested bit belongs to the selected I/O
layout and captures one immutable `runtime.state.ioState` for the entire reply.
Each byte uses bit0 at port*8; input and output namespaces remain distinct. The
reply parameter and declared length both equal the requested count; only protocol
minimum-body padding is zero-filled. Reads do not dispatch runtime mutations.

`EpsonNativeBatchIoFixture` is a standalone test-classpath host with a private
SharedRuntime and known input/output patterns. `run_jvm_batch_io_probe.py` starts
that owned fixture and runs the COM probe with `--verify-runtime`, which checks
actual array lengths and every byte for IN/OUT at ports 0, 1, 7 and counts 1, 2, 8.
The fixture asserts the runtime state is unchanged. It never loads a project.

Before compilation of the implementation, the native acceptance probe failed
as intended: IN(0,1) returned diagnostic 4660/null and native exit 2. The fixture
exited 0 without mutation (`.work/native-batch-jvm-pre-green.json`). The two new
runtime unit regressions also failed on null responses before implementation.

### Verified integration result

Both focused JVM suites passed: `EpsonIoProtocolTest` 5/5 and
`EpsonRuntimeIoProtocolTest` 5/5. The latter includes byte/bit ordering, namespace
separation, final port511, maximum count255 ending at the final port, malformed
requests, partial-layout rejection, and no state mutation.

The native COM acceptance subsequently passed all 18 IN/OUT calls against the
actual Kotlin runtime: native exit0, fixture exit0, exact expected byte arrays,
and `RUNTIME_BATCH_READS_NO_MUTATION=true`. Evidence:
`.work/native-batch-jvm-green.json`. This is Windows COM-to-Kotlin acceptance;
Android USB and the complete native Monitor UI remain separate checks.

Android USB acceptance subsequently passed with APK70512aa6 on24December:
`UsbBatchIoStateProbe` read six two-byte ranges (IN/OUT ports0,8,9), checked
each byte against quiescent single-bit reads and exited0. Output9=52 matched
the completed runtime-loop task; Input8=1 matched the prepared source cell.
Evidence `.work/runtime-loops-android-batch.txt`. The RC+ GUI was disconnected
before this read-only probe, and only the owned USB/IP controller was present.
Complete native Monitor channel inventory/UI remains unverified.
