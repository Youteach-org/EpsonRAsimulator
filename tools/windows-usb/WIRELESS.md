# Manual wireless transport for the Android simulator

USB/ADB remains the default. RC+ always selects its existing **USB** virtual
device; Bluetooth or WiFi changes only the Windows-to-Android byte transport.
There is no automatic transport selection, failover, retry or command replay.
Only select your owned Android simulator, never a physical controller.

## Bluetooth

Before switching, stop the USB recovery watcher (`recover_android_usb.py --watch`)
with Ctrl+C in its terminal. That USB-specific watcher can automatically attach
the shared virtual USB import when it disappears; it does not know which backend
the exporter selected. Leave it stopped throughout a manual wireless session.
Existing ADB forwarding may remain. Do not start another recovery watcher for
Bluetooth; reconnect explicitly as described below.

1. Pair the Android device using normal Windows and Android system UI if needed:

   ```powershell
   python tools/windows-usb/wireless_transport.py --pair
   python tools/windows-usb/wireless_transport.py --list-devices
   ```

   Listing reads cached paired Classic Bluetooth devices without radio inquiry.
   It neither pairs nor authorizes a device. `--pair` only opens Windows Settings.
2. Return to the Android simulator, select Bluetooth in the connection panel,
   grant the nearby-device permission when requested, and start the listener. Keep
   the app visible. Opening Android Settings backgrounds the app and stops its
   listener, so return and start it again after any pairing/settings visit.
3. Start the relay and explicitly select the Android device from the numbered list:

   ```powershell
   python tools/windows-usb/wireless_transport.py --transport bluetooth --interactive
   ```

   The simulator service UUID is `6e7b9d30-6b72-4d8a-9f14-0c2a8f5e3101`.
   Windows performs SDP service lookup, so no COM port or fixed RFCOMM channel
   is assumed. The RFCOMM socket requires Windows authentication. A caller may
   explicitly override `--service-uuid` for another owned simulator service.
   For a one-shot session without prompts:

   ```powershell
   python tools/windows-usb/wireless_transport.py --transport bluetooth --device <paired-MAC> --service-uuid 6e7b9d30-6b72-4d8a-9f14-0c2a8f5e3101
   ```

4. After the relay prints `ready`, manually restart the existing USB/IP exporter
   with the wireless backend selected:

   ```powershell
   python tools/windows-usb/usbip/server.py --descriptor-profile .work/windows-usb-build/epson-experimental-profile.bin --backend-port 11003
   ```

   Reattach the existing virtual USB device using the normal USB/IP procedure,
   then connect RC+'s USB profile. The export stays on loopback port 3240.
   The relay listens only on `127.0.0.1:11003`. Existing ADB forwarding on 11002
   can remain; it is never overwritten or used as a fallback.

On disconnect, acknowledge RC+'s notice and start Android's listener again if
needed. In interactive mode type **reconnect** explicitly, then reattach/reconnect
RC+'s USB session. Empty input quits. A one-shot invocation exits and must be
started again. No interrupted program resumes. Ctrl+C closes the current relay.

To return to USB, stop the wireless relay and restart the exporter **without**
`--backend-port`; its unchanged default is loopback 11002. Use the existing ADB
forward and reconnect the virtual USB device. You may then restart the USB
recovery watcher if desired. Do not switch during execution.

## Optional WiFi

The Android TCP listener currently binds only to loopback. This change does not
provide a LAN listener, so end-to-end WiFi is **not available yet**. The generic
Windows TCP relay is implemented and tested only as preparation for that separate
Android work.

If the Android simulator explicitly offers its TCP listener on the selected
trusted LAN interface, this adapter can relay to its numeric IPv4 address:

```powershell
python tools/windows-usb/wireless_transport.py --transport wifi --host <owned-Android-IPv4> --port 10001
```

Select exporter backend 11003 exactly as above. No discovery, hostname lookup,
firewall modification or network reconfiguration occurs. This is a plain TCP
laboratory transport; the adapter does not add authentication to the Android TCP
listener. It is usable only where that listener is already intentionally enabled.
WiFi support here is a byte relay capability, not a physical-network acceptance claim.

## Bounds, metrics and evidence

Each process/session connects only once. Connection setup defaults to fifteen seconds
(maximum 30); waiting for the exporter defaults to 300 seconds (maximum 3600).
Each direction buffers at most 64 KiB; a pending write without progress for ten
seconds ends the session. Empty idle sessions have no relay-imposed deadline.
Shutdown/cancellation polling is 100 ms during relay and 200 ms awaiting export.
An occupied listen port fails closed. A terminated session discards unsent bytes.

JSON records report connecting, ready, failure and closed states. Closed metrics
contain bytes actually sent in each direction, relay duration, connection setup
duration (`connect_seconds`) and termination reason. Connection duration is **not**
command latency. The transparent relay cannot infer Epson request-response timing
without adding protocol-specific instrumentation; no response-latency claim is made.

```powershell
python -m unittest discover -s tools/windows-usb/tests -p test_wireless_transport.py -v
python -m unittest discover -s tools/windows-usb/tests -p test_usbip.py -v
```

Tests cover binary stream preservation, fragmentation, backpressure/write timeout,
EOF, cancellation, listener conflicts, manual selection/reconnect, native connect
error cleanup, SDK address layout, and unchanged exporter defaults. Native connect
tests use a fake API; real relay tests use local sockets. Paired-device inventory
was also read successfully on Windows. These checks do not prove radio throughput,
Android permission handling or RC+ operation over Bluetooth.

For a separate read-only application round-trip measurement, stop the relay and
RC+ session, leave the Android Bluetooth listener running, then use:

```powershell
python tools/windows-usb/probe_wireless_latency.py --device <paired-MAC> --samples 10
```

The probe measures the supported version request and response, including Android
application dispatch. Its request round-trip measurements are separate from
connection setup duration and do not measure radio-only latency. Never run the
probe alongside the relay/RC+ session, since Android allows one active session.

Implementation references:
[Microsoft Bluetooth connect](https://learn.microsoft.com/en-us/windows/win32/bluetooth/bluetooth-and-connect),
[SDK packed address layout](https://github.com/microsoft/win32metadata/blob/main/generation/WinSDK/RecompiledIdlHeaders/um/ws2bth.h),
[paired-device search](https://learn.microsoft.com/en-us/windows/win32/api/bluetoothapis/nf-bluetoothapis-bluetoothfindfirstdevice),
and [Python socket portability](https://docs.python.org/3/library/socket.html).
Windows service-UUID addressing uses a small `ctypes` Winsock adapter because
Python's tuple address interfaces vary with platform/version. Byte transfer uses
Python sockets and `select`, with no third-party Bluetooth package or driver change.
