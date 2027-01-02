# RC+ UI responsiveness, speed factor and active-motion reconnect

Checkpoint: 2027-01-01, UTC-6. Work in progress; this report does not certify the
requested hardware acceptance. Only the owned RAUsbLab fixture is in scope;
original user programs and physical robots are outside this work.

## New native session-control defect

The metadata-only capture `.work/ui-speed-jan1.err.log` records a single USB/IP
import at 23:39:47.678 and the Android greeting with fieldB=38980 at
23:39:47.693. At 23:40:30.437, native RC+ sent:

- fieldA=0, fieldB=301, opcode=0x0f, parameter=1, declaredLength=0;
- the observed session-control DWORD was zero.

Android returned `0x66 / 4660` at 23:40:30.452. The initial unsolicited greeting
had already been consumed by the Windows USB reader, allowing this initial
connection to continue despite the rejected explicit start. This is a newly
observed variant of the session-start defect, not evidence that the prior
accepted fieldB=0 reconnect cycles failed.

All requests inspected in this new session use fieldB=301, whereas Android
responses use its own fieldB=38980. Earlier accepted requests used fieldB=0
and Android responses used fieldB=4182. FieldB is therefore handled as opaque
unsigned 16-bit peer header metadata; its precise vendor meaning remains
unverified. It is not used as authentication. The global-control channel remains
fieldA=0. Hardcoding the earlier request value zero rejected this legitimate
native start.

The corresponding native global end was subsequently captured at
23:51:08.584: fieldA=0, fieldB=301, opcode=0x0f, parameter=4,
declaredLength=0 and control DWORD=1. The old APK rejected it with
`0x66 / 4660` at the same timestamp. This confirms the nonzero peer field on
both native lifecycle operations; it is not inferred only from ordinary
commands.

The minimal implementation changes only the start/end predicates in
`EpsonSimulationProtocol`: fieldB must be in the codec's unsigned 16-bit domain,
rather than equal zero. Opcode, fieldA, parameter, declared length and the
complete four-byte control body retain their strict checks. A start still
returns the simulator's own greeting; an end remains one-way and uses the
existing logical-generation retirement path. No speed, motion, USB framing or
orientation behavior is changed by this fix.

## Regression evidence

Before production was changed, `.work/ui-peer-red.log` completed 19 focused
tests with three expected failures, BUILD FAILED in 1m20s:

1. `nativeUsbStartAcceptsPeerHeaderMetadataWithoutEchoingItAsControllerIdentity`;
2. `nativeUsbEndRecognizesPeerHeaderMetadataWithoutSendingAReply`;
3. `exactDisconnectReplacesHandlerOnTheSameTcpConnectionWithoutReply`, updated
   to exercise fieldB=301 through a real loopback TCP connection.

The protocol regressions cover fieldB=0, 1, 301 and 65535, retain the controller's
own response identity, and reject out-of-domain values -1 and 65536. The
malformed-control tests continue to reject non-global channels and incorrect
parameters, lengths or bodies. Production was changed only after that RED run.
The post-change full `:app:testDebugUnitTest :app:assembleDebug` run completed
successfully in 2m22s: 1305 tests discovered, 1304 passed, one skipped and zero
failures/errors. Evidence: `.work/ui-peer-full-green.log` and the JUnit XML
results. The APK SHA256 is
`CFAE85ADE55F2469CB6165430BB91DF49234BEA1C80842A282E0EAC742D22877`.
Normal fast transfer took 1.041s and package installation returned Success.
These software/build results do not establish active-motion reconnect.

After installation, the new acceptance baseline is Android PID 18584, native
RC+ PID 76284 and ADB PID 56844. Installation and the resulting Android process
replacement precede this baseline and must not be counted as a no-restart
acceptance. On the corrected APK, native start with fieldB=301 at
23:53:49.670 received the greeting at 23:53:49.686, with the new controller
fieldB=63572 rather than a rejection. The user rotation settings remained
accelerometer_rotation=0 and user_rotation=1; the horizontal lock was preserved.

## UI responsiveness and host resource evidence

During this attempt, Windows reported repeated `System.OutOfMemory` errors.
A host sample reported free physical memory of 587976 KiB and free virtual
memory of 451424 KiB, with 16 GB RAM and approximately 24 GB commit capacity.
Computer Use also encountered native UI input timeouts and ghosted controls.
This is material resource-pressure evidence, but does not prove that every
observed RC+ stall has the same cause.

The bridge was responding during the inspected UI delays. Through 23:42:10,
47 heartbeat request1/reply2 pairs measured 0-94 ms, with a mean of 2.70 ms at
the exporter metadata boundary. At 23:41:13.988, the speed-factor GET `0x19d`
received `0x19e / 100` at 23:41:14.003, a 15 ms interval. The inspected replies
were delivered in complete ROBT envelopes, with no accumulating input/output
buffer backlog. These measurements do not support claiming a heartbeat flood
or a persistently blocked Android responder as the cause of those UI delays.
They do not measure Windows message-loop or rendering latency.

## Speed-factor status

Initially no speed-factor SET `0x19c` was present in the inspected capture.
The earlier morning acceptance likewise recorded GET replies of 100 but no
SET for the attempted 25 edit. The later native UI attempt succeeded on the
old APK: RC+ sent `0x19c / 25` at 23:49:47.391 and Android returned ACK at
23:49:47.406. No production change to the speed setter was needed to accept
that request. The earlier unsuccessful edit was therefore not demonstrated
to be an Android setter rejection.

The owned `runedit` route then emitted Started at 23:50:36.768 and Finished
at 23:51:05.659, an observed 28.891s interval. Actual Android joint samples in
`.work/ui-speed-before-fix.jsonl` changed during this route and returned to
the final pose. This confirms a GUI-selected factor 25 and a real Android run,
not precision vendor-equivalent servo timing. A confirming GET and retention
across reopening the Run window/reconnection remain separate checks.

An attempt to disconnect during this run reached the native global-end
operation only at 23:51:08.584, after the Finished event. Consequently it is
**not an active-motion disconnect acceptance**, even though the UI action
was initiated earlier. A longer route at factor 10 is planned to leave enough
time for the native UI interaction.

Existing implementation accepts a factor 1-100 before a task starts, scales
motion duration, and leaves Wait duration unchanged. It deliberately rejects
factor changes while a task is active; live speed override is not claimed.
The shared source controller survives logical-session replacement and has no
other assignment resetting its factor to 100. Historical accepted GUI 50 and
GUI 25 runs remain recorded in their own reports; they do not replace this new
acceptance.

## Remaining acceptance gates

1. Verify a complete start/end/reconnect cycle on the corrected APK without
   restarting the applications. The new-APK start response alone does not
   complete this gate.
2. Obtain a confirming speed-factor GET and verify retention after reopening
   the Run window/reconnection; the pre-update GUI SET/ACK and route already
   succeeded as recorded above.
3. Reassess native UI responsiveness after host memory pressure is relieved;
   distinguish tool input failures from app failures and protocol delays.
4. Start a visible Android movement, disconnect while it is active, verify
   that motion stops without replay or state loss, reconnect, compile and run
   a positive route without restarting either app.
5. Verify the horizontal lock and process identities again at the end of the
   hardware acceptance; the new baseline is recorded above.

Previous idle reconnect acceptance remains in
[the logical-session report](2026-12-31-usb-logical-reconnect.md). It does not
certify the active-task scenario or this newly observed peer-header variant.
