# Direct RC+ to Android controller compatibility

## Binding requirement

The user explicitly requires Android to be detected and controlled from Epson RC+ as if it were the real robot/controller. They rejected a read-only mirror and also rejected a Windows virtual-controller co-simulation substitute. Do not modify, open, run or reconfigure their PruebaEmotions program to develop the app. Do not silently change this architecture again.

## Actual state

The Android simulator includes local C4 kinematics, geometric collisions, functional gripper/parts, joint/Cartesian jogging, teaching and its own task runtime. The existing bridge is an in-memory contract, not an Epson wire-compatible controller. The SPEL semantic model recognizes Call, Go, Move, Speed and Wait; other source is represented as DirectCode. That is not a complete Epson controller execution engine or proof that compiled native projects run on Android.

The read-only API experiment is archived under docs/prototypes/rcplus-live-rejected, excluded from Android builds. It is not a deliverable for this requirement. Stable manual-control repairs remain at c76c5c0.

## Findings

- Installed RC+ 7.5.3 API manual Rev.20 describes RCAPINet as a client using an RC+ server process to access a real or virtual controller. Reading GetRobotPos does not implement the controller-facing protocol.
- Epson's controller documentation describes USB/Ethernet development-PC connections. No third-party controller-server SDK or complete PC-to-controller packet specification was located in the inspected API examples, manuals or public searches. This is a search result, not proof such information cannot exist.
- Remote Ethernet is a separate application control interface. Implementing its commands alone does not establish that RC+ can discover, identify, download to, debug or execute on this app as a controller.
- Visual Components documents external simulation driven by Epson's virtual controller and I/O exchange. Its current connector documents RC+ 8, so it is neither a direct-controller implementation nor proof of RC+ 7 native compatibility.

Sources:
- Local C:/EpsonRC70/manuals/English/e_RC+API70_r20.pdf, sections 1, Initialize, Connect, GetConnectionInfo, GetRobotPos.
- Local C:/EpsonRC70/manuals/English/e_EPSONRC+UsersGuide75_r6.pdf, PC to Controller Communications and Remote Ethernet.
- https://download.epson.biz/robots/data/ww/English/RC700_Controller.pdf
- https://help.visualcomponents.com/5.1/Premium/en/English/Connectivity/epson_robot.htm

## Missing acceptance gates

1. Obtain a specified or independently characterized PC-to-controller protocol: framing, connection negotiation, identity/version, errors and lifecycle. Do not invent successful replies.
2. RC+ connects to the Android endpoint as a controller, without a virtual Epson controller executing in its place.
3. Identify what RC+ actually transfers (source/resources/compiled objects) and implement the compatible execution semantics needed by an unchanged test program. Plain-text command parsing is not a substitute for compiled object compatibility.
4. Verify joints, Cartesian poses/orientation/TCP, task state, start/pause/stop, I/O, communication input and reconnect behavior.
5. Verify simulated pinza/parts/sensors and collisions against those execution semantics.
6. Run an isolated acceptance fixture, then user-controlled integration of their unchanged project. No source rewrite or test against a physical controller without separate explicit scope.

Direct compatibility remains UNIMPLEMENTED. There is no justified completion date or claim that another APK build closes these gaps. Current blocker is missing controller-side protocol/execution contract, not the tablet USB cable.

## USB protocol investigation (2026-12-15)

The user asked whether a custom protocol could substitute because RC+ connects over USB. Yes, a custom Android/PC protocol can be designed, but unchanged RC+ does not thereby understand it. A translator would still need to implement the Epson-facing interface. This is not approval to replace direct compatibility with the rejected virtual-controller mirror.

Confirmed through read-only static parsing of this installation:

- The Windows 10 x64 Epson INF binds `USB\VID_04B8&PID_0526` to the EpsonRobot service / `EPROBOT1x64.sys`, driver version 1.2.0.0 dated 2022-06-20. It is not an ordinary serial-port declaration in this INF. This identifies one installed driver's target, not every supported Epson controller.
- `WBProxy70.exe` imports Windows device enumeration, `DeviceIoControl`, file reads/writes, and Winsock connection/send/receive functions. Its selected metadata contains `CUsbSession`, `CTcpSession`, `ConnectUSB`, and `ConnectUSB2`. It is therefore a strong candidate for further transport analysis. These facts do not establish message layout, endpoints, ports or a successful handshake.
- PC daemon / RC API files inspected have CLR headers. Their absence of direct native socket imports does not prove absence of network functionality; managed calls and dynamic loading are possible.
- No vendor executable was launched, no driver was installed or replaced, no RC+ configuration or user project was modified, and no controller commands were sent in this investigation.

Reproducible inventory: [inspect_transport.py](../../../tools/protocol/inspect_transport.py), requiring `pefile==2024.8.26`, takes the Epson install directory and prints JSON. Evidence: [transport-inventory.json](evidence/2026-12-15/transport-inventory.json). It records selected metadata and hashes, not vendor binaries, source, license data or project content. The script was executed successfully against the installed files.

### USB feasibility boundary

Epson documents USB as a development-PC connection, with its installed driver and RC+ connection selection. Android's public USB accessory API instead describes Android Open Accessory communication with host hardware. A normal APK using that API is not evidence that the tablet can enumerate with Epson's device identity and endpoint layout. Changing device-level USB behavior would need separate device/OS feasibility work; merely matching an ID would still leave all protocol and controller execution requirements unresolved. No rooting, firmware modification or driver substitution is proposed or performed here.

An Ethernet-compatible Android endpoint could avoid the USB identity problem if the expected Epson network protocol is characterized, but it still requires native protocol compatibility. A custom protocol over USB would work only with a corresponding client or translator, not automatically with RC+.

Primary references:

- [Epson RC700 controller manual, development PC USB port](https://download.epson.biz/robots/data/ww/English/RC700_Controller.pdf), Functions section 7.
- [Android USB host/accessory overview](https://developer.android.com/develop/connectivity/usb).
- [Android USB accessory API](https://developer.android.com/develop/connectivity/usb/accessory).
- [Android Open Accessory protocol](https://source.android.com/docs/core/interaction/accessories/aoa).

### Next evidence required

Continue static characterization around WBProxy's USB/TCP session boundary. A usable independent implementation needs verified request/reply framing and lifecycle, not guessed responses derived from symbol names. Dynamic validation would require an isolated RC+ test session and a known-compatible endpoint or an authorized capture from a real controller; no such capture was obtained here. Capturing only a failed connection cannot establish the controller's replies or runtime semantics. Any future physical-controller capture must be separately scoped, without motion or changes to the user's production project.

Research checkpoint: transport implementation candidate and USB driver identity found; complete wire protocol, Android native endpoint and unchanged-program execution remain unverified/unimplemented. No new APK is warranted by this research-only change.

## Cleanup verification

`git diff --exit-code -- app` passed after archiving the mirror: app sources are exactly the previously verified c76c5c0 revision. Restored `EpsonRAsimulator-controles-verificados.apk` to SM-T970 with `adb install -r` (Success), then opened MainActivity successfully. SHA-256: `62f0c1917d3223b911ac837668ed22f08b90820ecd5f4db608b2f9fa31efee4c`. This is the build with 762 local tests and five device checks recorded in the manual-controls report. The experimental LiveHost was stopped and ADB reverse port 8765 removed. No claim of direct RC+ compatibility is made by this restoration.

Fresh cleanup build also completed successfully in 2m37s: testDebugUnitTest, assembleDebug and assembleDebugAndroidTest; 762 JVM tests, zero failures. Evidence: evidence/2026-12-15/direct-controller-cleanup.log.
