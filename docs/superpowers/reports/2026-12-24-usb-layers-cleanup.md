# USB interruption layers and exporter cleanup â€” 2026-12-24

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
  4.903â€“5.975 seconds behind the host (one-second device timestamp precision).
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
