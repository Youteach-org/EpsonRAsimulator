# Epson independent controller implementation plan

Updated 2026-12-20. Execute inline; user authorizes reversible implementation, tests, installation and GitHub backup.

## Objective and constraints
Android is an independent simulated controller using the existing SharedRuntime. RC+ must eventually query configuration/pose, send commands and execute visible robot tasks. TCP over ADB USB is the first transport; it is not native Epson USB. Preserve the existing simulator, limits and collisions. Never modify PruebaEmotions, Epson Emotion, backup/epson-emotion-rcplus-final or epson-emotion-backup. No physical robot, firmware/root/driver changes, license/protection bypass, fabricated success or capture replay as implementation.

## Plan status
- [ ] A — Protocol characterization. Capture reconstruction/catalog and exact roundtrip complete. Session, configuration and remaining operation semantics still incomplete.
- [x] B — Import original Kotlin codec and validate full capture with seven-byte fragmentation. Completed, including malformed-frame tests.
- [ ] C — Complete RC+ negotiation. Native COM version/rejection probes verified, including COM->USB->Android. Full GUI recognition/configuration remains pending. SpelConnectETH3 returning zero alone is NOT proof of negotiation.
- [ ] D — Independent controller engine. Bounded TCP listener and version/rejection handler complete. Position schema decoder and literal Print exchange are implemented. Simulator name/serial/count queries are also verified against native COM. Literal Go JA now drives SharedRuntime; dynamic pose replies, remaining motion commands, points/tools, I/O and program execution remain pending.
- [ ] E — Android integration. Connection panel/logs/lifecycle implemented. Current Print integration reuses the existing side-effect-free local literal evaluator. Go JA mutation dispatch is serialized on the runtime owner thread, with bounded inbound/outbound work.
- [ ] F — Device/interoperability. Previous APK and UI test passed; version query over USB passed. Latest Print and Go JA build passed Android tests and native COM checks over USB. Full RC+ task execution and native USB feasibility remain pending.
- [ ] G — Verification, documentation and GitHub. Verified Print checkpoint 74e1d03. Commit/push each tested increment and verify remote. Current local work must be validated before marking it complete.

## Immediate sequence

Latest verified increment: literal Go JA drives the existing six-axis trajectory
engine, accepts repeated commands, rejects out-of-range targets, and cancels on
disconnect without clearing collisions. 806 local tests, two Android tests and
two native COM joint commands over USB passed. Full registration/configuration
is still the next negotiation milestone; movement is no longer limited to Print.
1. COMPLETE: EpsonPositionSchema and literal EpsonCommandProtocol; 787 tests pass, including empty Print framing.
2. COMPLETE: JVM build/APKs and native COM Print completion passed. After reconnection, latest APK installed, Android socket/UI test passed, and native COM identity/Print/idle-version checks passed over ADB USB.
3. Identity queries and Print are committed/pushed through merge 716c003. Timestamp probe replies now pass 793 tests and the isolated 16-second native COM check; record and push this increment. Watchdog callback count is unchanged, not evidence of a completed handshake.
4. Continue configuration/negotiation characterization with isolated localhost clients; do not operate the user's program.
5. Implement runtime-derived position and motion only after field/frame semantics and ownership are verified.
6. Verify points/tools/I/O and a complete SPEL sequence with visible six-axis motion.

## Evidence
See docs/INTEGRATION_TESTS.md and docs/superpowers/reports/evidence/. Original capture is private in .work/capture and not committed. Master requirements: docs/superpowers/specs/2026-12-16-controller-emulation.md.

## Rulings

- 2026-12-20 movement increment: implement an explicitly limited `Go JA(j1,j2,j3,j4,j5,j6)` path using the existing JointMotion/SharedRuntime engine. Installed SPEL+ reference Rev.6, PDF page 417 (printed 409), documents JA and its singularity caveat. This does not establish calibrated Cartesian motion or full Epson interpolation equivalence.
- Keep socket reception independent of the runtime owner thread. Queue outgoing batches with a fixed bound; cancel this session's motion on disconnect. Never send successful async completion before the runtime finishes. Until the async-error record is independently characterized, a failure after acceptance closes the session without a fabricated success.
- Reuse one runtime controller per app lifetime and a reserved task only if it still belongs to that controller. Do not load, replace or run the user's RC+ project.
- The position opcode alone cannot distinguish Cartesian coordinates, joints and pulses; correlate display mode from its request.
- Request bytes 10..41 and response value 18 stay uninterpreted. Do not synthesize pose replies from incomplete semantics.
- Print can acknowledge success only after the existing evaluator accepts and evaluates a literal. Motion is restricted to the verified literal Go JA subset; other unknown commands remain rejected.
- Do not repeat the old unisolated monitor experiment. The new private factory reference was launched successfully on loopback port 11002, with bounded process lifetime and no user project. Initial registration was observed; robot setup is still missing. Catalog returned 1160, then model configuration returned 1027 (Auto mode). The normal Program-mode call subsequently succeeded, but model selection returned 7803 (invalid parameter) and the catalog stayed empty. Resolve factory model catalog/configuration before further probes; do not bypass protections or copy a user profile.

## Reference research checkpoint (2026-12-20)

Motion implementation is pushed at 8b24e9e. The subsequent reference probe is
research only; Android still does not claim full RC+ GUI negotiation. See
evidence/2026-12-20/reference-registration-metadata.json under the reports
directory. Latest ADB check after the user reconnected returned no devices;
no new APK or tablet test was performed in this research increment.

## Active registration increment (2026-12-20)

The isolated reference C4 is now configured through normal Epson APIs. The
missing ROM catalog and missing six-axis JointType list caused the earlier
empty catalog / 7803 errors. No user profile or program was loaded.

Implement a per-peer console registration table keyed by the observed logical
channel field A (native main and worker use channels 1 and 2). Support only
observed registration profiles, bounded storage, one-way update/release and
client-version recording. Ack registers the console; it does not claim model,
controller descriptor, program execution or complete GUI negotiation. Keep
existing unknown-operation failures. Clear registration on disconnect.

Validation: test malformed/unknown profiles, independent channels, release and
closed-session behavior; run the new socket registration test on Android; then
observe native GUI-profile negotiation over USB without motion or user programs.
Next: implement runtime-derived bootstrap configuration and characterize remaining
controller descriptor/status requests. Never replay reference packets as Android
state. Metadata: reference-c4-configuration-metadata.json in reports/evidence.

Registration increment validation: 819 local tests and both APKs pass. Native
COM identifies the actual Kotlin endpoint as Virtual, reads its own MAC and
completes the observed main/worker startup with zero rejected frames and one
PcWait query. The 300-query retry loop is resolved. New APK installation remains
pending USB recovery. Next work is runtime-derived bootstrap configuration and
remaining status/model queries, then an isolated full GUI recognition test.

Device follow-up: new APK installed; native console/identity negotiation passed
through ADB USB with no rejected frames, and the dedicated Android registration
test passed (1 test, 1.679 s). Fixed the test-only menu label encoding failure.
No movement tests were repeated and no user RC+ program was loaded or changed.
The USB blocker is cleared for this checkpoint; its intermittent cause is unknown.


## Read-only robot configuration increment (2026-12-20)

Implemented CB/CC model configuration from the active runtime RobotDefinition,
restricted to the verified six-axis C4-A601S. The response carries the simulator's
own name/serial and six joint types; reserved bytes and additional axes are zero.
CF/D0 exposes 22 preferences, enabling only dry-run, virtual I/O and motor-off
teaching. Configuration writes and unsupported models remain rejected.

Full build epson-robot-configuration-full.log passed: 822 tests, zero failures,
errors or skips, and both APKs generated. Independent static review found no
important issues. Native Epson COM against the actual Kotlin server read the
model, six axes and preferences successfully; registration had one wait query
and no rejected frames. Evidence: reports/evidence/2026-12-20/
jvm-robot-configuration.json (relative to docs/superpowers).

Android installation/testing for this increment is pending: Windows sees the
Samsung ADB interface but ADB is offline after its service restart. No device
success is inferred from the previous APK's tests. Full GUI recognition is still
pending. Next: controller status (1F4/1F5), runtime-derived bootstrap/pose and
actual motor/power state. The GUI also issues PRINT MOTOR,POWER; the current
literal-only Print handler cannot answer that expression. No user program was
opened or changed, and no physical robot was used.
