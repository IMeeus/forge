# Findings of nelly-upgraded

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-31 | upgraded-1231 | fe2248b956 | 10 | 6 | 1 | 1 |
| 2 | 2026-12-31 | upgraded-r1 | 3c61b041ce | 10 | 7 | 0 | 1 |
| 3 | 2026-12-31 | upgraded-r2 | 2c8d1dfa78 | 10 | 4 | 1 | 0 |
| 4 | 2026-12-31 | upgraded-r3 | 5ccd516f77 | 10 | 5 | 0 | 0 |
| 5 | 2026-12-31 | upgraded-r4 | db74083e04 | 10 | 2 | 0 | 3 |

## Waiting for Alex

- **r1-8** (upgraded-1231 game 3, turn 36; debatable, commander, missing-rule, deck, 21 times in 18 games)
  - Situation: Nelly Borca cost 8 mana, after dying twice, of the 11 we had. We were at 18 life with only artifacts on the board, against Terra (8 life, two creatures) and the Elementals (32 life, Mass of Mysteries and Shriekmaw). In hand were Fiendish Duo, Brash Taunter, Geode Rager, Agrus Kos, Alexios and Beyond the Quiet, which exiles all creatures.
  - Choice: The AI cast Nelly for 8, put Swiftfoot Boots on her, and discarded Brash Taunter at the end of the turn.
  - Result: Nelly was the only creature between us and the two others, and we were knocked out two turns later.
  - Also: upgraded-r1 game 1, turn 30 (Nelly for 10 mana.); upgraded-r1 game 2, turn 33; upgraded-r1 game 4, turn 25; upgraded-r1 game 8, turn 38; upgraded-r1 game 9, turn 26 (Nelly for 8, with Beyond the Quiet in hand, no other creature of ours and four of Black Panther. We were knocked out in his next turn.); upgraded-r2 game 0, turn 36 (Nelly for 8 mana, with a full hand.); upgraded-r2 game 1, turn 32; upgraded-r2 game 1, turn 35; upgraded-r2 game 4, turn 34; upgraded-r2 game 5, turn 29; upgraded-r2 game 5, turn 45; upgraded-r2 game 6, turn 39; upgraded-r2 game 8, turn 34; upgraded-r3 game 5, turn 33 (Nelly again for eight mana, the whole turn.); upgraded-r4 game 3, turn 41 (Nelly cost 12 mana and took everything we had, at 10 life. Trouble in Pairs and Chimil stayed in hand. She died three turns later as a blocker.); upgraded-r4 game 1, turn 43; upgraded-r4 game 4, turn 34; upgraded-r4 game 5, turn 31; upgraded-r4 game 7, turn 29; upgraded-r4 game 7, turn 40
  - Option 1: Nelly always goes first, whatever she costs (as now) Gains: The engine of the deck is back as soon as possible. Risks: A whole turn goes to one creature that has died before, while a full hand waits.
  - Option 2: From about 8 mana on, a strong creature, a needed wipe or two other spells go first Gains: The board recovers faster, and Nelly comes back when there is mana for both. Risks: Several turns without the cards and forced attacks that she brings.
  - Recommended: The second option: Terra's rule 1 already works like this from 9 mana, and Nelly alone on an empty board neither lives long nor protects us.
- **r3-5** (upgraded-r2 game 7, turn 18; debatable, goal, missing-rule, deck, 6 times in 6 games)
  - Situation: Turn 18 with three opponents. Nelly was in play, and Terra was the strongest creature of the others.
  - Choice: Spectacular Showdown for two mana on Terra (rule 1): she must attack someone else, and keeps double strike.
  - Result: She attacked someone else for a turn. Then her player had a commander with double strike for the rest of the game, and brought back two creatures with each attack.
  - Also: upgraded-r2 game 8, turn 11; upgraded-r3 game 0, turn 31 (Spectacular Showdown gave a creature of an opponent double strike for good.); upgraded-r3 game 1, turn 36; upgraded-r3 game 8, turn 27; upgraded-r4 game 0, turn 22 (Fury of another player got a lasting double strike, and later attacked us with it. In game 2 the overload worked very well.)
  - Option 1: Early, on the strongest creature (as now) Gains: Two mana for a big attack on someone else, and Nelly draws a card from it. Risks: The counter stays: from the next turn that creature can hit us twice as hard.
  - Option 2: Keep it for the overload cost, for a creature that is goaded or tied down every turn anyway, or for a creature of ours when one opponent is left Gains: Nobody gets double strike for free, and overloaded it makes all others fight at once. Risks: It can stay in hand for a long time.
  - Recommended: The second option: one forced attack is not worth a lasting double strike for an opponent.

## Open

- **r5-1** (upgraded-r4 game 6, turn 2; big, mulligan, wrong-rule, table): Kept seven cards with three lands that make no colored mana: Slayers' Stronghold, Access Tunnel and Temple of the False God. Until turn 30 the only spell with a colored cost that we cast was Comeuppance, and our first creature came that turn. Better: Count only lands that make a color we need, and at most one that makes none. The first mulligan is free.
- **r5-2** (upgraded-r4 game 2, turn 26; big, big-cards, missing-rule, deck): Cast Disrupt Decorum and Fast Forward in the same turn. Both goad every creature of the opponents, so the second did nothing. Better: Cast one and keep the other for the next turn, and use the mana for a creature.
- **r5-3** (upgraded-r4 game 3, turn 52; small, loose-cards, rule-ignored, deck, 3 times in 1 game): Duelist's Heritage gave double strike to a creature that attacked us, in three turns. Rule 12 forbids that: without another target it answers "hold", but for this trigger that is not listened to. Better: Choose nothing when only we are attacked.
  - Also: upgraded-r4 game 3, turn 50; upgraded-r4 game 3, turn 54
- **r5-4** (upgraded-r4 game 1, turn 31; small, big-cards, missing-rule, deck): Fast Forward for five of our seven mana goaded one creature, the only one of all opponents. We had none ourselves and kept Keeper of the Accord and Loran in hand. Better: Goad everything only when there are several creatures; otherwise cast creatures first.
- **r5-5** (upgraded-r4 game 4, turn 6; small, mana, missing-rule, table, shared: bounce-land-with-a-full-hand): Boros Garrison as the second land, with seven cards in hand and nothing cast: the land that came back made eight, and Plains was discarded. Better: Play another land, and the bounce land when a card can be cast too.

## Fixed

- **r1-3** (upgraded-1231 game 7, turn 24; big, protection, missing-rule, card, 3 times in 3 games): Rite of the Raging Storm stayed in hand from turn 24 to 47 with the mana for it, while the others could attack us. In game 8 Ghostly Prison was held from turn 12 to 33. Better: Cast what makes attacking us unattractive as soon as there is mana; it is what this deck wants in its middle turns.
  - Also: upgraded-1231 game 0, turn 17; upgraded-1231 game 8, turn 12
  - Fix: Rule 15: Ghostly Prison, Windborn Muse and Rite of the Raging Storm right after Nelly and the goad effects
- **r2-7** (upgraded-r1 game 6, turn 17; big, commander, missing-rule, table, 3 times in 3 games): Nelly was exiled with airbend, so she could be cast for {2} from exile. The AI moved her to the command zone, where she cost 6, and never cast her again in the game, with four lands. Better: A commander that is exiled with airbend stays in exile, where it costs {2}.
  - Also: upgraded-r1 game 4, turn 24; upgraded-r1 game 9, turn 25
  - Fix: New table rule airbent-commander: it stays in exile while it can be cast from there for less. The kept turn comes after the choice, so only a rule test covers it (the mistake did not come back on the position)
- **r3-1** (upgraded-r2 game 0, turn 28; big, loose-cards, missing-rule, card, 3 times in 3 games): Prisoner's Dilemma was never cast, in three games, also with the mana for it: Forge has no idea what the card does. Better: Cast it in our main phase when nothing better goes first: it deals 4 to 12 damage to every opponent. The flashback too.
  - Also: upgraded-r2 game 5, turn 40; upgraded-r2 game 8, turn 22
  - Fix: Card behavior for Prisoner's Dilemma: after combat, or before it when 4 damage knocks someone out
- **r3-2** (upgraded-r2 game 4, turn 41; big, loose-cards, missing-rule, card, 3 times in 3 games): Mob Verdict was never cast, in three games, here with ten mana that nothing used. Better: Cast it: the others vote for someone to take 2 damage per vote along with their creatures, or we draw.
  - Also: upgraded-r2 game 2, turn 33; upgraded-r2 game 6, turn 30
  - Fix: Card behavior for Mob Verdict: cast before combat
- **r3-3** (upgraded-r2 game 4, turn 45; big, loose-cards, missing-rule, card, 3 times in 3 games): Sevinne's Reclamation stayed in hand with eleven mana to spare and Agitator Ant and Mind Stone in the graveyard. In games 0, 1 and 9 it was held as well. Better: Return the best permanent of mana value 3 or less when there is one worth it.
  - Also: upgraded-r2 game 0, turn 36; upgraded-r2 game 1, turn 35
  - Fix: Card behavior for Sevinne's Reclamation: for the best permanent, no lands or mana rocks late in the game
- **r1-1** (upgraded-1231 game 4, turn 25; big, engine, missing-rule, card, 5 times in 2 games): Agrus Kos, Spirit of Justice entered and attacked four times, and never chose a target for his trigger, though opponents had creatures. Better: Always choose: a suspected creature of an opponent is exiled, the best one first; without one, suspect the best creature of an opponent.
  - Also: upgraded-1231 game 4, turn 28; upgraded-1231 game 4, turn 31; upgraded-1231 game 4, turn 33; upgraded-1231 game 7, turn 41
  - Fix: Card behavior for Agrus Kos: exile the best suspected creature of an opponent, else suspect the best one
- **r1-5** (upgraded-1231 game 3, turn 16; big, graveyard, missing-rule, card, 2 times in 2 games): Immortal Obligation brought back a 1/2 Geist of Saint Thalia. In game 9 it brought back Flayer of the Hatebound, whose arrival killed our own Bastion Protector. Better: Wait for a strong creature in an opponent's graveyard, and not one that hurts us when it enters.
  - Also: upgraded-1231 game 9, turn 17
  - Fix: Card behavior for Immortal Obligation: only a strong creature whose arrival can not hurt us
- **r2-5** (upgraded-r1 game 3, turn 36; big, protection, rule-ignored, deck, 2 times in 2 games): Black Panther knocked us out with 13 damage while we had Comeuppance and Take the Bait in hand and six mana open. The mana went to Needle Spires, which became a creature to block. In game 8 Castle Ardenvale made a Human with it, and two turns later we were out with Comeuppance in hand. Better: Rule 8: a trick that prevents the damage is used when the attack would kill us, and nothing else takes its mana.
  - Also: upgraded-r1 game 8, turn 37
  - Fix: Rule 11: on other turns nothing else takes the mana for a trick. Rule 8: also when the attack leaves us 5 life or less
- **r1-2** (upgraded-1231 game 8, turn 27; big, wipes, missing-rule, table, shared: casts-creatures-before-its-own-wipe): Cast Kazuul before combat, attacked, and then exiled Kazuul, Nelly and Alexios with its own Beyond the Quiet. Better: Decide on the wipe first, and cast creatures only after it. A wipe that exiles counts as a wipe too.
  - Fix: Table rule board-wipes also counts wipes that exile or that do something else first, and judges them itself
- **r1-4** (upgraded-1231 game 5, turn 26; big, mana, missing-rule, card): Sacrificed Throne of the High City, its fifth land, and spent the whole turn's mana to become the monarch without a creature to defend that. Frontier Warmonger and Vengeful Ancestor stayed in hand, and the monarchy was lost the next turn. Better: Use the Throne only with mana that nothing in hand needs, with enough lands, and with creatures to keep the monarchy.
  - Fix: Card behavior for Throne of the High City: after combat, seven lands, a creature, nothing else to cast
- **r1-6** (upgraded-1231 game 3, turn 32; big, mana, missing-rule, card): With twelve cards in hand it played Temple of the False God and discarded four cards, Reliquary Tower among them. Better: Play Reliquary Tower when we would otherwise discard.
  - Fix: Card behavior for Reliquary Tower: it is the land to play when we would otherwise discard
- **r2-1** (upgraded-r1 game 0, turn 31; big, wipes, missing-rule, table): Cast Promise of Loyalty and sacrificed its own Windborn Muse, Bastion Protector and J. Jonah Jameson. The Elementals were at 6 life with one creature that could block, and Nelly takes one blocker out: attacking with Nelly, the Muse and the Protector (7 power) would have knocked them out. Better: When the creatures we have can knock a player out this turn, attack first and wipe afterwards.
  - Fix: Table rule board-wipes: a wipe waits until after combat when our attack can knock someone out; Promise of Loyalty counts as a wipe. Rule 7: Nelly suspects the blocker that stands between us and a knockout
- **r2-3** (upgraded-r1 game 1, turn 44; big, loose-cards, missing-rule, card): Cast Taunt from the Rampart while no opponent had a creature. Better: Keep it until the opponents have creatures: to make them attack each other, or to get past their blockers.
  - Fix: Card behavior for Taunt from the Rampart: only with creatures of opponents, before combat
- **r2-4** (upgraded-r1 game 2, turn 29; big, attacking, missing-rule, card, 2 times in 1 game): Cast Rite of the Raging Storm and Whispersilk Cloak, but had no mana left to equip. Black Panther was at 1 life; with the Cloak on Fiendish Duo, which nobody can block then, he would have been out. In turn 32 the same against the Elementals at 11 life. Better: When a creature that can not be blocked knocks a player out, cast the Cloak and equip it before anything else.
  - Also: upgraded-r1 game 2, turn 32
  - Fix: Card behavior for Whispersilk Cloak: first of all when it knocks a player out, with the mana to equip. In the kept turn Nelly now opens the way instead
- **r2-6** (upgraded-r1 game 4, turn 35; big, attacking, wrong-rule, deck): With only Terra's player left, the AI put Martial Impetus on our own Nelly. That goaded her, so she had to attack into two untapped blockers, and died to Celes 5/5. Better: With one opponent left, Martial Impetus goes on a creature of ours that survives attacking, or stays in hand.
  - Fix: Rule 5: with one opponent left Martial Impetus only goes on a creature of ours that survives attacking
- **r2-8** (upgraded-r1 game 9, turn 21; big, wipes, missing-rule, card, shared: casts-creatures-before-its-own-wipe): Put Martial Impetus on Horde of Notions and then killed it with its own Blasphemous Act in the same turn. Better: When a wipe follows this turn, auras for creatures wait until after it.
  - Fix: Rule 11 no longer holds a wipe that is worth it, and auras that goad wait for such a wipe
- **r3-4** (upgraded-r2 game 4, turn 45; big, removal, missing-rule, card): Vow of Lightning went on Siegfried, who had a vow counter of Promise of Loyalty and could not attack us anyway. Aurelia and General Leo could, and we were knocked out the next turn. Better: Put a Vow only on a creature that can attack us.
  - Fix: A Vow only goes on a creature that can attack us
- **r4-1** (upgraded-r3 game 4, turn 24; big, wipes, wrong-rule, table, shared: wipe-into-indestructible): Cast Blasphemous Act with Nelly and Loran in play while Terra had Selfless Spirit. All of the Terra creatures survived, Nelly and Loran died. Better: Do not count creatures that their controller can make indestructible for free: then this wipe is not worth it.
  - Fix: Table rule board-wipes: what its controller can make indestructible for free, such as with Selfless Spirit, is not lost. In the kept turn we cast two creatures instead.
- **r4-2** (upgraded-r3 game 1, turn 25; big, big-cards, wrong-rule, deck): With six mana, no creatures and Sun Titan and Chimil in hand, cast nothing after Sol Ring: the mana for Gideon's Sacrifice was kept, which does nothing without a creature. Better: Cast Sun Titan.
  - Fix: Rule 11: Gideon's Sacrifice doesn't count without a creature of ours, and with none in play a creature goes first. In the kept turn Sun Titan is cast.
- **r4-3** (upgraded-r3 game 0, turn 33; big, protection, missing-rule, deck): At 8 life against only Terra with a board that kills us, goaded that board with Fast Forward, which changes nothing with one opponent left, and cast Anya with the rest. Comeuppance stayed in hand and we died. Better: Keep Fast Forward in hand with one opponent left, and keep the mana for Comeuppance when we could die next turn.
  - Fix: Rule 5: Fast Forward stays in hand with one opponent left. Rule 11: with less than six mana too when we could die next turn. In the kept turn the mana for Comeuppance stays open.
- **r4-4** (upgraded-r3 game 7, turn 35; big, wipes, wrong-rule, table): Cast Promise of Loyalty only to take five 1/1 Soldiers, with no creature of our own in play, instead of Nelly. Better: Keep the wipe for creatures that matter and cast Nelly.
  - Fix: Table rule board-wipes: what the opponents lose must have 6 power together. In the kept turn Nelly is cast.
- **r4-5** (upgraded-r3 game 7, turn 11; big, mana, missing-rule, card): Played Ash Barrens as a land for {C} with Plains in hand and no source of red. Nelly could not be cast for many turns. Better: Play Plains, and pay {1} to trade Ash Barrens for a Mountain.
  - Fix: Card behavior for Ash Barrens: play another land first, and trade it for the color we lack with the mana that is left after combat.
- **r1-7** (upgraded-1231 game 8, turn 24; small, loose-cards, missing-rule, card): Scavenger Grounds sacrificed itself to exile graveyards with little in them, while we were short of lands. Better: Only when a graveyard holds strong creatures and we can miss the land.
  - Fix: Card behavior for Scavenger Grounds: against two strong creatures in one graveyard, with six lands
- **r2-2** (upgraded-r1 game 1, turn 38; small, goal, missing-rule, card): Put Redemption Arc on a creature of Terra, who was at 1 life and was knocked out the same turn. Better: Not on a creature of a player we knock out this turn.
  - Fix: Card behavior: a spell that goads doesn't go on a creature of someone we knock out this turn

## Tunings

The minutes of the scripts can overlap.

| Started | Minutes | Of the scripts |
|---|---|---|
| 2026-12-31 02:37:08 | 150.4 | `sim.sh turn` 45x 42.5, `test.sh` 29x 16.5, `build.sh` 53x 15.7, `sim.sh run` 4x 8.4, `sim.sh ` 1x 0.0 |
