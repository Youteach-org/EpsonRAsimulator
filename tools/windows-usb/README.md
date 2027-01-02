# Windows USB adapter — development and runtime test paths

Optional manual Bluetooth transport: see [wireless setup and limits](WIRELESS.md).
USB/ADB remains the default; wireless uses an explicitly selected separate backend.

RC+ must select **USB**. An internal loopback bridge is separate from RC+'s
connection type. No physical robot is opened and no user RC+ program is modified.
Windows enumeration, EpsonRobot driver binding and RC+ GUI USB connection are
verified. Android acceptance includes compilation, transfer and execution of
source programs, including imported points and Local frames. See the current
[program subset](../protocol/PROGRAM_INTEROP.md).

## Current runtime path

Use the legitimately signed usbip-win2 virtual host with `usbip/server.py`.
The official v0.9.8.1 x64 package's UDE/filter drivers and their catalog membership
were verified with `signtool /kp /c`. This avoids deploying our unsigned UDE driver.
See [evidence and remaining gates](../../docs/superpowers/reports/2026-12-20-usb-descriptors-and-framing.md).

The export listens only on 127.0.0.1:3240, bus 1-1. It requires the owned simulator
on 127.0.0.1:11002 before accepting import. The simulator can run on Windows for
initial tests or behind an Android ADB tunnel. No Ethernet profile is used in RC+.

After the signed virtual host has been installed through normal Windows admin
approval, start the simulator, then:

```powershell
./tools/windows-usb/Write-ExperimentalProfile.ps1
python tools/windows-usb/usbip/server.py --descriptor-profile .work/windows-usb-build/epson-experimental-profile.bin
# In another terminal, using the signed package's client:
usbip.exe attach --remote 127.0.0.1 --bus-id 1-1 --once
```

The profile records cached Epson VID/PID/revision/class. Endpoints 81/02, high
speed, 512-byte packets and absent optional strings are laboratory choices,
not claimed hardware captures. The installed Epson driver's selection logic
uses bulk type/direction rather than fixed addresses. Generated provenance is
stored alongside the binary profile.

The server implements standard descriptors/configuration, bulk IN/OUT, pending
read cancellation and ROBT envelope translation. Unknown control operations stall;
malformed frames or endpoint reconfiguration after traffic close the session.
Buffers, pending requests, connection count and shutdown waits are bounded.
It does not invent controller command replies or simulate successful execution.

## Exporter recovery after a disconnected session

The Python exporter requires Python 3.11 or newer. On Windows it now runs its
TCP-only service on a local Selector event loop to avoid an observed Python
Proactor cleanup defect after peer reset. It keeps the single-import owner until
the prior backend and USB/IP streams have finished closing. Closing each stream
has a two-second deadline; outstanding clients remain capped at eight. A new
import during retirement is rejected instead of overlapping Android's old session.
No system event-loop policy, Python installation or USB driver is changed.

These are bounded cleanup/reconnect corrections, not a cure for a physical USB
interruption. On December 24 the native ADB backend still recorded read/write
failure and Android recorded USB gadget reenumeration. No particular cable,
power-policy or backend cause has been established from that event. A running
exporter must be deliberately restarted to load these changes; reconnect RC+ only
after the old session is closed. Interrupted programs are never replayed.

[Layer evidence, regressions and remaining hardware acceptance](../../docs/superpowers/reports/2026-12-24-usb-layers-cleanup.md).

## Custom UDE source

`driver/adapter.c` remains an unsigned alternative under development: UDE/KMDF
host, admin-only broker IOCTLs, 64 KiB rings, 32 pending IN requests, 5-second
lease, passive purge completion and activation-aware retirement. Reset/purge
retire the framing session. Successful child retirement allows another attach;
partial construction failure retains objects until host teardown. Driver Verifier,
PnP, cancellation/reset races and runtime reconnect remain untested.

`broker/RobtBridge.cs` translates Epson USB `ROBT` + uint32LE length envelopes
into the simulator byte stream. Headers may arrive separately from payloads.
The decoder accepts up to 100000 bytes; outgoing envelopes fit the 64 KiB IOCTL.
The custom kernel currently rejects individual URBs above 65536 bytes; the
USB/IP implementation accepts up to 100000. Actual driver URB behavior still
requires runtime verification.

## Reproducible checks

```powershell
./tools/windows-usb/Acquire-Wdk.ps1
./tools/windows-usb/Build.ps1
python -m unittest discover -s tools/windows-usb/tests -p test_usbip.py -v
```

`Build.ps1 -TestsOnly` runs C profile/ring/lifecycle tests, C# real socket relay
and ROBT tests, and builds the broker. Full build additionally compiles/links the
unsigned kernel driver and validates its INF with Microsoft's WDK. Outputs stay
in ignored `.work/windows-usb-build`; no driver is installed by the build.
Python tests are self-contained and require no generated profile, driver or robot.

Android acceptance now includes RC+ GUI build/download and Run-window main:
the owned RAUsbLab source completed actual six-joint movement on Android 13.
To open the app from Windows without releasing the user's rotation lock:

```powershell
./tools/windows-usb/Start-AndroidSimulator.ps1 -Adb <adb.exe> -Serial <tablet-serial>
```

This explicitly starts MainActivity with `--activity-single-top`, reusing the
active screen. It does not change rotation settings or force an orientation.
Do not use `adb shell monkey` to open the simulator: Monkey's cleanup resets
rotation and releases its lock. See the [hardware and launch checks](../../docs/superpowers/reports/2026-12-30-here-tool-inspection.md).

Use the foreground Android connection panel to start port 10001, then forward
the cable connection before importing the virtual USB device:

```powershell
adb -s <tablet-serial> forward tcp:11002 tcp:10001
# Ensure no Windows runtime fixture is using 11002.
usbip.exe attach --remote 127.0.0.1 --bus-id 1-1 --once
```

RC+ still selects USB. AppSessionViewModel allows five minutes of idle waiting
for the GUI to connect; leaving the Android app stops the server. If ADB 37.0.3
on Windows repeatedly loses the device during writes, this session recovered
after a tablet restart using the documented process-scoped native fallback:

```powershell
adb kill-server
$env:ADB_USB_LEGACY = '1'
$env:ADB_LIBUSB = '0'
adb start-server
adb server-status
adb -s <tablet-serial> install --no-streaming -r <correctly-signed-apk>
```

Do not run recovery commands during an active RC+ session. This is an observed
recovery combination, not a proven diagnosis of the underlying disconnect.
See [official release notes](https://developer.android.com/tools/releases/platform-tools).

If small ADB shell commands work but large APK transfers stall, the explicitly
selected [acknowledged APK transfer helper](APK_TRANSFER.md) provides bounded,
paced blocks and full-file integrity verification. It does not install, restart
ADB, change backends or switch transports. Do not run competing transfers.

Remaining acceptance includes motor/power controls, broader source-language
support and recovery from persistent ADB transport failures. GUI task
notifications, pause/stop and speed factor have separate acceptance reports.
`JvmProtocolProbe --usb-lab` is a bounded 15-minute Windows test host, not a
permanent Android bridge. Passing startup does not prove execution or motion.
Do not disable Windows signing protections.


## Preventing idle screen-off disconnects

Leave the Android simulator visible and start its Epson server. The app now
keeps its own screen awake while that server runs, so editing a program on the
PC does not trigger Android's screen timeout and close the controller. Stopping
the server restores the previous screen behavior. This changes no global power
setting and needs no extra Android permission.

Leaving the app or deliberately locking the tablet still closes the server and
ends its session. Start the server and reconnect RC+ afterward; no interrupted
program resumes automatically. Raw ADB offline/read failures are distinct from
an available ADB device whose application port refuses connections. See
[stability evidence](../../docs/superpowers/reports/2026-12-21-usb-session-stability.md).

## Restore the transport after ADB reconnects

ADB reconnection removes its forwarding table and the imported virtual USB
device. `recover_android_usb.py` repairs these when the explicitly selected
tablet returns online. Start the Android server and owned loopback exporter
first, then run with the actual installed executable paths:

```powershell
python tools/windows-usb/recover_android_usb.py --adb <adb.exe> --usbip <usbip.exe> --serial <tablet-serial> --adb-backend native --watch
```

Without `--watch`, it performs one recovery attempt. With it, checks run every
three seconds when healthy. Consecutive failed checks back off at 3, 6, 12, 24,
then 30 seconds (capped); a healthy check resets the delay. Each subprocess has
a six-second deadline, and only state changes are printed as JSON. Stop with
Ctrl+C. No service or Windows startup entry is installed. Run only one supervisor for the laboratory bridge.

`--adb-backend` is required: `native` supplies `ADB_USB_LEGACY=1` and
`ADB_LIBUSB=0` only to this helper's ADB child processes. `platform-default`
explicitly removes both overrides in those children and uses the installed
ADB version's default. Neither choice changes the machine environment or an
already running daemon. ADB commands such as `devices` can implicitly start an
absent daemon; the choice prevents this watcher from silently losing the
selected native startup policy if that happens. JSON `adb_startup_policy`
records the requested policy, not a measurement of the running backend. No
daemon is killed to enforce it. Restart the watcher with this required option
after updating; older invocations without it fail before running any command.

Before each ADB child, the helper checks the default host listener at
`127.0.0.1:5037` with a bounded TCP connection and sends no payload. When no
listener exists on Windows, it requires `SHGetFolderPathW(CSIDL_PROFILE)` to
resolve an existing absolute directory matching `USERPROFILE`; otherwise it
reports `adb-profile-unavailable` without launching ADB. An existing listener
allows the normal ADB query even if the client token cannot resolve its profile.
Listener presence is not a health/authentication guarantee, and can race with
server exit. This helper targets the default local ADB server.

The Windows ADB profile lookup uses the Windows API, not `HOME` or
`ANDROID_USER_HOME` ([AOSP implementation](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/adb_utils.cpp)).
On this host the restricted token returned `0x80070002` and an empty profile,
consistent with the logged `Cannot mkdir '\.android': Permission denied`.
Setting environment variables is therefore not a fix. The guard neither
elevates nor changes permissions, reads/copies keys, or bypasses Android
authorization. Start ADB separately under the intended existing Windows user
with a working profile, then let the watcher use that daemon. Repeated Android
authorization prompts remain a separate diagnosis, not a claimed fix here.

It restores only tcp:11002 -> tcp:10001 and imports only loopback bus 1-1.
Conflicting forwards are reported and never overwritten (`--no-rebind`).
Offline/unauthorized/missing devices remain waiting; no explicit ADB kill/restart, USB driver
change, authorization prompt acceptance, RC+ command or motion replay occurs.
Before checking/importing USB, the watcher reads the selected tablet's TCP
listener inventory with `adb -s <serial> shell ss -ltn`. It requires a LISTEN
entry on port 10001; absent listeners report `android-listener-unavailable`,
and a failed inventory command reports `android-listener-query-failed`. Both
wait without attaching USB. This passive check opens no application socket
and sends no RC+ bytes. If `ss` is unavailable/restricted, recovery waits;
there is no active-probe fallback. It does not launch the Android server.

`transport-ready` means the listener was present and the forward and USB import
exist, not that the listener is responsive or RC+ has negotiated a connection.
The listener can disappear after the snapshot; this is not a liveness guarantee.
After a real drop, acknowledge RC+'s disconnect notice and reconnect its USB profile. A physical
link failure still interrupts the current session; this is recovery, not a
promise of uninterrupted execution through disconnected hardware.

## RC+ native automatic connection

### GUI responsiveness during automated testing

The January 2 target-filtered traces identified our Computer Use client's UIA
requests as an active RC+ CPU workload. In a short repeated comparison,
minimizing RC+ reduced its CPU use while the USB session stayed alive. It did
not reclaim the retained private memory or establish a permanent UI fix.
Keep RC+ minimized during long non-UI work while that tool is active; restore
it for deliberate native actions. Prefer screenshot-only observations and
documented native shortcuts over walking the entire point/grid accessibility
tree. Do not restart apps or change Windows power settings to hide a stall.
See [measurements and limits](../../docs/superpowers/reports/2027-01-02-rc-uia-mitigation.md).

The speed factor is currently a **pre-run** setting (1–100). Commit the edit
before Start and verify the displayed value; the native numeric field can ignore
Unicode-injected text, so a visible edit is not evidence that a SET was sent.
The accepted GUI tests used native numeric keys and focus commit. Changes during
an active task remain unsupported. Logical reconnection and virtual USB-import
loss both retained factor 10 in the accepted tests.

### Reconnect from the native interface

In **Setup / PC to Controller Communications**, select USB, enable **Auto Connect**
and Apply. This uses RC+'s existing connection preference; it does not modify a
SPEL program. With RC+ 7.5.3, after the bridge returns and the disconnect notice
is acknowledged, opening **Run / Execute (F5)** reconnects USB and builds the
project without pressing Connect. Close the Run window before manual rebuilding;
Build may also be disabled when RC+ considers the project already up to date.
The Run window still requires an explicit Start; interrupted work is not replayed.

This is operation-triggered reconnection, not unattended reconnection behind a
modal notice. Do not claim that the checkbox suppresses the disconnect notice or
keeps an existing task running across a dropped cable.
See [Epson's RC+ 7.5 guide, PC to Controller Communications](https://files.support.epson.com/far/docs/epson_rc_pl_70_users_guide-rc700_rc90%28v75r2%29.pdf#page=169).

## Repeatable sustained-session check

Once RC+ is connected to the visible Android server, run this in a terminal that
can read Windows TCP connection state (elevation may be needed):

```powershell
python tools/windows-usb/check_android_usb_session.py --adb <adb.exe> --serial <tablet-serial> --seconds 1200 --output .work/my-usb-soak.jsonl
```

This read-only check samples ADB, Android wakefulness/inactivity and the single
established backend at port 11002. Camera touches are recorded but allowed. A changed backend port, missing
connection, denied query or timed-out command fails the check rather than hiding
it through recovery. Each command is bounded to six seconds. Stop the recovery
watcher during this measurement so it cannot introduce a replacement session.
No socket probe is sent to the single-client simulator server. Evidence stays in
ignored .work and an existing output is never overwritten. A pass covers sampled
observations, not sub-interval outages or all physical/driver failure scenarios.

The observer now checks the default Windows ADB listener before every ADB command
and reports `adb-server-missing` without launching the client if absent. This
avoids knowingly starting a replacement daemon during a supposedly read-only
test. A daemon exit between the preflight and CLI invocation remains a race;
do not run recovery or restart tools concurrently with the measurement.

Exporter EOF logs identify `side=backend-android` (the ADB-forwarded Android
stream) or `side=usbip-client` (the Windows virtual USB client), the read stage,
expected and partial byte counts, session age and time since that side's last
complete read. Counts contain no payload data. Before the first completed read,
the activity age is the session age. A backend EOF identifies which stream ended;
it does not alone prove whether Android, ADB or the underlying USB stack caused
it. Compare it with ADB and Android diagnostics before attributing a cause.
