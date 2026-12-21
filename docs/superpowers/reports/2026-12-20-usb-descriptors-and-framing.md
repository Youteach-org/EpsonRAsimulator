# USB contract and next enumeration test

## Observed evidence

The existing pcapng is a NULL/Loopback capture of TCP ports 10001/5001, not
a USB capture. It cannot establish endpoint descriptors.

Windows has a non-present Epson PnP instance: VID 04B8, PID 0526, revision
0100, compatible class/subclass/protocol FF/FF/FF, service EpsonRobot,
driver 1.2.0.0. No physical controller was opened. No serial is published.

Read-only inspection of installed `eprobot1x64.sys` (SHA256
`5623F76893CB219BD140053A83F57BF411F12F29A028A75777E0DAC38273F7A6`)
established these interoperability behaviors, expressed as RVAs:

- 0x3B74: first interface; first bulk IN and first bulk OUT selected by type
  and direction, without fixed endpoint address matching. Pipe transfer
  parameter is 65536 bytes.
- 0x2ADC: zero optional string indices have fallback paths.
- 0x3F8C / 0x4180: USB writes prepend ASCII `ROBT` and a uint32 little-endian
  payload length. Header and payload are separate bulk writes.
- 0x19E0 / 0x1B10: receive worker checks the same header and rejects lengths
  above 100000 bytes.

These are observations of one installed driver, not a complete Epson protocol
specification. Vendor binary, disassembly and private capture remain untracked.

## Implemented increment

`Write-ExperimentalProfile.ps1` produces the 50-byte profile and provenance JSON.
VID/PID/revision/class are cached facts. USB 2 high speed, 512-byte packets,
IN 81, OUT 02 and no strings are laboratory choices compatible with the inspected
selection logic; they are **not captured hardware descriptors**.

`RobtBridge` translates envelopes to/from the existing simulator byte stream.
Tests cover 100000-byte payloads, fragmented headers, zero frames, malformed
headers, bounds and backpressure. The kernel path now retrieves URB buffers
before taking a spin lock. Reset/purge end the framing session; activation
defers child retirement until PlugIn returns. Normal retirement supports another
attach; partial construction failure still requires host teardown. Kernel
lifecycle behavior has not been exercised in Windows.

## Signed driver path

Ruling: use the existing signed USB/IP virtual host for the next runtime test,
while retaining the custom UDE source as development work. This removes our
unsigned kernel binary from the deployment path. Cost: a third-party kernel
dependency and a second transport implementation to maintain.

Official package: [usbip-win2 v0.9.8.1](https://github.com/vadimgrn/usbip-win2/releases/tag/v.0.9.8.1).
Downloaded x64 installer SHA256:
`38CAD6D4432B52D5BB9409D9AD03B72FDFFC4ADA4CD3A48FBECA1A2752A8518A`.
Installer Authenticode is valid (Cloudyne Systems). Extracted UDE/filter SYS and
CAT signatures are valid, signed by Microsoft Windows Hardware Compatibility
Publisher. `signtool verify /kp /c` verifies both kernel binaries. No test
certificate is present in this release's extracted files or installation script.
No vendor binaries are committed.

`usbip/server.py` exports only the synthetic device on 127.0.0.1:3240 and connects
only to the owned simulator endpoint on 127.0.0.1:11002. RC+ still selects USB.
It implements USB/IP discovery/import, standard descriptors, bounded bulk
requests, ROBT translation, pending IN/unlink, exclusive ownership and failure
on unsupported controller/vendor operations. It does not export real USB devices.
Protocol layout follows the [Linux USB/IP specification](https://docs.kernel.org/usb/usbip_protocol.html).

Real loopback tests cover listing/import, device descriptors, unknown-control
stall, fragmented full-duplex ROBT, pending cancellation, exclusive import and
bad-frame disconnect. These are not Windows enumeration or RC+ GUI tests.

## Remaining acceptance evidence

The signed virtual host was installed through normal administrator approval.
Windows enumerated the synthetic bus 1-1 device as Epson Robot Controller,
bound EpsonRobot, and reported PnP status OK/problem 0. RC+ 7.5.3 selected its
existing USB profile and exchanged native startup queries with the Kotlin
simulator hosted on Windows. No user project was edited or executed.

The 4660 dialog is the simulator's explicit unsupported-operation response.
The first missing queries were SpelGetSimulator (11C/11D),
SpelGetCooperativeMode (108/109), and SpelGetBgMainStart (113/114).
They now report the actual lab configuration: no Epson desktop simulation
service, one independent arm, and no automatic background-task launch.
GUI traces confirmed advancement beyond all three queries.

SpelGetPCComPort (371/372) reads slots 1001 through 1008 unconditionally.
The client consumes fixed 48-byte records: baud DWORD; data/parity/stop/flow/
terminator bytes; enabled at byte 11; timeout DWORD at 12; port name at 16.
All eight slots are disabled with empty names; no serial device is opened.
GUI traces confirmed all eight records were accepted. ReadHardwareConfig
ignores that helper's return code, so an earlier encoder failure can remain
the final error even after these records succeed.

SpelGetEncoder (33F/340) queries external conveyor encoder assignments 1..16;
parameter and the minimum body DWORD carry PG board and channel. Both are
zero because no physical conveyor encoder is assigned. Motor amplifier query
86/87 is also still unsupported and requires separate inventory validation.
The subsequent GUI test passed hardware loading and read the active C4 model
via CB/CC. The next unsupported queries are D5, DF, 2BC (nine-byte payload),
and 279; full GUI connection remains blocked at robot configuration startup.
Verification at this checkpoint: 844 JVM tests, zero failures/errors, plus
five passing Python USB/IP tests. All new query tests were first observed
failing before their implementations were added.

The USB lab probe uses a five-minute peer idle timeout because enumeration
can precede a manual GUI connection by more than the normal three seconds.
The Android server's default remains three seconds. Configure timeout before
starting; live mutation is rejected. These are Windows-hosted protocol tests,
not evidence of Android execution or complete RC+ connection.

### Subsequent USB startup checkpoint

The GUI now accepts D5/D6 (no additional S/T axes), DF/E0 (six installed
joints), 279/27A (no Epson gripper function definitions), Program-mode setter
199 (wire value 4, distinct from status value 3), controller UTC clock 7F/80,
and AutoStart 10B/10C disabled. The clock belongs to the simulator; Windows
time is never changed. Native clock set/get validation confirmed advancing
FILETIME values through the installed Epson library.

D2/D3 is the remote input/output assignment query: selectors 2 and 5 in the
high WORD. The PC-controlled simulator has no remote assignments and returns
count zero with the protocol's minimum four-byte body. The native
`LoopbackRemoteAssignmentsProbe` confirmed successful empty `int[]` results
for both queries. RC+ then passed both queries through its USB GUI profile
and advanced to 259 and 161; 161 is the next fatal unsupported query.
The same 4660 message can therefore represent a different startup operation.

Verification: 849 JVM tests, zero failures/errors. The new D2 regression was
observed failing before implementation. The JVM lab diagnostics require
JDK 17 or newer (`HexFormat`); Android does not use this Java probe.
These remain Windows-hosted integration tests, not completed Android control.

### GUI USB connection achieved

161 is SpelGetProjectName. The file-transfer service stores files but does not
load/compile an Epson project; it now reports native error 1104 (project absent).
RC+ explicitly handles this condition as empty project name/GUID. The read is
non-mutating, including during an in-progress upload; malformed reads and closed
sessions still fail with diagnostic 4660. Tests cover upload completion across
the query and ensure an uploaded source does not become a loaded project.

259/25A is SpelGetAccessMnp. It now returns the active robot number 1 after
validating the current C4 snapshot. RC+ no longer displays No robot.
Actual GUI verification after reconnection showed Connected on the USB profile,
Program mode, and Robot 1 / RA simulated robot / C4-A601S / simulation. The
connection remained active across subsequent observations and heartbeat traffic.
No user project was open and no robot task was executed.

851 JVM tests and five Python USB/IP tests passed. Remaining unsupported startup
queries (including 86, 121, 155 and the observed 2BC console commands) were not
fatal for this connection. A subsequent A8 registration on channel 3 was rejected
and needs characterization for GUI command/monitor use. Connection success is
not evidence of live motion, program execution or an Android-backed session.
The lab host exits after 15 minutes by design.

### TCP fragmentation reproduced and repaired

The Android APK was updated preserving its existing signing identity and data.
An Android-backed USB attempt reached A8 registration/ACK and heartbeats but RC+
timed out (1807). ADB subsequently disappeared; Android motion is still unverified.
Changing the header node identifier was ruled out using the Windows control host.

A controlled relay then split Windows-hosted responses into seven-byte chunks
with a 10 ms delay. The existing exporter reproduced USB timeout 1807. It wrapped
each arbitrary TCP read in ROBT, so USB could deliver incomplete Epson frames.
The exporter now reads the 16-byte Epson header and its complete padded body,
validates the total against the 100000-byte driver limit, and emits one ROBT
envelope per frame. With the SAME fragmenting relay, the RC+ GUI completed USB
connection and displayed Program / Robot 1 / C4-A601S / Simulacro.

Eight Python USB/IP tests pass, including a regression observed failing before
the fix, coalesced/fragmented replies, truncated EOF and oversized length rejection.
This proves the transport correction against RC+ on Windows; it does not yet
prove the Android-backed connection or GUI motion/program execution. No user
project or physical robot was used. The diagnostic relay and vendor dumps remain
private under `.work` and are not published.

### GUI commands, live runtime motion and native USB source execution

The auxiliary GUI A8 registration uses start mode 0 / flags 0x100 on channel 3.
It is now stored/released independently of the main console. The GUI Command
window sends 2BC / parameter 1 rather than the previously implemented 2C8.
An isolated factory virtual reference executing only `Print 123` confirmed the
2DB, 2C0 (body BC020000), 2F3, 2F1 (94-byte completion), 2DC sequence. No user
project was opened. Literal Print and Go JA now accept this GUI envelope; motion
completion still comes from the actual shared runtime, never the initial ACK.

RC+ GUI USB verification against `EpsonUsbRuntimeFixture` succeeded:
- `Print 123` displayed `123` and returned to its prompt.
- `Go JA(5,-5,10,5,5,10)` advanced through intermediate joint values, reached
  exactly [5,-5,10,5,5,10], released motion ownership and returned to the prompt.
- The separate native `UsbSourceProgramProbe` uploaded its own source, opened it,
  started main, halted/resumed, observed completion, then started/aborted again.
  Its source toggles output 73, waits and moves to [10,-10,15,10,10,15]; the host
  separately observed the final joint values. The source task occupied slot 2
  after the earlier GUI motion; the probe locates it by name, not a fixed slot 1.
  Connect/upload/open returned zero, finished/aborted checks were true, exit 0.

854 JVM tests, eight Python USB/IP tests and the Android debug build passed.
The new GUI-envelope regressions were observed failing before implementation.
The native C# probe compiles with the existing x86 framework-reference warnings.
The runtime host accepts a bounded lifetime argument (1..3600 seconds); this
session used 1800. This timeout belongs only to the Windows diagnostic host.

Outstanding at that checkpoint: Android-backed verification (ADB absent/offline despite Windows
seeing the Samsung interface), GUI Run-window project transfer/execution,
compiled objects and unsupported SPEL constructs. Switching USB clients required
detach/attach to establish a fresh backend session; transparent reconnect is not
yet verified. Native source execution is not proof of arbitrary RC+ projects.

### GUI build and Run-window main checkpoint

Created the owned `RAUsbLab` project under `.work/rcplus-usb-projects`, exposed to
RC+'s project picker by the `C:\EpsonRC70\projects\CodexRALab` junction. Its only
program turns output 73 on, waits one second, turns it off, and moves with
`Go JA(5,-5,10,5,5,10)`. No user project was opened or changed.

The GUI aborted transfer after Main.prg and robot1.pts because 8C
(`SpelGetFileInfomation`) was unsupported. An isolated virtual reference returned
8D with 82 bytes for an existing owned file, or error 1103 for a missing file.
The first 40 bytes match the upload metadata: attributes, size, 16-bit transfer
checksum, reserved bytes and three FILETIMEs. The store now atomically retains
the meaningful metadata with committed content, clears reserved reply bytes and
serves read-only queries without disrupting an in-progress upload. Failed and
incomplete transfers never publish metadata.

After the fix, RC+ displayed **Compilacion completa, sin errores** and transferred
Main.prg, robot1.pts, RAUsbLab.sprj, RAUsbLab.obj, IOLabels.dat, UserErrors.dat and
RAUsbLab.vis. Loading still validates/interprets the supported source subset;
accepting an .obj upload does not imply compiled-object execution.

The Run window then exposed a different 4660: its main entry uses
`SpelRunRemote(0)` / 193 parameter 0 rather than named `SpelStartTask` / 1C2.
That entry now starts the same validated source controller. Unmapped numbered
entries remain rejected. At 20:52 local, GUI Iniciar showed **Tarea main iniciada**;
the Windows runtime independently logged intermediate joints [2.2,-2.2,4.4,
2.2,2.2,4.4] and [4.72,-4.72,9.44,4.72,4.72,9.44], then the exact requested
[5,-5,10,5,5,10] with motion ownership released. Thus GUI project transfer and
main startup with actual simulated motion are verified on Windows.

857 JVM tests pass with no failures/errors; APK build succeeds. Both metadata
regressions and the GUI main-start regression failed before implementation.
GUI task-status notifications, speed/power controls and pause/stop controls still
need acceptance work; no claim of full GUI or arbitrary SPEL compatibility.

ADB briefly recovered and installed the preceding GUI-console APK successfully.
The subsequent metadata APK installation failed when the device disappeared;
the final build including 193 has not been installed or verified on Android.
Do not confuse the Windows runtime proof with an Android-backed session.

### Android-backed GUI acceptance (2026-12-20, UTC-06)

The final GUI-main APK was installed on SM-T970 / Android 13 after the tablet
restarted. Windows used ADB 37.0.3 with the documented `ADB_USB_LEGACY=1`
fallback (`server-status` reported NATIVE) and `install --no-streaming -r`.
The earlier LIBADBUSB session failed writes during transfer. Restart, backend
selection and non-streaming installation changed together, so the exact USB
failure cause has not been isolated. No driver replacement, key reset or
permanent security-setting change was made. The fallback is documented by
[Android's platform-tools release notes](https://developer.android.com/tools/releases/platform-tools).

An instrumented test then reproduced a separate application bug: after reading
the greeting and waiting 4.2 seconds, the Android server had closed the socket
before RC+ could open its session. AppSessionViewModel now configures the same
bounded 300000 ms idle timeout as the Windows USB fixture. Foreground lifecycle
still closes the listener when leaving the app. The previously failing test and
all three existing Epson connection tests passed on the tablet: **OK (4 tests)**.
The corrected APK was installed successfully; 857 JVM tests and both APK builds
also passed.

For the actual GUI check, no Windows JVM listened on 11002. `adb forward` mapped
11002 to the tablet's 10001 listener, and the signed USB/IP adapter used that
endpoint. RC+ remained on its USB profile. At 21:03:16 RC+ transferred the seven
RAUsbLab project files and displayed **Compilacion completa, sin errores**.
At 21:03:40, Run > Iniciar started main. Android's own connection panel recorded
RX 193 / parameter 0 and TX 65, and changed its actual six-joint state from
[0,0,0,0,0,0] to [5,-5,10,5,5,10]. Its tool mount changed from (0,415,570) mm to
(-38.39,433.15,602.10) mm. Opening Visual Lab showed the same final joint values.
Private UI dumps and the Android screenshot are retained under ignored `.work`.

This verifies the limited test program's compilation/download and execution on
Android from the RC+ GUI over USB, not just a Windows fixture. It does not extend
the supported SPEL subset or certify unimplemented speed/power, task notifications,
pause/stop controls or physical-controller parity. The user's original project
was not modified. Android was left displaying Visual Lab with its server active.

Continue RC+ USB hardware/configuration startup validation. Exercise a simulator-only
program and Android state before claiming complete integration. If enumeration
fails, record the actual control/URB error and implement its semantics; no fake
successful controller replies.

Rollback: stop this export, detach its recorded virtual port, remove the
installed USBip virtual host node using the signed devnode utility; remove only the two
identified usbip driver packages if no other user devices depend on them.
Do not remove Epson drivers or change Windows signature/security policy.
