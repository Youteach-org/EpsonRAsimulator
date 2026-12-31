# SPEL point labels and SavePoints reference

Date: 2026-12-30. Scope: installed Epson SPEL help plus three bounded, immediate-command probes against the owned `.work/reference-controller`. No physical controller or original user program was used. All three runs passed the `Virtual` controller-type guard and exited successfully. Final elevated verification reported `NO_REFERENCE_PROCESSES` and `NO_11002_LISTENER`; the exclusive reference lease was returned to the parent. Android transport restoration belongs to the parent.

## Authoritative help

Installed files under `.work/spel-help/Content/html`:

- `PLabel_Stmt.htm`: `PLabel pointNumber, newLabel`, with a numeric integer expression and a string expression.
- `cmd_plabel_func.htm`: `PLabel$(point)` returns a string. Address forms are integer value, `Pn`, `P(expr)`, and point label. Bare numeric variables are explicitly forbidden; use `PLabel$(P(varName))`.
- `cmd_pnumber.htm`: `PNumber(pointLabel)` returns the associated point number. The documented input is a bare point label or a string expression containing a label.
- `cmd_SavePoints.htm`: `SavePoints fileName` takes a string expression and saves current-robot point memory in the current project. Paths are forbidden and `ChDisk` does not affect the destination. The page says `.PTS` is appended, but its example also supplies `.PTS` explicitly. It documents invalid-name, disk-space and other-robot-file failures.
- `cmd_LoadPoints.htm`: without `Merge`, loading replaces point memory; with `Merge`, file point numbers add or overwrite the matching memory points.
- `Error_Codes.htm`: 2513 means an undefined point label, 2520 identifies an invalid/overlength point filename with a documented maximum of 32, and 2522 identifies invalid filename characters.
- `Error_Codes_7000_to_7999.htm`: 7021 duplicate label, 7030 label too long, 7040 invalid first label character, 7041 invalid other label character.

## PLabel statement and partial allocation

Measured behavior:

| Case | Result |
| --- | --- |
| `PLabel 1,"AlphaLabel"` on an existing point | Changes only the label; preserves all six raw coordinates, local index, arm/elbow/wrist and J4/J6 flags. |
| `PLabel 1+0,"SavedLabel"` | Accepted numeric expression. |
| `PLabel 1.9,"FractionLabel"`, `PLabel -0.9,"ZeroLabel"` | Truncate toward zero to points 1 and 0. |
| `PLabel P1,"BadForm"` | Parse error 3207. |
| Index -1 or 1000 | Runtime error 7006. |
| Existing label assigned to another point, including different casing | Error 7021; an existing destination's old label remains unchanged. |
| Exact same label assigned again to its own point | Succeeds. |
| Same point renamed only by casing, e.g. `SelfLabel` to `selflabel` | Error 7021, original spelling retained. |
| Empty label | Clears the label; repeated clearing succeeds. The old name then fails lookup with 2513. |
| Leading digit or underscore | Error 7040. |
| Interior space, `$`, or period | Error 7041. |
| Interior digit and underscore | Accepted, e.g. `A0_` and `label_with_underscore`. |
| `Move` or `P55` as the string label | Accepted, despite resembling language syntax. |
| 32-character label | Accepted. |
| 33-character label | Error 7030; old label preserved. |

Assigning a label to an absent point allocates a **partial point**, with `PDef` returning -1. It does not define a zero pose: native display shows undefined coordinates and configuration flags. Assigning an empty label to an absent slot also allocates it.

Allocation happens before label validation: on fresh slots, an invalid label (7041) or duplicate label (7021) leaves an allocated, empty-label partial point and `PDef=-1`. This failure effect differs from failing validation on an already-existing point, whose previous label is preserved.

Saving these partial points produced these sanitized data fields:

```text
nUndefined=262143
rX=rY=rZ=rU=rV=rW=rR=rS=rT=0.000000
nLocal=0
```

The file omits arm/elbow/wrist/winding fields for these partial records. The numeric zeros are backing values under the undefined mask, not defined coordinates. The same representation was observed for successful label-only allocation, empty-label allocation, and allocation left by failed validation. Save/reload preserves the partial records.

On a label-only point, `CX(P1)` fails with 2532. `CX(P1)=123` succeeds and defines only X: subsequent CX returns 123 while CY still fails with 2532. `PDel` removes both the partial point and its label: afterward `PDef=0`, `PLabel$` fails with 7007, and name lookup fails with 2513.

## Label functions

`PLabel$(1)`, `PLabel$(P1)`, `PLabel$(P(1))`, and `PLabel$(AlphaLabel)` returned the stored spelling. A defined, empty-label point returns the empty string. An absent point fails with 7007.

Address grammar matches the earlier `PDef` observations: `PLabel$(1e0)` is accepted, but `PLabel$(1.0)` fails with 3205, `PLabel$(1+0)` with 3203, `PLabel$(P1/5)` with 3203, and `PLabel$(Here)` with 3205. `PLabel$(P(1.9))` and `PLabel$(P(-0.9))` truncate their numeric expressions. Out-of-range `P(1000)` fails with 7006.

`PNumber("CaseLabel")`, `PNumber("caselabel")`, and `PNumber("Case"+"Label")` all returned the same point number. Missing names, empty strings, and the string `"P1"` when no such label exists fail with 2513. Numeric and point-reference arguments (`1`, `P1`, `Here`) fail parsing with 3205.

**Documented/native discrepancy:** the help explicitly permits `PNumber(CaseLabel)`, but the immediate-command native parser rejected this bare-label form with 3205, even after runtime creation of that label. Standalone cases were repeated. Compiled-program behavior was not tested; do not infer that the documented program form is invalid. The string form is confirmed and is the appropriate hardware-fixture form.

## SavePoints filenames and persistence

`SavePoints "RefLabelSaveA"` created `RefLabelSaveA.pts`. Explicit `.pts` and `.PTS` are accepted. A later save to that same filename overwrote its old contents without prompting; reloading returned the new coordinates and label. Original six coordinates, local metadata (including an undefined local index), configuration and winding flags survive a save/clear/load round trip. Empty point memory can also be saved and reloaded.

Native normalization uses the text before the **first period** as the stem:

| Input | Created file |
| --- | --- |
| `RefLabelSaveBad.txt` | `RefLabelSaveBad.pts` |
| `RefLabelMulti.ext.pts` | `RefLabelMulti.pts` |
| `RefLabel.Dot.Part` | `RefLabel.pts` |
| `RefLabelTrailing.` | `RefLabelTrailing.pts` |

`LoadPoints "RefLabelSaveBad.txt"` successfully read the normalized `.pts` file too. Save and load both accept string concatenation and an omitted extension.

Filename stems of 28, 29, 31 and 32 characters were accepted; 33 was rejected with 2520. Hyphen, underscore and plus were accepted inside the stem. Spaces, including leading/trailing spaces, forward/backward slashes and colon were rejected with 2522. Empty or leading-period stems failed with 2520. `../...` also failed with 2520. Rejected saves left current point memory unchanged. Arbitrary suffix characters, Unicode names, disk exhaustion and other-robot files were not exhaustively tested.

## Recommended regression coverage

1. Define/rename/clear label; raw coordinate and metadata preservation; exact same label success versus case-only rename failure; duplicate old-label preservation.
2. Undefined-slot allocation, including empty label and allocation surviving invalid/duplicate label failure. Coordinate reads must honor the undefined mask; a scalar coordinate write defines only that component.
3. PLabel$ address grammar, fractional dynamic indices, deleted and empty labels. Case-insensitive PNumber string lookup and runtime concatenation; document the bare-label immediate-console discrepancy.
4. Save/clear/reload with label and metadata, overwrite, empty files and partial points. Load without Merge must replace memory, not retain deleted slots.
5. First-period filename normalization, case-insensitive overwrite, stem length 32/33, accepted punctuation, rejected paths/spaces and unchanged memory on failure.
6. Runtime string/numeric operand evaluation order, immutable queued snapshots and per-task point-table state; a persistence callback must receive the instruction-time table.

## Reproducibility

Ignored local artifacts: `.work/point-label-save-reference.cs`, `.exe`, `.work/point-label-save-run.ps1`, and command/result files suffixed `-1`, `-2`, `-3`. Saved probe files are distinctive `RefLabel*` or `Refxxx*` files under the owned virtual controller's `Mounted Volume/Project` directory. No vendor binary, raw controller header, original user point file, or original program is included in this report. Production code and build outputs were not modified by this research task.
