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

Install the verified signed virtual host through normal administrator approval;
record its device status. Start the owned simulator and USB/IP export; attach
only loopback bus 1-1. Verify EpsonRobot binding, then RC+ USB discovery and
configuration without modifying the user's program. Exercise a simulator-only
program and Android state before claiming complete integration. If enumeration
fails, record the actual control/URB error and implement its semantics; no fake
successful controller replies.

Rollback: stop this export, detach its recorded virtual port, remove the
ROOT\USBIP_WIN2\UDE node using the signed devnode utility; remove only the two
identified usbip driver packages if no other user devices depend on them.
Do not remove Epson drivers or change Windows signature/security policy.
