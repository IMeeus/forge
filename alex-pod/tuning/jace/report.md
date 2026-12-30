# Findings of jace

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | custom-1230 | 4aafc58f60 | 8 | 0 | 1 | 5 |
| 2 | 2026-12-31 | thanos-1231 | 05045fbeb5 | 0 | 1 | 0 | 0 |

## Waiting for Alex

- **r1-1** (custom-1230 game 7, turn 47; debatable, protection, missing-rule, deck): Better: Keep part of the mana for blockers when we have none and little life.
  - Situation: jace had 9 life, 11 lands and an empty board. dina had just cast Blossoming Bogbeast, which makes her whole team bigger when it attacks, and Pawn of Ulamog. The others had no creatures.
  - Choice: Return to the Light Realms brought back two planeswalkers and his mana rocks. The mana that was left went to a third planeswalker, Vraska. Secure the Wastes, a 1/1 blocker for each mana, stayed in hand.
  - Result: dina attacked jace himself for 13 damage. He was out, with three planeswalkers in play.
  - Option 1: As now: every planeswalker is cast as soon as possible. Gains: The most cards and power when nobody attacks him. Risks: He can be out at once, because planeswalkers don't block.
  - Option 2: At 10 life or less and without a creature, blockers go before the next planeswalker. Gains: He survives a turn like this one. Risks: That planeswalker starts a turn later.
  - Recommended: Option 2: with this little life one attack decides the game, and Vraska can also come a turn later.

## Open

- **r2-1** (thanos-1231 game 0, turn 37; big, loose-cards, missing-rule, table, 2 times in 2 games): dina had Gideon the Oathless: each creature that enters on jace's side costs him 1 life. At 17 life he cast Secure the Wastes for ten Warriors and fell to 7, and in his own next turn he played on until he was dead. In game 4, at 3 life, he cast his commander into The Frightful Four, which costs a player the mana value of the first noncreature spell, and died. Better: Count what the opponents' permanents make a spell or ability cost in life, and never pay the last of it.
  - Also: thanos-1231 game 4, turn 37
- **r1-3** (custom-1230 game 4, turn 21; small, removal, missing-rule, card, shared: targets-ward-it-does-not-pay, 2 times in 2 games): Venser targeted Sauron, whose ward we did not pay, so the ability was countered. Better: Choose a target without a ward that we can't or won't pay.
  - Also: custom-1230 game 5, turn 36
- **r1-4** (custom-1230 game 4, turn 37; small, wipes, missing-rule, card, 2 times in 2 games): Martial Coup was cast for X=4: four tokens and no wipe, with Serra's Emissary, The Ur-Sphinx and Archon of Cruelty in hand. Ozai took the tokens with Insurrection a turn later. Better: Cast Martial Coup for at least X=5, or cast something else.
  - Also: custom-1230 game 6, turn 22
- **r1-2** (custom-1230 game 0, turn 17; small, wipes, missing-rule, card): Ruinous Ultimatum was cast for only two creatures, a mana rock and an enchantment, with Serra's Emissary in hand. Better: Keep it for a bigger board and cast Serra's Emissary.
- **r1-5** (custom-1230 game 9, turn 9; small, removal, wrong-rule, table): Swords to Plowshares went on Firebending Student (1/2) in the third round, because removal may be used on anything with a full hand. Better: Keep it for a creature that matters.

## Fixed

- **r1-6** (custom-1230 game 2, turn 38; small, attacking, missing-rule, table, shared: attacks-who-cannot-lose, 2 times in 1 game): Tamiyo and Avacyn attacked dina at -4 life, who had Darksteel Angel and can't lose the game. The same with a Shark on turn 43. Better: Attack a player who can lose.
  - Also: custom-1230 game 2, turn 43
  - Fix: Table behavior skip-unbeatable: who can't lose the game is only attacked when nobody else is left, and never counts as a knockout

## Time limits and crashes

- custom-1230: game 6, turn 40, thanos took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome
- custom-1230: game 7, turn 56, dina took 15 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.diesNextTurn < DinaBehavior.small < DinaBehavior.forOutlet
