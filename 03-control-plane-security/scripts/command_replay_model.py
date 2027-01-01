#!/usr/bin/env python3
"""Command replay model for the Magneetar control plane (R1 revision).

Models the real constants from pin 946b9ace (the Gap 1 + Gap 2 fix):
  - poll interval P = 30 s (WAIT_BETWEEN_COMMANDS_MS = 30_000L,
    TrackingService.kt)
  - tracker retention R = 1500 min (24 h maximum TTL + 1 h margin,
    RecentCommandTracker.kt:111-114); the pre-fix value was 60 min
  - the tracker check now sits inside TrackingService.handleCommand
    (TrackingService.kt:2160) and in the FCM path
    (MagneetarMessagingService.kt:197), so every channel shares the guard
  - poll TTL: 5 min (wipe/lock/alarm), 30 min (capture/location/burst/ping),
    24 h (lost_mode)  (server/routes/dashboard_commands.py:86-89)
  - ack loss probability p per attempt (independent)
  - server re-delivers a pending command on EVERY poll until ack or expiry

Policies compared:
  A) no_tracker: the device re-executes on each poll until an ack is accepted
     or the command expires.
  B) tracker_sticky: hypothetical tracker that writes the record only at
     execution time (never re-dates it on a re-ack). A record lapses R after
     the execution, even while polls continue. This is the conservative
     no-refresh bound used in the R1 draft.
  C) tracker_refresh: ACTUAL code path. `ackCommand` calls `remember(id,
     status)` before every network attempt (TrackingService.kt:2384), and
     `remember` overwrites the timestamp (RecentCommandTracker.kt:60-64;
     pinned by RecentCommandTrackerTest `re-remembering refreshes the
     window`). With continuous 30 s polling the record is re-dated on every
     poll, so it never lapses while the device polls; a lost ack causes a
     re-ack, not a re-execution. Expected executions are 1 for every class.
  D) tracker_refresh_sparse: actual refresh policy with a poll gap
     G = 1501 min (> R = 1500 min). G also exceeds the 1440 min maximum TTL,
     so the command expires before the next poll: 1 execution everywhere.
  E) tracker_refresh_prefix_gap: HISTORICAL pre-fix scenario (badb11b9,
     R = 60 min, G = 61 min) kept as reproducible evidence for Gap 1:
     lost_mode executes up to 24 times in 24 h at p = 1. [SUPERSEDED by the
     R = 1500 min fix; the current code cannot produce it].

Produces exact expected-execution counts (analytic) and a Monte Carlo check.
Writes one JSON record per (policy, TTL, p) cell to
03-control-plane-security/raw_command_replay.jsonl.
Run: python3 03-control-plane-security/scripts/command_replay_model.py
"""
import json
import math
import random
from pathlib import Path

POLL_S = 30
POLLS_PER_MIN = 60 // POLL_S
RETENTION_MIN = 1500  # 24 h max TTL + 1 h margin (RecentCommandTracker.kt:111-114)
GAP_MIN = 1501  # sparse poll gap > fixed retention (scenario D)
PRE_FIX_RETENTION_MIN = 60  # badb11b9, scenario E
PRE_FIX_GAP_MIN = 61  # badb11b9, scenario E

# command -> poll TTL in minutes (server/routes/dashboard_commands.py:86-89)
TTL_MIN = {
    "wipe/lock/alarm": 5,
    "capture/location/burst": 30,
    "lost_mode": 24 * 60,
}
POLICIES = (
    "no_tracker",
    "tracker_sticky",
    "tracker_refresh",
    "tracker_refresh_sparse",
    "tracker_refresh_prefix_gap",
)
SPARSE_POLICIES = ("tracker_refresh_sparse", "tracker_refresh_prefix_gap")


def expected_executions_no_tracker(ttl_min: int, p_loss: float) -> float:
    """Analytic expected executions without a tracker.

    A command is delivered and executed at each poll until an ack succeeds
    (prob 1-p per attempt) or the command expires at ttl_min.
    """
    n = ttl_min * POLLS_PER_MIN  # max polls inside the TTL
    total = 0.0
    for k in range(n):
        total += p_loss ** k
    return total


def expected_executions_sticky(ttl_min: int, p_loss: float) -> float:
    """Analytic bound for a tracker that does NOT refresh on re-ack.

    First execution at poll 1. Each later poll re-acks (prob 1-p) but does
    NOT execute while the record is inside retention. If all acks fail for
    RETENTION_MIN, the record expires and the next poll re-executes.
    """
    polls_per_retention = RETENTION_MIN * POLLS_PER_MIN
    p_still_pending = p_loss ** polls_per_retention
    windows = math.ceil(ttl_min / RETENTION_MIN)
    if ttl_min <= RETENTION_MIN:
        return 1.0
    total = 0.0
    for k in range(windows):
        if k == 0 or k * RETENTION_MIN < ttl_min:
            total += p_still_pending ** k
    return total


def expected_executions_refresh_continuous(ttl_min: int, p_loss: float) -> float:
    """Analytic result for the actual refresh policy with continuous polling.

    The record is re-dated on every poll's re-ack, so it never lapses while
    the device polls. Exactly one execution, for every TTL and every p.
    """
    return 1.0


def expected_executions_refresh_sparse(
    ttl_min: int,
    p_loss: float,
    gap_min: int = GAP_MIN,
    retention_min: int = RETENTION_MIN,
) -> float:
    """Analytic result for refresh policy when polls are gap_min apart.

    A later poll re-executes only if the record is older than R, i.e. if
    gap_min > retention_min. When gap_min <= R every poll is a re-ack, so the
    result is 1. Otherwise the first poll executes at t=0 and each later poll
    inside the TTL re-executes: K+1 polls with K = floor(ttl_min / gap_min),
    and expected executions are sum_{k=0}^{K} p^k. With the fixed retention
    (R = 1500 min, G = 1501 min) the gap exceeds the 1440 min max TTL, so
    K = 0 and the result is 1 for every class.
    """
    if gap_min <= retention_min:
        return 1.0
    k_max = ttl_min // gap_min
    return sum(p_loss ** k for k in range(k_max + 1))


def analytic(policy: str, ttl_min: int, p_loss: float) -> float:
    if policy == "no_tracker":
        return expected_executions_no_tracker(ttl_min, p_loss)
    if policy == "tracker_sticky":
        return expected_executions_sticky(ttl_min, p_loss)
    if policy == "tracker_refresh":
        return expected_executions_refresh_continuous(ttl_min, p_loss)
    if policy == "tracker_refresh_sparse":
        return expected_executions_refresh_sparse(ttl_min, p_loss)
    if policy == "tracker_refresh_prefix_gap":
        return expected_executions_refresh_sparse(
            ttl_min, p_loss, PRE_FIX_GAP_MIN, PRE_FIX_RETENTION_MIN
        )
    raise ValueError(policy)


def monte_carlo(
    ttl_min: int,
    p_loss: float,
    policy: str,
    trials: int = 20_000,
    seed: int = 20261231,
):
    """Literal poll-by-poll simulation of one policy cell.

    Returns (mean_executions, max_executions, histogram).
    """
    rng = random.Random(seed)
    if policy == "tracker_refresh_sparse":
        gap_min, retention_min = float(GAP_MIN), RETENTION_MIN
    elif policy == "tracker_refresh_prefix_gap":
        gap_min, retention_min = float(PRE_FIX_GAP_MIN), PRE_FIX_RETENTION_MIN
    else:
        gap_min, retention_min = 0.5, RETENTION_MIN
    if policy in ("tracker_refresh",) + SPARSE_POLICIES:
        poll_times = []
        t = 0.0
        while t < ttl_min:
            poll_times.append(t)
            t += gap_min
    else:
        poll_times = [(k * POLL_S) / 60.0 for k in range(ttl_min * POLLS_PER_MIN)]

    total_exec = 0
    max_exec = 0
    hist = {}
    for _ in range(trials):
        execs = 0
        pending = True
        remembered = False
        last_record_min = 0.0
        for t_min in poll_times:
            if not pending:
                break
            if policy == "no_tracker":
                execute = True
            else:
                inside_retention = remembered and (t_min - last_record_min) < retention_min
                execute = not inside_retention
            if execute:
                execs += 1
                remembered = True
                last_record_min = t_min
            elif policy in ("tracker_refresh",) + SPARSE_POLICIES:
                # re-ack path: ackCommand -> remember() refreshes the timestamp
                last_record_min = t_min
            # ack attempt after execution/re-ack
            if p_loss == 0.0:
                pending = False
            elif p_loss == 1.0:
                pass
            elif rng.random() >= p_loss:
                pending = False
        total_exec += execs
        max_exec = max(max_exec, execs)
        hist[execs] = hist.get(execs, 0) + 1
    return total_exec / trials, max_exec, hist


def fmt(x):
    return f"{x:.3f}"


def main():
    trials = 20_000
    seed = 20261231
    out_path = Path(__file__).resolve().parent.parent / "raw_command_replay.jsonl"
    rows = []

    print("Command replay model — pin 946b9ace (poll 30 s, retention 1500 min)")
    print(f"Monte Carlo: {trials} trials per cell, seed {seed}, independent ack loss")
    print(f"Policies: {', '.join(POLICIES)}")
    print(f"Sparse poll gap (policy tracker_refresh_sparse): {GAP_MIN} min (R = {RETENTION_MIN} min)")
    print(
        f"Pre-fix Gap 1 scenario (policy tracker_refresh_prefix_gap, SUPERSEDED): "
        f"R = {PRE_FIX_RETENTION_MIN} min, gap = {PRE_FIX_GAP_MIN} min"
    )
    print()
    header = "| TTL | p | policy | analytic | MC mean | MC max |"
    print(header)
    print("| --- | --- | --- | --- | --- | --- |")
    for name, ttl in TTL_MIN.items():
        for p in (0.1, 0.5, 1.0):
            for policy in POLICIES:
                a = analytic(policy, ttl, p)
                mc, mx, hist = monte_carlo(ttl, p, policy, trials=trials, seed=seed)
                print(
                    f"| {name} ({ttl} min) | {p:.1f} | {policy} | {fmt(a)} | "
                    f"{fmt(mc)} | {mx} |"
                )
                gap_for_policy = (
                    GAP_MIN
                    if policy == "tracker_refresh_sparse"
                    else (PRE_FIX_GAP_MIN if policy == "tracker_refresh_prefix_gap" else 0.5)
                )
                rows.append(
                    {
                        "pin": "946b9ace",
                        "ttl_class": name,
                        "ttl_min": ttl,
                        "p_loss": p,
                        "policy": policy,
                        "poll_gap_min": gap_for_policy,
                        "retention_min": (
                            PRE_FIX_RETENTION_MIN
                            if policy == "tracker_refresh_prefix_gap"
                            else RETENTION_MIN
                        ),
                        "trials": trials,
                        "seed": seed,
                        "analytic": round(a, 6),
                        "mc_mean": round(mc, 6),
                        "mc_max": mx,
                        "histogram": {str(k): v for k, v in sorted(hist.items())},
                    }
                )
    out_path.write_text("\n".join(json.dumps(r, sort_keys=True) for r in rows) + "\n")
    print()
    print(f"Wrote {len(rows)} cells to {out_path}")

    print()
    print("Key numbers:")
    for name, ttl in TTL_MIN.items():
        for p in (0.1, 0.5, 1.0):
            no = analytic("no_tracker", ttl, p)
            sticky = analytic("tracker_sticky", ttl, p)
            actual = analytic("tracker_refresh", ttl, p)
            sparse = analytic("tracker_refresh_sparse", ttl, p)
            prefix = analytic("tracker_refresh_prefix_gap", ttl, p)
            print(
                f"  {name}, p={p}: no-tracker {no:.2f}, sticky {sticky:.2f}, "
                f"refresh-continuous {actual:.2f}, gap-1501min {sparse:.2f}, "
                f"pre-fix-61min-gap (R=60, SUPERSEDED) {prefix:.2f}"
            )
    print()
    print("Invariant (fixed code, 946b9ace): R = 1500 min >= max TTL = 1440 min.")
    print("Any poll gap smaller than a command's TTL is also smaller than R, so the")
    print("record cannot lapse while the command is pending. A poll gap larger than")
    print("R also exceeds the max TTL, so the command has expired before the next")
    print("poll. Result: 1 execution for every class, every ack-loss rate, and")
    print("every poll pattern. The pre-fix 24-execution lost_mode case needs a")
    print("60-min retention (badb11b9) and a 61-min poll gap.")


if __name__ == "__main__":
    main()
