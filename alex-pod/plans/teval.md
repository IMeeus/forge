# Teval, the Balanced Scale

Fill the graveyard, attack with Teval to get lands back, and make a Zombie every time cards leave the graveyard. Finish with something huge.

This page says how the deck should be played. Change it freely; the code (`PodPlanTeval.java`) is written from it.
Whatever is not on this page, Forge decides.

## Order of play

1. Cast Teval as soon as possible, before combat and before anything else, so that everything that leaves the graveyard afterwards makes a Zombie.
2. Spend no mana in our own upkeep and draw step. See the new card first.
3. Hedron Crab mills ourselves, as long as our library has at least 25 cards.

## Teval's attack

4. Teval attacks when the defender has no blockers that kill it, and stays home otherwise. With 10 life or less, Forge weighs whether Teval is needed as a blocker.

## The graveyard

5. When a spell with delve exiles cards, take them in this order: used-up spells and artifacts; lands, except the last two; small creatures; then the last two lands and cards that can be used from the graveyard (Life from the Loam, Drownyard Temple, Reassembling Skeleton, Gravecrawler, Woe Strider, Wonder, cards with flashback); good creatures; Jarad and the giants last.
6. Getting Jarad back costs a Swamp and a Forest: only with eight or more lands.
7. Victimize never sacrifices Teval: keep it until we have another creature.

## Big spells

8. Living Death: only when we gain clearly from it (a good flyer's worth or more), gain more than every opponent, and have the best board afterwards. Our Zombies and Teval count as lost.
9. Necromantic Selection: when the opponents together lose at least twice as much as we do, and at least three creatures.
10. Lord of Extinction: from ten cards in all graveyards together, and only with Jarad in play or a way to bring him back when he dies: Meren, Memorial to Folly, Phyrexian Reclamation, Nyx Weaver, Conduit of Worlds or Kotis in play or in hand, or Victimize, Timeless Witness, Shigeki, Living Death or Afterlife from the Loam in hand. Otherwise he stays in hand. We do not plan for exile. Consuming Aberration: from five cards in the opponents' graveyards.

## The combo: Jarad with a giant

Jarad sacrifices a giant (Lord of Extinction, Consuming Aberration or Multani), and every opponent loses life equal to its power.

11. Work towards it: with one half in play or in hand, get the other half back from the graveyard before anything else (Meren, Timeless Witness, Memorial to Folly). With both halves in the graveyard, Victimize returns the pair. With one half in play, cast the other first.
, Jarad may come back for a Swamp and a Forest from six lands on.
13. Jarad sacrifices a creature when:
    - it kills at least one opponent. He takes the smallest creature that is big enough, and Teval only if nothing else will do;
    - or a giant takes at least half the life of every opponent;
    - or a giant with 10 or more power is about to be removed.

## Digging

The deck has no tutors, so it finds the combo by turning over as many cards as it can. All of this stops when our library is down to 15 cards.

14. Cast Grisly Salvage, Grapple with the Past, Forbidden Alchemy, Satyr Wayfinder, Stitcher's Supplier and Welcome the Dead in our own main phase as soon as there is mana for them, after Teval and the combo.
15. Use Skull Prophet, Shigeki and Tasigur to turn over cards at the end of the turn before ours, with the mana that is left.
16. When such a card lets us keep one: take the half of the combo we miss, or either half if we have none and at least four lands.
17. Phyrexian Reclamation, Nyx Weaver, Shigeki's channel and Conduit of Worlds fetch the missing half too. Conduit only when we can pay for the card.
