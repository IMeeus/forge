# Cloud, Ex-SOLDIER

Get Cloud to 7 power, protect him, and put every further piece of equipment on another attacker. Cloud draws a card for each equipped attacker, and makes two Treasures with 7 or more power.

This page says how the deck should be played. Change it freely; the code (`CloudStrat.java`) is written from it.
Whatever is not on this page, the table rules decide, and after that Forge.

## Casting Cloud

1. With equipment in play: cast Cloud before combat as soon as there is mana, ahead of everything else.
2. With equipment only in hand: play the equipment first, but with no creature in play, a creature you can cast goes before it. Cloud follows the same turn if there is mana for both, otherwise the next turn.
3. Without any equipment: other creatures, ramp and card draw first. Cast Cloud only if the mana would otherwise go unused.
4. After Cloud dies the same rules hold, whatever the extra cost.

## Equipment

5. Cloud gets equipment in this order:
   1. **7 power.** Hero's Blade, Conqueror's Flail, Wrecking Ball Arm or Colossus Hammer do it alone. Cloud's free attach takes the Hammer first, because equipping it costs 8.
   2. **Protection.** Champion's Helm, then Darksteel Plate. Lightning Greaves always last: shroud also stops our own equips.
   3. **Getting through.** Trailblazer's Boots against a player with a nonbasic land, or trample from Behemoth Sledge or Hero's Heirloom, above all with the Hammer.
   4. **The rest goes to other attackers**, one piece each: Explorer's Scope, Sword of the Animist, Mask of Memory and so on.
6. Getting through goes before protection when a blocker could kill Cloud this turn, or when it knocks a player out.
7. Skullclamp goes on creatures with 1 toughness, such as Soldier tokens. Without those, on a spare attacker.
8. Armory Automaton picks up spare equipment, never what Cloud needs.

## Attacking

9. Cloud attacks when he survives (table rule `commander-safety`), or when it knocks a player out, by damage or by 21 commander damage.
10. Cloud's target: a player he can finish; then the biggest threat; then the next player he can attack safely.
11. Cloud stays home if the hardest attack by one opponent would otherwise cost more than a third of our life before our next turn, and he makes that less. Not when his attack knocks a player out.
12. When Cloud attacks, equipped creatures attack along if they survive, or if they are cheap: a token, or mana value 2 or less. Puresteel Paladin, Professor Hojo, Bugenhagen and Cid only when they survive.
13. Unequipped creatures attack only when they survive. Without Cloud attacking, that holds for everyone.
14. Same target as Cloud, or another player if a creature is only safe there.
15. Keep enough blockers home that the opponents can't kill us before our next turn, unless this attack wins the game.

## Order of a turn

16. Land and mana rocks first, if they make something else possible this turn. Then Cloud.
17. Helpers before equipment: Puresteel Paladin, Cid, Barret (Avalanche Leader), Professor Hojo. Only with mana left for at least one piece of equipment. Exception: Hero's Blade before a legendary creature, because it then attaches for free.
18. Cast and attach equipment before combat.
19. After combat: creatures that can't attack and add nothing to the combat, ramp, and what Cloud drew. Move Lightning Greaves to Cloud if another creature had them for haste.
20. Spend Treasures freely on Cloud, equipment or a creature that makes a difference right away. Otherwise keep them: they count as artifacts for Dispatch, Puresteel Paladin and Bronze Guardian.
21. Tifa comes down as soon as an attacker with 7 or more power can get through.

## Protection spells

22. When something would destroy or kill Cloud, use the cheapest that works: Zack Fair, then Ultimate Magic: Holy, then Clever Concealment.
23. Against exile, return to hand or shuffling away: only Clever Concealment.
24. Against a board wipe, if we would lose Cloud or at least two other creatures worth keeping: Holy if it destroys or deals damage, Concealment against any kind.
25. When we would die this turn: always Holy, if it can be cast from exile.
26. Foretell Holy with mana that is left over, never instead of creatures or equipment.
27. With Cloud in play and one of these in hand, keep its mana open from **7 lands and other mana sources** on (to be tested).
28. Zack Fair stays home, holding a spare piece of equipment.

## Our own board wipes

When to wipe: table rule `board-wipes`. Only for this deck:

29. With Holy in hand and mana for both, cast Holy first.
30. Austere Command never destroys all artifacts. Of the other modes, choose the two that hurt the opponents most compared with us.
31. Foretell Ultimate Magic: Meteor when possible: cast from exile it also destroys an artifact or land of each opponent.
32. Cloud's Limit Break: Cross-Slash or Blade Beam on dangerous tapped creatures. Omnislash by the bar of `board-wipes`, usually in an opponent's turn after they attack.

## Removal

When a target is worth it: table rule `save-removal`. Only for this deck:

33. Dispatch only with three or more artifacts, unless tapping a blocker is enough for a knockout.
34. Chaos Warp preferably for what Dispatch can't handle.
35. Decimate when all four targets belong to opponents and at least two are worth removing. Never our own permanents.
36. Vandalblast overloaded when the opponents together have three artifacts worth destroying; for one mana only on a target that passes `save-removal`.
37. Yuffie takes the best artifact, preferably equipment or strong mana. With nothing worth taking she can still come down as a creature.

## The big cards

38. Sephiroth attacks together with Cloud and as many equipped creatures as possible. The cell counter goes on an attacker without equipment. His trigger resolves before Cloud's.
39. Vincent gets equipment right after Cloud, up to 7 power, and attacks when he can get through.
40. Hellkite Tyrant attacks the player with the most artifacts, as long as it survives. From **15 artifacts** of our own (to be tested), protect it and stop spending Treasures: with 20 in our upkeep we win.
41. Lifestream's Blessing: foretell it with mana that is left over. Cast it from 7 power on, preferably from exile.
42. Secret Rendezvous: give the cards to the opponent who is the smallest threat.
43. Summon: Kujata before combat, on a turn when it can attack right away.

## The graveyard

44. Get back first the equipment that is highest in rule 5 and not in play. For creatures: Sephiroth, Hellkite Tyrant, Tifa, Vincent, then the best other one.
45. Red XIII and Elena wait until there is something worth getting back, unless we need a creature now.
46. Sephiroth's own return sacrifices only a token or cheap creature, never Cloud.
47. Scavenger Grounds only when an opponent's graveyard is about to become dangerous (Teval with Living Death or a large Lord of Extinction), and not when ours holds something we want back.

Left to Forge and the aggro style until the logs show a problem: ramp, Furious Rise, Harmonize, Bonders' Enclave and everything else.
