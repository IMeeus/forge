# Shared by the alex-pod scripts; source it. Java and Maven live in .tools, nothing is installed on the system.
POD=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ROOT=$(dirname "$POD")
# Classes of build.sh quick; they go before those of the full build, which empties this folder.
QUICK=$POD/.tools/quick-classes
TIMES=$POD/.tools/times.tsv
winpath() { if command -v cygpath >/dev/null; then cygpath -m "$1"; else echo "$1"; fi; }
export JAVA_HOME=$(winpath "$POD/.tools/jdk")

# The code a game is played with: the commit, and a mark of the changes since.
set_version() {
  local changes
  version=$(git -C "$ROOT" rev-parse --short HEAD)
  changes=$(cd "$ROOT" && { git diff HEAD -- 'forge-*' alex-pod/decks alex-pod/styles; git ls-files -o --exclude-standard -- 'forge-*' alex-pod/decks alex-pod/styles | while read -r f; do echo "$f"; cat "$f"; done; })
  [ -z "$changes" ] || version="$version+changes-$(printf %s "$changes" | sha1sum | cut -c1-8)"
}

# Writes down when a command started and ended and how it went, in .tools/times.tsv: for the times of a tuning.
# A script can set detail to say more than its exit status.
timed() {
  timed_command=$1 timed_start=$(date +%s) detail=
  trap 'write_time $?' EXIT
}
write_time() {
  local end; end=$(date +%s)
  [ -s "$TIMES" ] || printf 'start\tend\tseconds\tstatus\tcommand\tdetail\n' > "$TIMES"
  printf '%s\t%s\t%s\t%s\t%s\t%s\n' "$(date -d "@$timed_start" +%FT%T)" "$(date -d "@$end" +%FT%T)" $((end - timed_start)) "$1" "$timed_command" "$detail" >> "$TIMES"
}

# Run Java with Forge's compiled classes, or those in play_classpath. Forge looks for its card data and settings in ../forge-gui, so it has to
# start in forge-gui-desktop; its own files go to .tools instead of the user's profile.
forge_java() {
  local data
  data=$(winpath "$POD/.tools/forge-data")
  printf 'userDir=%s/user\ncacheDir=%s/cache\n' "$data" "$data" > "$ROOT/forge-gui/forge.profile.properties"
  cd "$ROOT/forge-gui-desktop"
  "$JAVA_HOME/bin/java" "-Dalexpod.dir=$(winpath "$POD")" "-Dalexpod.version=$version" -Dstdout.encoding=UTF-8 -Djava.awt.headless=${headless:-true} \
    -cp "${play_classpath:-$(winpath "$QUICK");target/classes;target/test-classes;$(cat target/classpath.txt)}" "$@"
}
