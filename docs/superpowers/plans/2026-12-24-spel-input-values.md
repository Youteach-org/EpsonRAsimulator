# SPEL numeric input values implementation plan

Goal: read Sw(bit) and In(byteport) into task-local variables and verify station changes from RC+ on Android over USB.

Architecture: extend the bounded numeric AST. Resolve addresses during source lowering; evaluate each assignment/condition against one immutable canonical I/O snapshot. Preserve static motion validation, numeric budgets and task-local lifetime.

Reference: installed Epson cmd_sw.htm/cmd_in.htm. Sw returns0/1; In returns0..255 with bit0 at port*8. Simulator bounds are bits0..4095 and ports0..511, not physical hardware counts. Out, native I/O Monitor batch protocol and dynamic trajectories remain separate. Only isolated RAUsbLab may change. Use normal fast ADB for installation.

- [x] Android: failing tests for bit order, stored versus fresh reads, invalid/static addresses, numeric branches and rejected live poses/config/loops.
- [x] Android: typed input leaves, source lowering and canonical evaluation; focused regression.
- [x] Review: semantics, budgets, call-local scopes, Sw/In-prefixed identifiers and fail-closed behavior.
- [x] Root: station snapshot sample, full regression and APK build.
- [x] Root: fast push, digest and install; actual RC+ USB execution on Android, native flags and empty-cell branch.
- [x] Root: update handoff/evidence, commit and push.

Review focus: addresses stay static/bounded; stored values remain snapshots; one expression reads one IoState; existing Sw(...)=On/Off parsing survives; live values cannot enter precomputed motion/configuration/loop expansion. Hardware acceptance requires actual execution.
