# Native word I/O reads: verified existing support

Installed `IWBPController23.SpelGetIoINW(WordNo, Count, out object)` and
`SpelGetIoOUTW` use the existing byte-batch protocol. No additional production
handler was necessary. This report concerns read-only native COM batches, not
source-language `InW`/`OutW`, native word writes, or Android/USB acceptance.

## Observed contract

Owned synthetic `127.0.0.1:11101` captured opcode `0x214`, zero declared body
length with four zero padding bytes. The parameter is
`(WordNo * 2 << 16) | (selector << 8) | (Count * 2)`, selector 2 for input and
5 for output. Word addresses 0, 1, 7 and 255 produced byte addresses 0, 2, 14
and 510. Counts 1, 2, 8 and 127 produced byte counts 2, 4, 16 and 254.
Installed COM rejected counts 0, -1, 128 and 256 with result 1001 before
transmitting a read. This is evidence at the tested boundaries, not an
exhaustive test of every integer argument.

The reply remains `0x215`: parameter is returned byte count, body contains
little-endian words, declared length is byte length with minimum four wire
bytes. COM returns a zero-based rank-one `System.Int16[]`; values with bit 15
set are negative signed shorts. A controlled four-byte reply `A1 A2 A3 A4`
returned two elements even when the requested count differed. Production
already returns exactly the requested bytes rather than relying on COM to
truncate an oversized response.

One installed-client limitation was directly observed: INW clears global
input byte 3 (bits 24..31) in the returned array. With the above four-byte
reply, WordNo 0 gives `[-23903, 163]`, WordNo 1 gives `[161, -23389]`, whereas
OUTW and INW at WordNo 7 give `[-23903, -23389]`. The exact-sized WordNo 0,
Count 2 case also exhibits it. This does not justify changing canonical input
state or the reply bytes. The new JVM regression explicitly preserves byte 3.
No claim is made about the reason for this client behavior.

The canonical runtime has 512 bytes per namespace, so valid word ranges are
0..255 with `WordNo + Count <= 256`. Native COM transmits overflowing ranges;
the existing runtime rejects them with result 4660. It also rejects malformed
bodies and lengths before effects. Batch reads use one immutable I/O snapshot.

## Verification and reproducibility

`tools/protocol/LoopbackWordIoProbe.cs` accepts only `--owned-loopback` with
optional `--verify-runtime`; its endpoint is hardcoded to loopback port 11101.
Compile as x86 using the installed .NET Framework C# compiler and link
`C:\EpsonRC70\exe\Interop.WBProxy70Lib.dll`.

For controlled response observations use the existing bounded harness:

```powershell
py -3 tools/protocol/run_loopback_batch_io_probe.py --probe .work/LoopbackWordRuntimeProbe.exe --output .work/new-word-synthetic.json --reply-count 4 --payload-length 4
```

For actual Kotlin runtime acceptance pass that executable to
`tools/protocol/run_jvm_batch_io_probe.py`, with compiled main/test classes and
Kotlin stdlib in `--classpath`, the Java executable, and a new `--output` path.
Both harnesses own the listener before starting the child and bound child and
socket execution. No physical controller, GUI, project or USB mapping is used.

Recorded evidence:

- `.work/native-word-synthetic-final-4.json`: 18 controlled observations, no
  fixture errors; count/type/endianness and input-byte masking above.
- `.work/word-limits-request.json` and `.work/word-invalid-counts.json`: native
  pre-transmission count rejection and outgoing boundary addresses.
- `.work/native-word-io-jvm-final.json`: all 48 native calls passed against
  the actual existing Kotlin runtime. Includes exact signed arrays of 1, 2,
  8 and 127 words, final word 255, invalid ranges and invalid native counts.
  Fixture exited successfully with `RUNTIME_BATCH_READS_NO_MUTATION=true`.

`EpsonNativeWordIoProtocolTest` adds two regression tests for canonical word
byte ordering, signed boundary bit preservation, maximum count/end address,
malformed frames and state immutability. These test existing behavior; there
is no claimed failing-before production fix. Shared Gradle session 10496 passed
both word tests (XML: two tests, zero failures). Native 48-call acceptance also
passed again after inventory integration in `.work/native-word-after-inventory.json`.
