# Native monitor channel inventory

After whole-I/O snapshots were implemented, actual RC+ still displayed only a
placeholder Bit0 row on both sides. The parent agent observed that GUI behavior;
this stage uses only reflection of installed configuration consumers and owned
synthetic loopback, with no agent hardware or GUI actions.

## Evidence

Installed `erc70main.dll` configuration metadata identifies `StandardIO=0`.
`CController.ReadHardwareConfig` first calls `SpelGetHWOptions`; an empty
inventory skips the channel-range queries. Its first StandardIO entry leads to
`SpelGetIoConfigration(0, 1, 0)` and `(0, 1, 1)`, for input and output.
`GetIOInfo` consumes a 12-byte byte array as three little-endian Int32 fields:
firstBit, numOfBits, type. It computes lastBit as firstBit+numOfBits-1 and marks
the namespace installed only when numOfBits is positive. No other consumer of
the type field was found in that assembly. We do not infer additional meanings
or capabilities from its zero value.

`frmIOMon.LoadStandardGrid` gets its row endpoints from the standard input/output
firstBit and lastBit, divided by display width 1/8/16/32. `AddStandardGridRows`
iterates inclusively with no additional channel-count clamp in those inspected
methods. Thus the descriptor predicts 4096 bit rows, 512 byte rows, 256 word
rows or 128 DWORD rows per namespace. Zero-initialized endpoints explain a
single Bit0 placeholder. These are static GUI-consumer findings, not a claim
that actual GUI population has passed.

The previous production `0x88` reply advertised zero options. This was truthful
about absent physical expansion hardware but omitted the simulated standard
I/O bank needed by this GUI inventory path. The controller already reports its
virtual-I/O preference. A StandardIO inventory entry describes that simulated
bank, not an attached physical board.

Owned COM observations (`.work/native-config-reject.json` and
`.work/native-config-12bytes.json`) establish:

- `SpelGetHWOptions` requests `0x88`, parameter zero, minimum zero body. Reply
  `0x89`, parameter 1, declared length 4, DWORD 0 returns one `System.Int32[]`
  entry and count 1.
- `SpelGetIoConfigration(0, board, direction)` requests `0x220`, parameter 0,
  declared length 0, body DWORD `(board << 16) | direction`. Boards 1/2 and
  directions 0/1 were observed.
- Controlled `0x221`, parameter 0, length 12, body `[0,4096,0]` returns success
  and exactly the 12 supplied bytes to COM. The meaning of those bytes is
  independently established by the installed GUI consumer above.

The synthetic observations gave both tested boards the same controlled response
only to identify framing. Production does not advertise or accept board 2.

## Implementation

`EpsonRobotConfigurationSnapshot` carries an `IoLayout`, defaulting to the same
0..4095 input and output ranges used by `runtimeIoProtocol`. Any future caller
using a restricted runtime layout must pass that same layout to configuration.
`AppSessionViewModel` now explicitly passes the same `epsonIoLayout` instance
to both configuration and runtime reads/writes, preventing independent default
drift. A nondefault-layout regression checks both descriptor and actual allowed/
rejected reads. Layouts beyond the canonical 4095 upper bound are rejected.

`0x88` now advertises one StandardIO bank when either namespace is present;
both absent produces an empty inventory. `0x220` supports only StandardIO
option 0, board 1, direction 0/1. It reports each configured range exactly,
including an empty namespace as zero count. Other options/boards/directions,
malformed lengths, body sizes and nonzero inventory-query data are rejected.
These responses are read-only. Physical expansion, fieldbus, encoder and memory
I/O inventories are not fabricated.

The existing native negotiation probe now expects one virtual StandardIO entry
instead of no entries. `LoopbackIoInventoryProbe.cs` verifies exact native array
types, inventory count, descriptors and rejection of extra board 2. It is
guarded by `--owned-loopback` with optional `--verify-runtime`, hardcodes only
127.0.0.1:11101, and runs through the existing bounded native JVM harness.
`EpsonNativeBatchIoFixture` now routes configuration before canonical I/O.

## Validation status

Before implementation, an independent Java assertion against existing compiled
production Kotlin printed `hardware count=0 descriptor=unsupported` and failed
with `AssertionError: Virtual StandardIO inventory and descriptor required`.
This provided a genuine behavior RED without using the shared Gradle lane.

Shared Gradle session 10496 compiled the changes. XML results confirm all three
`EpsonIoInventoryProtocolTest`, eleven `EpsonRobotConfigurationProtocolTest`, and
two `EpsonNativeWordIoProtocolTest` cases passed. The combined 39-test run had
one unrelated runtime-motion assertion failure; this is not a full-suite GREEN
claim. Inventory coverage includes restricted/absent namespaces, invalid limits,
shared-layout read agreement and fail-closed malformed requests.

Native installed COM against actual updated Kotlin classes passed:

- `.work/native-inventory-jvm-green.json`: one `Int32[]` StandardIO entry, exact
  12-byte descriptors for both 4096-bit namespaces, board 2 rejected with 4660,
  fixture exit 0 and `RUNTIME_BATCH_READS_NO_MUTATION=true`.
- `.work/native-inventory-negotiation-green.json`: the existing read-only native
  negotiation subset passed, including `virtualStandardIoAndPc=True`, robot,
  controller preferences, drive inventory, task tables and version checks. Both
  temporary copies used only owned port 11101; no project was opened or run.
  The existing three-argument Java snapshot constructor remains compatible.
- `.work/native-word-after-inventory.json`: all 48 native word calls passed
  again after configuration integration, with runtime immutability checked.

Actual RC+ row population remains a separate parent-owned Android/GUI acceptance
step; this report does not claim it.

## Actual Android/GUI acceptance, 20:08–20:10

The parent installed the 34c9505 APK and connected the owned RC+ lab over USB to
Android. Monitor now displayed populated input/output grids instead of the
single placeholder. The completed computed-motion task's output byte9 was 52;
switching to Word displayed word4=13312. Scrolling confirmed the final output
word255 and dragging the input scrollbar confirmed bit4095. These are actual
GUI observations against Android, not a loopback fixture. This accepts standard
read display/counts; monitor editing/batch writes were not tested or claimed.
