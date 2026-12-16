# Integration verification ledger

## 2026-12-16

- Python analyzer: five unit tests passed (out-of-order/retransmission/overlap, conflict/gap rejection, minimum body, truncated/oversize length, pose prefix).
- Original capture independently reconstructed in Python: 5665 client / 5731 server frames, exact byte roundtrip.
- Imported Kotlin codec: focused Gradle test run passed (`epson-codec.log`, 1m58s). Added fragmentation, minimum-body preservation, unsigned lengths, all truncated prefixes and pose-tail preservation tests.
- TCP server red gate: focused test compile failed with missing EpsonTcpServer before implementation (`epson-server-red.log`).
- TCP server green gate: PASS, 4 real-socket/lifecycle/bound tests; focused run also passed 5 codec tests and 4 existing catalog tests (`epson-server-green.log`, 1m48s).
- Original Kotlin full-capture harness: PASS with EPSON_CAPTURE_DIR, 1 test, zero skipped/failures/errors. Original 7-byte fragmented reads reconstructed all 5665/5731 frames byte-for-byte and verified 15 static poses. Gradle successful in 48s; see epson-original-capture.log and imported-capture.xml.
- Isolated Windows vendor COM -> local diagnostic listener: TCP accepted and initial frames observed after experimental greeting. COMPLETE NEGOTIATION FAILED / NOT IMPLEMENTED. Neither probe ran a robot program.
- Android UI, SharedRuntime wire queries, movement, APK and device acceptance: NOT IMPLEMENTED / NOT RUN in this checkpoint.

## User acceptance gates

1 listener starts: JVM verified; Android pending.
2 frames processed: codec and real JVM socket verified; Android pending.
3 RC+ compatible connection: pending.
4 coherent configuration: pending.
5 RC+ displays RA pose: pending.
6 dynamic reported pose: pending.
7 visible commanded trajectory: pending.
8 points/tools over protocol: pending.
9 SPEL sequence execution over protocol: pending.
10 USB transport end-to-end: pending.
11 new APK with integration: pending.
12 GitHub backup: verify commit/remote before claiming.
