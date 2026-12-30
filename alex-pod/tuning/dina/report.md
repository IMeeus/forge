# Findings of dina

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | custom-1230 | 4aafc58f60 | 8 | 1 | 2 | 1 |

## Waiting for Alex

- **r1-2** (custom-1230 game 8, turn 30; debatable, engine, missing-rule, deck): Situation: dina's only creature was Witch of the Moors (5 mana), just cast. Choice: Eldritch Evolution, which sacrifices a creature to find a better one, sacrificed the Witch for Tendershoot Dryad. Result: two cards and 8 mana for one creature, and the Witch never did anything. Better: Wait until there is a smaller creature to sacrifice.
  - Option 1: As now (rule 13): sacrifice the least valuable creature that costs 3 mana or more, also when it is the only one. Gains the strong creature right away; costs a good card when only good ones are in play.
  - Option 2: Wait when the only creature to sacrifice costs 5 mana or more, unless it is about to die anyway. Gains card value; the strong creature comes later, or not at all when the game ends first.
  - Recommended: Option 2: Tendershoot Dryad is better than the Witch, but not better than both together a turn later.
- **r1-3** (custom-1230 game 5, turn 34; debatable, protection, wrong-rule, deck): Situation: in the turn of jace, dina had 23 life, he had 16 damage ready to attack with and she had nothing left to block with. Choice: three times she paid 2 life to Erebos to draw a card, down to 17 life. Result: the attack left her at 2, and Sauron, the Lidless Eye, which takes 2 life from each opponent, finished her a turn later. With the 6 life she would have survived that. Better: Don't pay life that the next attack can make us miss.
  - Option 1: As now (rule 16): draw as long as the next attack doesn't kill us, however little life is left after it. Gains three cards here; risks that any small damage after the attack is the end.
  - Option 2: Only pay when at least 5 life is left after everything the opponents can hit us with. Gains safety against small damage; costs cards in the turns where she is under pressure.
  - Recommended: Option 2: cards are worth little when we don't live to use them.

## Open

- **r1-1** (custom-1230 game 8, turn 40; big, blocking, missing-rule, deck): After Culling Ritual there were about ten mana before combat, but neither Dina (7) nor Smothering Abomination (4) was cast. At 18 life dina took 19 damage in the next turn and was out. Better: Cast a creature: one more blocker would have saved her.
- **r1-4** (custom-1230 game 3, turn 6; small, loose-cards, missing-rule, card, 2 times in 2 games): Culling the Weak stayed in hand from turn 6 to the end of the game. Better: Cast it when the extra mana pays for something big this turn, or discard it first.
  - Also: custom-1230 game 7, turn 30

## Time limits and crashes

- custom-1230: game 6, turn 40, thanos took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome
- custom-1230: game 7, turn 56, dina took 15 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.diesNextTurn < DinaBehavior.small < DinaBehavior.forOutlet
