# Test Count and Drift Evidence (2027-01-01)

Pin: `946b9ace` on `main` (repo `OluwanifemiTinubu/magneetar`).

Every count below comes from a command run on 2027-01-01 UTC (Android) or 2026-12-31 UTC (backend, dashboard). No count is copied from the README or the old report.

## Measured counts

| Suite | Command | Result | Tag |
| :--- | :--- | :--- | :--- |
| Backend | `cd server && source venv/bin/activate && python -m pytest tests/ --collect-only -q` | **843 tests collected** (5.09 s); full run not done in this session | `[MEASURED]` collection |
| Dashboard | `cd dashboard && npx jest --ci --json` | **245 passed / 245 total**, 29 suites, 0 failed (11.4 s) | `[MEASURED]` run |
| Android JVM (play) | `cd android-app && JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew testPlayDebugUnitTest --offline` | **225 tests, 24 files, 0 failed** (at pin `946b9ace`; 3 tests added by PR #48, 2027-01-01) | `[MEASURED]` run |
| Android source | `grep -c "@Test" android-app/app/src/test/java/com/magneetar/app/*.kt` | 225 annotations in 24 files | `[MEASURED]` |
| `AdaptiveCadenceTest` | gradle XML | **14 tests, 0 failed** | `[MEASURED]` run |
| Postgres parity | `python -m pytest tests/test_postgres_adapter_parity.py -q` | pass (see run log) | `[MEASURED]` run |

Total measured on this pin: **843 backend collected + 245 dashboard passed + 225 Android passed = 1,313 tests**.

## Resolved drift rows

1. **README badge** says `tests-817 backend + 241 dashboard` (README:10). Actual: 843 collected, 245 passed. The badge is stale by +26 backend and +4 dashboard.
2. **README text** says "653 tests" (README:120, README:143). Actual backend collection is 843. Stale.
3. **`dashboard/public/coverage.json`** (timestamp 2026-12-30T16:27:09Z) says backend 573 tests, dashboard 208, android 150. All stale vs 843 / 245 / 225. Mark `[SUPERSEDED]`.
4. **Report v1.4.0** says 573+ (400 BE, 173 FE, 25+ JVM). This is a historical snapshot; current totals are above. Do not mix the v1.4.0 numbers with the current pin.
5. **Cadence tests**: old claim "15 JVM tests (`AdaptiveCadenceTest`)" is wrong. The file has 14 `@Test` methods and the run reports 14 tests. Corrected to 14.
6. **Repo handle**: README clone URL (line 220), `package.json` (`repository`, `homepage`, `bugs`) and `git remote` all use `OluwanifemiTinubu/magneetar`. Resolved.
7. **License**: `LICENSE` is GNU AGPL v3; `package.json` says `AGPL-3.0-only`. Resolved.
8. **Drain arithmetic**: 204 mAh / 4h29m / 5000 mAh = 0.9100 %/h = 21.84 %/day. The archive doc quotes 21.6 %/day from a rounded 0.9 %/h. Use 21.84 when quoting the measurement.
9. **Capacity ceiling**: `docs/archive/capacity-report.md` (2026-08-22) is the measured artifact: 500 devices comfortable (p95 546 ms), 1,000 stressed (p95 4.1 s, 96.6 % success), 2,000 broken (39.6 % success). The archive project report's "~2,000–3,000 devices" is `[PROJECTED]`, not measured. The Postgres adapter parity is now covered by `server/tests/test_postgres_adapter_parity.py`; the old "missing 6/20 tables" note refers to a fixed past defect.

## Reproduce

```bash
cd ~/Projects/magneetar
(cd server && source venv/bin/activate && python -m pytest tests/ --collect-only -q | tail -1)
(cd dashboard && npx jest --ci --json --outputFile=/tmp/jest.json >/dev/null && python3 -c "import json;d=json.load(open('/tmp/jest.json'));print(d['numPassedTests'],d['numTotalTests'])")
(cd android-app && JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew testPlayDebugUnitTest --offline -q)
```
