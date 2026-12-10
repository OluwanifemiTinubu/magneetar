"""Device-to-device pairing (Offline Device Network).

Two of the owner's devices pair once over the internet (like AirTag setup):
one shows a short single-use code, the other enters it. Both devices then hold
the same 32-byte ``pair_secret`` and can find/control each other over BLE with
no server in the data path (see ``P2pOfflineService`` in the Android app).

The server never needs the secret in the clear for anything except handing it
to the two paired devices, so it is stored encrypted at rest
(``pair_secret_enc``). The pairing code is stored only as a SHA-256 hash and
expires after 15 minutes.

Endpoints used by ``PairingApi.kt``:

- ``POST /api/p2p/pair/initiate`` — mint a code for this device
- ``POST /api/p2p/pair/confirm``  — complete with the other device's code
- ``GET  /api/p2p/pair/status``   — completed pairings for this device
"""

import hashlib
import secrets
import sqlite3
from datetime import datetime, timedelta, timezone

from auth import check_rate_limit, require_dashboard_auth, user_id_from_subject
from database import get_db, log_audit
from encryption import get_encryption
from fastapi import APIRouter, Depends, HTTPException
from logging_config import get_logger
from pydantic import BaseModel

logger = get_logger("magneetar")

router = APIRouter(prefix="/api/p2p/pair", tags=["p2p"])

PAIR_CODE_TTL_MINUTES = 15
PAIR_SECRET_BYTES = 32


class PairInitiateRequest(BaseModel):
    device_id: str


class PairConfirmRequest(BaseModel):
    device_id: str
    pair_code: str


def _require_user(auth: str = Depends(require_dashboard_auth)) -> str:
    """Pairing belongs to a real account; an operator session has no devices."""
    user_id = user_id_from_subject(auth)
    if user_id is None:
        raise HTTPException(status_code=403, detail="User account required")
    return user_id


def _require_owned_device(db: sqlite3.Connection, device_id: str, user_id: str) -> None:
    row = db.execute("SELECT owner_id FROM devices WHERE id=?", (device_id,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Device not found")
    if row["owner_id"] != user_id:
        raise HTTPException(status_code=403, detail="Device not linked to your account")


def _hash_code(code: str) -> str:
    """Codes are case-insensitive; only the hash is ever stored."""
    return hashlib.sha256(code.strip().upper().encode()).hexdigest()


@router.post("/initiate")
async def initiate_pairing(
    req: PairInitiateRequest,
    db: sqlite3.Connection = Depends(get_db),
    user_id: str = Depends(_require_user),
):
    """Mint a single-use 8-character pairing code for this device."""
    if not check_rate_limit(f"pair_initiate:{user_id}", "pair_initiate", 10, 10):
        raise HTTPException(status_code=429, detail="Too many pairing attempts — try again shortly")

    _require_owned_device(db, req.device_id, user_id)

    pair_id = f"pair-{secrets.token_hex(8)}"
    pair_code = secrets.token_hex(4).upper()  # 8 hex chars, case-insensitive
    pair_secret = secrets.token_hex(PAIR_SECRET_BYTES)  # 64 hex chars = 32 bytes
    expires = (datetime.now(timezone.utc) + timedelta(minutes=PAIR_CODE_TTL_MINUTES)).isoformat()

    pair_secret_enc = get_encryption().encrypt_field(pair_secret, pair_id)

    # One live invitation per device: a fresh code invalidates older pending
    # ones so two codes can never complete the same pairing.
    db.execute(
        "DELETE FROM p2p_pairings WHERE owner_user_id=? AND device_a=? AND completed_at IS NULL",
        (user_id, req.device_id),
    )
    db.execute(
        """INSERT INTO p2p_pairings
           (id, owner_user_id, device_a, pair_secret_enc, pair_code_hash, pair_code_expires)
           VALUES (?, ?, ?, ?, ?, ?)""",
        (pair_id, user_id, req.device_id, pair_secret_enc, _hash_code(pair_code), expires),
    )
    db.commit()

    log_audit("p2p_pair_initiated", actor=user_id, details=f"Device: {req.device_id}")

    return {
        "pair_id": pair_id,
        "pair_code": pair_code,
        "expires_in_s": PAIR_CODE_TTL_MINUTES * 60,
    }


@router.post("/confirm")
async def confirm_pairing(
    req: PairConfirmRequest,
    db: sqlite3.Connection = Depends(get_db),
    user_id: str = Depends(_require_user),
):
    """Complete a pairing with the code shown on the other device."""
    if not check_rate_limit(f"pair_confirm:{user_id}", "pair_confirm", 10, 10):
        raise HTTPException(status_code=429, detail="Too many pairing attempts — try again shortly")

    _require_owned_device(db, req.device_id, user_id)

    code_hash = _hash_code(req.pair_code)
    now = datetime.now(timezone.utc)
    row = db.execute(
        """SELECT id, device_a, pair_secret_enc, pair_code_expires
           FROM p2p_pairings
           WHERE owner_user_id=? AND pair_code_hash=? AND completed_at IS NULL
           ORDER BY created_at DESC LIMIT 1""",
        (user_id, code_hash),
    ).fetchone()

    if not row:
        raise HTTPException(status_code=403, detail="Invalid or already-used pairing code")

    expires = row["pair_code_expires"]
    try:
        expired = datetime.fromisoformat(str(expires)) <= now
    except ValueError:
        expired = True
    if expired:
        raise HTTPException(status_code=403, detail="Pairing code expired")

    if row["device_a"] == req.device_id:
        raise HTTPException(status_code=400, detail="A device cannot pair with itself")

    secret = get_encryption().decrypt_field(row["pair_secret_enc"], row["id"])

    db.execute(
        "UPDATE p2p_pairings SET device_b=?, completed_at=? WHERE id=?",
        (req.device_id, now.isoformat(), row["id"]),
    )
    db.commit()

    log_audit("p2p_pair_confirmed", actor=user_id, details=f"Pair: {row['id']}")

    return {
        "pair_id": row["id"],
        "device_a": row["device_a"],
        "device_b": req.device_id,
        "pair_secret": secret,
    }


@router.get("/status")
async def pairing_status(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    user_id: str = Depends(_require_user),
):
    """Completed pairings involving this device, with the shared secret."""
    _require_owned_device(db, device_id, user_id)

    rows = db.execute(
        """SELECT id, device_a, device_b, pair_secret_enc
           FROM p2p_pairings
           WHERE owner_user_id=? AND completed_at IS NOT NULL
             AND (device_a=? OR device_b=?)
           ORDER BY completed_at DESC""",
        (user_id, device_id, device_id),
    ).fetchall()

    enc = get_encryption()
    pairings = []
    for row in rows:
        try:
            secret = enc.decrypt_field(row["pair_secret_enc"], row["id"])
        except Exception as exc:  # corrupt/foreign ciphertext — skip, don't 500
            logger.warning("Could not decrypt pairing %s: %s", row["id"], exc)
            continue
        pairings.append(
            {
                "pair_id": row["id"],
                "device_a": row["device_a"],
                "device_b": row["device_b"],
                "pair_secret": secret,
            }
        )

    return {"pairings": pairings}
