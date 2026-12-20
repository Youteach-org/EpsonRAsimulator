# Independent controller implementation status

Latest checkpoint (2026-12-20, joint commands): the installed Android build now
executes the limited literal `Go JA(...)` subset through SharedRuntime's existing
trajectory engine. Two consecutive native Epson COM commands over USB changed
all six displayed joints and completed successfully. 806 local tests and two
Android tests passed. Incoming owner-thread work and outgoing frame batches are
bounded at 32 each. Disconnect stops only this session's motion; unknown orders
still reject. Full RC+ GUI negotiation/configuration, dynamic wire pose reporting,
Speed/Accel, Cartesian paths, points/tools/I/O and program execution remain pending.

Historical checkpoint before joint motion (2026-12-20): version, simulator-owned name/serial/robot count,
literal Print and observed timestamp probe replies are implemented. Full build
passes 793 tests. The isolated native COM client queries version after a
16-second idle interval; this is not full RC+ negotiation. Registration,
configuration, live pose reporting and motion remain pending. Earlier
foundation-only descriptions below are historical.

Device validation completed after USB reconnection on 2026-12-20: latest APK
installed, one Android UI/socket test passed, and native Epson COM verified
identity, Print completion and idle/version over USB to Android. Full
registration/configuration and motion remain pending; see INTEGRATION_TESTS.md.

## Negotiation implementation (2026-12-20, native COM and Android USB verified)

The private factory reference C4 is now configured successfully. Earlier catalog
and model errors were caused by a missing Mounted Volume/ROM catalog and a
missing six-axis JointType argument. Normal Epson API calls resolved both.
No user project/profile was loaded or modified.

Android now has per-peer, per-channel console registration for observed profiles,
one-way update/release and client-version recording. Initial native validation
confirmed the registration acknowledgements, then exposed a 300-request retry
loop on unsupported SpelGetPcWaitStatus. The idle response is now implemented;
native validation now reports one wait query and zero rejected frames. This does not report motion as
finished or claim complete GUI readiness.

Native COM also verified these identification replies: simulator-owned locally
administered MAC (SpelGetMacAddress2), Virtual controller kind, and disabled Epson
Hand-service capability (separate from the scene gripper). Unknown operations
still fail explicitly. Full bootstrap configuration, live pose, compiled program
execution and complete RC+ GUI recognition remain pending.

The new APK is installed. The same native negotiation passed over USB to Android,
and its dedicated registration socket test passed without moving the robot.

Vendor resources and raw captures remain ignored under .work. Only original
implementation, tests and metadata evidence are committed.

Branch: feature/epson-controller-emulation, based on fbc8877 from feature/local-training-cell. Epson Emotion backup is excluded.

Implemented foundation: imported pure Kotlin frame codec; loopback TCP listener with configurable port (10001 default), bounded 64 KiB inbound payload, 3-second peer read timeout, single active peer, bounded metadata logs, disconnect/restart, explicit handler and optional greeting injection. It makes no outbound connections. Handler failures/unknown operations close the session without fabricated success. The listener is not yet connected to Android UI or SharedRuntime and is not a complete controller.

The handler is deliberately supplied by the integration layer: a generic echo used in tests is NOT an Epson controller implementation. No production handler, invented handshake, packet-replay controller or duplicate kinematic state was added. Pending session/operation handlers must derive replies from the existing runtime, after semantics are verified.

Canonical runtime remains SharedRuntime, with one state observed by both 3D and RC+ Trainer. All mutations must remain serialized on the owning thread. Network workers must use immutable snapshots and dispatch via the owning scope, not mutate runtime directly. Tool/TCP, workcell, collision guard and motion ownership must remain enforced. Existing Cartesian orientation mapping is provisional; do not call it RC+-calibrated.

Pending: real negotiation, dynamic query schema, joint/Cartesian commands, tool/point/I-O mapping, source/compiled runtime, lifecycle/UI integration, APK/device interoperability. No completion claim and no new APK installation for this foundation-only checkpoint.

## Android integration checkpoint (2026-12-16)

The earlier foundation-only description above is superseded for UI/lifecycle. EpsonSimulationProtocol now answers the independently verified version query and explicitly rejects other operations with diagnostic error 4660 via 0x66; 0x10 parameters 1/4 are observed without claiming complete watchdog semantics. No pose or motion success is fabricated.

The project menu opens Conexión Epson RC+. It starts/stops a loopback listener manually, shows port/metadata/errors, exports bounded logs, and displays existing runtime joint and tool-mount values. Those UI values are not claimed as verified Epson wire coordinates. The server is disabled and closed in the background; it does not start automatically. INTERNET permission is declared. The UI never routes incoming motion into SharedRuntime yet.

Full build produced app and instrumentation APKs and 778 passing local tests. Device execution and RC+ over USB remain pending. The application is not a complete Epson controller.

Latest result: the production Kotlin version handler was verified through installed Epson COM on JVM and then Android over ADB USB. Android UI socket test passed; APK installed and background stop confirmed. This supersedes earlier device-pending statements, NOT the pending full negotiation/motion status. See INTEGRATION_TESTS.md and evidence/2026-12-16/android-usb-com-version.json (under superpowers/reports).

## 2026-12-19 increment
EpsonCommandProtocol accepts only literal Print for robot 1 with verified flag combinations. It delegates evaluation to the existing local Print gateway and constructs the observed acceptance/output/completion sequence only after successful evaluation. Invalid strings, unknown flags/robots, expressions unsupported by the gateway and all movement commands are rejected. EpsonPositionSchema is a context-dependent decoder, not a producer of live pose replies. The network worker does not mutate or read mutable runtime through the literal gateway. 787 JVM tests passed and native COM Print completion was verified against Kotlin; new device installation is pending USB availability.
