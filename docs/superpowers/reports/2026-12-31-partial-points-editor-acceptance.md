# Partial points and RC+ editor: incremental Android acceptance

Status at 2026-12-31 01:51 UTC-6: bounded functional points/editor acceptance
PASSED: GUI save, durable comparison and two runs consumed X=91. The second run
required detach/reimport of the owned loopback USB/IP device after direct RC+
reconnection failed 1807. That transport defect remains open as item 29; seamless
reconnection is not accepted. Start auto-compiled before the first edited run.
Zero recompilation, full Epson parity and permanent USB reliability are not claimed.

## Implemented and verified substrate

The shared runtime retains independent coordinate/configuration definition masks,
supports measured partial-point operations, and rejects undefined motion targets.
The editor uses the same committed point storage as source execution. Bounded
bidirectional transfers, project GUID/generation checks and stale-view invalidation
are covered by regressions. The base implementation is published on the authorized
GitHub branch as `c6120e1`.

Native reference results and scope limits are documented in
[partial-point semantics](2026-12-30-partial-points-reference.md) and
[editor protocol](2026-12-30-point-editor-protocol-reference.md). Installed
Windows COM exported three generated files byte-for-byte, of 98,367/98,367/93,633
bytes. The file-transfer checksum correction resolved the earlier 1553 response;
this was ordinary transfer integrity, not a cryptographic-protection change.

The additional project-file inventory request `0x236`/response `0x237` now returns
committed project files, including SavePoints output. The installed native API
verified exact fixture inventories of 5 names, 2 point filenames and 0 matches,
all result zero, and the three exports still passed afterward. That proves the
API contract; the later GUI checks below establish the separate Android result.
See [enumeration report and sanitized evidence](2026-12-31-project-enumeration.md).

## Candidate builds and installation

The first candidate's full unit suite and debug APK build passed: 1287 discovered, 1286 passed,
1 skipped, zero failures/errors. The preceding implementation also passed
independent review and Android-test APK assembly. That candidate's build
log is private `.work/partial-editor-enum-build.log`.

Initial installed debug APK SHA-256:

`2F7D9D8EF2A43E6C37920730E465174A8ABF086262C96E140C483568BBE3AD53`

Normal fast ADB push transferred 56,215,386 bytes in 0.989 seconds. The tablet's
digest matched and `pm install -r` returned `Success`.

The subsequent GUI metadata parser correction is published as `4d2c082`.
Its full suite passed: 1292 discovered, 1291 passed, 1 skipped, zero failures.
The corrected debug APK was installed after normal fast push in 0.948 seconds,
with matching tablet digest:

`CDA8D1BF8D0839A76D542E0B1B72EB3F2A7871C4102AE480615D75C5D2E2DE0E`

That candidate precedes the upload preparation fix. The latest correction is
published as `63933f6`, accepting only the observed `0x97` modes 1 and `0x10001`.
Independent review found no remaining actionable issue. Its full suite/build
passed: 1295 discovered, 1294 passed, 1 skipped, zero failures/errors;
`.work/gui-save-final-build.log` reports `BUILD SUCCESSFUL` in 1m22s.

Latest installed debug APK SHA-256:

`8C9D1423B6B725533EEF5997D91B2C281B94B96283E4905C2BD4AAF4417CFFA2`

Normal fast push transferred 56,215,386 bytes in 0.884 seconds; the tablet digest
matched and installation returned `Success`. Visual Lab and its USB server were
active at 01:33; landscape settings remained 0/1. Those software/install gates
precede the successful actual GUI Save All recorded below.

## Real tablet screen-awake check

The visible Visual Lab now requests `KEEP_SCREEN_ON` even without a running RC+
server and retains it after that server stops. Leaving the experience/composition
releases the flag. The first UI harness attempt timed out while waiting for
Compose idleness; the corrected test observes the activity/view directly.

The actual tablet run of
[VisualLabScreenAwakeUiTest](../../../app/src/androidTest/java/mx/youteachtk/epsonrasimulator/VisualLabScreenAwakeUiTest.kt)
passed one test in 4.089 seconds (`.work/screen-awake-android2.txt`). It verifies
the screen flag through those transitions and unchanged activity orientation;
it is not a prolonged idle-duration experiment. The existing landscape settings
remain 0/1. The safe single-top launcher is retained; no `adb monkey` was used.

## RC+ GUI and source execution on Android

All work uses the owned RAUsbLab fixture and
[UsbPartialPointInspection.prg](../../../tools/protocol/examples/UsbPartialPointInspection.prg).
The original user programs remain untouched. USB stays the selected/default
transport; no wireless fallback, ADB daemon restart, grant revocation or key
change occurred in this acceptance interval.

The initial owned exporter was PID 38420, with private diagnostic log
`.work/partial-editor2-usb.err.log`. It started at 00:50:12 and accepted the USB
import at 00:50:24; ADB was `device`, transport ID 7. A later diagnostic capture
used temporary relay PID 38672 and experimental exporter PID 36980. Both were
removed after verifying their command lines. The normal bridge was restored at
01:28:05 as PID 12088, log `.work/partial-editor-final-usb.err.log`, with USB
import/transport-ready at 01:28:16. ADB PID 40576 remained `device`, transport
ID 7, without restart, key changes or a newly reported authorization prompt.
RC+ was intentionally disconnected for the next installation. Its editor's
temporary Not Responding state eventually completed the X=90 edit; RC+ PID
37528 was neither closed nor killed. Process IDs are checkpoint observations;
inspect owned listeners before resuming rather than starting a second exporter.

RC+ GUI Rebuild succeeded at 00:51:38. `main` ran approximately
00:52:30–00:52:40, and the native I/O Monitor displayed bytes 9/10/11 = 62/4/77.
These are the program's completion marker, completed-station count and partial
point X readback. The task includes partial teaching, SavePoints and an inspection
route. Android joint sampling began late: every retained sample shows only the
final pose `(25,-25,40,40,-30,-25)`. The output proves task completion; it does
not justify claiming that intermediate trajectory motion was visually observed.
Private final samples are in `.work/partial-main-motion2.txt`.

The real RC+ editor displayed both `robot1` and `partial_stage` point files.
In `robot1`, P299 displayed X=77 with its remaining coordinate cells blank,
confirming GUI readback of an independently defined coordinate. This is stronger
evidence than file export alone, but it does not close editing acceptance.

## Metadata correction, rerun and newly identified upload preparation failure

P299.X was edited from 77 to 88 in the actual RC+ GUI. Save All at 01:00:25
returned error 4660. The editor adds five global display fields and five optional
fields per point, and writes backing configuration values even where nUndefined
marks the corresponding flags undefined. The strict parser rejected that shape.
The sanitized fixture matches the actual 2097-byte GUI file body after removing
only its 96-byte ENVT envelope. Three focused tests failed before the correction;
41 tests passed afterward, including the next run consuming X=88 without a
program reopen. An independent review found no actionable issue. The parser
accepts known metadata only, validates auxiliary zero values and booleans, and
continues to treat nUndefined as authoritative. Its bounded 26008-line limit
admits 1000 complete GUI records; 1001 points are rejected.

The native editor itself fills the remaining coordinates/configuration defaults
when editing this partially defined row: the saved P299 mask is 384, with X=88
and the other coordinates zero. This is observed RC+ behavior, not conversion
by the Android parser. The initial partial readback and partial_stage file retain
their separate evidence. No successful hardware save is claimed for this failed
attempt.

With the parser-corrected APK installed, actual RC+ GUI Rebuild passed at
01:12:17. `runedit` ran approximately 01:13:17–01:13:26 and the native I/O Monitor
showed bytes 9/10/11 = 63/4/88. This confirms source execution consumed X=88
after that rebuild; it does not close the separate no-rebuild editing gate.
Android samples captured an intermediate pose
`(22,-22,37.8,38.7,-30,-19.5)` followed by final
`(25,-25,40,40,-30,-25)`. Unlike the earlier late sampling, this demonstrates
visible motion progress, without claiming observation of every trajectory point.

A subsequent GUI Save All of X=89 failed at 01:16:54. Save All of X=90 at
01:26:42 was captured: request `0x97`, parameter 65537 (`0x10001`), payload
length 35, received 4660. The implementation accepted only parameter 1. This
was a separately isolated upload-preparation compatibility gap after the parser fix.
It is now corrected by installed `63933f6`, with exact acceptance of modes 1 and
`0x10001`. The failed overall saves remain failed historical attempts.

## Actual GUI Save All and durable Android comparison

On the corrected installed APK, P299.X was edited from 90 to 91 in the real
RC+ point editor. Save All was clicked at approximately 01:36 and Ctrl+S at
01:37:03. RC+ displayed transmission of `robot1.pts`, cleared the modified
asterisk and produced no 4660 error.

The principal agent verified the Android saved-point repository's
`current.snapshot` for the owned project's GUID. Its `robot1.pts` is 2097 bytes,
matches the Windows file exactly and contains X=91. The private summarized
evidence is `.work/gui-save91-snapshot.json`; no raw native file or GUID is
published here. This establishes actual GUI save and durable byte integrity,
not merely an upload preparation response.

At the save check, RC+'s latest compilation timestamp was 01:33:49, before the
edit. The durable file comparison was completed before Start, independently
establishing GUI save persistence. No manual Rebuild was issued afterward.
The subsequent Start nevertheless triggered automatic compilation at 01:40:38;
the earlier inference that the next execution would involve no recompilation
is therefore superseded.

## GUI execution of the saved edit

With GUI speed factor 25, `runedit` ran approximately 01:41:02–01:41:32 and
the native I/O Monitor showed bytes 9/10/11 = 63/4/91. The normal GUI workflow
therefore consumed the saved X=91 edit. This acceptance includes RC+'s automatic
build; it does not establish absolute execution without recompilation.

The private `.work/partial-runedit91-motion.txt` contains 14 time-stamped samples,
including changing poses and repeated final-pose samples. Nine distinct poses
appear. Representative joint tuples are:

- `(5.3,-5.5,8.9,9.2,-7.1,-6.1)` during initial movement;
- `(22.8,-21.3,36,25.6,-24.9,-6.4)` on the inspection route;
- `(25.4,-34.8,61.3,28.4,-44.2,-15.3)`;
- `(22.6,-37.2,65.5,24.3,-46.6,-7.8)`;
- final `(25,-25,40,40,-30,-25)`.

These samples establish observed Android motion through the route and return.
They are discrete UI samples, not a measurement of every trajectory point.

## Reconnection attempt, bounded recovery and second execution

Direct RC+ reconnect within the existing USB/IP import timed out 1807 at
01:45:31 while ADB remained `device`. Recovery detached/reimported only USB/IP
port 01 at 01:46:17 after verifying the owned loopback target. No ADB daemon
restart, authorization reset or new consent occurred. RC+ 37528 stayed open;
the recovery did not close/restart Android. Android PID was not measured
before/after, so process-identity continuity is not claimed. No replay occurred
before the next explicit Start.

The Android `current.snapshot` SHA-256 was identical before/after recovery:
`d2594880dee3e62a6f6ebc20e67f7b9d21cc6d575f548dfb76c5022e5c9f1a58`.
Second GUI `runedit`, factor 25, ran 01:48:35–01:49:05 and native I/O again
confirmed 63/4/91. `.work/partial-runedit91-reconnect-motion.txt` has nine
samples including home, `(25,-25,40,40,-29.9,-24.7)`,
`(19.4,-17,31.9,13.2,-23.9,1)` and `(25.9,-37.4,69.3,28.5,-43.7,-15.4)`.
A separate final observation at 01:49:16 confirmed `(25,-25,40,40,-30,-25)`;
it is not a tenth entry in that nine-sample file.

## Explicit transport limitation and scoped closure

Items 1/21 close for functional points/editor on installed APK `8C9D...FFA2`,
with published implementation/fixes c6120e1/4d2c082/63933f6. Direct reconnect
inside the same USB/IP import remains item 29. Its cause is unconfirmed;
greeting emitted only on TCP accept is a review hypothesis, not a finding.
Detach/reimport proves bounded recovery, not transparent/automatic reconnection.
Normal GUI execution includes auto-build; zero recompilation is not demonstrated.

Final inspection 01:51:37 found one ADB daemon 40576, RC+ 37528 and exporter
12088; temporaries 36980/38672 were absent. Android was Awake, system stay-on
false, landscape 0/1. Owned Main.prg remained unchanged during acceptance:
`C4E958737B051B4C66F779007BE338BB6463F2A8104063E675F57AFFC85A2E1B`.
Sanitized evidence includes both sample sets:
[partial-editor-hardware.json](evidence/2026-12-31/partial-editor-hardware.json).

The [inventory](../../KNOWN-REMAINING.md) preserves IDs 1–29: two scoped closures
(1/21), 27 pending categories. Legacy migration/project switching remain 27/28.
Repeated consent and intermittent ADB transaction failures remain item 16,
distinct from same-import native reconnect item 29. See the
[USB diagnosis](2026-12-31-usb-double-authorization-diagnosis.md).
