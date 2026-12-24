# Isolated single-bit I/O compatibility evidence

Date: 2026-12-24. Scope: installed Epson COM client against an owned mock TCP
endpoint on `127.0.0.1:11101`. No physical controller, active RC+ GUI connection,
user project, authentication mechanism or cryptographic operation was involved.
A new COM object selected this explicit loopback endpoint and was disconnected
and released after each bounded probe.

## Observed request shapes

The probe called each method with addresses 0, 7 and 8. Every request initially
received the existing diagnostic failure 4660, so this stage established request
shapes without claiming implementation success.

| COM method | Opcode | Parameter | Minimum body DWORD |
| --- | --- | --- | --- |
| `SpelGetIoBit(bit, out value)` | `0x212` | `(bit << 16) | 2` | 0 |
| `SpelGetIoOPort(bit, out value)` | `0x212` | `(bit << 16) | 5` | 0 |
| `SpelSetIoBit(bit, value)` | `0x216` | `(bit << 16) | 0x501` | `0x80000000` for On, 0 for Off |
| `SpelSetIoSW(bit, value)` | `0x216` | `(bit << 16) | 0x201` | `0x80000000` for On, 0 for Off |

All listed requests declared length zero and carried the protocol's four-byte
minimum body. Input and output namespaces are distinct. The native method names
are recorded in the earlier installed-interop inventory and the new request log.
Byte-array calls `SpelGetIoIN/OUT` produced `0x214`; their responses and batch
semantics were not established and are intentionally not implemented.

## Accepted response semantics

Separate controlled response experiments established:

- `0x213`, parameter 0, declared length 0, body DWORD 1 returned COM success and
  value 1 from both read methods for addresses 0, 7 and 8.
- The same response with body DWORD 0 returned success and value 0.
- Changing only response parameter to 1 or `0x80000000` did not change the read
  value: it remained the body DWORD.
- Body DWORD `0x80000000` returned the signed integer -2147483648, confirming the
  read value is copied from the body rather than decoded using the write encoding.
  The simulator therefore emits canonical 0/1 for reads.
- Standard acknowledgement `0x65`, parameter 0, length 0, body DWORD `0x216`
  returned success from the observed input/output single-bit write methods.

Private local experiment artifacts are `.work/IoRequestProbe.cs`,
`.work/io-request-probe.json`, `.work/io-reply-*.json`, and their bounded Python
harnesses. They contain only this owned endpoint's synthetic requests and results.

## Reproducible native check

Original probe and fixture sources are retained in `tools/protocol/LoopbackIoProbe.cs`
and `tools/protocol/run_loopback_io_probe.py`. Compile the C# file as x86 using the
installed interop reference (do not copy vendor assemblies into the repository):

```powershell
& <framework-csc.exe> /nologo /platform:x86 /out:<absolute-probe.exe> /link:<installed-Interop.WBProxy70Lib.dll> <absolute-LoopbackIoProbe.cs>
python tools/protocol/run_loopback_io_probe.py --probe <absolute-probe.exe> --output .work/new-io-evidence.json
```

The runner binds only loopback port 11101, rejects unexpected protocol requests,
limits process/socket lifetime, and refuses to overwrite evidence. It validates
input/output isolation and On/Off round trips at bits 0, 7 and 8. This run passed
with native exit code 0 and no fixture errors on 2026-12-24. It exercises the
synthetic schema fixture, not the Kotlin/Android runtime; runtime integration has
separate tests. No active RC+ connection or project was changed.

## Implemented boundary and integration

`EpsonIoProtocol` recognizes only `0x212` and `0x216`. It validates minimum-body
shape, selector, canonical write encoding and the simulator's 0..4095 address
range before invoking callbacks. Unknown opcodes return null for existing
routing; recognized malformed requests produce diagnostic 4660 without mutation.
A null read or false write callback also produces a rejection. Acknowledgement
must mean the canonical runtime accepted the change, not merely that it was queued.

Invoke `respond` on the same runtime owner thread as the other mutable services,
before the generic unsupported-command fallback. Inject callbacks reading
`IoRuntime.input/output(runtime.state.ioState, DigitalIoAddress(address))` and
writing via `RuntimeCommand.SetDigitalInput/SetDigitalOutput`. Translate an
expected ownership/range rejection into false. Preserve the existing collision,
training ownership and scene reconciliation rules; never update a second I/O map.
Output 0 is the default training gripper close output, but the active tool's
configured mapping remains authoritative. An accepted write to that active
gripper output starts the simulation clock, matching the existing UI behavior.
Other I/O writes do not wake the clock; rejected writes do not wake it either.
The acknowledgement confirms the applied output, not completed jaw travel.

This increment does not establish RC+ I/O Monitor inventory, batch polling,
labels, GUI writes or full-window acceptance. A successful single-bit native
probe does not prove those broader services. Program `On/Off` and `Wait Sw`
already operate on canonical runtime I/O independently of the monitor.
