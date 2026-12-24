# Sensor-dependent pick and place from RC+

## Scope

Android executes the uploaded supported SPEL source using canonical simulation
tasks, gripper state, workcell attachments and sensor inputs. Windows RC+ remains
the programming front end. Only the isolated `CodexRALab/RAUsbLab` program is
changed for acceptance; the user's program is not modified.

`UsbSensorPickPlace.prg` reads source presence at input64, uses output0 to close
the school gripper, waits for the source to clear after lifting, transfers the
part and opens at the destination. Input65 selects success(output74) or
failure(output75); output73 marks the active cycle. A second run without resetting
the part should take the missing-source branch and leave the robot stationary.
These are simulated signals. No physical robot or physical I/O is connected.

## Software evidence

- Targeted tests verify actual part attachment, transport and final released pose;
  source/destination sensors follow geometry and cannot be manually overwritten.
- Missing-part branch leaves joints stationary and gripper open.
- Conditions sample input when reached, after a runtime wait, rather than at
  project open or task start. Both branch paths are validated before any effects.
- Native bit request/reply semantics were separately verified with the installed
  COM client against an isolated owned endpoint; see
  [native bit evidence](2026-12-24-native-bit-io.md).
- Full JVM suite:911 discovered,910 passed,1 skipped,0 failures/errors. Debug APK
  assembled successfully using the existing signing environment. Windows USB and
  manual-wireless regression subset:47 passed; with the new APK-transfer tests,
  the final Python total is57 passed. No physical acceptance is inferred
  from JVM tests or the mock endpoint.

## Android acceptance checklist — completed; evidence below

1. Install the signed debug APK without uninstalling or clearing app data.
2. Keep USB as selected transport. Prepare bases/part in Android, leave the local
   demonstration READY and use a known reachable initial posture with collisions on.
3. Rebuild the CRLF sample in isolated RC+, start main, observe input64 On, part
   attached while carrying, input64 Off after lift, release and input65 On.
4. Confirm output74 On/output75 Off and no remaining attachment at completion.
5. Start again without resetting: output75 On/output74 Off, no further motion.
6. Separately reset the owned test cell and verify pause/continue/stop, preserving
   pose and no replay after interrupted ownership. Do not use the local demo.

## Historical setup failures before successful acceptance

At 11:48 local time ADB changed from offline to unauthorized after reconnect.
User subsequently accepted permission; ADB returned online at11:55. RC+ rebuild
attempted Main.prg compilation then cancelled
the connection/download step with1808 because the virtual USB backend was absent.
That is not a successful Android build/download/run. No additional driver install
was attempted for this unavailable-backend message.

The coherent targeted run passed50 tests. An initial repeat-run assertion failed
while concurrent edits were being compiled; it passed in isolation and in the
stable combined run without a production change. The diagnostic assertion is
retained. Full-suite first run found an old geometry count expecting6 instead of8
boxes; the two new sensor render volumes explain the difference. That test now
also asserts both sensors have no collision shape. The guarded Android HOME
operation returned all six joints to zero before installing the new APK.

At11:59 the streamed APK install failed and ADB became offline. Neither reconnect
nor a server restart recovered it. Windows denied the scoped ADB interface restart
for insufficient privileges; no driver was installed or changed. Cable-reconnect
question is pending. APK SHA256 is
`55D2C198ADAABFE86D863BDA0BF6853C139BEFEC081CF0B2C3ECD52B486A7934`.
Installation success and the Android acceptance checklist remain unverified.
Implementation and software evidence were pushed in02672ad, remote hash verified.

### Installation recovery after user reconnect (12:04–12:10 local)

ADB initially returned device. Non-streaming install stalled and ended with
`failed to read copy response: EOF`; the reported byte count is not installation
success. A later small shell query confirmed the staged APK was absent. A streamed
retry also stalled; a bounded shell health query timed out. The differential
deployment attempt could not initialize its package-manager query on that blocked
link and therefore did not establish differential installation success.

ADB host restart and scoped PnP recovery were attempted. One interval recovered
small shell commands, but a later captured parent-device restart returned exit50
(unsupported), so PnP restart is not a verified cure. ADB ended offline; blocked
installer clients were terminated before requesting a tablet reboot. No uninstall,
app-data deletion, driver installation or transport fallback was performed.
Android picking acceptance is still pending; no new code change was needed for
these host/device transfer failures.

## Limits

The source engine is bounded, not a full SPEL VM or compiled-object interpreter.
Numeric variables are expanded before execution; both conditional arms must leave
equal numeric environments. Branch continuations are separately planned with their
own pose/tool/point/speed context, within existing resource limits. Collision checks
still occur during actual motion. Gripper dimensions remain provisionally calibrated.
Single-bit native I/O support does not establish the full RC+ I/O Monitor's batch
polling, inventory, labels or GUI acceptance.

## Actual Android acceptance after reboot

The first APK was installed at 12:56:25 after an acknowledged shell transfer
verified all 55,888,274 bytes by SHA-256. RC+ rebuilt RAUsbLab at 12:58:07,
started main at 12:58:31 and finished at 12:58:56. Android's local demo remained
READY/action 1; it was never started. Actual source/destination inputs became
64=0,65=1. The isolated native USB reader independently returned output0=0,
73=0,74=1,75=0: released at destination with the success branch selected.

A post-cycle screenshot transfer failed using LIBADBUSB. A process-scoped switch
to the existing NATIVE ADB backend restored full screenshot transfer. This does
not prove the underlying intermittent cable/backend problem is cured. A later
normal non-streaming installation of the visual correction succeeded, transferring
55,888,274 bytes in 1.009s and reporting package-manager Success.
Final APK SHA256: FA2741903835CCF2BDA9DD5A35022B8D47C31561C63505EEF8DAD5F3340AEC0D.

The physical test exposed opaque sensor volumes hiding the workpiece. Detection
volumes now have no render component; sensing geometry/bindings are unchanged.
The full JVM rerun passed 910 tests with 1 skipped (911 discovered), no failures
or errors, and assembleDebug succeeded. Android visibly shows the actual yellow
part and empty supports. RC+ rebuilt without errors again at 13:07:18.
At speed factor25, main started at13:07:43; Pause during transport retained the
part in the gripper, with both presence sensors off. Resume/stop and empty-source
acceptance results follow below.

The native reader requires a fresh owned virtual USB session between clients.
One GUI reconnect without that refresh timed out (1807). A fresh loopback import
and Android server startup restored the GUI connection; no user program changed.

### Final APK pause/resume and empty-source acceptance

Paused Android scene captures at13:08:36 and13:09:06 have pixel-identical robot
viewport crops (0,180)-(1750,1620). The part is visibly inside the gripper and
Android reports carrying part,64=0,65=0. RC+ Continue resumed the cycle and all
tasks finished at13:10:00 with the part released,64=0,65=1.
Without resetting the cell, main ran again and finished at13:10:23. Before/after
viewport crops are identical. After GUI disconnect and a fresh owned virtual USB
import, the native read-only client returned64=0,65=1; output0=0,73=0,74=0,75=1.
This confirms the no-piece alternative and no pickup movement on actual Android.

### Stop and reconnect acceptance

After explicitly resetting only the test cell, RC+ rebuilt without errors13:12:03,
started main13:12:19 and Stop ended the moving task13:12:30. The GUI was then
disconnected, the owned127.0.0.1 USB/IP device reimported, and RC+ reconnected
without restarting either application. Robot viewport before/after reconnection
was pixel-identical; RC+ reported no tasks running. This was a deliberate client
session interruption after Stop, not a physical cable-loss test.

This bounded sensor-driven pick/place increment is accepted. Complete SPEL,
runtime numeric variable mutation, compiled-object execution and batch I/O Monitor
remain outside its implemented scope. USB is still selected; no wireless fallback
was introduced. Other Android devices and prolonged cable stability are unverified.


Post-acceptance limitation: a screenshot at13:14:16 was truncated; the watcher
recorded device-missing13:14:17 and transport-ready13:14:20. RC+ reported a
communication disconnect. Native ADB therefore does not eliminate all USB drops.
The next capture succeeded and its viewport was identical to the stopped scene
119.49s earlier, confirming no delayed replay across this additional interruption.
The warning was dismissed and the owned USB/IP session refreshed for reconnection.
No cable-movement cause is inferred. Sustained USB stability remains unresolved.
