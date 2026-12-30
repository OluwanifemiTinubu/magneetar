# Control Plane & Security State Machine
- States: `queued`, `delivered`, `executed`, `rejected_unarmed`, `rejected_stale`, `failed_transport`.
- Audit items: idempotency (`RecentCommandTracker`), One UI `onResume()` polling, Device Admin fail-open behavior, key-split invariants.
