# 48-Hour D1 Endurance & Command-Gate Protocol

- Device: Samsung SM-A037F (log Android/One UI build, battery health, ambient temp)
- Required CSV columns: `ts_iso,battery_pct,is_charging,screen_on,cadence_ms,stationary_bool,accuracy_m,ack_latency_ms,armed_state,note`
- Mask out charging intervals when computing `%/h`.
- Falsification rule: reject debounce if stationary dwell causes missed geofence exits or excessive listener re-registrations/h.
