# Windows USB adapter — development and runtime test paths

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
python tools/windows-usb/recover_android_usb.py --adb <adb.exe> --usbip <usbip.exe> --serial <tablet-serial> --watch
```

Without `--watch`, it performs one recovery attempt. With it, checks run every
three seconds, each subprocess has a six-second deadline, and only state changes
are printed as JSON. Stop with Ctrl+C. No service or Windows startup entry is
installed. Run only one supervisor for the laboratory bridge.

It restores only tcp:11002 -> tcp:10001 and imports only loopback bus 1-1.
Conflicting forwards are reported and never overwritten (`--no-rebind`).
Offline/unauthorized/missing devices remain waiting; no ADB restart, USB driver
change, authorization prompt acceptance, RC+ command or motion replay occurs.
`transport-ready` means the forward and USB import exist, not that Android's
listener is healthy or RC+ has negotiated a connection. After a real drop,
acknowledge RC+'s disconnect notice and reconnect its USB profile. A physical
link failure still interrupts the current session; this is recovery, not a
promise of uninterrupted execution through disconnected hardware.
