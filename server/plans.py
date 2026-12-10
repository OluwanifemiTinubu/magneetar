"""
Magneetar Access Model — SINGLE SOURCE OF TRUTH.

Magneetar is free software (AGPL-3.0): there are no paid plans, no
subscriptions, and no feature tiers. Every account gets every capability.
The only per-account limit is how many devices it may own, and that is set by
the operator of the instance via MT_MAX_DEVICES — an operational safeguard
against storage abuse, not a product tier that can be bought.

Two values may appear in users.tier:

  * "free"  — a normal community account. Device allowance = MT_MAX_DEVICES.
  * "admin" — the operator's own dashboard identity. Effectively unlimited.

Legacy tier names from the retired paid plans ("personal", "guardian",
"enterprise", "sentinel") resolve to "free" so existing databases keep working
without a migration. This module is deliberately dependency-free (pure data +
helpers) so config, models, and routes can all import it without cycles.
"""

from typing import Optional

# Community device allowance default. The operator's MT_MAX_DEVICES overrides
# this; the default here is just what a fresh instance starts with.
FREE_DEVICE_LIMIT = 1

# Internal operator tier — never sold (there is nothing to sell), effectively
# unlimited so the dashboard can manage the whole fleet.
ADMIN_TIER = "admin"
ADMIN_DEVICE_LIMIT = 999

VALID_TIERS = {"free", ADMIN_TIER}

# Any value a database may still carry from the paid-plan era. resolve_tier()
# maps all of them (and anything unrecognised) to "free" rather than raising,
# so an old row can never lock a user out.
LEGACY_TIERS = {"personal", "guardian", "enterprise", "sentinel", "waari"}


def resolve_tier(tier: Optional[str]) -> str:
    """Normalize an arbitrary stored tier value to a known tier name.

    Unknown and legacy paid-tier values resolve to "free" — never to the
    admin tier — so a typo or stale value can't silently grant operator
    access.
    """
    value = (tier or "").strip().lower()
    return value if value in VALID_TIERS else "free"


def default_limits() -> dict:
    """Tier -> default device allowance (before operator overrides)."""
    return {"free": FREE_DEVICE_LIMIT, ADMIN_TIER: ADMIN_DEVICE_LIMIT}
