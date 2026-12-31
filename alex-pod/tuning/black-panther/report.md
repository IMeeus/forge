# Findings of black-panther

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-31 | upgraded-1231 | fe2248b956 | 10 | 5 | 2 | 1 |
| 2 | 2026-12-31 | upgraded-r1 | 3c61b041ce | 10 | 8 | 0 | 1 |
| 3 | 2026-12-31 | upgraded-r2 | 2c8d1dfa78 | 10 | 2 | 1 | 0 |
| 4 | 2026-12-31 | upgraded-r3 | 5ccd516f77 | 10 | 1 | 0 | 1 |
| 5 | 2026-12-31 | upgraded-r4 | db74083e04 | 10 | 3 | 0 | 1 |

## Waiting for Alex

- **r1-1** (upgraded-1231 game 7, turn 40; debatable, commander, missing-rule, deck, 23 times in 19 games)
  - Situation: We were at 27 life with three pieces of equipment and no creature. King T'Challa cost 10 mana as Black Panther, after dying twice, and that was all we had. Our hand had Martial Coup (for ten mana it destroys all creatures and leaves us eight Soldiers), Master Piandao, Stock Up, Katara and Water Whip. The others had two and three creatures.
  - Choice: The AI cast T'Challa as Black Panther for all ten mana. No mana was left to equip him.
  - Result: The others attacked past him and we fell to 15 life by our next turn. He was gone again by turn 46, when the AI cast him once more for all its mana.
  - Also: upgraded-r1 game 4, turn 20 (T'Challa for all eight mana.); upgraded-r1 game 5, turn 25; upgraded-r1 game 5, turn 29; upgraded-r2 game 4, turn 27 (T'Challa for all seven mana.); upgraded-r2 game 1, turn 23; upgraded-r2 game 3, turn 17; upgraded-r2 game 5, turn 28; upgraded-r3 game 1, turn 27 (T'Challa again for all the mana of the turn.); upgraded-r3 game 5, turn 28; upgraded-r3 game 5, turn 36; upgraded-r3 game 6, turn 34; upgraded-r3 game 7, turn 26; upgraded-r4 game 5, turn 30 (King T'Challa took all the mana of the turn again, in eight games.); upgraded-r4 game 0, turn 28; upgraded-r4 game 0, turn 32; upgraded-r4 game 1, turn 21; upgraded-r4 game 1, turn 29; upgraded-r4 game 2, turn 24; upgraded-r4 game 4, turn 41; upgraded-r4 game 6, turn 33; upgraded-r4 game 7, turn 36; upgraded-r4 game 9, turn 19
  - Option 1: T'Challa always goes first, whatever he costs (as now) Gains: The deck is built around him, and as Black Panther no damage kills him. Risks: A whole turn for one creature on an empty board, without the mana to equip him or to defend ourselves.
  - Option 2: When he takes all our mana, a board wipe that is a good trade, or two other spells, go first Gains: The board recovers, and he arrives when there is mana to equip him too. Risks: One or more turns without the creature that wins the game.
  - Recommended: The second option, from about 9 mana as in Terra's rule 1: the cards in hand did more for ten mana here.
- **r3-3** (upgraded-r2 game 7, turn 21; debatable, engine, missing-rule, deck, 12 times in 12 games)
  - Situation: We had six mana, King T'Challa in play and thirteen cards in hand. The board was otherwise empty.
  - Choice: All mana went to turning T'Challa into Black Panther (rule 2). The cards in hand waited.
  - Result: He hit for six and drew two cards, and at the end of the turn we discarded down to seven.
  - Also: upgraded-r2 game 3, turn 25; upgraded-r3 game 1, turn 31 (Changed into Black Panther with an overfull hand, and discarded.); upgraded-r3 game 3, turn 25; upgraded-r3 game 5, turn 40; upgraded-r3 game 6, turn 37; upgraded-r4 game 3, turn 31 (The change took all the mana with a full hand, and cards were discarded at the end of the turn.); upgraded-r4 game 1, turn 25; upgraded-r4 game 4, turn 21; upgraded-r4 game 7, turn 28; upgraded-r4 game 8, turn 22; upgraded-r4 game 9, turn 23
  - Option 1: The change always goes first (as now) Gains: Black Panther hits twice, draws cards and takes no damage, a turn earlier. Risks: The board stays empty, and with a full hand the cards he draws are discarded.
  - Option 2: With more than seven cards in hand and no other creature, cast creatures or equipment first, and change a turn later Gains: The cards are used, he gets help and equipment, and we have blockers. Risks: The King can be hurt for one more turn, and hits once instead of twice.
  - Recommended: The second option: the mana does the same work a turn later, while the discarded cards are gone.
- **r1-7** (upgraded-1231 game 2, turn 18; debatable, mana, wrong-rule, table)
  - Situation: We had five lands, 24 life and one creature: King T'Challa with Shadowspear. Our hand had Aang, Air Nomad, who costs five and is a 5/4 flyer, and the mana rocks Patchwork Banner and Herald's Horn, three mana each. Nelly's deck forced T'Challa to attack, so he could not block.
  - Choice: The AI cast Patchwork Banner before combat and Herald's Horn after it, and discarded two cards.
  - Result: We had no blocker for two turns: Nelly's creatures took us from 25 to 15 life, and Terra's knocked us out in turn 21.
  - Option 1: Mana rocks always go first (as now) Gains: More mana for every later turn. Risks: Without blockers the later turns may not come.
  - Option 2: With five or more mana and no creature that can block, a creature goes before a mana rock Gains: A blocker when it is needed; the rock can wait a turn. Risks: The expensive cards come one turn later.
  - Recommended: The second option: from five mana on, one more mana changes little, and an open board is what the others attack.

## Open

- **r5-1** (upgraded-r4 game 4, turn 49; big, goal, missing-rule, card, shared: advokist-deal-with-one-opponent-left, 3 times in 1 game): In Nelly's upkeep we took the two +1/+1 counters of Orzhov Advokist for Black Panther. Nelly was our only opponent left, at 19 life, so Black Panther with Shadowspear could not attack at all in our turn. Better: With one opponent left, refuse the counters: nobody else can be attacked, and Black Panther has to attack.
  - Also: upgraded-r4 game 4, turn 48; upgraded-r4 game 4, turn 50
- **r5-3** (upgraded-r4 game 5, turn 41; big, attacking, missing-rule, card): Black Panther attacked Nelly's player, who had an untapped Brash Taunter. It blocked, and all twelve damage came back at us: 24 to 12. Better: Count an untapped Brash Taunter as a blocker that turns our damage on us: attack another player, or stay home when it could cost too much.
- **r5-4** (upgraded-r4 game 7, turn 32; big, loose-cards, missing-rule, card): At 32 life Morningtide's Light exiled only our own Black Panther. He came back as King T'Challa, so the six mana of his change were lost, and he did not attack that turn. Better: Exile creatures of the opponents, to open the way for an attack, or cast it when we would otherwise be knocked out. Never our own Black Panther. In game 4 it did work: five blockers left and Terra was knocked out.
- **r5-2** (upgraded-r4 game 7, turn 24; small, attacking, missing-rule, table, shared: attacks-past-an-open-player): King T'Challa, goaded by Redemption Arc, attacked the Elementals, where Mass of Mysteries could block him. Terra's player had no creatures: there he would have drawn a card and dealt damage. He survived, because the Arc makes him indestructible. Better: Attack the player without creatures.

## Not fixed

- **r3-2** (upgraded-r2 game 4, turn 38; big, blocking, missing-rule, table): At 28 life we took 26 damage of Siegfried and 5 of The Warring Triad, and were knocked out. Aang, a 4/4 flyer, could have blocked the Triad, which leaves us alive. Better: Block what can be blocked when that keeps us alive.
  - Why: No mistake: Aang, Airbending Master does not fly, and Siegfried has menace, so nothing could be blocked
- **r2-4** (upgraded-r1 game 1, turn 39; small, attacking, wrong-rule, table): At 8 life it attacked the Elementals, at 49, with every creature. Nelly's deck, at 12 life, was left with a free attack at us. Better: Low on life, attack with everything only when that knocks a player out who could kill us.
  - Why: Looked at again: what could kill us were flyers and the damage of Aurelia, and the attackers were ground creatures. Keeping them home would not have helped

## Fixed

- **r2-1** (upgraded-r1 game 2, turn 11; big, commander, missing-rule, deck, 11 times in 5 games): King T'Challa could be cast and was not, in the whole game: Ty Lee, The Unagi, Martyr's Bond, Bender's Waterskin and others went first every turn. Better: T'Challa goes before other creatures and spells, as long as he costs no more than what we can pay in his normal form.
  - Also: upgraded-r1 game 1, turn 12; upgraded-r1 game 1, turn 16; upgraded-r1 game 2, turn 15; upgraded-r1 game 2, turn 19; upgraded-r1 game 2, turn 23; upgraded-r1 game 2, turn 27; upgraded-r1 game 3, turn 14; upgraded-r1 game 3, turn 18; upgraded-r1 game 7, turn 15; upgraded-r1 game 8, turn 9
  - Fix: New rule 5: T'Challa is cast before any other spell but a mana rock, as Black Panther when there is mana for that
- **r1-3** (upgraded-1231 game 4, turn 27; big, engine, missing-rule, deck, 5 times in 4 games): Blackblade Reforged stayed off Black Panther, who would have knocked Terra out with it. Biorganic Carapace went to Ty Lee and Shadowspear and the Boots to Aang while Black Panther was in play, and at 4 life Shadowspear was cast but not equipped with two mana left. Better: Equipment goes on T'Challa first, before combat; on another creature only when he is not there.
  - Also: upgraded-1231 game 0, turn 27; upgraded-1231 game 9, turn 26; upgraded-1231 game 9, turn 30; upgraded-1231 game 3, turn 34
  - Fix: Rule 1 of the new BlackPantherBehavior: equipment goes on T'Challa, before combat
- **r2-6** (upgraded-r1 game 4, turn 28; big, engine, missing-rule, deck, 4 times in 4 games): Discarded Shadowspear at the end of the turn, with Black Panther in play. In other games Blackblade Reforged, Biorganic Carapace and Swiftfoot Boots. Better: Equipment is the last thing to discard, after extra lands, mana rocks and expensive spells.
  - Also: upgraded-r1 game 2, turn 23; upgraded-r1 game 7, turn 37; upgraded-r1 game 8, turn 13
  - Fix: New rule 6: equipment is the last thing to discard
- **r2-7** (upgraded-r1 game 5, turn 13; big, big-cards, missing-rule, card, 3 times in 3 games): Bribery took The Warring Triad from Terra's library. It is no creature with fewer than eight other cards in our graveyard. Better: Take a creature that does something for us: The Warring Triad only with eight other cards in our graveyard.
  - Also: upgraded-r1 game 0, turn 23; upgraded-r1 game 7, turn 40
  - Fix: Card behavior for Bribery: The Warring Triad only with eight cards in our graveyard
- **r1-4** (upgraded-1231 game 8, turn 17; big, loose-cards, missing-rule, card, 5 times in 2 games): Katara, Waterbending Master discarded a card without drawing one, because we had no experience counters. Better: Use her trigger only when we have experience counters.
  - Also: upgraded-1231 game 8, turn 21; upgraded-1231 game 8, turn 25; upgraded-1231 game 3, turn 18; upgraded-1231 game 3, turn 26
  - Fix: Card behavior for Katara, Waterbending Master: no looting without experience counters
- **r1-2** (upgraded-1231 game 4, turn 30; big, mana, missing-rule, card): Paid all its mana ({7}) to put Blackblade Reforged on Alexios, a creature that goes to the next player in the next upkeep. King T'Challa, who is legendary too, could have carried it for {3}. It knocked Terra out all the same, but nothing else was cast and four cards were discarded. In game 8 Terra put Coral Sword on Alexios. Better: Equip a legendary creature for {3}, and prefer a creature that stays with us.
  - Fix: Card behavior: equipment never stays with Alexios, and Blackblade Reforged goes on a legendary creature for {3}
- **r1-5** (upgraded-1231 game 3, turn 26; big, attacking, missing-rule, deck): Spent the turn on turning T'Challa into Black Panther before combat, and then attacked with Katara, Ty Lee and Geist of Saint Thalia but not with him. Better: Black Panther takes no damage: he attacks every turn that he can.
  - Fix: Rule 3: Black Panther attacks every turn he can; table rule attack-tax passes over a player we can not pay to attack
- **r1-6** (upgraded-1231 game 9, turn 35; big, attacking, missing-rule, deck): Hakoda attacked alone into about fifteen untapped blockers and died. Better: An Ally attacks only when it survives, or when the attack knocks someone out.
  - Fix: Rule 4: an Ally attacks only when it survives
- **r2-2** (upgraded-r1 game 1, turn 28; big, protection, missing-rule, card): Flawless Maneuver saved a Kor token in combat. In the next turn Blasphemous Act killed Appa, Katara and Kabira Evangel. Better: Keep it for a board wipe, or for combat when it saves something that matters.
  - Fix: Card behavior for Flawless Maneuver: only for a creature that matters, or for three
- **r2-3** (upgraded-r1 game 1, turn 36; big, attacking, missing-rule, card): The Kor token of Captain's Claws, which enters attacking, went at the Elementals with 51 life. Terra had 1 life and one creature, which blocked Black Panther: the token would have knocked her out. Better: A token that enters attacking goes at a player it can knock out, otherwise at the player that the others attack.
  - Fix: Card behavior: a token that enters attacking goes at the player it knocks out, otherwise along with the creature that made it
- **r2-5** (upgraded-r1 game 1, turn 54; big, attacking, wrong-rule, deck): The Elementals had 7 life and one blocker, and Black Panther stayed home: rule 3 keeps him there when we could die. With Rogue's Passage and 14 mana he would have knocked them out. Better: Rule 3: an attack that knocks a player out counts more, and Rogue's Passage goes on him before other spells when that does it.
  - Fix: Rule 3: he always attacks when that knocks a player out. Card behavior: Rogue's Passage first of all when it knocks a player out (the mistake did not come back on the position)
- **r2-8** (upgraded-r1 game 5, turn 21; big, wipes, missing-rule, card): Cast Avatar's Wrath with only Terra as a creature on the other side. She came back for {2}. Better: Wait until the opponents lose more: it only sends creatures away for a turn.
  - Fix: Card behavior for Avatar's Wrath: only when the others are a good trade, or when it saves us
- **r2-9** (upgraded-r1 game 7, turn 34; big, engine, missing-rule, card): Water Whip returned our own Black Panther to our hand, with only one opponent's creature to choose more. Better: Only creatures of the opponents.
  - Fix: Card behavior for Water Whip: only creatures of the opponents
- **r3-1** (upgraded-r2 game 1, turn 27; big, wipes, missing-rule, deck): At 11 life and with seven lands, Martial Coup for five would have destroyed seven opposing creatures. T'Challa turned into Black Panther instead, we discarded Martial Coup and were knocked out in turn 30. Better: A wipe that is worth it goes before the change into Black Panther.
  - Fix: Martial Coup and Avatar's Wrath go before other spells when they are worth it
- **r4-1** (upgraded-r3 game 9, turn 13; big, turn-order, missing-rule, deck): With four lands, paid {2} to put Shadowspear on a 1/1 token, so Thalia or Hakoda could not be cast. Better: Cast the creature first; equip a small creature only with the mana that is left.
  - Fix: Rule 1: without King T'Challa in play, equipping another creature waits when it takes the mana for a creature that we can cast. In the kept turn Hakoda is cast.
- **r1-8** (upgraded-1231 game 7, turn 19; small, loose-cards, missing-rule, card): Cast Fancy Footwork on the attacking King, whom nobody could block anyway, for two damage. It then discarded two cards. Better: Keep a trick for a creature that is blocked or in danger.
  - Fix: Card behavior for Fancy Footwork: after blocks, on a creature that it saves
- **r4-2** (upgraded-r3 game 6, turn 31; small, loose-cards, forge-bug, card): Cast Waterbender's Restoration for X=0 with no targets: the card did nothing. Better: Keep it in hand.
  - Fix: Card behavior for Waterbender's Restoration: never, because Forge only casts it for X=0. The kept turn can't be loaded because of a face-down card; a rule test covers it. (the mistake did not come back on the position)

## Tunings

The minutes of the scripts can overlap.

| Started | Minutes | Of the scripts |
|---|---|---|
| 2026-12-31 02:37:08 | 150.4 | `sim.sh turn` 45x 42.5, `test.sh` 29x 16.5, `build.sh` 53x 15.7, `sim.sh run` 4x 8.4, `sim.sh ` 1x 0.0 |
