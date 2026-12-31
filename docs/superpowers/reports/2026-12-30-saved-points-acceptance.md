# Saved points and labels acceptance

Scope: `SavePoints`, `PLabel`, `PLabel$`, `PNumber`, bounded local scalar
strings and string comparisons. Native reference measurements are in
`2026-12-30-point-label-save-reference.md`.

Implementation: immutable point memory; project-scoped private point-file
snapshots; synchronous save barrier; bounded load/save names; label-only point
allocation; metadata retention; ordered text/numeric evaluation. Storage errors
abort before subsequent task outputs or motions. Saves are tied to the exact
owned program and project captured at start. Loaded source/point tables retain
their existing open-project snapshot semantics; successful saves update that
controller's table cache for the next entry-point start.

The new task `UsbSavedLabelRoute.prg` stores Home/West/East/Upper station points,
clears point memory, reloads them and visits the stations using label lookups.
Its separate `restore` entry point repeats the route solely from the saved file.
Expected completion bytes 9/10/11: main=60/4/103, restore=61/4/103. Final joints:
(25,-25,40,40,-30,-25). Original user projects are outside this test.

Review corrections: combined restored/uploaded file budgets are checked before
publication; saves validate program identity and project; Save/Load normalize
extensions consistently; winding setters reject label-only points before
mutation. Legacy static LoadPoints prevalidation and frozen open-project imports
remain covered by their existing regression tests.

Explicit scope limits: local scalar strings only (no string arrays, parameters,
global/preserved strings or general string-library functions); no ExportPoints
or RC+ point editor synchronization. Serialized point files use the native v2
body without inventing a machine-specific ENVT header. Imported descriptions
are not represented and save as empty. Label-only and fully defined records are
supported; defining individual coordinates/flags of a partial point remains
unsupported and fails before mutation. Define its full pose with P first.
Existing simulator coordinate/configuration limits remain. Bare-label PNumber
is accepted per the help; immediate native console rejects that form, so the
hardware task uses the verified string form.

Full :app:testDebugUnitTest :app:assembleDebug passed in 1m27s: 1229 discovered,
1228 passed,1 skipped,0 failures/errors. Focal source/helper tests passed;
review regressions reproduced and corrected. APK SHA256:
C380A1FD4938FA4A4571ECB7AF5ED3BEACB0060BA0929587E2B0D82A7E3A7A69.
Fast USB push:56,213,193 bytes in0.948s (56.6MB/s); device hash matched;
pm install returned Success. Implementation commit: d2eeae4.

## Actual RC+ to Android acceptance

On 2026-12-30 (UTC-6), the actual RC+ 7.5.3 GUI selected USB and the owned
RAUsbLab project. Only its Main.prg was replaced with UsbSavedLabelRoute.prg;
the user's original projects were not changed. The owned ASCII/CRLF fixture
SHA256 was52B97A18DD14741DACA1F1442F061541DEEAB0A866BA9E9DB80861551765A69A.

Rebuild completed23:24:56 with no errors. Main ran23:25:34-23:25:53.
Android joint labels changed through the West/East/Upper stations and returned
to(25,-25,40,40,-30,-25). Actual RC+ I/O Monitor showed bytes9/10/11=60/4/103.
This exercised computed SavePoints/LoadPoints filenames, PLabel assignment,
PLabel$ reads and PNumber lookups, including nested lookup expressions.

Disconnected RC+ intentionally, force-stopped and reopened only the Android
app, opened Visual Lab and started its USB server. No data wipe, tablet reboot,
reinstall or repeat of main occurred. The private saved snapshot still existed.
USB recovered23:28:09; GUI Rebuild completed23:28:32 without errors.
Selected restore explicitly and ran23:29:08-23:29:23. This entry point contains
LoadPoints but no SavePoints. The project upload does not contain saved_labels.pts.
Android again moved through the stations and returned to the same final joints.
Actual native I/O Monitor confirmed bytes9/10/11=61/4/103 after completion.

Representative live Android samples (J1..J6, degrees; timestamp is sample start):

| Route | Time | Joints |
| --- | --- | --- |
| main | 23:25:41 | -9.9, -26.7, 43.7, 0.0, -40.1, -16.1 |
| main | 23:25:45 | 21.2, -29.4, 48.6, 92.1, -32.1, 43.3 |
| main | 23:25:48 | 0.5, -39.0, 57.5, 86.3, -24.2, 75.5 |
| main | 23:25:52 | 25, -25, 40, 40, -30, -25 |
| restore | 23:29:11 | -16.6, -27.5, 44.6, -9.3, -39.4, -4.2 |
| restore | 23:29:15 | 19.8, -30.1, 47.1, 92.8, -31.7, 47.2 |
| restore | 23:29:19 | 0.5, -39.0, 57.5, 85.4, -24.3, 75.1 |
| restore | 23:29:22 | 25, -25, 40, 40, -30, -25 |

The1386-byte app-private snapshot SHA256 before/after restore was identical:
7d0691ec86145a6003cf02d150acbda769fe4a3da9f27f7d721046cc10e81d43.
Android rotation settings remained accelerometer_rotation=0,user_rotation=1.
The safe launcher was used; no adb monkey or orientation override was issued.
No new exporter EOF occurred during either build/run. EOF events around the
intentional stop/restart are expected and are not evidence of an unplanned drop.
These short functional runs do not establish indefinite USB reliability.

End state: no running task, Android USB server active, RC+ USB selected with the
result monitor open. No wireless fallback, physical robot or user program was
used. Raw device UI dumps and local exporter logs remain ignored in .work.
