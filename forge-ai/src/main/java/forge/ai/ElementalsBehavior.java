package forge.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import forge.ai.AiCardMemory.MemorySet;
import forge.game.GameEntity;
import forge.game.ability.AbilityKey;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Mass of Mysteries, with Elementals
 *
 * Opponents remove Mass, so it has to pay off on the turn it is cast: first an Elemental on the board, then on a later
 * turn Mass, which gives that Elemental myriad right away. When Mass is removed, do it again. Finish with one huge turn.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * CASTING MASS
 *
 * 1. Set up first: ramp, and an Elemental worth copying (rule 6). Smokebraider and Flamebraider are ramp, not a target. Before combat
 *    nothing but ramp takes the mana for that Elemental.
 * 2. Cast Mass before combat and before other spells, on a turn when a good target can attack. A mana rock that leaves
 *    too little for Mass waits.
 * 3. The same again after Mass has been removed, whatever the extra cost.
 * 4. Without a target Mass waits, unless the turn would be mostly wasted: after combat, when we have cast next to nothing
 *    this turn and there is nothing else to cast. Raging Ravine doesn't attack with the mana that Mass could use.
 * 5. Flamekin Village is the backup. When Mass is in play, or can still be cast this turn, and no good target can attack:
 *    cast an Elemental before combat and give it haste. The Village and a source of red mana are kept for that. Play the
 *    Village as soon as there is an Elemental in hand to reveal. With Maelstrom Wanderer in play every Elemental goes
 *    before combat.
 *
 * MYRIAD
 *
 * 6. It goes to the creature that can attack now and whose copies do most: by what happens when they enter, and by their
 *    power. A copy of a legendary creature dies at once, so only what happens when it enters counts. Shriekmaw and Fury
 *    need enough creatures of the opponents to aim at. A creature that we need at home to survive (rule 7) comes last.
 * 7. That creature attacks when it survives, or when its copies are worth more than it is; not when we would die for it.
 * 8. Smokebraider, Flamebraider and Selvala stay home for their mana.
 *
 * BIG TURNS
 *
 * 9. Risen Reef goes before other creatures.
 * 10. Kindred Summons and Distant Melody: from three Elementals, after combat and after the other spells. From four Elementals for Kindred
 *     Summons and five for Distant Melody they do more than any other card: then before combat, and before other spells but ramp, Mass
 *     and Risen Reef. Not with the mana for Mass, and Distant Melody only with at most five other cards in hand.
 * 11. Descendants' Fury sacrifices a copy made by myriad, which would be exiled anyway, or else a small creature. Never
 *     Mass, and nothing better than that.
 *
 * 12. Horde of Notions brings back the Elemental that does most when it enters. Crib Swap only for a creature that
 *     is worth it, not for a token or a small one.
 * 13. Keep 15 cards in the library. Kindred Summons takes one for each Elemental, and one more for each that brings a card because of
 *     Risen Reef or Garruk's Uprising. Below that: no Yarok, Kindred Summons or Distant Melody, no optional draws, and with
 *     Risen Reef or Garruk's Uprising in play no creatures but Mass. With Omnath, Locus of Rage and few cards left, Risen
 *     Reef puts lands into our hand instead of into play, because every land would bring another Elemental and card.
 *
 * 14. Incandescent Soulstoke: before combat when at least three other Elementals can attack, otherwise after it, and not with the mana for Mass.
 *
 * Not built: Cream of the Crop, and what Incandescent Soulstoke can do for {1}{R}. Forge plays those.
 */

/** Mass of Mysteries. The numbers are those of the rules above. */
final class ElementalsBehavior extends DeckBehavior {
    private static final String MASS = "Mass of Mysteries";
    private static final String VILLAGE = "Flamekin Village";
    private static final String WANDERER = "Maelstrom Wanderer";
    private static final String HORDE = "Horde of Notions";
    private static final String YAROK = "Yarok, the Desecrated";
    private static final String REEF = "Risen Reef";
    private static final Set<String> MANA_CREATURES = Set.of("Smokebraider", "Flamebraider", "Selvala, Heart of the Wilds");
    private static final Set<String> RAMP = Set.of("Smokebraider", "Flamebraider", "Cultivate", "Kodama's Reach", "Fertile Ground", "Abundant Growth");
    private static final Set<String> PAYOFFS = Set.of("Kindred Summons", "Distant Melody");
    /** {R}, and the Village doesn't make mana itself. */
    private static final int HASTE_COST = 2;
    /** {2}{R}{G}, and an attacking land gives no mana. */
    private static final int RAVINE_COST = 5;
    /** Rule 6: about a 4/4 without anything else. */
    private static final int GOOD_TARGET = 16;
    private static final int POWER_WEIGHT = 4;
    private static final int ENTER_WEIGHT = 10;
    private static final int LIBRARY_TO_KEEP = 15;
    /** Rule 13: Omnath and Risen Reef go through this much in one turn. */
    private static final int LIBRARY_FOR_A_LOOP = 30;
    private static final int NEXT_TO_NOTHING = 2;
    private static final int TARGETS_TO_CHECK = 6;
    private static final int ENOUGH_ELEMENTALS = 3;
    private static final int MANY_FOR_SUMMONS = 4;
    private static final int MANY_FOR_MELODY = 5;
    private static final int HAND_FOR_MELODY = 5;
    /** It can't pay for anything generic. */
    private static final int MANA_OF_JEGANTHA = 5;
    /** What Forge gives a small creature at most. */
    private static final int SMALL_CREATURE = 200;

    // Spells and abilities

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (name.equals(VILLAGE) && sa.getApi() == ApiType.Pump) {
            return judgeHaste(ai, sa);
        }
        if (name.equals(HORDE) && sa.getApi() == ApiType.Play) { // rule 12
            return isOwnMain(ai) ? playOn(sa, ai.getCardsIn(ZoneType.Graveyard).stream().filter(c -> sa.canTarget(c) && whenItEnters(ai, c) > 0
                    && !emptiesLibrary(ai, c)).max(Comparator.<Card>comparingInt(c -> whenItEnters(ai, c)).thenComparingInt(Card::getCMC)
                    .thenComparingInt(c -> -c.getId())).orElse(null)) : Advice.HOLD;
        }
        if (name.equals("Raging Ravine") && sa.getApi() == ApiType.Animate) { // rule 4
            return takesManaOfMass(ai, RAVINE_COST) ? Advice.HOLD : Advice.NONE;
        }
        if (!sa.isSpell()) {
            return Advice.NONE;
        }
        if (name.equals(MASS)) {
            return judgeMass(ai);
        }
        if (emptiesLibrary(ai, sa.getHostCard()) || takesManaOfTarget(ai, sa)) {
            return Advice.HOLD;
        }
        if (name.equals("Incandescent Soulstoke")) { // rule 14; Forge itself never casts it
            return (isMain2(ai) || isMainOne(ai) && CardLists.count(elementals(ai), CombatUtil::canAttack) >= ENOUGH_ELEMENTALS) && !takesManaOfMass(ai, cost(sa))
                    ? Advice.PLAY : Advice.HOLD;
        }
        if (PAYOFFS.contains(name)) { // rule 10
            return isOwnMain(ai) && (isMain2(ai) || controls(ai, WANDERER) || isBigPayoff(ai, name)) && elementals(ai).size() >= ENOUGH_ELEMENTALS
                    && !(isMainOne(ai) && takesManaOfMass(ai, cost(sa))) ? Advice.PLAY : Advice.HOLD;
        }
        if (isMainOne(ai) && isTargetToCast(ai, sa) && (controls(ai, WANDERER) || canHaste(ai, sa))) { // rule 5
            return Advice.PLAY;
        }
        return Advice.NONE;
    }

    /** Rule 10. */
    private static boolean isBigPayoff(final Player ai, final String name) {
        return name.equals("Kindred Summons") ? elementals(ai).size() >= MANY_FOR_SUMMONS
                : elementals(ai).size() >= MANY_FOR_MELODY && ai.getCardsIn(ZoneType.Hand).size() - 1 <= HAND_FOR_MELODY;
    }

    /** Rule 1: we could cast a first target, but not after this. */
    private static boolean takesManaOfTarget(final Player ai, final SpellAbility sa) {
        if (!isMainOne(ai) || !isCommanderWaiting(ai) || hasTarget(ai) || isTargetToCast(ai, sa) || RAMP.contains(sa.getHostCard().getName()) || TableSpellBehavior.isManaRock(sa.getHostCard())) {
            return false;
        }
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai)
                - (ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals("Jegantha, the Wellspring") && CombatUtil.canAttack(c)) ? MANA_OF_JEGANTHA : 0);
        final int cheapest = ai.getCardsIn(ZoneType.Hand).stream().filter(c -> isTarget(ai, c)).mapToInt(c -> c.getCMC()).filter(cost -> cost <= mana).min().orElse(0);
        return cheapest > 0 && mana - cost(sa) < cheapest;
    }

    /** Rule 13. */
    private static boolean emptiesLibrary(final Player ai, final Card c) {
        final int library = ai.getCardsIn(ZoneType.Library).size();
        final int elementals = elementals(ai).size();
        final int times = controls(ai, YAROK) ? 2 : 1;
        return switch (c.getName()) {
        // the rest of what it reveals goes back; each one may bring cards
        case "Kindred Summons" -> library - elementals * (1 + (drawsForCreatures(ai) ? times : 0)) < LIBRARY_TO_KEEP;
        case "Distant Melody" -> library - elementals < LIBRARY_TO_KEEP;
        case YAROK -> library < LIBRARY_TO_KEEP;
        default -> library < LIBRARY_TO_KEEP && c.isCreature() && !c.getName().equals(MASS) && drawsForCreatures(ai);
        };
    }

    private static boolean drawsForCreatures(final Player ai) {
        return controls(ai, REEF) || ai.isCardInPlay("Garruk's Uprising");
    }

    @Override
    protected Boolean confirm(final Player ai, final SpellAbility sa) {
        return sa.getHostCard().getName().equals(REEF) && sa.getApi() == ApiType.ChangeZone && controls(ai, "Omnath, Locus of Rage")
                && ai.getCardsIn(ZoneType.Library).size() < LIBRARY_FOR_A_LOOP ? Boolean.FALSE : null;
    }

    /** Rules 2 to 4. */
    private static Advice judgeMass(final Player ai) {
        if (isMainOne(ai)) {
            return bestReady(ai) != null ? Advice.PLAY : Advice.HOLD;
        }
        return isMain2(ai) && manaSpentOnSpells(ai) <= NEXT_TO_NOTHING ? Advice.PLAY : Advice.HOLD;
    }

    /** Whether we can cast Mass now, but no longer after spending this much. */
    private static boolean takesManaOfMass(final Player ai, final int spent) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return isCommanderWaiting(ai) && mana >= costOfCommander(ai) && mana - spent < costOfCommander(ai);
    }

    private static int manaSpentOnSpells(final Player ai) {
        return ai.getGame().getStack().getSpellsCastThisTurn().stream().filter(s -> ai.equals(s.getActivatingPlayer()))
                .mapToInt(s -> s.getHostCard().getCMC()).sum();
    }

    /** Rule 5: Mass is there, or can follow after spending this much. */
    private static boolean massFollows(final Player ai, final int spent) {
        return controls(ai, MASS) || isCommanderWaiting(ai) && ComputerUtilMana.getAvailableManaEstimate(ai) - spent >= costOfCommander(ai);
    }

    private static Advice judgeHaste(final Player ai, final SpellAbility sa) {
        if (!isMainOne(ai) || bestReady(ai) != null || !massFollows(ai, HASTE_COST)) {
            return Advice.HOLD;
        }
        return playOn(sa, elementals(ai).stream().filter(c -> c.isSick() && !c.isTapped() && isTarget(ai, c) && sa.canTarget(c)).max(byGain(ai)).orElse(null));
    }

    /** Rule 5: this Elemental can still get haste after it is cast. Keeps the Village and a red source out of its payment. */
    private static boolean canHaste(final Player ai, final SpellAbility sa) {
        final Card village = ai.getLandsInPlay().stream().filter(c -> c.getName().equals(VILLAGE) && !c.isTapped()).findFirst().orElse(null);
        final int spent = cost(sa) + HASTE_COST;
        if (village == null || bestReady(ai) != null || ComputerUtilMana.getAvailableManaEstimate(ai) < spent || !massFollows(ai, spent)) {
            return false;
        }
        final Card red = ai.getCardsIn(ZoneType.Battlefield).stream().filter(c -> !c.equals(village) && !c.isTapped() && !c.isCreature()
                && c.getManaAbilities().stream().anyMatch(m -> m.canProduce("R") && (m.getManaPart() == null || m.getManaPart().getManaRestrictions().isEmpty())))
                .min(Comparator.comparing((Card c) -> !c.isBasicLand()).thenComparingInt(Card::getId)).orElse(null);
        if (red == null) {
            return false;
        }
        AiCardMemory.rememberCard(ai, village, MemorySet.HELD_MANA_SOURCES_FOR_NEXT_SPELL);
        AiCardMemory.rememberCard(ai, red, MemorySet.HELD_MANA_SOURCES_FOR_NEXT_SPELL);
        if (ComputerUtilMana.canPayManaCost(sa, ai, 0, false)) {
            return true;
        }
        AiCardMemory.clearMemorySet(ai, MemorySet.HELD_MANA_SOURCES_FOR_NEXT_SPELL);
        return false;
    }

    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai)) {
            return 0;
        }
        final String name = sa.getHostCard().getName();
        if (name.equals(VILLAGE) && sa.getApi() == ApiType.Pump) {
            return 95;
        }
        if (!sa.isSpell()) {
            return 0;
        }
        final boolean ready = isCommanderWaiting(ai) && bestReady(ai) != null;
        if (name.equals(MASS)) {
            return ready ? 90 : -2;
        }
        if (PAYOFFS.contains(name)) {
            return isBigPayoff(ai, name) ? 62 : -1;
        }
        if (TableSpellBehavior.isManaRockNow(ai, sa)) {
            return ready && rockDelaysCommander(ai, sa) ? 85 : 0;
        }
        if (RAMP.contains(name)) {
            return 75;
        }
        if (name.equals(REEF)) {
            return 65;
        }
        // rule 1: the best target first
        return isCommanderWaiting(ai) && !hasTarget(ai) && isTargetToCast(ai, sa) ? 40 + Math.min(20, gain(ai, sa.getHostCard()) / ENTER_WEIGHT) : 0;
    }

    /** Rule 5. */
    @Override
    protected Card land(final Player ai, final CardCollectionView options) {
        return ai.getCardsIn(ZoneType.Hand).stream().noneMatch(c -> c.getType().hasSubtype("Elemental")) ? null
                : options.stream().filter(c -> c.getName().equals(VILLAGE)).findFirst().orElse(null);
    }

    // Myriad

    /** Rule 6. */
    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (name.equals("Descendants' Fury") && sa.getApi() == ApiType.DigUntil) {
            return sacrifice(ai, sa) == null ? Advice.HOLD : Advice.PLAY;
        }
        if (name.equals("Selvala, Heart of the Wilds") && sa.getApi() == ApiType.Draw) { // rule 13
            return ai.getCardsIn(ZoneType.Library).size() < LIBRARY_TO_KEEP ? Advice.HOLD : Advice.NONE;
        }
        if (!name.equals(MASS) || sa.getApi() != ApiType.Pump) {
            return Advice.NONE;
        }
        final List<Card> best = elementals(ai).stream().filter(c -> sa.canTarget(c) && CombatUtil.canAttack(c) && !MANA_CREATURES.contains(c.getName()))
                .sorted(byGain(ai).reversed()).collect(Collectors.toList());
        // on a large board each of these questions takes seconds
        return best.isEmpty() ? Advice.NONE : playOn(sa, best.stream().limit(TARGETS_TO_CHECK).filter(c -> !leavesUsDead(ai, c, null)).findFirst().orElse(best.get(0)));
    }

    /** Rules 7 and 8. */
    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getController().equals(ai)) {
            return null;
        }
        if (MANA_CREATURES.contains(attacker.getName())) {
            return false;
        }
        if (!attacker.hasKeyword(Keyword.MYRIAD) || !(defender instanceof Player player) || copies(ai) == 0) {
            return null;
        }
        if (!TableAttackBehavior.survives(ai, attacker, player) && gain(ai, attacker) * copies(ai) <= ownWorth(attacker)) {
            return null;
        }
        return leavesUsDead(ai, attacker, combat) ? null : Boolean.TRUE;
    }

    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.hasKeyword(Keyword.MYRIAD)
                && ai.getOpponents().stream().anyMatch(o -> Boolean.TRUE.equals(attacks(ai, attacker, o, combat)));
    }

    private static boolean leavesUsDead(final Player ai, final Card attacker, final Combat combat) {
        final CardCollection away = new CardCollection(attacker);
        if (combat != null) {
            away.addAll(combat.getAttackers());
        }
        away.removeIf(c -> c.hasKeyword(Keyword.VIGILANCE));
        return TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), away) && !TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), null);
    }

    /** What we lose with the attacker itself, on the scale of {@link #gain}. */
    private static int ownWorth(final Card c) {
        return ComputerUtilCard.evaluateCreature(c) / 5;
    }

    /** How many copies myriad makes: one for each opponent but the one that is attacked. */
    private static int copies(final Player ai) {
        return Math.max(0, ai.getOpponents().size() - 1);
    }

    /** Rule 6: what one copy that enters attacking does. */
    private static int gain(final Player ai, final Card c) {
        final int enters = ENTER_WEIGHT * whenItEnters(ai, c);
        return c.getType().isLegendary() ? enters : enters + POWER_WEIGHT * Math.max(0, c.getNetCombatDamage());
    }

    private static int whenItEnters(final Player ai, final Card c) {
        return switch (c.getName()) {
        case "Lamentation", "Shimmercreep", "Avenger of Zendikar" -> 5;
        case "Titan of Industry", "Vernal Sovereign", "Jubilation" -> 4;
        case "Fury" -> aims(ai, t -> true) ? 4 : -3;
        case "Shriekmaw" -> aims(ai, t -> !t.isArtifact() && !t.isBlack()) ? 4 : -3;
        case "Mulldrifter", "Belonging", "Cavalier of Thorns", "Slithermuse", "Greenwarden of Murasa", "Impulsivity", REEF -> 3;
        case "Omnath, Locus of the Roil" -> 3;
        case "Omnath, Locus of Rage", "Eclipsed Flamekin" -> 2;
        case "Crib Swap" -> opposing(ai, t -> t.isCreature() && !t.isToken() && ComputerUtilCard.evaluateCreature(t) >= SMALL_CREATURE) ? 3 : 0;
        case "Ingot Chewer" -> opposing(ai, Card::isArtifact) ? 2 : 0;
        case "Foundation Breaker" -> opposing(ai, t -> t.isArtifact() || t.isEnchantment()) ? 2 : 0;
        case "Bane of Progress" -> -2;
        default -> 0;
        };
    }

    private static boolean opposing(final Player ai, final Predicate<Card> allowed) {
        return ai.getOpponents().getCardsIn(ZoneType.Battlefield).anyMatch(allowed);
    }

    /** Whether every copy has a creature of the opponents to aim at; it has to take one of ours otherwise. */
    private static boolean aims(final Player ai, final Predicate<Card> allowed) {
        final int times = controls(ai, YAROK) ? 2 : 1;
        return CardLists.count(opposingCreatures(ai), allowed::test) >= times * Math.max(1, copies(ai));
    }

    private static Comparator<Card> byGain(final Player ai) {
        return Comparator.<Card>comparingInt(c -> gain(ai, c)).thenComparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId());
    }

    private static boolean isTarget(final Player ai, final Card c) {
        return c.isCreature() && c.getType().hasSubtype("Elemental") && !c.getName().equals(MASS) && !MANA_CREATURES.contains(c.getName())
                && gain(ai, c) >= GOOD_TARGET;
    }

    private static boolean isTargetToCast(final Player ai, final SpellAbility sa) {
        return sa.isSpell() && !sa.isEvoke() && isTarget(ai, sa.getHostCard());
    }

    private static boolean hasTarget(final Player ai) {
        return elementals(ai).stream().anyMatch(c -> isTarget(ai, c));
    }

    /** The best target that can attack this turn. */
    private static Card bestReady(final Player ai) {
        return elementals(ai).stream().filter(c -> isTarget(ai, c) && CombatUtil.canAttack(c)).max(byGain(ai)).orElse(null);
    }

    // Loose cards

    /** Rule 11. */
    @Override
    protected Card sacrifice(final Player ai, final SpellAbility sa) {
        if (!sa.getHostCard().getName().equals("Descendants' Fury") || !(sa.getTriggeringObject(AbilityKey.Sources) instanceof Iterable<?> sources)) {
            return null;
        }
        final List<Card> able = new ArrayList<>();
        for (final Object o : sources) {
            if (o instanceof Card c && c.isInPlay() && c.getController().equals(ai) && !c.isCommander() && !MANA_CREATURES.contains(c.getName())
                    && (isCopy(c) || ComputerUtilCard.evaluateCreature(c) < SMALL_CREATURE)) {
                able.add(c);
            }
        }
        return able.stream().min(Comparator.comparing((Card c) -> !isCopy(c)).thenComparingInt(ComputerUtilCard::evaluateCreature)
                .thenComparingInt(Card::getId)).orElse(null);
    }

    /** Made by myriad: it is exiled at end of combat. */
    private static boolean isCopy(final Card c) {
        return c.isToken() && c.getCopiedPermanent() != null && c.getGame().getPhaseHandler().inCombat();
    }

    // Shorthands

    private static List<Card> elementals(final Player ai) {
        return CardLists.filter(ai.getCreaturesInPlay(), c -> c.getType().hasSubtype("Elemental"));
    }

    private static boolean controls(final Player ai, final String name) {
        return ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals(name));
    }

    private static boolean isMainOne(final Player ai) {
        return isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN1);
    }

    private static boolean isMain2(final Player ai) {
        return isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN2);
    }
}
