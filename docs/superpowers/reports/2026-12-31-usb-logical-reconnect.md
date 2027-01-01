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

Active-task disconnect behavior, the initial unsolicited plus explicit
greeting and native RC+ reconnect/compile/run on Android still require actual
hardware acceptance, currently in progress. Passing tests and installing the
APK alone do not establish that error1807 is fixed on the device.
