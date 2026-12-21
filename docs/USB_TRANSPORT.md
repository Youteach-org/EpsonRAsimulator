# USB transport status

## Windows virtual USB adapter selected and implemented in development

Later on 2026-12-20, the user explicitly selected the Windows virtual USB adapter.
The earlier statement below that this architecture had not been selected is now
historical. Source, reproducible build and tests are in
[`tools/windows-usb`](../tools/windows-usb/README.md). The UDE/KMDF driver and
user-mode broker compile; shared-core and local-socket relay tests pass, as does
WDK INF validation. The binary is unsigned and has not been installed or loaded.
No verified Epson descriptor profile is supplied. Native USB discovery, endpoint
reset/vendor control semantics and full RC+ compatibility remain unverified.
Do not revert to an Ethernet profile or call this development build a completed
USB controller. The next gates are in the adapter README.

## Current requirement and native USB blocker — 2026-12-20

The user explicitly requires selecting **USB in RC+**, with the tablet detected
as a controller. Ethernet/localhost and TCP over ADB are no longer the active
delivery route. Earlier results below remain historical protocol evidence only.

The unsaved Ethernet GUI experiment was discarded by ending only the owned,
disconnected RC+ test process with no project open. Verified afterward:
`NumConnections=8`, `CurrConnection=2`, no `Connection9`. The backed-up startup
project preference was restored. No user program was edited.

Read-only Windows evidence is in
`superpowers/reports/evidence/2026-12-20/native-usb-readiness.json`.
Reproduce with `tools/protocol/Get-NativeUsbReadiness.ps1` in PowerShell.
It prints no device serials or user-assigned names and makes no driver changes.

- The connected tablet enumerates as Samsung `USB\VID_04E8&PID_6860`.
  Its interfaces currently use Samsung, WinUSB/ADB and MTP services.
- The installed Epson INF binds `USB\VID_04B8&PID_0526` to EpsonRobot.
  No present device matched that identity in this check.
- ADB listed no usable device, including after `reconnect offline`. Windows
  still saw the tablet, so cable disconnection is not established as the cause.
- The Android implementation currently exposes a TCP listener, not an Epson USB
  device function. Changing the APK's protocol replies does not change USB
  enumeration. Matching an ID alone would also be insufficient: configuration,
  interfaces, endpoints, control transfers and transport semantics are unverified.

Android's public [USB APIs](https://developer.android.com/develop/connectivity/usb)
cover host/accessory communication, not arbitrary peripheral identity and endpoint
creation. The AOSP [UsbManager implementation](https://android.googlesource.com/platform/frameworks/base/+/master/core/java/android/hardware/usb/UsbManager.java)
marks device-function selection as a system API requiring MANAGE_USB. This does
not establish that Samsung exposes custom gadget functions to this app. A normal
APK-only implementation of native Epson USB is therefore not a supported path
established by the available evidence.

### Remaining engineering gates

1. Establish a supported way to expose the required USB device function. A
   tablet-side gadget implementation needs device/OS support; root, firmware and
   bootloader changes remain outside the authorized scope. Access to the tablet's
   actual gadget capabilities is still unverified, not inferred from AOSP alone.
2. Alternatively, Microsoft's [USB Device Emulation architecture](https://learn.microsoft.com/en-us/windows-hardware/drivers/usbcon/usb-emulated-device--ude--architecture)
   provides a Windows KMDF/UdeCx driver route. It would be a **Windows virtual USB
   adapter relaying to Android**, not direct native enumeration of the tablet.
   This architecture has not been selected, implemented or verified with RC+.
   Deployment/signing and a stable Android transport would be separate work;
   do not install a driver or weaken Windows protections to claim completion.
3. Obtain verified descriptors, endpoint and transfer semantics without a
   physical robot connection. Do not invent descriptors or assume the TCP frame
   transport is identical to USB. Changing an INF is not a protocol implementation.
4. Only after transport works, validate GUI discovery/configuration and program
   execution against the independent SharedRuntime controller. The existing
   bounded source-program proof is useful but does not satisfy these USB gates.

No native USB success, driver implementation, new APK validation or full RC+
program compatibility is claimed by this checkpoint.

## Historical TCP-over-ADB checkpoints

Joint-motion checkpoint (2026-12-20): the latest APK is installed and passed two
Android tests. Installed Epson COM sent two consecutive Go JA commands through
ADB forwarding; both completed and the scene showed all six target angles.
See `superpowers/reports/evidence/2026-12-20/android-usb-motion.json`.
The test listener was stopped and tcp:11001 removed afterward. Full GUI
recognition and native Epson USB remain unverified.

Current check (2026-12-20, after reconnection): the Print/identity/timestamp APK
is installed on SM_T970. Its UI/socket test passed. Installed Epson COM reached
Android through ADB USB and verified identity, Print 123 completion, and a
version query after 16 seconds. This supersedes the earlier device-pending
checkpoint. It does not establish full RC+ negotiation or native Epson USB.
The test listener was stopped and only the test's tcp:11001 forwarding removed.

Historical test route (superseded by the native USB requirement above): independent TCP server on Android, Windows ADB forward, RC+ Ethernet endpoint on localhost. This is TCP over a USB cable, NOT native Epson USB emulation. Test mapping was Windows localhost:11001 -> Android localhost:10001 (ADB forward tcp:11001 tcp:10001).

Verified: installed SpelConnectETH3 interface accepts an address and PortNo; an isolated probe actually reached a test listener on 127.0.0.1:11001 and exchanged initial frames after an experimental server greeting. The RC+ GUI's configurable port, complete Ethernet negotiation and Android path remain unverified. Native USB/TCP equivalence is NOT established.

Original Epson driver targets VID_04B8 PID_0526. Android accessory API is not proof that an ordinary APK can enumerate as Epson. ConfigFS/FunctionFS/UDC access and device-specific capabilities remain to be probed read-only. No root, bootloader, kernel, firmware or original driver changes authorized or made.

ADB attempted in the sandbox at this checkpoint failed to start its daemon (cannot read server OK). This is a local ADB environment failure, not evidence the tablet is absent. Previous workflow required elevated ADB; retry with appropriate execution permissions before asking the user to reconnect.

## Latest device check (2026-12-16)

Both APKs now compile, but the latest authorized ADB devices list is empty and Windows PnP does not show the tablet. Installation and port forwarding have not been verified for this build. When the authorized SM_T970 returns, test with explicit serial R52R10FE27X and loopback host port 11001 forwarded to Android 10001. This is TCP over ADB USB, not native Epson USB enumeration. No driver/root/firmware changes were made.

Latest result: the production Kotlin version handler was verified through installed Epson COM on JVM and then Android over ADB USB. Android UI socket test passed; APK installed and background stop confirmed. This supersedes earlier device-pending statements, NOT the pending full negotiation/motion status. See INTEGRATION_TESTS.md and evidence/2026-12-16/android-usb-com-version.json (under superpowers/reports).
