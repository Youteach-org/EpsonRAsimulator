# RC+ UI responsiveness, speed factor and active-motion reconnect

Checkpoint: 2027-01-02, UTC-6, covering the session begun on January 1.
Native logical disconnect during Android motion, reconnect, compile and a
positive rerun are accepted within the scope below. Native UI stalls remain
unresolved. Only the owned RAUsbLab fixture is in scope; original user programs
and physical robots are outside this work. The implementation is committed
and pushed as `64b77a4` on `feature/epson-controller-emulation`.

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

After the accepted positive route, a bounded GUI comparison kept RC+ PID
76284 alive. Closing Run at approximately 00:06:13 and then the point editor
left no MDI pane, but CPU activity continued. Reopening Run at 00:07:18 retained
factor 10. Some lower controls were clipped below the viewport; maximizing
the main window at 00:07:37 made them visible without restarting anything.

The native idle disconnect at 00:07:57.679 stopped all controller traffic.
Between 00:08:05.583 and 00:08:49.290, RC+ CPU increased from 1655.1875 to
1669.390625 seconds (approximately 0.325 core), while private memory stayed
exactly 2871353344 bytes, handles at 1343 and threads at 56. Thus the observed
idle CPU activity persisted without Android messages. This does not identify
the original cause of resource growth or prove that the entire connection
history is irrelevant. USB was subsequently restored on the same import.

The initial sandbox enumeration exposed only the aggregate `_Global_` instance;
this was an access limitation, not evidence that erc70 counters were absent.
Reading the localized .NET memory category under the usual Windows profile
subsequently succeeded, and every captured process-ID counter was76284.
A guarded passive ClrMD read was inconclusive: an unsuspended live
process is not a supported coherent snapshot, so empty frames are not evidence
of native code, GC or a particular loop. Do not repeat that probe as a source
of causal evidence. See the [official ClrMD attachment guidance](https://github.com/microsoft/clrmd/blob/main/doc/GettingStarted.md#attaching-to-a-live-process).
No heap contents, original programs, process suspension or injected code were
used. The later GUI actions responded, but intermittent stalls remain open.

### Counter measurements and tool-client reset

The12-sample series `.work/rc-clr-counters-jan2.json` spans
00:14:53.9835439-00:15:05.0788069 on January2 (11.095263s between the first
and last samples). Values below are counters from that same process, not
whole-machine totals:

| Counter | First | Last | Minimum | Maximum |
| --- | ---: | ---: | ---: | ---: |
| COM callable wrappers (CCWs) | 413629 | 413498 | 413470 | 413756 |
| GC handles | 425390 | 418580 | 418580 | 425829 |
| Sync blocks in use | 414781 | 414454 | 414454 | 415614 |
| Bytes in all CLR heaps | 48948540 | 48948540 | 48948540 | 48948540 |
| CLR committed bytes | 50286592 | 50286592 | 50286592 | 50286592 |
| Gen0 collection count | 23142 | 23163 | 23142 | 23163 |
| Gen1 collection count | 4657 | 4661 | 4657 | 4661 |
| Gen2 collection count | 4356 | 4360 | 4356 | 4360 |

The sampled `% time in GC` values ranged0.13275-12.62430%, with first0.20922%
and last12.62430%. This counter describes its latest GC-cycle interval; these
samples are **not an average GC CPU fraction over the observation window**.
The approximately48.95 MB managed heap and50.29 MB CLR commitment differ from
the previously measured2.871 GB process-private allocation. Those are distinct
allocation domains; the difference and the high CCW count do not identify the
owner of retained memory or establish a particular leak mechanism.

Only the Computer Use `node_repl` client was reset for the next comparison.
Native RC+ and Android were not restarted. The completed
`.work/rc-ui-client-reset-counters.json` contains five samples from
00:16:23.6106167 through00:16:43.6628892, a20.0522725s first-to-last interval
within the bounded diagnostic operation. The PID counter remained76284.
CCWs changed413556 to413605 (range413454-413771); GC handles changed425709
to422987 (range416893-425709), and sync blocks changed414596 to414767
(range414354-415621). There was no observed collapse of retained wrapper
counts after this client reset. This does not establish which component
created or retains them, or prove that the tool client is unrelated.

The process sample before that reset at00:16:01.840 recorded1817.390625 CPU
seconds,2871373824 private bytes and2775265280 working-set bytes. The later
sample after the counter series recorded1831.296875 CPU seconds,
2871451648 private bytes and2775302144 working-set bytes. Its exact timestamp
was not retained here, so no CPU-rate estimate is derived from those two
samples or assigned to the20.052s counter interval.

A process-filtered WPR profile failed with0xc5580612 before capture, including
the administrator attempt. No ETL was produced and no capture remained active.
These diagnostic files remain under ignored `.work`; the measurements below
are a sanitized tracked copy containing only names, times, PIDs and numeric
counters:
[rc-ui-resource-counters.json](evidence/2027-01-01/rc-ui-resource-counters.json).
No product-code change resulted from these diagnostics.

An additional idle reconnect and native GUI Recompile completed at00:10:13
with zero errors. The00:17 Computer Use snapshot showed a non-target Power
Options window in front of RC+; it was not modified. Final observed app IDs
remained RC+76284, Android18584, ADB56844 and exporter78700. RC+ was USB
connected with no active job. **The native UI CPU/memory cause and intermittent
stalls remain unresolved.** The next investigation should distinguish retained
interop ownership using supported diagnostics, without treating empty passive
ClrMD frames or the failed WPR attempt as evidence of a cause.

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
not precision vendor-equivalent servo timing. The later factor 10 GET after
active disconnect/reconnect confirms retention, as recorded below.

An attempt to disconnect during this run reached the native global-end
operation only at 23:51:08.584, after the Finished event. Consequently it is
**not an active-motion disconnect acceptance**, even though the UI action
was initiated earlier. The subsequent factor 10 attempt is recorded separately
below and must not be conflated with this completed route.

Existing implementation accepts a factor 1-100 before a task starts, scales
motion duration, and leaves Wait duration unchanged. It deliberately rejects
factor changes while a task is active; live speed override is not claimed.
The shared source controller survives logical-session replacement and has no
other assignment resetting its factor to 100. Historical accepted GUI 50 and
GUI 25 runs remain recorded in their own reports; they do not replace this new
acceptance.

## Active-motion stop and reconnect accepted with positive rerun

The corrected APK accepted the factor 10 SET at 23:56:23.773. RC+ requested
`runedit` at 23:56:58.554, and Android emitted Started at 23:56:58.585. Actual
Android UI samples in `.work/ui-speed-active-accepted.jsonl` show the six
joints progressing through (3.6,-3.6,6.0,6.1,-4.6,-3.9) and
(10.6,-10.6,16.9,16.9,-12.9,-10.8), approaching the first route destination.

At23:57:26.624, native RC+ sent the exact global-end envelope with fieldB=301
and control DWORD=1 while movement was still active; no Finished event preceded
it. The displayed pose became (17.5,-17.5,28.1,28.1,-21.0,-17.5), and 15
successive UI samples from 23:57:28.190786 through 23:58:08.332592 retained those
same rounded values. The sampler records its timestamp before obtaining the
UI hierarchy; these observations establish the stopped pose, not a precise
cancellation-latency bound.

Native reconnect at 23:57:52.837 received the greeting at 23:57:52.853 on the
same USB/IP import opened at 23:53:20.209. The stopped pose remained unchanged
across reconnection: no automatic motion restart was observed. RC+ PID 76284,
Android PID 18584 and ADB PID 56844 remained unchanged through this phase, and
the horizontal-lock settings remained 0/1. The installation-related process
replacement and USB imports before this baseline are explicitly excluded.

After this reconnect, native GUI Recompile completed at 23:58:49 with zero
errors. The factor GET at 23:59:23.321 received `0x19e / 10` at 23:59:23.336,
confirming that the selected factor survived the logical session replacement.
RC+ requested another `runedit` at 2027-01-02 00:00:52.918; Android emitted
Started at 00:00:52.932 and Finished at 00:02:03.297. The precise Finished
timestamp is present in the metadata trace; the observed event interval was
70.365s. The native Run window subsequently showed all tasks stopped.

At00:04, the native I/O Monitor displayed output bytes 9/10/11=63/4/91.
Android UI samples at 00:04:49.481131 and 00:04:52.603102 in
`.work/ui-speed-final-pose.jsonl` both showed the final pose
(25,-25,40,40,-30,-25), distinct from the retained interrupted pose.

Final checks retained RC+ PID 76284, Android PID 18584, ADB PID 56844,
exporter PID 78700 and ADB transport 16. No app restart or USB/IP reimport
occurred after the 23:53:20.209 acceptance baseline. Orientation remained
accelerometer_rotation=0/user_rotation=1. The saved-point snapshot retained
SHA256 `d2594880dee3e62a6f6ebc20e67f7b9d21cc6d575f548dfb76c5022e5c9f1a58`;
the owned Main.prg fixture retained
`C4E958737B051B4C66F779007BE338BB6463F2A8104063E675F57AFFC85A2E1B`.
Original user programs were not edited.

**Accepted scope:** native logical disconnect during a visible Android
movement, stopped pose retained without automatic replay, reconnect on the
same USB import, native recompilation, and a successful positive Android
rerun with factor retention and expected I/O. This does not certify a
physical cable interruption, permanent ADB authorization, arbitrary programs
or resolution of the native UI stalls.

Sanitized checkpoint evidence:
[ui-speed-active-reconnect.json](evidence/2027-01-01/ui-speed-active-reconnect.json).

## Remaining work and limits

1. Investigate native RC+ UI CPU/memory growth, input timeouts and ghosted
   controls; distinguish host resource pressure, app behavior and tool input
   failures from protocol latency. Successful commands do not close this issue.
2. Continue the separately tracked physical USB/ADB fault and recurring
   authorization work; no physical cable cut was performed in this acceptance.
3. Retain the declared pre-run scope of speed-factor control; no live override
   or precision equivalence with Epson servo timing is claimed.
4. Keep broader project-switching, state-retention and platform acceptance
   work separate from this owned fixture's successful logical reconnect.

Previous idle reconnect acceptance remains in
[the logical-session report](2026-12-31-usb-logical-reconnect.md). This report
extends that evidence with the nonzero peer-header variant and active-task
logical-disconnect scenario; it does not certify physical-link fault recovery.
