# Preserved inventory acceptance

## Scope

Global Preserve Integer/Real, numeric local arrays, Redim with/without Preserve,
and UBound are the current implementation scope. Positive and negative hardware
acceptance passed; the positive fixture has been restored and uploaded.
Only the owned RAUsbLab project may be replaced with these fixtures. The user's
robotics project and any physical controller remain outside this test.

## Verified software and installation

Full regression: 200 suites, 1080 tests, 1079 passed, one skipped, zero failures
or errors. Host tests cover repeated Run, ordinary-global reset, fresh function
locals, resized preserved history, repository/runtime recreation and allocation
rejection before movement. Persistence failure/corruption paths are also tested.
APK assembled and installed on Android via normal fast ADB push: 56,195,100 bytes,
1.281s overall, matching digest, pm install Success. Installation is not execution
acceptance. Native compilation reached linking but USB loss prevented upload;
the later successful hardware results are recorded below.

## Hardware evidence and remaining sequence

Hardware checkpoint: native RC+ compiled and uploaded successfully21:21:42.
Run1 started21:22:05 and completed21:22:26. Android joint UI was observed in
motion and ended at (35,-15,25,15,20,-35). Native RC+ I/O Monitor read byte9=61.
Run2 started21:23:14 and completed21:23:35 without recompilation; Android ended at
(-25,-25,45,-20,35,25), with native byte9=62. The reversed route and counter verify
retained globals/history while ordinary globals and helper locals reset.

With no task running, RC+ was disconnected and the Android process force-stopped
and relaunched (no data clearing). Visual Lab/server was reopened, USB reconnected
and identical source compiled/uploaded successfully21:26:02. Run3 executed
21:26:27-21:26:48; Android ended at (35,-15,25,15,20,-35), native byte9=63.
This verifies durable preserved count, resized history and values across process
restart and identical-project upload. I/O Monitor briefly showed Not Responding
while loading, then recovered and displayed63 without intervention.

Negative fixture initially failed native parsing because a direct copy retained
LF-only lines; normalize fixture text to ASCII/CRLF for the Windows RC+ compiler.
After normalization, compile/upload succeeded21:28:17. USB read failure21:28:21
occurred BEFORE starting this negative test; it is not counted as passed.

After USB recovery, negative recompilation/upload succeeded21:34:42 and main
started21:34:58. Native I/O Monitor read byte9=2; Android joint UI before/after
was identical (35,-15,25,15,20,-35), with no active task. The following GO and
success99 were not reached. This completes actual Android allocation-guard
acceptance. I/O Monitor briefly showed Not Responding, then recovered normally.

Restored UsbPersistentInventory in owned RAUsbLab using ASCII/CRLF; native
compile/upload succeeded21:35:41. No additional route started. Project-source
change intentionally resets preserved counters on the next Run. Final state:
RC+ USB connected, no task, Android server active, positive source ready.

USB recovery was necessary: Windows denied unelevated interface restart; a
scoped RunAs request and native daemon restart were followed by normal Android
user authorization. First recovered session dropped21:33:48; second recovery
21:34:11 survived acceptance/restoration. This is recovery evidence, not proof
of permanent USB stability or a fix for repeated authorization prompts.
ADB startup guard ba72440 is pushed with77 Python tests passing; repeated USB
authorization and transport drops remain separate unresolved issues.

1. Install the validated APK by fast ADB transfer; compare local/remote digest.
2. Compile/upload UsbPersistentInventory.prg from RC+ with USB selected.
3. Run once: grow preserved history and execute three distinct six-axis poses.
   Native output byte9 must be 61. Local helper arrays must reset per invocation.
4. Run again without replacing the project: retained counter changes traversal
   direction and output byte9 must be 62, with a different final pose.
5. Stop tasks, restart the Android process, reopen Visual Lab/server, reconnect
   RC+ and upload the identical source. Run must finish with byte9=63, proving
   retained count/shape/contents survived process restart and re-upload.
6. Verify bounded allocation rejection separately and restore a useful fixture.

Do not mark a host test or successful upload as a completed Android test. Raw
device identifiers, screenshots and transport logs belong only in ignored .work.

## Compatibility boundaries

Documentation: installed RC+7 help Global, Redim, UBound and Variables pages;
[official SPEL reference](https://files.support.epson.com/far/docs/epson_spel_pl_70_language_reference-rc700_rc90%28r4%29.pdf).
Redim preserves rank; runtime bounds are checked before allocation; omitted
Preserve clears values. Multidimensional retained values use coordinate
intersection; this specific mapping requires independent Epson-reference
verification before claiming exact compatibility beyond the documented contract.
Persistent values use a single active project identity based on source/points,
not regenerated compiled metadata. Source/point changes reset preserved values.
