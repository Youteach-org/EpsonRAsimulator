# Numeric input snapshots — acceptance record

## Scope

This increment adds numeric Sw(bit) and In(byteport) reads to the bounded SPEL
runtime, allowing assignments and numeric comparisons over live simulated I/O.
It does not implement Out, native I/O Monitor batch operations or physical I/O.
Only isolated RAUsbLab may be used for Windows acceptance; the user's project
is not modified. USB remains selected and normal fast ADB installs the APK.

## Reference and acceptance task

Installed Epson SPEL reference and cmd_sw.htm/cmd_in.htm specify Sw as0/1 and
In as an eight-bit port value0..255, with port0 mapped to bits0..7. The existing
simulator range permits bits0..4095 and byte ports0..511; these are simulator
bounds, not claims about a physical controller's installed channels.

UsbInputSnapshot captures In(8) and a weighted Sw(64)/Sw(65) value before an
outbound transfer. It verifies the old stored value remains1 while a fresh read
becomes2, then verifies return to1. Success flags74/76/77 distinguish completion;
75 reports a failed precondition or check. An empty-cell rerun must not retain
the earlier success. Fixed motion targets and the gripper helpers are unchanged.

## Current validation

The initial four focused tests failed on the preceding implementation. After
implementation,67 focused tests passed, including eight new numeric-input tests
and two full-cell snapshot integration tests. Independent review found no
blocking defects. Full JVM regression discovered946 tests:945 passed,1 skipped,
0 failures/errors. APK assembly succeeded in1m31s. Android hardware acceptance
is complete for this bounded increment; results are below.

At18:36 the existing session reported a communication disconnect and ADB offline.
The watcher was paused, reconnect-offline did not restore detection, and one
native-backend ADB daemon restart recovered the device. Android displayed its
USB-debugging permission, which was accepted under the user's existing
authorization. No driver or global backend change was made. This is bounded
recovery evidence, not proof of the initiating cause or a permanent USB repair.

## Installation and initial GUI compilation

Normal fast ADB push copied56,274,283 bytes in1.359s total (1.048s copy,
51.2MB/s). Remote SHA256 matched
`7b3e50f63106f05379e12025deb1adbd3a44fda2376c05f2f0834870f8ecd6a4`;
separate package installation returned Success. No slow transfer was used.
The server was started manually in USB mode after installation. RC+ GUI rebuilt
RAUsbLab successfully at18:42:02 and main was started on Android.
The laboratory Main.prg matches UsbInputSnapshot SHA256
`c5482984e2c28929cf7df9b498e923bfbbb11f4dcc21d9bf39e0dd1d84bfb04a`.
Private transfer record: `.work/input-fast-install.json`.

## Android execution and fresh empty-cell alternative

RC+ GUI started main at18:42:40 and reported all tasks stopped at18:43:29.
Android returned to source occupied/destination empty, with no attached part.
Independent native reads verified the simulator identity (C4-A601S/RA-SIM-0001)
and outputs74/76/77=1, outputs0/73/75=0. These success branches require the
stored In(8) value to remain1 while a later reading is2 and numeric Sw(65)=1,
followed by a final In(8)=1 on return. The local demo remained READY/action1;
it did not execute its own program.

After a deliberate GUI disconnect and renewed local USB/IP session (no app
restart), RC+ rebuilt successfully at18:44:38. With the demo cell removed,
main started and finished at18:45:09. Joint readouts before and after matched
(20,-10,30,0,-110,0). Native input64/65 and output0/73/74/76/77 were all0;
output75 was1. Thus the fresh run followed the missing-part branch and did not
inherit success from earlier stored readings.

Final resting state is restored: prepared cell at source, no attachment, RC+
USB connected with no running tasks, ADB online. The native-policy recovery
watcher was restarted and reported transport-ready at18:45:56. The test does
not establish permanent USB stability or full SPEL compatibility.

Private evidence includes `.work/input-snapshot-success-probe.txt`,
`input-snapshot-empty-probe.txt`, `input-empty-before.xml`,
`input-empty-after.xml`, `input-restored.xml` and `input-values-watch.log`.
The code milestone is e9e7624. Next separate work: atomic byte output commands
and native I/O Monitor batch compatibility, retaining gripper ownership checks.
