# Native I/O Monitor whole-snapshot evidence

2026-12-24. Actual RC+ Monitor opened with only placeholder bit 0 rows. Android's
owned connection log repeatedly showed opcode 0x21e, selectors 1/2, rejected with
0x66 (`.work/native-monitor-android-log.xml`). No GUI or hardware actions were
performed by this investigation; root owns that acceptance session.

## Isolated native contract

A separately instantiated installed x86 Epson COM client selected only our owned
127.0.0.1:11101 endpoint. `SpelGetAllIo(out input,out output)` sends 0x21e parameter 2;
`SpelGetAllMemio(out memory)` sends 0x21e parameter 1. Both have declared length 0
and a zero minimum-body DWORD. Unsupported synthetic replies first returned 4660,
establishing the actual request mapping without guessing from opcode numbering.

Controlled 0x21f responses establish this accepted contract:

- Response parameter high WORD counts input bytes; low WORD counts output bytes.
- Payload concatenates input bytes followed by output bytes.
- The client returns zero-based rank-one `System.Int32[]` arrays. DWORD values
  are little-endian; each array length is its byte count divided by 4.
- The memory getter reads the high-WORD byte count and leading payload as its
  independent memory-I/O namespace.

Observed combinations with payload bytes A1,A2,...:

| Input bytes | Output bytes | Standard arrays | Memory array in same synthetic response |
| --- | --- | --- | --- |
| 4 | 4 | 1 input DWORD, 1 output DWORD | 1 DWORD |
| 8 | 4 | 2 input DWORDs, 1 output DWORD | 2 DWORDs |
| 0 | 8 | Empty input, 2 output DWORDs | Empty |
| 0 | 0 | Both empty | Empty |

For 4+4, the returned values were input 0xA4A3A2A1 and output 0xA8A7A6A5,
represented as signed integers by COM. Empty response parameter 0, length 0 and
minimum four-byte zero body returned success with empty arrays. No malformed
count exceeding available payload was supplied.

## Implementation boundary

`EpsonIoProtocol` handles only selectors 1/2 for 0x21e. It rejects nonzero request
data, malformed lengths, unavailable snapshots and unknown selectors. A single
`runtime.state.ioState` supplies both standard namespaces. Default simulator
layout has 4096 input bits and 4096 output bits, encoded as 512 bytes each, response
parameter 0x02000200 and payload length 1024. These are simulated logical channels,
not a claim about physical controller boards.

Restricted layouts must start at bit 0 and contain complete DWORDs (or be empty).
A partial DWORD or missing prefix is rejected instead of inventing unavailable
channels. Snapshot callback data is also bounded to 512 bytes per namespace and
complete DWORDs. No writes, task execution, clock advancement or I/O mutation
occur in snapshot polling.

Selector 1 reports **zero memory-I/O channels**. The canonical runtime has no
MemIo namespace; this is an empty inventory, not a fictitious 4096-bit memory bank
filled with zero. Standard input/output bits remain entirely separate.

## Reproduction and validation

Original probe: `tools/protocol/LoopbackAllIoProbe.cs`, compiled x86 against the
installed interop reference. It requires `--owned-loopback`; `--verify-runtime`
checks all 128 DWORDs in each standard array against the private Kotlin fixture's
known patterns and requires empty memory inventory.

Synthetic observer:

```
python tools/protocol/run_loopback_all_io_probe.py --probe <exe> --output <new.json> --input-bytes 8 --output-bytes 4 --memory-bytes 0
```

The harness binds its endpoint before launching the child, refuses occupied ports
and existing evidence paths, bounds byte counts/frame/socket/process lifetimes,
and never selects a USB endpoint, reference controller or project.

Actual Kotlin runtime acceptance uses the existing
`run_jvm_batch_io_probe.py` with `LoopbackAllIoProbe.exe`; its owned test-classpath
fixture seeds canonical state and checks that state remains unchanged. Before
the implementation, this acceptance failed correctly: GetAllIo 4660/null, native
exit 2, fixture exit 0 (`.work/native-all-io-jvm-red.json`).

Private controlled observations: `.work/all-io-request.json`,
`.work/all-io-reply-4-4-packed.json`, `.work/all-io-reply-8-4-packed.json`,
`.work/all-io-reply-0-8-packed.json`, `.work/all-io-reply-0-0.json`, and
`.work/all-io-repro-8-4.json`. Native Monitor GUI acceptance remains root's
separate Android USB test after building and installing this change.

### Verified host result

`EpsonAllIoProtocolTest` passed all 4 regressions: exact canonical DWORD contents
and counts, asymmetric layouts, empty memory inventory, and malformed-request
rejection without mutation. The actual installed COM-to-Kotlin acceptance then
passed: each standard array contained 128 DWORDs, all 512 bytes per namespace
matched seeded canonical state, and memory inventory was empty. Native exit 0,
fixture exit 0, and unchanged runtime state are recorded in
`.work/native-all-io-jvm-green.json`.

The prior 18-case native byte-batch acceptance also passed after this change
(`.work/native-batch-after-snapshot.json`), covering the shared byte-packing
refactor. The Python protocol suite passed 12 tests. These host checks do not
replace Android installation and real Monitor GUI acceptance.
