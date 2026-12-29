# Screenshots and the demo account

Every picture of the dashboard on the site, in this README and in the store
listing comes from one real account. This page says how to make that account
and how to take the pictures again.

## The demo account

| Field | Value |
|---|---|
| Email | `demo@magneetar.me` |
| Password | `Waari-demo-2026` (change it with `--password`) |
| Devices | `demo-pixel-8`, `demo-galaxy-a54`, `demo-tecno-camon` |
| Data | About 70 location points on a Lagos route, 5 alerts, 5 commands, 1 evidence case |

The account is a normal account. It has no admin rights.

> The password is in this file on purpose: the account is a demo. Do not put
> real locations or real phone numbers in it.

## Make the account

The script writes to the same database the server uses, so it runs inside the
server container:

```bash
docker cp scripts/seed_demo_account.py magneetar-server:/tmp/seed_demo_account.py
docker exec -e PYTHONPATH=/app magneetar-server python /tmp/seed_demo_account.py
```

Run it again at any time. It deletes the old demo rows first, so the device
times are fresh ("21s ago", not "3h ago").

Options:

```bash
--email demo@magneetar.me     # other email
--password <new password>     # other password
```

## Take the pictures

The script signs in as the demo account, opens the sidebar and the panel, zooms
the map out and saves the shots.

```bash
# A token for the demo account (avoids the login rate limit)
TOKEN=$(docker exec magneetar-server python -c \
  "from user_auth import create_user_tokens; print(create_user_tokens('usr-demo00000001')['token'])" | tail -1)

cd dashboard
MT_DEMO_TOKEN="$TOKEN" MT_SHOT_DIR=../docs/screenshots node scripts/capture-demo-shots.js
```

`MT_DASH_URL` changes the target (default `http://localhost:3000`).
The script writes PNG files at 2× scale. The repo rejects files over 500 KB, so
resize to 1440 px wide and save as JPEG before a commit:

```bash
python3 - <<'EOF'
from PIL import Image
import glob, os
for f in glob.glob('/tmp/demo-shots/*.png'):
    im = Image.open(f).convert('RGB')
    w = 828 if 'mobile' in f else 1440
    im = im.resize((w, round(im.height * w / im.width)))
    im.save('docs/screenshots/' + os.path.basename(f)[:-4] + '.jpg', quality=86, optimize=True)
EOF
```

## Pictures in this folder

| File | What it shows |
|---|---|
| `dashboard-waari.jpg` | Waari panel: score 72, phone stats, "Was this you?" asks |
| `dashboard-commands.jpg` | Commands panel with the recent command log |
| `dashboard-evidence.jpg` | Evidence locker: case `#evc-demo-0001`, 48 locations, 3 photos, 1 audio |
| `dashboard-zones.jpg` | Zones panel |
| `dashboard-mobile.jpg` | Phone layout at 414×896: map, the selected device card and the bottom sheet |

## The landing page

The landing page, sign-in page and sign-up page no longer draw a fake
interface. The landing shows the real captures in
`dashboard/public/screenshots/`, copied from this folder. One capture is
shown at a time in a fixed-height browser frame; the tabs on the left choose
which feature you look at. The hero shows the Waari capture.

The capture script picks a real device from the phone's device list before it
takes the phone shot, so the shot shows real data, not an empty sheet.
Run `scripts/seed_demo_account.py` right before a capture: it makes the
device times fresh ("1m ago"), so the shots show an online device.
