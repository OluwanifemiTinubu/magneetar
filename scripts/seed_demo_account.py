#!/usr/bin/env python3
"""Seed the public demo account with realistic data.

The landing page, sign-in page, docs and store screenshots all show one
account with the same three phones. This script creates it again from
scratch so a picture can always be reproduced.

Usage (inside the server container, so the DB settings match):

    docker exec magneetar-server python /app/scripts/seed_demo_account.py
    docker exec magneetar-server python /app/scripts/seed_demo_account.py --reset

From a checkout the script also works directly:  cd server && python ../scripts/seed_demo_account.py

The account is a normal account. It has no admin rights. Its password is
read from MT_DEMO_PASSWORD, or `--password`, or the default below.
"""

import argparse
import math
import os
import sys
from datetime import datetime, timedelta, timezone

_HERE = os.path.dirname(os.path.abspath(__file__))
for _candidate in (_HERE, os.path.join(_HERE, ".."), os.path.join(_HERE, "..", "server")):
    if os.path.isdir(_candidate):
        sys.path.insert(0, _candidate)

from auth import hash_password  # noqa: E402
from database import get_db_context  # noqa: E402

DEMO_EMAIL = "demo@magneetar.me"
DEMO_PASSWORD = os.environ.get("MT_DEMO_PASSWORD", "Waari-demo-2026")
DEMO_USER_ID = "usr-demo00000001"

APP_VERSION = "1.0.0"

# Three phones, in the order the dashboard list shows them.
DEVICES = [
    {
        "id": "demo-pixel-8",
        "alias": "Nifemi's Pixel 8",
        "model": "Pixel 8 Pro",
        "os_version": "Android 14",
        "last_seen_minutes": 0,
        "waari": 72,
        "mode": "normal",
        "battery": 58,
        "charging": False,
        "capture_armed": True,
    },
    {
        "id": "demo-galaxy-a54",
        "alias": "Family Galaxy A54",
        "model": "SM-A546B",
        "os_version": "Android 13",
        "last_seen_minutes": 2,
        "waari": 12,
        "mode": "normal",
        "battery": 84,
        "charging": True,
        "capture_armed": True,
    },
    {
        "id": "demo-tecno-camon",
        "alias": "Shop Tecno Camon 20",
        "model": "TECNO CK6n",
        "os_version": "Android 13",
        "last_seen_minutes": 205,
        "waari": 0,
        "mode": "normal",
        "battery": 31,
        "charging": False,
        "capture_armed": False,
    },
]

# A drive from Lekki Phase 1 to Victoria Island, Lagos.
PIXEL_ROUTE = [
    (6.4413, 3.4700),  # Lekki Phase 1
    (6.4448, 3.4620),
    (6.4470, 3.4520),
    (6.4490, 3.4430),  # Ikoyi Link Bridge
    (6.4520, 3.4370),
    (6.4495, 3.4290),  # Ikoyi
    (6.4402, 3.4255),
    (6.4300, 3.4220),  # Victoria Island
]

GALAXY_ROUTE = [
    (6.5095, 3.3711),  # Yaba
    (6.5120, 3.3760),
    (6.5155, 3.3800),
]


def _now() -> datetime:
    return datetime.now(timezone.utc)


def _iso(dt: datetime) -> str:
    return dt.isoformat()


def _interpolate(route, steps):
    """Return `steps` points evenly spaced along a polyline."""
    seg_lengths = []
    for (lat1, lng1), (lat2, lng2) in zip(route, route[1:]):
        seg_lengths.append(math.hypot(lat2 - lat1, lng2 - lng1))
    total = sum(seg_lengths) or 1.0
    points = []
    for i in range(steps):
        target = total * i / max(steps - 1, 1)
        walked = 0.0
        for idx, seg in enumerate(seg_lengths):
            if walked + seg >= target or idx == len(seg_lengths) - 1:
                frac = (target - walked) / seg if seg else 0
                frac = min(max(frac, 0.0), 1.0)
                (lat1, lng1), (lat2, lng2) = route[idx], route[idx + 1]
                points.append((lat1 + (lat2 - lat1) * frac, lng1 + (lng2 - lng1) * frac))
                break
            walked += seg
    return points


def _clear_demo_rows(db):
    ids = [d["id"] for d in DEVICES]
    marks = ",".join("?" for _ in ids)
    for table in ("media", "alerts", "commands", "evidence_cases", "device_shares", "locations"):
        db.execute(f"DELETE FROM {table} WHERE device_id IN ({marks})", ids)
    db.execute(f"DELETE FROM devices WHERE id IN ({marks})", ids)


def _upsert_user(db, email, password, user_id):
    existing = db.execute("SELECT id FROM users WHERE email=?", (email,)).fetchone()
    password_hash = hash_password(password)
    now = _iso(_now())
    if existing:
        uid = existing["id"]
        db.execute(
            "UPDATE users SET password_hash=?, email_verified=?, is_active=?, tier=?, display_name=? WHERE id=?",
            (password_hash, True, True, "pro", "Nifemi A.", uid),
        )
        return uid
    db.execute(
        """INSERT INTO users (id, email, password_hash, display_name, created_at,
                              email_verified, is_active, tier)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
        (user_id, email, password_hash, "Nifemi A.", now, True, True, "pro"),
    )
    return user_id


def _insert_device(db, dev, user_id, now):
    last_seen = now - timedelta(minutes=dev["last_seen_minutes"])
    db.execute(
        """INSERT INTO devices (id, alias, owner_id, platform, app_version, os_version,
                                model, last_seen, is_stolen, operating_mode, waari_score,
                                capture_armed, location_mode)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        (
            dev["id"],
            dev["alias"],
            user_id,
            "android",
            APP_VERSION,
            dev["os_version"],
            dev["model"],
            _iso(last_seen),
            False,
            dev["mode"],
            dev["waari"],
            dev["capture_armed"],
            "high",
        ),
    )


def _insert_track(db, device_id, route, points, minutes_ago_start, minutes_ago_end,
                  battery_start, battery_end, charging, score_start, score_end, step=0):
    start = _now() - timedelta(minutes=minutes_ago_start)
    end = _now() - timedelta(minutes=minutes_ago_end)
    coords = _interpolate(route, points)
    for i, (lat, lng) in enumerate(coords):
        frac = i / max(points - 1, 1)
        when = start + (end - start) * frac
        battery = round(battery_start + (battery_end - battery_start) * frac)
        score = round(score_start + (score_end - score_start) * frac)
        threat = "HIGH" if score >= 70 else "ELEVATED" if score >= 40 else "SAFE"
        db.execute(
            """INSERT INTO locations (device_id, lat, lng, accuracy_horizontal,
                    confidence_level, speed, bearing, activity_type, battery_percent,
                    is_charging, network_type, provider, gps_satellite_count,
                    signal_strength_dbm, waari_score, threat_level, device_timestamp,
                    server_timestamp, ping_sequence, is_location_enabled)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            (
                device_id,
                lat,
                lng,
                6.0 + (i % 4) * 1.5,
                "HIGH",
                8.5 + (i % 5) * 2.0,
                (i * 23) % 360,
                "in_vehicle" if score < 40 or device_id != "demo-pixel-8" else "still",
                battery,
                charging,
                "4G",
                "gps",
                11 + (i % 5),
                -68 - (i % 7),
                score,
                threat,
                _iso(when),
                _iso(when + timedelta(seconds=2)),
                step + i,
                True,
            ),
        )
    return len(coords)


def _insert_alerts(db, device_id, rows):
    now = _now()
    for minutes_ago, alert_type, channel, message, delivered in rows:
        db.execute(
            """INSERT INTO alerts (device_id, alert_type, channel, recipient, message,
                                   sent_at, delivered)
               VALUES (?, ?, ?, ?, ?, ?, ?)""",
            (
                device_id,
                alert_type,
                channel,
                "nifemi@example.com" if channel == "email" else "+2348012345678",
                message,
                _iso(now - timedelta(minutes=minutes_ago)),
                delivered,
            ),
        )


def _insert_commands(db, device_id, rows):
    now = _now()
    for minutes_ago, command, status, channel in rows:
        issued = now - timedelta(minutes=minutes_ago)
        db.execute(
            """INSERT INTO commands (device_id, command, params, status, priority,
                                     issued_at, executed_at, delivery_channel)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
            (
                device_id,
                command,
                "{}",
                status,
                5,
                _iso(issued),
                _iso(issued + timedelta(seconds=9)) if status == "executed" else None,
                channel,
            ),
        )


def _insert_evidence(db, device_id, case_id, theft_minutes_ago):
    theft = _now() - timedelta(minutes=theft_minutes_ago)
    db.execute(
        """INSERT INTO evidence_cases (id, device_id, created_at, theft_time, status,
                location_count, photo_count, audio_count, sha256_chain, pdf_generated)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        (
            case_id,
            device_id,
            _iso(theft + timedelta(minutes=1)),
            _iso(theft),
            "active",
            48,
            3,
            1,
            "9f2c14b7d0e5a6384c1f7d2b95e0c4a81b6d3f5709c2e8a4d61b0f" "37c95e2a4d8",
            False,
        ),
    )


def main():
    parser = argparse.ArgumentParser(description="Seed the Magneetar demo account.")
    parser.add_argument("--email", default=DEMO_EMAIL)
    parser.add_argument("--password", default=None)
    parser.add_argument("--reset", action="store_true", help="Delete the demo rows first (always done).")
    args = parser.parse_args()

    password = args.password or DEMO_PASSWORD

    with get_db_context() as db:
        _clear_demo_rows(db)

        user_id = _upsert_user(db, args.email, password, DEMO_USER_ID)
        now = _now()

        for dev in DEVICES:
            _insert_device(db, dev, user_id, now)

        pixel_points = _insert_track(
            db, "demo-pixel-8", PIXEL_ROUTE, 48, minutes_ago_start=118,
            minutes_ago_end=0, battery_start=64, battery_end=58, charging=False,
            score_start=14, score_end=72,
        )
        _insert_track(
            db, "demo-galaxy-a54", GALAXY_ROUTE, 18, minutes_ago_start=95,
            minutes_ago_end=2, battery_start=80, battery_end=84, charging=True,
            score_start=8, score_end=12, step=200,
        )
        _insert_track(
            db, "demo-tecno-camon", [(6.5244, 3.3792), (6.5260, 3.3810)], 6,
            minutes_ago_start=260, minutes_ago_end=205, battery_start=36,
            battery_end=31, charging=False, score_start=0, score_end=0, step=400,
        )

        _insert_alerts(
            db,
            "demo-pixel-8",
            [
                (38, "theft_detected", "push", "Device moved 2.4 km with the screen locked.", True),
                (36, "theft_detected", "sms", "MAGNEETAR: Your phone may be stolen. Reply YES or NO.", True),
                (21, "sim_changed", "email", "A new SIM card was inserted in your device.", True),
                (9, "geofence_exit", "push", "Left the 'Home - Lekki' zone.", True),
            ],
        )
        _insert_alerts(
            db,
            "demo-galaxy-a54",
            [(70, "battery_low", "push", "Battery reached 20%. Location saved.", True)],
        )

        _insert_commands(
            db,
            "demo-pixel-8",
            [
                (37, "lock", "executed", "push"),
                (35, "capture_photo", "executed", "push"),
                (34, "capture_audio", "executed", "push"),
                (12, "ring", "executed", "sms"),
            ],
        )
        _insert_commands(db, "demo-galaxy-a54", [(65, "locate", "executed", "push")])

        _insert_evidence(db, "demo-pixel-8", "evc-demo-0001", theft_minutes_ago=38)

        db.commit()

    print(f"Demo account ready: {args.email}")
    print(f"  password: {password}")
    print(f"  devices : {', '.join(d['id'] for d in DEVICES)}")
    print(f"  track   : {pixel_points} points for demo-pixel-8")


if __name__ == "__main__":
    main()
