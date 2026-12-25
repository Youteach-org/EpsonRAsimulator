# Runtime completion evidence

Active scope: [complete runtime workstream](../plans/2026-12-24-spel-complete-runtime.md).
A milestone does not imply full SPEL/controller equivalence.

## USB import churn mitigation

Previously ADB presence/forwarding alone could cause import attempts with no
Android listener. The watcher now reads `adb shell ss -ltn` passively and requires
LISTEN port10001 before import. Failure delays3/6/12/24/30 seconds reset after
transport-ready. No protocol probes, ownership removal or wireless fallback.

Five tests reproduced old behavior; root's Windows suite passed72 tests.
Actual Android listed `[::ffff:127.0.0.1]:10001`; updated recovery returned
transport-ready at18:55:20. Android also emitted a netlink permission warning,
but exited0 and returned the LISTEN row. This verifies listener inventory,
not responsiveness or RC+ negotiation.

ADB had gone offline. Reconnect-offline did not restore it; starting the native
daemon outside restricted execution restored device status. No driver/backend
change occurred. The underlying intermittent ADB failure remains unresolved.

## Native batch I/O

Existing evidence identifies request0x214 for SpelGetIoIN/OUT, not its response
layout. Tests deliberately reject it. Source Out is not native batch compatibility.
