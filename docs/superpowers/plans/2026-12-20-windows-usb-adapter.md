# Windows virtual USB adapter implementation plan

Execute inline using executing-plans; user explicitly selected the Windows USB
adapter and requested implementation and GitHub backup, not another design gate.

## Design

RC+ USB -> installed Epson USB driver -> our UDE/KMDF virtual device -> bounded
user-mode broker -> independent simulator. The Android link can use an internal
ADB tunnel; RC+ itself must use USB, not an Ethernet connection profile.
This is Windows USB emulation, not a change to Samsung USB firmware.

Implement the host adapter and a transport-independent, bounded transfer bridge.
Descriptor bytes and Epson USB-specific control requests require evidence before
claiming discovery. Do not fabricate a successful USB handshake. Keep unsupported
operations explicit. Build outputs and downloaded WDK remain ignored under .work.
No physical robot connections, user program changes, driver installation, test
signing changes, or disabling protections during this development increment.

## Tasks

- [x] Implement and test descriptor validation and bounded byte rings, including
  oversized input, malformed descriptor lengths, wrap, disconnect and lease
  expiry. Shared code compiles into the kernel adapter. Ruling: raw stream rings
  replace transfer IDs for this increment; transfer-boundary compatibility remains
  unverified and may require a different bridge.
- [x] Implement a UDE/KMDF host and administrative broker interface; compile with
  the official WDK. Requests must fail if no backend is available. Loading an
  unsigned kernel binary is not part of build verification.
- [x] Implement a user-mode broker transport and tests against a real local
  socket, preserving binary traffic and partial reads; no physical endpoints.
- [ ] Review, run appropriate checks, document exact remaining discovery gates,
  commit and verify the GitHub hash.

Independent source review completed; FIFO, deferred purge and attach/cleanup
findings addressed in source. Driver runtime verification remains outstanding.
Ruling: failed/closed child instances require driver restart in this increment;
no live rollback or reconnect claim. No binary was installed or loaded.

## Verification boundary

Compilation proves toolchain/API consistency, not kernel correctness. User-mode
tests prove shared logic and relay behavior, not USB enumeration or RC+ discovery.
Before deployment, review kernel cancellation/removal, obtain USB descriptors and
control-transfer evidence, and provide a signed driver and an isolated test target.

## 2026-12-20 follow-up: descriptors and framed transport

- [x] Characterize installed USB driver's descriptor selection and ROBT framing.
- [x] Generate explicitly experimental descriptors with provenance; validate them.
- [x] Implement fragmented ROBT translation and reset/purge retirement.
- [x] Implement loopback USB/IP exporter and independent socket tests for a signed host.
- [x] Verify official usbip-win2 package and Microsoft driver/catalog signatures.
- [x] Install signed host, verify actual enumeration/binding and RC+ USB discovery.

Ruling: use the existing signed USB/IP host for runtime testing instead of loading
our unsigned custom driver. RC+ remains on USB; USB/IP is internal loopback only.
The earlier one-child limitation is superseded for normal retirement, but partial
construction failure still requires host teardown. No kernel runtime claim.
Review found activation/deletion and partial-frame purge races: activation now
defers retirement; purge ends the session. USB/IP review found reconfiguration,
configuration-state and unbounded close issues; fixed with fail-closed transport,
configured export state and bounded close/abort. Clean-checkout tests use a local
synthetic fixture. See the USB descriptors/framing report for provenance and gates.

## 2026-12-20 GUI connection checkpoint

The signed USB/IP host was installed with administrator approval. RC+ completed
startup through its existing USB profile and displayed Connected, Program mode,
Robot 1 / RA simulated robot / C4-A601S / simulation. D2 remote assignments,
161 missing project identity (native error 1104), and 259 active robot selection
were the final startup gates for this check. No user project was opened or run.
851 JVM and five USB/IP Python tests passed. The Windows JVM lab remains bounded
to 15 minutes; persistent Android bridging, GUI command channels and full task
execution remain separate acceptance work.

## 2026-12-20 runtime execution checkpoint

- [x] Reproduce/fix TCP segmentation breaking USB replies (1807), verify GUI reconnection.
- [x] Accept the observed auxiliary registration and GUI command envelope 2BC.
- [x] Verify GUI Print and six-joint Go JA against the actual simulator runtime on Windows.
- [x] Verify native Epson USB source upload/start/halt/resume/finish/abort on an owned fixture.
- [x] Repeat GUI build/upload/main execution against Android through the USB profile.
- [x] Verify GUI project transfer and Run-window main startup with actual Windows runtime motion.
- [ ] Verify GUI task notifications, speed/power and pause/stop controls; expand unsupported source semantics.
- [ ] Verify client reconnect without retiring/reimporting the virtual USB device.

854 JVM tests and eight Python USB/IP tests pass; APK builds. Source execution
through the native client and GUI command motion are distinct verified paths.
No claim of full Android or arbitrary-project compatibility. See the report for
actual joint targets and remaining gates.

Latest GUI checkpoint: metadata query 8C/8D and main entry 193/0 implemented.
RAUsbLab builds without errors, uploads all project files, and Iniciar runs its
source to [5,-5,10,5,5,10] on the Windows runtime. 857 JVM tests pass; APK builds.
That checkpoint's pending Android installation was completed in the follow-up below.

## 2026-12-20 Android acceptance checkpoint

- [x] Install the GUI metadata/main fixes on the physical Android tablet.
- [x] Reproduce Android's three-second backend timeout with an instrumented test.
- [x] Allow a bounded five-minute foreground wait between USB import and RC+ Connect.
- [x] Re-run all four Epson connection UI tests on Android successfully.
- [x] Connect the RC+ USB profile to Android through ADB, with no Windows JVM runtime.
- [x] Compile/upload RAUsbLab without errors and start main using the RC+ Run window.
- [x] Observe Android joints change from zero to [5,-5,10,5,5,10], including the 3D lab controls.

857 JVM tests pass; debug and instrumentation APKs build. Android 13 on SM-T970
executed the program at 21:03 local (UTC-06). The limited source language and
GUI task/speed/power/pause/stop acceptance items above remain outstanding.
