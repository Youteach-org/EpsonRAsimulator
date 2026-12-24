# Manual wireless transport implementation plan

**Goal:** Keep RC+ USB and Android USB defaults while offering explicitly selected
Bluetooth and evaluating optional Wi-Fi within the simulator only.

**Architecture:** RC+ -> existing virtual USB/ROBT exporter -> loopback byte stream
-> selected Android transport -> existing EpsonFrameCodec and simulation session.
Bluetooth Classic RFCOMM carries the existing stream; it does not replace the
Epson protocol or introduce a real robot connection. BLE is not the initial choice
because it requires additional stream fragmentation/flow control. Wi-Fi requires
explicit endpoint selection and separate exposure/security consideration.

**Tech stack:** Kotlin Android BluetoothSocket, Windows Winsock RFCOMM, existing
Python USB/IP exporter, existing Kotlin runtime and unit tests.

## Binding constraints

- USB is the initial/default transport. Never automatically choose wireless.
- One active transport/session; transport changes are manual and explicit.
- No motion replay after loss. Preserve simulation pose/scene; terminate session
  ownership safely and allow explicit reconnection without resetting simulation.
- Do not modify user RC+ programs, physical drivers or physical robot connections.
- Device-independent UUID, permissions and capability checks; no tablet-specific
  IDs in shipped code. Pairing uses platform consent, never bypasses it.
- Connection metrics distinguish bytes, errors and measured timings from RF
  signal quality; unknown signal/latency must be shown as unknown.
- Software tests do not count as radio, pairing, latency or RC+ hardware acceptance.

## Work and acceptance

- [ ] Windows manual relay, device enumeration/selection, pairing handoff, status,
  bounded close/reconnect and regression tests. Owner: wireless_windows.
- [ ] Android transport abstraction, secure RFCOMM, permission/capability states,
  manual controls and protocol/session regression tests. Owner: wireless_android.
- [ ] Independent architecture/failure review. Owner: wireless_review.
- [ ] Root integration: compile APK and full applicable suites, inspect USB diff,
  test hardware pairing/connection and RC+ compile/run where accessible.
- [ ] Test disconnect/reconnect without simulation reset or automatic failover;
  capture measured latency/stability and actual hardware limitations.
- [ ] Commit and push independently verified milestones; maintain HANDOFF.md with
  completed/pending tests and next action. No false completion from compilation.

## Initial evidence

Existing exporter uses ROBT USB envelopes and an unchanged Epson framed backend
on loopback 11002. Android listens on loopback 10001 through ADB. Current server
closes peer ownership on disconnect and retains the application runtime.
Windows reports an Intel Bluetooth adapter and a paired Android tablet, but radio
service compatibility remains untested. No root HANDOFF.md was found in the repo;
the existing continuation ledger and historical HANDOFF-RULES.md were read.
