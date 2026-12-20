# Integration verification ledger

## 2026-12-16

- Python analyzer: five unit tests passed (out-of-order/retransmission/overlap, conflict/gap rejection, minimum body, truncated/oversize length, pose prefix).
- Original capture independently reconstructed in Python: 5665 client / 5731 server frames, exact byte roundtrip.
- Imported Kotlin codec: focused Gradle test run passed (`epson-codec.log`, 1m58s). Added fragmentation, minimum-body preservation, unsigned lengths, all truncated prefixes and pose-tail preservation tests.
- TCP server red gate: focused test compile failed with missing EpsonTcpServer before implementation (`epson-server-red.log`).
- TCP server green gate: PASS, 4 real-socket/lifecycle/bound tests; focused run also passed 5 codec tests and 4 existing catalog tests (`epson-server-green.log`, 1m48s).
- Original Kotlin full-capture harness: PASS with EPSON_CAPTURE_DIR, 1 test, zero skipped/failures/errors. Original 7-byte fragmented reads reconstructed all 5665/5731 frames byte-for-byte and verified 15 static poses. Gradle successful in 48s; see epson-original-capture.log and imported-capture.xml.
- Isolated Windows vendor COM -> local diagnostic listener: TCP accepted and initial frames observed after experimental greeting. COMPLETE NEGOTIATION FAILED / NOT IMPLEMENTED. Neither probe ran a robot program.
- Android UI, SharedRuntime wire queries, movement, APK and device acceptance: NOT IMPLEMENTED / NOT RUN in this checkpoint.

## User acceptance gates

1 listener starts: JVM verified; Android pending.
2 frames processed: codec and real JVM socket verified; Android pending.
3 RC+ compatible connection: pending.
4 coherent configuration: pending.
5 RC+ displays RA pose: pending.
6 dynamic reported pose: pending.
7 visible commanded trajectory: pending.
8 points/tools over protocol: pending.
9 SPEL sequence execution over protocol: pending.
10 USB transport end-to-end: pending.
11 new APK with integration: pending.
12 GitHub backup: verify commit/remote before claiming.

## Android integration build — 2026-12-16 (supersedes earlier build status)

- `epson-protocol-red.log`: expected missing-class failure before implementation. `epson-protocol-green.log`: focused protocol tests passed.
- `epson-lifecycle-red.log`: expected missing setStartAllowed failure before implementation.
- `epson-android-full.log`: BUILD SUCCESSFUL in 2m35s; testDebugUnitTest, assembleDebug and assembleDebugAndroidTest completed. XML aggregate: 778 tests, 0 failures, 0 errors, 0 skipped across 140 suites. Capture environment was set.
- New EpsonSimulationProtocol tests cover observed greeting/version, dynamic version provider, invalid version input and rejection of unsupported requests. Lifecycle test covers background stop and rejecting delayed background start.
- EpsonConnectionUiTest compiled, NOT YET RUN. APK installation and COM->ADB->Android exchange NOT YET VERIFIED. Latest authorized ADB check lists no devices; Windows PnP check likewise finds no tablet/ADB device. Do not treat that as a protocol failure.
- Separate Windows-only loopback probes verified version response and diagnostic failure through the installed Epson COM library; SpelConnectETH3 returning zero is not a full negotiation test.
- Acceptance gate 11: APK built, device installation pending. Gates 3–10 remain pending. No full-controller completion claim.

## Verified device and USB checkpoint — 2026-12-16

- Both APKs installed successfully on SM_T970 R52R10FE27X. Initial instrumentation exposed a test synchronization race: stop was clicked before the polled UI enabled it. Test now waits for enabled semantics; rerun PASSED, 1 test in 2.321 s. Production code did not change for this correction. `epson-ui-sync.log` rebuild successful in 1m5s.
- Our compiled Kotlin server/protocol accepted an actual installed Epson COM version query on Windows JVM: result 0, RA SIMULATION 0.1.
- Same COM probe through host localhost:11001 -> ADB USB -> Android localhost:10001 returned result 0 and RA SIMULATION 0.1. No project opened, no motion, no physical endpoint.
- After confirming Android launcher was resumed, returning to the app displayed Servidor detenido. A rapid Home/start sequence did not establish onStop and was not counted as the lifecycle check.
- Temporary ADB forward removed after the test. Device connection intermittently disappears with ADB read failed; no root cause claimed and no driver changes made.
- Gates 1/2 verified on device; gate 10 verified for version/rejection subset only; gate 11 built and installed. Gates 3–9 remain incomplete. Full RC+ GUI negotiation is NOT verified.
- Independent review was unavailable due reviewer usage limit; local diff review and executable verification were performed.

## 2026-12-19 — local pending work completed

- Position schema red: missing class, then green (`epson-position-schema-green.log`, 1m50s). Four tests verify mode-dependent decoding, field order, opaque preservation and malformed/non-finite rejection.
- Print red: missing implementation (`epson-command-red.log`, 51s). Subsequent full suite caught empty Print output violating the four-byte minimum wire body. Fixed padding while preserving declared length 3.
- `epson-command-green-full.log`: BUILD SUCCESSFUL in 2m14s. 787 tests, 0 failures/errors/skips; app and instrumentation APKs built. The original capture test was enabled.
- Native Epson COM -> actual Kotlin JVM Print exchange: command returned 0, EndAsyncCmdEvent contained output 123 and zero completion fields. See kotlin-com-print.json. JVM probe uses a one-literal test evaluator; Android uses the existing RcLocalSpelCommandGateway.
- Independent static review found no important actionable findings in the position decoder, command subset, multi-response server or integration.
- Updated Android test includes Print acceptance/output/end sequence. Device execution for this build is pending: installation attempt failed because ADB lost the device; Windows sees Samsung interface, ADB restart shows offline. Previous device evidence is not counted as a test of this new build.
- Full RC+ negotiation, dynamic pose and motion remain pending. New read-only configuration probes map more requests without acknowledging unsupported operations.

## 2026-12-19 — identity queries

- Red gate: missing identity class/provider (`epson-identity-red.log`, 50s).
- Green full build: `epson-identity-green-full.log`, 2m27s. 790 tests, zero failures/errors/skips, both APKs built.
- Native COM against the actual Kotlin implementation read name Epson RA Simulator, serial RA-SIM-0001 and robot count 1, all result zero. See kotlin-com-identity.json. Values come from a validated identity provider, not captured Epson controller identifiers.
- APK installation remains blocked by unstable USB/ADB. A reconnect briefly restored the device but it disconnected during streamed installation; non-streamed fallback likewise found no device. No new device test is claimed.

## Session timestamp probe — 2026-12-20

- Red test: the three new keepalive regressions failed compilation because the clock provider did not exist yet.
- Green: full `testDebugUnitTest`, `assembleDebug`, and `assembleDebugAndroidTest` completed successfully; 793 tests, zero failures/errors/skips, including the original capture checks.
- Isolated installed Epson COM -> production Kotlin JVM: 16-second idle interval, version query result 0 with simulator-owned version. Timestamp replies appear in the server log. Five Watchdog callbacks occurred both before and after; their semantics remain unverified.
- ADB lists no device. This APK has not been installed or verified on the tablet. No user RC+ project or physical robot was accessed.
- Evidence: `superpowers/reports/evidence/2026-12-20/`; local build log `epson-keepalive-green-full.log`.

## Android installation and USB verification — 2026-12-20

- Tablet SM_T970 reconnected and authorized. Both APKs installed with `adb install -r --no-streaming`, each reporting Success.
- Application commit: a98d78e8fbe5dbaef7c039705818f1dc6a11cde0. APK SHA-256: 1a11ac08ecf6bf1294d460153dd6fdd0ea094f2390eead285486c3f93d870d10.
- EpsonConnectionUiTest passed: OK (1 test), 3.017 seconds. It starts/stops the actual listener, verifies version, rejection of an unsupported pose query, and Print 123 output/completion.
- Installed Epson COM -> localhost:11001 -> ADB USB -> Android:10001: identity, literal Print and 16-second idle/version probes all exited 0. Five Watchdog callbacks remain; no resolution of their semantics is claimed.
- Evidence: `superpowers/reports/evidence/2026-12-20/android-usb-session.json`.
- Cleanup confirmed on the tablet: Servidor detenido, Sin cliente TCP, 33 received/31 sent. Test forwarding removed. No user program was loaded or modified.
- Full controller registration/configuration and motion from RC+ remain pending. This supersedes earlier statements that the latest APK was not installed.

## Six-axis command execution — 2026-12-20

- Red tests exposed missing adapters, out-of-range clamping, rejection of a second task load, and unbounded owner-thread admission. Each was corrected. Final build `epson-motion-clock-green.log`: SUCCESS in 2m24s; 806 tests, zero failures/errors/skips; both APKs generated.
- Read-only independent review identified the unbounded incoming dispatch. It is now limited to 32 pending requests, with a deliberately stalled-dispatch regression. The existing outgoing queue is limited to 32 batches.
- First Android run was obstructed by the non-secure lock screen. After waking, motion exposed an always-running clock/Compose idle wait. The controller now pauses a clock it started once its task finishes (preserving a previously running clock), and the test observes intermediate state directly on the activity thread.
- Final installation succeeded on SM_T970 after USB reconnection. EpsonConnectionUiTest: OK (2 tests), 6.004 seconds. Test verifies intermediate state is not already the target, then exact six-axis endpoint and released ownership after completion; existing Print/version/rejection test also passes.
- Installed Epson COM -> ADB USB -> Android: `Go JA(5,-5,10,5,5,10)` and `Go JA(10,-10,15,10,10,15)` both returned command 0 and successful EndAsyncCmd fields, after 2050 ms and 2041 ms. UI inspection confirmed J1=10, J2=-10, J3=15, J4=10, J5=10, J6=15 degrees in the rendered scene.
- APK SHA-256: 1f3b9f700ed59f5a31b1c68e84709f77dce2dcad683b7820da06d580cff03d44. Evidence: `superpowers/reports/evidence/2026-12-20/android-usb-motion.json` and `android-motion-final.txt`. Private screenshot remains in `.work`.
- Cleanup: server stopped (10 received, 15 sent); only the task's tcp:11001 forwarding removed. User program untouched. Full GUI negotiation remains pending; this is verified movement through Epson COM, not completion of the entire project.

## USB reconnection verification (2026-12-20)

After reconnecting the tablet, both installed Android tests passed again
(5.584 seconds). The installed native Epson COM probe then completed both
Go JA commands over ADB USB in 2031 and 2041 ms. The scene displayed final
joints [10, -10, 15, 10, 10, 15] degrees. The server was stopped and the test
forward removed. No RC+ user program was loaded or modified. This validates
the existing joint-command subset, not full RC+ GUI negotiation. Evidence:
`superpowers/reports/evidence/2026-12-20/android-reconnected-motion.json`.

## Native registration and identity increment (2026-12-20)

Full build: 819 tests, zero failures/errors/skips; both APKs compiled.
New registration tests initially failed because the implementation was missing.
Review regression then demonstrated that unobserved profile pairs could replace
existing state; exact pair validation fixes that. Idle-wait and identity tests
also failed before their implementations.

The native GUI-profile COM probe against actual Kotlin now verifies main/worker
registration, client-version acknowledgement, own MAC and controller kind Virtual.
Its trace reports one wait query, zero rejections, and successful probe exit.
The earlier registration-only implementation produced 300 wait queries; that
retry loop is fixed for this startup subset. Native MAC BSTR includes a trailing
NUL, which the assertion trims before comparison. Full RC+ GUI remains pending.

Evidence: `superpowers/reports/evidence/2026-12-20/jvm-console-negotiation.json`.
Reproduce using compiled `JvmProtocolProbe.java` on localhost:11001 and:
`python tools/protocol/run_loopback_negotiation_probe.py --probe .work/LoopbackNegotiationProbe.exe --upstream-port 11001 --output .work/negotiation.json`.
The C# probe must be compiled x86 against the locally installed Epson interop.
For Android use ADB forwarding localhost:11002 to app port10001, then upstream
port11002. The test runner never opens a project or sends motion.

Device installation of this new increment is pending: after reconnection Windows
reported the Samsung ADB interface present, but ADB remained offline/absent.
The prior installed APK's movement evidence does not validate these new handlers.

### Android verification completed after USB recovery

The new app and instrumentation APKs were installed successfully. The native
Epson negotiation probe then passed over ADB USB: own MAC, Virtual kind, both
registrations, client version, one wait query and zero rejected frames. No user
project or motion commands were sent. Server and temporary forward were stopped.

The new Android test initially failed before opening the connection dialog due
to a non-UTF-8 accented menu label introduced in the test source. Replacing that
label with a Kotlin Unicode escape fixed the test; rebuilt instrumentation passed
`OK (1 test)` in 1.679 seconds. Production code was unchanged by that test fix.
Evidence: `superpowers/reports/evidence/2026-12-20/android-console-negotiation.json`.
This supersedes the pending-installation note above; full GUI/bootstrap remains
pending. The intermittent ADB disconnect cause has not been established.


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


## Live controller status subset (2026-12-20)

The native 1F4/511 query now receives a 32-byte 1F5 response. Only Program
mode is marked valid (mask 0x08); safety signals, phase, TP, motor/power,
calibration, home and remote-device status are unavailable, not fabricated.
The owner-thread provider reads the active C4 runtime and its collision latch.
A latched collision produces the existing own diagnostic 4660 for robot 1,
without clearing the collision. 4660 is not asserted to be an Epson collision
error number. Unknown masks, malformed queries and unavailable runtime reject.

Final build epson-controller-state-validity-full.log passed: 824 tests, zero
failures/errors/skips, both APKs generated. Tests first failed on the missing
handler. Native Epson COM then accepted the actual Kotlin status response,
model/axes/preferences and prior registration with one wait query and zero
rejected frames. Independent static review found no important issues. Collision
bytes are unit-tested; native/UI interpretation of a collision is still pending.
Evidence: reports/evidence/2026-12-20/controller-state-schema.json and
jvm-controller-state.json (relative to docs/superpowers).

The new APK is NOT yet installed: ADB briefly reported a serial-less device,
then lost its transport before the install started; subsequent device lists were
empty although Windows recognized the USB interface. No driver changes were
made. Android tests in this increment remain pending.

Read-only inspection of the GUI connect flow confirmed additional prerequisites:
version checks, task states, drive-unit/hardware configuration, current robot,
control-device selection, PRINT MOTOR,POWER, remote I/O, and project identity.
The connect flow can save an open project's file. Any eventual GUI acceptance
must therefore use an isolated empty session, never the user's open program.
No full GUI recognition, program transfer/execution or native Epson USB support
is claimed by these successful read-only probes.


### Android configuration/status verification completed

After the user enabled USB debugging and reconnected, ADB reported SM_T970
R52R10FE27X as device. App and instrumentation APK installation both succeeded.
Application commit b4e1ca72dde9ba85641e94ce846d488db5c9f3aa; APK SHA-256
731c3098805f7c7e08c3cc5d32e8f2190cbf5b5d60f66382a61122b3b8aef206.
The no-motion socket registration/configuration/status test passed: OK (1 test),
2.275 s. Native Epson COM then queried the installed Android through ADB USB:
C4-A601S, six joint types, 22 preferences and the valid Program-mode status
subset all passed, with one wait query and zero rejections. Evidence:
reports/evidence/2026-12-20/android-controller-configuration-state.json relative
to docs/superpowers. Server stopped and temporary tcp:11002 forwarding removed.
No user RC+ program was opened or changed. This clears the pending installation
and subset device verification above; full GUI startup remains incomplete.


## RC+ GUI version-startup correction (2026-12-20)

Read-only inspection of the installed RC+ 7.5.3 connection flow identified a
concrete startup defect: GetFirmwareVersion normalizes the previous identity
string into RA.SIMULATION.0.1 and CompareVersions parses integer components.
The installed comparison throws FormatException for that value. The separate
minimum-GUI selector was also rejected, so CheckMinGUIVersion could not pass.

Selector 1 now reports a conservative numeric wire feature level 7.0.0.0, and
selector 2 reports minimum GUI 7.5.3 (the actual client under test). This is an
independent simulator, not Epson firmware; it does not claim the entire RC70
command set. Later feature thresholds are not enabled. Own name/serial/MAC
remain unchanged, and compiled-parser selector 3 still rejects. No registry
version override or installed RC+ modification was used.

The regression failed before the fix. Full build epson-gui-version-full.log:
825 tests, zero failures/errors/skips; both APKs compiled. Independent review
found no important issues. Native COM plus the installed GUI's pure version
comparison verified the old-format failure and successful new checks, first
against Kotlin/JVM and then against the installed Android through ADB USB.
Android no-motion configuration/version test: OK (1 test), 2.3 s.
APK SHA-256: 35e7b1f2bd7f135d743e5f60209c47a2fcfafa68ba25247fdba99e8b87fc443c.

Evidence: reports/evidence/2026-12-20/jvm-gui-versions.json and
android-gui-versions.json relative to docs/superpowers. An initial USB probe
timed out after the app changed orientation and returned to its home screen;
reopening the panel using current UI bounds resolved that test setup issue.
Final native probe exited 0 with one wait query and zero rejections. Temporary
server/forwarding were stopped. Full GUI startup is still not established.

An earlier step in CController.Connect queries controller passwords. An attempted
normal query to the isolated factory reference was rejected by automatic review
as credential access. It did not execute. User asked for an explanation but did
not authorize it; that specific research remains pending explicit authorization.
No credential read or alternative workaround was executed. Continue other normal
configuration work without interpreting this version result as a full connection.


## Authorized factory startup settings query (2026-12-20)

The user explicitly authorized the previously blocked query only against the
isolated factory virtual reference. The probe was changed before execution to
record only empty/not-empty, never values or bodies. Normal SpelGetPassWord
slots 2 and 0 returned result 0 and empty=True. Request metadata: 83/slot,
declared length 0; response 84/parameter 0, declared length 1. The private
reference was stopped after the bounded run; no user program or physical robot
was used. This resolves the earlier approval blocker for this specific query.

The own loopback-only simulator now reports its own unconfigured password for
those two observed slots using a NUL-terminated empty value. This is not an
external credential lookup, import, password clear or authentication bypass.
Other slots and writes remain unsupported. Red test failed before implementation;
full epson-startup-settings-full.log build passed 826 tests with no failures,
errors or skips and generated both APKs. Independent static review found no
important issues. Native Epson COM verified both own empty settings against the
actual Kotlin endpoint, alongside the existing version/configuration checks.

Evidence in reports/evidence/2026-12-20/ relative to docs/superpowers:
reference-startup-settings.json, jvm-startup-settings.json and
next-gui-startup-query.json. The next GUI startup query SpelGetSWOptions was
executed only against our own Kotlin endpoint and returned 4660 (request 8F/0).
It remains unimplemented. No vendor software option keys were read or copied.
Do not replace this missing configuration with enabled licensed capabilities.

New APK SHA-256: 7c76d6222fa42fd35b06e3e36808f79224561e7ef9e0dc941bf94c2366b889f1.
Installation remains pending: ADB became empty, then offline after one server
restart. The installed tablet APK is still the previous version-startup fix;
its passing tests do not validate this new setting handler. Full GUI startup
and program execution remain incomplete.


## Empty software-option list accepted at startup (2026-12-20)

The simulator now answers 8F/0 with 90/count 0 and the minimum four-byte body.
It has no Epson software-option extensions. Native SpelGetSWOptions returns
result 0, count 0 and an empty int[] accepted by the GUI wrapper. No vendor keys
were read, copied or enabled; option writes remain rejected. The format was
first checked with an isolated prototype, then verified on the actual Kotlin
implementation and installed Android. This removes the previously observed
software-options rejection, not the remaining GUI startup requirements.

The regression failed before implementation. Full epson-software-options-full.log
build passed 827 tests, no failures/errors/skips. Independent static review found
no important issues. Both APKs installed; the no-motion Android startup test
passed in 2.46 s. Native COM over USB verified own empty settings, empty software
options, versions, identity, model/axes, preferences and partial state with one
wait query and zero rejected frames. The server and temporary forwarding stopped.
APK SHA-256: f4ad9584aa9455c69d58388088a77c33c99262484f9b0d09a19720d2a66be11f.
Evidence: jvm-software-options.json and android-software-options.json in
reports/evidence/2026-12-20/ relative to docs/superpowers.

This also completes device installation/verification of the preceding own-empty-
password-settings increment. The next confirmed startup rejection is
SpelGetRunningTaskStates2: request 23C/2 returns own diagnostic 4660. The installed
GUI uses the *2 task APIs with the conservative RC70 feature level; the *4 APIs
are used only when RC71 is advertised. No user program has been opened/changed.
