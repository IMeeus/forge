# Findings of thanos

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | custom-1230 | 4aafc58f60 | 8 | 4 | 0 | 2 |

## Fixed

- **r1-1** (custom-1230 game 2, turn 41; big, attacking, missing-rule, table, shared: attacks-who-cannot-lose): dina had Darksteel Angel (she can't lose the game) and -276 life. All attackers went at her for 42 damage with double strike, while jace had 32 life and only tapped creatures. Better: Attack jace, which knocks him out. A player who can't lose the game is attacked only when there is nobody else.
  - Fix: Table behavior skip-unbeatable: who can't lose the game is only attacked when nobody else is left, and never counts as a knockout
- **r1-2** (custom-1230 game 1, turn 51; big, engine, missing-rule, table): thanos had 252 life and lost by drawing from an empty library. Doctor Octopus fills the hand to eight every turn, 6 cards were left, and jace could not lose because of Darksteel Angel. Hour of Revelation was in hand since turn 47. Better: Count the library: with few cards left, stop drawing. Hour of Revelation would have destroyed our own Doctor Octopus in time.
  - Fix: Table behavior save-library: nothing of our own takes cards when fewer than ten would be left. Rule 11: Doctor Octopus isn't cast with fewer than 20 cards in the library, and with fewer than 16 Hour of Revelation destroys him
- **r1-3** (custom-1230 game 4, turn 20; big, mana, missing-rule, card): With 3 lands in play and none in hand, Forbidden Alchemy took a nonland card and put Crumbling Necropolis and Birnin Zana Plaza in the graveyard. The next land came on turn 32. Better: Take a land when we have few lands and none in hand.
  - Fix: Table behavior find-lands: with at most five lands and none in hand we take a land from the cards we look at
- **r1-4** (custom-1230 game 4, turn 16; big, turn-order, missing-rule, table, shared: holds-draw-when-short-of-lands, 3 times in 1 game): Stock Up (3 mana, draws cards) stayed in hand from turn 4 to turn 36 while we were stuck on 3 lands. Rule 7 only covers instants. Better: With at most five lands and no land in hand, cast the cards that find lands first, sorceries too.
  - Also: custom-1230 game 4, turn 24; custom-1230 game 4, turn 28
  - Fix: Table behavior find-lands: with at most five lands and none in hand, spells that draw go before other spells. Thanos himself still goes first (rule 2), so the turn of the position is the same; in the whole game played again Stock Up came on turn 24 and found a land
- **r1-5** (custom-1230 game 3, turn 47; small, loose-cards, forge-bug, forge, 4 times in 2 games): The trigger of Spider-Man 2099 at the end of the turn did nothing: the AI failed to choose a target. Better: Deal the damage to an opponent or a creature.
  - Also: custom-1230 game 3, turn 50; custom-1230 game 1, turn 49; custom-1230 game 1, turn 51
  - Fix: Card: his damage goes to a player it knocks out, otherwise to a creature that matters, otherwise to the biggest threat
- **r1-6** (custom-1230 game 7, turn 25; small, loose-cards, missing-rule, card, 2 times in 2 games): Strength of Will stayed in hand from turn 25 to the end of the game, on turn 56. Better: Cast it when it saves a creature in combat or from a wipe, or discard it first.
  - Also: custom-1230 game 1, turn 46
  - Fix: Card: on our best creature that would die in combat or to a spell. Checked with rule tests; the turn of the position had no such moment

## Time limits and crashes

- custom-1230: game 6, turn 40, thanos took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome
- custom-1230: game 7, turn 56, dina took 15 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.diesNextTurn < DinaBehavior.small < DinaBehavior.forOutlet

## Tunings

The minutes of the scripts can overlap.

| Started | Minutes | Of the scripts |
|---|---|---|
| 2026-12-31 00:05:53 | not ended | `sim.sh turn` 4x 3.5, `build.sh` 5x 2.7, `test.sh` 4x 1.8, `sim.sh log` 1x 1.0 |
