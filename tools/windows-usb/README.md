# Windows virtual USB adapter — development implementation

This implements a UDE/KMDF adapter and a user-mode relay. **It has not been loaded
into a Windows kernel or detected by RC+. It is not a deployable Epson controller.**
The user authorized this architecture on 2026-12-20. No RC+ Ethernet profile is
needed by this design; an internal Android transport is separate from RC+'s USB
selection.

## Implemented

- `driver/adapter.c`: UDE host, explicit descriptor-driven child creation, default
  control endpoint and two bulk endpoints, administrative broker interface,
  64 KiB per-direction rings, maximum 32 deferred IN requests, owner cleanup,
  cancellation, endpoint purge completion at PASSIVE_LEVEL, and a 5-second broker
  lease checked every second. No default Epson identity is supplied.
- Broker/file callbacks serialize with each other; endpoint queues are sequential
  and use a shared spin lock. Deferred reads receive bytes oldest-first. Purging
  waits for requests already retrieved for completion, not just queued requests.
- `broker/`: full-duplex byte relay, bounded backpressure and socket send timeouts,
  cancellation and disconnect cleanup. Connects only to `127.0.0.1:11002`, which
  must be an owned simulator test endpoint or owned Android tunnel.
- `shared/bridge_core.h`: actual kernel ring and descriptor validation code,
  compiled unchanged in user-mode tests. Descriptor support is deliberately
  restricted to USB 2 high speed, no strings, one configuration/interface/alternate,
  one 512-byte bulk IN and one 512-byte bulk OUT. Unsupported profiles are rejected.
- `RASimUde.inf`: root-enumerated development host package for Windows x64
  10.0.16299 or later; passed WDK `InfVerif /w`.

USB OUT completion means accepted into the bounded transport buffer, not that a
robot instruction finished. Only the existing simulator protocol/runtime may
report instruction execution. Control requests not handled by UDE are stalled;
endpoint reset explicitly returns unsupported. There are no fabricated ACKs.

## Build and checks

Prerequisites: Visual C++ x64 Build Tools, .NET Framework compiler and Windows SDK
10.0.26100.0. The checked build used MSVC 14.50.35717. From repository root:

```powershell
./tools/windows-usb/Acquire-Wdk.ps1
./tools/windows-usb/Build.ps1
```

The acquisition script downloads the official Microsoft WDK NuGet
10.0.26100.6584, checks a pinned SHA-256, and extracts only under `.work/wdk`.
It does not install software system-wide. Build outputs are ignored under
`.work/windows-usb-build`: `RASimUde.sys`, `RASimUde.inf`, `RASimUsbBroker.exe`,
and test executables. The driver is **unsigned**, and no catalog is generated.
The build fails on compiler warnings, failing tests, link failures or invalid INF.

`Build.ps1 -TestsOnly` runs the shared C tests, actual local-socket broker tests
and builds the broker without requiring WDK. Tests cover malformed/truncated
profiles, invalid endpoints, ring overflow/wrap/reset, lease expiry, 64 KiB binary
traffic with fragmented reads, backpressure, EOF, cancellation and failure deadlines.
They do not simulate the Windows kernel or prove UDE request lifecycle correctness.

No installer or security-setting changes are included. After a separately reviewed
and signed deployment, the broker command would be:

```text
RASimUsbBroker --descriptor-profile <verified-50-byte-profile.bin>
```

No production profile is supplied: obtaining verified descriptor bytes is still
required. The synthetic bytes in unit tests are not Epson descriptors and are not
written to a profile file. The adapter rejects profiles outside its narrow support;
extend validation and implementation together when evidence requires it.

## Remaining gates before RC+ can use it

1. Establish the Epson USB descriptor/control-transfer contract. The installed INF
   confirms only VID/PID, not endpoint numbers or transfer semantics. The relay
   currently assumes a raw byte stream, which is **unverified for Epson USB**.
2. Implement any required vendor control requests, endpoint reset and USB-specific
   framing. Do not replace these with guessed successful responses.
3. Complete reconnect and rollback: this increment allows one child per driver
   instance. A failure after child creation, a disconnect or lease expiration
   requires an adapter restart; partially created objects live until teardown.
   This is a recorded development limitation, not reconnect support.
4. Exercise PnP removal, cancellation, reset, endpoint purge, overlapping cleanup,
   hung broker and memory pressure using Driver Verifier on an isolated Windows
   target. Source review fixes do not count as runtime proof of those paths.
5. Produce a legitimately signed deployment package. Do not disable Secure Boot,
   integrity checks or other Windows protections to load this development build.
6. Verify RC+ USB discovery and full GUI startup, then transfer and execute a
   simulator-only program. Existing Kotlin source-subset proofs are separate.

## Evidence and decisions

An independent source review found FIFO, cleanup/attach and deferred-request purge
issues. The implementation now always queues nonempty IN requests, uses sequential
endpoint dispatch, serializes broker cleanup/attach, and coordinates purge through
passive work items and completion tracking. Runtime review remains required.

Ruling: use bounded byte rings instead of request-ID messages for this first bulk
transport implementation. Cost: USB transfer-boundary semantics may require a
different bridge when characterized. Ruling: retain failed child objects until
driver teardown rather than attempt untested live rollback. Cost: restart required.
No claim that these decisions satisfy Epson's unknown USB contract.

References: [Microsoft UDE implementation](https://learn.microsoft.com/en-us/windows-hardware/drivers/usbcon/writing-a-ude-client-driver),
[WDF automatic synchronization](https://learn.microsoft.com/en-us/windows-hardware/drivers/wdf/using-automatic-synchronization),
[UDE purge completion](https://learn.microsoft.com/en-us/windows-hardware/drivers/ddi/udecxusbendpoint/nf-udecxusbendpoint-udecxusbendpointpurgecomplete),
[official WDK package](https://www.nuget.org/packages/Microsoft.Windows.WDK.x64/10.0.26100.6584).
