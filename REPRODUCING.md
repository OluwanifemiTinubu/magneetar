# Reproducing the Magneetar Research Series

This checklist lets a reviewer follow the repository pin, the code citations,
the scripts, and the raw data behind Papers 0-4.

## What you need

- The Magneetar source repository, checked out at commit `badb11b9`
  (`badb11b92ece5eb91114f29fb816fc44a30ab92cc`).
- This research dossier (scripts, raw JSONL files, papers). It is published on
  branch `research` of https://github.com/OluwanifemiTinubu/magneetar, tag
  `research-r1`: run `git fetch origin research`, then
  `git checkout research` (or `git checkout research-r1`).
- Tools: Python 3 (standard library only for the models), bash, Java 21,
  the Gradle Kotlin compiler jars (cached under `~/.gradle`, or fetch them
  with a normal Gradle build), and `pdflatex` + `bibtex` for the PDFs.

## 1. Confirm the pin

```bash
cd /path/to/magneetar
git rev-parse HEAD          # must start with badb11b9
git status --short          # must be empty
```

The commit hash pins every `file:line` citation in the papers. A hash does not
change unless the history is rewritten. The history was rewritten on
2027-01-01 to remove AI attribution lines from commit messages. File trees did
not change. The old pin `d75afba` is now `badb11b9`.

## 2. Confirm the dossier files

Run from the dossier root:

```bash
sha256sum -c 00-provenance/SHA256SUMS.txt
```

Every line must say `OK`. The manifest covers the dossier only (papers,
scripts, evidence docs, raw output). Repo-side evidence (archived capacity
report, Gradle test XML, Jest/Pytest output) is cited by path at pin `badb11b9`
and is not hashed here.

```bash
./scripts/audit_claims.sh
```

The block `=== Drift / Tag Check ===` must list no lines. Exit code is 0.

## 3. Models (about 30 s total)

```bash
python3 01-power-and-cadence/scripts/cadence_energy_model.py
python3 03-control-plane-security/scripts/command_replay_model.py
```

- The cadence model prints the 11.12 %/day mixed day and the sensitivity rows.
- The replay model rewrites `03-control-plane-security/raw_command_replay.jsonl`.
  Its SHA-256 must stay `876a80237ce0d516170d5ca92ee12d127d3434d05622d65330944e29c941a17e`.

## 4. Filter simulation (Kotlin harness on the production filter)

```bash
export MAGNEETAR_REPO=/path/to/magneetar
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64   # any Java 21
bash 02-localization-estimation/scripts/sim/run_filter_sim.sh
```

- Writes `02-localization-estimation/scripts/raw_filter_sim.jsonl`.
  Its SHA-256 must stay `ad0eae12b92dd56703ff8f7cfed3c64255fb618e2d7cb29a47775d196a39de4a`
  (default seed and 20 trials).
- Optional: set `FILTER_SIM_OUT=/tmp/out.jsonl` to keep the default file
  untouched, or `FILTER_SIM_SEED=<int>` and `FILTER_SIM_TRIALS=<int>` to rerun
  another slice.

Seed sweep (5 seeds x 20 trials, 100 walk trials):

```bash
for s in 30000031 40000031 50000031 60000031 70000031; do
  FILTER_SIM_SEED=$s FILTER_SIM_OUT=/tmp/seed_$s.jsonl \
    bash 02-localization-estimation/scripts/sim/run_filter_sim.sh
done
```

- The archived sweep is `raw_filter_sim_seeds.jsonl`
  (SHA-256 `ea8b6db520fdfe0f6f6d15b722d6baa3414085fb4840d23ca441b07d1df39e0b`).
  Only scenario A rows are counted for the 19/100 lockout rate.

Summarise any JSONL:

```bash
python3 02-localization-estimation/scripts/analyse_filter_sim.py [file.jsonl]
```

## 5. Tests cited in the papers

From the Magneetar repository root (after `export JAVA_HOME`):

```bash
./gradlew testPlayDebugUnitTest --offline
```

- `AdaptiveCadenceTest` 14/14, `LocationFilterTest` 18/18,
  `RecentCommandTrackerTest` 8/8, `SmsCommandTest` 13/13 (JVM XML under
  `android-app/app/build/test-results/`).
- Backend and dashboard commands are listed in Paper 4 (Table 1). The backend
  count of 843 is a collection count; the full suite was not run.

## 6. Rebuild the PDFs

```bash
cd 05-outputs/papers && ./build_papers.sh
```

This writes the five PDFs in `05-outputs/papers/`.

## What cannot be reproduced here

- Field measurements that need the physical Samsung SM-A037F device: the 48 h
  battery run, filter NIS/whiteness traces, and the D1 cadence states. They are
  tagged `[PENDING]`.
- The PostgreSQL adapter routing/load test (`[PENDING]`). Parity tests exist
  and pass 4/4.
- Items marked `[PROJECTED]` are model outputs, not measurements.
