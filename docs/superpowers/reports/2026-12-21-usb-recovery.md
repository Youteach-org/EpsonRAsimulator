# Android USB transport recovery and project reopen

All times below are 2026-12-21, UTC-6. Only the owned RAUsbLab project and
Android simulator were used. No user program, physical robot, Windows driver,
global power setting or authentication configuration was changed.

## Reproduced failures

The native ADB 37.0.3 server remained online after the prior screen-timeout fix.
Historical logs contain read/write I/O errors, but no new spontaneous failure
was reproduced in this session. Those historical failures still have no proven
hardware/driver root cause.

At 00:28:17, with no task running, a targeted `adb -s <lab> reconnect` returned
the tablet online within three seconds. Its tcp:11002 forwarding entry was
gone and `usbip port` was empty. Thus device-online alone does not recover RC+.
The old bridge had no supervisor to restore either resource.

After restoring the transport, RC+ connected but compile failed with 4660.
The owned loopback capture showed query 0x16B returning project-open, followed
by 0x15F rejected with diagnostic 4660. The simulator lacked the project-close
operation needed before recompilation after reconnect. The earlier 0x101 path
operation also rejects, but does not block the verified successful build below.

## Changes

`tools/windows-usb/recover_android_usb.py` waits for one explicit tablet, restores
only tcp:11002 -> tcp:10001 with atomic no-rebind, and imports only the owned
127.0.0.1:3240/1-1 virtual device. Healthy resources are left alone. Missing,
offline, unauthorized and conflicting states do not trigger destructive recovery.
Every external command has a six-second timeout. Watch mode checks every three
seconds and logs state changes without device identifiers or payloads.

It never kills/restarts ADB, resets devices, changes drivers, controls RC+, or
replays motion. It is a separate opt-in process, not a Windows service/startup
installation. A hidden instance was left running for this laboratory session;
its private PID/log are .work/usb-recovery-watch.pid and .work/usb-recovery-watch.log.
The exporter and Android server must already be running. transport-ready means
the forward/import exist; it is not application-health or RC+ handshake proof.

Android now implements 0x15F as a real idle project close: clear compiled source
and point-table state, retain committed uploaded files and terminal task identity,
and require open before start. Active tasks reject close. Closing an already
closed project is harmless. Disconnect still stops owned work; recovery does not
resume it automatically.

## Verification

- Python recovery tests first failed because the recovery module was absent;
  all 16 recovery/USB-IP tests then passed, including eight new recovery cases.
- Two new Kotlin lifecycle regressions failed before implementing close.
  Full JVM suite and APK build: 879 discovered, 878 passed, zero failures/errors,
  one optional private-capture skip.
- The signed APK installed successfully over USB, without uninstall or data clear.
  SHA256: 4518B0F732AD18442ED1AB4B8C3A8632D95F7AF65AB265B84737DD4F560AF6CF.
- At 00:30:25 and again 00:37:24, targeted ADB reconnects lost the tunnel/import;
  the watcher restored both within the five-second observation window.
- With the updated APK, RC+ compiled at 00:37:08, then underwent the second
  reconnect. After reconnecting RC+'s USB profile, recompilation succeeded at
  00:38:11. The private capture confirms 0x15F now receives its 0x65 acknowledgement.
- RC+ started main at 00:38:47 and reported all tasks stopped at 00:39:00.
  Android joint readings changed through [19.3,-24.3,43.8,26.0,21.4,-22.8] and
  [18.4,-26.5,43.8,24.0,23.9,-19.4], finishing at [20,-20,35,20,25,-15] degrees.
  These are rounded UI samples, not calibrated trajectory measurements.

Private evidence: .work/recovery-compile.pcapng,
.work/recovery-compile-green.pcapng, .work/usb-recovery-joints.json,
.work/usb-reconnect-close-red.log, .work/usb-reconnect-green.log.
Raw captures, local paths in payloads and device identifiers are not published.

## Remaining work

1. Diagnose recurring raw ADB offline/read/write faults if they recur; a controlled
   reconnect is not a reproduction or cure of a physical/driver failure.
2. Longer unattended acceptance, physical cable removal/reinsertion and PC/device
   restart workflows. Current proof covers software transport loss while idle.
3. Integrate bridge/watcher start, stop and actionable health into a normal launcher.
   RC+ still requires reconnect after a genuine communication loss; transparent
   uninterrupted program execution through a dropped link is not implemented.
4. Remaining SPEL/controller scope: input-dependent branches/expressions, globals,
   arrays and parameters, motor/power, acceleration/blending, Local calibration
   from multiple points/LocalClr, P(expr), persistent controller storage, and a
   full end-to-end task with simulated gripper/sensors. No arbitrary-project or
   compiled-only .obj compatibility claim follows from these tests.
