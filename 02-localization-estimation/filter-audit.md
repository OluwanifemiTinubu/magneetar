# Localization & Estimation Audit (`LocationFilter.kt`)
- Hypothesis: Outlier/jump gating and accuracy clamping reduce gross errors without inducing filter lockout.
- Metrics: NIS/innovation whiteness, p95 error by regime (outdoor/indoor/RTT-no-op), viewer-vs-device uncertainty separation.
