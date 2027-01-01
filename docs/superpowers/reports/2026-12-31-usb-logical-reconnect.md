# RC+ USB logical-session reconnect

## Reproduction on Android

RC+ 7.5.3, owned RAUsbLab project, Android simulator and loopback USB/IP export.
Original user programs were not opened or edited. USB remained selected in RC+.

Metadata-only capture on 2026-12-31 (UTC-6):

- 08:18:37: one USB/IP import and one Android TCP connection. Android emitted
  its unsolicited `0x0f / parameter 2` greeting; the Epson USB driver consumed it.
- 08:18:56: GUI Connect sent `A=0, B=0, opcode=0x0f, parameter=1, length=0`.
  Android rejected it with `0x66 / 4660`. The cached initial greeting allowed
  this first connection to continue and reach the connected GUI state.
- 08:19:59: GUI Disconnect released channels 3 and 1, then sent
  `A=0, B=0, opcode=0x0f, parameter=4, length=0`. The TCP and USB/IP connection
  remained open. No UNLINK or endpoint reset occurred in this transition.
- 08:20:36: GUI Connect sent the same `0x0f / 1`. Android again rejected it.
  USB/IP delivered that rejection completely (8-byte ROBT header, 20-byte
  controller frame), then waited with empty input/output buffers and one IN.
  RC+ displayed error 1807, timeout connecting through USB.
- A second bounded capture verified the session-control DWORD: start is zero
  (08:22:02), disconnect is one (08:26:44). Both envelopes have A/B zero and
  declared length zero. No program payload or credential was logged.

This distinguishes the defect from ADB loss and malformed USB framing. The
missing response belongs to the Android protocol implementation, not a need to
detach/reimport the Windows USB device. The original handlers also retained
channel 2 and other peer-owned transient state after the logical disconnect.

## Correction and validation

Resumed on 2027-01-01 after the user made RC+ and Android available again.
The exact start request now returns the simulator's own greeting idempotently.
The exact observed global-disconnect envelope invalidates the old logical
generation before closing its handler, clears queued old replies and recreates
the peer handler on the same TCP stream. Retired emit/abort callbacks cannot
affect the replacement. The writer checks the generation before each frame;
one write already admitted may finish, but later frames from that generation
are discarded. Individual console release, malformed controls and USB UNLINK
do not trigger this replacement.

Handler cleanup retains the existing owner-thread order: the retired handler's
cleanup is dispatched before requests reach the new handler. Shared project,
points and I/O remain; staged uploads and peer-owned transient registrations
are released. No task is automatically replayed by the replacement.

Initial base-protocol RED:12 tests,2 expected failures (start rejected and
malformed disconnect silently accepted). Five logical-session regressions were
added; RED ran5 with4 failures and0 errors before the server implementation.
A Kotlin daemon marker AccessDenied warning appeared in that historical RED
run, but all five tests actually executed.
Logs: .work/reconnect-base-red.log and .work/logical-session-red.log.
The existing Python USB/IP suite passed9/9 before changes; it does not cover
the missing Android logical-session lifecycle.

The focused post-change run passed **24/24 tests, zero failures/errors**:
EpsonSimulationProtocolTest12, EpsonLogicalSessionTest5 and EpsonTcpServerTest7.
BUILD SUCCESSFUL in1m15s; .work/reconnect-focused-green.log and the three JUnit
XML reports verify the result. The run includes real loopback replacement,
strict control matching, stale callback isolation, blocked-writer queue
discarding and real handler retention of project/points/I/O with upload release.
An existing unnecessary-non-null-assertion warning in
EpsonProgramDiagnosticsTest.kt was printed during test compilation.

Independent static review found no actionable defect. The blocked-writer test
does not explicitly exercise the remainder of an already-dequeued multi-frame
batch, although production checks each frame.

The first full-suite run exposed one older identity test expecting a global
disconnect on channel3. The fixture now uses the observed native channel0,
with channel3 retained as a negative case. The subsequent complete
`:app:testDebugUnitTest :app:assembleDebug` run passed: **1302 discovered,
1301 passed, 1 skipped, zero failures/errors**, exit0, BUILD SUCCESSFUL in2m1s.
Evidence: .work/reconnect-full-green.log and the full JUnit XML set.

The APK was installed through the normal fast ADB path:56,215,386 bytes in
0.245s, matching local/device SHA256
`608CE608729F6944B42D965820A1591DC7F50D937E423FD0E2A8DC3EFB6663F4`,
and package installation reported Success. This installation precedes the
no-restart acceptance baseline.

At installation, active-task disconnect behavior, initial unsolicited plus
explicit greeting and native RC+ reconnect/compile/run on Android remained
hardware gates. The subsequent evidence is recorded below. Passing tests and
installing the APK alone do not establish that error1807 is fixed on the device.

## Native Android acceptance passed — 2027-01-01

The implementation and full-suite correction are pushed as60bf29c. A single
USB/IP import was accepted at10:03:58.810 (UTC-6), using exporter53784 and
.work/reconnect-jan1-acceptance.err.log. The initial explicit start at
10:05:56.949 received its greeting immediately; GUI Recompile passed10:08:25.

First native GUI Disconnect at10:08:57.424 and Connect at10:09:15.673 stayed on
that import. The start received its greeting immediately and GUI Recompile
passed10:10:26, without1807. The run confirmation could not be activated by
Computer Use because its modal remained ghosted; the user accepted Sí manually.
`runedit` ran10:19:10.188–10:19:19.463 and finished. Actual Android UI capture
.work/reconnect-jan1-user-confirm.jsonl shows intermediate joints
(14.3,-14.3,22.9,22.9,-20.7,-17.7), then
(24.4,-38.7,68.2,26.3,-45.2,-11.8), and final(25,-25,40,40,-30,-25).
Native RC+ I/O Monitor displayed bytes9/10/11=63/4/91.

Second native Disconnect at10:21:01.312 and Connect at10:21:36.723 also received
the greeting immediately. Native GUI Recompile completed10:23:01 with zero
errors. Root accepted this run confirmation with Space; the start request
was10:25:32.439, Started10:25:32.459 and Finished10:25:41.361. Android capture
.work/reconnect-jan1-run2.jsonl shows intermediate joints
(19.4,-17.0,31.9,13.2,-23.9,1.0) at10:25:35.447639, followed by
home(25,-25,40,40,-30,-25). Native GUI I/O again showed bytes9/10/11=63/4/91.
The attempted speed-factor25 UI change did not take effect; actual factor100
was used. No factor25 execution is claimed.

The baseline processes remain RC+48116,
Android17472 and ADB49024/transport13, with no app restart or USB/IP reimport
since the acceptance baseline. An earlier RC+17608 disappeared during setup
and was reopened before the baseline; that preparation phase is excluded.

Saved points retained SHA256
`d2594880dee3e62a6f6ebc20e67f7b9d21cc6d575f548dfb76c5022e5c9f1a58`
at10:21 and again10:26. The owned Main.prg fixture remained
`C4E958737B051B4C66F779007BE338BB6463F2A8104063E675F57AFFC85A2E1B`.
Original user programs were not edited. Android orientation settings stayed
accelerometer_rotation1/user_rotation3: automatic rotation was enabled at baseline.
Android remained Awake. This run preserves those settings; it does not
constitute a fresh0/1 locked-landscape acceptance test.

**Item29 is accepted for native idle logical Disconnect/Connect followed by
compilation and execution on Android, twice within one USB/IP import.** No
1807 recurred in these cycles, and no EOF, reimport or app restart was needed.
The evidence does not certify active-task disconnect, repeated physical USB
drops, recurring ADB authorization or the observed RC+ UI stalls. The UI stalls
and speed-factor field remain follow-up work under inventory25/26; ADB remains16.

The exporter53784 metadata wrapper (.work/reconnect_trace.py) is left active
to avoid disrupting the delivered connection; no exporter swap followed the
acceptance. Sanitized results are stored in
[hardware evidence](evidence/2027-01-01/usb-reconnect-hardware.json).
