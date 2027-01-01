#!/usr/bin/env python3
"""Aggregate raw_filter_sim.jsonl (20 Monte Carlo trials) into summary statistics.

Reads the JSONL written by FilterSim.kt and prints mean +/- std and the
observed range for each metric. Deterministic; no dependencies.
"""
import json
import math
import sys
from collections import defaultdict
from pathlib import Path

path = Path(__file__).with_name("raw_filter_sim.jsonl")
if len(sys.argv) > 1:
    path = Path(sys.argv[1])

groups = defaultdict(lambda: defaultdict(list))
for line in path.read_text().splitlines():
    line = line.strip()
    if not line.startswith("{"):
        continue
    row = json.loads(line)
    scenario = row["scenario"]
    for k, v in row.items():
        if k != "scenario":
            groups[scenario][k].append(float(v))


def mean(xs):
    return sum(xs) / len(xs)


def std(xs):
    m = mean(xs)
    return math.sqrt(sum((x - m) ** 2 for x in xs) / max(1, len(xs) - 1))


for scenario in sorted(groups):
    print(f"=== {scenario} (trials={len(next(iter(groups[scenario].values())))}) ===")
    for k in sorted(groups[scenario]):
        xs = groups[scenario][k]
        print(f"  {k:28s} mean={mean(xs):10.3f}  std={std(xs):9.3f}  min={min(xs):10.3f}  max={max(xs):10.3f}")
    print()
