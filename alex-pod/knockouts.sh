#!/bin/bash
# When were players knocked out by combat damage in a run played with logs=yes? Prints each case with the number of
# turns the attacker had had, and marks those before turn 8.
#   knockouts.sh NAME [turn=8]
cd "$(dirname "$0")/results/$1" || exit 1
for f in game-*.log; do awk -v f="$f" -v early="${2:-8}" '
  /^Turn: Turn /           { match($0, /\(.*\)/); p = substr($0, RSTART + 1, RLENGTH - 2); n[p]++; hit = 0 }
  /^Combat: .* assigned /  { attack = $0 }
  /^Damage: .*combat damage to / { hit = 1; next }
  hit && /^Life: Life: .* > -?[0-9]+/ { if ($NF <= 0 && !($3 in out)) { out[$3] = 1; total++
      left = 4 - total; print (n[p] < early && left > 1 ? "EARLY " : "      ") f ": " p " knocked out " $3 " on its turn " n[p] " (" $0 ")"
      if (n[p] < early && left > 1) print "        " substr(attack, 1, 250) }; next }
  /^(Phase|Combat|Add To)/ { hit = 0 }' "$f"; done
