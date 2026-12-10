"""
Device Allowance Domain

Owns: enforcement of the operator-configured device allowance, and the events
      emitted when an account reaches it.

Magneetar is free software (AGPL-3.0): this domain deliberately has no
billing, subscriptions, or paid tiers. A device allowance is an instance
setting (MT_MAX_DEVICES), not something a user can buy.

Domain Events Published:
  - device_limit_reached   {user_id, current_count, max_allowed}
"""
