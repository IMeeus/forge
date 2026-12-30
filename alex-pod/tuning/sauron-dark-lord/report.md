# Findings of sauron-dark-lord

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | custom-1230 | 4aafc58f60 | 8 | 1 | 0 | 2 |

## Open

- **r1-2** (custom-1230 game 9, turn 13; small, mana, missing-rule, table, shared: holds-draw-when-short-of-lands): Borne Upon a Wind (2 mana, draws a card) stayed in hand from turn 5 to turn 21 while we were stuck on 3 lands. Ovika was discarded because the hand was full. Better: With few lands and none in hand, cast cheap cards that draw.
  - Noted: The table behavior find-lands now covers it, but on turn 13 there was no blue mana for it, so that turn was no mistake. Check the other turns
- **r1-3** (custom-1230 game 4, turn 35; small, graveyard, missing-rule, card): Too Greedily, Too Deep took Ran and Shaw (4 damage) from a graveyard instead of Venser (5 power), which would also have killed Tamiyo (toughness 5). Better: Count what the damage kills when choosing the creature.

## Fixed

- **r1-1** (custom-1230 game 2, turn 39; big, attacking, missing-rule, table, shared: attacks-who-cannot-lose, 2 times in 1 game): Monstrosity of the Lake had tapped every creature of the opponents. All attackers, 122 damage, went at dina, who had -32 life and Darksteel Angel (she can't lose the game), while jace had 32 life and thanos 13. On turn 43 the damage of Rakdos Joins Up, 79 in all, also went at dina. Better: Split the attack over jace and thanos: both are then out. A player who can't lose the game is attacked only when there is nobody else.
  - Also: custom-1230 game 2, turn 43
  - Fix: Table behavior skip-unbeatable: who can't lose the game is only attacked when nobody else is left, and never counts as a knockout

## Time limits and crashes

- custom-1230: game 7, turn 56, dina took 15 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.diesNextTurn < DinaBehavior.small < DinaBehavior.forOutlet
