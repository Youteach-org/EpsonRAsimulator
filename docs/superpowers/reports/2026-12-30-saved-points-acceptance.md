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
pm install returned Success. Runtime hardware acceptance is still pending.
