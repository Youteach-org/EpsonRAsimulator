## Current checkpoint: retained UIA classes identified; native run passed, memory fix OPEN (2027-01-02 09:27, UTC-6)

The active user request is to fix retained memory and RC+ stalls with its window
visible, test on Android without restarting apps, preserve the original program
and landscape lock, and explain all remaining work. **The memory/stall fix has
not been delivered.** This checkpoint adds diagnostics and bounded hardware
acceptance; product code/APK still remain at **64b77a4**.

- Before using Computer Use, its previous helper process was absent, but RC+
  PID 76284 still held about 2.870 GB private memory and 413,644 CCWs. This was
  not an observed visible-window baseline. Query-only address-space metadata
  found only about 143.7 MB free in the 32-bit address space.
- A PID-filtered CLR full GC completed in 60.6 ms without releasing that CCW
  population. Metadata directly observed 233,130 FragmentUIAProviderProxy and
  170,009 ValueListItemUIAProviderStub objects, plus many other Infragistics
  UIA classes. Each metadata trace lost 277 events: the capture is partial and
  does NOT attribute all private bytes or identify the exact reference owner.
- Closing and reopening only the owned RAUsbLab project did not release
  retention. RC+ stayed PID 76284. Installed Infragistics 19.2.20192.302 has
  a static Coded UI testing property but no discovered external hot-cleanup
  interface; its setter does not free existing providers. Do not inject,
  patch installed DLLs or call GC/minimization a permanent repair.
- Android PID 18584 was alive but its server was stopped at initial inspection.
  Starting the server from Visual Lab at 09:09:07 preserved pose and horizontal
  lock. This is server recovery, not an uninterrupted overnight connection.
- Native F5 reconnected USB and compiled without errors at 09:20:23. Factor
  remained 10. Native runedit Started 09:23:49.312 and Finished 09:24:59.665;
  all six Android joints changed and final pose was (25,-25,40,40,-30,-25).
  Native I/O Monitor showed 63/4/91. Main.prg and saved-point hashes below are
  unchanged. No app restart, source edit, installation or rotation change.
- No minimize action was issued in this test. Start/end/I/O were observed
  visible, but some tool captures returned only an icon/titlebar; focus
  recovery was imperfect. Pause was not verified before completion and is
  NOT a passed new test. Do not claim sustained native responsiveness fixed.
- Final 09:26:50 private memory 2,876,088,320 bytes and **428,570 CCWs**. RC+
  remains connected, visible in Run, selecting runedit, factor 10, no task.
  Android/RC+/ADB/exporter PIDs remain 18584/76284/56844/74368; no deliberate
  restart of these apps/services occurred during this resumed work. No new
  physical USB cut was tested.

Evidence and limits: docs/superpowers/reports/2027-01-02-rc-retained-uia.md
and its sanitized JSON. Raw ETLs remain ignored in .work. Avoid further broad
metadata traces: changing buffer sizes did not remove the fixed loss count.
The supported repair boundary is the automation-client/provider lifecycle;
there is no demonstrated Android bridge ownership of these UIA references.
Do not spend another turn repeating the same motion or GC to imply a fix.

The complete numbered work inventory is docs/KNOWN-REMAINING.md.
**docs/PENDING-EXPLAINED.md** now explains all 29 IDs: what works, what remains,
the practical consequence, and the closure test. IDs 1/21/29 stay scoped closed;
26 categories remain. This is not a whole-project completion percentage.

## Earlier checkpoint: active virtual USB cut accepted; RC+ UI load isolated (2027-01-02, UTC-6)

Latest product-code commit remains **64b77a4** on feature/epson-controller-emulation.
The same installed APK and full 1304-pass/1-skip suite below apply; no product
code or APK changed during these additional hardware/diagnostic checks.
UIA evidence is already pushed as **764be70**. Original user programs were not
edited, no physical robot was connected, and horizontal lock remained 0/1.

### New native RC+ to Android transport acceptance

This is separate from the successful same-import logical disconnect below.
The owned loopback USB/IP import itself was deliberately removed during motion:

- Native runedit Started 00:48:25.165. Android joint samples changed during
  the Cartesian inspection route. Only loopback port 1 was detached at
  00:49:26.2205854; exporter recorded EOF 00:49:26.237. There was no native
  global f/4 or Finished event before this cut. This was NOT a physical cable cut.
- Android stopped at displayed joints (23.2,-37.6,66.2,25.1,-46,-9.5).
  31 samples retained them from 00:49:27.825332 through 00:51:10.038281,
  including the reimport, native reconnect and recompilation; no automatic replay.
- Existing one-shot recovery restored the import at 00:49:51.428177.
  After acknowledging RC+'s notice, F5 reconnected and GET factor returned 10.
  Native Ctrl+Shift+B completed at 00:50:25 with zero errors.
- Explicit positive runedit Started 00:51:11.807 and Finished 00:52:22.192.
  Native I/O Monitor showed bytes 9/10/11 = 63/4/91; Android reached
  (25,-25,40,40,-30,-25). Saved-point and owned Main.prg hashes below are unchanged.
- Final check 00:53:24.5208610: RC+ PID 76284, Android PID 18584, ADB PID 56844,
  exporter PID 74368, ADB transport 16, rotation 0/1. No app, ADB or exporter
  restart occurred during this test. Reimport was intentional; do not describe
  this test as retaining the same USB import. RC+ is connected, minimized and
  has no running task; Run still selects runedit and factor 10.

See docs/superpowers/reports/2027-01-02-active-virtual-usb-cut.md and its JSON.
Raw local traces are .work/ui-speed-jan2-recovery.err.log,
.work/ui-speed-transport-cut-pose.jsonl and
.work/ui-speed-transport-recovered-pose.jsonl. UI timestamps precede acquisition;
they do not measure precise stop latency. USB physical faults remain unverified.

### Native UI finding and operating rule for the next agent

Successful bounded ETW captures supersede the failed earlier WPR attempt below.
UIAutomationCore occurs in 73.72% of 3543 target CPU samples. A separate targeted
UIA metadata capture identifies our codex-computer-use helper as the requesting
client. Minimized -> restored -> minimized counter intervals measured RC+ at
0.00644 -> 0.35921 -> 0.01416 core. Private memory stayed near 2.873 GB.
This demonstrates active UIA/COM CPU work and a reversible mitigation, NOT a
permanent memory or UI-stall fix. No helper-inactive comparison was performed.

Keep RC+ minimized during long shell/analysis work while Computer Use is active.
Restore only for short necessary native actions; avoid broad accessibility
tree/point-grid reads. Use screenshot-only observations and native shortcuts
when appropriate. In Run, select runedit (not main), Alt+I opens confirmation,
then Return accepts the already-focused Yes button. Coordinate actions still
require a fresh observation; modal captures worked. If a minimized capture is
an icon, activate, rehydrate the returned window and reobserve before input.
Do not terminate or patch the Computer Use helper or RC+, inject into them,
or use the unsupported passive ClrMD probe. No Windows power settings changed.
See docs/superpowers/reports/2027-01-02-rc-uia-mitigation.md.

### Recovery earlier in this resumed session (different baseline)

Exporter 78700 disappeared after its last recorded heartbeat 00:18:44.957;
the cause is unknown. Android/RC+/ADB stayed alive. Before the new cut test,
owned exporter 74368 was started 00:27:34 and USB reimported 00:27:46.020.
Native Recompile passed 00:31:41 and runedit completed 00:33:43.587–00:34:53.980
with final pose and I/O 63/4/91. This recovery is not the earlier same-import
acceptance and must not be represented as an uninterrupted exporter session.

Next: investigate retained native/interop memory and ordinary visible-window
responsiveness with supported diagnostics; do not repeat accepted motion merely
to claim progress. Pre-run factor and both disconnect paths are accepted within
their bounds. Live speed override is still unsupported. Full numbered inventory
remains docs/KNOWN-REMAINING.md (29 stable IDs, 1/21/29 scoped closed, 26 pending
categories). No whole-project percentage is implied by that category count.

## Earlier acceptance: active-motion logical disconnect/reconnect and speed retention (2027-01-02, UTC-6)

Current implementation is committed and pushed as **64b77a4** on
feature/epson-controller-emulation. This checkpoint supersedes the older
morning acceptance below. Native RC+ UI stalls are **not** declared fixed.

### Correction and software validation

The new native session used request fieldB=301, whereas the earlier accepted
session used zero. Both exact global start f/1 and end f/4 were incorrectly
rejected by the zero-only predicate. The fix accepts the unsigned wire range
for opaque fieldB while retaining strict global fieldA, opcode, parameter,
length and control-body checks. Responses retain the controller's own identity.
This does not implement or change authentication, USB framing or motion logic.

RED: 19 tests, 3 expected failures in .work/ui-peer-red.log. Post-change full
unit/APK build: 1305 discovered, 1304 passed, 1 skipped, zero failures/errors,
BUILD SUCCESSFUL in 2m22s (.work/ui-peer-full-green.log). Installed APK SHA256:
CFAE85ADE55F2469CB6165430BB91DF49234BEA1C80842A282E0EAC742D22877.
Normal fast push took 1.041s; package installation returned Success.

### Native RC+ and Android acceptance

- The old-APK GUI factor 25 SET at Jan1 23:49:47.391 was acknowledged; its route
  finished at 23:51:05.659. The attempted disconnect arrived at 23:51:08.584,
  after completion, and is explicitly NOT the active-motion acceptance.
- New-APK baseline: one USB/IP import at Jan1 23:53:20.209, RC+ PID 76284,
  Android PID 18584, ADB PID 56844/transport 16, exporter PID 78700. Installation
  and earlier failed imports precede the no-restart baseline.
- Native fieldB 301 start at 23:53:49.670 received its greeting at 23:53:49.686.
  GUI factor 10 SET occurred at 23:56:23.773; `runedit` Started at 23:56:58.585.
- Native global f/4 with fieldB 301 and body DWORD 1 arrived at 23:57:26.624
  during actual motion, before any Finished event. Android stopped at displayed
  joints (17.5,-17.5,28.1,28.1,-21,-17.5). Fifteen UI samples retained that pose
  from 23:57:28.190786 through 23:58:08.332592.
- Reconnect f/1 at 23:57:52.837 received its greeting at 23:57:52.853 on the same
  import, without automatic replay. GUI Recompile completed at 23:58:49 with
  zero errors. GET factor at 23:59:23.321 returned 10 at 23:59:23.336.
- Positive `runedit` requested Jan2 00:00:52.918, Started 00:00:52.932,
  Finished 00:02:03.297. Native Run showed all tasks stopped; I/O Monitor at
  00:04 showed bytes 9/10/11=63/4/91. Android samples 00:04:49.481131 and
  00:04:52.603102 both showed final joints (25,-25,40,40,-30,-25).
- No app restart or USB/IP reimport since the baseline. Final process IDs,
  transport 16 and horizontal lock accelerometer_rotation 0/user_rotation 1
  remained unchanged. Saved-point snapshot SHA256 remained
  d2594880dee3e62a6f6ebc20e67f7b9d21cc6d575f548dfb76c5022e5c9f1a58.
  Owned Main.prg SHA256 remained
  C4E958737B051B4C66F779007BE338BB6463F2A8104063E675F57AFFC85A2E1B.
  Original user programs were not edited. Continue using owned `runedit`;
  `main` would rewrite saved P299.X=91 to 77.

Evidence: docs/superpowers/reports/2027-01-01-ui-speed-active-reconnect.md and
docs/superpowers/reports/evidence/2027-01-01/ui-speed-active-reconnect.json.
Private trace: .work/ui-speed-jan1.err.log; pose captures:
.work/ui-speed-active-accepted.jsonl and .work/ui-speed-final-pose.jsonl.
UI sample timestamps precede hierarchy acquisition, not precise motion latency.
The acceptance is a native logical disconnect, NOT a physical USB cable cut.

### Remaining work and next step

Investigate native RC+ CPU/private-memory growth and ghosted/input-delayed UI.
Windows reported System.OutOfMemory and severe resource pressure during this
attempt; prompt protocol responses and successful motion do not explain or
resolve every UI stall. Do not reuse the passive ClrMD stack probe: a running,
unsuspended process is not a supported coherent stack snapshot. Its empty
frames cannot establish a native-code or GC cause. The later GUI comparison
kept the same process and found about 0.325 core of CPU activity even with no
controller traffic and no MDI pane; private memory stayed at 2.871 GB. Reopening
Run retained factor 10; maximizing RC+ restored controls clipped below the
viewport. These observations do not establish a permanent UI-stall fix.

Later CLR performance-counter reads succeeded under the usual Windows profile;
the sandbox-only _Global_ view was an access limitation, not missing counters.
All12 samples00:14:53.9835439-00:15:05.0788069 identified PID76284. CCWs
413629->413498 (range413470-413756), managed heap48948540 bytes and CLR
committed50286592 bytes differ from the roughly2.871 GB process-private
allocation. Sampled %time-in-GC values describe the latest GC-cycle interval,
not an average CPU fraction for the whole series. Do not infer a leak owner.

Resetting ONLY the Computer Use node_repl client left RC+/Android processes
unchanged. Five later samples00:16:23.6106167-00:16:43.6628892 span20.0522725s;
CCWs stayed413454-413771, ending413605. No retained-wrapper collapse was
observed; this is not proof of the underlying cause. Counter series are tracked
in docs/superpowers/reports/evidence/2027-01-01/rc-ui-resource-counters.json.
WPR failed0xc5580612 before capture even with administrator access: no ETL and
no active capture. Do not repeat the unsupported passive ClrMD read or claim
the failed trace produced evidence. All diagnostic helpers remain in.work;
no product-code change was made for these measurements.

An additional native idle reconnect/Recompile passed00:10:13 with zero errors.
At00:17, a non-target Power Options window was in front of RC+ and was left
untouched. RC+ remained USB connected with no active job; final IDs remained
76284/18584/56844/78700. Continue supported read-only investigation of retained
interop ownership and native UI resource behavior; the cause remains open.
The pre-run speed-factor SET/GET and retained value are accepted; live override
is not implemented by this checkpoint. Physical USB faults and recurring ADB
authorization remain separate under 16/24. Full inventory retains 29 stable IDs:
1/21/29 closed with scoped acceptance and 26 pending categories. Inspect the
current owned exporter before any recovery; never launch a competing exporter.

## Historical first acceptance — idle USB reconnect/compile/run cycles (2027-01-01, UTC-6)

The user resumed RC+ and tablet access. Current implementation is committed and
pushed as **60bf29c** on feature/epson-controller-emulation. This supersedes the
paused RED checkpoint below, which remains historical evidence.

Exact global start f/1 now receives the simulator greeting. Exact global end
f/4 replaces the logical handler on the same TCP stream, fencing old emit/abort
callbacks and queued replies before cleanup. Project/points/I/O survive;
staged uploads and peer registrations are released. No automatic task replay.
Focused tests24/24; full unit/APK build1302 discovered,1301 passed,1 skipped,
zero failures/errors, BUILD SUCCESSFUL2m1s. See
.work/reconnect-full-green.log and the reconnect report. Fast APK installation
passed:56,215,386 bytes in0.245s, local/device SHA256
608CE608729F6944B42D965820A1591DC7F50D937E423FD0E2A8DC3EFB6663F4.

### Hardware acceptance

- One USB/IP import at10:03:58, exporter53784,
  .work/reconnect-jan1-acceptance.err.log. Initial f/1 at10:05:56.949 received
  an immediate greeting; native GUI Recompile passed at10:08:25.
- First native GUI Disconnect f/4 at10:08:57.424; reconnect f/1 at10:09:15.673
  received an immediate greeting. GUI Recompile passed at10:10:26 without1807.
- The user manually accepted the run confirmation after Computer Use could
  not activate its ghosted modal. `runedit` then ran10:19:10.188–10:19:19.463.
  Actual Android UI samples in .work/reconnect-jan1-user-confirm.jsonl include
  joints(14.3,-14.3,22.9,22.9,-20.7,-17.7), then
  (24.4,-38.7,68.2,26.3,-45.2,-11.8), then home(25,-25,40,40,-30,-25).
  Native RC+ I/O Monitor showed bytes9/10/11=63/4/91.
- Second native Disconnect f/4 at10:21:01.312 and reconnect f/1 at10:21:36.723
  also received the immediate greeting. Native GUI Recompile completed at
  10:23:01 with zero errors. Root accepted the second run confirmation using
  Space; `runedit` start request10:25:32.439, Started10:25:32.459 and
  Finished10:25:41.361. Android .work/reconnect-jan1-run2.jsonl captured
  (19.4,-17.0,31.9,13.2,-23.9,1.0) at10:25:35.447639 and final home.
  Native GUI I/O again showed63/4/91. **Item29 is accepted for idle logical
  Disconnect/Connect followed by compile/run on one USB/IP import.**
- No app restart or USB/IP detach/reimport after the acceptance baseline:
  RC+48116, Android17472, ADB49024, transport13. Earlier RC+17608 disappeared
  before this baseline and was opened again before the test; do not include
  that preparation phase in a no-restart claim.
- Saved points hash verified unchanged again at10:26:
  d2594880dee3e62a6f6ebc20e67f7b9d21cc6d575f548dfb76c5022e5c9f1a58.
  Owned Main.prg hash unchanged:
  C4E958737B051B4C66F779007BE338BB6463F2A8104063E675F57AFFC85A2E1B.
  Original user programs were not edited. `runedit` uses savedX91;
  `main` would rewrite P299 to77, so continue with `runedit`.
- Actual orientation settings are accelerometer_rotation1/user_rotation3,
  unchanged by this work. Automatic rotation was enabled at the baseline.
  Android remained Awake. This is **not** a fresh locked-landscape0/1
  acceptance test. An attempted speed-factor25 UI edit did not take effect;
  actual factor was100, so do not claim a factor25 execution.

Sanitized evidence:
docs/superpowers/reports/evidence/2027-01-01/usb-reconnect-hardware.json.
The metadata wrapper .work/reconnect_trace.py/exporter53784 is intentionally
left active to preserve the delivered connection. It was not replaced with a
different exporter after acceptance. Never start a second exporter.

### Next step

Investigate the RC+ UI stalls/ghosted controls and speed-factor field behavior
under inventory25/26, and recurring ADB authorization under16. Active-task
disconnect and repeated physical drops remain separate acceptance work; they
were not certified by these idle logical reconnections. Full inventory keeps
29 stable IDs:1/21/29 closed with scoped acceptance and26 pending categories.

## Historical pause — USB 1807 cause confirmed; WIP, tests RED (2026-12-31)

The user is taking back the computer and tablet. No more UI/hardware operations
until asked to resume. This checkpoint is **not an accepted fix**. Last accepted
version remains 6831458 and the APK documented below.

### Confirmed cause and current code

Actual RC+ GUI Disconnect/Connect on one USB/IP import reproduced 1807 while ADB
remained device (transport8). Connect sends exact A=0 B=0 opcode0x0f parameter1
length0 body=00 00 00 00. Android rejected it with0x66/4660. Initial connection
worked using the unsolicited TCP greeting; reconnect lacked a greeting. The
bridge delivered the rejection correctly and had empty buffers: not an ADB or
UNLINK defect. Disconnect sends exact A=0 B=0 opcode0x0f parameter4 length0
body=01 00 00 00. It releases channels3/1 but leaves channel2 and peer state.
See docs/superpowers/reports/2026-12-31-usb-logical-reconnect.md. Private metadata
captures: .work/reconnect-trace2.err.log and .work/reconnect-trace3.err.log.

EpsonSimulationProtocol.kt now answers exact f/1 with its own greeting,
idempotently; strict isSessionDisconnect validates the full f/4 envelope.
Two new base tests first failed as expected:12 tests/2 failures. **No GREEN run
of those base tests yet.** Code review found no issue in these predicates.

EpsonLogicalSessionTest.kt adds five regressions: same-TCP replacement,
non-reset controls, stale emit/abort callbacks, queued old replies with blocked
writer, real project/points/I/O/upload retention. RED actually ran:5 tests,
4 failures,0 errors,8.27s; .work/logical-session-red.log. The printed Kotlin
daemon marker AccessDenied warning did not prevent execution of these tests.
**EpsonTcpServer.kt is UNCHANGED.** No build remains active from the agent.
No new APK assembled/installed; do not call this branch green or accepted.

### Next implementation and acceptance

1. On exact f/4, invalidate the old logical generation before closing its
   handler; discard queued old-generation batches and suppress old emit/abort
   callbacks. Recreate via sessionFactory on the same TCP connection. Do not
   reuse closed handlers, reset on f/1 or individual0xa8 releases, or alter
   USB UNLINK. An already-writing frame may finish; queued old frames must not
   leak into the replacement generation.
2. Preserve AppSessionViewModel owner-thread ordering. Existing session.close
   cancels pending runtime actions, releases staging and disconnects owned
   tasks without resetting project/points/pose. A motion.cancel callback must
   not abort the replacement TCP session. Get the five regressions GREEN.
3. Run focused tests and full :app:testDebugUnitTest :app:assembleDebug using
   quoted '-Pkotlin.compiler.execution.strategy=in-process', established JBR/
   Gradle paths, --no-daemon and normal BATMAN profile. No concurrent Gradles.
   Base RED tool session16373 retained a pipe after launcher exit; this is not
   evidence of an active compilation.
4. Install once by fast ADB transfer; use Start-AndroidSimulator.ps1, never
   monkey; verify landscape0/1. Record Android/RC+ PIDs after installation.
5. On one USB/IP import, test initial Connect plus at least two native GUI
   Disconnect/Connect cycles, compile and execute the owned task in Android.
   Verify no app restart, detach/reimport or replay, preserved point files,
   observed motion and native I/O. Test first Connect too: it can receive both
   the initial TCP greeting and the explicit f/1 reply. Hardware gate pending.
6. Update report, inventory29 and HANDOFF, then commit/push. Recurring ADB
   authorization (item16) remains separate and unresolved.

### Environment at pause

- RC+ PID37528 remains on owned RAUsbLab/robot1.pts; last commanded state
  Sin conexión, no task running. Original user program never edited.
- Owned Main.prg SHA256 remains
  C4E958737B051B4C66F779007BE338BB6463F2A8104063E675F57AFFC85A2E1B.
  runedit uses savedX91 route; main overwrites P299 with77.
- Android PID6231 observed before tests; installed APK unchanged. USB server
  started through panel, orientation unchanged. ADB PID40576/device8. No
  daemon/key/authorization changes or permission prompts this increment.
- Temporary exporters43016/42660/41460 retired. Normal exporter **PID24540**,
  .work/reconnect-acceptance-usb.err.log, started08:28:09 UTC-6. Last log only
  listener startup: do not assume imported or negotiated. Check on resume;
  do not create a second exporter. No hardware commands after user pause.
- Full inventory: docs/KNOWN-REMAINING.md,29 stable IDs/27 pending categories.
  This WIP does not close item29.

## Partial points/editor checkpoint — functional acceptance passed, direct USB reconnect remains open (2026-12-31 01:51 UTC-6)

Current work implements independent coordinate/flag definitions, native partial .pts,
RC+ editor queries/notifications, bounded bidirectional file transfer and committed
point edits used by the next source run. Project GUID plus generation invalidate
stale A→B→A views/downloads. Native Windows COM exported three generated files
byte-for-byte (98,367/98,367/93,633 bytes); the download transfer checksum was the
cause of error 1553 and is now verified with the actual client. No cryptographic
protection was involved. API 24-compatible date handling retained.

Implementation c6120e1, metadata parser fix 4d2c082 and upload preparation fix 63933f6
are pushed to the authorized GitHub branch. File inventory
0x236/0x237 is implemented; actual native API returned exact counts 5/2/0 with
result 0 and subsequent byte-for-byte exports passed. See the project-enumeration
report. Latest full unit+APK build passed: 1295 discovered, 1294 passed, 1 skipped,
0 failures/errors; .work/gui-save-final-build.log, BUILD SUCCESSFUL in 1m22s.
Independent review is clean; Android-test APK assembly passed earlier in this
increment. Installed APK SHA256
8C9D1423B6B725533EEF5997D91B2C281B94B96283E4905C2BD4AAF4417CFFA2
fast-pushed 56,215,386 bytes in 0.884s; device hash matched, installation Success.
These gates include both metadata and exact upload-preparation-mode corrections.

User additionally reported screen sleep and repeated ADB authorization. Screen
policy previously covered only a running RC+ server; visible Visual Lab without
server lacked KEEP_SCREEN_ON on the actual tablet. It now stays awake for visible
Visual Lab OR running server. JVM RED 2→GREEN; corrected actual tablet UI test
passed 1 test/4.089s (.work/screen-awake-android2.txt), verifying flag transitions
and unchanged activity orientation. This is not a prolonged idle experiment.
Repeated authorization remains unresolved: see the sanitized double-request report;
no keys were regenerated, no permissions revoked, no daemon restarted this turn.

Only owned RAUsbLab/Main.prg was replaced with UsbPartialPointInspection.prg after
verifying its old contents exactly matched our UsbSavedLabelRoute.prg. Original
programs untouched. RC+ froze opening the old point editor offline; the guarded
owned process 26132 was stopped and the app reopened on RAUsbLab. No task running.
Normal bridge restored 01:28:05 as PID 12088, .work/partial-editor-final-usb.err.log;
USB import/transport-ready 01:28:16. Temporary relay 38672 and experimental exporter
36980 were removed after command-line verification; old PID 38420 is historical.
ADB PID 40576 remains device/transport 7, without restart/key changes or a newly
reported authorization prompt. RC+ was intentionally disconnected for installation.
Its delayed editor finished X=90; RC+ PID 37528 was not closed or killed.
Visual Lab USB server is active again at 01:33. Landscape settings remain 0/1.
Never adb monkey. Do not create a second exporter.

RC+ GUI Rebuild passed 00:51:38; main ran 00:52:30–40 and native I/O Monitor showed
bytes 9/10/11=62/4/77. Late Android samples show only final joints
(25,-25,40,40,-30,-25); do not claim intermediate trajectory observed.
Editor lists robot1/partial_stage; robot1 P299 shows X=77, other coordinates blank.
GUI edit X=88 then Save All 01:00:25 failed 4660 due additional editor metadata;
that parser defect is fixed in installed 4d2c082. Native editor fills undefined
coordinate/configuration defaults on editing this row; saved mask 384 is observed
RC+ behavior, not a parser invention.

GUI Rebuild passed 01:12:17. runedit 01:13:17–26 produced I/O 63/4/88. Android
captured intermediate joints (22,-22,37.8,38.7,-30,-19.5), then final
(25,-25,40,40,-30,-25). This historical run followed Rebuild.
Save All X=89 failed 01:16:54; X=90 failed 01:26:42. The latter capture shows
0x97 parameter 65537 (0x10001), length 35 → 4660; code accepted only parameter 1.
Installed 63933f6 now accepts exactly modes 1 and 0x10001.

Actual GUI edit P299.X 90→91 and Save All around 01:36/Ctrl+S 01:37:03 passed:
transmission status robot1.pts, modified asterisk cleared, no 4660. The owned
GUID's Android current.snapshot contains robot1.pts (2097 bytes), exact match
to Windows and X=91; private evidence .work/gui-save91-snapshot.json.
At that save check the latest compilation was 01:33:49. Android persistence
was checked before Start. No manual Rebuild followed, but Start triggered an
automatic compilation at 01:40:38; do not claim zero recompilation.

GUI runedit at factor 25 ran 01:41:02–32 with native I/O 63/4/91. Android
.work/partial-runedit91-motion.txt has 14 samples/9 distinct poses, including
(5.3,-5.5,8.9,9.2,-7.1,-6.1), route (22.8,-21.3,36,25.6,-24.9,-6.4),
(25.4,-34.8,61.3,28.4,-44.2,-15.3), (22.6,-37.2,65.5,24.3,-46.6,-7.8),
then final (25,-25,40,40,-30,-25). Normal GUI execution, including auto-build,
passed; absolute no-recompilation execution is not demonstrated.
Direct RC+ reconnect failed 1807 at 01:45:31 while ADB stayed device. Detaching
and reimporting only verified loopback USB/IP port 01 at 01:46:17 restored it
without closing RC+ or Android. No task replay occurred. The saved snapshot hash
remained d2594880dee3e62a6f6ebc20e67f7b9d21cc6d575f548dfb76c5022e5c9f1a58.
Second GUI runedit 01:48:35–01:49:05 again returned 63/4/91, with changing Android
poses and final home observed at 01:49:16. The nine-sample log is
.work/partial-runedit91-reconnect-motion.txt. No new compile was reported in that
second execution. The first edited run did include automatic compilation.

Functional points/editor items 1/21 are accepted with this explicit transport
limitation. Next: investigate native RC+ reconnect within one USB/IP import
(item 29); greeting-on-TCP-accept is only a review hypothesis, not a proven cause.
See docs/superpowers/reports/2026-12-31-partial-points-editor-acceptance.md and its
sanitized evidence/2026-12-31/partial-editor-hardware.json. Keep IDs 1–29 in
docs/KNOWN-REMAINING.md: two scoped closures and 27 remaining categories.
Final checks: one ADB daemon 40576, RC+ 37528, exporter 12088; temporary capture
processes absent. Android Awake, landscape 0/1, system stay-on false. Original
program untouched; owned fixture hash unchanged during acceptance. Full SPEL/RC+
parity, seamless reconnect and permanent USB reliability are not claimed.

## Saved points/labels checkpoint — accepted on Android, 2026-12-30 23:29 UTC-6

SavePoints/PLabel/PLabel$/PNumber, bounded local String expressions and durable
project point files are implemented. Full JVM+APK passed:1229 discovered,
1228 passed,1 skipped,0 failures/errors. APK C380A1FD4938FA4A4571ECB7AF5ED3BEACB0060BA0929587E2B0D82A7E3A7A69
fast-installed successfully with matching device hash. Native reference cleanly
released11002. Owned RC+ project RAUsbLab/Main.prg contains
UsbSavedLabelRoute.prg. Original programs untouched. Implementation d2eeae4
was pushed to feature/epson-controller-emulation before hardware acceptance.

Actual RC+ GUI USB Rebuild passed23:24:56; main ran23:25:34-23:25:53,
with changing Android joints and native I/O bytes9/10/11=60/4/103.
Closed and reopened only the app without clearing data, reconnected USB,
rebuilt23:28:32, then ran restore23:29:08-23:29:23. Android again traversed
the stations, and native I/O confirmed61/4/103. Restore never calls SavePoints;
the saved snapshot hash remained unchanged across recreation and this run.
Both routes returned to(25,-25,40,40,-30,-25). Horizontal settings0/1 retained.
No new EOF during either task; deliberate restart/server-off events are excluded.
No task is running. RC+ remains on USB with its result monitor open.
Use current exporter .work/local-winding-usb.err.log and USB(default).
Plan/reports:docs/superpowers/plans/2026-12-30-saved-points-labels.md and
reports/2026-12-30-{point-label-save-reference,saved-points-acceptance}.md.
See explicit subset limits: partial-point coordinate/flag teaching fails closed,
local scalar strings only, no ExportPoints/editor sync, descriptions omitted.
Continue with another remaining capability; do not repeat this accepted gate.

## Point access checkpoint - accepted on Android, 2026-12-30 22:54 UTC-6

Implemented CX/CY/CZ/CU/CV/CW reads and setters, Dist, PDef, PDel and
ClearPoints in the shared source/runtime. Native Virtual probes established
raw-coordinate vs base-distance semantics, metadata retention, fractional
access selectors, PDef truth/syntax and PDel partial upper-endpoint failure.
Here queries synchronize with completed motion; nested calls execute once in
source order. Original coordinate bounds remain +/-2000mm and +/-360degrees.

Full :app:testDebugUnitTest :app:assembleDebug passed in1m18s:1191 discovered,
1190 passed,1 skipped,0 failures/errors. Fourteen new point-access tests pass,
including the guarded measured-spiral program. Independent review found no
remaining issues. APK SHA256:
3A9C0B448E909561739034FD50E6BA7C785B156D0C8D219330F077F22ADC6728.
Fast push56,637,917 bytes/0.954s, matching device hash, pm install Success.

Actual RC+ GUI USB connected, compiled22:53:11 and ran main22:53:41-22:53:51.
Android displayed changing joints through the four rising inspection points
and returned to(25,-25,40,40,-30,-25). RC+ I/O Monitor visibly confirms
bytes9/10/11=59/4/0. Horizontal lock remains0/1. No new EOF during this run.
Only owned RAUsbLab/Main.prg changed to UsbMeasuredSpiralInspection.prg;
the user's original program was not touched. No task is currently running.

USB/default and existing exporter retained (.work/local-winding-usb.err.log).
No wireless fallback, ADB key change, permission revocation or new driver.
Both native probes cleaned up; reference11002 lease released before Android.
Use Start-AndroidSimulator.ps1, never adb monkey, to preserve rotation lock.

Plan:docs/superpowers/plans/2026-12-30-point-access.md (all7 steps complete).
Reports:docs/superpowers/reports/2026-12-30-point-access-{reference,acceptance}.md.
Raw device/vendor files stay ignored. Scope limits: broader native raw coordinate
ranges, CR/CS/CT/additional axes, SavePoints/PLabel/PNumber and controller-global
persistent point memory are not added. Older motion/point-definition indexing
remains strict, while new access selectors use native truncation. Full SPEL and
permanent USB reliability are not claimed. Continue with another remaining
capability; do not repeat this completed acceptance gate.

## Local administration/winding checkpoint - accepted on Android, 2026-12-30

The requested Local and winding increment is implemented and hardware-accepted.
RC+ GUI Rebuild passed22:32:13 UTC-6 and ran the isolated main22:32:38-22:33:06
through the USB bridge on the real Android tablet. Live tablet joint samples
show the calibrated figure, continuous J4/J6 crossing through180 to190, and
return to final joints(20,-20,35,170,-25,170). Native RC+ I/O Monitor confirmed
byte9=58 and bytes10/11=11. No task is running; RC+ remains selected on USB.

Implemented Local(n)/LocalDef/LocalClr, dynamic/direct/pair/3D calibration and
BaseU, J4Flag/J6Flag functions/setters, LJM modes1..4, AutoLJM, continuous Move
winding crossings and endpoint refinement. Point arguments snapshot recursively.
Read the native reference and acceptance reports for semantics and limitations.

Full build before this hardware-only acceptance:1177 discovered,1176 passed,
1 skipped,0 failures/errors;1m5s. No production code changed afterward.
APK SHA256 DB1E3C4119727D00347CEAE34F0BEB2CAD1AC3ABEC0009546B7E918C3F64EED1.
Fast ADB transfer56,635,205 bytes/0.977s, device hash matched, pm install Success.
The single-top launcher and actual post-run settings preserved horizontal lock:
accelerometer_rotation=0/user_rotation=1. Only owned RAUsbLab/Main.prg contains
repository UsbCalibratedWindingInspection.prg; original user programs untouched.

The previous ADB blocker was recovered after the user's physical reconnection.
Transport-ready22:31:42; no new EOF during the accepted compile/run/result check.
Earlier drops22:24:12/22:27:10 are recorded and their underlying cause is not
claimed fixed. No wireless fallback, key regeneration, permission revocation,
driver installation, data wipe or device reboot was performed for this run.
Existing exporter logs are .work/local-winding-usb.err.log; do not duplicate it.
The earlier attempted PID9104 failed with port3240 occupied; it is not active.

All8 checklist steps for this increment are complete. Next development should
select a remaining simulator capability, not repeat this completed gate. Full
SPEL/controller parity is still not claimed: display-only Local/flag commands,
exact180-degree LJM tie parity, persistent controller configuration and general
singular-reference handling retain the documented limits.

Plan: docs/superpowers/plans/2026-12-30-local-administration.md.
Evidence: docs/superpowers/reports/2026-12-30-local-admin-acceptance.md and
2026-12-30-local-admin-reference.md. Raw device XML/screenshot/build logs remain
ignored in .work. Earlier checkpoints below are historical, especially old
Local/winding limitations.

## Local/winding checkpoint — 20:57, 2026-12-30 (accepted on Android)

Implemented ordered @0..@15 Local conversion, separate /n relabeling, source
/J4F0..127 and /J6F0..127 overrides, imported winding metadata, and Here winding
capture. IK selects matching equivalents within the existing C4 limits. A
96-case boundary sweep exposed 26 reconstruction misses; candidate-only numeric
canonicalization fixes exact half-turn and physical-limit roundoff without
relaxing raw capture classification, joint limits or collision checks.

Full JVM: 1135 discovered, 1134 passed, 1 skipped, 0 failures/errors. APK build
and fast USB installation passed (56,624,559 bytes in 1.029s). APK SHA256:
31CA695E564421D6BEF978A89C10B1C70046FDB910A7612B798C268D87B90DD7.
RC+ GUI compiled at 20:55:58, then ran UsbTiltedFixtureInspection on Android
20:56:34–20:57:06. Changing joints were observed on the tablet; final displayed
joints (20,-20,35,190,-25,210) and native RC+ output byte 9 = 57 confirmed.
This task uses two tilted Locals, Here conversions, J4/J6 winding selection and
TLV/TLW rotations. Original user projects untouched; only owned RAUsbLab/Main.prg
contains this new repository fixture. No task is currently running.

USB selected, Android Visual Lab/server active. Exporter PID 39096, logs
.work/local-winding-usb.*.log; no EOF during acceptance. No automatic wireless
fallback. Horizontal lock remains accelerometer_rotation=0/user_rotation=1.
Never launch with adb monkey; use Start-AndroidSimulator.ps1 (single-top).
Evidence: docs/superpowers/reports/2026-12-30-local-winding-acceptance.md and
2026-12-30-local-winding-reference.md; plan of the same date is checked off.

This increment is complete. Remaining: Local(n), multi-point calibration,
J4Flag/J6Flag scalar functions/statements, LJM, continuous-path winding
transitions, broader SPEL and generic scene behavior. Move still rejects a
configuration/winding change within a linear segment; choose it with Go first.
Singular configurations remain conservatively limited. Do not claim full RC+
parity or permanent repair of earlier USB drops. Checkpoints below are historical.

## Here/tool offsets checkpoint — 20:37, 2026-12-30 (accepted on Android)

Implemented native XY defaults R/A/NF/J4F0/J6F0 in static/runtime paths, current
TCP Here capture at the coordinator execution boundary, TLX/Y/Z and TLU/V/W
sequential tool-relative offsets. Numeric native-reference evidence is in
here-tool-reference report; new UsbToolFrameInspection task captures/returns
Here and traverses a tool-frame rectangle with local rotation. Original projects
untouched; only owned RAUsbLab/Main.prg contains the new test.

Final JVM1117:1116pass/1skip/0failure; APK build passed and fast installation
succeeded (56,624,559 bytes/0.945s, pm install Success). Actual RC+ USB compile
20:31:53 passed; Android task20:32:27-20:32:42 completed with byte9=56 and pose
(20,-20,35,20,-25,-15). Recompiled20:36:13 after testing the launch command,
repeated20:36:59-20:37:14 and verified the same final pose. Evidence in
docs/superpowers/reports/2026-12-30-here-tool-inspection.md. Unsupported: nonprincipal winding,
ambiguous singular captures (except measured all-zero capture), singular motion,
@local conversion, extra axes and wider SPEL subset. Do not claim full parity.
Exporter replaced after isolated native probes: PID35244, logs
.work/here-tool-usb.*.log. USB remains default; no wireless fallback.

Never launch with adb monkey: its cleanup resets rotation and releases the
user's lock. Use tools/windows-usb/Start-AndroidSimulator.ps1; its single-top
activity launch preserves the open Visual Lab and current pose. The initial
plain am-start candidate created a fresh screen/stopped the server; that test
was corrected and the RC+ session restored before repeating acceptance. Final
launcher test preserved all six nonzero joints, RC+ SIM and rotation settings
accelerometer_rotation=0/user_rotation=1 (landscape locked). No app orientation
override was added. Current RAUsbLab contains UsbToolFrameInspection; Android
server active, USB selected, no task running. Original user programs untouched.

Scope of this checkpoint complete; next backlog remains @local conversion,
nonprincipal winding and broader general SPEL/scene support. TLV/TLW have
numerical/software coverage, not physical movement acceptance in this task.
Do not claim full RC+ parity or permanent repair of earlier USB drops.
## Point expressions/configurations checkpoint — 19:48, 2026-12-30

Implemented source point copying, +/- point arithmetic and XYZUVW adjustments;
explicit arm/elbow/wrist flags now select matching C4 IK branches. .pts flags
and zero winding constraints propagate through static/runtime execution. Native
reference measurements corrected RHS precedence and hand-dependent wrist/elbow
classification. See both 2026-12-30 configuration reports for evidence/limits.

Full JVM:1108 tests,1107 pass/1 skip/0 failure. APK installed fast (0.947s).
Actual RC+ USB compilation19:46:51 passed; Android task19:47:15–19:47:58 completed
with byte9=55 and return pose(20,-20,35,20,25,-15). UsbPointStaircase changes both
wrist and elbow configurations then follows calculated elevated points. Current
owned RAUsbLab contains that task; no tasks running, RC+ USB selected. Original
user projects untouched. Left-hand branches tested numerically, not Android.

Next: align omitted source posture defaults with native XY defaults; extend
Here/@local/tool-relative point expressions, nonzero winding and generic scene
behavior. Existing unspecified source flags intentionally remain nearest-seed;
do not claim native parity. Historical USB issue remains unresolved. No new EOF
in the acceptance run after19:46:04. All previous checkpoints below historical.
## Indexed points checkpoint — 19:29, 2026-12-30

P(expression)=XY(...) and Go/Move P(expression) now execute with runtime indices,
Tool and Local. New UsbIndexedPoints creates five points in a loop, traverses
an elevated quadrilateral and returns. Invalid and undefined indices fail before
motion; side-effecting indices evaluate once. Full JVM 1096:1095 pass/1 skip.
APK installed by fast push (0.928s). Actual RC+ USB compile 19:28:44 succeeded;
Android execution 19:29:09–19:29:26 finished with byte9=54 and expected pose
(20,-20,35,20,25,-15). Current owned RAUsbLab contains UsbIndexedPoints; no task
running. Original user projects untouched. See indexed-points report for hash.
Still pending: IK branch configuration semantics, general point arithmetic,
Here/PDef, wider SPEL and generic scene behavior. Do not claim full parity or
permanent USB repair. Earlier checkpoints below are historical.
# Epson RA Simulator — general RC+ runtime, 2026-12-30

## Current priority and verified increment

Latest checkpoint19:16: diagnostics also implemented and physically verified.
Full JVM1092 tests:1091pass/1skip/0fail. Final APK installed by normal fast push
(0.895s), SHA2561905162C286B4B4F2A8601BC0ADCBBC351BB470A7B99AC3DE50950393AFC3304.
Android connection panel now displays bounded program-open and task-abort
diagnostics separately from USB errors. Actual Print123 negative fixture was
rejected19:14:12 with visible Unsupported source statement; USB stayed connected.
Restored UsbParametricSweep and compiled19:14:41, clearing the diagnostic without
reconnect/restart. Stop verified19:15:24 with stable pose in two Android samples;
manual restart19:15:54 finished19:16:36, native byte9=53 and expected return pose.
Current RAUsbLab/Main.prg is UsbParametricSweep, no tasks running, cell empty
after APK replacement, RC+ USB connected. Previous roundtrip checkpoint below
was verified on the preceding APK. No new EOF after19:13:36 deliberate reimport.

User explicitly redirected work away from Emotions-specific development. Make
the general Android simulator work well from RC+, using varied programs and
real Android acceptance. Original user programs remain untouched. Retained
Emotions/scene design documents are backlog, not active acceptance criteria.

General Double source types and Abs/Sin/Cos/Sqr/Atan2 implemented; no weakened
limits or fake success. Full JVM1090 tests:1089pass/1skip/0fail; Windows85pass.
New UsbParametricSweep has integration coverage for guarded six-axis and
calculated Cartesian motion, pause/resume, stop/restart and argument order.
APK installed via normal fast ADB push(0.955s), pm install Success. Read
docs/superpowers/reports/2026-12-30-general-runtime.md for hash/evidence/limits.

Actual RC+ USB Android: new sweep compiled19:01:47, ran19:02:19–19:03:33
including verified pause/continue, final byte9=53 and expected six-axis pose.
Different task UsbSensorRoundTrip compiled19:04:58, ran19:05:36–19:06:25;
Android showed source->destination->source, native monitor input8=1/output0=0,
success74/outbound76/return77 set and busy73/error75 clear. No local demo run.
Only owned RAUsbLab/Main.prg changed; currently contains UsbSensorRoundTrip.
RC+ remains USB connected, no running tasks; Android cell ready with part back
at origin. Current exporter PID1968, logs .work/general-sweep-usb.*.log.
No EOF since19:01:13 through final verification; historical USB root cause is
still unresolved. Do not claim complete SPEL/parity or permanent USB repair.

Next general work: add precise source locations/start rejection reasons to the
new diagnostics, then complete point/configuration and generic scene behavior with guarded tests.
Do not resume the Emotions-only roadmap. Public report records hardware scopes;
raw captures/vendor binaries/user source stay ignored under .work.

## Latest checkpoint 22:13: instrumented repeat passed; cause remains open

7d0b223 pushed: EOF diagnostics distinguish backend-android vs usbip-client,
read stage/counts and monotonic activity age, without payloads/identifiers.
All85 Windows bridge tests pass. Exporter reloaded while disconnected, PID27056;
logs .work/runtime-usb-diagnostic.err.log. No APK/timeout/power/driver change.
One same-user native daemon recovery AFTER22:01 failure returned authorized
without another prompt: grant survived a genuine failure. Android retained pose,
listener and ordinary peer-disconnect log; no timeout/queue error recorded.
User says it is not the cable; no cable diagnosis is established or required.

Transport restored22:05:49, RC+ compile22:06:51 passed, Run22:07:22-44 completed
on Android at(35,-15,25,15,20,-35), native I/O byte9=65. Passive observation
22:06:32-22:12:34 passed361.609s, same backend, awake/authorized throughout,
no recovery/new permission/EOF. This exceeds the suspected five-minute period;
do not assert an absolute session timeout. No task active, RC+ USB connected
at final observation. Sampler exited normally; no recovery watcher is running.

Underlying repeated USB read/write failures remain unresolved. Next failure
can now be correlated by EOF side/activity age with ADB and Android logs.
Do not claim this instrumented success fixes all earlier failures. Preserve
increment remains100% of its bounded scope; overall USB repair is incomplete.

## Historical checkpoint 22:02: post-reset USB recurrence

IMPORTANT: after the passing bounded repeat below, native ADB again logged
read-failed/write I/O error22:01:45.432; exporter closed22:01:45.433 and device
is offline. RC+ disconnect popup dismissed; now Sin conexion, no active task.
Authorization reset did NOT fix transport stability. Both routes completed
before this later failure. Do not mistake the passing181.563s for permanent
repair. Asked user whether a known-good alternate data cable is available
for a controlled comparison; do not repeatedly revoke grants/restart daemons.

## Historical checkpoint 22:01: authorization reset and real USB repeat

User revoked Android USB trust and accepted this computer with always-allow.
One bounded native daemon restart recovered authorized device; bridge restored
21:56:36. RC+ compile/upload21:57:53 and21:59:43 both passed. Actual Android
runs21:58:21-43 and22:00:06-27 completed, byte9=63 then64, final joints
(-25,-25,45,-20,35,25). Passive sampling passed181.563seconds, unchanged backend,
awake/authorized throughout, no daemon restart/recovery/new prompt during it.
Positive fixture remains restored. No task active; RC+ USB connected at check.

Earlier sustained run FAILED21:51:29. ETW identifies Android BULK-IN endpoint
0x85 USBD_STATUS_XACT_ERROR before the virtual Epson withdrawal. This proves
a USB transaction failure, NOT which cable/port/firmware/driver caused it.
No preceding Samsung suspend was established; no power policy/driver changed.
Both temporary ETW captures stopped. Raw traces and identifiers stay ignored.

56ecbf8 already pushed: passive observer avoids invoking ADB when its daemon
is absent (documented probe/exit race),80 Windows tests passed. This fixes a
diagnostic side effect, NOT the root cause of all drops. See the USB authorization
diagnosis report for failed and passing intervals. Do not declare USB stability
or authorization recurrence permanently fixed from this bounded passing repeat.
No new APK required; Preserve implementation remains fully hardware accepted.
Next: verify durable consent after a future genuine transport failure and isolate
the transaction error with a controlled cable/port comparison if it recurs.
Do not loop daemon resets, replace host keys, bypass consent or auto-fallback.

## Historical checkpoint 21:36: Preserve increment complete

Negative allocation test now PASSED on actual RC+ USB Android. After recovery,
native recompilation/upload completed21:34:42. Started main21:34:58; task stopped
before GO, native I/O Monitor byte9=2, Android joint UI before/after identical
(35,-15,25,15,20,-35), no active task. The excessive 4001-cell Preserve resize
did not reach the following movement or success output. Monitor briefly showed
Not Responding then recovered without intervention.

Restored UsbPersistentInventory to owned RAUsbLab/Main.prg using ASCII/CRLF and
compiled/uploaded successfully21:35:41. Did not start another route. Current
RC+ USB connected, no active task, Android server active; positive fixture ready.
The source switch intentionally resets preserved counters on the next Run.

Requested increment is8/8 plan items closed (100% of this bounded increment,
NOT all SPEL or the app). All results in preserved-inventory report. Prior
implementation/ADB guard commits remain47e5f2f/ba72440.

USB recovery caveat: interface restart without admin was denied; requested
pnputil RunAs, then restarted native daemon. Android required user permission.
First recovered session dropped21:33:48 and RC+ showed1808 (dismissed). Second
recovery21:34:11 succeeded through negative test and positive restoration.
Do not claim USB drops or repeated authorization permanently fixed. Keys were
not changed; same daemon executable/user and unchanged key metadata observed.
Only RAUsbLab changed; user's program and physical controllers untouched.

## Historical checkpoint 21:31: positive Preserve acceptance complete

Pushed implementation47e5f2f and ADB startup guard ba72440 to
Youteach-org/EpsonRAsimulator, feature/epson-controller-emulation. User explicitly
confirmed this destination and RC+ UI use. Only owned RAUsbLab was changed.
Full Android suite1080 tests/1079pass/1skip/0fail; Windows bridge77/77 pass.

Actual RC+ USB Android: compile/upload21:21:42; Run1 21:22:05-21:22:26 ->
byte9=61 and joints(35,-15,25,15,20,-35). Run2 without recompile
21:23:14-21:23:35 ->62 and joints(-25,-25,45,-20,35,25). App force-stop/relaunch,
Visual Lab/server restart, identical source recompile21:26:02, Run3
21:26:27-21:26:48 ->63 and joints(35,-15,25,15,20,-35). Native GUI Monitor
confirmed each byte; Android UI dumps confirmed motion and endpoints. This
accepts numeric Preserve/Redim/UBound/local arrays including process durability.

Remaining negative case: RAUsbLab/Main.prg currently UsbPreservedAllocationGuard.
Normalize source to ASCII/CRLF before native compilation (LF-only direct copy
gave3100 line1). Normalized negative compiled/uploaded21:28:17, but USB failed
21:28:21 BEFORE Run. DO NOT count negative hardware acceptance as passed.
Expected: byte9=2, pose unchanged, no following GO. Then restore positive source
and compile/upload it. Changing source intentionally resets preserved state.

USB remains unresolved: read-failed/write I/O error, offline even after user
reconnected cable and bounded daemon recovery attempts. Latest recovery21:30:34
device-missing. RC+ Sin conexion, no active task/popup. Do not loop daemon restarts
or ask repeated authorization without new evidence. Do not switch to wireless
automatically. Positive tests completed before this separate drop.

ADB guard rejects implicit startup when CSIDL_PROFILE lookup fails under restricted
token; an existing daemon remains usable. Start native daemon with valid user
token outside restricted environment. This does NOT resolve repeated Android
authorization or physical USB stability. No keys were read, copied or changed.
See docs/superpowers/reports/2026-12-24-preserved-inventory.md for full evidence.

Requested increment:7/8 plan items closed; final negative/restore item pending.
Broader workstream remains4/10 fully closed; broader types/Module, ByRef/recursion,
CP/Accel%, motor/config, compiled-only feasibility and USB recovery still open.

## Active request: finish remaining SPEL/controller capabilities

### Latest checkpoint: Preserve, Redim and local arrays (21:18)

Integrated numeric Preserve/Redim/UBound/local arrays are built and installed.
Full regression: 200 suites, 1080 tests, 1079 passed, one skipped, zero failures
or errors. Reviewed runtime lifetime, allocation, persistence failures and source
intrinsic-name collisions. Fast APK push took 1.281s overall, digest matched and
pm install returned Success. APK SHA256:
EC5BE78A80B6C8EBCD10979CD57D1D53BF71E3E57AC3BB8D2E0053D17662CEB0.

Actual new inventory execution remains PENDING. RAUsbLab Main.prg contains
UsbPersistentInventory; earlier native compile reached linking but upload failed
when USB dropped. Do not treat this as an Android pass. Expected native output
byte9: 61 then 62, then process restart and identical source reload -> 63.

ADB startup failure isolated: Windows profile API returns empty under the
restricted token, producing Cannot mkdir '\.android'. Setting ANDROID_USER_HOME
does not correct ADB's Windows profile lookup. Starting native ADB outside that
restricted token recovered device state without another authorization at21:17.
Bridge transport-ready21:17:49; RC+ GUI connection/compile still pending.
This fixes startup context, NOT proof all USB read-failed drops are resolved.
User is using laptop; GUI availability question pending. No user program edited.

### Historical continuation checkpoint (20:58; superseded above)

User requested remaining-work list/percentage first, then these three features,
a distinct actual RC+ Android task, no user-program edits, frequent updates and
GitHub sync. Reported 4/10 top-level workstream blocks formally closed (40% closure
count, not total app completeness or effort). Existing partial blocks remain open.

Data/model commit b60c819 is pushed: immutable Redim/UBound, numeric snapshot codec,
single active-project durable repository with atomic replacement/recovery and
8 passing new persistence tests. Integrated source/runtime is IN PROGRESS, not
installed. Agent runtime_language owns parser/runtime/controller; byte_output data
implementation complete; usb_monitor owns exact inventory fixture +4 host tests.
Root AppSessionViewModel/MainActivity repository wiring and shorter capability text
are pending integration/build. Do not ship partial code or count RED as acceptance.

New plan: docs/superpowers/plans/2026-12-24-preserve-redim-local-arrays.md.
New report: docs/superpowers/reports/2026-12-24-preserved-inventory.md.
Expected Android positive results: inventory Run61, Run62 reverse path, app process
restart + same source reload -> Run63. Negative UsbPreservedAllocationGuard should
retain output2 and pose. Host fixtures currently RED at open pending source support.

RC+ currently Sin conexion, no task, owned RAUsbLab/Main.prg now contains
UsbPersistentInventory.prg. Native compiler reached linking20:55:57 without syntax
errors, then automatically tried USB despite offline selection and timed out1807;
load cancelled20:56:26, popup dismissed. Not a successful upload. Recreate owned
USB/IP session before next GUI connect. Android old globals APK remains installed,
Visual Lab open, Demo/Enclosure off, seed(20,-20,35,20,25,-15), ADB online last check.
No user project touched. Root will install only after full tests and review.

### Latest checkpoint at 20:32 (supersedes state below)

Implementation commit 6d4e6bd is pushed. Installed `.work/globals-arrays-validated.apk`,
SHA256 F4EBF1A2063A45C4C5715584632F9C152A37D3278077AC4E9F82DD24058757FF.
Full suite: 1058 tests, 1057 passed, one skipped, zero failures/errors.
Fast authorized ADB transfer: 56,621,901 bytes, 1.328s overall; remote hash matched,
pm install Success. Global Integer/Real scalars and 1–3 dimensional arrays are
now installed and accepted through actual RC+ USB Android execution.

UsbGlobalArrayRoute compiled/loaded at 20:25:10, ran 20:28:14–20:28:58 including
manual Pause/Continue. Two Android UI dumps during pause had identical joints
(22.1,-19.0,34.0,23.1,27.1,-18.1). Continued route returned to
(20,-20,35,20,25,-15). Native RC+ Monitor confirmed output byte9=52 and word4=13312.
UsbArrayBoundsGuard compiled 20:30:04, started 20:30:28 and stopped before its GO:
Android pose unchanged, native Monitor byte9=2, no task active. Monitor briefly
showed Not Responding, then recovered without intervention; no USB session drop
was recorded during these successful tests. Restored GlobalArrayRoute to owned
RAUsbLab/Main.prg and compiled/loaded successfully at 20:31:24; did not rerun.

First global-route attempt at 20:22 was interrupted by USB reset, not counted as
passing. adbd reported Connection reset by peer, DISCONNECTED then CONFIGURED;
charging remained reported. Evidence does not isolate cable/port/driver cause.
One-shot bridge recovery and RC+ USB reconnection worked without restarting apps;
pose retained and interrupted task did not replay. USB stability is NOT declared fixed.
Current state: USB selected, no task, Android Visual Lab server active, ADB online,
Demo/Enclosure off, school gripper mounted. No recovery watcher running.

Scope complete: computed motion plus bounded numeric globals/arrays and actual
positive/negative Android acceptance. Still unsupported: Preserve/durable data,
Module globals, local arrays, Redim/UBound, broader source types, ByRef/recursion,
CP/Accel%, and other open controller-plan items. Next work: choose the next bounded
SPEL/controller increment from the plan; do not claim all SPEL implemented.
User program untouched; only owned RAUsbLab used. Raw evidence stays in `.work`.

### Latest checkpoint at 20:10 (supersedes device/process state below)

Commits 59f538e (native StandardIO inventory) and 34c9505 (computed motion and
typed data foundations) are pushed. Installed `.work/runtime-computed-motion-validated.apk`,
SHA256 `2E29EDFF248E8156EE272DD4F0A18BDCD415638DC7E654C1D462E876DEA85DE5`.
Full 1038 tests: 1037 passed, 1 skipped, zero failures/errors. Fast ADB copy of
56,194,061 bytes took 1.422s overall; remote hash matched; pm install Success.

Actual RC+ USB Android acceptance: UsbComputedMotion compiled/loaded without
errors at 20:07:11; main ran 20:07:45–20:08:11. Four parameterized all-six-axis
postures, return, then three runtime-defined Cartesian points completed. Captures
`.work/computed-motion-0.png` through `-4.png` show movement and final joints
(20,-20,35,20,25,-15). Native RC+ Monitor now populates correctly: output byte9=52,
word4=13312; last input bit4095 and output word255 visibly present. Read-only
monitor acceptance is complete; batch editing/writes are not claimed.

RC+ remains on owned RAUsbLab, USB selected, no task. Android Visual Lab open,
Demo/Enclosure off, USB server active; ADB online. No recovery watcher is running.
User asked why no visible motion during code tests; clearly distinguish host
tests from tablet execution and announce before starting visible hardware tests.

byte_output now owns shared source/runtime files and the sole Gradle lane for
Global Integer/Real scalars and up-to-3D arrays, paged immutable storage and native
Run-start reset semantics. Source integration is NOT installed yet. language and
usb_monitor are available for read-only review; root owns hardware and Git.
Pending fixtures: UsbGlobalArrayRoute.prg and UsbArrayBoundsGuard.prg (unvalidated).
Do not modify the user's program or physical robots. Continue this requested scope.

### Latest checkpoint at19:47 (supersedes device/process state below)

Code4995f73 is pushed. Installed `.work/runtime-functions-motion-validated.apk`,
SHA2567852DF0EF93F522C968763DEB98D3848214FB70DC90B49085D32DC7944DD4E9A.
Full1014 tests:1013 passed,1 skipped,0 failures/errors; APK build1m13s.
Fast transfer56,475,124 bytes took1.265s (0.989s copy,54.5MB/s), hash matched;
pm install Success. Old watcher20668 was actually still alive and was explicitly
stopped19:42 after another ADB offline event. Native ADB restarted; user accepted
authorization; recovery returned transport-ready19:43:01. No watcher active now.

Actual RC+ USB Android acceptance: UsbFunctionCalls compiled19:43:16 and ran
19:43:55–19:43:57; native whole/batch/bit reads agreed on Output9=52, Input8=1.
UsbProfiledMotion compiled19:45:38 and ran19:46:19–19:46:29 with Demo/Enclosure
off and school gripper mounted. Android screenshots show all-zero initial joints,
intermediate ROT pose, and final (20,-20,35,20,25,-15); Output9=52 verified natively.
Scalar timing is an approximation with documented chord rounding velocity jumps,
not calibrated continuous servo acceleration. CP/Accel% remain unsupported.

Whole-I/O reads return4096 inputs/4096 outputs/empty MemIo on Android, but the
native Monitor GUI still has only a placeholder row: StandardIO metadata is the
next verified protocol gap (USB agent implementing0x88 inventory/0x220 metadata).
RC+ is disconnected, no task, Android server USB active, ADB online, no automatic
wireless fallback. Owned lab Main.prg is the profiled-motion fixture. Latest logs
`.work/functions-android-all-io.txt` and `.work/profile-android-all-io.txt`.
Raw screenshots/logs stay private in ignored `.work`.

Active agents: language owns deferred runtime motion/context/segment cursor;
byte_output owns new bounded typed globals/array data model; usb_monitor owns
word-read evidence/tests and actual native Monitor configuration. Root owns
hardware acceptance, independent review and GitHub synchronization. Continue;
this checkpoint does not complete all requested capabilities.

User explicitly requested all remaining functions. Continue the
[completion workstream](docs/superpowers/plans/2026-12-24-spel-complete-runtime.md)
without treating one milestone as the entire request. Atomic byte Out is implemented,
pushed as57e97e6 and accepted on Android for both successful pickup/return and
empty-cell rejection. Runtime loops/frames/data/motion follow the
[VM design](docs/superpowers/specs/2026-12-24-runtime-vm-design.md).
USB listener gating/backoff is committed as7a0361e (72 Python tests passed,
actual Android passive listener inventory and recovery verified). Underlying ADB
drop is not fixed. Normal fast ADB only; never modify user programs or physical robots.

Out APK fast push took1.328s total. Out success ran19:05:02–19:05:52. After user
reconnection, RC+ rebuilt19:12:41 and empty-cell main ran19:13:28–19:13:29:
inputs64=65=0, error75=1, outputs0/73/74/76/77=0; no pickup motion.
Current installed APK `.work/runtime-loops-validated.apk`, SHA256
`70512aa6e95e7b29cc8ca9b4b7925b6115a3373e9e218e003790cf362a356726`:
984 tests,983 passed,1 skipped,0 failures; build1m23s. Fast push1.312s,
remote hash matched and pm install Success. Commits a71d274/1853a90/2d7ea3a pushed.
RC+ compiled runtime For/Do fixture and ran19:19:41–19:19:51. Extended40-cycle
fixture ran19:20:56–19:21:46 including actual GUI pause/resume. Both completed
with Output9=52 verified independently via native USB batch reads. Six two-byte
ranges matched quiescent individual bits; native exit0. Complete native Monitor
UI remains pending. RC+ disconnected, no task; ADB online; watcher stopped;
Demo prepared at source, never started. Calls, real motion profile integration,
and motor-state foundations are under active parallel development, not installed.
See [current evidence](docs/superpowers/reports/2026-12-24-runtime-completion.md).

## Historical increment: numeric Sw/In values — hardware acceptance complete

Numeric `Sw(bit)` and `In(byteport)` are implemented with static addresses:
bits0..4095 and byte ports0..511. No `Out` or native batch I/O was added.
Full JVM suite: 946 tests, 945 passed, 1 skipped, 0 failures. APK build completed
in 1m31s. Normal fast push transferred 56,274,283 bytes in 1.359s overall
(51.2 MB/s, 1.048s copy). Installed APK SHA-256:
`7b3e50f63106f05379e12025deb1adbd3a44fda2376c05f2f0834870f8ecd6a4`.
The separate `pm install` returned `Success`. Code milestone `e9e7624` is pushed.
RC+ GUI compiled at 18:42:02; `main` ran 18:42:40–18:43:29 and completed on
Android with source64=1/destination65=0. Native probe identified C4-A601S /
RA-SIM-0001 and verified outputs74=76=77=1 and outputs0=73=75=0.

GUI reconnection with an explicit fresh USB/IP session, without app restart,
rebuilt at 18:44:38. With Demo off and no part, `main` at 18:45:09 ended in the
same second without motion: joints (20,-10,30,0,-110,0). Native inputs64=65=0,
outputs0=73=74=76=77=0 and error75=1 verified no inherited success.
Demo is now restored with source input64=1 and no attachment; RC+ USB is connected
with no tasks running and ADB online. Native watcher PID20668 is active;
`.work/input-values-watch.log` recorded `transport-ready` at 18:45:56.
Atomic byte `Out` and native batch I/O remain future increments.

Plan: [numeric input values](docs/superpowers/plans/2026-12-24-spel-input-values.md).
Report: [current evidence](docs/superpowers/reports/2026-12-24-spel-input-values.md).
At 18:36 ADB went offline; the root session recovered it with one native ADB
daemon restart, and accepted the USB permission prompt that appeared. The owned
watcher PID16352 was paused during that recovery and later replaced by the
active native watcher noted above. Normal fast
transfer remains the default; ACK is manual diagnostic only. No USB cure is
established. Preserve the user's program and use only RAUsbLab for acceptance.

## Historical completed acceptance: runtime numeric variables

Earlier checkpoint, 2026-12-24 after the numeric acceptance tests: the APK with SHA-256
`60C37AD001EC2BAC86C5B0A6B8C778B8F717E593757AC9F9F2D0D405B736D004`
is installed; the separate `pm install -r` returned `Success`. A normal fast
`adb push` of the same 56,080,602-byte APK subsequently passed in 1.25 seconds
overall (55.2 MB/s, 0.969 seconds copying), with exact remote digest verification.
Normal fast transfer is the default at the user's explicit request. ACK transfer
is manual diagnostic only, never an automatic fallback after another failure.
The cable had been reconnected and the watcher was paused; no permanent USB
repair is established by this successful transfer.

Numeric-increment hardware acceptance is complete. RC+ GUI rebuilt isolated
RAUsbLab without errors over USB at 18:25:21; counter `main` finished at 18:26:42.
Android showed source → destination → carrying → source. Native probe `read_ok`
identified simulator C4-A601S / RA-SIM-0001 and confirmed inputs64=1,65=0 and
outputs0=0,73=0,74=1,75=0,76=1,77=1.

After a GUI disconnect and an explicit fresh USB/IP session, without restarting
the apps, RC+ rebuilt without errors at 18:27:40. With Demo off and the cell
absent, another `main` finished quickly without moving: joints remained
(20,-10,30,0,-110,0). Native readings confirmed inputs64=65=0,
outputs0=73=74=76=77=0 and output75=1. Counters did not inherit the previous
successful run. Only RAUsbLab was changed; the user's program remains untouched.
Demo is restored, source occupied and no part attached. RC+ is connected over
USB with no task running; ADB is online. Intermittent USB
stability is still not definitively resolved.

### Historical checkpoints before successful installation

Latest follow-up: user reconnected and restarted Android, yet ADB stayed absent.
Scoped elevated ADB-interface restart succeeded; ADB36 NATIVE and37 LIBADBUSB
comparison did not restore detection. Restored37 NATIVE; watcher nowPID17972.
Windows DEVPKEY_Device_IsPresent=false for BOTH tablet composite and ADB child;
do not mistake cached friendly names for presence. Await restored physical data
connection before ACK transfer/install. No new APK acceptance yet.

Plan: `docs/superpowers/plans/2026-12-24-spel-runtime-variables.md`.
Bounded task-local Integer/Real assignments and numeric comparisons implemented;
preplanned motion preserved. Full JVM935 passed/1 skipped; Python70 passed.
Code milestonec6a0035 pushed. New sample: `UsbSensorCounter.prg` (RAUsbLab Main).
Android acceptance still pending: normal APK install failed copy-response EOF
at16:45:37. Tablet remained offline after reconnect/daemon restart; Windows denied
ADB-interface restart. User asked to reconnect. Use bounded ACK uploader then
verified pm install once online; do not repeatedly bulk-push or claim installed.
Final APK SHA256:60C37AD001EC2BAC86C5B0A6B8C778B8F717E593757AC9F9F2D0D405B736D004.
RC+ lab disconnected, no task running. Exporter PID15180, watcher26280 (native
startup policy now required). Watcher fixcb9d7f1 prevents silent backend drift on
daemon startup, not same-PID transport resets. Actual PIDs may change; inspect.
At session restart ADB/bridge/RC+ were absent, not a proved cable drop. Root
started NATIVE ADB and found the tablet online; original stopped pose survived.
The new integrity-checked download diagnostic passed raw and paced1MiB trials;
The then-current67 Python tests passed. This did not reproduce or repair the prior USB fault.
Diagnostic milestonee095b20 pushed. Do not confuse it with numeric acceptance.

## Active continuation: compound conditions and USB recovery

User now requests broader SPEL and USB repair, with actual RC+ Android tests.
Plan: `docs/superpowers/plans/2026-12-24-spel-conditions-usb.md`.
Report: `docs/superpowers/reports/2026-12-24-spel-conditions-usb.md`.
Implemented and installed: input And/Or/Not with explicit grouping, ElseIf,
round-trip station task. RC+ USB completed both transfers on Android; native
flags74/76/77=1 verified success. Occupied-destination ElseIf passed with75/78=1.
Full JVM919 passed/1 skipped; Python60 passed. Code9af12f2 and421b592 pushed.
USB import retirement and Proactor cleanup defects are corrected. Remaining
blocker: native ADB reset at14:23 and14:25 during large screenshot transfers;
exporter recovered cleanly. Initiating cable/host/device cause is not proven.
Current lab stopped, RC+ USB connected; Android retains the part at joints
(-20,-16.1,30,0,-103.9,0), gripper22mm. No replay after reconnect; displayed
posture/attachment matched30s apart. Only RAUsbLab changed, user program untouched.
Next: isolate intermittent ADB reset with controlled hardware/backend evidence;
then extend numeric runtime variables and batch I/O. Preserve NATIVE ADB.

## Latest active increment

User requests SPEL logic and I/O to pick and place from RC+ on Android. Do not
modify their program. Only `C:/EpsonRC70/Projects/CodexRALab/RAUsbLab` is the test
project. Current plan: `docs/superpowers/plans/2026-12-24-spel-sensor-pick-place.md`.
Evidence: `docs/superpowers/reports/2026-12-24-sensor-pick-place.md`.

Runtime input branches, source/destination sensors64/65, gripper output0 and
verified native bit I/O are implemented. The sample is
`tools/protocol/examples/UsbSensorPickPlace.prg`; use CRLF in RC+.
Actual Android pickup/place from RC+ USB is now verified: main ran12:58:31–56,
source64 became0, destination65 became1, output0=0 and success74=1/error75=0.
Local demo remained READY/action1; it was never run. Native USB bit reader verified
these values independently. Only RAUsbLab was rebuilt; user programs untouched.

Final visual correction removes opaque sensor render volumes without changing
sensor geometry. Full JVM rerun:911 discovered/910 passed/1 skipped/0 failures;
Python57 passed. Final APK assembled and installed successfully via normal
non-streaming ADB (55.9MB in1.009s), no uninstall/data wipe.
SHA256: FA2741903835CCF2BDA9DD5A35022B8D47C31561C63505EEF8DAD5F3340AEC0D.
Milestone0205850 pushed. Final APK GUI rebuild succeeded13:07:18, main started
13:07:43 with speedfactor25. Paused while carrying: both sensors off, part visibly
in gripper, scene pixel-identical for30s. Resume completed13:10:00. Empty-source repeat13:10:23 produced no motion and
native reads74=0,75=1. Stop13:12:30 followed by fresh virtual USB reconnect
retained the stopped scene with no task restart. This increment is accepted.
Later screenshot13:14:16 truncated and watcher briefly lost ADB13:14:17–20;
RC+ reported disconnect. Next screenshot succeeded with stopped scene unchanged
after119.49s. NATIVE does not cure every drop; USB stability remains unresolved.
Next scope: choose further SPEL/I/O coverage from the master plan; numeric
runtime variables and full batch I/O Monitor remain unsupported.

ADB currently uses NATIVE backend (process environment ADB_USB_LEGACY=1,
ADB_LIBUSB=0), device online. Preserve that choice if restarting the server.
Prior LIBADBUSB bulk transfers stalled; acknowledged shell upload installed the
first APK. NATIVE subsequently completed screenshots and final normal install.
This is observed recovery, not proof of permanent cable/backend stability.
USB Android server10001, ADB forward11002; no Bluetooth fallback. GUI reconnect
after a separate native probe requires a fresh owned loopback USB/IP import;
one unrefreshed attempt timed out1807. Never attach a physical controller.

Numeric variables are compile-time and both conditional arms must leave equal
environments. This is not a full SPEL VM or compiled `.obj` implementation.
Native single-bit I/O does not mean the complete I/O Monitor is supported.

## Previous completed wireless increment

Repository: Youteach-org/EpsonRAsimulator. Branch: feature/epson-controller-emulation.
Read `docs/CONTINUE_EPSON_RA.md` and
`docs/superpowers/plans/2026-12-24-manual-wireless.md` before resuming.
Historical HANDOFF-RULES refers to an older branch/PR and is not the current task.

## Binding user request

USB remains default. Bluetooth and any Wi-Fi mode are exclusively manual; never
fall back after cable loss. Keep RC+ USB selected through the virtual adapter.
Use generic Android capabilities and platform pairing/permissions, status and
honest communication metrics. Preserve simulation state on disconnect, stop
interrupted ownership, and allow manual reconnect without app restart. Simulation
only: no physical robots and no changes to the user's RC+ program.

The user identified a faulty USB cable. Do not present Bluetooth as a repair of
that cable or earlier unexplained transport failures. Camera gestures are normal
use, not failures. The user withdrew the mandatory 30-minute acceptance test.

## Current work

Plan committed in 7a8e94b; Windows relay in f577ca5 and Android implementation plus
read-only RTT probe in bf5905a. Independent review fixes are integrated. Android currently
API33 with classic Bluetooth supported; Windows reports Intel Bluetooth and a
paired tablet. These are capability observations, NOT end-to-end acceptance.

Full JVM suite after heartbeat fix: 889 discovered, 888 passed, one skipped, zero failures/errors.
Python suite: 47 passed. APK assembled and installed successfully without removing
the old app. Correct signing environment is
`ANDROID_USER_HOME=C:/Users/BATMAN/Documents/Codex/ra-tools/android-user`;
using the profile's .android key produced an incompatible signature and was rejected
without changing the installed package. No user data was deleted.

User granted nearby-device permission. Actual RFCOMM version queries, RC+ USB
connection, recompilation and Android joint motion now verified. Read
`docs/superpowers/progress/2026-12-24-bluetooth-hardware.md` for exact evidence and
the initial failed stability case and successful corrected repeat. Heartbeat fix
d8cfe52 installed at11:07 after user reconnected USB. Collision no longer lost RC+
in the repeat; paused pose survived a controlled cut, manual reconnect and fresh
62-second execution. Last Bluetooth session lasted214.469s until deliberately stopped.
Exporter has now been explicitly returned to USB default11002 for final regression.
Stop the USB recovery watcher during any later wireless test. USB/IP driver itself
may reimport the same virtual device; WIRELESS.md explains scoped cancellation.

Remaining scope/limits: Wi-Fi Android endpoint not implemented; live signal/RTT in
the Android panel remains honestly marked unmeasured (separate probe measured100
real queries, median9.9965ms). Only one Android13/radio combination physically
tested; other compatible devices and long-duration RF behavior are not certified.

Wi-Fi evaluated: Windows relay supports an explicitly selected numeric IPv4
endpoint, but Android remains loopback-only. End-to-end Wi-Fi is NOT implemented;
it needs an explicit LAN listener, permission support at target37 and a deliberate
access-control design. No listener was exposed to LAN by this work.

## Required evidence before release claims

- Software: existing USB protocol/session regressions plus manual selection,
  no fallback, pairing/permission errors, cancellation, bounded streams, reconnect,
  stale-session isolation and preservation of committed files/runtime state.
- Physical: APK installation, normal Bluetooth permission consent, paired device
  selection, service discovery, RC+ connect/compile/run through Bluetooth while
  RC+ remains USB. Then disconnect/reconnect with pose preserved and no auto replay.
- Measure actual connection duration, bytes and errors; label RF/RTT unknown if
  unavailable. Do not substitute fake-socket timing for hardware latency.
- Wi-Fi must be evaluated separately; Windows TCP relay alone does not provide an
  Android LAN listener. Target SDK37 also requires platform LAN permission handling.

Raw device identifiers, local SDK/vendor binaries and logs stay in ignored `.work`.
Push significant verified changes to GitHub. Do not merge or certify physical
tests merely because unit tests or compilation pass.
