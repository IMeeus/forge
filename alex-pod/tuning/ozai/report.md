# Findings of ozai

Made by `findings.mjs report`. New are the findings that were first seen in that look.

| Look | Date | Run | Code | Games read | New: big | Debatable | Small |
|---|---|---|---|---|---|---|---|
| 1 | 2026-12-30 | ozai-t2-r1 | 76f76a4a6b | 10 | 10 | 2 | 9 |
| 2 | 2026-12-30 | ozai-t2-r2 | 3570be383b | 10 | 7 | 2 | 6 |
| 3 | 2026-12-30 | ozai-t2-r3 | 55e673bb17 | 10 | 7 | 0 | 5 |
| 4 | 2026-12-30 | custom-1230 | 4aafc58f60 | 8 | 2 | 0 | 4 |

## Waiting for Alex

- **r1-14** (ozai-t2-r1 game 5, turn 29; debatable, attacking, wrong-rule, deck, 2 times in 2 games): Better: Attack Thanos.
  - Situation: Ozai had 41 life and had just cast Ozai (7/7, trample) with all eight mana. His protection needs six mana to be left, and there was none. thanos had one creature, Thor (5/5).
  - Choice: Ozai stayed home.
  - Result: A turn later thanos took control of him, before he had attacked. Attacking thanos would have been safe from a block by Thor, killed Thor or dealt 7 damage, and made four mana.
  - Also: ozai-t2-r3 game 1, turn 34 (Ozai (6/6 through Heartless Summoning) was cast with five mana floating after an attack, so without flying, and stayed home. thanos had one possible blocker, Human Torch (3/2). The Coming of Galactus destroyed Ozai the next turn, before he had attacked.)
  - Option 1: As now (rule 2): he attacks only with six mana left or when nothing can block him; otherwise Forge decides, which sometimes attacks and sometimes not. Gains: He is seldom lost in combat. Risks: He sits still, and is removed before he has done anything.
  - Option 2: He also attacks a player when he survives every block by that player's creatures (as the table behavior commander-safety judges it) and is not needed at home. Gains: More attacks, and four extra mana each time. Risks: A trick or removal in combat kills him without the six mana.
  - Recommended: Option 2: it fits the plan to attack every turn, and four extra mana makes up for the smaller safety. The risk is a trick or removal in combat without six mana.
- **r1-13** (ozai-t2-r1 game 4, turn 23; debatable, wipes, wrong-rule, deck): Better: Cast Ozai, attack, and wipe later.
  - Situation: Ozai had six mana for the first time, enough to cast Ozai. jace had five 1/1 Soldier tokens, and nobody had an untapped creature that could block Ozai.
  - Choice: Blasphemous Act was cast for 4 mana to kill the five tokens, so there was not enough left for Ozai.
  - Result: A turn without Ozai, to be rid of five small tokens. It happened three more times: game 7, turn 24 (five Mites that can't block), game 7, turn 33 (The Rise of Sozin on seven Soldiers, at 40 life) and game 0, turn 27 (seven Soldiers and a Cadet).
  - Option 1: As now (rule 12): a good wipe always goes before Ozai, also when he can then not be cast that turn. Gains: The board is clear before he comes, so little can block or kill him. Risks: A whole turn of Ozai is lost to a few small tokens.
  - Option 2: When mana is short for both, Ozai goes first, unless the wipe keeps us alive or takes something serious: at least one strong creature, or attackers that would cost more than a third of our life. Gains: Ozai attacks a turn earlier against small boards. Risks: The tokens stay and can grow into a problem.
  - Option 3: When mana is short for both, Ozai always goes first unless the wipe keeps us alive. Gains: The fastest Ozai. Risks: A real board can block or kill him.
  - Recommended: Option 2. A few small tokens are not worth a turn without Ozai, but a real board is, and it would otherwise also block or kill him.
- **r2-14** (ozai-t2-r2 game 6, turn 31; debatable, turn-order, missing-rule, deck): Better: Remove the threat first, so that Ozai can attack.
  - Situation: Ozai was in play, but one big creature of an opponent made attacking too dangerous. In hand was Cruel Administrator, and with Warstorm Surge in play a creature that comes in also deals damage.
  - Choice: Ozai stayed home, and Cruel Administrator was cast after combat.
  - Result: Warstorm Surge then killed exactly the creature that Ozai had stayed home for, so he could have attacked. The same happened with Koh in game 1, turn 32.
  - Option 1: As now (rule 6): spells that do not help the attack wait until after combat. Gains: Opponents see less before they choose their blocks. Risks: Ozai misses attacks that he could have made safely.
  - Option 2: When Ozai stays home and a card in hand removes the creature he stays home for, cast that card before combat. Gains: An extra attack with Ozai. Risks: Hardly any: when he stays home there is no attack to save mana for.
  - Recommended: Option 2: it costs nothing, because when Ozai stays home there is no attack to save mana for.
- **r2-15** (ozai-t2-r2 game 9, turn 39; debatable, mana, missing-rule, deck): Better: Cast it late in the game when Ozai has become too expensive.
  - Situation: Late in the game Ozai was not in play and had become expensive: he cost 8 mana, and later 10. Heartless Summoning, which makes creatures cost 2 less but gives them -1/-1, had been in hand since turn 31.
  - Choice: Heartless Summoning stayed in hand to the end of the game. On turn 39 all 9 mana went unused.
  - Result: On turn 43 Ozai could not be cast. With Heartless Summoning he would have cost 8, which was enough.
  - Option 1: As now (rule 13): only with at most five lands and two creatures to cast. Gains: Our creatures keep their full size late in the game. Risks: Ozai can become too expensive to cast again.
  - Option 2: Also when Ozai is not in play and costs more than the mana we have, and there is mana left this turn. Gains: Ozai comes back a turn or two earlier. Risks: Every creature of ours gets -1/-1.
  - Recommended: Option 2: every creature gets -1/-1, but with an empty board that costs little, and Ozai comes back a turn or two earlier.

## Open

- **r3-7** (ozai-t2-r3 game 9, turn 36; big, removal, missing-rule, card, 2 times in 2 games): At 5 life, with Warstorm Surge and Fated Firepower (X=5), Koth and Iroh came in. Their 8 and 7 damage went to two creatures of dina, who had 13 life. Then everything attacked thanos for 74 at 40 life, and dina killed us a turn later. Better: Both at dina: 15 damage knocks her out, and the attack knocks out thanos. That wins the game this turn.
  - Also: custom-1230 game 9, turn 31 (The 14 damage of Cruel Administrator went at SAU's copy of Ozai. With the other two hits (10 and 12) at SAU, who had 24 life, SAU was out; it survived with 2.)
  - Noted: Idea: a card entry for Warstorm Surge that adds up the creatures still to cast, and aims at a player whom they knock out.
- **r4-2** (custom-1230 game 5, turn 28; big, attacking, wrong-rule, deck, 2 times in 2 games): At 4 life Ozai attacked dina, who had 30 life, and was then tapped. SAU's Army (11) and Sauron (7) attacked and knocked him out. Better: Stay home when the attack knocks nobody out and what can attack back is deadly.
  - Also: custom-1230 game 3, turn 49
- **r3-1** (ozai-t2-r3 game 0, turn 28; big, removal, wrong-rule, deck): Erebos's Intervention was cast for X=12 with all mana, right after Ozai attacked and before blocks. Ozai lost flying and indestructible, was blocked by Defiling Daemogoth and a Saproling, and died. Better: Choose X so that six mana stays, or cast it after blocks.
  - Noted: Idea: rule 5 counts what a spell costs without its X; let Erebos's Intervention leave six mana before blocks.
- **r3-2** (ozai-t2-r3 game 1, turn 51; big, big-cards, missing-rule, deck): Fated Firepower was cast for X=8 with all 11 mana, while Vindictive Warden was in play and jace had 6 life. Better: X=5 and three mana for Vindictive Warden: 6 damage to each opponent, which knocks jace out this turn.
  - Noted: Idea: rule 11 leaves three mana for Vindictive Warden when that knocks a player out.
- **r3-3** (ozai-t2-r3 game 2, turn 29; big, attacking, missing-rule, deck): dina had 7 life and one flying blocker. Ozai, Ran and Shaw and Lion Vulture attacked SAU (31 to 14 life). Ashling and Longshot attacked dina and died. Better: All on dina: she can't stop enough of it. The rules look at what Ozai does alone or at attackers nobody can block, not at how many blockers there are.
  - Noted: Idea: rule 3 also asks breaksThrough (it counts the blockers) for all attackers together when Ozai is in play.
- **r3-4** (ozai-t2-r3 game 3, turn 31; big, attacking, wrong-rule, table, shared: attacks-who-cannot-lose): jace had Darksteel Angel (he can't lose the game). Ozai attacked him on turn 31 (5 to -10 life) and again on turn 34, while SAU, at 29 life, had no creature on turn 31. Better: Attack SAU: 15 on turn 31, and most likely out on turn 34 instead of 37. Someone who can't lose comes last, also when commander damage would knock him out.
  - Noted: Idea: rule 3 skips a player who can't lose the game while another one can, also for commander damage.
- **r3-5** (ozai-t2-r3 game 4, turn 30; big, turn-order, missing-rule, deck): With 7 lands, Fists of Flame was cast before combat on Avatar Roku, who did not attack. After that only Cursed Mirror could be cast, with three five-drops in hand. We died two turns later without blockers. Better: Cursed Mirror and then a creature for five mana. Fists of Flame only on a creature that attacks, otherwise last.
  - Noted: Idea: Fists of Flame goes before combat only when its target attacks.
- **r3-6** (ozai-t2-r3 game 5, turn 22; big, turn-order, wrong-rule, deck): At 21 life against a big new board of jace, with 7 mana (land drop included), we cast Fire Nation's Conquest (+1/+0) and Read the Bones. Koh, the Face Stealer stayed in hand. jace attacked on turn 25 and took us to -1. Better: Koh: he exiles one of jace's creatures and is a 6/6 blocker. Cards that help an attack should not go first when we mostly stay home.
  - Noted: Idea: cards that only help an attack count for rule 6 only when Ozai attacks; Koh goes first when we stay home.
- **r4-1** (custom-1230 game 6, turn 42; big, attacking, missing-rule, deck): Insurrection took every creature, so nobody could block. 66 damage went at thanos, who had 32 life; jace, at 34 life, took 18, and four attackers went at his planeswalkers. jace survived and won three turns later. Better: Send The Ur-Sphinx (20 damage) at jace: then 38 hits jace and 46 hits thanos, which knocks out both and wins the game.
- **r3-9** (ozai-t2-r3 game 0, turn 16; small, mana, missing-rule, deck, 2 times in 2 games): Thriving Bluff was played tapped and Fire Sages cast; an untapped Swamp also allowed Longshot, Rebel Bowman. Better: Play the untapped land in a turn where it lets us cast more.
  - Also: ozai-t2-r3 game 9, turn 22 (Thriving Moor was played tapped after combat, while a Mountain in hand left mana for one more spell.)
  - Noted: Idea: choose the land by what it lets us cast this turn; possibly for the table.
- **r3-10** (ozai-t2-r3 game 2, turn 13; small, loose-cards, missing-rule, forge, 2 times in 2 games): A Swamp was discarded at the end of the turn with 4 lands in play and Ozai still two mana away. Better: Keep the lands that Ozai needs and discard the worst spell.
  - Also: custom-1230 game 8, turn 22 (A Swamp was discarded with 5 lands in play and Ozai costing 6.)
  - Noted: Idea: Forge's choice of what to discard should count the cost of the commander, as with r2-12.
- **r4-5** (custom-1230 game 8, turn 38; small, turn-order, missing-rule, card, 2 times in 2 games): Mai, Scornful Striker was cast before our own noncreature spell, which then cost us 2 life. Better: Cast the noncreature spells first, then Mai.
  - Also: custom-1230 game 3, turn 49
- **r3-11** (ozai-t2-r3 game 3, turn 28; small, attacking, missing-rule, deck): Combustion Man (4/6) stayed home while jace's only possible blocker was a 0/1 Kobold and the biggest creatures of SAU were tapped. With Fated Firepower (X=8), his attack costs jace 12 life or a permanent. Better: Attack along with Ozai.
  - Noted: Idea: let creatures attack along where they survive every block, as proposed in r1-14.
- **r3-12** (ozai-t2-r3 game 4, turn 20; small, turn-order, missing-rule, deck): With 5 lands, Iroh's Demonstration (3 mana) was cast on Dina instead of a creature for five mana. Better: Use all mana for the creature.
  - Noted: Idea: with mana for a five-drop, removal of a small creature waits.
- **r3-13** (ozai-t2-r3 game 5, turn 14; small, turn-order, missing-rule, deck): Expedite was cast on Firebending Student after combat. Better: Cast it before damage: prowess then adds 1 damage, and 1 mana when it is before the attack.
  - Noted: Idea: Expedite before the attack, on a creature with prowess or on one that just came in.
- **r4-3** (custom-1230 game 0, turn 10; small, loose-cards, missing-rule, card): Zuko, Conflicted chose on his very first turn to be exiled and to go to an opponent. The opponent, SAU, made the same choice with him on turn 15. Better: First draw a card, add {R} and take the counter; giving him away comes last.
- **r4-4** (custom-1230 game 8, turn 35; small, mana, missing-rule, card): With Koth, the Geomancer in play a Swamp was played while a Mountain was in hand, so his extra red mana was missed. Better: Play a Mountain first when Koth is in play.
- **r4-6** (custom-1230 game 8, turn 18; small, loose-cards, missing-rule, deck): The Rise of Sozin was discarded at the end of the turn, while Foggy Swamp Visions, which this deck never casts, stayed in hand. Better: Discard a card that is never cast before any other.

## Not fixed

- **r1-7** (ozai-t2-r1 game 8, turn 19; big, blocking, missing-rule, card): Lion Vulture, our only flyer, attacked while Jace had Akroma and Archfiend of Despair. The Archfiend makes a player lose at end of turn what he lost in it, so their 12 damage cost 24 life: exactly dead. The AI counted 12. Better: Count the damage of a player with Archfiend of Despair double. Lion Vulture then stays home and blocks.
  - Why: The damage of a player with Archfiend of Despair now counts double, also when choosing blocks. In this position Lion Vulture still attacks: 24 of our 28 life does not kill us, so Forge would not have blocked with it, and keep-defence only counts blocks that Forge would make. Another player took the last 4
- **r1-20** (ozai-t2-r1 game 5, turn 43; small, big-cards, missing-rule, card): Insurrection stayed in hand while Dina, the last opponent, had Jumbo Cactuar (+9999/+0 when it attacks) as her only other creature: taking it would have won at once. We won a turn later. Better: Cast Insurrection and attack with Jumbo Cactuar.
  - Why: Rare; it would have to count what Jumbo Cactuar gets when it attacks
- **r2-12** (ozai-t2-r2 game 9, turn 31; small, mana, forge-bug, forge): Canyon Slough, the only land in hand, was cycled for two mana while Ozai cost 8 and we had 7 lands. A land came in time, by luck. Better: Play it as a land: Forge looks only at the costs in our hand and not at the commander.
  - Why: Nothing tried: this is Forge's own choice of lands, which counts the costs in our hand and not the commander

## Fixed

- **r1-1** (ozai-t2-r1 game 1, turn 21; big, wipes, wrong-rule, deck): With 8 mana and Ozai castable for 8, Blasphemous Act was cast first for one mana on six Soldier and three Spawn tokens. Jace had no untapped creature, 16 life and 16 commander damage: Ozai would have knocked him out this turn. The next chance came a round later. Better: Cast Ozai and knock Jace out. A wipe may not keep Ozai from being cast when he knocks a player out this turn.
  - Fix: Rule 12: a wipe waits when Ozai can be cast instead, not both, and he knocks a player out this turn. Also: he counts as lost to a wipe that leaves less than six mana, though he is still indestructible before paying
- **r1-2** (ozai-t2-r1 game 4, turn 31; big, wipes, wrong-rule, deck): The Rise of Sozin was cast before combat with Ozai in play and 9 mana, so it killed him together with eleven creatures of the opponents. Better: Attack with Ozai first: that makes four mana, so after combat The Rise of Sozin leaves six and he survives it.
  - Fix: Rule 12: when only the mana of his attack leaves six, he attacks first and the wipe waits until after combat; cards playable from exile count too. Checked with a rule test only: the position misses the effect that lets us play the card, and the replayed game went another way (the mistake did not come back on the position)
- **r1-3** (ozai-t2-r1 game 4, turn 47; big, mana, wrong-rule, deck): With 11 mana after combat, Harvester of Souls (6) and Fang (5) in hand and 10 life, seven mana went into the flashback of Solstice Revelations. It found Mai (2 mana), and nothing else could be cast. Both creatures would have been blockers; we died a round later. Better: First cast what is in hand: Harvester of Souls and Fang. The flashback takes what is left.
  - Fix: Rule 8: Solstice Revelations comes after the other spells
- **r1-4** (ozai-t2-r1 game 5, turn 25; big, mana, missing-rule, card): With six untapped lands and Warstorm Surge (6) in hand, Rakdos Carnarium was played first and returned an untapped Mountain. With five mana left nothing was cast that turn. The same in game 4, turn 19 (The Legend of Roku for 4 was no longer possible, a two-mana spell was cast) and game 9, turn 9 (Night's Whisper). Better: Tap the lands for the spell first and play Rakdos Carnarium after it, returning a tapped land.
  - Fix: Card: Rakdos Carnarium is played after combat and after all spells, and returns a tapped land
- **r1-5** (ozai-t2-r1 game 4, turn 19; big, mana, missing-rule, card): Four untapped lands and The Legend of Roku (4) in hand: Rakdos Carnarium was played first and returned an untapped Swamp, so only Firebender Ascension (2) could be cast. Better: Cast The Legend of Roku with the four lands, then play Rakdos Carnarium and return a tapped land.
  - Fix: The same as r1-4
- **r1-6** (ozai-t2-r1 game 9, turn 5; big, turn-order, wrong-rule, deck): With two lands and Night's Whisper in hand nothing was cast, on turns 5 and 9, because the hand was full. The card stayed in hand until turn 29, and lands were discarded at the end of turns 9 and 13 anyway. Better: Cast Night's Whisper on the second turn: the mana is lost otherwise, and discarding the worst of nine cards is better than not drawing.
  - Fix: Rule 14: with at most five lands and a land in hand, cards that draw are cast after the other spells, also with a full hand
- **r1-8** (ozai-t2-r1 game 4, turn 47; big, attacking, missing-rule, card): We controlled Archfiend of Despair (6/6 flyer). Jace had 12 life and no flyer: 6 damage and 6 more at end of turn would have knocked him out. It attacked Sauron with 21 life. Jace killed us three turns later. Better: Attack Jace: with the Archfiend 6 damage counts as 12.
  - Fix: Card: with Archfiend of Despair we attack the player it knocks out when counted double
- **r1-9** (ozai-t2-r1 game 2, turn 16; big, turn-order, missing-rule, table): Longshot (4) and Vindictive Warden (3) were exiled by Light Up the Stage and playable until the end of this turn. With four mana Ashling was cast from our hand, and both exiled cards were lost. Better: Cast Longshot from exile, and Ashling next turn. What can only be played this turn goes before what stays in our hand.
  - Fix: Table behavior expiring-first. Checked with a rule test: the position misses the effect, and the replayed game did not get there because of r1-18 (the mistake did not come back on the position)
- **r1-10** (ozai-t2-r1 game 0, turn 19; big, attacking, forge-bug, deck): Zhao (3/4), our only creature, attacked Dina, who had six creatures to block with, and died in a double block. Jace had no creatures at all, 35 life and a planeswalker with 6 loyalty. Forge draws one of the opponents who are about equally threatening, without looking at who can block. Better: Attack Jace. Without Ozai our attackers go to a player who has no creature that can block, if there is one.
  - Fix: Rule 3: without Ozai the others go for a player they knock out, then one where most of them survive any block. Rule test; the old code did not repeat it, because Forge picks the defender at random (the mistake did not come back on the position)
- **r2-1** (ozai-t2-r2 game 3, turn 27; big, big-cards, wrong-rule, deck): With 8 mana and Insurrection in hand, Ozai was cast first (rule 1) and then stayed home. All creatures together had about 55 power, against opponents at 10, 28 and 48 life. Better: Cast Insurrection first: it knocks out one or two players this turn. It won the game a round later.
  - Fix: Insurrection goes before Ozai when it can knock a player out (rule 1)
- **r2-2** (ozai-t2-r2 game 7, turn 38; big, attacking, missing-rule, deck): Hall of Echoes became a second Ozai, mana for flying was there, thanos had 19 life and no flyers. Only Lion Vulture attacked, for 3. The game was lost on turn 41. Better: Attack with both Ozais and Lion Vulture: 21 damage that nobody can block. The rules only look at what one Ozai does alone.
  - Fix: All attackers that nobody can block attack when together they knock a player out (rule 2)
- **r2-3** (ozai-t2-r2 game 7, turn 40; big, attacking, missing-rule, deck): Fated Firepower was cast for X=10 before combat while Ozai was stolen, and then nothing attacked. Lion Vulture flies and would have hit thanos, at 16 life, for at least 16. Better: Count the bonus of Fated Firepower for every attacker, and attack when together they knock a player out.
  - Fix: Same as r2-2, with the bonus of Fated Firepower for each attacker (rule 2). The position crashes because Ozai was stolen, so only a rule test checks it (the mistake did not come back on the position)
- **r2-4** (ozai-t2-r2 game 0, turn 37; big, turn-order, wrong-rule, deck): Avatar Roku, Firebender was cast after combat and Ozai stayed home. SAU had 17 life, dina 18, and neither had a flyer. Better: Cast Roku before combat: an attack then gives ten mana, so with what floated Ozai gets +3/+0 five times or more and knocks a player out this turn.
  - Fix: Avatar Roku, Firebender comes before combat, and what +3/+0 adds counts for a knockout (rules 2 and 6)
- **r2-5** (ozai-t2-r2 game 8, turn 36; big, turn-order, wrong-rule, deck): Avatar Roku, Firebender was cast after combat, because rule 5 held it for the mana Ozai needs. dina, at 22 life, survived the attack with 9. Better: Cast Roku before combat: the attack itself then gives the six mana Ozai needs, and +3/+0 five times knocks dina out.
  - Fix: Avatar Roku, Firebender comes before combat (rule 6); +3/+0 also pays for the life that blockers with lifelink gain (rule 7)
- **r2-6** (ozai-t2-r2 game 0, turn 40; big, attacking, missing-rule, deck): Ozai stayed home with Avatar Roku, Firebender in play, six mana floating and SAU at 17 life without flyers. We lost 5 life more before he finally attacked. Better: Count what Roku's +3/+0 adds when we ask whether Ozai knocks a player out: here far more than 17.
  - Fix: What +3/+0 from Avatar Roku adds counts for a knockout (rule 2)
- **r2-7** (ozai-t2-r2 game 2, turn 25; big, loose-cards, missing-rule, card): Koh, the Face Stealer took the abilities of Smothering Abomination, which has to sacrifice a creature every upkeep. A Soldier went on turn 25 and Koh himself on turn 29. Better: Koh takes the abilities of a card without such a cost, or of none.
  - Fix: CardBehavior: Koh takes no card that makes us sacrifice something every turn. The choice was made on turn 22 in another player's turn, so a rule test checks it and not the position (the mistake did not come back on the position)
- **r1-11** (ozai-t2-r1 game 3, turn 20; small, attacking, forge-bug, deck): Iroh, Dragon of the West (4/4 haste) attacked Jace, who blocked with both Insect tokens (2/1) and killed him. Sauron had one untapped creature, an Army token. Better: Attack Sauron, where he survives any block.
  - Fix: The same as r1-10
- **r1-12** (ozai-t2-r1 game 0, turn 39; small, blocking, wrong-rule, table): At 12 life, with five Cadets of Jace that hit back for about 14, Zuko, Avatar Hunter attacked Vraska and died to two blockers. The rule keep-defence is only asked when a creature attacks a player, not when it attacks a planeswalker. Better: Zuko stays home as a blocker.
  - Fix: Table behavior keep-defence also holds for attacks on planeswalkers
- **r1-15** (ozai-t2-r1 game 1, turn 9; small, mana, missing-rule, deck): Fists of Flame was cast before combat with two of our four mana. Zhao's attack then made two red mana that was lost, and Morbid Opportunist (3) could not be cast after combat. Better: Attack, cast Fists of Flame on Zhao with his own two mana after blocks, and Morbid Opportunist after combat.
  - Fix: Rule 7: Fists of Flame waits for the firebending mana, after blocks
- **r1-16** (ozai-t2-r1 game 1, turn 28; small, mana, missing-rule, table): A Swamp was played from our hand while another Swamp, exiled by The Legend of Roku, could only be played this turn. The same in game 6, turn 20. Better: Play the land from exile and keep the one in hand.
  - Fix: Table behavior expiring-first, for lands
- **r1-17** (ozai-t2-r1 game 5, turn 36; small, removal, missing-rule, card): Iroh's Demonstration dealt 1 damage to each creature of the opponents and killed one Pest token. Carnage (4/3) and Captain America (3/3) were in reach of its other mode. Better: 4 damage to a creature that matters; 1 damage to each only when that kills several.
  - Fix: Card: 4 damage when that kills what matters, 1 damage to each when that kills at least two
- **r1-18** (ozai-t2-r1 game 2, turn 12; small, turn-order, missing-rule, card): On three lands Light Up the Stage was cast for its full three mana instead of Electro. We could then only cast one of the two exiled spells in time. Better: Electro first. Light Up the Stage for {R} after an opponent lost life, or when there is nothing else to cast.
  - Fix: Card: for its full cost only after combat and after all other spells
- **r1-19** (ozai-t2-r1 game 4, turn 35; small, loose-cards, forge-bug, card): The second chapter of The Rise of Sozin did nothing: Forge's AI did not choose a target opponent. The same in game 5, turn 41 and game 7, turn 37. Better: Name the best card that the biggest threat can still play, such as a commander-like bomb in its graveyard.
  - Fix: Card: the second chapter searches the opponent whose card is named; seen resolving in game 7 played again, though then still at the wrong opponent. The name is Forge's choice, the best card of any opponent
- **r1-21** (ozai-t2-r1 game 0, turn 26; small, mana, forge-bug, card): Electro died in Martial Coup and we paid X=0 for his last ability, with two untapped Swamps. (Seen while reading; it was also on the old list in the class comment.) Better: Pay everything that is left: 2 damage to a player.
  - Fix: Card: pay all we can when Electro leaves play
- **r2-8** (ozai-t2-r2 game 2, turn 25; small, attacking, missing-rule, deck): Avatar Roku (the back of The Legend of Roku) attacked SAU on turn 25 and died to a blocker with deathtouch. Better: Avatar Roku makes Dragons and mana; attack only where he survives any block.
  - Fix: Avatar Roku only attacks where he survives any block (rule 3)
- **r2-9** (ozai-t2-r2 game 2, turn 17; small, turn-order, wrong-rule, deck): Night's Whisper could be played until the end of the turn, but Firebender Ascension and Cursed Mirror went first and it was lost: rule 14 puts it last. Better: A card that expires this turn keeps the place that the table gives it.
  - Fix: A card that expires this turn keeps the place of the table behavior (rule 14)
- **r2-10** (ozai-t2-r2 game 8, turn 27; small, attacking, missing-rule, deck): Iroh, Dragon of the West (4/4) attacked planeswalker Jace into an untapped 5/5 Shark and died for nothing, after two mana was paid to be allowed to. Better: Creatures attack a planeswalker only where they survive any block.
  - Fix: Creatures only attack a planeswalker where they survive any block (rule 3)
- **r2-11** (ozai-t2-r2 game 9, turn 19; small, loose-cards, forge-bug, card): Foggy Swamp Visions was cast for X=0 and did nothing. Better: Keep it, or cast it for the creatures in the graveyards.
  - Fix: CardBehavior: never cast, because Forge only knows X=0
- **r2-13** (ozai-t2-r2 game 1, turn 32; small, loose-cards, missing-rule, card): Koh, the Face Stealer paid 1 life to choose a card while none was exiled with him. Better: Only when there is a creature to choose.
  - Fix: CardBehavior: Koh only chooses when he exiled a good creature

## Time limits and crashes

- ozai-t2-r1: game 0, turn 50, jace took 12 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome
- ozai-t2-r1: game 0, turn 56, jace took 17 s in ComputerUtilCombat.canGainKeyword < ComputerUtilCombat.hasKeyword < ComputerUtilCombat.damageDestroysAttacker < ComputerUtilCombat.canDestroyAttacker
- ozai-t2-r2: stopped at the time limit: game 9
- ozai-t2-r2: game 9, turn 56, thanos took 21 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome
- ozai-t2-r3: game 0, turn 28, ozai took 14 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome < OzaiBehavior.isNeededAtHome
- ozai-t2-r3: game 5, turn 32, jace took 47 s in ComputerUtilCombat.diesWhenAttacking < ComputerUtilCombat.canDestroyAttackerBeforeFirstStrike < ComputerUtilCombat.damageDestroysBlocker < ComputerUtilCombat.canDestroyBlocker
- custom-1230: game 6, turn 40, thanos took 11 s in TableAttackBehavior.afterThisTurn < TableAttackBehavior.lifeLostNextTurn < TableAttackBehavior.isNeededAtHome

## Tunings

The minutes of the scripts can overlap.

| Started | Minutes | Of the scripts |
|---|---|---|
| 2026-12-30 20:29:28 | 80.8 | `sim.sh turn` 50x 13.1, `sim.sh run` 3x 12.9, `build.sh` 23x 11.2, `test.sh` 17x 10.5, `sim.sh log` 4x 8.5 |
