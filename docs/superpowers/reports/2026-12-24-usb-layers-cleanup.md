# USB interruption layers and exporter cleanup — 2026-12-24

## Current transfer policy and fast-path verification

Normal fast `adb push` remains the default. The user explicitly rejected the
slow ACK method for normal operation; retain it only as a manually selected
diagnostic, never an automatic fallback after a future failure.

After the acknowledged-transfer experiment, the root session repeated a normal
push of the same 56,080,602-byte APK. It exited 0 in 1.25 seconds overall; ADB
reported 0.969 seconds copying at 55.2 MB/s. The root session then independently
confirmed the exact remote SHA-256 matched the local APK and that ADB remained
online. The push record is `.work/runtime-fast-push.json`; its timing/exit result
alone is not the hash verification. The cable had been reconnected and the
watcher was still paused. This verifies the fast path on that attempt, without
isolating the cause of earlier failures or establishing a permanent USB cure.
The historical ACK results below remain diagnostic evidence, not the normal
transfer workflow.

## Observed Android/host interruption

Read-only queries were bounded to six seconds. No ADB restart, USB import change,
packet capture, power-policy change or hardware operation was performed during
this investigation. Raw device identifiers remain in ignored `.work` evidence.

- The recovery watcher recorded `device-missing` at host 13:14:17.649 and
  `transport-ready` at 13:14:20.858.
- The existing host ADB log recorded read failure and native USB write I/O error
  at 13:14:16.242, then another read failure at 13:14:17.395. The ADB server PID
  remained the same; no server restart is recorded for this interruption.
- Android's retained `dumpsys usb` history recorded its gadget transitioning
  DISCONNECTED at device 13:14:12.443, CONNECTED at 13:14:12.733, and CONFIGURED
  at 13:14:12.924. This establishes USB reenumeration below the app listener.
- A later host/device clock sample placed the device clock approximately
  4.903–5.975 seconds behind the host (one-second device timestamp precision).
  This supports correlation of the event windows, not subsecond causal ordering.
- A current `server-status` query confirmed forced NATIVE, ADB 37.0.3, burst mode
  false. Current battery state was USB powered with 27% charge. Current state does
  not establish whether power was interrupted during the earlier event.
- A bounded `wevtutil` System-log query covering the matching UTC event window
  returned no records. That absence does not prove the absence of USB hardware,
  power, or driver events in other channels. The PowerShell event cmdlet could
  not load in the restricted environment; `wevtutil` was used read-only instead.

This is not merely an Android application-listener failure. The evidence does
not determine whether cable contact, a host/controller reset, device USB stack,
power behavior, or another low-level issue initiated it. NATIVE backend selection
is not a demonstrated universal fix. Nothing here can make a disconnected cable
carry an uninterrupted session; interrupted work must not be replayed.

Private evidence: `.work/usb-layer-investigation-20261224.json`,
`.work/usb-clock-events-20261224.json`, the existing watcher/exporter logs, and
Windows' existing ADB log.

## Definite exporter defects addressed separately

### Import ownership released before backend retirement

A deterministic regression held the old backend close pending and attempted a
second import through real local sockets. Before correction the exporter replied
success to the second import while the first backend was still closing. This
could overlap Android's single-client session retirement. The exporter now retains
its ownership lease until both backend and USB/IP streams have finished closing;
nested `finally` blocks still release ownership and task bookkeeping on errors.
The regression now rejects overlap and accepts a fresh import after retirement.

This establishes a software lifecycle defect and its correction, not the initiating
cause of the observed physical USB/ADB interruption or every RC+ reconnect symptom.

### Windows Proactor reset cleanup

Repeated exporter log stacks showed `ConnectionResetError` from socket `shutdown`
in Python's `_ProactorBasePipeTransport._call_connection_lost`. A deterministic
injected-reset reproducer against the installed Python 3.12 implementation showed
that socket close, server detach and the completed-cleanup flag were all skipped.
This matches the documented [CPython issue 160429](https://github.com/python/cpython/issues/160429)
and its [upstream correction](https://github.com/python/cpython/commit/7b06d6f80df2729a68f78d2a346c043d10f82fd6).

The TCP-only exporter now chooses a local `SelectorEventLoop` through
`asyncio.Runner(loop_factory=...)` on Windows; other platforms retain their normal
loop factory. No global event-loop policy, installed Python files, driver or OS
setting is changed, and exceptions are not simply hidden. The exporter's cap of
eight client tasks stays below Windows SelectSelector's documented 512-socket
limit. The exporter does not use asyncio pipes or subprocesses, which that Windows
loop does not support. See [Python platform support](https://docs.python.org/3.12/library/asyncio-platforms.html).
This entry point requires Python 3.11+ for `asyncio.Runner`; the installed 3.12
and 3.14 runtimes satisfy that requirement.

## Verification and deployment boundary

- Full Windows USB tooling discovery passed: 60 tests, zero failures/errors,
  on the installed Python 3.12 interpreter.
- Nine existing/expanded USB/IP tests passed, including the formerly failing
  held-close ownership regression.
- Two event-loop tests passed. The selected runtime loop handled 16 real local
  abortive TCP closes and fresh imports, retired session/backend tasks, completed
  bounded server shutdown and produced no event-loop callback errors.
- The TCP reset tests use local sockets only, with no ADB, virtual USB driver,
  Android or RC+ invocation.

```powershell
python -m unittest discover -s tools/windows-usb/tests -p test_usbip.py -v
python -m unittest discover -s tools/windows-usb/tests -p test_exporter_loop.py -v
```

An already running exporter retains its old code until a deliberate restart.
These changes improve session retirement and reset cleanup; they do not establish
that physical USB stability has been restored. Hardware acceptance remains a fresh
RC+ compile/execution and longer uninterrupted session after a controlled restart.

## Follow-up after Selector deployment: 14:23 and 14:25

The replacement exporter (PID 17440, started by the root session) was already
using the new Selector implementation. Subsequent read-only investigation did
not restart ADB, alter imports, change settings, or initiate screenshot/bulk
transfers. Each device query had a six-second deadline.

At host 14:23:06.526, the existing native ADB server recorded a transport read
failure and `transport_usb.cpp` write I/O error. The exporter recorded
`IncompleteReadError` at the same millisecond and accepted a fresh import at
14:23:11.215. The watcher observed `device-missing` at 14:23:08.040 and
`transport-ready` at 14:23:11.249. The ADB server PID remained unchanged.
Android's retained USB gadget history recorded DISCONNECTED at device
14:23:02.500, CONNECTED at 14:23:02.790 and CONFIGURED at 14:23:02.974. The
previous clock-offset caveat still applies; these clocks do not establish exact
cross-machine ordering. A fresh offset query could not complete because a second
interruption occurred during the root session's next screenshot attempt.

That second event appears in the ADB host log at 14:25:47.257 (read failure and
native USB write I/O error). The exporter closed at 14:25:47.258 and accepted
another import at 14:25:49.884. An independent tiny `adb shell date +%s` query at
host 14:25:48.464 exited 1 with no device present, corroborating a transport-level
loss rather than only an RC+ application error. No new Android gadget history
was requested after this second event, so its exact device-side timestamps are
not claimed. The System event-log query covering 14:23 again returned no records.

Both failed screenshot attempts were initiated by the root hardware test, not
this investigator. The retained `compound-before-elseif.png` from 14:23:06 was
549,730 bytes, had a PNG signature but no IEND chunk; exit code 0 alone therefore
did not establish a complete screenshot. However, earlier screenshots at
14:19:21 and 14:20:33 were 1,018,412 and 1,032,708 bytes respectively and did contain
IEND. Large screenshot transfers are associated with the two recent failures,
but the evidence does not show that every large transfer triggers a reset or
identify whether the initiating fault is cable/contact, host/device USB stack,
power, or backend behavior.

The new exporter logs contain clean session closure and reimport records for
these events, without the previous Proactor callback cleanup traceback. This
supports the bounded cleanup correction; it also demonstrates that the Selector
change did not eliminate the underlying ADB/USB interruption. No further definite
exporter defect or justified backend/power-policy change was identified from
these events. Avoiding bulk screenshots while testing an uninterrupted program
removes a concurrent stressor, but must not be presented as a root-cause repair.

Private evidence: `.work/compound-usb.err.log`,
`.work/usb-after-wireless-watch.log`, the existing host ADB log,
`.work/usb-layer-investigation-1423-20261224.json`, and
`.work/usb-clock-events-1423-20261224.json`. No user program was changed.

## Controlled download follow-up

After a later diagnostic session began with no ADB, exporter or RC+ processes,
the root session deliberately started the native ADB server and confirmed the
tablet online. The absence of that server before startup is not classified as a
physical USB interruption. With the bridge and RC+ still stopped, the new
`tools/windows-usb/probe_adb_download.py` performed two explicitly authorized
downloads of 1,048,576 known zero bytes from Android `/dev/zero`:

| Mode | Bytes received | Elapsed seconds | Exact length and SHA-256 |
| --- | ---: | ---: | --- |
| One raw `exec-out` stream | 1,048,576 | 0.156 | Passed |
| 4 KiB blocks, 20 ms device-side pauses | 1,048,576 | 17.563 | Passed |

Both ADB children exited 0 with empty stderr. No screenshot, remote file,
server reset, backend switch, forward/import change or RC+ operation was used.
Elapsed time includes shell/process overhead. These samples did not reproduce
the prior failure; they do not establish that pacing is necessary or effective,
nor exclude intermittent or data-pattern-dependent USB failures. They isolate a
known byte download from screenshot generation, not all variables affecting USB.
No additional stability repair is justified by these two successful samples.

The reusable diagnostic has a total deadline, cancellation and excess-output
termination, bounded buffering, and exact integrity validation independent of
ADB exit status. Seven local subprocess regression tests passed, covering
successful, truncated, corrupted, excessive, timed-out/cancelled and nonzero-exit
streams. Usage and limitations are in
`tools/windows-usb/ADB_DOWNLOAD_DIAGNOSTIC.md`. Private result records are
`.work/adb-download-raw-20261224.json` and
`.work/adb-download-paced-20261224.json`.

## Watcher implicit daemon startup policy

A separate definite configuration defect was found: the recovery watcher used
ordinary `adb devices` with its inherited environment while claiming it never
restarted ADB. ADB's client can launch an absent local daemon, so a watcher
started outside the native-backend shell could lose that startup preference.
This mechanism follows AOSP's
[client server-version/startup path](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/client/adb_client.cpp).
The documented Windows backend override is described in the official
[Platform Tools release notes](https://developer.android.com/tools/releases/platform-tools).
This is not evidence that daemon startup caused the earlier USB interruptions:
the investigated interruptions retained the same ADB server PID.

The watcher now requires `--adb-backend native|platform-default`. Native supplies
the two existing native-selection variables only to ADB child processes;
platform-default deliberately removes those overrides from its ADB children.
It neither modifies the running daemon nor kills/restarts it to enforce policy.
USB/IP children and the parent/machine environment remain unchanged. The CLI
reports requested startup policy separately from transport state and fails
before subprocess invocation if the option is absent. Eleven recovery tests
passed, including simulated absent-daemon environment selection, unchanged
parent/USB-IP environment and missing-option rejection. No live daemon was
stopped to test this behavior. The root session owns restarting the watcher with
the explicit native option; this code change does not update an existing process.

## Large upload interruption at 16:45

The root hardware session reported `adb install --no-streaming -r` pushing
56,080,602 bytes in 5.282 seconds before an EOF while reading the copy response.
The local APK size independently matches that count; a reported push count does
not prove device file integrity or installation. Host ADB log PID 30252 records
a native `transport_usb.cpp` write I/O error and transport read failure at
16:45:37.262. The same PID later records transport reset at 16:45:56.828.
The exporter closes with `IncompleteReadError` at 16:45:37.262. The updated
watcher reports device-missing at 16:45:37.326 and device-offline at
16:45:40.364, both with requested startup policy `native`.

This event was therefore not an implicit restart into the default backend by
the watcher. It confirms that the native startup policy does not eliminate
large-upload interruptions. The prior successful 1 MiB downloads exercise a
different direction, size and protocol and cannot establish upload stability.
No new device calls, backend changes or recovery actions were performed by this
investigator during the root session's recovery.

The available explicit transfer mitigation is the existing acknowledged helper
`tools/windows-usb/transfer_android_apk.py`, with 6144-byte blocks and a numbered
ACK before each subsequent block, followed by complete remote/local digest
verification and shell success. It is preferable to the earlier ignored `.work`
prototype because it also bounds blocked writes, cancellation and cleanup,
creates its digest destination exclusively, and never installs automatically.
The prototype's earlier full-APK success and the generic helper's smaller real
fixture success justify trying this method; they do not yet establish success
for this new APK or repair the underlying USB fault. Installation must be a
separate step only after the helper's `verified` result. No blind retry or new
transfer mechanism is justified before that existing bounded option is tested.

Private evidence: `.work/runtime-native-watch.log`, `.work/runtime-usb.err.log`
and the host ADB log. No private device identifiers are reproduced here.

## Full acknowledged transfer and separate installation

After the user's cable check, the root session observed the tablet online at
18:06 and explicitly selected the generic acknowledged transfer helper. Its
local `.work/runtime-ack-transfer.log` reached `state: verified` for all
56,080,602 bytes in 770.625 seconds, within the 900-second total deadline.
The full digest was
`60c37ad001ec2bac86c5b0a6b8c778b8f717e593757ac9f9f2d0d405b736d004`;
the helper required matching remote and local digests and successful ADB shell
exit before this result. The record correctly retained `installed: false`.
The root session subsequently reported a separate `pm install -r` of the
verified digest-named file completing with exit code 0 and `Success`.

Monitoring here read only the local transfer log and performed no ADB, device
or process-control actions. The root session deliberately paused its recovery
watcher around 18:08 because the Android listener was stopped; that watcher log
therefore was not a continuous availability measurement. Cable handling and
paused recovery are additional conditions, so this result does not isolate
acknowledgement pacing as the sole cause of success. It establishes a complete
real transfer and separate successful installation using the generic helper,
not a root-cause USB repair or uninterrupted RC+ acceptance. RC+ verification
remains the root session's separate test.
