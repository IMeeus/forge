# Findings of dina

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | custom-1230 | 4aafc58f60 | 8 | 1 | 2 | 1 |

## Waiting for Alex

- **r1-2** (custom-1230 game 8, turn 30; debatable, engine, missing-rule, deck): Better: Wait until there is a smaller creature to sacrifice.
  - Situation: dina's only creature was Witch of the Moors, a strong 5-mana creature she had just cast. She held Eldritch Evolution: sacrifice a creature and find a better one, which goes straight into play.
  - Choice: She sacrificed the Witch and found Tendershoot Dryad.
  - Result: Two cards and 8 mana for one creature. The Witch never did anything.
  - Option 1: As now (rule 13): sacrifice the least valuable creature that costs 3 mana or more, also when it is the only one. Gains: The strong creature right away. Risks: A good card is lost whenever only good ones are in play.
  - Option 2: Wait when the only creature to sacrifice costs 5 mana or more, unless it is about to die anyway. Gains: Both creatures, when a smaller one comes along to sacrifice. Risks: The strong creature comes later, or never when the game ends first.
  - Recommended: Option 2: Tendershoot Dryad is better than the Witch, but not better than both together a turn later.
- **r1-3** (custom-1230 game 5, turn 34; debatable, protection, wrong-rule, deck): Better: Don't pay life that the next attack can make us miss.
  - Situation: It was jace's turn and dina had 23 life. jace had 16 damage ready to attack with, and her creatures could not block it because of Serra's Emissary. Some of her creatures had just died, and Erebos then lets her pay 2 life to draw a card.
  - Choice: She paid three times and drew three cards.
  - Result: The attack left her at 2 life. A turn later Sauron, the Lidless Eye took 2 life from each opponent and she was out. With the 6 life she would have survived that.
  - Option 1: As now (rule 16): draw as long as the next attack doesn't kill us, however little life is left after it. Gains: Three cards here. Risks: Any small damage after the attack is the end.
  - Option 2: Only pay when at least 5 life is left after everything the opponents can hit us with. Gains: Small damage after the attack no longer kills us. Risks: Fewer cards in the turns when she is under pressure.
  - Recommended: Option 2: cards are worth little when we don't live to use them.

## Open

- **r1-1** (custom-1230 game 8, turn 40; big, blocking, missing-rule, deck): After Culling Ritual there were about ten mana before combat, but neither Dina (7) nor Smothering Abomination (4) was cast. At 18 life dina took 19 damage in the next turn and was out. Better: Cast a creature: one more blocker would have saved her.
- **r1-4** (custom-1230 game 3, turn 6; small, loose-cards, missing-rule, card, 2 times in 2 games): Culling the Weak stayed in hand from turn 6 to the end of the game. Better: Cast it when the extra mana pays for something big this turn, or discard it first.
  - Also: custom-1230 game 7, turn 30

## Time limits and crashes

- custom-1230: game 6, turn 40, thanos took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome
- custom-1230: game 7, turn 56, dina took 15 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.diesNextTurn < DinaBehavior.small < DinaBehavior.forOutlet
