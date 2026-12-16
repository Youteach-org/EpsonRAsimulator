# USB transport status

Preferred authorized route: independent TCP server on Android, Windows ADB forward, RC+ Ethernet endpoint on localhost. This is TCP over a USB cable, NOT native Epson USB emulation. Intended test mapping: Windows localhost:11001 -> Android localhost:10001 (ADB forward tcp:11001 tcp:10001). Do not install that mapping until a server exists on the tablet and verify/remove only the mapping created by this task.

Verified: installed SpelConnectETH3 interface accepts an address and PortNo; an isolated probe actually reached a test listener on 127.0.0.1:11001 and exchanged initial frames after an experimental server greeting. The RC+ GUI's configurable port, complete Ethernet negotiation and Android path remain unverified. Native USB/TCP equivalence is NOT established.

Original Epson driver targets VID_04B8 PID_0526. Android accessory API is not proof that an ordinary APK can enumerate as Epson. ConfigFS/FunctionFS/UDC access and device-specific capabilities remain to be probed read-only. No root, bootloader, kernel, firmware or original driver changes authorized or made.

ADB attempted in the sandbox at this checkpoint failed to start its daemon (cannot read server OK). This is a local ADB environment failure, not evidence the tablet is absent. Previous workflow required elevated ADB; retry with appropriate execution permissions before asking the user to reconnect.
