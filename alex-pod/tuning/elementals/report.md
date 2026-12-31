# Findings of elementals

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-31 | upgraded-1231 | fe2248b956 | 10 | 4 | 0 | 1 |
| 2 | 2026-12-31 | upgraded-r1 | 3c61b041ce | 10 | 5 | 0 | 2 |
| 3 | 2026-12-31 | upgraded-r2 | 2c8d1dfa78 | 10 | 7 | 0 | 0 |
| 4 | 2026-12-31 | upgraded-r3 | 5ccd516f77 | 10 | 4 | 0 | 1 |
| 5 | 2026-12-31 | upgraded-r4 | db74083e04 | 10 | 6 | 0 | 0 |

## Open

- **r5-5** (upgraded-r4 game 1, turn 14; big, engine, missing-rule, table, shared: attacks-past-an-open-player, 2 times in 2 games): Risen Reef with myriad attacked Black Panther's player, where King T'Challa could block and killed it. The two other opponents had no creatures. All three are attacked by myriad anyway, so only the original was at risk. Eclipsed Flamekin died the same way in game 6. Better: Let the original attack a player without blockers, and the copies attack the others.
  - Also: upgraded-r4 game 6, turn 15
- **r5-1** (upgraded-r4 game 8, turn 27; big, goal, missing-rule, card, shared: advokist-deal-with-one-opponent-left, 6 times in 1 game): Every turn we took the two +1/+1 counters of Orzhov Advokist, whose player was our only opponent left. Our creatures then could not attack that player: Jubilation grew to 5/5 and more without ever attacking, and the attack of Impulsivity's encore was lost as well. Better: With one opponent left, refuse the counters: nobody else can be attacked, so taking them means that we can not win.
  - Also: upgraded-r4 game 8, turn 26; upgraded-r4 game 8, turn 28; upgraded-r4 game 8, turn 29; upgraded-r4 game 8, turn 30; upgraded-r4 game 8, turn 31
- **r5-2** (upgraded-r4 game 8, turn 26; big, big-cards, missing-rule, card): Impulsivity cast Fast Forward for free with one opponent left. Goaded creatures then have to attack us: four of them did, for 16 damage, and Impulsivity died as a blocker. Better: With one opponent left, goading all creatures only sends them at us: choose another card, or nothing.
- **r5-3** (upgraded-r4 game 0, turn 51; big, attacking, wrong-rule, table): Nelly's player was at 11 life with one creature and Ghostly Prison, {2} for each attacker. About eight mana went to Mass of Mysteries and Path to Exile, and then there was only mana for Jegantha to attack: 11 to 6. Better: Keep the mana for the attack: with all lands, seven of our eleven attackers could be paid for, and that knocks the player out.
- **r5-4** (upgraded-r4 game 2, turn 32; big, wipes, wrong-rule, card): Impulsivity chose Blasphemous Act in our graveyard but did not cast it. We had Impulsivity and Flamebraider against eight creatures, seven of them Terra's, and were knocked out in turn 37. Better: Cast it for free: it takes eight creatures for two of ours.
- **r5-6** (upgraded-r4 game 7, turn 34; big, attacking, missing-rule, table): Attacked Black Panther's player with Jegantha, Vernal Sovereign and the large token while all damage to that player was prevented by Morningtide's Light, until their next turn. Nothing happened, and three creatures were tapped. Better: Attack another player: a player to whom all damage is prevented is no target.

## Not fixed

- **r3-4** (upgraded-r2 game 4, turn 25; big, wipes, rule-ignored, table): Shatter the Sky stayed in hand at 20 life, with two creatures of ours, one of which had a shield counter, against eight of the others. We were knocked out three turns later. Better: Cast the wipe: it takes eight creatures of the opponents for a token of ours.
  - Why: No mistake: Shatter the Sky costs two white mana, and only one land could make white
- **r4-3** (upgraded-r3 game 9, turn 18; big, wipes, wrong-rule, table, shared: wipe-into-indestructible): Cast Blasphemous Act while Terra had Selfless Spirit in play. Terra sacrificed it, so all the other Terra creatures survived, and the wipe took only single creatures of the others and our own. Better: Do not count creatures that their controller can make indestructible for free: then this wipe is not worth it.
  - Why: No mistake on a closer look: for two mana and a Foundation Breaker it takes Nelly, King T'Challa, the token and Selfless Spirit. The table rule board-wipes no longer counts what Selfless Spirit saves, and this wipe is still worth it.
- **r1-5** (upgraded-1231 game 3, turn 24; small, loose-cards, forge-bug, forge): Cream of the Crop stayed in hand all game in games 3, 5 and 7: its script says that the AI can't play it. Better: Nothing that is worth building: the card does little for the AI.
  - Why: Cream of the Crop does too little for the AI to be worth building
- **r4-5** (upgraded-r3 game 4, turn 21; small, attacking, missing-rule, table): Maelstrom Wanderer attacked Nelly, who had two untapped creatures that killed it together, while Black Panther had no creatures at all. Better: Attack Black Panther with it.
  - Why: Small, and it depends on the block: in the kept turn nobody blocks and it deals 7. Sending each attacker to whoever has no blockers would change Forge's way of choosing whom to attack.

## Fixed

- **r1-2** (upgraded-1231 game 7, turn 39; big, engine, wrong-rule, deck, 4 times in 3 games): Flamekin Village gave Shriekmaw haste and Mass of Mysteries gave it myriad, but only Mass attacked, although Black Panther had no creature left to block. In game 5, turn 45, Risen Reef got myriad and stayed home while Omnath attacked; in game 9 it was Mulldrifter. Better: Give myriad to a creature that will attack, and then let it attack.
  - Also: upgraded-1231 game 7, turn 42; upgraded-1231 game 5, turn 45; upgraded-1231 game 9, turn 31
  - Fix: In the turns that were played again it stayed home because we would have died without it as a blocker. Rule 6 now gives myriad to a creature that can leave, if there is one (the mistake did not come back on the position)
- **r3-1** (upgraded-r2 game 0, turn 27; big, engine, wrong-rule, deck, 3 times in 3 games): Distant Melody stayed in hand all game with six to ten Elementals in play: rule 10 puts it after all other spells, and those took the mana every turn. The same in games 6 and 7, with eight Elementals. Better: With five Elementals or more it draws more than any other card does: cast it first in the second main phase.
  - Also: upgraded-r2 game 6, turn 46; upgraded-r2 game 7, turn 41
  - Fix: Rule 10: with five Elementals and at most five other cards in hand Distant Melody goes first, also before combat
- **r4-1** (upgraded-r3 game 8, turn 36; big, attacking, missing-rule, table, 3 times in 3 games): One Elemental token wore Bloodthirsty Blade and had to attack somebody other than Nelly. Four 14/14 tokens and Horde of Notions were ready to knock Nelly out at 14 life with three blockers, but the token that had to attack was missing from that attack. An attack without it is not allowed, so Forge dropped everything: only the token attacked. Better: Keep the attack and add the creature that has to attack: Nelly is knocked out.
  - Also: upgraded-r3 game 5, turn 38; upgraded-r3 game 1, turn 38
  - Fix: New table rule forced-attackers: what has to attack joins the attack that we want, instead of Forge dropping all of it. In the kept turn Nelly is knocked out.
- **r1-1** (upgraded-1231 game 0, turn 36; big, wipes, missing-rule, table, shared: casts-creatures-before-its-own-wipe): Cast Risen Reef in the second main phase and then destroyed it with its own Shatter the Sky. Better: Cast the wipe first, and the creature after it or next turn.
  - Fix: Table rule board-wipes also counts Shatter the Sky, which lets players draw first
- **r1-3** (upgraded-1231 game 2, turn 19; big, engine, wrong-rule, card): With Ashling in play it evoked Endurance for {4}, though Endurance costs {1}{G}{G}. The creature was sacrificed, and its copy left at the end of the turn. Better: Evoke with Ashling only what costs more than {4}; cast the cheaper ones.
  - Fix: Card behavior for Ashling: no evoking of what costs {4} or less
- **r1-4** (upgraded-1231 game 9, turn 36; big, goal, wrong-rule, deck): With 19 lands and 16 Elementals it cast nothing for two turns, with Kindred Summons in hand. Rule 13 held it to save the library: with Yarok in play it counts two extra cards for each creature, although nothing in play draws cards. When it was cast on turn 38 it won the game. Better: Count the extra cards only while Risen Reef or Garruk's Uprising is in play: Kindred Summons puts the rest back on the bottom.
  - Fix: Rule 13: Kindred Summons counts an extra card per creature only with Risen Reef or Garruk's Uprising
- **r2-3** (upgraded-r1 game 4, turn 30; big, engine, wrong-rule, card): With Ashling it evoked Muldrotha for {4}, with the six mana to cast her. She does nothing when she enters or leaves, so all we got was one attack. Better: Evoke only creatures that do something when they enter or die.
  - Fix: Card behavior for Ashling: evoke only what does something when it enters or leaves; the sacrifice of evoke itself no longer counts as that
- **r2-4** (upgraded-r1 game 5, turn 31; big, attacking, missing-rule, table, 2 times in 1 game): Seventeen Plants of 3/4 stayed home while Terra, at 23 life, had no untapped creature. In turn 35 five Plants attacked Black Panther, and Terra kept 7 life. Better: When the creatures that can attack knock a player out and we survive the next turn, attack with as many as that takes.
  - Also: upgraded-r1 game 5, turn 35
  - Fix: Table rule safe-knockouts: whoever we can knock out safely is attacked, rather than a bigger threat
- **r2-5** (upgraded-r1 game 5, turn 38; big, wipes, wrong-rule, table): At 4 life it cast Shatter the Sky and destroyed about 45 creatures of its own. One Lightning Rager then knocked it out. Better: A wipe that leaves us without the blockers that keep us alive is no rescue.
  - Fix: Card behavior: with Rite of the Raging Storm in play every opponent has 5 more damage for us, so a wipe does not save us then
- **r2-6** (upgraded-r1 game 6, turn 18; big, mana, missing-rule, table, 2 times in 1 game): Played Forest and Plains in turns 14 and 18 while Frontier Bivouac and Thriving Moor were in hand. It had no source of blue or black, and could not cast Muldrotha until turn 26. Better: When we can not use all mana this turn, play the land that enters tapped and has the colors we lack.
  - Also: upgraded-r1 game 6, turn 14
  - Fix: New table rule tapped-lands
- **r2-7** (upgraded-r1 game 7, turn 29; big, removal, missing-rule, card): Two copies of Fury each dealt 4 damage to Brash Taunter, which is indestructible and deals the same damage to a player. We went from 20 to 6 life in one combat. Better: No damage to a creature that deals it back at us, such as Brash Taunter or Boros Reckoner.
  - Fix: Card behavior for Fury: its damage never goes to Brash Taunter or Boros Reckoner of an opponent
- **r3-2** (upgraded-r2 game 6, turn 43; big, engine, wrong-rule, deck, 2 times in 1 game): Kindred Summons stayed in hand with eleven to fourteen mana and many Elementals, and was discarded in game 7. Rule 10 puts it after all other spells. Better: With four Elementals or more it goes before other spells in the second main phase.
  - Also: upgraded-r2 game 6, turn 46
  - Fix: Rule 10: with four Elementals Kindred Summons goes first, also before combat
- **r3-3** (upgraded-r2 game 6, turn 43; big, wipes, wrong-rule, card): Impulsivity cast Promise of Loyalty from a graveyard for free, and it sacrificed twelve creatures of our own. Better: A wipe for free only when the opponents lose more, also one that lets each player keep a creature.
  - Fix: Card behavior: a wipe for free that lets everyone keep a creature is judged like the others
- **r3-5** (upgraded-r2 game 7, turn 39; big, engine, wrong-rule, card): With Ashling it evoked Omnath, Locus of Rage for {4}, with the mana to cast him for seven. The land was played before him as well. Better: Cast Omnath when there is mana for it: he stays, and brings a 5/5 with every land.
  - Fix: Card behavior for Ashling: evoke only what does something when it enters. A land waits for a creature with landfall that we can cast
- **r3-6** (upgraded-r2 game 2, turn 33; big, loose-cards, missing-rule, card): Used Jubilation's encore for all nine mana, though the token could not attack past Windborn Muse without more mana and nothing else of ours could attack. Avenger of Zendikar stayed in hand. Better: Encore only when the tokens can attack, with the mana for that.
  - Fix: Card behavior for the encore of Jubilation and Subterfuge: before combat, with the mana to attack
- **r3-7** (upgraded-r2 game 8, turn 21; big, mana, forge-bug, forge): Forge tried to pay generic mana with Jegantha, whose mana can't do that: Return of the Wildspeaker, Belonging and Vernal Sovereign all went back to hand, and the whole second main phase was lost. Better: Count Jegantha's mana only for colored mana, and cast Belonging or Vernal Sovereign with what is left.
  - Fix: Card behavior for Jegantha: not for costs with generic mana. Rule 1: nothing takes the mana for the first target before combat
- **r4-2** (upgraded-r3 game 5, turn 38; big, big-cards, missing-rule, card): Kindred Summons with six Elementals and twelve Plants in play named Plant. There is no Plant card in the library, so seven mana did nothing. Better: Name Elemental: six creatures from the library.
  - Fix: Card behavior for Kindred Summons: name the type with which it finds most, so one that is in our library. In the kept turn it finds six Elementals.
- **r4-4** (upgraded-r3 game 3, turn 31; big, attacking, missing-rule, card): Attacked Nelly with all twelve creatures at 7 life. Kazuul, Tyrant of the Cliffs gives its controller a 3/3 Ogre for each attacker that no {3} is paid for: eleven Ogres blocked everything, and then killed us. Better: Count {3} for each attacker against the player with Kazuul, and stay home when that can not be paid.
  - Fix: Card behavior for Kazuul: attacking his controller costs {3} for each attacker. In the kept turn only the Lamentation token, which leaves at the end of the turn anyway, attacks.
- **r2-1** (upgraded-r1 game 0, turn 27; small, loose-cards, missing-rule, card, 2 times in 1 game): Hoofprints of the Stag had eight counters and was never used, though there was mana. Better: Make the 4/4 flyer in our own turn as soon as there are four counters and spare mana.
  - Also: upgraded-r1 game 0, turn 30
  - Fix: Card behavior for Hoofprints of the Stag: make the 4/4 after combat with spare mana. In the kept turn all mana goes to Greenwarden of Murasa (the mistake did not come back on the position)
- **r2-2** (upgraded-r1 game 1, turn 25; small, loose-cards, missing-rule, deck): Incandescent Soulstoke stayed in hand from turn 25 to the end of the game, turn 57. Better: A creature that makes all Elementals larger is cast when there is mana.
  - Fix: New rule 14: Incandescent Soulstoke is cast. Forge itself never casts it

## Tunings

The minutes of the scripts can overlap.

| Started | Minutes | Of the scripts |
|---|---|---|
| 2026-12-31 02:37:08 | 150.4 | `sim.sh turn` 45x 42.5, `test.sh` 29x 16.5, `build.sh` 53x 15.7, `sim.sh run` 4x 8.4, `sim.sh ` 1x 0.0 |
