#!/bin/bash
# Run tests (after build.sh): the simulator's own, or the Forge test classes you name.
set -eo pipefail
. "$(dirname "$0")/env.sh"
if [ $# = 0 ]; then
  set -- $(cd "$ROOT/forge-gui-desktop/src/test/java" && ls forge/alexpod/*Test.java | sed 's#/#.#g; s#\.java$##')
fi
forge_java org.testng.TestNG -d "$(winpath "$POD/.tools/test-output")" -usedefaultlisteners false -testclass "$(IFS=,; echo "$*")"
