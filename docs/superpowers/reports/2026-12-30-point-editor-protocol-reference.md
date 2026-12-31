# Native point editor and file download reference

Evidence comes from the installed COM client and an owned, isolated Virtual
controller on loopback. A transparent proxy recorded actual messages. The probe
checked controller type `Virtual`; it did not operate Android, USB, a physical
controller or an original user program.

## Verified calls

| Native call | Request | Observed response |
|---|---|---|
| `SpelGetProjectName` | `0x161`, parameter/length 0, zero minimum DWORD | `0x162`, parameter 0, ASCII project name NUL followed by GUID NUL. The owned GUID has 36 characters. |
| `SpelGetPoseData(robot, point)` | `0x26a`, parameter = robot, declared length 0; minimum DWORD = signed point index | `0x26b`, parameter 0, nine comma-separated coordinates with six decimals and final NUL, in XYZUVWRST order. |
| `SpelGetCurrPntFile(robot)` | `0x271`, parameter = robot, declared length 0, zero minimum DWORD | `0x272`, parameter 0, filename NUL. Robot 1 returned `robot1.pts`; unused robot 2 returned an empty string. |
| `SpelPntFileEditing(filenames)` | `0x304`, parameter and declared length = payload byte length; ASCII filenames separated and terminated by NUL | `0x65`, parameter 0, zero minimum DWORD. An empty list uses parameter/length 0. |

`GetPoseData` returns raw backing zeros for undefined coordinates of an allocated
partial point. It does not return its definition mask or configuration flags.
An absent point returned 7007; indices -1 and 1000 returned 7006; querying robot
2 returned 7024. Errors used `0x66` with the rejected opcode in the minimum DWORD.
Saving a new filename did not change the current default `robot1.pts` filename.

## Verified controller-to-client transfer

1. `0x97`, parameter 2, contains the PC destination pathname and final NUL;
   reply `0x98`. This client-owned path is opaque context and must never be
   resolved on the simulator filesystem.
2. `0x18`, parameter 0, contains the controller source path and final NUL;
   reply `0x19`, parameter 0, contains 300 metadata bytes. File size is the
   little-endian DWORD at offset 4. Meaningful attributes/checksum/FILETIME fields
   are in the first 40 bytes; native uninitialized bytes are not a template.
3. `0x1a` requests a chunk with `(sequence << 16) | size`, declared length 0 and
   zero minimum DWORD. Reply `0x1b` echoes that parameter and carries the bytes.
4. `0x1c`, parameter 1, zero length/minimum DWORD ends a successful transfer.
   Its observed acknowledgement is `0x65` with a zero minimum DWORD.
5. `0x97`, parameter 5, releases state; reply `0x98`.

A 70,001-byte owned fixture downloaded exactly: 65,519 bytes at sequence 1 then
4,482 at sequence 2. This observed download maximum differs from the established
65,520-byte upload maximum. A missing source returned 1103 for `0x18`, followed
by normal release. Native point files of 654 and 891 bytes also downloaded.

The installed native COM client rejected otherwise complete JVM transfers with
error 1553 when the metadata checksum at offset 8 was zero. This ordinary
transfer checksum is the XOR of little-endian 16-bit words over the complete
file, with an odd final byte treated as the low byte of a zero-padded word.
It matched the three independently captured native metadata values. A bounded
proxy changing only that metadata word made native COM download the JVM fixture's
two 98,367-byte point files and 93,633-byte program byte-for-byte. Their original
ordinary text envelopes retained `CS:00000`. This validates the transfer field
separately from the text-envelope field.

The native import attempt returned 1027 in this reference session, so the large
fixture was created directly in the owned reference directory. It was never
uploaded to Android, opened as a program or executed.

## Installed editor and ordinary file envelope

Read-only managed call inspection shows that a project point editor opens its
local project file. Saving writes that file and marks it for transfer.
`CPointFile.Save` calls `CProjectSync.UpdatePointFile` only when the controller is
connected and its project name and GUID match the PC project. The update uses
the existing import path. Filename matching alone does not satisfy this gate.

`SpelPntFileEditing` reports locally open, changed files; it does not upload point
records. `ExportProjectFile` prefixes the controller directory
`\\Mounted Volume\\Project\\` and calls `SpelExportFile`.

The ordinary editor loader uses `WBCommon70.dll` `WBEVOpenFile`; its writer uses
`WBEVFlush`. A fresh native copy opened successfully and returned point count 3.
A fresh body-only copy failed. Independent ordinary-envelope construction then
passed the same loader with all three points:

- Header is 96 ASCII bytes including CRLF.
- Magic is `ENVT0100`; `LM` uses `yyyy/MM/dd HH:mm:ss:SSS`.
- `DS` is the complete file byte count, padded to ten decimal digits.
- `CS:00000` was accepted. An unsigned byte-sum value was accepted too; no
  checksum algorithm or encrypted format was inferred from this result.
- `MA:02-00-00-00-00-01` identifies the simulator; no machine identity was copied.
- `EI:` is followed by eleven spaces and CRLF, then the unchanged ASCII body.

The public ordinary loader also accepted the native copy with only CS replaced
by zero, and separately with MA replaced by zero. Encrypted-file APIs were not
invoked or analyzed. Native `LoadPoints` acceptance and native COM download from
Android remain separate checks; the transfer metadata checksum is a different
field from the ordinary text-envelope CS field.

Raw traces, native envelopes, identifiers and binaries remain ignored under
`.work/editor-sync*`, `.work/rc-*-il.txt` and `.work/plain-point-*`. This report
contains reference facts, not an Android/editor acceptance claim.

## Storage and project-change boundaries

The implementation keys GUID-bearing project snapshots by normalized project
filename plus GUID. Legacy snapshots keyed only by filename remain on disk but
are not automatically adopted by a GUID-bearing project. This avoids assigning
old saved points to a different project with the same filename; legacy saved
files may require an explicit later migration.

A change to an established project identity clears previous uploaded source,
point files and metadata, then restores only that identity's durable point files.
Upload the new project identity before its source and point files, or rebuild
after the identity change. An initial project claim retains preceding uploads,
and rebuilding an unchanged identity retains the ordinary existing upload order.
A pending download rejects an identity change, including a GUID change under an
unchanged filename; replacing a file inside the same identity leaves its captured
download snapshot intact.

Point uploads from the matching open editor project persist before publication.
Uploads while the project is closed remain staging data and do not replace the
previous project's durable point snapshot. A failed durable save preserves the
previous bytes, metadata and controller cache. Runtime saves use an original
ordinary envelope with the simulator's identity, not a copied native header.

Native SavePoints also emitted event `0x2fa`, parameter 1, with filename NUL.
The implementation now emits that notification for an owned successful save.
Save metadata uses the ordinary envelope's UTC modification timestamp at native
FILETIME offsets 16, 24 and 32, preserving it after store recreation. Native GUI
refresh remains a separate observed acceptance flow; protocol unit tests alone
are not that acceptance.

## Windows COM acceptance, 2026-12-31

The production JVM handlers subsequently passed the installed native COM client
directly, with no proxy or response rewriting. Project identity, current filename
and the live point query succeeded. Native `SpelExportFile` returned success for
`robot1.pts` (98,367 bytes), runtime-generated `native_runtime.pts` (98,367 bytes)
and `native+large.prg` (93,633 bytes). Every downloaded file matched its captured
expected bytes exactly. The server reported 292,339 transmitted bytes.

The handler computes the ordinary transfer checksum over each immutable download
snapshot. Uploaded file metadata remains unchanged for the existing metadata query;
zero stored checksum values in this fixture do not become zero download checksums.
The ordinary text-envelope CS field remains zero and is independent of this
required transfer checksum. Evidence is ignored under
`.work/point-download-nativefixed1-*`.

Full JVM and APK verification in `.work/partial-editor-full2.log` succeeded:
1,281 tests discovered, zero failures/errors, one skipped; debug APK assembled.
Exact UTC envelope and restored FILETIME tests pass. Date handling uses strict
`SimpleDateFormat` and proleptic `GregorianCalendar`, compatible with the declared
Android API 24 minimum; it does not depend on API 26 `java.time` availability.

This establishes Windows native-client interoperability. Actual Android USB,
the native editor GUI workflow, and refresh after an Android runtime save remain
separate hardware acceptance gates.
