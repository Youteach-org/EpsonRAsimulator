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

Paused at user request before implementation was complete. The exact start
request now returns the simulator's own greeting idempotently in source; its
post-change GREEN run is pending. Still to implement: end only the exact
observed global-disconnect envelope; recreate
peer handlers while retaining the TCP connection, project, points and pose.
Invalidate outgoing batches and abort callbacks from retired logical sessions.
Do not treat individual console release or USB UNLINK as a global disconnect.

Initial base-protocol RED:12 tests,2 expected failures (start rejected and
malformed disconnect silently accepted). Five logical-session regressions were
added; RED ran5 with4 failures and0 errors. The server does not yet replace the
handler on logical disconnect. EpsonTcpServer.kt is unchanged. A Kotlin daemon
marker AccessDenied warning appeared, but all five tests actually executed.
Logs: .work/reconnect-base-red.log and .work/logical-session-red.log.
The existing Python USB/IP suite passed9/9 before changes; it does not cover
the missing Android logical-session lifecycle.

No new APK was assembled or installed. Full regression and hardware acceptance
remain pending. The user took back the computer and tablet, so no more UI/device
operations during this pause. Reproduction alone is not acceptance; this
checkpoint is explicitly WIP with failing regression tests.
