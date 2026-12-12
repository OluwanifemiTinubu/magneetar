# Magneetar — Pilot Brief

## What is Magneetar?

Magneetar is an anti-theft tracking app for Android. If your phone is stolen, it keeps reporting its location, captures evidence (photos + audio), and lets you lock or alarm it remotely — even if the thief changes the SIM card.

**Not a replacement for Find My Device.** A supplement for when Find My Device fails: phone offline, SIM changed, Google account locked out, or budget phone without reliable GMS.

## What you get (free, during pilot)

- **Real-time tracking** — your phone reports location every 3 seconds
- **Theft detection** — Sentinel AI scores suspicious activity (SIM change, failed unlocks, device admin disabled) and auto-captures evidence
- **Remote commands** — lock, siren alarm, front-camera photo, audio recording, full wipe
- **Geofencing** — set safe zones, get alerted when your phone leaves
- **SMS commands** — when your phone is offline, commands arrive via SMS
- **Push alerts** — theft, SIM change, geofence exit → instant notification
- **Web dashboard** — see all your devices on a live map from any browser

## What we need from you

1. **Install the app** on one Android phone (APK provided, ~15MB)
2. **Create an account** (email + password)
3. **Use it for 30 days** as your normal phone
4. **Tell us what breaks, confuses, or annoys you** (WhatsApp group or direct message)

## What we're testing

| Question | How we'll know |
|----------|---------------|
| Does the tracking actually work? | Location ping success rate |
| Does theft detection fire correctly? | True positive vs false positive alerts |
| Is the dashboard useful? | Session duration, commands issued |
| Do people understand the app? | Support questions, onboarding drop-off |
| Would you recommend it? | End-of-pilot survey: recommendation + what to change |

## What we're NOT testing yet

- Payments — Magneetar is free software; there is nothing to buy
- iOS (Android only for now)
- Multi-device (one phone per account)
- Family sharing (coming later)

## How to install

1. Download the APK from the link we send you
2. Enable "Install from unknown sources" (Settings → Security)
3. Open the APK and install
4. Open Magneetar → Sign Up → Use your real email
5. Follow the permission prompts (location, camera, microphone, notifications)
6. That's it — the app runs silently in the background

## What it does NOT do

- Does not drain your battery noticeably (location uses fused GPS, not raw GPS)
- Does not spy on you (photos are only captured when theft is detected)
- Does not share your location with anyone (only you can see it on the dashboard)
- Does not work on iPhones (Android only)

## Key facts

- **Developer:** Oluwanifemi Tinubu (EEE, OAU)
- **Version:** 1.0.0 (817 backend tests, 241 dashboard tests)
- **Security:** AES-256-GCM encryption at rest, device-key auth, JWT tokens
- **License:** GNU AGPL-3.0 — free forever, self-hostable, no paid tiers

## Contact

- WhatsApp group: [link]
- Email: [email]
- Dashboard: [URL after deploy]

## Timeline

| Week | What happens |
|------|-------------|
| Week 0 | Install app, create account, verify tracking works |
| Week 1 | First check-in: any issues? |
| Week 2 | Mid-pilot survey: what's working, what's not? |
| Week 4 | End-pilot survey: would you recommend it? What would you change? |

---

**The one question that matters:** After 30 days, would you recommend Magneetar to a friend?
