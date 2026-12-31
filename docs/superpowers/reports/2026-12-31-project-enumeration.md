# RC+ project enumeration interoperability

Date: 2026-12-31. Scope: the owned simulator and isolated native Virtual reference.
No physical controller, Android interaction, global RC+ configuration change, or
original program modification was used for these checks.

## Reconnection failure and protocol dependency

RC+ recorded `ArgumentOutOfRangeException` in
`CProjectSync.GetProjectSync`, reached from `CController.UpdateProjectStatus`
during connection, and again from the build/run path. Read-only inspection of
the installed managed client identified this sequence:

1. `ReadControllerFileInfo` clears the controller file lists and calls
   `SpelEnumFiles` for `\Mounted Volume\Project\`, filter `*.*`.
2. If enumeration fails or returns a null array, that method returns before
   populating the object-file list.
3. `GetProjectSync` subsequently reads the last object-list element using
   `Count - 1`, without checking for an empty list.

The simulator previously did not implement that enumeration request. Returning
the real project identity made this synchronization path reachable. The change
adds the missing file inventory; it does not hide or disable project identity.

## Observed native contract

An exclusive, guarded reference run used only the owned
`.work/reference-controller` Virtual installation. The installed COM client's
`SpelEnumFiles` emitted request `0x236`, parameter `1`, with a NUL-terminated
folder followed by a NUL-terminated filter. Response `0x237` carries the number
of names in its parameter and consecutive NUL-terminated simple filenames in
its payload. Zero results use count zero and declared payload length zero.

The reference returned 56 names for `*.*`, 43 for `*.pts`, and an empty array
for a deliberately unmatched filter, all with result code zero. The temporary
reference processes were stopped and ports 11002/11003 released before USB
work resumed. Raw reference captures remain private under `.work`.

## Implementation and regression checks

`EpsonFileTransferProtocol` now enumerates only committed files in its current
project store, including files created by `SavePoints`. The query accepts the
project folder only, validates the bounded ASCII filter and wire shape, and
supports the observed `*` wildcard. It never resolves a controller path on the
host filesystem. Invalid enumeration queries do not discard an active upload.

Three added regressions cover native response layout and reconnect, exclusion
of staged uploads, point-file filtering, empty results, runtime saves, project
switches, malformed or escaping queries, and a closed session. Before the
implementation, the focused class ran nine tests with the three new tests
failing because enumeration returned no response. After the change, all nine
passed with zero failures/errors. `git diff --check` passed.

## Native API acceptance against the implementation

The existing `EpsonPointDownloadFixture` ran the compiled production protocol
on loopback 11001. A relay on 11003 connected the installed COM client after
checking the owned simulator model, serial, Virtual type, and fixture project
identity. Port 11002 was not used. The native client verified exact arrays:

| Filter | Result | Count | Array |
| --- | ---: | ---: | --- |
| `*.*` | 0 | 5 | Exact expected fixture names |
| `*.PTS` | 0 | 2 | Exact current and runtime-saved point filenames |
| `__missing_enum__.*` | 0 | 0 | Empty, non-null array |

The same fixture then completed its three native file exports byte-for-byte
(98,367; 98,367; and 93,633 bytes), confirming the enumeration requests left
the transfer session usable. The native process exited zero, the fixture
reported success, and the relay recorded no errors. Both 11001 and 11003 were
verified free afterward. No additional Gradle run was used for this API check.

Sanitized machine-readable results:
[project-enumeration.json](evidence/2026-12-31/project-enumeration.json).
Local diagnostic logs: `.work/enum-red.log`, `.work/enum-green.log`, and
`.work/point-download-enumapi1-capture-fixture.txt`.

This verifies the file-enumeration API and the missing synchronization
dependency. Actual RC+ GUI reconnection remains a separate acceptance check.
This finding does not establish the cause of the earlier offline point-editor
unresponsiveness.
