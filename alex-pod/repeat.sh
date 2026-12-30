#!/bin/bash
# Do games repeat exactly? Plays each given game twice, side by side, and compares the full logs (after build.sh).
#   repeat.sh "2 3" pool=precons [more sim.sh options, such as decks=... or worker-flags=...]
cd "$(dirname "$0")"
numbers=$1; shift
run=repeat-$$
for n in $numbers; do for side in a b; do
  ./sim.sh log "name=$run-$side$n" "game=$n" "$@" > "results/$run-$side$n.txt" 2>&1 &
done; done
wait
status=0
for n in $numbers; do
  a=results/$run-a$n/game-$n.log b=results/$run-b$n/game-$n.log
  if [ ! -s "$a" ] || [ ! -s "$b" ]; then echo "game $n: NOT PLAYED, see results/$run-*$n"; status=1; continue; fi
  # The log's own line with the duration in real time always differs.
  if d=$(diff <(grep -v 'Match Duration' "$a") <(grep -v 'Match Duration' "$b")); then
    echo "game $n: identical, $(wc -l < "$a") lines, $(grep '^[0-9]' "results/$run-a$n.txt" | cut -f4-)"
  else echo "game $n: DIFFERENT from line $(echo "$d" | head -1) of $(wc -l < "$a")"; echo "$d" | head -5 | cut -c1-200; status=1; fi
done
exit $status
