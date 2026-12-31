package forge.ai;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import forge.game.GameEntity;
import forge.game.ability.AbilityUtils;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.card.CardPlayOption;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.cost.Cost;
import forge.game.cost.CostPartMana;
import forge.game.cost.CostSacrifice;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.GameLossReason;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** How the AI uses board wipes and removal under the {@link TableBehavior}. */
public final class TableSpellBehavior {
    /** Of the strongest creatures on the table, how many are worth a removal spell, and how good they have to be. */
    private static final int STRONGEST = 3;
    private static final int STRONG_CREATURE = 250;
    private static final int STRONG_MANA_VALUE = 3;
    private static final int FULL_HAND = 7;
    /** What a wipe has to take from the opponents at least. */
    private static final int POWER_TO_WIPE = 6;
    private static final int FEW_LANDS = 5;
    private static final int LIBRARY_TO_KEEP = 10;
    private static final int LIFE_TO_KEEP = 10;

    private TableSpellBehavior() {
    }

    /** The rule board-wipes: whether to cast this; null when the rule is off or this is not a plain board wipe. */
    public static Boolean judgeWipe(final Player ai, final SpellAbility sa) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.BOARD_WIPES)) {
            return null;
        }
        // some do something else first, such as Shatter the Sky, which lets players draw
        SpellAbility wipe = sa;
        while (wipe != null && !isWipe(wipe)) {
            wipe = sa.isSpell() && sa.getApi() != ApiType.Charm ? wipe.getSubAbility() : null;
        }
        if (wipe == null) {
            return null;
        }
        final List<Card> lost = lostTo(ai, wipe);
        // what each player keeps of Promise of Loyalty can't attack us
        final boolean saves = keepsOne(wipe) ? savesUs(ai, CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && (lost.contains(c)
                || c.getController().isOpponentOf(ai)))) : savesUs(ai, lost);
        return (isGoodTrade(ai, lost) || saves) && !waitsForKnockout(ai);
    }

    /** Before combat, when our creatures can knock someone out first. */
    static boolean waitsForKnockout(final Player ai) {
        return ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai) && TableAttackBehavior.knockout(ai) != null;
    }

    /** A wipe in our hand is worth it, and we can cast it now. */
    static boolean wipeIsComing(final Player ai) {
        return DeckBehavior.isOwnMain(ai) && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> {
            final SpellAbility sa = c.isPermanent() ? null : c.getFirstSpellAbility();
            if (sa == null) {
                return false;
            }
            sa.setActivatingPlayer(ai);
            return Boolean.TRUE.equals(judgeWipe(ai, sa)) && ComputerUtilMana.canPayManaCost(sa, ai, 0, false);
        });
    }

    /** Every player keeps one creature and sacrifices the others, such as with Promise of Loyalty. */
    private static boolean keepsOne(final SpellAbility sa) {
        SpellAbility part = sa.getApi() == ApiType.RepeatEach && "Player".equals(sa.getParam("RepeatPlayers")) ? sa.getAdditionalAbility("RepeatSubAbility") : null;
        while (part != null && !(part.getApi() == ApiType.SacrificeAll && part.getParamOrDefault("ValidCards", "").startsWith("Creature.!IsRemembered"))) {
            part = part.getSubAbility();
        }
        return part != null;
    }

    /** One of the wipes that no DestroyAll or DamageAll gives away. */
    static boolean takesAllCreatures(final SpellAbility part) {
        return keepsOne(part) || exilesAll(part);
    }

    /** All creatures leave for exile, such as with Beyond the Quiet; it may take Spacecraft along. */
    private static boolean exilesAll(final SpellAbility sa) {
        return sa.getApi() == ApiType.ChangeZoneAll && "Battlefield".equals(sa.getParam("Origin")) && "Exile".equals(sa.getParam("Destination"))
                && !sa.usesTargeting() && Set.of("Creature", "Creature,Spacecraft").contains(sa.getParamOrDefault("ChangeType", ""));
    }

    /** A wipe that names other cards or players, such as "each creature that player controls", is left to Forge. */
    private static boolean isWipe(final SpellAbility sa) {
        if (exilesAll(sa) || keepsOne(sa)) {
            return true;
        }
        final String valid = sa.getParamOrDefault("ValidCards", "");
        if (!valid.startsWith("Creature") || valid.contains(",") || valid.contains("Remembered") || valid.contains("Triggered")
                || valid.contains("Targeted") || sa.usesTargeting() || sa.hasParam("ValidPlayers") || sa.costHasManaX()) {
            return false;
        }
        return sa.getApi() == ApiType.DestroyAll || sa.getApi() == ApiType.DamageAll
                || sa.getApi() == ApiType.PumpAll && amount(sa, "NumDef") < 0;
    }

    private static int amount(final SpellAbility sa, final String param) {
        return AbilityUtils.calculateAmount(sa.getHostCard(), sa.getParamOrDefault(param, "0"), sa);
    }

    /** Everyone's creatures that this wipe really removes. */
    static List<Card> lostTo(final Player ai, final SpellAbility sa) {
        final Card source = sa.getHostCard();
        if (keepsOne(sa)) {
            final List<Card> kept = ai.getGame().getPlayers().stream().map(p -> ComputerUtilCard.getBestCreatureAI(p.getCreaturesInPlay())).collect(Collectors.toList());
            return CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && !kept.contains(c));
        }
        if (exilesAll(sa)) {
            return CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), Card::isCreature);
        }
        final Set<Player> saved = ai.getOpponents().stream().filter(TableSpellBehavior::savesTheirs).collect(Collectors.toSet());
        return CardLists.filter(CardLists.getValidCards(ai.getGame().getCardsIn(ZoneType.Battlefield), sa.getParam("ValidCards"), ai, source, sa),
                c -> c.isCreature() && !(saved.contains(c.getController()) && !savesTheirs(c)
                        && (sa.getApi() != ApiType.PumpAll || c.getNetToughness() > -amount(sa, "NumDef"))) && switch (sa.getApi()) {
                    case DestroyAll -> !c.hasKeyword(Keyword.INDESTRUCTIBLE) && c.getCounters(CounterEnumType.SHIELD) == 0;
                    case DamageAll -> !c.hasKeyword(Keyword.INDESTRUCTIBLE)
                            && ComputerUtilCombat.predictDamageTo(c, amount(sa, "NumDmg"), source, false) >= ComputerUtilCombat.getDamageToKill(c, false);
                    default -> c.getNetToughness() <= -amount(sa, "NumDef")
                            || !c.hasKeyword(Keyword.INDESTRUCTIBLE) && ComputerUtilCombat.getDamageToKill(c, false) <= -amount(sa, "NumDef");
                });
    }

    /** Can make all their creatures indestructible for no mana, such as with Selfless Spirit. */
    private static boolean savesTheirs(final Player p) {
        return p.getCardsIn(ZoneType.Battlefield).anyMatch(TableSpellBehavior::savesTheirs);
    }

    private static boolean savesTheirs(final Card c) {
        return c.getSpellAbilities().stream().anyMatch(s -> s.isActivatedAbility() && s.getApi() == ApiType.PumpAll && s.getParamOrDefault("KW", "").contains("Indestructible")
                && s.getParamOrDefault("ValidCards", "").startsWith("Creature.YouCtrl") && s.getPayCosts().hasOnlySpecificCostType(CostSacrifice.class));
    }

    /** The opponents together lose at least three creatures, with 6 power together, and at least twice as much as we do. */
    static boolean isGoodTrade(final Player ai, final List<Card> lost) {
        final List<Card> theirs = CardLists.filter(lost, c -> c.getController().isOpponentOf(ai));
        final List<Card> ours = CardLists.filter(lost, c -> c.getController().equals(ai));
        return theirs.size() >= 3 && power(theirs) >= POWER_TO_WIPE && DeckBehavior.worth(theirs) >= 2 * DeckBehavior.worth(ours);
    }

    /** We would die in this combat or the next one, and not without the creatures that are lost. */
    static boolean savesUs(final Player ai, final List<Card> lost) {
        final Combat combat = ai.getGame().getCombat();
        if (combat != null && !combat.getAttackersOf(ai).isEmpty()) {
            return ComputerUtilCombat.lifeInSeriousDanger(ai, combat)
                    && power(CardLists.filter(combat.getAttackersOf(ai), c -> !lost.contains(c) && !combat.isBlocked(c))) < ai.getLife();
        }
        // the prediction comes last: on a large board it takes seconds
        final int coming = CardBehavior.damageComing(ai);
        return ai.getOpponents().stream().allMatch(o -> coming + power(CardLists.filter(o.getCreaturesInPlay(), c -> !lost.contains(c)
                        && ComputerUtilCombat.canAttackNextTurn(c, ai))) < ai.getLife())
                && TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), null);
    }

    private static int power(final List<Card> creatures) {
        return creatures.stream().mapToInt(Card::getNetCombatDamage).sum();
    }

    /**
     * The rule own-upkeep: this costs mana and can wait for our main phase. Not waiting: counterspells, and anything while
     * something of ours is under threat. Triggers are not asked: they can't wait.
     */
    static boolean waitsForMain(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return TableBehavior.has(ai, TableBehavior.Rule.OWN_UPKEEP) && ph.isPlayerTurn(ai) && ph.getPhase().isBefore(PhaseType.MAIN1)
                && (ai.getGame().getStack().isEmpty() || sa.getApi() != ApiType.Counter && ComputerUtil.predictThreatenedObjects(ai, sa).isEmpty())
                && (sa.isSpell() || sa.isActivatedAbility()) && !sa.isManaAbility()
                && !sa.hasParam("ActivationPhases") && DeckBehavior.cost(sa) > 0;
    }

    /** The rule attack-tax: this does nothing for our combat, and takes the mana that attacking costs. */
    static boolean takesAttackMana(final Player ai, final SpellAbility sa) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.ATTACK_TAX) || !ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai) || !ai.getGame().getStack().isEmpty()
                || !sa.isSpell() && !sa.isActivatedAbility() || sa.isManaAbility() || sa.isLandAbility() || DeckBehavior.cost(sa) == 0 || helpsCombat(ai, sa)) {
            return false;
        }
        final List<Card> able = CardLists.filter(ai.getCreaturesInPlay(), c -> CombatUtil.canAttack(c) && c.getNetCombatDamage() > 0);
        if (able.isEmpty() || ai.getOpponents().stream().anyMatch(o -> able.stream().anyMatch(c -> CombatUtil.canAttack(c, o) && TableAttackBehavior.attackTax(c, o) == 0))) {
            return false; // there is someone to attack for free
        }
        final Combat combat = ((PlayerControllerAi) ai.getController()).getAi().getPredictedCombat();
        final int needed = combat.getAttackers().stream().mapToInt(c -> TableAttackBehavior.attackTax(c, combat.getDefenderByAttacker(c))).sum();
        return needed > 0 && ComputerUtilMana.getAvailableManaEstimate(ai) - DeckBehavior.cost(sa) < needed;
    }


    private static boolean helpsCombat(final Player ai, final SpellAbility sa) {
        final Card host = sa.getHostCard();
        if (sa.isSpell() && host.isPermanent()) {
            return host.hasKeyword(Keyword.HASTE) || host.isEquipment() || host.isAura();
        }
        for (SpellAbility part = sa; part != null; part = part.getSubAbility()) {
            if (Set.of(ApiType.Pump, ApiType.PumpAll, ApiType.Attach, ApiType.Animate, ApiType.Destroy, ApiType.DealDamage, ApiType.TapAll, ApiType.Tap).contains(part.getApi())
                    || part.getApi() == ApiType.ChangeZone && "Battlefield".equals(part.getParam("Origin"))) {
                return true;
            }
        }
        return judgeWipe(ai, sa) != null;
    }

    /**
     * The rule expiring-first: an effect such as that of Light Up the Stage lets us play this card from exile, but not after
     * this turn.
     */
    static boolean expiresNow(final Player ai, final Card c) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.EXPIRING_FIRST) || !c.isInZone(ZoneType.Exile) || !ai.getGame().getPhaseHandler().isPlayerTurn(ai)) {
            return false;
        }
        final List<CardPlayOption> options = c.mayPlay(ai);
        return !options.isEmpty() && options.stream().map(CardPlayOption::getHost).allMatch(effect -> {
            final SpellAbility source = effect.getEffectSourceAbility();
            return source != null && switch (source.getParamOrDefault("Duration", "")) {
            case "" -> true;
            case "UntilTheEndOfYourNextTurn" -> c.getTurnInZone() < ai.getGame().getPhaseHandler().getTurn();
            default -> false;
            };
        });
    }

    /** Of the lands we can play now, only those that we can't play later, if there are any. */
    static CardCollection expiringFirst(final Player ai, final CardCollection lands) {
        final CardCollection expiring = lands == null ? new CardCollection() : CardLists.filter(lands, c -> expiresNow(ai, c));
        return expiring.isEmpty() ? lands : expiring;
    }

    /** We need lands: few in play and none in hand. */
    private static boolean needsLands(final Player ai) {
        return TableBehavior.has(ai, TableBehavior.Rule.FIND_LANDS) && ai.getLandsInPlay().size() <= FEW_LANDS && !ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand);
    }

    /**
     * The rule find-lands: a spell for nothing but mana that draws or looks for cards, in our main phase. With X or a target it is left
     * to Forge, and so is one that costs life we can't miss.
     */
    static boolean findsLandsNow(final Player ai, final SpellAbility sa) {
        if (!sa.isSpell() || sa.getHostCard().isPermanent() || sa.usesTargeting() || sa.costHasManaX() || !needsLands(ai) || !DeckBehavior.isOwnMain(ai)
                || sa.getPayCosts() == null || !sa.getPayCosts().hasOnlySpecificCostType(CostPartMana.class)) {
            return false;
        }
        boolean finds = false;
        for (SpellAbility part = sa; part != null; part = part.getSubAbility()) {
            if (part.getApi() == ApiType.LoseLife && ai.getLife() - amount(part, "LifeAmount") < LIFE_TO_KEEP) {
                return false;
            }
            finds |= takenFromLibrary(part) > 0 || part.getApi() == ApiType.ChangeZone && "Library".equals(part.getParam("Origin"))
                    && part.getParamOrDefault("ChangeType", "").contains("Land");
        }
        return finds;
    }

    /** The rule find-lands: the land to take from the cards that we look at; null when we don't need one or there is none. */
    static Card landToTake(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        if (sa.getApi() != ApiType.Dig || !ai.equals(sa.getActivatingPlayer()) || sa.usesTargeting() || !"Hand".equals(sa.getParamOrDefault("DestinationZone", "Hand"))
                || !needsLands(ai)) {
            return null;
        }
        final List<Card> lands = options.stream().filter(Card.class::isInstance).map(Card.class::cast)
                .filter(c -> c.isLand() && c.getOwner().equals(ai) && c.isInZone(ZoneType.Library)).collect(Collectors.toList());
        return lands.isEmpty() ? null : ComputerUtilCard.getBestLandAI(lands);
    }

    /** How many cards this part takes from our own library. */
    private static int takenFromLibrary(final SpellAbility part) {
        if (part.getApi() == null || part.usesTargeting() || !"You".equals(part.getParamOrDefault("Defined", "You"))) {
            return 0;
        }
        return switch (part.getApi()) {
        case Draw -> part.hasParam("NumCards") ? amount(part, "NumCards") : 1;
        case Mill -> amount(part, "NumCards");
        case Dig -> "Library".equals(part.getParamOrDefault("DestinationZone2", "Library")) && !"All".equals(part.getParamOrDefault("ChangeNum", "1"))
                ? Math.max(1, amount(part, "ChangeNum")) : amount(part, "DigNum");
        case PeekAndReveal -> part.getSubAbility() != null && part.getSubAbility().getApi() == ApiType.TwoPiles ? amount(part, "PeekAmount") : 0;
        default -> 0;
        };
    }

    /** The rule save-library: this spell or ability would leave fewer than ten cards. Triggers are not asked. */
    static boolean emptiesLibrary(final Player ai, final SpellAbility sa) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.SAVE_LIBRARY) || !sa.isSpell() && !sa.isActivatedAbility() || sa.isManaAbility()
                || ai.cantLoseCheck(GameLossReason.Milled)) {
            return false;
        }
        int taken = 0;
        for (SpellAbility part = sa; part != null; part = part.getSubAbility()) {
            taken += takenFromLibrary(part);
        }
        return taken > 0 && ai.getCardsIn(ZoneType.Library).size() - taken < LIBRARY_TO_KEEP;
    }

    /** The rule airbent-commander: this is our commander, just exiled by an effect that lets us cast it from there for less. */
    static boolean staysInExile(final Player ai, final Card c) {
        return TableBehavior.has(ai, TableBehavior.Rule.AIRBENT_COMMANDER) && c.isCommander() && c.isInZone(ZoneType.Exile) && c.getOwner().equals(ai)
                && ai.getCardsIn(ZoneType.Command).anyMatch(e -> e.isRemembered(c) && e.getStaticAbilities().stream().anyMatch(s -> s.hasParam("MayPlay")
                && s.hasParam("MayPlayAltManaCost") && new Cost(s.getParam("MayPlayAltManaCost"), false).getTotalMana().getCMC() < c.getCMC() + 2 * ai.getCommanderCast(c)));
    }

    /**
     * The rule tapped-lands: the land that enters tapped and makes the colors that we lack most, when nothing we could cast or activate now
     * may want the mana of an untapped one; null when there is no such land, or an untapped one makes better colors.
     */
    static Card tappedLand(final Player ai, final CardCollectionView lands, final Predicate<Card> entersTapped) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.TAPPED_LANDS) || lands.size() < 2) {
            return null;
        }
        final Comparator<Card> colors = Comparator.comparingDouble(l -> CardBehavior.colorsWeLack(ai, l));
        final Card tapped = lands.stream().filter(l -> entersTapped.test(l) && !CardBehavior.comesAfterSpells(ai, l))
                .max(colors.thenComparingInt(l -> -l.getId())).orElse(null);
        final List<Card> untapped = CardLists.filter(lands, l -> !entersTapped.test(l));
        if (tapped == null || untapped.isEmpty() || CardBehavior.colorsWeLack(ai, tapped) <= 0 || untapped.stream().anyMatch(l -> colors.compare(l, tapped) > 0)) {
            return null;
        }
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai) + 1;
        return ai.getCardsIn(List.of(ZoneType.Hand, ZoneType.Command)).anyMatch(c -> isWaitingForLand(ai, c, mana, untapped))
                || ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> usesMana(ai, c, mana)) ? null : tapped;
    }

    /** It has an ability that we may want to spend this much mana on. */
    private static boolean usesMana(final Player ai, final Card c, final int mana) {
        return c.getSpellAbilities().stream().anyMatch(a -> a.isActivatedAbility() && !a.isManaAbility() && !a.isEquip() && DeckBehavior.cost(a) > 0
                && !(a.getPayCosts().hasTapCost() && c.isTapped()) && DeckBehavior.cost(a) + (a.getPayCosts().hasTapCost() && !c.getManaAbilities().isEmpty() ? 1 : 0) <= mana);
    }

    /** With one of these lands we can cast this, and without them we can't. */
    private static boolean isWaitingForLand(final Player ai, final Card c, final int mana, final List<Card> lands) {
        final SpellAbility sa = c.isLand() || c.isInZone(ZoneType.Command) && !c.isCommander() ? null : c.getFirstSpellAbility();
        if (sa == null || c.getCMC() + (c.isInZone(ZoneType.Command) ? 2 * ai.getCommanderCast(c) : 0) > mana) {
            return false;
        }
        sa.setActivatingPlayer(ai);
        return lands.stream().anyMatch(l -> CardBehavior.hasColorsFor(ai, c, l)) && !ComputerUtilMana.canPayManaCost(sa, ai, 0, false);
    }

    static boolean isManaRockNow(final Player ai, final SpellAbility sa) {
        return TableBehavior.has(ai, TableBehavior.Rule.MANA_ROCKS) && sa.isSpell() && ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai)
                && ai.getGame().getStack().isEmpty() && isManaRock(sa.getHostCard());
    }

    /** An artifact that keeps making mana; not a creature, nor one that is used up by it. */
    static boolean isManaRock(final Card c) {
        return c.isArtifact() && !c.isCreature() && !c.isLand() && c.getManaAbilities().stream()
                .anyMatch(m -> m.getPayCosts() != null && m.getPayCosts().hasTapCost() && !m.getPayCosts().hasSpecificCostType(CostSacrifice.class));
    }

    /**
     * The rule save-removal, asked after Forge has chosen a target: false to keep the spell. Moves it to a better target
     * if there is one.
     */
    static boolean removalIsWorthIt(final Player ai, final SpellAbility sa) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.SAVE_REMOVAL) || !isRemoval(sa)) {
            return true;
        }
        final Card target = sa.getTargetCard();
        if (target == null || !target.getController().isOpponentOf(ai) || ai.getCardsIn(ZoneType.Hand).size() >= FULL_HAND
                || matters(ai, target)) {
            return true;
        }
        final Card better = mostImportant(ai, sa);
        if (better == null) {
            return false;
        }
        sa.resetTargets();
        sa.getTargets().add(better);
        return true;
    }

    private static boolean isRemoval(final SpellAbility sa) {
        return sa.isSpell() && !sa.getHostCard().isPermanent() && sa.usesTargeting() && sa.getMaxTargets() == 1
                && (sa.getApi() == ApiType.Destroy || sa.getApi() == ApiType.ChangeZone && "Battlefield".equals(sa.getParam("Origin")));
    }

    /** What this can target and is worth removing, from the player who is the biggest threat; null without any. */
    static Card mostImportant(final Player ai, final SpellAbility sa) {
        return ai.getOpponents().getCardsIn(ZoneType.Battlefield).stream().filter(c -> sa.canTarget(c) && matters(ai, c))
                .max(Comparator.<Card>comparingInt(c -> ComputerUtil.evaluateBoardPosition(ai, c.getController()))
                        .thenComparingInt(TableSpellBehavior::strength).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    static boolean matters(final Player ai, final Card c) {
        return c.isCommander() || isStrong(ai, c) || c.isCreature() && (isDeadly(ai, c) || killsOurCommander(ai, c) || isLastBlocker(ai, c));
    }

    static int strength(final Card c) {
        return c.isCreature() ? ComputerUtilCard.evaluateCreature(c) : 100 + 40 * c.getCMC();
    }

    private static boolean isStrong(final Player ai, final Card c) {
        if (!c.isCreature()) {
            return c.isPlaneswalker() || !c.isLand() && c.getCMC() >= STRONG_MANA_VALUE && c.getManaAbilities().isEmpty();
        }
        return strength(c) >= STRONG_CREATURE && DeckBehavior.opposingCreatures(ai).stream().filter(o -> strength(o) > strength(c)).count() < STRONGEST;
    }

    /** Its controller kills us with it, in this combat or on their next turn, and not without it. */
    private static boolean isDeadly(final Player ai, final Card c) {
        final Combat combat = ai.getGame().getCombat();
        if (combat != null && combat.isAttacking(c, ai)) {
            return ComputerUtilCombat.lifeInSeriousDanger(ai, combat);
        }
        final List<Card> others = CardLists.filter(c.getController().getCreaturesInPlay(), o -> !o.equals(c) && ComputerUtilCombat.canAttackNextTurn(o, ai));
        return power(others) < ai.getLife() && TableAttackBehavior.diesNextTurn(ai, List.of(c.getController()), null);
    }

    private static boolean killsOurCommander(final Player ai, final Card c) {
        final Combat combat = ai.getGame().getCombat();
        if (combat == null || !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS)) {
            return false;
        }
        final Set<Card> commanders = ai.getCreaturesInPlay().stream().filter(Card::isCommander).collect(Collectors.toSet());
        return commanders.stream().anyMatch(own -> combat.isAttacking(own) && combat.getBlockers(own).contains(c)
                && ComputerUtilCombat.attackerWouldBeDestroyed(ai, own, combat)
                || combat.isAttacking(c) && combat.getBlockers(c).contains(own) && ComputerUtilCombat.blockerWouldBeDestroyed(ai, own, combat));
    }

    /** The only creature between our attackers and knocking its controller out this turn. */
    private static boolean isLastBlocker(final Player ai, final Card c) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final Player owner = c.getController();
        if (!ph.isPlayerTurn(ai) || !ph.getPhase().isBefore(PhaseType.COMBAT_DECLARE_ATTACKERS)) {
            return false;
        }
        final List<Card> blockers = CardLists.filter(owner.getCreaturesInPlay(), forge.game.combat.CombatUtil::canBlock);
        return blockers.size() == 1 && blockers.contains(c) && ai.getCreaturesInPlay().stream()
                .filter(a -> forge.game.combat.CombatUtil.canAttack(a, owner))
                .mapToInt(a -> ComputerUtilCombat.damageIfUnblocked(a, owner, null, false)).sum() >= owner.getLife();
    }
}
