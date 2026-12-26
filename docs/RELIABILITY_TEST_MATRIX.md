# Reliability Test Matrix

## Scope
Core flows that must not break: auth, device link, location, commands, alerts, media, offline queue.

## Matrix

| Scenario | Expected | Coverage |
|---|---|---|
| Login (account) | Token issued, dashboard loads | `test_auth_flow_integration.py` |
| Login (API key) | Token issued, dashboard loads | `test_auth_flow_integration.py` |
| Device registration (owned) | Device linked to user | `test_multi_user.py` |
| Device registration (unowned) | Row created, unowned | `test_device_lifecycle_integration.py` |
| Location report (online) | Stored, dashboard shows | `test_api.py` |
| Location report (offline queue) | Queued, flushed on reconnect | `test_reliability.py` |
| Command send (online) | Delivered, acknowledged | `test_api.py` |
| Command send (offline) | Queued, delivered on reconnect | `test_reliability.py` |
| Alert (SIM change) | Alert created, notification sent | `test_sim_change.py` |
| Alert (geofence) | Alert created | `test_geofence_integration.py` |
| Media upload + delete | Stored then removed | `test_media_delete.py` |
| Evidence chain | Hash verified | `test_evidence_integration.py` |
| FCM token register | Stored, used for push | `test_api.py` |
| Key rotation | Old key invalid, new key valid | `test_device_key_separation.py` |
| Encryption at rest | Location encrypted when key set | `test_encryption_at_rest.py` |
| App lock cycle | Locks on background, clears on unlock | `test_user_security.py` |

## Gaps
- No chaos test for server restart mid-request.
- No load test beyond k6 plan in `docs/LOAD_TESTING.md`.

## Run
`cd server && python3 -m pytest -q` (full suite). For focused: see per-file list above.
