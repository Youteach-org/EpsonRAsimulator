# Epson controller emulation implementation plan

> Execute inline using superpowers:executing-plans. User explicitly authorizes reversible implementation without design checkpoints.

Goal: independent Android controller that RC+ can query and command over a characterized transport.
Architecture: bounded pure Kotlin wire codec and session engine around the existing SharedRuntime; TCP listener owned by the app session; opt-in simulation UI. Python/tshark evidence pipeline is separate from the APK. No duplicate kinematic authority or packet replay as runtime.
Tech stack: Kotlin/JVM, Compose, existing runtime, Python standard library, tshark.
Spec: ../specs/2026-12-16-controller-emulation.md

## Global constraints
- Base fbc8877 on feature/local-training-cell; work on feature/epson-controller-emulation.
- Never use backup/epson-emotion-rcplus-final or epson-emotion-backup.
- No physical controllers, original program changes, rooting, driver patches or license bypass.
- Preserve unknown fields, reject unsupported operations without fabricated success.
- Keep simulation identity and compatibility status explicit.

## Tasks and gates
- [ ] A: reconstruct capture with sequence/overlap checks; bounded framing; catalog, chronological handshake, variation and correlation reports. Test split/coalesced packets, gaps, retransmissions, invalid lengths and exact roundtrip against capture.
- [ ] B: locate/integrate supplied Kotlin codec (currently missing ZIP); test captured streams with seven-byte fragmentation and malformed lengths. Preserve existing module rather than recreate it.
- [ ] C: characterize WBProxy interfaces and negotiation in isolated virtual test; distinguish session/channel fields from universal constants, physical Ethernet from virtual TCP. Unknown reply semantics block claiming compatibility.
- [ ] D: session engine + TCP server, dynamic queries from canonical snapshot, bounded logs, disconnect/reconnect and unknown-op handling. Real socket tests, session isolation, no accidental success.
- [ ] E: Android integration and connection panel, state snapshots and serialized runtime dispatch; lifecycle and export tests. No network thread writes SharedRuntime.
- [ ] F: USB ADB forward and read-only native gadget capability probe, isolated RC+ interoperability, Gradle suite/APK/device checks. Record each acceptance gate separately.
- [ ] G: documents EPSON_PROTOCOL, CONTROLLER_EMULATION, USB_TRANSPORT, INTEGRATION_TESTS; review changes, commit/push and verify remote.

## Review focus
- TCP segmentation is not application framing; preserve minimum four-byte body.
- Unknown opcodes and wrong session states never acknowledge success.
- Malformed unsigned lengths cannot allocate unbounded memory.
- Stop/background/disconnect must close socket workers and avoid stale state authority.
- Captured constants/opaque tails cannot be promoted to semantics without evidence.

## Progress / rulings
- Capture found on Desktop; original ZIP not found in attachments/Desktop/Downloads/Documents or ZIP members inspected. Asked for location; independent analysis continues.
- First reconstruction matches 114485 client and 16214344 server bytes, 5665 / 5731 frames. Pose lengths 42/152 are declared BODY lengths, total 58/168.

## Checkpoint before quota handoff
- ZIP subsequently appeared in real Downloads path and was extracted under ignored .work. Original codec integrated; no replacement from scratch.
- A reconstruction/catalog/variation/timeline tools implemented and five tests passed. Semantic analysis remains partial.
- B codec integrated; five JVM tests passed. Original capture harness run pending final log update.
- D listener infrastructure implemented, four socket/lifecycle tests passed; Epson session/operation handler NOT implemented.
- C loopback COM transport probe accepted TCP and initial frames, no completed negotiation. No physical endpoint or user project changes.
- E/F not implemented/run. G documents and continuation prompt prepared for GitHub checkpoint. This is not completion of the master plan.

- Original Kotlin capture harness subsequently passed: 5665/5731 frames, 15 poses, exact roundtrip with 7-byte reads, no skipped tests.

## 2026-12-16 tested checkpoint
B complete; A framing/catalog complete but semantics ongoing. C partial version/error reply verified through vendor COM. D partial handler/version/rejection plus listener. E connection UI, logs and lifecycle implemented; motion dispatch pending. F APK installed, Android UI socket test passed, COM->ADB USB->Android version query passed. Full negotiation and motion remain pending. Latest handoff: docs/CONTINUE_NORMAL_CHAT_ES.md.
