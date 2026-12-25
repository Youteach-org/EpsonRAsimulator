# USB authorization and sustained RC+ session

## Scope and outcome limits

Investigate repeated Android authorization and USB drops without modifying the
user's program, keys, drivers or power policy. Only RAUsbLab and the Android
simulator are involved. No wireless fallback. Earlier spontaneous USB failures
are not declared fixed by a later passing interval.

## Evidence

- Windows ADB recorded read/write failure21:39:25.700. Kernel-PnP removed the
  virtual Epson device14ms later; no Samsung removal appeared in that window.
  Earlier21:28 failures did include Samsung composite removal. These are
  different observations, not proof of one common physical or software cause.
- Native ADB used the same SDK executable and Windows user. Existing host key
  metadata remained unchanged. Public-file format validation found one ASCII
  line, no NULs and524 decoded bytes; no private key was read or changed.
- Android logged an invalid saved-key entry and stale authorization responses
  (auth ID mismatch / deleted transport). This supports consent racing a
  disappearing connection, but does not prove why all prompts recurred or that
  the invalid entry is the active host key. Raw key material is not included.
- User explicitly confirmed Android's always-allow checkbox. A controlled
  `adb reconnect`21:44:23 and same-user native daemon restart21:45:08 both
  returned to authorized device state without another permission prompt.
- Android and Windows clocks differed by approximately6-7seconds at the sampled
  epoch query (Android resolution1second). Do not equate their wall timestamps.
- Selective suspend is enabled in the current power plan; this is not evidence
  it caused a failure. No power settings or drivers were changed.

Android persistence behavior reference:
[Android13 AdbDebuggingManager](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android13-release/services/core/java/com/android/server/adb/AdbDebuggingManager.java).
The normal consent mechanism is retained; no authentication bypass or grant
expiry change was attempted.

## Code correction and regression

The session observer previously invoked ADB even if its daemon was absent, which
could implicitly start a daemon and disturb a read-only measurement. Added
per-command listener preflight: absent daemon fails the sample without invoking
ADB. It does not kill/restart ADB, reset USB or accept authorization. The small
probe/CLI exit race is documented. Three RED tests verified missing behavior;
all80 Windows bridge tests pass after the fix, with independent review.
This correction prevents one diagnostic-side startup path; it is not claimed
as the root-cause repair of all USB failures.

## Actual RC+ / Android acceptance

No recovery watcher, backend restart or automatic replay during measurements.
Native compile/upload21:46:37 succeeded. Route21:47:06-21:47:28 completed with
Android joints(35,-15,25,15,20,-35) and native I/O byte9=61.
Read-only sampling21:46:23-21:49:25 passed181.531seconds on one unchanged backend
connection, Android awake throughout. The sampler process began before its
preflight fix; the second interval uses the corrected observer.

Second native compile/upload21:49:56 succeeded. Route21:50:11-21:50:33 completed
with Android joints(-25,-25,45,-20,35,25) and native byte9=62. Second measurement
FAILED: host read/write failure21:51:29.992, exporter close21:51:29.993, next sample
reported adb-query-failed at115.594seconds. No intervention/recovery ran during
this interval. No further consent appeared before this failure. Both individual
compile/run tasks completed, but sustained USB acceptance is NOT passed.
I/O Monitor intermittently displayed Not Responding while loading and recovered;
transport continuity is not a claim that every GUI operation was instantaneous.

Temporary Windows ETW captures are in ignored `.work`, bounded and stopped by
watchdogs/finally; no persistent event channels were enabled. First trace
21:46:33-21:49:06 contained no level1-3 events, and USBHUB3 contained inventory
events only. No drop occurred inside that trace, so it identifies no failure
cause. Raw traces, USB identifiers and device logs are not committed.

## Second ETW capture: failure localized below ADB

Capture21:49:43-21:52:43 contains UCX Event27 at21:51:29.9932044 on the
Android device's BULK-IN endpoint0x85. USBHUB3 inventory and UCX endpoint
inventory identify that device independently of the virtual Epson adapter.
The completed transfer reports NTSTATUS0xC0000001 and URB status0xC0000011,
`USBD_STATUS_XACT_ERROR` (installed Windows SDK usb.h definition).
The virtual Epson removal follows at21:51:29.99638; it is a consequence,
not the initiating physical-device error. No preceding Android D0/suspend
transition was established. This localizes the failure to a USB transaction;
it does not identify cable, port, firmware or driver as the specific cause.
The temporary capture stopped successfully21:52:43.965. No persistent tracing,
driver replacement or power-policy change was made.

User explicitly revoked Android USB grants and accepted this computer again
with always-allow. Initial host state was offline; one `reconnect offline`
returned device-missing, followed by one native same-user daemon restart
returning authorized device state. Bridge restored21:56:36 without another
permission request. This is recovery after the user-performed trust reset,
not proof that USB transaction failures or repeated prompts are eliminated.

## Post-reset hardware repeat

Native RC+ compile/upload21:57:53 passed. Run21:58:21-21:58:43 moved Android
and completed at joints(35,-15,25,15,20,-35), native I/O byte9=63.
Second native compile/upload21:59:43 passed. Run22:00:06-22:00:27 moved Android
and completed at joints(-25,-25,45,-20,35,25), native I/O byte9=64.
The retained counter advanced across both the previous transport loss and
recompilation. Intermediate and final Android UI dumps were acquired live.

The passive measurement21:57:38-22:00:40 passed181.563seconds with the same
backend connection, authorized device and awake Android on every sample.
No daemon restart, watchdog recovery, app restart or new consent occurred
during these two compile/run cycles. The native I/O Monitor again briefly
showed Not Responding during loading; do not claim that UI latency is fixed.
Only the owned RAUsbLab fixture was used, with no user program changes.

This bounded repeat passes. It does not erase the earlier measured failure
or prove that resetting stored authorization repairs USB transaction errors.
Longer-term stability and grant persistence after a future genuine transport
failure remain unverified; no permanent USB repair is claimed.

## Subsequent recurrence after the passing sample

At22:01:45.432 native ADB reported read-failed and USB write Input/output error.
Exporter closed22:01:45.433, device became offline, and RC+ displayed its
disconnect dialog. Both preceding tasks had already finished; the observer
had completed at22:00:40. No daemon restart or other recovery intervention
was running at the failure. The popup was dismissed and RC+ is disconnected
with no active task. Resetting Android trust did NOT fix the transport failure.
There was no active ETW capture for this recurrence, so do not transfer the
previous URB status to this event as if newly measured. Asked for a controlled
comparison using a known-good data cable; no further revocation is requested.

## Recovery and EOF localization

User rejected attributing the failure to the cable. No such cause is established.
One native daemon recovery returned authorized device without another prompt:
the renewed grant survived this real transport failure. Android remained open
with the final pose and listener active. Its live connection panel showed
6598 received /5989 sent frames and no session error; the retained log ended
with repeated0x21e/0x21f I/O queries followed by ordinary peer disconnection.
There was no recorded read-timeout or asynchronous-queue error. The300000ms
setting is socket read inactivity, not an absolute session lifetime.

Added exporter EOF diagnostics to distinguish backend-android from usbip-client,
frame/header stage, expected/partial byte counts, session duration and age of
last complete read on that side. No contents, identifiers or addresses are
logged. Existing exception, framing, timeout and cancellation behavior remains.
Five focused tests and all85 Windows bridge tests pass. Activated the new
exporter only while RC+ was disconnected/no task; recovered transport22:05:49.
No Android APK or timeout configuration changed.

Native RC+ compilation22:06:51 passed with the instrumented exporter. Execution
22:07:22-22:07:44 completed on Android at(35,-15,25,15,20,-35), native byte9=65.
The passive check22:06:32-22:12:34 passed361.609seconds with the same backend,
authorized/awake Android and no recovery or consent. The I/O Monitor was opened
after the run. No EOF appeared in the new exporter log during this interval.
This refutes a guaranteed five-minute session lifetime in this exercised path;
it does not establish the cause or repair of intermittent USB failures.
The process and diagnostic log remain available for the next real recurrence.
