#!/bin/bash
# Run tests (after build.sh): the simulator's own, or the Forge test classes you name. Spread over a few processes.
#   test.sh [class ...]
set -eo pipefail
. "$(dirname "$0")/env.sh"
if [ $# = 0 ]; then
  set -- $(cd "$ROOT/forge-gui-desktop/src/test/java" && ls forge/alexpod/*Test.java forge/ai/*BehaviorTest.java | sed 's#/#.#g; s#\.java$##')
fi
PROCESSES=${PROCESSES:-4}
out=$POD/.tools/test-output
groups=() pids=()
i=0; for c in "$@"; do g=$((i++ % PROCESSES)); groups[g]="${groups[g]:+${groups[g]},}$c"; done
# A result of an earlier run must not be counted.
rm -f "$out"/part-*/testng-results.xml
for g in "${!groups[@]}"; do
  mkdir -p "$out/part-$g"
  (forge_java org.testng.TestNG -d "$(winpath "$out/part-$g")" -usedefaultlisteners false -listener org.testng.reporters.XMLReporter \
    -testclass "${groups[g]}") > "$out/part-$g/output.txt" 2>&1 &
  pids+=($!)
done
status=0
for p in "${pids[@]}"; do wait "$p" || status=1; done
total=0
for g in "${!groups[@]}"; do
  xml=$out/part-$g/testng-results.xml
  if [ ! -s "$xml" ]; then echo "NOT RUN: ${groups[g]}"; tail -20 "$out/part-$g/output.txt"; status=1; continue; fi
  n=$(grep -oE '<testng-results[^>]*' "$xml" | grep -oE 'passed="[0-9]+"' | grep -oE '[0-9]+'); total=$((total + n))
  grep -A4 'status="FAIL"' "$xml" | grep -oE ' name="[^"]*"|CDATA.*' || true
done
echo "$total tests passed"
exit $status
