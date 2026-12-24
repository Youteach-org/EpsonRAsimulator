# Compound conditions and USB evidence — 2026-12-24

## Scope and current status

Bounded SPEL increment implemented, installed and accepted on actual Android via
isolated RC+ USB. Two bridge cleanup defects are fixed. Intermittent native ADB
USB resets remain unresolved. User's program and physical robots were excluded.

## Syntax reference

Installed Epson e_SPEL+Ref75_r6.pdf: PDF75/printed67 And; PDF532/524 Or;
PDF377/369 ElseIf; PDF511/503 Not. PDF378/370 defines Boolean true=-1/false=0,
so bitwise Not applied to a complete comparison is Boolean negation. The subset
does not treat Not(Sw(n)) as logical negation of an arbitrary numeric input.
Local erc70e.chm also documents these statements. Vendor documentation is not
redistributed. Mixed And/Or at the same level requires explicit parentheses;
no unverified vendor precedence is assumed.

## Planned actual task

Transfer the real workcell part source-to-destination and back using proven
joint poses, with combined sensor preconditions and ElseIf alternatives.
Observe part transport, final original location, and branch status bits.
No local Android demonstration is started.

## USB investigation

Previous post-test drop13:14:16–20 is being correlated with Android USB gadget,
Windows ADB and bridge logs. NATIVE backend has completed a55.9MB install but
has also experienced a later dropout; it is not a verified permanent repair.


## Software validation and bridge deployment

The new condition/sample tests first failed against the previous implementation.
After implementation the focused suite passed48 tests with no failures/errors.
It covers live input changes after waits, all Boolean truth-table combinations,
first-true ElseIf selection, nested loops/calls, invalid hidden addresses, malformed
and oversized conditions, prevalidation of unreachable motion and actual two-grasp
part transport/return. All three invalid station combinations stay stationary.
Independent code review found no blocking defects. Full build is recorded below.

USB fixes9af12f2 were pushed and the owned exporter was deliberately restarted at
14:11:34 after RC+ GUI disconnect, with no tasks running. It retained loopback
backend11002 and the same descriptor profile. No ADB/backend/driver/power-policy
change was made. Watcher imported the new exporter at14:11:36. Full Python suite
passed60 tests. See [layer evidence and corrections](2026-12-24-usb-layers-cleanup.md).


## Full build and installation

Full JVM920 discovered/919 passed/1 skipped, zero failures/errors; assembleDebug
successful in67s. Correctly signed APK installed with package-manager Success,
56,074,886 bytes transferred in1.116s. SHA256:
9F7A19E7957238EB9AE0D2940FA30A6016CC41573E7DBC331C6123A348616208.
Visual Lab started at six zero joints; training cell prepared with64=1,65=0,
local demonstration READY/action1. USB server10001 selected; existing ADB11002
forward retained. RC+ GUI USB connection completed and rebuilt the73-line CRLF
round-trip source without errors at14:17:44. Main started14:18:11 at speedfactor50.
Execution outcomes follow after actual verification.


Actual Android intermediate observations: at14:18:41 the source UI reported
carrying part with64=0,65=0. By the time Pause was pressed, the part had been
released at destination (64=0,65=1), before the return pickup. Two paused viewport
captures were pixel-identical23.497s apart. Continue was issued for the return.
Do not describe that pause as retaining an attached part: it occurred after release.


Round-trip GUI completion at14:20:19. Actual Android then showed no attachment,
64=1,65=0. After clean GUI disconnect and fresh owned USB/IP import, the native
Epson reader returned0=0,73=0,74=1,75=0,76=1,77=1,78=0,79=0,80=0.
Both transfer-stage flags and final success are verified on Android, not inferred
from JVM tests. The GUI reconnected after the independent read for further tests.

## Destination-occupied decision and recovery

Outbound ran14:21:59–14:22:48, leaving64=0,65=1. Before the ElseIf test, ADB lost
USB during a screenshot at14:23:06 and again at14:25:47. The first PNG was
truncated despite exit0 and rejected as evidence. No pixel comparison is claimed.
The exporter closed/reimported cleanly and watcher recovered without application
restart. RC+ reconnected and rebuilt14:26:24. Main completed14:26:40. Independent
native reader verified64=0,65=1,0=0,73=0,74=0,75=1,76=0,77=0,78=1,79=0,80=0:
destination-occupied ElseIf selected; neither transfer stage ran.
Private evidence: `.work/compound-elseif-native.txt` and Android UI dumps.

## Stop and controlled reconnect with attachment

After a fresh owned virtual USB session, RC+ rebuilt14:27:41. Inbound started
14:28:06; Stop issued14:28:25 while active. Android reported carrying part, both
station sensors off. Manual panel showed J=(-20.0,-16.1,30.0,0.0,-103.9,0.0)
degrees and gripper22.0mm. GUI disconnected, only the owned loopback USB/IP import
was detached/reattached, then GUI reconnected. Android readings14:28:40 and14:29:10
showed identical displayed angles, aperture and retained attachment. RC+ had no
running tasks. This validates controlled reconnect after Stop without replay;
it does not establish uninterrupted motion across cable loss.
Private evidence: `.work/compound-stopped-joints.xml` and
`.work/compound-reconnected-joints.xml`. Local demo was never started.

## Remaining limits

The bounded condition feature and acceptance checks are complete. Full SPEL
numeric runtime variables and batch I/O Monitor remain outside this increment.
Native ADB still loses USB; Android records gadget reenumeration. Two failures
coincided with bulk screenshots, but earlier larger captures succeeded. Causality
and permanent repair are unproven; see USB layers report. Avoiding concurrent
bulk capture only isolates tests. Next diagnosis needs a controlled cable/host/
device/backend comparison, not speculative power-policy changes.
