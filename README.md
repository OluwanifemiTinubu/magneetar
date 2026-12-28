<p align="center">
  <img src="branding/icon-128.png" width="96" height="96" alt="Magneetar">
</p>

# Magneetar

> **Anti-theft tracking for Android.** When your phone is stolen, Magneetar keeps reporting its location, captures evidence, and lets you lock or alarm it remotely.

![Status](https://img.shields.io/badge/status-active%20development-blue)
![Tests](https://img.shields.io/badge/tests-817%20backend%20%2B%20241%20dashboard-brightgreen)
![Python](https://img.shields.io/badge/python-3.12-blue)
![FastAPI](https://img.shields.io/badge/FastAPI-0.140-green)
![Kotlin](https://img.shields.io/badge/kotlin-Android-orange)

---

## The Problem

Every year, thousands of phones are stolen at universities across Nigeria and Africa. Students lose contact with families, and recovery attempts cost ₦45,000+ with no guarantee. Google Find My Device and Samsung Find My Mobile fail when the device is wiped or offline.

Magneetar solves this by making the phone fight back — even after it's stolen.

## What it does

| Feature | How it works |
|---------|-------------|
| **Real-time tracking** | GPS fix every 3 seconds while moving — auto-drops to 30s when stationary, 60s below 15% battery (adaptive cadence, battery-aware) |
| **Theft detection** | Waari scores suspicious activity (SIM change, failed unlocks, device admin disabled) |
| **Evidence capture** | Auto-photos and audio when theft is detected |
| **Remote commands** | Lock, siren alarm, front-camera photo, audio recording, remote wipe (requires Device Admin enabled on the device — otherwise app data is cleared and Lost Mode engages; the dashboard shows the true outcome) |
| **SMS relay** | Commands arrive via SMS when phone is offline — optional; if you skip SMS permissions or the device can't send SMS, commands still arrive through the app's network check |
| **Geofencing** | Safe zones with exit alerts and auto-actions |
| **Push alerts** | Theft, SIM change, geofence exit → instant notification |
| **Web dashboard** | See your devices on a live map from any browser |
| **Family / guardian circles** | _In development_ — shared location tracking is planned but not live in this release |
| **IMEI vault** | _In development_ — secure IMEI storage and police-report helper is planned but not live in this release |

## Screenshots

These are real screens from the demo account (`demo@magneetar.me`), not mock-ups.

| Command center | Remote commands |
|---|---|
| ![Dashboard, Waari panel](docs/screenshots/dashboard-waari.jpg) | ![Dashboard, Commands panel](docs/screenshots/dashboard-commands.jpg) |
| **Evidence locker** | **Phone layout** |
| ![Dashboard, Evidence panel](docs/screenshots/dashboard-evidence.jpg) | <img src="docs/screenshots/dashboard-mobile.jpg" width="300" alt="Dashboard on a phone"> |

To make the same account and the same pictures, run `scripts/seed_demo_account.py`
and `dashboard/scripts/capture-demo-shots.js`. See [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md).

## Free & open source

Magneetar is **free software, forever**. There are no paid plans, no device
paywalls, no subscription tiers, and no commercial edition. Every feature —
theft detection, evidence capture, remote commands, geofencing, the dashboard —
is in this repository and available to everyone.

The entire stack is licensed under the **GNU Affero General Public License
v3.0 (AGPL-3.0)**. You can run it for yourself, for your family, at your school,
or as a service for others. If you run a modified version as a network service,
the AGPL requires you to publish your changes — that is the point: improvements
stay with the community instead of disappearing into a closed product.

- **Self-host it** — see [self-hosting](#self-hosting) below; one Docker command runs the whole stack.
- **Audit it** — every line of the server, dashboard, and Android app is here.
- **Improve it** — contributions are welcome; see [CONTRIBUTING.md](CONTRIBUTING.md).

## Architecture

```
┌─────────────────┐     ┌──────────────────┐     ┌─────────────┐
│  Android App    │────▶│  Magneetar API   │────▶│  PostgreSQL │
│  (Kotlin)       │     │  (FastAPI)       │     │  Postgres   │
│                 │◀────│                  │◀────│             │
│  - Tracking     │     │  - Auth (JWT)    │     └─────────────┘
│  - Commands     │     │  - Device mgmt   │
│  - Waari       │     │  - WebSocket     │     ┌─────────────┐
│  - Evidence     │     │  - Alerts        │────▶│  Redis      │
└─────────────────┘     └──────────────────┘     │  (cache +   │
                           │                     │  pub/sub)   │
                           ▼                     └─────────────┘
                    ┌──────────────────┐
                    │  Next.js Dashboard│
                    │  (TypeScript)     │
                    │                   │
                    │  - Live map       │
                    │  - Device cards   │
                    │  - Alert feed     │
                    │  - Remote commands│
                    └──────────────────┘
```

| Component | Technology | Status |
|-----------|-----------|--------|
| Server | Python 3.12, FastAPI, Pydantic | ✅ Deployed at api.magneetar.me |
| Database | PostgreSQL + Redis — self-hosted in the Docker stack (managed Postgres, e.g. Neon, also supported) | ✅ Live |
| Dashboard | Next.js 14, TypeScript, Tailwind, Leaflet | ✅ Live |
| Android | Kotlin, Jetpack, Material Design 3 | 🔧 Functional beta — tracking, commands, detection all work |
| CI/CD | GitHub Actions (8 workflows) | ✅ Automated |

## Quick Start

### For Testers

1. Download the APK from the releases page
2. Enable "Install from unknown sources" on your Android device
3. Open Magneetar → Sign Up → grant permissions
4. The app runs silently in the background

### For Developers

```bash
# Clone
git clone <repo-url> && cd magneetar

# Server
cd server
python -m venv venv && source venv/bin/activate
pip install -r requirements.txt
pytest  # Run 653 tests

# Dashboard
cd ../dashboard
npm install
npm run dev

# Android
# Open android-app/ in Android Studio
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for detailed setup and coding conventions.

## Project Structure

```
magneetar/
├── server/                    # FastAPI backend (~80 Python files, 25K+ lines)
│   ├── main.py               # App entry point (224 lines — init + route registration)
│   ├── infrastructure/       # Middleware, lifespan, WebSocket handlers, APK routes
│   ├── routes/               # API modules (auth, devices, dashboard, commands)
│   ├── models.py             # Pydantic schemas (raw-SQL storage layer)
│   ├── config.py             # Environment configuration
│   └── tests/                # 653 pytest tests
│
├── android-app/               # Android app (~108 Kotlin files, 24K+ lines)
│   └── app/src/main/java/com/magneetar/app/
│       ├── MainActivity.kt           # Onboarding router
│       ├── SignInActivity.kt         # Biometric auth (Opay-style)
│       ├── PermissionsActivity.kt    # Step-by-step permission flow
│       ├── DashboardActivity.kt      # Main dashboard
│       ├── HomeFragment.kt           # Security score, quick actions
│       ├── MapFragment.kt            # OSMDroid live map
│       ├── DevicesFragment.kt        # Device cards with commands
│       ├── AlertsFragment.kt         # Activity feed
│       ├── SecurityFragment.kt       # IMEI vault, emergency actions
│       ├── TrackingService.kt        # Foreground service, location, heartbeat
│       ├── WaariEngine.kt          # Theft detection scoring
│       └── CommandExecutor.kt        # Remote command handling
│
├── dashboard/                 # Next.js web dashboard (~146 TypeScript files, 26K+ lines)
│   └── src/
│       ├── app/              # Pages (landing, login, dashboard)
│       ├── components/       # React components
│       ├── hooks/            # Custom hooks
│       └── lib/              # API client, utilities
│
├── tests/                     # Integration tests
├── scripts/                   # Deployment and utilities
├── docs/                      # Documentation
└── .github/workflows/         # 8 CI/CD workflows
```

## API Endpoints

**Device-facing (phone → server):**
- `POST /api/device/register` — register device, get JWT
- `POST /api/device/location` — telemetry ping
- `POST /api/device/heartbeat` — heartbeat
- `POST /api/device/media` — upload evidence
- `GET /api/device/commands/{id}` — poll commands
- `POST /api/device/commands/{id}/ack` — acknowledge command

**Dashboard-facing (web → server):**
- `POST /api/auth/login` — dashboard login
- `GET /api/dashboard/devices` — list devices with locations
- `POST /api/dashboard/command` — issue remote command
- `GET /api/dashboard/evidence/{id}` — evidence cases
- `POST /api/dashboard/geofence` — create geofence
- `GET /api/dashboard/locations/{id}/export/csv` — location export

## What We Need

We're looking for contributors to help with:

| Role | What you'd do | Priority |
|------|--------------|----------|
| **Android UI Designer** | Rebuild app layouts in Jetpack Compose matching Figma designs | 🔴 Critical |
| **Android Developer** | Improve tracking reliability, add features, fix bugs | 🟡 High |
| **Backend Developer** | API improvements, scaling, new endpoints | 🟡 High |
| **Dashboard Developer** | UI improvements, new features | 🟢 Medium |
| **QA Tester** | Test on different Android devices, report bugs | 🟢 Medium |

See [CONTRIBUTING.md](CONTRIBUTING.md) for how to get started.

## Security

- **Device key auth:** Each device generates its own 256-bit secret key
- **JWT tokens:** Short-lived access tokens, long-lived refresh tokens
- **Encrypted at rest:** AES-256-GCM for sensitive data
- **Rate limiting:** Per-endpoint rate limits prevent abuse
- **Device Admin:** Prevents unauthorized app uninstallation

## Self-hosting

The Docker stack runs Postgres, Redis, the FastAPI server, and the dashboard on
your own machine. No account with us is required, and no usage data leaves your
infrastructure.

```bash
git clone https://github.com/OluwanifemiTinubu/magneetar.git
cd magneetar
cp server/.env.example server/.env   # set your own secrets
docker compose up -d
```

The dashboard is served at `http://localhost:3000` and the API at
`http://localhost:8002` (`docker compose` maps it there; a bare
`make server` runs on 8000). The device allowance is operator-controlled through
`MT_MAX_DEVICES` — there is no plan to buy and no limit imposed by us.

## License

GNU Affero General Public License v3.0 — free software, no commercial edition.
See [LICENSE](LICENSE).

Because this is AGPL-3.0, you may use, study, modify, and redistribute Magneetar
freely, including as a hosted service, provided you offer the corresponding
source (including your modifications) to its users.

## Author

Oluwanifemi Tinubu — Electronic and Electrical Engineering, Obafemi Awolowo University
