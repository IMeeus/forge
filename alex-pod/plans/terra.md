# Terra, Herald of Hope

Connect with Terra every turn: she mills two cards, flies, and for {2} brings a creature with power 3 or less back from the graveyard.

This page says how the deck should be played. Change it freely; the code (`PodPlanTerra.java`) is written from it.
Whatever is not on this page, Forge decides.

## Mana for Terra

1. On our own turn, up to and including combat damage, play nothing that would leave less than {2}, as long as:
    - Terra can attack an opponent who has no untapped creature with flying or reach, or she is already attacking a player and is not blocked;
    - and there is a creature with power 3 or less in our graveyard.

    Lands and mana abilities are always fine. A mana rock counts as giving back one mana.
2. Exception: a spell or ability that costs more than twice the mana value of the best creature we could get back goes first.
3. If Terra stays home, is blocked, or has dealt her damage, the mana is free again for the second main phase.

## Left to Forge

These are part of how we play the deck, but Forge already does them by itself, so there is no code for them:

- Terra attacks whichever opponent she can get through to.
- Terra does not block when that would kill her, unless we would die otherwise.
