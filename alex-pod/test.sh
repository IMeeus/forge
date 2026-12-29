#!/bin/bash
# Run tests (after build.sh): the simulator's own, or the Forge test classes you name.
set -eo pipefail
. "$(dirname "$0")/env.sh"
if [ $# = 0 ]; then
  set -- $(cd "$ROOT/forge-gui-desktop/src/test/java" && ls forge/alexpod/*Test.java forge/ai/*StratTest.java forge/ai/Table*Test.java | sed 's#/#.#g; s#\.java$##')
fi
if ! (forge_java org.testng.TestNG -d "$(winpath "$POD/.tools/test-output")" -usedefaultlisteners false -listener org.testng.reporters.XMLReporter -testclass "$(IFS=,; echo "$*")"); then
  grep -A4 'status="FAIL"' "$POD/.tools/test-output/testng-results.xml" | grep -oE ' name="[^"]*"|CDATA.*'
  exit 1
fi
