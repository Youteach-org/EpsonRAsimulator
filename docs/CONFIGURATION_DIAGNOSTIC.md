# Offline configuration diagnostic

Scope: research only; no runtime or transport changes. The analyzer reads the
timeline and optionally the original stream binaries created by capture_analysis.py.
It does not send packets. Correlations, particularly generic acknowledgements,
are hypotheses and must not be treated as confirmed semantics.

Run from repository root:

```powershell
python tools/protocol/configuration_analysis.py .work/capture/timeline.csv
python -m unittest discover -s tools/protocol -p test_configuration_analysis.py
```

For private inspection of wire bodies only:

```powershell
python tools/protocol/configuration_analysis.py .work/capture/timeline.csv --streams .work/capture --include-body
```

Do not commit the private output: it may contain original project data. The
diagnostic now has seven passing synthetic/regression tests and was checked
against the complete original capture. See
`superpowers/reports/2026-12-19-configuration-capture-validation.md` for the
results and limits. RC+ configuration interoperability remains pending.
No production negotiation behavior was modified by this offline analyzer.
