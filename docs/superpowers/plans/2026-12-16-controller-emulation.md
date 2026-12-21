# Epson independent controller implementation plan

Updated 2026-12-20. Execute inline; user authorizes reversible implementation, tests, installation and GitHub backup.

## Objective and constraints
Android is an independent simulated controller using the existing SharedRuntime. RC+ must eventually query configuration/pose, send commands and execute visible robot tasks. Latest user requirement: native USB selection in RC+, not Ethernet/localhost or TCP over ADB as the delivered connection. The latter is historical protocol-test evidence only. Native USB transport feasibility is now the immediate gate; see docs/USB_TRANSPORT.md and the read-only PnP evidence. Preserve the existing simulator, limits and collisions. Never modify PruebaEmotions, Epson Emotion, backup/epson-emotion-rcplus-final or epson-emotion-backup. No physical robot, firmware/root/driver changes, license/protection bypass, fabricated success or capture replay as implementation.

## Plan status
- [ ] A — Protocol characterization. Capture reconstruction/catalog and exact roundtrip complete. Session, configuration and remaining operation semantics still incomplete.
- [x] B — Import original Kotlin codec and validate full capture with seven-byte fragmentation. Completed, including malformed-frame tests.
- [ ] C — Complete RC+ negotiation. Native COM version/rejection probes verified, including COM->USB->Android. Full GUI recognition/configuration remains pending. SpelConnectETH3 returning zero alone is NOT proof of negotiation.
- [ ] D — Independent controller engine. Bounded TCP listener, startup subsets, literal Print/Go JA and atomic source upload are implemented. Native client now opens/executes a bounded source subset through SharedRuntime, including halt/resume/abort and real I/O effects. Dynamic pose, remaining motion commands, points/tools, full I/O protocol and general SPEL+ execution remain pending.
- [ ] E — Android integration. Connection panel/logs/lifecycle implemented. Current Print integration reuses the existing side-effect-free local literal evaluator. Go JA mutation dispatch is serialized on the runtime owner thread, with bounded inbound/outbound work.
- [ ] F — Device/interoperability. Previous APK and UI test passed; version query over USB passed. Latest Print and Go JA build passed Android tests and native COM checks over USB. Full RC+ task execution and native USB feasibility remain pending.
- [ ] G — Verification, documentation and GitHub. Verified Print checkpoint 74e1d03. Commit/push each tested increment and verify remote. Current local work must be validated before marking it complete.

## Immediate sequence

Current code: console registration, identity, C4 model/six joint types, read-only
preferences, partial live controller status, literal Print and literal Go JA.
Full native GUI connection remains unverified. Earlier movement tests must not
be substituted for the missing configuration work.

1. COMPLETE: new APK installed; no-motion Android registration/configuration/
   status test and native read-only probe over USB both passed.
2. Implement canonical simulated motor/power state and owner-thread readout for
   PRINT MOTOR,POWER, with coherent command admission and cancellation. Do not
   return constants while claiming the controls are implemented.
3. Complete the GUI startup prerequisites in the observed order: version
   compatibility, running tasks, drive-unit/hardware configuration, current robot,
   control device, remote I/O and controller project identity. Derive responses
   from simulator state; unsupported features must not acknowledge success.
4. Complete runtime-derived bootstrap and live pose replies, verifying the
   unresolved position fields and orientation semantics first.
5. Test GUI recognition only in an isolated empty RC+ session: its connect flow
   can save an open project. Never load or alter PruebaEmotions/Epson Emotion.
6. Complete points/tools/I/O/program transfer and a visible six-axis task through
   RC+. These are outstanding functionality, not consequences of a successful
   initial handshake. Commit/push each verified increment.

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

## Live task state projection (2026-12-20)

Implemented 23C selectors 1 (all) and 2 (active), returning 23D with 87-byte
records. Android reads its canonical TaskRuntimeState on the owner thread;
there is no second task executor or captured table. Stable normal-task IDs follow
load order, up to 32; all-query also reports the unused reference slots 65..80
and 257..267 (59 total). More than 32 tasks rejects explicitly. RUNNING, WAITING,
PAUSED and HALTED appear in the active list; FINISHED/ABORTED remain in all.
Source-file/line metadata and wall-clock start timestamps are unavailable (zero).
This does not implement uploaded SPEL programs or task control commands.

An isolated factory reference established the empty table shape and slot IDs.
A test-only fixture exercises the actual runtime to create a WAITING task.
Native Epson COM accepted both the empty table and the real fixture name/status;
FILETIME zero decodes successfully, but its GUI presentation is not verified.
Evidence: evidence/2026-12-20/jvm-task-states.json and jvm-waiting-task.json under
reports. Both native runs exited 0, with one wait query and no rejected frames.
Full epson-task-status-full.log build: 831 tests, zero failures; APKs compiled.
Independent review found no important issues, including the added fixture/tools.
APK SHA256: 4641a8ba4a87738b07b39348d1ec542fc76f39016fe561ecc51a32ffaf43fa67.
Device installation/test remains pending: latest ADB check lists no device.

The InspectTaskEnums development helper displayed an exception dialog because
assembly type enumeration had an unhandled dependency-resolution failure. Its
private helper now resolves available dependencies, handles partial type loading,
and exits on errors; the retry succeeded. This was not an Android application crash.

Remaining GUI startup includes drive-unit configuration (SpelGetDriveUnit),
hardware/I/O configuration (SpelGetHWOptions and conditional I/O queries), current
robot information and SpelGetConsoleDev, followed by motor/power state and other
startup paths. The Windows GUI is not currently running. Full GUI connection and
program execution are NOT verified. Do not describe native-query success as a
completed controller. Next work must address these actual startup dependencies.

## Virtual drive-unit inventory (2026-12-20)

Implemented the next startup query SpelGetDriveUnit: 103/slot -> 104, installed
flag in the parameter and little-endian amplifier mask in the minimum four-byte
body (declared length zero). The active C4 definition supplies six axes, represented
by one virtual unit with mask 63; units 2..4 are absent. This describes simulated
axis inventory, not motor power, and does not copy the reference's four-unit setup.
Malformed requests, unavailable snapshots and out-of-range slots reject.

The regression failed before implementation. Full epson-drive-full.log build
passed 832 tests with zero failures/errors/skips; both APKs compiled. Native Epson
COM accepted all four inventory responses from the actual Kotlin endpoint and
all previous startup queries, with no rejections. Independent static review found
no important issues. Evidence: drive-unit-schema.json and jvm-drive-units.json in
reports/evidence/2026-12-20/. ADB still lists no device, so this APK and the preceding
task-state increment have not been installed or verified on the tablet.

The next hardware and console queries were characterized using normal APIs on the
isolated factory reference; only schema metadata is retained in the repository.
SpelGetHWOptions uses 88 -> 89 and SpelGetConsoleDev uses E8 -> E9. Their production
handlers remain unimplemented. Full GUI connection, motor/power control, dynamic
pose replies and uploaded SPEL program execution remain incomplete. These are
substantive controller-engine requirements, not just a remaining USB setting.

APK SHA256: 2C02B435BEB54552662AF2E1ED197D11364170050A9E786EA078D97437F6FBC6.

## Hardware inventory and PC control descriptor (2026-12-20)

Implemented 88/0 -> 89/count 0 for the simulator's absent physical expansion
boards, and E8/0 -> E9/parameter 16 for the observed Program/PC descriptor.
SpelGetHWOptions returns an empty int[]; SpelGetConsoleDev returns PC=0. Runtime
virtual I/O is not yet exposed through Epson hardware/I/O queries. Writes and
other control devices are unsupported. Both handlers require a valid active C4
snapshot and reject malformed framing/parameters.

Regression failed before implementation. Full epson-hardware-full.log build:
833 tests, zero failures/errors/skips, both APKs compiled. Native Epson COM
validated these production Kotlin replies and previous queries with zero
rejections; independent review found no important issues. Evidence:
reports/evidence/2026-12-20/jvm-hardware-control.json. Windows validation proceeds
without depending on the tablet. Full GUI bootstrap/program execution is pending.

## Native source transfer and real task execution (2026-12-20)

The controller now receives normal SpelImportFile transfers into bounded volatile
storage, atomically publishes only complete files, and rejects invalid paths,
lengths, sequence numbers and capacity overflow. Observed sequence:97/1 prepare,
14 metadata300 (size@4,path@40),15 blocks (sequence high16,length low16; max65520),
17 commit,97/5 release. The implementation constructs replies and stores actual
received bytes; it does not replay packets or use host filesystem paths.

Added independent source execution for Function/Fend, no-argument Call, literal
Wait, On/Off and Go JA. All sources validate before any action can execute.
OpenProject15E, IsProjectOpened16B, StartTask1C2, Halt1C3, Resume1C4 and Abort1C5
now operate on the canonical SharedRuntime task. Owner checks prevent controlling
another session's task. Disconnect never clears a latched collision. Compiled-only
projects and unsupported syntax are rejected; this is not general SPEL+ support.

Regression evidence includes failed missing adapter/type tests and native open
4660 after successful upload before the lifecycle adapter existed. Joint-range
validation initially relied on a clamping utility; the failing out-of-range test
led to explicit bounds checking before conversion. Review found exponential Call
expansion through empty-function DAGs; a global16384-visit budget and regression
now bound it. Independent follow-up review found no remaining important issue.

Full epson-source-program-bounded-full.log build:840 tests, zero failures/errors/
skips; Android APKs compiled. Native client transferred >70KB exactly, opened the
source program, observed WAITING, halted, resumed to FINISHED, then started/aborted
a second run. The independent host verified actual output73 on/off and task
transitions. Both processes exited0, zero protocol rejections. Evidence:
reports/evidence/2026-12-20/jvm-source-program.json (verified=true), plus the earlier
negative jvm-source-program-red.json. Full RC+ GUI remains explicitly unverified.
Reproduction and limitations:tools/protocol/PROGRAM_INTEROP.md.
APK SHA256:C072851F4FEEA7889F6BE03BD0199FEA83A305244716E008AAB22B0DFC8FC82D.

Next:empty-session GUI connection to locate remaining bootstrap operations,
controller project identity, canonical motor/power state, dynamic pose, then
broader source-language coverage. This increment is validated on Windows and
does not depend on tablet availability; device installation remains pending.
