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
