# RC+ retained UIA objects and visible-window recovery

Date: 2027-01-02, UTC-6. This is a diagnostic and hardware acceptance record,
**not a retained-memory fix**. Product code and installed APK remain at 64b77a4.
The owned RAUsbLab project is the only project operated. No original user
program, installed Epson DLL, Windows setting or physical robot was modified.

## What the new evidence establishes

The previous Computer Use helper had already exited before this session's
first Windows UI operation. Five samples at 09:03:42–09:03:55 found no
`codex-computer-use` process. RC+ PID 76284 still held 2,870,366,208 private
bytes. CPU increased only 0.03125 seconds over about 12.22 seconds. Window
visibility was not observed in that interval: this is **not** a visible-window
responsiveness baseline.

At 09:05:46 the CLR reported 413,644 COM callable wrappers (CCWs) and a managed
heap around 46.76 MB while private bytes remained around 2.87 GB. These measure
different things; managed object sizes do not account for all native memory.
A query-only VirtualQueryEx map found 2,748,411,904 committed private RW bytes
and only 143,712,256 free bytes in the process's 32-bit address space. No memory
contents, strings or credentials were read by that map.

One PID-filtered CLR ETW request completed a full generation-2 GC between
09:11:02.3967350 and 09:11:02.4573301 (60.5951 ms). CCWs remained 413,644 and
private memory 2,870,222,848 bytes. Repeating GC is therefore not a demonstrated
repair. The optional provider-disable call returned 87; the finally block
successfully stopped the unique session with zero events/buffers lost. The
disable-argument error was corrected before subsequent captures.

## Retained object classes

PID-filtered metadata traces directly observed these Infragistics classes:

| Type suffix | Observed objects |
| --- | ---: |
| FragmentUIAProviderProxy | 233,130 |
| ValueListItemUIAProviderStub | 170,009 |
| EditorButtonsCollectionUIAProviderStub | 32,010 |
| EditAreaUIAProviderStub | 16,005 |
| CellUiaProviderStub | 16,004 |

Across the decoded captures, the observed aggregates were identical:
1,324,322 managed objects / 45,189,204 bytes and 2,023 distinct type mappings.
Captured node indices were contiguous 0–568, with no unresolved mappings.
However, each session lost **277 events**, so the overall capture is partial;
contiguous observed indices do not prove no final batch was missing.
Only 1,467 CCW records survived; 1,431 of those had positive references and
the Strong flag. Most surviving wrappers were UIA providers. This identifies
retained classes, **not ownership of all 2.87 GB or the exact retaining caller**.

Increasing the pool from 32 MB to 64–128 MB, then each buffer from 64 KB to
128 KB, did not change the fixed loss count. The 44-byte CCW record schema and
Microsoft's absolute 64-KB event limit make oversized full batches a plausible
explanation, not a measurement of the missing payload. No further broad trace
repetition is needed to establish the observed classes.

## Recovery attempted without restarting apps

Android PID 18584 remained alive, but its server was stopped at the start of
inspection. Starting that server from Visual Lab at 09:09:07 retained the pose
and horizontal lock. This was **server recovery**, not an uninterrupted server
session or an app restart. The idle transport timed out later before RC+ used it.

After acknowledging RC+'s pending disconnect notice, the owned project was
closed using Project > Close at 09:19:26, then reopened. RC+ PID 76284 and its
creation time did not change. At 09:19:51, before reopening, private memory was
2,871,676,928 bytes and CCWs 414,667: disposing the project did not release the
retained population. New UI interaction may add objects, so the small increase
is not used to estimate a leak rate.

F5 reconnected through USB and native RC+ reported compilation complete,
without errors, at 09:20:23. GET factor returned 10. RC+ was maximized and
visible. After the user temporarily used another window, permission to resume
was received; the test then used the restored visible Run window.

Native `runedit` Started at 09:23:49.312 and Finished at 09:24:59.665,
**70.353 seconds**. Android samples changed all six joint values along the
inspection route and returned to (25,-25,40,40,-30,-25). The native I/O Monitor
showed bytes 9/10/11 = **63/4/91**. Main.prg and the Android saved-point snapshot
retained their previously accepted SHA256 values. RC+ PID 76284 and Android
PID 18584 stayed alive; rotation remained 0/1. No new APK was installed.

The pose sampler recorded 37 successful readings and two UI-dump failures
(exit 137 at 09:23:15 and 09:23:24), both before native start. An earlier
sampler overlapped during preparation; this limits interpretation of those
probe failures. There were no failed pose reads during the accepted run.
Do not silently discard the two failures or label them USB disconnections.

Twenty process samples from 09:23:34.1818028 to 09:25:09.4132436 measured
2,871,578,624 to 2,871,812,096 private bytes. CPU increased 29.8125 seconds over
95.2314 seconds, about **0.313 core**. This is not a before/after repair result.
Opening the I/O monitor added further activity; the later final measurement
was 2,876,088,320 private bytes. Memory retention remains unresolved.

No minimize action was issued during this run. Native controls were observed
visible at start, finish and I/O verification. Some Computer Use captures
returned only an icon/titlebar, and keyboard focus briefly remained in the
system menu; these are not proof of continuous visibility or of a native RC+
hang. A proposed Pause/Continue check did not get a verified pause before the
task completed, and is **not counted as passed**. The successful run does not
close the visible-window responsiveness requirement.

## Supported repair boundary

Installed Infragistics Win/Shared/UltraWinGrid version is 19.2.20192.302.
The inspected Epson EXE configs contain CLR startup settings, no UIA switch.
Reflection-only metadata/IL inspection found that the public static
`UIAutomationForCodedUITestingEnabled` setter only assigns a boolean; it does
not disconnect or release existing providers. Changing it in a different
process would not change RC+.

The old Infragistics 13.1 release-note workaround concerns a WinCombo
NullReferenceException in Coded UI testing. It is not evidence of a fix for
this 19.2 retained-memory case. Microsoft's UiaDisconnectAllProviders acts on
the calling process; UiaDisconnectProvider belongs to provider destruction.
Neither is a supported remote cleanup-by-PID operation.

A permanent correction needs supported changes in the automation client's
query/reference lifetime or Epson/Infragistics's provider lifecycle. No such
hot-repair interface was found. Do not inject cleanup, patch vendor DLLs,
trim working sets, restart apps or minimize the window and call that a fix.
The bridge has no demonstrated ownership of these UIA references.

## Evidence and sources

- [Sanitized measurements](evidence/2027-01-02/rc-retained-uia.json).
- [Prior CPU/client attribution](2027-01-02-rc-uia-mitigation.md).
- [All 29 work blocks explained](../../PENDING-EXPLAINED.md).
- [Microsoft PerfView CLR event layouts](https://github.com/microsoft/perfview/blob/main/src/TraceEvent/Parsers/ClrTraceEventParser.cs).
- [Microsoft PID filter semantics](https://learn.microsoft.com/en-us/windows/win32/api/evntprov/ns-evntprov-event_filter_descriptor).
- [ETW event-size limit](https://learn.microsoft.com/en-us/windows/win32/api/evntprov/ns-evntprov-event_data_descriptor).
- [Infragistics property](https://www.infragistics.com/help/winforms/infragistics.win~infragistics.win.ultracontrolbase~uiautomationforcodeduitestingenabled).
- [Infragistics 13.1 notes, pages 19–20](https://dl.infragistics.com/community/winforms/ReleaseNotes/WindowsForms_13_1_ReleaseNotes.pdf).
- [UiaDisconnectAllProviders](https://learn.microsoft.com/en-us/windows/win32/api/uiautomationcoreapi/nf-uiautomationcoreapi-uiadisconnectallproviders).
- [UiaDisconnectProvider](https://learn.microsoft.com/en-us/windows/win32/api/uiautomationcoreapi/nf-uiautomationcoreapi-uiadisconnectprovider).

Raw ETLs, addresses, full process metadata and unrelated desktop screenshots
remain outside the committed evidence. Local inputs are `.work/rc-no-client-*`,
`rc-memory-map.json`, `rc-gc-*-result.json`, `rc-gc-*-summary.json` and
`rc-project-closed-memory-user.json`.
