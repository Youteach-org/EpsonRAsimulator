# USB transport status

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

Preferred authorized route: independent TCP server on Android, Windows ADB forward, RC+ Ethernet endpoint on localhost. This is TCP over a USB cable, NOT native Epson USB emulation. Intended test mapping: Windows localhost:11001 -> Android localhost:10001 (ADB forward tcp:11001 tcp:10001). Do not install that mapping until a server exists on the tablet and verify/remove only the mapping created by this task.

Verified: installed SpelConnectETH3 interface accepts an address and PortNo; an isolated probe actually reached a test listener on 127.0.0.1:11001 and exchanged initial frames after an experimental server greeting. The RC+ GUI's configurable port, complete Ethernet negotiation and Android path remain unverified. Native USB/TCP equivalence is NOT established.

Original Epson driver targets VID_04B8 PID_0526. Android accessory API is not proof that an ordinary APK can enumerate as Epson. ConfigFS/FunctionFS/UDC access and device-specific capabilities remain to be probed read-only. No root, bootloader, kernel, firmware or original driver changes authorized or made.

ADB attempted in the sandbox at this checkpoint failed to start its daemon (cannot read server OK). This is a local ADB environment failure, not evidence the tablet is absent. Previous workflow required elevated ADB; retry with appropriate execution permissions before asking the user to reconnect.

## Latest device check (2026-12-16)

Both APKs now compile, but the latest authorized ADB devices list is empty and Windows PnP does not show the tablet. Installation and port forwarding have not been verified for this build. When the authorized SM_T970 returns, test with explicit serial R52R10FE27X and loopback host port 11001 forwarded to Android 10001. This is TCP over ADB USB, not native Epson USB enumeration. No driver/root/firmware changes were made.

Latest result: the production Kotlin version handler was verified through installed Epson COM on JVM and then Android over ADB USB. Android UI socket test passed; APK installed and background stop confirmed. This supersedes earlier device-pending statements, NOT the pending full negotiation/motion status. See INTEGRATION_TESTS.md and evidence/2026-12-16/android-usb-com-version.json (under superpowers/reports).
