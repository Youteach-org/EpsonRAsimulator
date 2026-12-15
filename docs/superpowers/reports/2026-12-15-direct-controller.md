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

## Cleanup verification

`git diff --exit-code -- app` passed after archiving the mirror: app sources are exactly the previously verified c76c5c0 revision. Restored `EpsonRAsimulator-controles-verificados.apk` to SM-T970 with `adb install -r` (Success), then opened MainActivity successfully. SHA-256: `62f0c1917d3223b911ac837668ed22f08b90820ecd5f4db608b2f9fa31efee4c`. This is the build with 762 local tests and five device checks recorded in the manual-controls report. The experimental LiveHost was stopped and ADB reverse port 8765 removed. No claim of direct RC+ compatibility is made by this restoration.

Fresh cleanup build also completed successfully in 2m37s: testDebugUnitTest, assembleDebug and assembleDebugAndroidTest; 762 JVM tests, zero failures. Evidence: evidence/2026-12-15/direct-controller-cleanup.log.
