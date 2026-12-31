# Findings of terra-upgraded

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-31 | upgraded-1231 | fe2248b956 | 10 | 8 | 0 | 4 |
| 2 | 2026-12-31 | upgraded-r1 | 3c61b041ce | 10 | 1 | 1 | 0 |
| 3 | 2026-12-31 | upgraded-r2 | 2c8d1dfa78 | 10 | 1 | 0 | 1 |
| 4 | 2026-12-31 | upgraded-r3 | 5ccd516f77 | 10 | 0 | 0 | 0 |
| 5 | 2026-12-31 | upgraded-r4 | db74083e04 | 10 | 2 | 0 | 3 |

## Waiting for Alex

- **r2-1** (upgraded-r1 game 2, turn 18; debatable, commander, missing-rule, forge, 3 times in 1 game)
  - Situation: Terra costs {R}{W}{B}. Our lands were Graven Cairns, Demolition Field, Desolate Mire and Shineshadow Snarl, later also Shadowblood Ridge and two Plains. Together they can make those colors, but only when one filter land is paid with the mana of another land, twice in a row.
  - Choice: The AI thinks it can not pay, and cast Pitiless Plunderer, Bedevil, Mind Stone and Coral Sword instead. With the two Plains it could pay, but it spent both on Mind Stone first.
  - Result: Terra came in turn 30 rather than in turn 18.
  - Also: upgraded-r1 game 2, turn 22; upgraded-r1 game 2, turn 26
  - Option 1: Leave how Forge pays as it is Gains: No risk: every payment of every deck goes through this code. Risks: With several filter lands Terra sometimes comes turns too late, and nobody at the table would miss that.
  - Option 2: Teach Forge's payment to feed one filter land with another, for costs of up to four mana Gains: Terra comes on time, and other decks with filter lands gain too. Risks: It changes Forge's own code, makes the search for a payment slower, and needs tests of its own.
  - Recommended: The second option: this deck has six filter lands and lives by casting Terra early.

## Open

- **r5-2** (upgraded-r4 game 1, turn 20; big, removal, missing-rule, card, 2 times in 2 games): Legions to Ashes exiled Bender's Waterskin, a mana rock. In game 2 it did so as well, right after Crackling Doom, which had left it nothing better. Better: Keep it for a creature or another card that wins games. It is one of the few answers of the deck to an indestructible or large creature.
  - Also: upgraded-r4 game 2, turn 27
- **r5-1** (upgraded-r4 game 6, turn 20; big, attacking, missing-rule, table, shared: attacks-past-an-open-player): Gogo copied Terra, so both had to attack. Terra flew at Black Panther's player, whose Titan of Industry 7/7 has reach, and died. Nelly's player had no creatures. Better: A creature that has to attack goes at a player who can not block and kill it.
- **r5-3** (upgraded-r4 game 4, turn 12; small, mana, missing-rule, table, shared: bounce-land-with-a-full-hand, 2 times in 2 games): Boros Garrison with a full hand and nothing cast: the land that came back made eight, and Rakdos Carnarium was discarded. In game 7 it cost Sunscorched Divide. Better: Play another land, and the bounce land when a card can be cast too.
  - Also: upgraded-r4 game 7, turn 7
- **r5-4** (upgraded-r4 game 4, turn 28; small, big-cards, missing-rule, deck, 2 times in 2 games): Discarded Rise of the Dark Realms at the end of the turn with seven lands, two short of casting it. In game 1 it was discarded to Joshua. Better: Discard a small trick first: Rise is how this deck comes back late in the game.
  - Also: upgraded-r4 game 1, turn 20
- **r5-5** (upgraded-r4 game 9, turn 25; small, loose-cards, missing-rule, card): Hydaelyn put her lasting +1/+1 counter on Alexios, who goes to the next player every upkeep and later knocked us out. Better: Put it on a creature that stays, such as Terra: she is legendary too, so we draw the card as well.

## Not fixed

- **r1-12** (upgraded-1231 game 7, turn 22; small, graveyard, missing-rule, card): Reanimate brought back The Warring Triad, which is no creature with so few cards in the graveyard. Better: Count The Warring Triad only with eight other cards in the graveyard, also after Reanimate has left the hand.
  - Why: No mistake: with nine other cards in the graveyard The Warring Triad was a creature

## Fixed

- **r1-6** (upgraded-1231 game 6, turn 22; big, attacking, wrong-rule, deck, 3 times in 3 games): Gogo copied Terra, had to attack with her, and died to King T'Challa, who has first strike. In game 2 a 5/5 token killed it the same way, and in game 3 it copied Siegfried, whose size comes from counters that a copy does not get. Better: Copy only when Gogo itself survives the attack, with the power and toughness that the copy really gets.
  - Also: upgraded-1231 game 2, turn 24; upgraded-1231 game 3, turn 41
  - Fix: Rule 6: Gogo must survive with the printed size, and attacks a player where it does
- **r1-4** (upgraded-1231 game 7, turn 14; big, graveyard, missing-rule, card, 3 times in 2 games): Vile Entomber put Rise of the Dark Realms into the graveyard, and later Ruinous Ultimatum: cards that do nothing there. Better: Fetch the creature that Terra or a reanimation spell can bring back and that is worth most.
  - Also: upgraded-1231 game 7, turn 22; upgraded-1231 game 1, turn 31
  - Fix: Card behavior for Vile Entomber: the best creature (the mistake did not come back on the position)
- **r1-2** (upgraded-1231 game 9, turn 12; big, mana, missing-rule, card): Rakdos Carnarium stayed in hand from turn 12 to 28 with two other lands in play and no other land to play, and we discarded for nine turns. Forge only plays it with a basic land in play. Better: Play it when there is any other land that it can return, also when that is no basic.
  - Fix: Card behavior: a land that returns a land is played with any other land in play
- **r1-3** (upgraded-1231 game 1, turn 27; big, removal, missing-rule, card): Crackling Doom stayed in hand all game. On turn 27, with eight mana, the opponents would have lost Horde of Notions or Muldrotha, Nelly, and Sphinx of the Second Sun; the AI cast Solemn Simulacrum and Gogo. Forge never sees a reason to cast it. Better: Cast it when it takes a creature that matters from at least one opponent, or when its damage knocks someone out.
  - Fix: Card behavior for Crackling Doom: for a creature that matters or a knockout, before our creatures
- **r1-5** (upgraded-1231 game 5, turn 28; big, engine, rule-ignored, deck): Terra connected with Venat, Shadow and Pitiless Plunderer in the graveyard, and {2} was not paid, though there were eight mana and nothing in hand cost enough for rule 3. Better: Pay {2} when there is a creature worth returning.
  - Fix: Rule 3 counts what a card costs now: Cyan was cheaper than its mana value
- **r1-7** (upgraded-1231 game 1, turn 15; big, graveyard, missing-rule, card, 4 times in 1 game): Joshua, Phoenix's Dominant entered and discarded nothing, four times, with cards in hand that we could not cast. Better: Discard up to two cards that are worth more in the graveyard or that we can't cast soon, and draw as many.
  - Also: upgraded-1231 game 1, turn 23; upgraded-1231 game 1, turn 31; upgraded-1231 game 1, turn 37
  - Fix: Card behavior for Joshua: discards like Celes, at most two
- **r1-8** (upgraded-1231 game 6, turn 28; big, turn-order, missing-rule, table): With seven creatures of which five had counters it spent all mana before combat, and could then not pay for an attack through Windborn Muse. Nobody attacked, and we were knocked out the next turn. Better: When attacking a player costs mana and our attack matters, cast what does nothing for combat afterwards.
  - Fix: New table rule attack-tax: what does nothing for combat waits when attacking costs mana
- **r1-9** (upgraded-1231 game 8, turn 11; big, mana, missing-rule, card): Kept Demolition Field in play from turn 11 to 29 while it lacked a color for the cards in hand. Better: Use it on a nonbasic land of an opponent to fetch the basic land that we lack.
  - Fix: Card behavior for Demolition Field: fetches the basic land of a color we lack
- **r2-2** (upgraded-r1 game 8, turn 23; big, engine, rule-ignored, deck): Used Myriad Landscape before combat, and paid the last two mana to attack past Ghostly Prison. When Terra hit there was no {2} left to bring back Venat. Better: Rule 3: the {2} for Terra goes before Myriad Landscape, which can wait until after combat.
  - Fix: Rule 2: what Terra pays to attack is kept as well, and no other creature attacks with her {2}
- **r3-1** (upgraded-r2 game 2, turn 24; big, engine, rule-ignored, deck, 2 times in 1 game): Terra hit twice with Vile Entomber in the graveyard and six lands, and {2} was not paid: Celes was cast after combat instead. In turn 30 nothing was left after Aurelia. Better: Pay {2}: a creature of four mana for two is better than anything we could cast.
  - Also: upgraded-r2 game 2, turn 30
  - Fix: Rule 3: the mana that Forge keeps for a spell after combat goes to Terra. In turn 30 everybody had a possible blocker, so spending it was right
- **r1-11** (upgraded-1231 game 2, turn 13; small, turn-order, wrong-rule, deck, 2 times in 2 games): Cast Coral Sword after combat damage, because rule 2 holds it until then: its +1/+0 and first strike did nothing. Better: Cast it before blocks or before damage, on an attacker that it saves or that then kills.
  - Also: upgraded-1231 game 3, turn 13
  - Fix: Rule 2: Coral Sword no longer waits until after damage (the mistake did not come back on the position)
- **r1-1** (upgraded-1231 game 8, turn 26; small, loose-cards, missing-rule, card): Put Coral Sword on Alexios, a borrowed creature that leaves in the next upkeep. Better: Put equipment on a creature that stays.
  - Fix: Card behavior: Coral Sword waits while Alexios is our only creature, and equipment goes on someone else
- **r1-10** (upgraded-1231 game 4, turn 7; small, mana, rule-ignored, card, shared: holds-draw-when-short-of-lands, 4 times in 1 game): Kept Night's Whisper in hand for four turns with two lands and Rakdos Carnarium, which it could not play. The table rule find-lands counts Carnarium as a land in hand, so it saw no need. Better: Cast it as soon as there is mana when we are short of lands.
  - Also: upgraded-1231 game 4, turn 11; upgraded-1231 game 4, turn 15; upgraded-1231 game 4, turn 19
  - Fix: Solved by the rule for lands that return a land: Carnarium can be played now
- **r3-2** (upgraded-r2 game 4, turn 34; small, graveyard, wrong-rule, card, 2 times in 1 game): Reanimate stayed in hand for almost thirty turns. Kazuul, a 5/4, was in a graveyard, but the rule wants a stronger creature. Better: For one mana a good creature is enough while we have the life for it.
  - Also: upgraded-r2 game 4, turn 38
  - Fix: Card behavior for Reanimate: with eight mana sources a decent creature will do

## Tunings

The minutes of the scripts can overlap.

| Started | Minutes | Of the scripts |
|---|---|---|
| 2026-12-31 02:37:09 | 150.3 | `sim.sh turn` 45x 42.5, `test.sh` 29x 16.5, `build.sh` 53x 15.7, `sim.sh run` 4x 8.4, `sim.sh ` 1x 0.0 |
