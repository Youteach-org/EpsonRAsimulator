# Original capture configuration validation — 2026-12-19/20

Source: user-provided original PCAPNG (SHA-256 4a65f9fde385cac57a283beddac314440c68e2dbaaddc9523739717e893627be). Reassembled in ChatGPT Linux using a local PCAPNG loopback IPv4/TCP parser; both stream hashes and byte/frame counts agree with the committed catalog. No gaps or conflicting overlaps.

- Controller to client: 16,214,344 bytes, 5,731 frames.
- Client to controller: 114,485 bytes, 5,665 frames.
- Seven diagnostic unit tests passed (five original and two regressions).
- Body-aware diagnostic: 13 candidate exchanges, 64 unresolved entries, 55 initial server frames (including greeting, excluding acknowledgement). Unresolved entries are not a count of failed controller operations.
- Initial frames: 26 x 0x02F8, 15 x 0x0301, 9 x 0x02EE, one each 0x000F, 0x0010, 0x030B, 0x06E9, 0x0308.
- 0x0065 generic acknowledgement identifies 0x00A8 in the four-byte minimum body on four exchanges. Other acknowledgements can refer to other opcodes or have a zero body; do not correlate solely by channel/time.
- 0x00A8 has multiple profiles; 39 of 43 occurrences have parameter 2 and are not the initial bootstrap.
- 0x0071 observed selector 1 firmware version and selector 2 minimum-GUI-version responses; selector 3 still not established. 0x0074 and 0x0079 declared one-byte NUL strings in this virtual capture; do not assume trailing padding is meaningful. 0x01F5 is 32 bytes, 0x00FC declares zero bytes with parameter 1. Field semantics and client acceptance need independent verification.
- Initial 0x02F8 bodies contain NUL-terminated comma-delimited configuration records, including ARCH, HOMESET, HORDR, MCORDR, WEIGHT, RANGE, _RANGEANGLE, TLSET, ARM_NO, TOOL_NO, INERTIA, VRT_NO, VRT_CPMotion, FLANGEOFFSET, GRAVITYDIRECTION, F_CALPOS, MP_NO, LOCAL, HOFS. Names are observed, precise semantics are not all established.

Next: map the records to simulator-owned configuration and independently validate format/semantics with isolated Epson COM on Windows. Do not replay captured configuration, invent compatibility, or implement success for unknown operations. Production protocol unchanged. No raw payload or user capture committed.
