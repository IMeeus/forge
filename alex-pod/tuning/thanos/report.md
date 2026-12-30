# Findings of thanos

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | custom-1230 | 4aafc58f60 | 8 | 4 | 0 | 2 |
| 2 | 2026-12-31 | thanos-1231 | 05045fbeb5 | 10 | 4 | 1 | 3 |

## Waiting for Alex

- **r2-8** (thanos-1231 game 8, turn 27; debatable, commander, missing-rule, deck): Better: Trade him only when his ability is used and we can pay for him again next turn.
  - Situation: Thanos was a 6/6 with deathtouch and lifelink, and his ability, which destroys half of all creatures, was used: it works once for each time he is cast. ozai had 29 life and one untapped creature, Avatar Roku (6/6). We had 40 life, seven lands and no other creature.
  - Choice: Thanos attacked ozai alone, although Roku could block and kill him.
  - Result: Roku blocked and both died. We gained 6 life. Thanos cost 5 mana from then on and was not cast again before we lost on turn 35.
  - Option 1: As now: he may attack into a creature that can trade with him. Gains: He takes a strong creature along, gains life, and comes back with a fresh ability. Risks: He costs 2 more each time, and until he is back we have no blocker with deathtouch.
  - Option 2: He attacks into such a trade only when his ability is used and we can pay for him again next turn. Gains: The trade becomes a way to use his ability twice. Risks: He stays home more often, so he deals less damage.
  - Option 3: He never attacks where a blocker can kill him. Gains: He stays as a blocker that nobody likes to attack into. Risks: With his ability used he does little else for the rest of the game.
  - Recommended: The second option: his ability is the best thing he does, and dying is the only way to get it back.

## Open

- **r1-4** (custom-1230 game 4, turn 16; big, turn-order, missing-rule, table, shared: holds-draw-when-short-of-lands, 5 times in 2 games): Stock Up (3 mana, draws cards) stayed in hand from turn 4 to turn 36 while we were stuck on 3 lands. Rule 7 only covers instants. Better: With at most five lands and no land in hand, cast the cards that find lands first, sorceries too.
  - Also: custom-1230 game 4, turn 24; custom-1230 game 4, turn 28; thanos-1231 game 6, turn 21 (Now with Stargaze: it stayed in hand the whole game, also on turns 21 and 29 with three or four lands and no land in hand. The new rule skips spells with X, and the rule of the card waits for X=3.); thanos-1231 game 6, turn 29
  - Noted: Table behavior find-lands: with at most five lands and none in hand, spells that draw go before other spells. Thanos himself still goes first (rule 2), so the turn of the position is the same; in the whole game played again Stock Up came on turn 24 and found a land
- **r2-1** (thanos-1231 game 0, turn 26; big, wipes, wrong-rule, card, 2 times in 2 games): Improvisation Capstone exiled Hour of Revelation, which could be cast for free, and it was not. jace had The Ur-Sphinx, Archfiend of Despair, Nissa and his commander; we had only Spider-Woman and Chromatic Lantern. On turn 29 of game 7 the free Austere Command of Power Pack was not cast either, while we had no permanent but lands and the others had four big creatures. Our rule for free spells allows Hour of Revelation here, but Forge decides after it and said no; Austere Command it never allows. Better: Cast a wipe that costs nothing when it takes clearly more from the others than from us, also in our upkeep.
  - Also: thanos-1231 game 7, turn 29
- **r2-2** (thanos-1231 game 1, turn 34; big, turn-order, missing-rule, card): Emeritus of Ideation was prepared: we could cast Ancestral Recall (one blue mana, draws three cards). Hour of Revelation was cast first and destroyed Emeritus, with three lands left untapped. The three cards were never drawn. Better: Cast the prepared spell before the wipe that destroys its creature.
- **r2-3** (thanos-1231 game 3, turn 21; big, removal, missing-rule, table, shared: targets-ward-it-does-not-pay): The Coming of Galactus (5 mana) targeted Sauron, the Dark Lord, whose ward asks for a legendary creature or artifact. We did not pay, so nothing was destroyed. Ozai, the Phoenix King (7/7) had no ward. Better: Choose the best target whose ward we will pay, here Ozai.
- **r2-4** (thanos-1231 game 6, turn 39; big, mana, wrong-rule, table): With 18 life, seven lands and no creatures we cast Timeless Lotus and a Talisman, because mana rocks go first. Thanos could be cast for 5. Jumbo Cactuar attacked in the next turn for 10,000 and nothing could block it. Better: Late in the game, with an empty board and creatures against us, a creature goes before a mana rock.
- **r2-5** (thanos-1231 game 9, turn 38; small, commander, wrong-rule, deck): Thanos and his ability cost 8 mana together and we had 10, against Sauron, Ovika, an Orc Army and five tokens. Rule 3 held him back: it assumes that the extra cost of casting him again takes our only colorless mana. On turn 41 he was cast with the same mana rocks, and the ability was paid too. Better: Pay the extra cost with other mana, and let Thanos and his ability go first.
- **r2-6** (thanos-1231 game 3, turn 31; small, attacking, missing-rule, card): Spectacular Spider-Man (3/2) attacked jace without the flying that costs one mana, and died in a trade with a 2/2 Wizard token. One land was still untapped at the end of the turn. Better: Give him flying first, as in the turns before, or keep him home.
- **r2-7** (thanos-1231 game 5, turn 30; small, mana, missing-rule, card): Arcane Signet was cast and tapped for mana in the same turn, with Treasure Nabber on sauron-dark-lord's side: he took the Signet until the end of his next turn. Better: Pay with lands first while an opponent has Treasure Nabber.

## Fixed

- **r1-1** (custom-1230 game 2, turn 41; big, attacking, missing-rule, table, shared: attacks-who-cannot-lose): dina had Darksteel Angel (she can't lose the game) and -276 life. All attackers went at her for 42 damage with double strike, while jace had 32 life and only tapped creatures. Better: Attack jace, which knocks him out. A player who can't lose the game is attacked only when there is nobody else.
  - Fix: Table behavior skip-unbeatable: who can't lose the game is only attacked when nobody else is left, and never counts as a knockout
- **r1-2** (custom-1230 game 1, turn 51; big, engine, missing-rule, table): thanos had 252 life and lost by drawing from an empty library. Doctor Octopus fills the hand to eight every turn, 6 cards were left, and jace could not lose because of Darksteel Angel. Hour of Revelation was in hand since turn 47. Better: Count the library: with few cards left, stop drawing. Hour of Revelation would have destroyed our own Doctor Octopus in time.
  - Fix: Table behavior save-library: nothing of our own takes cards when fewer than ten would be left. Rule 11: Doctor Octopus isn't cast with fewer than 20 cards in the library, and with fewer than 16 Hour of Revelation destroys him
- **r1-3** (custom-1230 game 4, turn 20; big, mana, missing-rule, card): With 3 lands in play and none in hand, Forbidden Alchemy took a nonland card and put Crumbling Necropolis and Birnin Zana Plaza in the graveyard. The next land came on turn 32. Better: Take a land when we have few lands and none in hand.
  - Fix: Table behavior find-lands: with at most five lands and none in hand we take a land from the cards we look at
- **r1-5** (custom-1230 game 3, turn 47; small, loose-cards, forge-bug, forge, 4 times in 2 games): The trigger of Spider-Man 2099 at the end of the turn did nothing: the AI failed to choose a target. Better: Deal the damage to an opponent or a creature.
  - Also: custom-1230 game 3, turn 50; custom-1230 game 1, turn 49; custom-1230 game 1, turn 51
  - Fix: Card: his damage goes to a player it knocks out, otherwise to a creature that matters, otherwise to the biggest threat
- **r1-6** (custom-1230 game 7, turn 25; small, loose-cards, missing-rule, card, 2 times in 2 games): Strength of Will stayed in hand from turn 25 to the end of the game, on turn 56. Better: Cast it when it saves a creature in combat or from a wipe, or discard it first.
  - Also: custom-1230 game 1, turn 46
  - Fix: Card: on our best creature that would die in combat or to a spell. Checked with rule tests; the turn of the position had no such moment

## Time limits and crashes

- custom-1230: game 6, turn 40, thanos took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome
- custom-1230: game 7, turn 56, dina took 15 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.diesNextTurn < DinaBehavior.small < DinaBehavior.forOutlet
- thanos-1231: game 5, turn 28, jace took 10 s in ComputerUtilCombat.predictDamageTo < ComputerUtilCombat.damageDestroysAttacker < ComputerUtilCombat.canDestroyAttacker < AiAttackController.computeDeathtouchPlan
- thanos-1231: game 6, turn 27, ozai took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < OzaiBehavior.isNeededAtHome < OzaiBehavior.wantsToAttack
- thanos-1231: game 6, turn 27, ozai took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < OzaiBehavior.isNeededAtHome < OzaiBehavior.wantsToAttack

## Tunings

The minutes of the scripts can overlap.

| Started | Minutes | Of the scripts |
|---|---|---|
| 2026-12-31 00:05:53 | 22.7 | `build.sh` 6x 3.5, `sim.sh turn` 4x 3.5, `sim.sh run` 1x 3.4, `test.sh` 5x 2.4, `sim.sh log` 1x 1.0 |
