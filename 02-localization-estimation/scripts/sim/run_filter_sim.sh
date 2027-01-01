#!/usr/bin/env bash
# Compile and run FilterSim.kt against the production LocationFilter.kt (pin badb11b9).
# Requires the Gradle Kotlin compiler jars (offline) and Java 21.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
REPO="${MAGNEETAR_REPO:-$HOME/Projects/magneetar}"
FILTER="$REPO/android-app/app/src/main/java/com/magneetar/app/LocationFilter.kt"
J="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}/bin/java"
GRADLE="${GRADLE_CACHE:-$HOME/.gradle/caches/modules-2/files-2.1}"
if [ ! -f "$FILTER" ]; then
  echo "ERROR: LocationFilter.kt not found at $FILTER" >&2
  echo "Set MAGNEETAR_REPO to a checkout of magneetar at pin badb11b9." >&2
  exit 1
fi
if [ ! -x "$J" ]; then
  echo "ERROR: Java 21 not found at $J (set JAVA_HOME)." >&2
  exit 1
fi
if [ ! -d "$GRADLE" ]; then
  echo "ERROR: Gradle cache not found at $GRADLE (set GRADLE_CACHE)." >&2
  exit 1
fi

CP=$(find "$GRADLE/org.jetbrains.kotlin" "$GRADLE/org.jetbrains.kotlinx" \
         "$GRADLE/org.jetbrains.intellij.deps" "$GRADLE/org.jetbrains" \
         -name "*.jar" 2>/dev/null | grep -v sources | tr '\n' ':')
STDLIB=$(find "$GRADLE/org.jetbrains.kotlin/kotlin-stdlib" -name "kotlin-stdlib-2.0.21.jar" | head -1)
ANNOT=$(find "$GRADLE/org.jetbrains/annotations" -name "annotations-*.jar" | grep -v sources | head -1)

OUT="$HERE/out"
rm -rf "$OUT" && mkdir -p "$OUT"
"$J" -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -classpath "$CP" -d "$OUT" "$FILTER" "$HERE/FilterSim.kt" 2>&1 \
  | grep -v "^WARNING" | grep -i "error\|exception" || true

"$J" -cp "$OUT:$STDLIB:$ANNOT" FilterSimKt | tee "${FILTER_SIM_OUT:-$HERE/../raw_filter_sim.jsonl}"
