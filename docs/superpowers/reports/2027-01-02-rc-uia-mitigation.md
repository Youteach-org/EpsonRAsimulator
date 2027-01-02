# RC+ UI Automation CPU source and minimization workaround

Date: 2027-01-02, UTC-06:00. Scope: the existing owned RC+ simulator session and our Computer Use helper. This is a diagnostic mitigation report; it changes no product code and does not close the retained-memory or general UI-stall investigation.

## Result

**Active accessibility/COM CPU work involving our `codex-computer-use` helper is demonstrated for this session. Minimizing RC+ reduced its CPU consumption in two measured intervals while that helper remained active. Retained private memory did not materially fall.**

The target-filtered UIA metadata identifies our registered Computer Use client interacting with RC+. Separately, CPU stacks place UIAutomationCore in 73.72% of target samples, with named bulk traversal, MSAA and COM/CLR interface work. In the subsequent minimized → restored → minimized comparison, RC+ changed from about 0.00644 core to 0.35921 core and back to 0.01416 core. This supports a practical workaround when RC+ need not be visible; it is not a permanent fix or proof that every UI stall has this cause.

Sanitized reproducible aggregates: [rc-uia-mitigation.json](evidence/2027-01-02/rc-uia-mitigation.json). Raw traces and per-event metadata remain private in `.work`; this report includes no UI values, command lines, user paths or whole-system trace records.

## CPU comparison and exact calculation

Each state has five process-counter samples spanning about 12 seconds. Every series contains the same recorded target and helper process identities, with cumulative CPU counters increasing monotonically. The helper remains active in all three states. Core-equivalents are summed CPU seconds per wall-clock second, not machine-wide CPU percentage.

| RC+ state | Local sampling window | Elapsed seconds | RC+ CPU delta, seconds | RC+ core-equivalents | Helper core-equivalents |
|---|---|---:|---:|---:|---:|
| minimized first | 00:40:32.9390638–00:40:45.0730649 | 12.1340011 | 0.078125 | 0.00643852 | 0.02317867 |
| restored | 00:41:48.8888125–00:42:01.0249838 | 12.1361713 | 4.359375 | 0.35920513 | 0.28195672 |
| minimized repeat | 00:45:02.9875591–00:45:15.1295623 | 12.1420032 | 0.171875 | 0.01415541 | 0.01286855 |

Exact formulas:

```text
elapsed_seconds = last_sample_time - first_sample_time
cpu_delta_seconds = CPU_last - CPU_first
mean_core_equivalents = cpu_delta_seconds / elapsed_seconds
percent_of_one_logical_processor = 100 * mean_core_equivalents
restored_to_minimized_ratio = cores_restored / cores_minimized
minimized_reduction_percent = 100 * (1 - cores_minimized / cores_restored)
```

For the first minimized interval: `(2300.234375 - 2300.15625) / 12.1340011 = 0.006438519277866226664508873334` core. For restored: `(2305.953125 - 2301.59375) / 12.1361713 = 0.3592051308636357168096333644` core. The repeat is `0.171875 / 12.1420032 = 0.01415540723955664910383156545` core. Timestamp arithmetic retains all seven fractional digits; the JSON supplies every endpoint.

Relative to the restored window, the first minimized window used **98.21% less CPU** (55.79× restored/minimized ratio), and the repeat used **96.06% less CPU** (25.38×). These describe short observed windows, not a guaranteed improvement for future use.

## Private memory remains unresolved

| RC+ state | First private bytes | Last private bytes | Observed range, bytes |
|---|---:|---:|---:|
| minimized first | 2,873,159,680 | 2,873,315,328 | 2,873,159,680–2,873,315,328 |
| restored | 2,873,225,216 | 2,873,303,040 | 2,873,225,216–2,873,303,040 |
| minimized repeat | 2,873,290,752 | 2,873,290,752 | 2,873,290,752–2,873,290,752 |

RC+ stayed near **2.873 GB of private allocation** (`bytes / 1,000,000,000`). Minimization reduced active CPU but did not reclaim that retained allocation in these samples. Earlier HANDOFF evidence already recorded about 413,500 CCWs and a much smaller managed heap; those historical counters are not fresh measurements from this comparison. No CCW count, managed heap or retention-owner diagnosis was performed here.

## Targeted UIA metadata attribution

The bounded capture requested 12 seconds. Its selected records span 00:38:28.4179622–00:38:39.6004742, an observed event span of **11.1825120 seconds**. It contains **25,213 records**, all between the target and our root-verified registered `codex-computer-use` client. The public aggregate replaces numeric process IDs with roles. Counts are:

| Event ID | Records | Emitting role → peer role |
|---|---:|---|
| 509 | 4,944 | codex_computer_use → native_rc_plus |
| 510 | 4,944 | codex_computer_use → native_rc_plus |
| 544 | 4,943 | codex_computer_use → native_rc_plus |
| 545 | 8,671 | native_rc_plus → codex_computer_use |
| 546 | 858 | native_rc_plus → codex_computer_use |
| 547 | 853 | codex_computer_use → native_rc_plus |

Method metadata is recorded separately for IDs 509 and 510 to avoid treating paired records as separate operations. Representative counts:

| Method metadata | ID 509 records | ID 510 records |
|---|---:|---:|
| `Static_ReleaseObject` | 4,087 | 4,086 |
| `UiaNode_GetPatternProvider` | 274 | 275 |
| `Static_GetNodeFromProviderEntryPoint` | 244 | 243 |
| `UiaNode_GetPropertyValues` | 167 | 168 |
| `UiaNode_BulkFetch` | 79 | 79 |
| `Protocol_MethodId_UiaNode_GetPropertiesAndPatterns` | 78 | 78 |
| `UiaNode_GetRuntimeId` | 12 | 12 |

The stream includes releases as well as retrieval/traversal operations. These counts neither prove that release calls reclaimed the historical wrappers nor measure distinct successful requests. Capture-boundary mismatches are retained honestly; no request pairing or latency claim is made.

## CPU stack evidence

The earlier already target-filtered report contains **3,543 CPU stack samples**. Its function-exclusive rows sum to 3,543, and all 433 available call-graph groups reconcile self samples plus callee samples to their multi-inclusive totals. The source and identity captures were taken at different times, so this is complementary session evidence rather than a per-event correlation.

| Named function | Uni-inclusive samples | Sample share |
|---|---:|---:|
| `UIAutomationCore.dll!HookMessageWndProc` | 1,461 | 41.24% |
| `UIAutomationCore.dll!RemoteUiaNodeStub::Incoming_BulkFetch` | 836 | 23.60% |
| `UIAutomationCore.dll!UiaNodeTraverser::Traverse` | 746 | 21.06% |
| `clr.dll!COMToCLRDispatchHelper` | 1,305 | 36.83% |
| `clr.dll!SimpleComCallWrapper::InitDispatchExInfo` | 236 | 6.66% |

Observed caller relationships include:

- UIA hook dispatch → target-context callback → `RemoteUiaNodeStub::OnMessage` → `Incoming_BulkFetch` → cross-process bulk fetch → `BulkFetch::Traverse` → `UiaNodeTraverser::Traverse` → first-child/sibling navigation and property fetching.
- `UiaNodeFactory::ConstructUiaNode` → `ComInvoker::Init` → `CGIPTable::RegisterInterfaceInGlobal` → registration helper → `CInternalPageAllocator::GetEntryIndex`. The last function is the hottest named exclusive symbol with **139 samples / 3.92%**.
- MSAA `AccessibleObjectFromWindowTimeout` → shared-buffer cleanup → COM unmarshalling → CLR `Unknown_QueryInterface` → CCW interface lookup → `GetIDispatchIP` → dispatch-interface initialization and managed-view metadata synchronization.

Inclusive sample percentages overlap and must not be added. Samples are not invocation counts. Many managed frame names remain unresolved, and the inclusive/caller tables are truncated at low-frequency entries. The report identifies active work; it cannot identify the classes or native owners of retained CCWs.

## Scoped mitigation and remaining work

While our Computer Use helper is active, keep RC+ minimized when its visible controls are not needed. Restore it for a deliberate interaction and minimize it again afterward. The tested mitigation is window state; no helper termination, RC+ restart, heap inspection or snapshot is required for that observation. Normal restored-window responsiveness is not certified by low CPU while minimized.

This is a short ordered A/B/A-style comparison, not a randomized or prolonged test. Minimization changes multiple aspects of window behavior, so it does not isolate every mechanism. A later helper-inactive comparison would be distinct evidence and has not been performed here. Do not attribute every historical stall, the retained-memory growth, Android transport failures or USB reconnect behavior to this single factor.

The current HANDOFF remains authoritative for software/native motion acceptance. This report adds a demonstrated active CPU source and a reversible workaround while leaving retained memory, wrapper ownership and a permanent UI-stall fix open. No change to the user's original program, HANDOFF or KNOWN-REMAINING is part of this report.
