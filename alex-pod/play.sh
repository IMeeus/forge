#!/bin/bash
# One game in Forge's own window against the AI as it plays in the simulator (after build.sh).
#   play.sh deck=elementals pool=precons            you play Elementals against three random decks of the pool
#   play.sh watch [deck=elementals] pool=precons    four AI players; deck= is sure to be one of them
# The log goes to results/played/.
# The game runs from its own copy of the last build, in .tools/play-builds/, so building during a game is fine.
set -eo pipefail
. "$(dirname "$0")/env.sh"
builds=$POD/.tools/play-builds
stamp=$POD/.tools/full-build

# Is a full build busy? One that started over 5 minutes ago was killed.
busy() {
  local since
  since=$(stat -c %Y "$stamp.new" 2>/dev/null) && [ $(($(date +%s) - since)) -lt 300 ]
}
# Which build is there now; empty when the last full build did not finish.
build_id() {
  if [ -e "$stamp" ] && [ ! -e "$stamp.new" ] && [ ! -e "$stamp.failed" ]; then
    echo "$(stat -c %Y "$stamp")-$(stat -c %Y "$QUICK" 2>/dev/null || echo full)"
  fi
}
# Copies build $1 to the folder $2: one jar per class folder, in the order of the class path.
copy_build() {
  local desktop=$ROOT/forge-gui-desktop dir pid libs i=0 pids=() own=
  mkdir -p "$2" && libs=$(tr -d '\r' < "$desktop/target/classpath.txt" | tr ';' '\n') || return 1
  while read -r dir; do
    [ -d "$dir" ] || continue
    "$JAVA_HOME/bin/jar" -c -0 -f "$(winpath "$2/$i.jar")" -C "$(winpath "$dir")" . & pids+=($!)
    own="$own$(winpath "$builds/$1/$i.jar");"
    i=$((i + 1))
  done < <(printf '%s\n' "$QUICK" "$desktop/target/classes" "$desktop/target/test-classes"; grep -v '\.jar$' <<< "$libs")
  for pid in "${pids[@]}"; do wait "$pid" || return 1; done
  set_version
  echo "$version" > "$2/version.txt"
  echo "$own$(grep '\.jar$' <<< "$libs" | paste -sd ';')" > "$2/classpath.txt"
}

mkdir -p "$builds"
new=$builds/new-$$
trap 'rm -rf "$new"' EXIT
while true; do
  if busy; then
    echo "A build is running; the game starts when it is done."
    while busy; do sleep 1; done
  fi
  id=$(build_id)
  if [ -z "$id" ] || [ -e "$builds/$id/classpath.txt" ]; then break; fi
  copied=yes
  copy_build "$id" "$new" 2> "$POD/.tools/play-copy.log" || copied=
  # A build that started or ended meanwhile makes the copy a mix of two: once more.
  if [ "$(build_id)" != "$id" ]; then rm -rf "$new"; continue; fi
  if [ -n "$copied" ]; then mv "$new" "$builds/$id"; else echo "Copying the build failed, see .tools/play-copy.log."; id=; fi
  break
done
if [ -z "$id" ]; then
  id=$(ls -t "$builds" | grep -v '^new-' | head -1 || true)
  [ -n "$id" ] || { echo "There is no finished build to play. Run build.sh first."; exit 1; }
  echo "The last build can't be used: playing the copy of an earlier one, $(cat "$builds/$id/version.txt")."
fi
# Windows doesn't delete a jar that a running game uses, so the copy of that game stays.
for old in "$builds"/[0-9]*; do
  if [ "$old" != "$builds/$id" ] && rm -f "$old/0.jar" 2>/dev/null; then rm -rf "$old"; fi
done
version=$(cat "$builds/$id/version.txt")
play_classpath=$(cat "$builds/$id/classpath.txt")

headless=false
# The --add-opens are those Forge's own launcher uses.
opens=$(grep -o '<addopen.java.args>[^<]*' "$ROOT/forge-gui-desktop/pom.xml" | cut -d'>' -f2)
forge_java -Xmx4096m -Xss8m -Dio.netty.tryReflectionSetAccessible=true -Dfile.encoding=UTF-8 $opens forge.alexpod.TablePlay "$@"
