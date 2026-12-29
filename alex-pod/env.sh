# Shared by the alex-pod scripts; source it. Java and Maven live in .tools, nothing is installed on the system.
POD=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ROOT=$(dirname "$POD")
winpath() { if command -v cygpath >/dev/null; then cygpath -m "$1"; else echo "$1"; fi; }
export JAVA_HOME=$(winpath "$POD/.tools/jdk")

# Run Java with Forge's compiled classes. Forge looks for its card data and settings in ../forge-gui, so it has to
# start in forge-gui-desktop; its own files go to .tools instead of the user's profile.
forge_java() {
  local data
  data=$(winpath "$POD/.tools/forge-data")
  printf 'userDir=%s/user\ncacheDir=%s/cache\n' "$data" "$data" > "$ROOT/forge-gui/forge.profile.properties"
  cd "$ROOT/forge-gui-desktop"
  "$JAVA_HOME/bin/java" "-Dalexpod.dir=$(winpath "$POD")" "-Dalexpod.version=$version" -Dstdout.encoding=UTF-8 -Djava.awt.headless=true \
    -cp "target/classes;target/test-classes;$(cat target/classpath.txt)" "$@"
}
