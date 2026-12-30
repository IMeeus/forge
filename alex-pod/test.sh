#!/bin/bash
# Run tests (after build.sh). Spread over a few processes.
#   test.sh              all of our own
#   test.sh changed      those that the changes since the last commit call for: only a deck's own tests when nothing but
#                        its behavior changed, otherwise all of our own
#   test.sh class ...    the Forge test classes you name
set -eo pipefail
. "$(dirname "$0")/env.sh"
timed "test.sh $*"
tests=$ROOT/forge-gui-desktop/src/test/java

# Prints the test classes for the changed files, "all", or nothing.
tests_for() {
  local f deck found=
  while read -r f; do
    case "$f" in
      *.md|*.sh|*.mjs|*.json|*.txt|alex-pod/tuning/*|.claude/*|'') continue ;;
      */DeckBehavior.java|*/CardBehavior*.java|*/Table*Behavior*.java) echo all; return ;;
      forge-ai/src/main/java/forge/ai/*Behavior.java|forge-gui-desktop/src/test/java/forge/ai/*BehaviorTest.java) ;;
      forge-gui-desktop/src/test/java/forge/alexpod/*PositionTest.java) [ "$(basename "$f")" != TablePositionTest.java ] || { echo all; return; } ;;
      *) echo all; return ;;
    esac
    deck=$(basename "$f" .java); deck=${deck%Test}; [ "${deck%Position}" = "$deck" ] || deck=${deck%Position}Behavior
    # another deck may build on this one
    if grep -rlw "$deck" "$ROOT/forge-ai/src/main/java" "$ROOT/forge-gui-desktop/src/main/java" | grep -qvE "/($deck|DeckBehavior)\.java$" \
      || [ ! -e "$tests/forge/ai/${deck}Test.java" ]; then echo all; return; fi
    found="$found forge.ai.${deck}Test"
    if [ -e "$tests/forge/alexpod/${deck%Behavior}PositionTest.java" ]; then found="$found forge.alexpod.${deck%Behavior}PositionTest"; fi
  done
  [ -z "$found" ] || printf '%s\n' $found | sort -u
}

if [ $# = 0 ] || [ "$1" = changed ]; then
  node --test "$(winpath "$POD/findings.test.mjs")" > "$POD/.tools/findings-test.txt" 2>&1 || { cat "$POD/.tools/findings-test.txt"; exit 1; }
fi
if [ "$1" = changed ]; then
  set -- $(cd "$ROOT" && { git -c core.safecrlf=false diff HEAD --name-only; git ls-files -o --exclude-standard; } | tests_for)
  if [ $# = 0 ]; then echo "No change needs a test"; detail="none needed"; exit 0; fi
  echo "For the changed files: $*"
  [ "$1" != all ] || set --
fi
all=
if [ $# = 0 ]; then
  all=yes
  set -- $(cd "$tests" && ls forge/alexpod/*Test.java forge/ai/*BehaviorTest.java | sed 's#/#.#g; s#\.java$##')
fi
PROCESSES=${PROCESSES:-3}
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
seconds=$(($(date +%s) - timed_start))
echo "$total tests passed in $seconds s"
detail="${all:+all: }$total passed"
# Tests that become slow are worth a word, not a cut.
if [ -n "$all" ] && [ -s "$TIMES" ]; then
  last=$(awk -F'\t' '$4 == 0 && $6 ~ /^all: / {s = $3} END {print s}' "$TIMES")
  if [ -n "$last" ] && [ $((seconds * 4)) -gt $((last * 5)) ]; then echo "Slower than last time, when all tests took $last s"; fi
fi
exit $status
