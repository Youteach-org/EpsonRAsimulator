# Independent controller implementation status

Branch: feature/epson-controller-emulation, based on fbc8877 from feature/local-training-cell. Epson Emotion backup is excluded.

Implemented foundation: imported pure Kotlin frame codec; loopback TCP listener with configurable port (10001 default), bounded 64 KiB inbound payload, 3-second peer read timeout, single active peer, bounded metadata logs, disconnect/restart, explicit handler and optional greeting injection. It makes no outbound connections. Handler failures/unknown operations close the session without fabricated success. The listener is not yet connected to Android UI or SharedRuntime and is not a complete controller.

The handler is deliberately supplied by the integration layer: a generic echo used in tests is NOT an Epson controller implementation. No production handler, invented handshake, packet-replay controller or duplicate kinematic state was added. Pending session/operation handlers must derive replies from the existing runtime, after semantics are verified.

Canonical runtime remains SharedRuntime, with one state observed by both 3D and RC+ Trainer. All mutations must remain serialized on the owning thread. Network workers must use immutable snapshots and dispatch via the owning scope, not mutate runtime directly. Tool/TCP, workcell, collision guard and motion ownership must remain enforced. Existing Cartesian orientation mapping is provisional; do not call it RC+-calibrated.

Pending: real negotiation, dynamic query schema, joint/Cartesian commands, tool/point/I-O mapping, source/compiled runtime, lifecycle/UI integration, APK/device interoperability. No completion claim and no new APK installation for this foundation-only checkpoint.
