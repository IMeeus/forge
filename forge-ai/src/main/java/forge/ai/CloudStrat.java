package forge.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import forge.game.GameObject;
import forge.game.ability.AbilityKey;
import forge.game.ability.ApiType;
import forge.game.ability.effects.CharmEffect;
import forge.game.GameEntity;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.AbilitySub;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** Cloud, Ex-SOLDIER. The numbers are those of the rules in alex-pod/strats/cloud.md. */
final class CloudStrat extends DeckStrat {
    private static final String CLOUD = "Cloud, Ex-SOLDIER";
    private static final String BLADE = "Hero's Blade";
    private static final String GREAVES = "Lightning Greaves";
    private static final String CLAMP = "Skullclamp";
    private static final String HOLY = "Ultimate Magic: Holy";
    private static final String CONCEALMENT = "Clever Concealment";
    private static final String TYRANT = "Hellkite Tyrant";
    private static final String VINCENT = "Vincent, Vengeful Atoner";
    /** Rule 5, each in the order in which Cloud wants them. */
    private static final List<String> POWER = List.of("Colossus Hammer", "Wrecking Ball Arm", BLADE, "Conqueror's Flail");
    private static final List<String> PROTECTION = List.of("Champion's Helm", "Darksteel Plate");
    private static final List<String> THROUGH = List.of("Trailblazer's Boots", "Behemoth Sledge", "Hero's Heirloom");
    private static final Set<String> HELPERS = Set.of("Puresteel Paladin", "Cid, Freeflier Pilot", "Barret, Avalanche Leader", "Professor Hojo");
    /** Rule 12: cheap, but worth more alive. */
    private static final Set<String> KEEP_ALIVE = Set.of("Puresteel Paladin", "Professor Hojo", "Bugenhagen, Wise Elder", "Cid, Freeflier Pilot");
    private static final Set<String> WIPES = Set.of("Vanquish the Horde", "Austere Command", "Ultimate Magic: Meteor");
    private static final List<String> BEST_CREATURES = List.of("Sephiroth, Fallen Hero", TYRANT, "Tifa, Martial Artist", VINCENT);
    private static final int BIG = 7;
    private static final int CLOUD_COST = 5;
    private static final int MANA_TO_HOLD_TRICKS = 7;
    private static final int DANGEROUS_GRAVEYARD = 12;

    private int greavesMovedOn = -1;

    // Spells and abilities

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (sa.isForetelling()) { // rules 26, 31 and 41
            return isMain(ai, PhaseType.MAIN2) ? Advice.PLAY : Advice.HOLD;
        }
        if (sa.getApi() == ApiType.Attach && sa.isEquip()) {
            return judgeEquip(ai, sa);
        }
        if (sa.isSpell() && name.equals(CLOUD)) {
            return judgeCloud(ai);
        }
        final Advice advice = switch (name) {
            case "Zack Fair" -> sa.isSpell() ? Advice.NONE : saveCloud(ai, sa);
            case HOLY -> judgeHoly(ai, sa);
            case CONCEALMENT -> judgeConcealment(ai, sa);
            case "Austere Command" -> judgeAustere(ai, sa);
            case "Cloud's Limit Break" -> judgeLimitBreak(ai);
            case "Dispatch" -> judgeDispatch(ai, sa);
            case "Chaos Warp" -> judgeWarp(ai);
            case "Decimate" -> judgeDecimate(ai, sa);
            case "Vandalblast" -> sa.usesTargeting() ? Advice.NONE // rule 36
                    : CardLists.filter(ai.getOpponents().getCardsIn(ZoneType.Battlefield), c -> c.isArtifact() && !c.isToken() && c.getCMC() >= 2).size() >= 3
                    ? Advice.PLAY : Advice.HOLD;
            case "Secret Rendezvous" -> judgeRendezvous(ai, sa);
            case "Lifestream's Blessing" -> judgeBlessing(ai);
            case "Summon: Kujata" -> sa.isSpell() && isMain(ai, PhaseType.MAIN2) ? Advice.HOLD : Advice.NONE; // rule 43
            case "Tifa, Martial Artist" -> isMain(ai, PhaseType.MAIN1) && bigOneGetsThrough(ai) ? Advice.PLAY : Advice.NONE; // rule 21
            case "Sephiroth, Fallen Hero" -> sa.isSpell() || cheapModified(ai) != null ? Advice.NONE : Advice.HOLD; // rule 46
            case "Scavenger Grounds" -> judgeGrounds(ai, sa);
            case "Red XIII, Proud Warrior" -> waitForGraveyard(ai, Card::isEquipment);
            case "Elena, Turk Recruit" -> waitForGraveyard(ai, c -> c.isArtifact() || c.getType().isLegendary());
            case "Unfinished Business" -> judgeUnfinishedBusiness(ai, sa);
            default -> Advice.NONE;
        };
        if (advice != Advice.NONE) {
            return advice;
        }
        if (isFirstCreature(ai, sa)) {
            return Advice.PLAY; // rule 2
        }
        if (sa.isSpell() && isOwnMain(ai) && sa.getHostCard().isEquipment() || sa.isSpell() && HELPERS.contains(name) && helperFirst(ai, sa)) {
            return Advice.PLAY; // rules 2, 17 and 18
        }
        return keepManaForTrick(ai, sa);
    }

    /** Rules 1 to 4. */
    private static Advice judgeCloud(final Player ai) {
        if (!isOwnMain(ai)) {
            return Advice.HOLD;
        }
        if (!equipment(ai).isEmpty()) {
            return Advice.PLAY;
        }
        final Card cheapest = CardLists.filter(ai.getCardsIn(ZoneType.Hand), Card::isEquipment).stream()
                .min(Comparator.comparingInt(Card::getCMC)).orElse(null);
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        if (cheapest != null && cheapest.getCMC() <= mana) {
            return Advice.HOLD; // the equipment first, and then we are asked again
        }
        return isMain(ai, PhaseType.MAIN2) ? Advice.PLAY : Advice.HOLD;
    }

    /** Higher first; rules 1, 16 to 19. */
    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final Card host = sa.getHostCard();
        final String name = host.getName();
        final boolean spell = sa.isSpell();
        if (spell && name.equals(CLOUD)) {
            return equipment(ai).isEmpty() ? -1 : 90;
        }
        if (TableCardRules.isManaRockNow(ai, sa) && cloud(ai) == null && !equipment(ai).isEmpty() && canAffordCloud(ai)
                && ComputerUtilMana.getAvailableManaEstimate(ai) - host.getCMC() + (name.equals("Sol Ring") ? 2 : 1) < costOfCloud(ai)) {
            return 85; // Cloud first when there is no mana for both
        }
        if (sa.isForetelling()) {
            return -2;
        }
        if (spell && name.equals(BLADE) && cloud(ai) == null
                && ComputerUtilMana.getAvailableManaEstimate(ai) >= host.getCMC() + costOfCloud(ai)) {
            return 95;
        }
        if (name.equals(HOLY) && isMain(ai, PhaseType.MAIN2)) {
            return 80; // before the wipe
        }
        if (isFirstCreature(ai, sa)) {
            return 78;
        }
        if (sa.isEquip()) {
            if (name.equals(GREAVES)) {
                return host.isEquipping() ? 75 : 10;
            }
            return POWER.contains(name) ? 70 : PROTECTION.contains(name) || THROUGH.contains(name) ? 50 : 40;
        }
        if (spell && HELPERS.contains(name) && helperFirst(ai, sa)) {
            return 65;
        }
        return spell && host.isEquipment() ? 60 : 0;
    }

    /** Rule 2: with nobody to block, a creature goes before equipment, unless Cloud can follow the equipment this turn. */
    private static boolean isFirstCreature(final Player ai, final SpellAbility sa) {
        if (!sa.isSpell() || !sa.getHostCard().isCreature() || sa.getHostCard().getName().equals(CLOUD) || !isOwnMain(ai)
                || !ai.getCreaturesInPlay().isEmpty()) {
            return false;
        }
        final int cheapest = ai.getCardsIn(ZoneType.Hand).stream().filter(Card::isEquipment).mapToInt(Card::getCMC).min().orElse(0);
        return cloud(ai) == null && (!isCloudWaiting(ai) || ComputerUtilMana.getAvailableManaEstimate(ai) < cheapest + costOfCloud(ai));
    }

    private static boolean isCloudWaiting(final Player ai) {
        return ai.getCommanders().stream().anyMatch(c -> c.isInZone(ZoneType.Command));
    }

    private static int costOfCloud(final Player ai) {
        return CLOUD_COST + ai.getCommanders().stream().mapToInt(c -> 2 * ai.getCommanderCast(c)).sum();
    }

    /** Rule 17. */
    private static boolean helperFirst(final Player ai, final SpellAbility sa) {
        final int left = ComputerUtilMana.getAvailableManaEstimate(ai) - sa.getHostCard().getCMC();
        return isMain(ai, PhaseType.MAIN1) && ai.getCardsIn(ZoneType.Hand).stream().anyMatch(c -> c.isEquipment() && c.getCMC() <= left);
    }

    // Equipment

    private Advice judgeEquip(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai)) {
            return Advice.NONE;
        }
        final Card gear = sa.getHostCard();
        final Card cloud = cloud(ai);
        if (cloud == null) {
            // the free attach is worth most on the Hammer, and mana goes to Cloud first
            return ComputerUtilMana.getAvailableManaEstimate(ai) - cost(sa) >= costOfCloud(ai) || !canAffordCloud(ai) ? Advice.NONE : Advice.HOLD;
        }
        if (gear.getName().equals(GREAVES)) {
            return judgeGreaves(ai, sa, cloud);
        }
        final Card wearer = gear.getEquipping();
        if (cloud.equals(wearer)) {
            return Advice.HOLD;
        }
        if (cloudWants(ai, cloud, gear) && sa.canTarget(cloud)) {
            return playOn(sa, cloud);
        }
        if (wearer != null && wearer.getController().equals(ai) && !ComputerUtilCard.isUselessCreature(ai, wearer) || !isMain(ai, PhaseType.MAIN1)) {
            return Advice.HOLD;
        }
        return playOn(sa, teamMember(ai, sa, gear, cloud));
    }

    /** Rules 5 and 6: whether this piece belongs on Cloud now, given what Cloud wears and what else is there. */
    static boolean cloudWants(final Player ai, final Card cloud, final Card gear) {
        final String name = gear.getName();
        if (!cloud.isEquipped() && !name.equals(CLAMP)) {
            return true; // without any equipment Cloud draws nothing
        }
        final int power = cloud.getNetPower();
        if (power < BIG) {
            if (POWER.contains(name)) {
                return true;
            }
            if (powerBonus(gear) > 0 && power + powerBonus(gear) >= BIG) {
                return true;
            }
        }
        if (PROTECTION.contains(name)) {
            return !(name.equals("Darksteel Plate") && cloud.hasKeyword(Keyword.INDESTRUCTIBLE));
        }
        return THROUGH.contains(name) && !hasWayThrough(cloud);
    }

    private static int powerBonus(final Card gear) {
        return switch (gear.getName()) {
            case "Champion's Helm", "Behemoth Sledge", "Hero's Heirloom", "Summoning Materia" -> 2;
            case "Sword of the Animist" -> 1;
            default -> 0;
        };
    }

    private static boolean hasWayThrough(final Card cloud) {
        return cloud.hasKeyword(Keyword.TRAMPLE) || cloud.isEquippedBy("Trailblazer's Boots");
    }

    /** Rule 5: always last. They move aside for a better piece, once per turn. */
    private Advice judgeGreaves(final Player ai, final SpellAbility sa, final Card cloud) {
        final int turn = ai.getGame().getPhaseHandler().getTurn();
        final boolean more = equipment(ai).stream().anyMatch(e -> !e.getName().equals(GREAVES) && !cloud.equals(e.getEquipping())
                && cloudWants(ai, cloud, e) && equipCost(e) <= ComputerUtilMana.getAvailableManaEstimate(ai));
        if (cloud.equals(sa.getHostCard().getEquipping())) {
            final Card other = more && greavesMovedOn != turn
                    ? ComputerUtilCard.getWorstCreatureAI(CardLists.filter(ai.getCreaturesInPlay(), c -> !c.equals(cloud) && sa.canTarget(c))) : null;
            if (other == null) {
                return Advice.HOLD;
            }
            greavesMovedOn = turn;
            return playOn(sa, other);
        }
        return more || !sa.canTarget(cloud) ? Advice.HOLD : playOn(sa, cloud);
    }

    private static int equipCost(final Card gear) {
        return gear.getSpellAbilities().stream().filter(SpellAbility::isEquip).mapToInt(CloudStrat::cost).min().orElse(99);
    }

    private static int cost(final SpellAbility sa) {
        return sa.getPayCosts() == null ? 0 : sa.getPayCosts().getTotalMana().getCMC();
    }

    /** Rules 5.4, 7 and 39: another creature that can attack this turn and wears nothing yet; Cloud when there is none. */
    private static Card teamMember(final Player ai, final SpellAbility sa, final Card gear, final Card cloud) {
        final List<Card> able = CardLists.filter(ai.getCreaturesInPlay(), c -> !c.equals(cloud) && !c.isEquipped() && sa.canTarget(c)
                && ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(c, o)));
        if (gear.getName().equals(CLAMP)) {
            final Card fodder = ComputerUtilCard.getWorstCreatureAI(CardLists.filter(able, c -> c.getNetToughness() == 1 && isCheap(c)));
            if (fodder != null) {
                return fodder;
            }
            able.removeIf(c -> c.getNetToughness() == 1);
        }
        final Card vincent = able.stream().filter(c -> c.getName().equals(VINCENT)).findFirst().orElse(null);
        if (vincent != null) {
            return vincent;
        }
        final List<Card> safe = CardLists.filter(able, c -> isCheap(c) || ai.getOpponents().stream().anyMatch(o -> attacksSafely(ai, c, o)));
        final Card best = ComputerUtilCard.getBestCreatureAI(safe);
        return best != null || gear.getName().equals(CLAMP) || !sa.canTarget(cloud) ? best : cloud;
    }

    // Attacking

    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!(defender instanceof Player player) || !attacker.getController().equals(ai)) {
            return null;
        }
        final boolean safe = attacksSafely(ai, attacker, player);
        if (attacker.getName().equals(CLOUD)) { // rules 9 to 11
            if (TableAttackRules.finishes(attacker, player)) {
                return true;
            }
            if (!safe || ai.getOpponents().stream().anyMatch(o -> !o.equals(player) && CombatUtil.canAttack(attacker, o) && TableAttackRules.finishes(attacker, o))) {
                return false;
            }
            return !isNeededAtHome(ai, attacker);
        }
        if (attacker.getName().equals(TYRANT) && safe) { // rule 40
            final Player richest = ai.getOpponents().stream().filter(o -> CombatUtil.canAttack(attacker, o) && attacksSafely(ai, attacker, o))
                    .max(Comparator.comparingInt(o -> CardLists.filter(o.getCardsIn(ZoneType.Battlefield), Card::isArtifact).size())).orElse(player);
            return CardLists.count(richest.getCardsIn(ZoneType.Battlefield), Card::isArtifact)
                    <= CardLists.count(player.getCardsIn(ZoneType.Battlefield), Card::isArtifact);
        }
        final boolean withCloud = attacker.isEquipped() && cloudAttacks(ai, combat);
        if (safe) { // rules 12 to 14
            return withCloud ? Boolean.TRUE : null;
        }
        return withCloud && isCheap(attacker);
    }

    /** Rule 11: the swing back would cost more than a third of our life, and less with Cloud at home. */
    private static boolean isNeededAtHome(final Player ai, final Card cloud) {
        if (cloud.hasKeyword(Keyword.VIGILANCE)) {
            return false;
        }
        final int lost = TableAttackRules.lifeLostNextTurn(ai, new CardCollection(cloud));
        return 3 * lost > ai.getLife() && TableAttackRules.lifeLostNextTurn(ai, null) < lost;
    }

    private static boolean attacksSafely(final Player ai, final Card attacker, final Player defender) {
        return TableAttackRules.survives(ai, attacker, defender);
    }

    private static boolean cloudAttacks(final Player ai, final Combat combat) {
        final Card cloud = cloud(ai);
        return cloud != null && (combat != null && combat.isAttacking(cloud) || ai.getOpponents().stream()
                .anyMatch(o -> CombatUtil.canAttack(cloud, o) && (TableAttackRules.finishes(cloud, o) || attacksSafely(ai, cloud, o) && !isNeededAtHome(ai, cloud))));
    }

    /** Rule 12. */
    private static boolean isCheap(final Card c) {
        return (c.isToken() || c.getCMC() <= 2) && !KEEP_ALIVE.contains(c.getName());
    }

    private static boolean bigOneGetsThrough(final Player ai) {
        return ai.getCreaturesInPlay().stream().anyMatch(c -> c.getNetPower() >= BIG && ai.getOpponents().stream()
                .anyMatch(o -> CombatUtil.canAttack(c, o) && getsThrough(c, o)));
    }

    private static boolean getsThrough(final Card attacker, final Player defender) {
        final List<Card> blockers = TableAttackRules.blockersAgainst(attacker, defender);
        return blockers.isEmpty() || !CombatUtil.canBeBlocked(attacker, blockers, null) || attacker.hasKeyword(Keyword.TRAMPLE)
                && attacker.getNetPower() > blockers.stream().mapToInt(Card::getNetToughness).sum();
    }

    // Protection

    /** Rule 22, with one of the cards that make Cloud indestructible. */
    private static Advice saveCloud(final Player ai, final SpellAbility sa) {
        final Card cloud = cloud(ai);
        return cloud != null && sa.canTarget(cloud) && (threat(ai, cloud) == Threat.DESTROY) ? playOn(sa, cloud) : Advice.HOLD;
    }

    private enum Threat { NONE, DESTROY, REMOVE }

    /** What is about to happen to this creature of ours: by the top of the stack, or by the blocks in this combat. */
    private static Threat threat(final Player ai, final Card c) {
        if (!ai.getGame().getStack().isEmpty()) {
            final SpellAbility top = ai.getGame().getStack().peekAbility();
            if (top == null || !top.getActivatingPlayer().isOpponentOf(ai)) {
                return Threat.NONE;
            }
            for (SpellAbility s = top; s != null; s = s.getSubAbility()) {
                final Collection<Card> hit = hitBy(ai, s);
                if (hit.contains(c)) {
                    if (s.getApi() == ApiType.ChangeZone || s.getApi() == ApiType.ChangeZoneAll || s.getApi() == ApiType.SacrificeAll) {
                        return Threat.REMOVE;
                    }
                    if (c.hasKeyword(Keyword.INDESTRUCTIBLE)) {
                        return Threat.NONE;
                    }
                    if (s.getApi() == ApiType.Destroy || s.getApi() == ApiType.DestroyAll) {
                        return Threat.DESTROY;
                    }
                }
            }
            final List<GameObject> threatened = ComputerUtil.predictThreatenedObjects(ai, null, true);
            return threatened.contains(c) && !c.hasKeyword(Keyword.INDESTRUCTIBLE) ? Threat.DESTROY : Threat.NONE;
        }
        final Combat combat = ai.getGame().getCombat();
        if (combat == null || !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS) || c.hasKeyword(Keyword.INDESTRUCTIBLE)) {
            return Threat.NONE;
        }
        final boolean dies = combat.isAttacking(c) ? combat.isBlocked(c) && ComputerUtilCombat.attackerWouldBeDestroyed(ai, c, combat)
                : combat.isBlocking(c) && ComputerUtilCombat.blockerWouldBeDestroyed(ai, c, combat);
        return dies ? Threat.DESTROY : Threat.NONE;
    }

    private static Collection<Card> hitBy(final Player ai, final SpellAbility s) {
        if (s.usesTargeting()) {
            return new ArrayList<>(s.getTargets().getTargetCards());
        }
        final String valid = s.getParamOrDefault(s.hasParam("ValidCards") ? "ValidCards" : "ChangeType", "");
        if (valid.isEmpty() || s.getApi() == ApiType.ChangeZoneAll && !s.getParamOrDefault("Origin", "").contains("Battlefield")) {
            return List.of();
        }
        return CardLists.getValidCards(ai.getCreaturesInPlay(), valid, s.getActivatingPlayer(), s.getHostCard(), s);
    }

    /** Rule 24: Cloud, or at least two other creatures worth keeping. */
    private static boolean isWorthSaving(final Player ai, final Predicate<Threat> threat) {
        final List<Card> lost = CardLists.filter(ai.getCreaturesInPlay(), c -> threat.test(threat(ai, c)));
        return lost.stream().anyMatch(c -> c.getName().equals(CLOUD))
                || lost.stream().filter(c -> !c.isToken() && c.getCMC() >= 3).count() >= 2;
    }

    private static Advice judgeHoly(final Player ai, final SpellAbility sa) {
        if (sa.getHostCard().isInZone(ZoneType.Exile) && dyingInThisCombat(ai)) { // rule 25
            return Advice.PLAY;
        }
        if (isWorthSaving(ai, t -> t == Threat.DESTROY)) {
            final Card cloud = cloud(ai);
            final boolean zackCan = cloud != null && threat(ai, cloud) == Threat.DESTROY && ai.getGame().getStack().size() < 2 && canUseZack(ai);
            return zackCan ? Advice.HOLD : Advice.PLAY;
        }
        // rule 29
        final int left = ComputerUtilMana.getAvailableManaEstimate(ai) - cost(sa);
        final List<Card> theirs = opposingCreatures(ai);
        final boolean wipeNext = isMain(ai, PhaseType.MAIN2) && isOwnMain(ai) && theirs.size() >= 3 && !ai.getCreaturesInPlay().isEmpty()
                && ai.getCardsIn(ZoneType.Hand).stream().anyMatch(c -> WIPES.contains(c.getName()) && costOfWipe(ai, c) <= left);
        return wipeNext ? Advice.PLAY : Advice.HOLD;
    }

    private static int costOfWipe(final Player ai, final Card wipe) {
        final int creatures = wipe.getName().equals("Vanquish the Horde")
                ? CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), Card::isCreature).size() : 0;
        return Math.max(2, wipe.getCMC() - creatures);
    }

    private static boolean canUseZack(final Player ai) {
        return ai.getCreaturesInPlay().stream().anyMatch(c -> c.getName().equals("Zack Fair")) && ComputerUtilMana.getAvailableManaEstimate(ai) >= 1;
    }

    private static boolean dyingInThisCombat(final Player ai) {
        final Combat combat = ai.getGame().getCombat();
        return combat != null && ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS) && !combat.getAttackersOf(ai).isEmpty()
                && ComputerUtilCombat.lifeInSeriousDanger(ai, combat);
    }

    /** Rules 22 to 24. */
    private static Advice judgeConcealment(final Player ai, final SpellAbility sa) {
        final boolean holyCan = ai.getCardsIn(ZoneType.Hand).stream().anyMatch(c -> c.getName().equals(HOLY))
                && ComputerUtilMana.getAvailableManaEstimate(ai) >= 3;
        if (!isWorthSaving(ai, t -> t == Threat.REMOVE || t == Threat.DESTROY && !holyCan && !canUseZack(ai))) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        for (final Card c : ai.getCardsIn(ZoneType.Battlefield)) {
            if ((c.isCreature() || c.isEquipment()) && sa.canTarget(c)) {
                sa.getTargets().add(c);
            }
        }
        return Advice.PLAY;
    }

    /** Rule 27. */
    private static Advice keepManaForTrick(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (!ph.isPlayerTurn(ai) || sa.isManaAbility() || sa.isLandAbility() || cloud(ai) == null) {
            return Advice.NONE;
        }
        final int trick = ai.getCardsIn(ZoneType.Hand).stream().filter(c -> c.getName().equals(HOLY) || c.getName().equals(CONCEALMENT))
                .mapToInt(c -> c.getName().equals(HOLY) ? 3 : Math.max(1, 4 - ai.getCreaturesInPlay().size())).min().orElse(0);
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        final int cost = cost(sa);
        return trick > 0 && cost > 0 && mana >= MANA_TO_HOLD_TRICKS && mana - cost < trick ? Advice.HOLD : Advice.NONE;
    }

    // Wipes and removal

    /** Rule 30. */
    private static Advice judgeAustere(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai)) {
            return Advice.HOLD;
        }
        final List<AbilitySub> modes = CharmEffect.makePossibleOptions(sa);
        modes.removeIf(m -> m.getParamOrDefault("ValidCards", "").equals("Artifact"));
        List<AbilitySub> best = null;
        int most = 0;
        for (int i = 0; i < modes.size(); i++) {
            for (int j = i + 1; j < modes.size(); j++) {
                final List<Card> lost = new ArrayList<>(destroyedBy(ai, sa, modes.get(i)));
                lost.addAll(destroyedBy(ai, sa, modes.get(j)));
                final List<Card> creatures = CardLists.filter(lost, Card::isCreature);
                if (!TableCardRules.isGoodTrade(ai, creatures) && !TableCardRules.savesUs(ai, creatures)) {
                    continue;
                }
                final int gain = value(CardLists.filter(lost, c -> c.getController().isOpponentOf(ai)))
                        - value(CardLists.filter(lost, c -> c.getController().equals(ai)));
                if (best == null || gain > most) {
                    best = new ArrayList<>(List.of(modes.get(i), modes.get(j)));
                    most = gain;
                }
            }
        }
        if (best == null) {
            return Advice.HOLD;
        }
        sa.setSubAbility(null);
        sa.setChosenList(best);
        CharmEffect.chainAbilities(sa, best);
        return Advice.PLAY;
    }

    private static List<Card> destroyedBy(final Player ai, final SpellAbility sa, final AbilitySub mode) {
        return CardLists.filter(CardLists.getValidCards(ai.getGame().getCardsIn(ZoneType.Battlefield), mode.getParam("ValidCards"), ai,
                sa.getHostCard(), mode), c -> !c.hasKeyword(Keyword.INDESTRUCTIBLE));
    }

    private static int value(final Collection<Card> cards) {
        return cards.stream().mapToInt(c -> c.isCreature() ? ComputerUtilCard.evaluateCreature(c) : 50 + 30 * c.getCMC()).sum();
    }

    /** Rule 32; Forge chooses the mode. */
    private static Advice judgeLimitBreak(final Player ai) {
        final List<Card> tapped = CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield),
                c -> c.isCreature() && c.isTapped() && !c.hasKeyword(Keyword.INDESTRUCTIBLE));
        return tapped.stream().anyMatch(c -> c.getController().isOpponentOf(ai) && TableCardRules.matters(ai, c))
                || TableCardRules.isGoodTrade(ai, tapped) ? Advice.NONE : Advice.HOLD;
    }

    /** Rule 33. */
    private static Advice judgeDispatch(final Player ai, final SpellAbility sa) {
        if (!ai.getGame().getStack().isEmpty()) {
            return Advice.HOLD;
        }
        if (hasMetalcraft(ai)) {
            return playOn(sa, TableCardRules.mostImportant(ai, sa));
        }
        return Advice.HOLD;
    }

    private static boolean hasMetalcraft(final Player ai) {
        return CardLists.count(ai.getCardsIn(ZoneType.Battlefield), Card::isArtifact) >= 3;
    }

    /** Rule 34. */
    private static Advice judgeWarp(final Player ai) {
        final boolean dispatch = hasMetalcraft(ai) && ai.getCardsIn(ZoneType.Hand).stream().anyMatch(c -> c.getName().equals("Dispatch"));
        return dispatch && opposingCreatures(ai).stream().anyMatch(c -> TableCardRules.matters(ai, c)) ? Advice.HOLD : Advice.NONE;
    }

    /** Rule 35. */
    private static Advice judgeDecimate(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai)) {
            return Advice.HOLD;
        }
        final List<Card> chosen = new ArrayList<>();
        for (SpellAbility part = sa; part != null; part = part.getSubAbility()) {
            if (!part.usesTargeting()) {
                continue;
            }
            final SpellAbility s = part;
            s.resetTargets();
            final Card target = ai.getOpponents().getCardsIn(ZoneType.Battlefield).stream().filter(c -> s.canTarget(c) && !chosen.contains(c))
                    .max(Comparator.<Card, Boolean>comparing(c -> TableCardRules.matters(ai, c)).thenComparingInt(c -> value(List.of(c)))
                            .thenComparingInt(c -> -c.getId())).orElse(null);
            if (target == null) {
                return Advice.HOLD;
            }
            s.getTargets().add(target);
            chosen.add(target);
        }
        return chosen.stream().filter(c -> TableCardRules.matters(ai, c)).count() >= 2 ? Advice.PLAY : Advice.HOLD;
    }

    // Big cards, graveyard and loose cards

    /** Rule 42. */
    private static Advice judgeRendezvous(final Player ai, final SpellAbility sa) {
        if (!isMain(ai, PhaseType.MAIN2)) {
            return Advice.HOLD;
        }
        final Player smallest = ai.getOpponents().stream().filter(sa::canTarget)
                .min(Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
        if (smallest == null) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        sa.getTargets().add(smallest);
        return keepManaForTrick(ai, sa) == Advice.HOLD ? Advice.HOLD : Advice.PLAY;
    }

    /** Rule 41. */
    private static Advice judgeBlessing(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final boolean now = isOwnMain(ai) && ph.is(PhaseType.MAIN2)
                || ph.is(PhaseType.END_OF_TURN) && ph.isPlayerNextTurn(ai) && ai.getGame().getStack().isEmpty();
        return now && ai.getCreaturesInPlay().stream().anyMatch(c -> c.getNetPower() >= BIG)
                && ai.getCardsIn(ZoneType.Library).size() > 2 * BIG ? Advice.PLAY : Advice.HOLD;
    }

    /** Rule 47. */
    private static Advice judgeGrounds(final Player ai, final SpellAbility sa) {
        if (sa.isManaAbility()) {
            return Advice.NONE;
        }
        final boolean danger = ai.getOpponents().stream().anyMatch(o -> o.getCardsIn(ZoneType.Graveyard).size() >= DANGEROUS_GRAVEYARD);
        return danger && ai.getCardsIn(ZoneType.Graveyard).stream().noneMatch(c -> c.isCreature() || c.isEquipment()) ? Advice.NONE : Advice.HOLD;
    }

    /** Rule 45. */
    private static Advice waitForGraveyard(final Player ai, final Predicate<Card> wanted) {
        return ai.getCreaturesInPlay().size() >= 2 && ai.getCardsIn(ZoneType.Graveyard).stream().noneMatch(wanted) ? Advice.HOLD : Advice.NONE;
    }

    /** Rule 44, with the best creature and the two best pieces of equipment. */
    private static Advice judgeUnfinishedBusiness(final Player ai, final SpellAbility sa) {
        final Card creature = bestToGetBack(ai, sa);
        if (!isOwnMain(ai) || creature == null || !creature.isCreature()) {
            return Advice.HOLD;
        }
        playOn(sa, creature);
        final SpellAbility gear = sa.getSubAbility();
        if (gear != null && gear.usesTargeting()) {
            gear.resetTargets();
            ai.getCardsIn(ZoneType.Graveyard).stream().filter(c -> c.isEquipment() && gear.canTarget(c))
                    .sorted(Comparator.comparingInt(CloudStrat::equipmentRank)).limit(2).forEach(c -> gear.getTargets().add(c));
        }
        return Advice.PLAY;
    }

    /** Rule 44: the lowest rank first. */
    private static Card bestToGetBack(final Player ai, final SpellAbility sa) {
        return ai.getCardsIn(ZoneType.Graveyard).stream().filter(sa::canTarget)
                .min(Comparator.comparingInt(CloudStrat::graveyardRank).thenComparingInt(c -> -c.getCMC()).thenComparingInt(Card::getId)).orElse(null);
    }

    private static int graveyardRank(final Card c) {
        if (c.isEquipment()) {
            return equipmentRank(c);
        }
        final int i = BEST_CREATURES.indexOf(c.getName());
        return 20 + (i >= 0 ? i : c.isCreature() ? 10 : 20);
    }

    /** Rule 5 as one row; what is not in it comes after it. */
    private static int equipmentRank(final Card c) {
        final List<String> row = new ArrayList<>(POWER);
        row.addAll(PROTECTION);
        row.add(GREAVES);
        row.addAll(THROUGH);
        final int i = row.indexOf(c.getName());
        return i >= 0 ? i : row.size();
    }

    /** Rule 46. */
    @Override
    protected Card sacrifice(final Player ai, final SpellAbility sa) {
        return sa.getHostCard().getName().equals("Sephiroth, Fallen Hero") ? cheapModified(ai) : null;
    }

    private static Card cheapModified(final Player ai) {
        return ComputerUtilCard.getWorstCreatureAI(CardLists.filter(ai.getCreaturesInPlay(), c -> c.isModified() && isCheap(c)));
    }

    // Triggers

    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        final Card cloud = cloud(ai);
        if (name.equals(BLADE) && sa.getApi() == ApiType.Attach) {
            final boolean cloudEnters = sa.getTriggeringObject(AbilityKey.Card) instanceof Card c && c.getName().equals(CLOUD);
            return cloudEnters || cloud == null || !cloud.equals(sa.getHostCard().getEquipping()) ? Advice.NONE : Advice.HOLD;
        }
        if (!sa.usesTargeting()) {
            return Advice.NONE;
        }
        return switch (name) {
            case CLOUD -> sa.getApi() == ApiType.Attach ? orForge(sa, bestFreeAttach(ai, sa)) : Advice.NONE;
            case "Armory Automaton" -> aimAutomaton(ai, sa, cloud);
            case "Sephiroth, Fallen Hero" -> orForge(sa, bestForCell(ai, sa));
            case "Yuffie, Materia Hunter" -> orForge(sa, bestToSteal(ai, sa));
            case "Red XIII, Proud Warrior", "Elena, Turk Recruit", "Aerith, Last Ancient" -> orForge(sa, bestToGetBack(ai, sa));
            case "Heidegger, Shinra Executive" -> orForge(sa, cloud != null && !cloud.isTapped() && sa.canTarget(cloud) ? cloud : null);
            default -> Advice.NONE;
        };
    }

    private static Advice orForge(final SpellAbility sa, final Card target) {
        return target == null ? Advice.NONE : playOn(sa, target);
    }

    /** Rule 5.1: the Hammer first. The Blade attaches itself, and Greaves would keep the rest off. */
    private static Card bestFreeAttach(final Player ai, final SpellAbility sa) {
        return equipment(ai).stream().filter(e -> sa.canTarget(e) && !e.getName().equals(CLAMP))
                .min(Comparator.comparingInt((Card e) -> e.getName().equals(BLADE) ? 50 : e.getName().equals(GREAVES) ? 60 : equipmentRank(e))
                        .thenComparingInt(Card::getId)).orElse(null);
    }

    /** Rule 8: opponents' equipment, and ours that nobody wears and Cloud doesn't want. */
    private static Advice aimAutomaton(final Player ai, final SpellAbility sa, final Card cloud) {
        final List<Card> spare = CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), e -> e.isEquipment() && sa.canTarget(e)
                && !sa.getHostCard().equals(e.getEquipping()) && !e.getName().equals(CLAMP)
                && (e.getController().isOpponentOf(ai) || !e.isEquipping() && (cloud == null || !cloudWants(ai, cloud, e))));
        if (spare.isEmpty()) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        spare.forEach(e -> sa.getTargets().add(e));
        return Advice.PLAY;
    }

    /** Rule 38: an attacker that is not modified yet. */
    private static Card bestForCell(final Player ai, final SpellAbility sa) {
        final Combat combat = ai.getGame().getCombat();
        final List<Card> attacking = combat == null ? List.of() : CardLists.filter(combat.getAttackers(), c -> c.getController().equals(ai) && sa.canTarget(c));
        final List<Card> plain = CardLists.filter(attacking, c -> !c.isModified());
        return plain.stream().min(Comparator.comparingInt(Card::getNetPower).thenComparingInt(Card::getId))
                .orElse(attacking.isEmpty() ? null : attacking.get(0));
    }

    /** Rule 37. */
    private static Card bestToSteal(final Player ai, final SpellAbility sa) {
        return ai.getOpponents().getCardsIn(ZoneType.Battlefield).stream().filter(sa::canTarget)
                .max(Comparator.comparingInt((Card c) -> 10 * c.getCMC() + (c.isEquipment() ? 25 : 0) + (c.getManaAbilities().isEmpty() ? 0 : 15))
                        .thenComparingInt(c -> -c.getId())).orElse(null);
    }

    // Shared

    private static boolean canAffordCloud(final Player ai) {
        return isCloudWaiting(ai) && ComputerUtilMana.getAvailableManaEstimate(ai) >= costOfCloud(ai);
    }

    private static Card cloud(final Player ai) {
        return ai.getCreaturesInPlay().stream().filter(c -> c.getName().equals(CLOUD)).findFirst().orElse(null);
    }

    private static List<Card> equipment(final Player ai) {
        return CardLists.filter(ai.getCardsIn(ZoneType.Battlefield), Card::isEquipment);
    }

    private static boolean isMain(final Player ai, final PhaseType phase) {
        return ai.getGame().getPhaseHandler().is(phase, ai);
    }
}
