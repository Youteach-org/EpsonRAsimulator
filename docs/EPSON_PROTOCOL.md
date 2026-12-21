# Epson RC+ protocol evidence

Baseline: RC+ 7.5.3. Research only; no claim of native controller compatibility.

## Latest: GUI task controls on Android, 2026-12-20

The isolated reference and native client establish these control operations:

| Request | Meaning | Reply |
| --- | --- | --- |
| 194/0 | PauseAll | 65 |
| 196/0 | Continue | 65 |
| 195/0 or /1 | AbortAll; GUI Stop uses mode 1 | 65 |
| 19C/1..100 | Set speed factor | 65 |
| 19D/0 | Get speed factor | 19E, factor in parameter |

Each request has declared length zero; ACK minimum DWORD echoes request opcode.
The reference also emits an intermediate 2C0 for task controls. The implemented
direct ACK plus real runtime events was accepted by the tested RC+ GUI.

Runtime events use field A zero. 2EF parameter packs task slot in the upper word
and event ID in the lower: 1 started, 2 aborted, 3 finished. Start has 212-byte
body: bounded NUL-terminated task name at zero, normal task type/reserved fields
zero, UTC FILETIME at 204. Other source metadata is unavailable and stays zero.
A synthetic zero-filled start record with only our name and timestamp was
accepted by native COM as TaskEvent(1,slot,"main, timestamp, 0"). No reference
memory contents are reproduced. 2EE parameter 1, minimum DWORD 1/2/3 reports
idle/running/paused. The controller emits transitions from its owned runtime
task, not on every simulation tick. Session close unsubscribes first.

Actual GUI/device results and limitations are in
[the acceptance report](superpowers/reports/2026-12-20-android-task-controls.md).

## Capture verified locally

User capture `EPSON_RA_20261215_210749.pcapng` was found on Desktop. Raw capture and reconstructed streams are not committed because they can contain project data. Reproduction: `python tools/protocol/capture_analysis.py CAPTURE .work/capture --tshark PATH_TO_TSHARK`.

TCP stream 0, localhost 55774 -> 10001. Reassembled without gaps or conflicting overlaps: client 114485 bytes / 5665 frames / 79 opcodes; server 16214344 bytes / 5731 frames / 81 opcodes. Exact byte roundtrip passes in Python. Catalog and first 100 chronological frame metadata records are in `superpowers/reports/evidence/2026-12-16/`.

Header little-endian: A u16, B u16, opcode u32, parameter u32, declared body size u32. Total size = 16 + max(4, declared size). Preserve minimum body even with declared zero. Pose queries 0x228 have 42-byte BODY, responses 0x229 have 152-byte BODY (58/168 total). First six response doubles are XYZUVW in this static sample; tail semantics and nonzero orientations require validation.

0x320 request names SRC_VC70 and requests 3072; response 0x321 parameter is then reused in requests 0x322. This looks like a resource handle/address but its meaning is NOT established. 5225 responses 0x323 have 3072-byte bodies; this is not evidence those bytes are joint positions. No movements identified in this static capture.

## Initial sequence

Server sends 0x000F before client requests; client sends 0x0010 then 0x00A8. Server emits configuration/event frames before generic 0x0065 reply, then version request 0x0070 / reply 0x0071. Unknown bootstrap operations must not receive invented success.

## Independent loopback experiment

Read-only reflection of installed IWBPController23 exposes SpelConnectETH3(PcPassword, Address, TimeOut, ShareMode, EventFlgs, PortNo, StartMode, out ControllerName, out MacAddress). A new COM object was directed ONLY to 127.0.0.1:11001; no user project loaded or modified. Passive listener accepted TCP, received nothing before timeout. A separate diagnostic experiment sent a constructed 0x000F greeting (A=0, B=0x1234, parameter=2, minimum-body word=1500); client then emitted 0x0010 and 0x00A8 using B=0. Capture had B=0x6163. Therefore B is not a universal constant. This is an incomplete bootstrap test, not successful RC+ connection. Probe timed out and its own process was terminated; no existing RC+ process was stopped. Do not replay this greeting as a complete controller implementation.

Static inspection also located a native 0x228/0x229 request pair in WBProxy70.exe at image addresses 0x42168e..0x421698, with request size 0x2a and subsequent allocation for 19 elements of COM type 5 (double). This supports response size 152, not semantics of all 19 values. WBMsg exports send/post/extra-buffer helpers; WBConnector and WBRemoteQueue are native libraries. No license or protection bypass performed.

## Imported codec

`app/src/main/java/mx/youteachtk/epsonrasimulator/epson/protocol/EpsonFrameCodec.kt` comes from the user's Epson_RA_Protocolo_v0_1.zip. Package adapted; added optional maximum payload bound so live sockets can use 64 KiB while offline decoder retains original 16 MiB limit. Original executable capture checks preserved under tools/protocol/kotlin and wrapped as ImportedCaptureTest. Set EPSON_CAPTURE_DIR to ignored `.work/capture` to run original checks.

Unknown semantics: A/channel rules, B identity/session rules, bootstrap flags, 0x65 errors, periodic block, pose tail/configuration, movement opcodes, source/compiled transfer, physical Ethernet versus virtual negotiation. Correlation catalog is explicitly heuristic, not opcode documentation.

## Version and failure replies independently verified (2026-12-16)

Isolated IWBPController23.SpelGetControllerVer accepted opcode 0x71, parameter zero, ASCII NUL-terminated `RA SIMULATION 0.1` after request 0x70/parameter 1. A separate run returned 4660 on reply 0x66/parameter 4660. This proves the failure carrier for that method, not the Epson meaning of error 4660. Experimental handler uses this diagnostic rejection for unsupported operations. Native SpelConnectETH3 returned zero even after 0xa8 was rejected; its return value alone does NOT prove bootstrap success. Configuration, movement and full GUI compatibility remain unimplemented. Metadata-only evidence is committed; no vendor binary or disassembly is included.

Latest result: the production Kotlin version handler was verified through installed Epson COM on JVM and then Android over ADB USB. Android UI socket test passed; APK installed and background stop confirmed. This supersedes earlier device-pending statements, NOT the pending full negotiation/motion status. See INTEGRATION_TESTS.md and evidence/2026-12-16/android-usb-com-version.json (under superpowers/reports).

## Position and async-command characterization (2026-12-19)

Isolated native SpelGetCurrPos2 probes establish request 0x228, parameter 0, 42-byte body. First five LE u16 fields: robot, arm, tool, local, display mode. Modes 0/1/2 are Cartesian/joint angles/pulses, corroborated by the installed managed consumers GetCurrPos/GetCurrAgl/GetCurrPulses. Bytes 10..41 vary independently and remain opaque. Response 0x229 contains 19 doubles. For Cartesian mode: 0..5 XYZUVW, 6..8 RST, 9/10/11 hand/elbow/wrist codes; code 2 means Lefty/Below/Flip. Wire 15/14/13/12 map to J1/J2/J4/J6 flags, 16/17 to J1/J4 angle. Value 18 is not interpreted. Joint mode consumer reads six values; pulse consumer reads nine. This is decoding evidence, not calibrated runtime pose reporting.

SpelAsyncCmd3/4 use 0x2c8 with NUL ASCII text. Observed parameter bits: robot in low bits, print flag 0x01000000, GUI flag 0x00100000. Implement only robot 1 and observed combinations; reject others. Captured success sequence: 0x2db, acceptance 0x2c0 with original opcode DWORD in minimum body, output 0x2f3, end 0x2f1 (94 zero bytes for observed normal completion), 0x2dc. A constructed diagnostic Print 123 exchange was accepted by native COM: command result 0 and EndAsyncCmdEvent containing 123 and zero completion fields. That fixture is not the production controller; Kotlin integration is tested separately.

SpelSetEventFlg changes local callback filtering and sent no wire requests in the isolated probe. The RC+ GUI's Ethernet call uses share mode 524289 and event mask 1538559 (or 1539071); a monitor path uses share mode 524291. These are observations, not permission to acknowledge unknown bootstrap operations. GUI-profile 0xa8 differs from the minimal COM profile. Firmware version is parsed/normalized by RC+; the diagnostic RA SIMULATION identity is not proof of accepted controller configuration. Do not alter registry overrides or the user's installation to bypass this.

## Identity query subset verified against Kotlin
0x73/parameter 0 -> 0x74/NUL ASCII name; 0x78/parameter 0 -> 0x79/NUL ASCII serial; 0xfb/parameter 0 -> 0xfc with robot count in parameter and minimum four-byte body. All requests have declared body length zero. Native COM accepted the simulator's own identifiers and count. Unsupported selectors/body shapes still reject. Minimum GUI version uses 0x70/parameter 2; parser version uses selector 3; both remain unimplemented. SpelGetMacAddress returned 1502 locally without a new frame in the diagnostic session. Do not confuse it with 0x78 (serial).

## Session investigation (2026-12-20)
Read-only inspection locates native `SpelSetPcConsoleType` construction of 0x00a8: action in low u16 of parameter, start value in high u16, console-type value in the minimum four-byte body. The action-1 path waits for generic completion; other action paths differ. miniWB has a corresponding SetPcConsoleType handler. This narrows 0xa8 to PC console registration/update, not arbitrary command success. Exact mask ownership and startup notifications still need validation before implementing acknowledgement.

Five client 0x10/parameter 1 requests in the original capture correlate with server 0x10/parameter 2 responses: all four nonzero timestamps are echoed byte-for-byte; the initial zero timestamp receives the server tick value. A 16-second native COM diagnostic against the pre-change Kotlin server still queried version successfully but observed five Watchdog callbacks. Callback semantics are not inferred as disconnection; compare after implementing the observed probe response. These checks do not prove full GUI compatibility.

Implemented the observed probe subset: A=0, declared length=0 and exactly four wire-body bytes. Parameter 1 returns parameter 2, echoing a nonzero timestamp or supplying the low 32 bits of the simulator's monotonic millisecond clock for an initial zero. Parameter 4 remains one-way; malformed and unknown shapes reject. The native COM comparison after the change still completed a version query after 16 seconds and still emitted five Watchdog callbacks. Therefore the new timestamp replies are verified, but no improvement in Watchdog behavior or complete negotiation is claimed. Metadata-only evidence is in `superpowers/reports/evidence/2026-12-20/`.

## Joint-command subset verified on Android (2026-12-20)

`Go JA(j1,j2,j3,j4,j5,j6)` accepts six finite numeric literals within the C4 model's joint limits. The installed SPEL+ reference Rev.6, PDF page 417 / printed page 409, documents this syntax and warns that singularities can change joint solutions. Our explicit joint interpolation is a limited simulation profile, not a claim of matching all Epson singularity, acceleration or Speed semantics. Local duration is 2000 ms or the existing engine's larger minimum; expressions, additional axes, Speed/Accel and Cartesian commands remain unsupported.

For accepted 0x2c8 commands, emit 0x2db and 0x2c0 (minimum DWORD 0x2c8), then continue receiving watchdog probes while SharedRuntime moves. Only actual task completion emits 0x2f1 (94-byte normal completion record) and 0x2dc. There is no Print output for Go. A pause/collision or other failure after acceptance closes the session without a successful completion record; structured async-error fields remain uncharacterized. Invalid requests reject before movement. Disconnect cancels only the owned task and does not acknowledge collisions.

Installed Epson COM accepted two successive Go commands over ADB USB to Android, reporting command result 0 and zero completion fields after 2050/2041 ms. Android's displayed joints matched the second target: 10,-10,15,10,10,15 degrees. This proves the command subset, not full controller registration or GUI recognition. No user RC+ project was loaded.

Read-only startup investigation also located SimulatorLib70 WBPWrapper StartVC/StartVC2: the normal vendor path clears/copies the shared Virtual/Mounted Volume before starting miniWB with its Exe directory as the argument. Those wrapper methods were not invoked. A private reference folder was prepared from factory templates and installed binaries under ignored `.work/reference-controller`, with simulator mode and port 11002, but has not yet been launched. No vendor binary/disassembly is committed.

## Console registration and identity (2026-12-20)

The isolated factory C4 reference and native RC+ GUI-profile client establish:

- `0xa8`: low parameter word is registration action (1 register, 2 update,
  0 release); high word is observed start mode. Minimum DWORD holds console
  flags. Implemented registration pairs are (0,1), (0,0x8000), (1,8), (3,8).
  Registration acknowledges with `0x65`, parameter 0, minimum DWORD `0xa8`.
  Observed update `(2,0x309)` and release are one-way. Main and worker channels
  use field A=1 and A=2; state must not be shared between them or peers.
- `0xb3`: records the client's reported version on its registered channel;
  acknowledgment echoes `0xb3`. This does not announce parser compatibility.
- `0xad` / `0xae`: `SpelGetPcWaitStatus`, parameter is status. Idle is zero.
  Returning an unsupported error made the native client retry 300 times.
  The simulator implements only the idle case: it has no PC-wait operations.
- `0xab` / `0xac`: `SpelGetMacAddress2`, not an opaque descriptor. The first
  four MAC octets occupy the parameter in network order; the last two occupy
  the high word of the body DWORD in network order. The simulator generates
  its own locally administered unicast address, default 02-00-00-00-00-01.
- `0xb1` / `0xb2`: controller kind. The native reader combines the low ushort
  of body DWORD0 as the upper word and the low ushort of DWORD1 as the lower
  word. Own type 6 is confirmed by native COM as `Virtual`.
- `0xbf` / `0xc0`: `SpelGetEnableHand`. The Epson Hand service is unsupported
  and advertises disabled; this is separate from the simulator scene gripper.
- `0x0f`, parameter 4, body DWORD1: observed one-way disconnect notification.

The bounded native negotiation probe now verifies both registrations, client
version acknowledgement, own MAC, Virtual kind and a single idle query, with
zero rejected frames. Full GUI recognition, bootstrap configuration and program
execution are still unverified. No reference packets are replayed as state.
