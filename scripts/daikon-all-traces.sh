#!/usr/bin/env bash
# Runs Daikon over every collected trace at once: manual tests, Randoop,
# EvoSuite and the CLI fuzzer (FuzzerCLI plus the five seeded games used by
# scripts/daikon-evosuite-fuzzer.sh).
# Requires Java 11+ (Daikon). It does not regenerate the traces; run the
# commands from RUN.md / the scripts in this directory first.
set -euo pipefail
cd "$(dirname "$0")/.."

OUT=daikon-invariants
TRACES=(
  daikon-traces/ConsoleLauncherManual.dtrace.gz
  daikon-traces/ConsoleLauncherRandoop.dtrace.gz
  daikon-traces/evosuite.dtrace.gz
  daikon-traces/fuzzer1.dtrace.gz
  daikon-traces/fuzzer2.dtrace.gz
  daikon-traces/fuzzer3.dtrace.gz
  daikon-traces/fuzzer4.dtrace.gz
  daikon-traces/fuzzer5.dtrace.gz
  daikon-traces/FuzzerCLI.dtrace.gz
)

for t in "${TRACES[@]}"; do
  if [[ ! -f "$t" ]]; then
    echo "Missing trace: $t" >&2
    echo "Generate the traces with RUN.md (manual, Randoop, FuzzerCLI)," >&2
    echo "scripts/daikon-evosuite.sh and scripts/daikon-evosuite-fuzzer.sh." >&2
    exit 1
  fi
done

mkdir -p "$OUT"
java -Xmx4g -cp lib/daikon.jar daikon.Daikon \
  -o "$OUT/ConsoleLauncherAllTraces.inv.gz" \
  "${TRACES[@]}" \
  > "$OUT/daikon-output-all-traces.txt"
echo "Invariants written to $OUT/daikon-output-all-traces.txt"
