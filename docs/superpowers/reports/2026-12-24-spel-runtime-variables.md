# Runtime numeric variables — implementation and acceptance record

## Status

Implementation, software validation and bounded Android hardware acceptance
complete. The new APK compiled and executed from RC+ over USB. Intermittent USB
loss is not claimed permanently fixed. Earlier failed attempts remain below as history.
Only Epson RA Simulator and isolated RAUsbLab are in scope.

## Baseline and USB diagnostic

The new session found no running ADB, exporter or RC+ processes. Starting ADB
with the existing NATIVE process environment succeeded and the tablet was online.
Android retained the previously stopped attached part and displayed joints
(-20.0,-16.1,30.0,0.0,-103.9,0.0). The readonly native Epson client independently
read source/destination inputs both0 and gripper output0=1 after bridge restoration.
This was service restoration, not evidence of a fresh physical cable failure.

The bounded download probe performed one raw1MiB read in0.156s and one paced
4KiB/20ms read in17.563s; both passed exact length and digest verification. The
prior screenshot interruption was not reproduced. All67 Python tests passed.
No new permanent USB repair is claimed; diagnostic milestonee095b20 is pushed.

## Source semantics

Installed Epson help `variables.htm` documents function-local scope and zero
initial values; `cmd_integer.htm` documents signed16-bit Integer range. Vendor
manuals remain local and are not redistributed. This increment preserves the
existing strict whole-number assignment restriction instead of inventing implicit
numeric conversions. Intended subset uses local Integer/Real, arithmetic and
numeric comparisons in If/ElseIf. Runtime-dependent poses, configuration, I/O
addresses and loop bounds remain rejected. Exact final limits and acceptance
results will be recorded after implementation and testing.

## Test-first evidence

Three initial runtime variable tests failed against the prior implementation.
Both new sensor counter integration tests also failed at source open before
implementation. These failures establish that the existing constant expander
cannot already execute the requested sensor-dependent counters.
Private logs: `.work/numeric-red.log`, `.work/numeric-sample-red.log`.

## Implemented subset awaiting final acceptance

Assignments use task-local slots. Integer remains integral signed16; Real rounds
at assignment to finite Float32. Arithmetic is +,-,*,/ and unary signs; comparison
operators are =, <>, <, <=, >, >=. Sensors affect counters through If branches;
direct numeric `n=Sw(address)` is not added. Both Boolean operands are evaluated
against the same immutable numeric/I/O snapshots. Division by zero, non-finite
results and invalid numeric assignments abort before later effects.

The chosen bounded local lifetime zeroes locals on each inlined function entry;
caller and callee slots are separate and recursion rejects. This lifetime is an
explicit subset policy, not a verified claim of full Epson local lifetime behavior.
Fresh task runs reset values; paused tasks retain them; terminal tasks cannot resume.
Arithmetic failures retain a canonical task failureMessage and project as native
ABORTED event/status2, distinct from FINISHED3. Detailed reason text is not yet
shown in RC+ or the Android UI.

Numeric expressions are limited to256 source characters,128 nodes and64 typed
tree levels (source parentheses also bounded). Conditions retain1024chars,
64Boolean nodes and16levels. Functions and locals per function are limited to128;
names64chars. Existing4096 actions/16384 expansion visits bound compiled programs.
Live-dependent command operands and loop bounds reject; active For variables
cannot be assigned inside the body. Both movement paths remain prevalidated.

## Recovery policy correction

The recovery watcher could implicitly start a missing ADB daemon using a default
backend. It now requires an explicit startup policy; native sets only its ADB
child environment. All70 Python tests passed independently. Root restarted only
the owned watcher at16:41:56 with native policy; existing ADB PID30252 remained
running from16:33:26. Milestonecb9d7f1 pushed. This fixes backend drift on recovery,
not the earlier same-PID gadget resets, whose initiator remains unresolved.

## Epson compiler baseline

At16:41:03 the isolated GUI compiled and linked UsbSensorCounter's syntax, then
transferred the project. The old APK rejected project open with4660 at16:41:07,
as it does not support live counters. This is a before-update rejection, not new
feature acceptance. No task was started; user programs were not opened or changed.

## Full validation and installation attempt

Independent code review approved the final production changes. The focused suite
passed64 tests, including eager Boolean operand failures, nested same-name calls,
strict numeric range checks, pause/restart, static operand rejection and native
ABORTED notification rather than FINISHED. Root's full suite found936 tests:
935 passed,1 skipped,0 failures/errors. The final corrected active-loop-write
test was included. APK assemble succeeded in74s. Code milestonec6a0035 pushed.

APK size56,080,602 bytes; SHA256:
60C37AD001EC2BAC86C5B0A6B8C778B8F717E593757AC9F9F2D0D405B736D004.
At16:45:37 a normal non-streaming install reported the complete push count but
failed with EOF reading the copy response; this is not installation success.
Native ADB lost USB and then reported offline. ADB reconnect and a NATIVE daemon
restart did not restore it. Windows PnP restart of only the selected ADB interface
was denied by Windows. User reconnection was requested; do not mark Android
acceptance complete until the final APK is verified installed and run.

At that point, the planned next transfer used the bounded acknowledged-block APK uploader and its
digest verification, followed by separate package installation. This is a
transfer mitigation under test, not a demonstrated repair of USB signal loss.

## Follow-up after user reconnection and tablet restart

The user confirmed reconnection and then restarting Android/opening Visual Lab.
ADB remained offline or absent. A scoped Windows administrator helper subsequently
restarted only the selected ADB interface successfully (pnputil exit0 at16:53:16),
but enumeration still failed. A bounded comparison of local ADB36.0.2 NATIVE and
ADB37.0.3 LIBADBUSB also found no device. ADB37 NATIVE and its explicit-policy
watcher were restored; no driver or global backend setting was changed.

The later presence check returned DEVPKEY_Device_IsPresent=false for both the
tablet composite USB device and its ADB child. A CIM query for the ADB entity
also returned no instance. Earlier friendly-name/status listings must not be
treated as proof of a currently present physical device. This does not establish
why the device disappeared, but ADB cannot install the APK while it is absent.
User was asked to check the data cable; ACK transfer and Android acceptance have
still not run. The privileged helper and raw device identifiers remain private
in ignored `.work`, not distributed in the repository.

## Final installation, fast transfer and Android acceptance

After the user's cable check restored enumeration, the acknowledged transfer
completed with exact size/digest in770.625s; separate `pm install -r` returned
`Success`. The user rejected this slow method for routine use. A subsequent
normal `adb push` transferred the same56,080,602-byte APK in1.25s total
(copy0.969s,55.2MB/s), with matching Android SHA256 and ADB still online.
Normal fast ADB is again the default; ACK is manual diagnostics only, never an
automatic fallback. Cable handling and the temporarily paused watcher are
confounding factors, so this success does not prove a permanent transport cure.

RC+ GUI rebuilt isolated RAUsbLab at18:25:21 with `Compilación completa, sin
errores`, using USB and the installed Android server. `UsbSensorCounter.prg`
executed from GUI main and finished at18:26:42. Android UI observations showed
source occupied, destination occupied, carried part on return, then source
occupied again. The local demo never started. The independent native readonly
probe verified simulator identity and these final results:

| Case | Inputs64/65 | Outputs0/73/74/75/76/77 |
|---|---|---|
| Two sensor-confirmed transfers | 1/0 | 0/0/1/0/1/1 |
| Fresh run with cell absent | 0/0 | 0/0/0/1/0/0 |

For the second case, GUI disconnected and the local USB/IP session was explicitly
renewed; applications were not restarted. GUI rebuilt successfully at18:27:40.
Removing the prepared demo cell and running main again finished at18:28:23.
Joint readouts remained(20,-10,30,0,-110,0); the error branch set75 without any
transfer success outputs. This exercises a fresh sensor-dependent numeric
decision after reconnection rather than retaining the previous run's success.
The cell was restored afterward; no automatic replay or wireless fallback occurred.

Private evidence: `runtime-fast-push.json`, `runtime-running.xml`,
`runtime-running-2.xml`, `runtime-final.xml`, `runtime-returned.xml`,
`runtime-counter-probe.txt`, `runtime-empty.xml`, `runtime-empty-after.xml`,
and `runtime-counter-empty-probe.txt` under ignored `.work`.
This acceptance covers the bounded numeric subset and deliberate session renewal;
it does not certify general SPEL compatibility or recovery from every cable fault.
