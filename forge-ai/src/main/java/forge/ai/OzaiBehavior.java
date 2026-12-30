package forge.ai;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import forge.card.MagicColor;
import forge.game.GameEntity;
import forge.game.ability.AbilityUtils;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.cost.CostSacrifice;
import forge.game.keyword.Keyword;
import forge.game.keyword.KeywordInterface;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Ozai, the Phoenix King
 *
 * Attack with Ozai every turn. He makes four mana when he attacks, and while he is in play we never lose mana. With six
 * mana floating he flies and is indestructible. So he attacks first, and we cast our spells after combat. Three hits knock a
 * player out by commander damage.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * OZAI
 *
 * 1. Cast him as soon as there is mana, before other spells, also after he has died: he has haste and gives four mana back.
 *    A mana rock goes first when there is mana for both. From 12 mana on he comes after the other spells. Insurrection goes
 *    before him when it can knock a player out.
 * 2. He attacks when six mana will be floating, counting what attacking gives and what we can still tap, or when nothing can
 *    block him. He stays home if the swing back would otherwise cost more than half of our life, and he then saves as
 *    much life as his attack takes, or we would have less than 10 left. When he knocks a player out, only if that would let
 *    another one kill us; we count what +3/+0 from Avatar Roku, Firebender adds. All creatures that nobody can block attack
 *    when together they knock a player out, with what Fated Firepower adds to each. Right after the attack we tap up to six.
 * 3. He attacks players, never planeswalkers, because of commander damage: one he knocks out, then one who can't block him,
 *    then the one with the most commander damage from him, then the biggest threat. Without him the others go for a player they
 *    knock out, then one where most of them survive whatever blocks, then the biggest threat. They attack a planeswalker only when they
 *    survive whatever blocks, and so does Avatar Roku, who makes mana and Dragons, for a player too.
 *
 * MANA
 *
 * 4. At the end of our turn we tap everything while Ozai is in play: that mana stays. With only Electro or Ashling, who keep
 *    red mana, what makes nothing but red is tapped at the end of the turn before ours. We also tap when Ozai is about to be
 *    destroyed.
 * 5. Before Ozai attacks, spells leave what he needs to reach six mana. After combat they are free to use everything: opponents
 *    mostly remove him in ways that six mana doesn't stop, and a board helps more. Abilities always leave six, and in the
 *    turns of opponents spells do too. Fists of Flame waits for our own turn.
 *    When Ozai has taken enough damage to die, everything leaves six until the damage wears off: tap first.
 * 6. When Ozai is going to attack, spells that do nothing for this combat wait until after it. Avatar Roku, Firebender comes
 *    before combat when something can attack: every attack gives six mana, so Ozai needs none for himself.
 *
 * WHAT TO DO WITH FIREBENDING MANA
 *
 * 7. Without Ozai, Electro or Ashling it is gone after combat. So we use it after blocks: Solstice Revelations, Zuko, Exiled
 *    Prince, Fists of Flame, +3/+0 from Avatar Roku and +2/+0 for Dragons on attackers that get through, Vindictive Warden, Fire Sages, and
 *    then Fire Nation Turret. To knock a player out we also pay for the life that their blockers with lifelink gain.
 * 8. The same abilities take what is left in our second main phase, after all spells; with Ozai only what is left above six
 *    mana. Never in the turn of an opponent, where we could not play what Zuko exiles. Zuko stops with 10 cards in the
 *    library. The Dragons that Avatar Roku makes come first. Solstice Revelations also comes after the other spells.
 * 9. Hall of Echoes becomes a second Ozai before combat, when five mana is floating: it makes four back.
 * 10. Sozin's Comet is cast before combat, with something that keeps the mana and two creatures that can attack. If that is
 *     Ozai, he must be going to attack. Otherwise it is foretold with spare mana.
 * 11. Fated Firepower is cast before combat, for 3 or more, when two creatures or Ozai can attack, or when it makes Ozai
 *     knock a player out. Avatar Roku's +3/+0 may do that too, also with commander damage.
 *
 * OTHER CARDS
 *
 * 12. Blasphemous Act and The Rise of Sozin go before Ozai, unless he can then not be cast and would knock a player out this
 *     turn. When only the mana of his attack leaves six, he attacks first and they wait until after combat. They don't hurt him when six mana is left: tap first, and don't
 *     count him. Otherwise they may only take him when the opponents lose four times what we do, or to stay alive. The Last
 *     Agni Kai also leaves six mana when Ozai is indestructible, because he may be the one that fights.
 * 13. Heartless Summoning: with at most five lands and two creatures to cast, Ozai included. Not later.
 * 14. With at most five lands and none in hand, cards that draw go first, whatever is in our hand, as long as we keep 10 life.
 *     Phyrexian Arena also needs more than 10 life. With a land in hand they come after the other spells, also with a full hand:
 *     better to discard the worst card than to lose the mana.
 *     A card that we can only play this turn keeps the place that the table gives it.
 * 15. Smellerbee discards our hand only when that draws more cards.
 * 16. After Insurrection everything attacks, the player with the least life first.
 * 17. What we take with Jet's Brainwashing attacks too: it goes back anyway.
 *
 * NOT BUILT
 *
 * Firebender Ascension and the choices of Zuko, Conflicted: Forge plays those.
 * Foggy Swamp Visions is never cast: Forge only knows X=0, which does nothing.
 * Canyon Slough: Forge may cycle our last land while Ozai is still too expensive, because it doesn't count what he costs.
 *
 * SEEN, NOT FIXED (round 3 of tuning/ozai-2026-12-30)
 *
 * 5: the X of Erebos's Intervention is not counted, so it can take the six mana that Ozai needs before blocks.
 * 3: with Ozai in play, blockers are not counted for the whole team; and he can attack a player who can't lose the game.
 * 6: Fists of Flame can be cast on a creature that stays home; Fire Nation's Conquest goes before Koh when we defend.
 * 11: Fated Firepower leaves no mana for Vindictive Warden when that would knock a player out.
 * Warstorm Surge doesn't add up its damage to knock a player out.
 */

/** Ozai, the Phoenix King. The numbers are those of the rules above. */
final class OzaiBehavior extends DeckBehavior {
    private static final String OZAI = "Ozai, the Phoenix King";
    private static final String ROKU = "Avatar Roku, Firebender";
    /** The back of The Legend of Roku. */
    private static final String AVATAR = "Avatar Roku";
    private static final String HALL = "Hall of Echoes";
    private static final String COMET = "Sozin's Comet";
    private static final String FIREPOWER = "Fated Firepower";
    private static final String SOLSTICE = "Solstice Revelations";
    private static final String SUMMONING = "Heartless Summoning";
    private static final String INSURRECTION = "Insurrection";
    private static final String BLASPHEMOUS = "Blasphemous Act";
    private static final String AGNI_KAI = "The Last Agni Kai";
    private static final String BRAINWASHING = "Jet's Brainwashing";
    private static final String RISE = "The Rise of Sozin";
    private static final String FISTS = "Fists of Flame";
    private static final String ARENA = "Phyrexian Arena";
    private static final String ZUKO = "Zuko, Exiled Prince";
    private static final String DRAGONS = "Ran and Shaw";
    private static final Set<String> KEEP_RED = Set.of("Electro, Assaulting Battery", "Ashling, Flame Dancer");
    private static final Set<String> DRAWS = Set.of("Night's Whisper", "Ambition's Cost", "Ancient Craving", "Read the Bones", "Cast Away Doubt");
    /** The first is used first. */
    private static final List<String> SINKS = List.of("Avatar Roku", ZUKO, "Vindictive Warden", "Fire Sages", "Fire Nation Turret");
    private static final Set<String> HELPS_COMBAT = Set.of(ROKU, COMET, FIREPOWER, INSURRECTION, BLASPHEMOUS, "Headliner Scarlett",
            "Iroh, Dragon of the West", "Fire Nation's Conquest", "Fire Nation Turret", "Firebender Ascension", BRAINWASHING,
            "Iroh's Demonstration", "Erebos's Intervention", AGNI_KAI, "Expedite", FISTS,
            "Smellerbee, Rebel Fighter", "Urabrask the Hidden", SUMMONING);
    /** What makes Ozai fly and indestructible. */
    private static final int FLIGHT = 6;
    private static final int OZAIS_FIRE = 4;
    private static final int ROKU_MANA = 6;
    private static final int ROKU_PUMP = 3;
    private static final int ROKU_PUMP_COSTS = 3;
    private static final int COMET_MANA = 5;
    private static final int HALL_COSTS = 5;
    private static final int EXPENSIVE_OZAI = 12;
    private static final int COMMANDER_DAMAGE = 21;
    /** He stays home rather than lose more than one in this many parts of our life. */
    private static final int SHARE_AT_RISK = 2;
    private static final int LIBRARY_TO_KEEP = 10;
    private static final int LIFE_TO_KEEP = 10;
    private static final int FEW_LANDS = 5;
    /** What a wipe that takes Ozai along has to be worth, compared to what we lose. */
    private static final int WORTH_OZAI = 4;
    private static final int LEAST_FIREPOWER = 3;
    private static final int FORETELL_COSTS = 2;

    // Mana

    private static int mana(final Player ai) {
        return ComputerUtilMana.getAvailableManaEstimate(ai);
    }

    private static int pool(final Player ai) {
        return ai.getManaPool().totalMana();
    }

    /** What it really costs now, without X. */
    private static int price(final Player ai, final SpellAbility sa) {
        return ComputerUtilMana.calculateManaCost(sa.getPayCosts(), sa, ai, true, 0, false).getConvertedManaCost();
    }

    private static int firebending(final Card c) {
        int total = 0;
        for (final KeywordInterface k : c.getKeywords(Keyword.FIREBENDING)) {
            final String amount = k.getOriginal().split(":")[1];
            total += amount.equals("X") ? Math.max(0, c.getNetPower()) : AbilityUtils.calculateAmount(c, amount, null);
        }
        return total;
    }

    private static List<Card> ozais(final Player ai) {
        return CardLists.filter(ai.getCreaturesInPlay(), c -> c.getName().equals(OZAI));
    }

    private static boolean has(final Player ai, final Set<String> names) {
        return ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> names.contains(c.getName()));
    }

    private static boolean keepsMana(final Player ai) {
        return !ozais(ai).isEmpty() || has(ai, KEEP_RED);
    }

    /** Also while the attackers are being chosen. */
    private static boolean isBeforeAttack(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final Combat combat = ai.getGame().getCombat();
        return ph.isPlayerTurn(ai) && (ph.getPhase().isBefore(PhaseType.COMBAT_DECLARE_ATTACKERS)
                || ph.is(PhaseType.COMBAT_DECLARE_ATTACKERS) && (combat == null || ozais(ai).stream().noneMatch(combat::isAttacking)));
    }

    /** Mana that this turn's attack with Ozai still gives. */
    private static int manaFromAttack(final Player ai, final Card ozai) {
        return isBeforeAttack(ai) ? firebending(ozai) + (has(ai, Set.of(ROKU)) ? ROKU_MANA : 0) : 0;
    }

    /** Rule 2. */
    private static Card attackingSoon(final Player ai) {
        return !isBeforeAttack(ai) ? null : ozais(ai).stream().filter(c -> ai.getOpponents().stream().anyMatch(o -> wantsToAttack(ai, c, o, null)))
                .findFirst().orElse(null);
    }

    /** Rule 5: what has to be left after paying for something now. */
    private static int reserve(final Player ai) {
        if (ozais(ai).isEmpty()) {
            return 0;
        }
        final Card ozai = attackingSoon(ai);
        return Math.max(0, FLIGHT - (ozai == null ? 0 : manaFromAttack(ai, ozai)));
    }

    /** Rule 5. */
    private static boolean spendsReserve(final Player ai, final SpellAbility sa) {
        if (isRokuBeforeCombat(ai, sa)) { // the attack gives back what Ozai needs
            return false;
        }
        final int cost = price(ai, sa);
        final int keep = reserve(ai);
        final int mana = mana(ai);
        if (cost == 0 || keep == 0 || mana < keep || sa.isSpell() && ai.getGame().getPhaseHandler().isPlayerTurn(ai) && attackingSoon(ai) == null
                && !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_ATTACKERS, ai)) {
            return false;
        }
        final int back = sa.isSpell() && TableSpellBehavior.isManaRock(sa.getHostCard()) ? manaAtOnce(sa.getHostCard()) : 0;
        return mana - cost + back < keep;
    }

    /** Rule 5: only being indestructible keeps him alive. */
    private static boolean diesBelowSix(final Player ai) {
        return ozais(ai).stream().anyMatch(c -> c.getLethalDamage() <= 0 && c.hasKeyword(Keyword.INDESTRUCTIBLE));
    }

    /** Rules 2, 4 and 12: tap this for mana that we keep. */
    private static Advice judgeMana(final Player ai, final SpellAbility sa) {
        final Card host = sa.getHostCard();
        if (host.isCreature() || sa.getPayCosts() == null || !sa.getPayCosts().hasTapCost() || !sa.getPayCosts().getTotalMana().isZero()
                || sa.getPayCosts().hasSpecificCostType(CostSacrifice.class)) {
            return Advice.NONE;
        }
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final List<Card> ozais = ozais(ai);
        if (ozais.isEmpty()) {
            return has(ai, KEEP_RED) && isEndBeforeOurs(ai) && makesOnlyRed(host) ? Advice.PLAY : Advice.NONE;
        }
        final boolean couldFly = pool(ai) < FLIGHT && mana(ai) >= FLIGHT;
        if (!ai.getGame().getStack().isEmpty()) {
            return couldFly && ComputerUtil.predictThreatenedObjects(ai, null).stream().anyMatch(ozais::contains) ? Advice.PLAY : Advice.NONE;
        }
        final Combat combat = ai.getGame().getCombat();
        if (couldFly && ph.is(PhaseType.COMBAT_DECLARE_ATTACKERS, ai) && combat != null && ozais.stream().anyMatch(combat::isAttacking)) {
            return Advice.PLAY;
        }
        return ph.is(PhaseType.END_OF_TURN) || isOwnMain(ai) && (diesBelowSix(ai) || tapsForWipe(ai)) ? Advice.PLAY : Advice.NONE;
    }

    private static boolean makesOnlyRed(final Card c) {
        return c.getManaAbilities().stream().allMatch(m -> m.canProduce("R") && !m.canProduce("B") && !m.canProduce("C"));
    }

    private static boolean isEndBeforeOurs(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ph.is(PhaseType.END_OF_TURN) && ph.isPlayerNextTurn(ai) && !ph.isPlayerTurn(ai) && ai.getGame().getStack().isEmpty();
    }

    // Spells and abilities

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        if (sa.isManaAbility()) {
            return judgeMana(ai, sa);
        }
        if (sa.isLandAbility() || sa.getPayCosts() == null) {
            return Advice.NONE;
        }
        final String name = sa.getHostCard().getName();
        if (diesBelowSix(ai) && price(ai, sa) > 0 && pool(ai) - price(ai, sa) < FLIGHT) { // rule 5
            return Advice.HOLD;
        }
        if (sa.isForetelling()) { // rule 10
            return !name.equals(COMET) ? Advice.NONE : ai.getGame().getPhaseHandler().is(PhaseType.MAIN2, ai) && isOwnMain(ai)
                    && mana(ai) - FORETELL_COSTS >= reserve(ai) ? Advice.PLAY : Advice.HOLD;
        }
        if (sa.isActivatedAbility()) {
            return judgeAbility(ai, sa, name);
        }
        if (!sa.isSpell()) {
            return Advice.NONE;
        }
        if (name.equals(OZAI)) { // rule 1
            return isOwnMain(ai) && ozais(ai).isEmpty() ? Advice.PLAY : Advice.HOLD;
        }
        if (name.equals(BLASPHEMOUS) || name.equals(RISE)) {
            return judgeWipe(ai, sa);
        }
        if (name.equals(AGNI_KAI) && !ozais(ai).isEmpty() && pool(ai) >= FLIGHT && pool(ai) - price(ai, sa) < FLIGHT) { // rule 12
            return Advice.HOLD;
        }
        final boolean rock = TableSpellBehavior.isManaRock(sa.getHostCard());
        if (spendsReserve(ai, sa) && !name.equals(INSURRECTION) && !name.equals(COMET)
                || !rock && !HELPS_COMBAT.contains(name) && attackingSoon(ai) != null) { // rules 5 and 6
            return Advice.HOLD;
        }
        if (isRokuBeforeCombat(ai, sa)) { // rule 6
            return Advice.PLAY;
        }
        if (DRAWS.contains(name) && (drawsForLand(ai) || drawsWithSpareMana(ai))) { // rule 14
            return Advice.PLAY;
        }
        return switch (name) {
        case COMET -> isBeforeCombat(ai) && keepsMana(ai) && (ozais(ai).isEmpty() || attackingSoon(ai) != null) && ableToAttack(ai) >= 2 ? Advice.PLAY : Advice.HOLD;
        case FISTS -> judgeFists(ai, sa);
        case ARENA -> ai.getLife() > LIFE_TO_KEEP ? Advice.NONE : Advice.HOLD; // rule 14
        case FIREPOWER -> judgeFirepower(ai, sa);
        case SOLSTICE -> isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN2) || usesCombatMana(ai, sa) ? Advice.PLAY : Advice.HOLD;
        case SUMMONING -> isOwnMain(ai) && ai.getLandsInPlay().size() <= FEW_LANDS && !has(ai, Set.of(SUMMONING))
                && CardLists.count(ai.getCardsIn(ZoneType.Hand), Card::isCreature) + (ozais(ai).isEmpty() ? 1 : 0) >= 2 ? Advice.PLAY : Advice.HOLD; // rule 13
        default -> Advice.NONE;
        };
    }

    private static boolean isBeforeCombat(final Player ai) {
        return isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN1);
    }

    /** Rule 6. */
    private static boolean isRokuBeforeCombat(final Player ai, final SpellAbility sa) {
        return sa.isSpell() && sa.getHostCard().getName().equals(ROKU) && isBeforeCombat(ai) && ableToAttack(ai) > 0;
    }

    private static int ableToAttack(final Player ai) {
        return CardLists.count(ai.getCreaturesInPlay(), c -> CombatUtil.canAttack(c));
    }

    /** Rule 14. */
    private static boolean drawsForLand(final Player ai) {
        return isOwnMain(ai) && ai.getLandsInPlay().size() <= FEW_LANDS && ai.getLife() > LIFE_TO_KEEP
                && !ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand);
    }

    /** Rule 14. */
    private static boolean drawsWithSpareMana(final Player ai) {
        return isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN2) && ai.getLandsInPlay().size() <= FEW_LANDS && ai.getLife() > LIFE_TO_KEEP;
    }

    /** Rule 11. */
    private static Advice judgeFirepower(final Player ai, final SpellAbility sa) {
        final int left = mana(ai) - price(ai, sa);
        for (final Card ozai : ozais(ai)) {
            final int most = left - Math.max(0, FLIGHT - manaFromAttack(ai, ozai));
            if (isBeforeCombat(ai) && most > 0 && ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(ozai, o)
                    && knocksOut(ai, ozai, o, most) && isWorthTheRisk(ai, ozai, o))) {
                sa.setXManaCostPaid(most);
                return Advice.PLAY;
            }
        }
        final int x = left - reserve(ai);
        if (!isBeforeCombat(ai) || x < LEAST_FIREPOWER || attackingSoon(ai) == null && ableToAttack(ai) < 2) {
            return Advice.HOLD;
        }
        sa.setXManaCostPaid(x);
        return Advice.PLAY;
    }

    /** Rule 7: the mana of this combat pays for it, and is lost otherwise. */
    private static boolean usesCombatMana(final Player ai, final SpellAbility sa) {
        return ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS, ai) && ai.getGame().getStack().isEmpty()
                && !keepsMana(ai) && pool(ai) > 0 && pool(ai) >= price(ai, sa);
    }

    /** Rules 5 and 7. */
    private static Advice judgeFists(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (!ph.isPlayerTurn(ai) || isBeforeAttack(ai) && !keepsMana(ai)
                && ai.getCreaturesInPlay().stream().anyMatch(c -> CombatUtil.canAttack(c) && firebending(c) > 0)) {
            return Advice.HOLD;
        }
        final SpellAbility pump = sa.getSubAbility();
        if (!usesCombatMana(ai, sa) || pump == null) {
            return Advice.NONE;
        }
        final Card best = hardestHitter(CardLists.filter(ai.getGame().getCombat().getAttackers(), c -> c.getController().equals(ai) && pump.canTarget(c)));
        if (best == null) {
            return Advice.NONE;
        }
        pump.resetTargets();
        pump.getTargets().add(best);
        return Advice.PLAY;
    }

    private static Advice judgeAbility(final Player ai, final SpellAbility sa, final String name) {
        if (name.equals(HALL)) { // rule 9
            final Card ozai = attackingSoon(ai);
            return sa.getApi() != ApiType.Clone ? Advice.NONE : ozai == null || !isBeforeCombat(ai) || pool(ai) < HALL_COSTS
                    || sa.getHostCard().isTapped() || sa.getHostCard().isCreature() ? Advice.HOLD : playOn(sa, ozai);
        }
        if (name.equals(DRAGONS) || name.equals(ROKU)) {
            return judgePump(ai, sa, name.equals(DRAGONS));
        }
        if (!SINKS.contains(name) || sa.getApi() == ApiType.DealDamage && sa.usesTargeting()) {
            return spendsReserve(ai, sa) ? Advice.HOLD : Advice.NONE;
        }
        if (name.equals(ZUKO) && ai.getCardsIn(ZoneType.Library).size() <= LIBRARY_TO_KEEP) {
            return Advice.HOLD;
        }
        final boolean left = isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN2) && mana(ai) - price(ai, sa) >= reserve(ai);
        return left || usesCombatMana(ai, sa) ? Advice.PLAY : Advice.HOLD; // rules 7 and 8
    }

    /** Rule 7: only after blocks, for attackers that get through; with mana we could keep only to knock a player out. */
    private static Advice judgePump(final Player ai, final SpellAbility sa, final boolean dragons) {
        final Combat combat = ai.getGame().getCombat();
        if (!ai.getGame().getPhaseHandler().isPlayerTurn(ai)) {
            return spendsReserve(ai, sa) || dragons ? Advice.HOLD : Advice.NONE;
        }
        if (combat == null || !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS) || !ai.getGame().getStack().isEmpty()) {
            return Advice.HOLD;
        }
        final List<Card> through = CardLists.filter(combat.getAttackers(), c -> c.getController().equals(ai) && combat.getDefenderByAttacker(c) instanceof Player
                && combat.isUnblocked(c) && (dragons ? c.getType().hasCreatureType("Dragon") : sa.canTarget(c)));
        final int times = mana(ai) / Math.max(1, price(ai, sa));
        final Card commander = dragons ? null : through.stream().filter(c -> {
            final Player p = combat.getDefenderPlayerByAttacker(c);
            final int soFar = p.getCommanderDamage(c) + fire(ai) + ComputerUtilCombat.damageIfUnblocked(c, p, combat, false);
            return c.isCommander() && soFar < COMMANDER_DAMAGE && soFar + times * 3 >= COMMANDER_DAMAGE;
        }).findFirst().orElse(null);
        if (commander != null) {
            return playOn(sa, commander);
        }
        final Card best = hardestHitter(through);
        if (best == null) {
            return Advice.HOLD;
        }
        final Player hit = combat.getDefenderPlayerByAttacker(best);
        final int damage = ComputerUtilCombat.sumDamageIfUnblocked(CardLists.filter(combat.getAttackersOf(hit), combat::isUnblocked), hit);
        final int bonus = dragons ? 2 * CardLists.count(through, c -> hit.equals(combat.getDefenderPlayerByAttacker(c))) : 3;
        final int life = hit.getLife() + CardLists.filter(combat.getAllBlockers(), b -> b.getController().equals(hit) && b.hasKeyword(Keyword.LIFELINK)).stream()
                .mapToInt(Card::getNetCombatDamage).sum(); // they gain that at the same moment
        final boolean kills = damage < life && damage + times * bonus >= life;
        if (!kills && !usesCombatMana(ai, sa) && (dragons || mana(ai) - price(ai, sa) < FLIGHT)) {
            return Advice.HOLD;
        }
        return dragons ? Advice.PLAY : playOn(sa, best);
    }

    // Rule 12

    private static boolean sparesOzai(final Player ai, final SpellAbility sa) {
        return !ozais(ai).isEmpty() && mana(ai) - price(ai, sa) >= FLIGHT;
    }

    private static boolean isGoodWipe(final Player ai, final SpellAbility sa) {
        return isOwnMain(ai) && mana(ai) >= price(ai, sa) && isGoodWipe(ai, sa, sparesOzai(ai, sa));
    }

    private static boolean isGoodWipe(final Player ai, final SpellAbility sa, final boolean sparesOzai) {
        final List<Card> lost = sa.getHostCard().getName().equals(RISE) ? CardBehavior.lostToRise(ai) : TableSpellBehavior.lostTo(ai, sa);
        if (!sparesOzai) { // he may be indestructible now, but not after paying
            ozais(ai).stream().filter(c -> !lost.contains(c)).forEach(lost::add);
        }
        final List<Card> really = sparesOzai ? CardLists.filter(lost, c -> !ozais(ai).contains(c)) : lost;
        final boolean worthIt = really.stream().noneMatch(ozais(ai)::contains)
                || worth(CardLists.filter(really, c -> c.getController().isOpponentOf(ai))) >= WORTH_OZAI * worth(CardLists.filter(really, c -> c.getController().equals(ai)));
        return worthIt && TableSpellBehavior.isGoodTrade(ai, really) || TableSpellBehavior.savesUs(ai, really);
    }

    /** The mana of his attack makes the difference between losing Ozai and keeping him. */
    private static boolean isBetterAfterAttack(final Player ai, final Card ozai, final SpellAbility sa) {
        final int after = mana(ai) + manaFromAttack(ai, ozai) - price(ai, sa);
        return isBeforeAttack(ai) && !sparesOzai(ai, sa) && after >= FLIGHT && isGoodWipe(ai, sa, true);
    }

    private static List<SpellAbility> wipes(final Player ai) {
        return ai.getCardsIn(List.of(ZoneType.Hand, ZoneType.Exile)).stream().filter(c -> Set.of(BLASPHEMOUS, RISE).contains(c.getName())
                && (c.isInZone(ZoneType.Hand) || !c.mayPlay(ai).isEmpty())).map(c -> {
                    final SpellAbility sa = c.getFirstSpellAbility();
                    sa.setActivatingPlayer(ai);
                    return sa;
                }).collect(Collectors.toList());
    }

    /** We can cast Ozai or this wipe but not both, and he knocks a player out this turn. */
    private static boolean ozaiWinsMore(final Player ai, final SpellAbility wipe) {
        final Card ozai = !ozais(ai).isEmpty() || !isBeforeCombat(ai) ? null : ai.getCardsIn(List.of(ZoneType.Command, ZoneType.Hand)).stream()
                .filter(c -> c.getName().equals(OZAI)).findFirst().orElse(null);
        final int mana = mana(ai);
        if (ozai == null || mana < costOfCommander(ai) || mana - price(ai, wipe) >= costOfCommander(ai)) {
            return false;
        }
        final boolean flies = mana - costOfCommander(ai) + OZAIS_FIRE >= FLIGHT;
        return ai.getOpponents().stream().anyMatch(o -> {
            final List<Card> blockers = CardLists.filter(o.getCreaturesInPlay(), b -> CombatUtil.canBlock(b)
                    && (!flies || b.hasKeyword(Keyword.FLYING) || b.hasKeyword(Keyword.REACH)));
            final int damage = ozai.getNetPower() + fire(ai) - blockers.stream().mapToInt(b -> ComputerUtilCombat.getDamageToKill(b, false)).sum();
            return damage > 0 && (damage >= o.getLife() && !o.cantLoseForZeroOrLessLife() || o.getCommanderDamage(ozai) + damage >= COMMANDER_DAMAGE);
        });
    }

    private static Advice judgeWipe(final Player ai, final SpellAbility sa) {
        final Card ozai = attackingSoon(ai);
        return !isGoodWipe(ai, sa) || sparesOzai(ai, sa) && pool(ai) - price(ai, sa) < FLIGHT || ozaiWinsMore(ai, sa)
                || ozai != null && isBetterAfterAttack(ai, ozai, sa) ? Advice.HOLD : Advice.PLAY;
    }

    private static boolean tapsForWipe(final Player ai) {
        final boolean forAgniKai = pool(ai) >= FLIGHT && ai.getCardsIn(ZoneType.Hand).stream().filter(c -> c.getName().equals(AGNI_KAI)).map(Card::getFirstSpellAbility)
                .anyMatch(sa -> {
                    sa.setActivatingPlayer(ai);
                    return sparesOzai(ai, sa) && pool(ai) - price(ai, sa) < FLIGHT;
                });
        return forAgniKai || wipes(ai).stream().anyMatch(sa -> sparesOzai(ai, sa) && pool(ai) - price(ai, sa) < FLIGHT && isGoodWipe(ai, sa));
    }

    // The order of play

    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (sa.isManaAbility()) { // what black spells don't need goes first
            return 200 + (sa.canProduce("R") ? 1 : 0) + (sa.getHostCard().getManaAbilities().stream().anyMatch(m -> m.canProduce("B")) ? 0 : 2);
        }
        if (!isOwnMain(ai) && !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS, ai)) {
            return 0;
        }
        if (sa.isForetelling()) {
            return name.equals(COMET) ? -4 : 0;
        }
        if (sa.isActivatedAbility()) {
            return name.equals(HALL) ? 75 : name.equals(DRAGONS) || name.equals(ROKU) ? -5 : SINKS.contains(name) ? -5 - SINKS.indexOf(name) : 0;
        }
        if (!sa.isSpell()) {
            return 0;
        }
        if (rockDelaysCommander(ai, sa)) {
            return 85;
        }
        if (TableSpellBehavior.expiresNow(ai, sa.getHostCard()) && DRAWS.contains(name)) { // rule 14
            return drawsForLand(ai) ? 70 : 0;
        }
        return switch (name) {
        case OZAI -> costOfCommander(ai) >= EXPENSIVE_OZAI ? -1 : 90;
        case RISE, BLASPHEMOUS -> isGoodWipe(ai, sa) && !ozaiWinsMore(ai, sa) ? 92 : 0;
        case SUMMONING -> 95;
        case INSURRECTION -> CardBehavior.judgeInsurrection(ai) == Advice.PLAY ? 93 : 0;
        case ROKU -> isRokuBeforeCombat(ai, sa) ? 80 : 0;
        case COMET, FIREPOWER -> -2;
        case SOLSTICE -> -3;
        default -> !DRAWS.contains(name) ? 0 : drawsForLand(ai) ? 70 : drawsWithSpareMana(ai) ? -1 : 0;
        };
    }

    // Attacking

    private static boolean willFly(final Player ai, final Card ozai) {
        return ozai.hasKeyword(Keyword.FLYING) || mana(ai) + manaFromAttack(ai, ozai) >= FLIGHT;
    }

    /** Who could block him. */
    private static List<Card> blockers(final Player ai, final Card ozai, final Player defender) {
        return !willFly(ai, ozai) ? TableAttackBehavior.blockersAgainst(ozai, defender) : CardLists.filter(defender.getCreaturesInPlay(),
                b -> CombatUtil.canBlock(b) && (b.hasKeyword(Keyword.FLYING) || b.hasKeyword(Keyword.REACH)));
    }

    /** What Fated Firepower adds to our damage; Forge's predictions leave that out. */
    private static int fire(final Player ai) {
        return ai.getCardsIn(ZoneType.Battlefield).stream().filter(c -> c.getName().equals(FIREPOWER)).mapToInt(c -> c.getCounters(CounterEnumType.FIRE)).sum();
    }

    private static boolean isWorthTheRisk(final Player ai, final Card ozai, final Player defender) {
        final List<Player> others = ai.getOpponents().stream().filter(o -> !o.equals(defender)).collect(Collectors.toList());
        return others.isEmpty() || TableAttackBehavior.isWorthTheRisk(ai, others, List.of(ozai));
    }

    private static boolean knocksOut(final Player ai, final Card ozai, final Player defender) {
        return knocksOut(ai, ozai, defender, blockers(ai, ozai, defender).isEmpty() ? pumps(ai, ozai) : 0);
    }

    /** Rule 2: what +3/+0 from Avatar Roku adds when nobody blocks, paid with all red mana that this attack leaves us. */
    private static int pumps(final Player ai, final Card ozai) {
        if (!has(ai, Set.of(ROKU))) {
            return 0;
        }
        final int red = ai.getManaPool().getAmountOfColor(MagicColor.RED) + manaFromAttack(ai, ozai)
                + CardLists.count(ai.getCardsIn(ZoneType.Battlefield), c -> c.isUntapped() && !c.isCreature()
                && c.getManaAbilities().stream().anyMatch(m -> m.canProduce("R") && m.getPayCosts().getTotalMana().isZero()));
        return red / ROKU_PUMP_COSTS * ROKU_PUMP;
    }

    /** Rule 2: the attackers that this player can't block, when together they knock the player out; empty when they don't. */
    private static List<Card> team(final Player ai, final Player defender) {
        final List<Card> team = CardLists.filter(ai.getCreaturesInPlay(), c -> CombatUtil.canAttack(c, defender)
                && (c.getName().equals(OZAI) ? blockers(ai, c, defender) : TableAttackBehavior.blockersAgainst(c, defender)).isEmpty());
        final int damage = team.stream().mapToInt(c -> fire(ai) + ComputerUtilCombat.damageIfUnblocked(c, defender, null, false)).sum();
        final boolean enough = damage >= CardBehavior.lifeToTake(ai, defender) && !defender.cantLoseForZeroOrLessLife();
        return team.size() > 1 && enough || team.size() == 1 && enough && fire(ai) > 0 ? team : List.of();
    }

    /** Rule 2. */
    private static boolean attacksWithTeam(final Player ai, final Card attacker, final Player defender) {
        final List<Card> team = team(ai, defender);
        if (!team.contains(attacker)) {
            return false;
        }
        final List<Player> others = ai.getOpponents().stream().filter(o -> !o.equals(defender)).collect(Collectors.toList());
        return others.isEmpty() || TableAttackBehavior.isWorthTheRisk(ai, others, team);
    }

    private static boolean knocksOut(final Player ai, final Card ozai, final Player defender, final int extra) {
        final int damage = extra + fire(ai) + ComputerUtilCombat.damageIfUnblocked(ozai, defender, null, false)
                - blockers(ai, ozai, defender).stream().mapToInt(b -> ComputerUtilCombat.getDamageToKill(b, false)).sum();
        return damage > 0 && (damage >= defender.getLife() && !defender.cantLoseForZeroOrLessLife()
                || ozai.isCommander() && defender.getCommanderDamage(ozai) + damage >= COMMANDER_DAMAGE);
    }

    /** Rule 2. */
    private static boolean wantsToAttack(final Player ai, final Card ozai, final Player defender, final Combat combat) {
        if (!CombatUtil.canAttack(ozai, defender) || !willFly(ai, ozai) && !blockers(ai, ozai, defender).isEmpty()) {
            return false;
        }
        if (knocksOut(ai, ozai, defender)) {
            return isWorthTheRisk(ai, ozai, defender);
        }
        return attacksWithTeam(ai, ozai, defender) || !isNeededAtHome(ai, ozai, combat);
    }

    /** Rule 2. */
    private static boolean isNeededAtHome(final Player ai, final Card ozai, final Combat combat) {
        if (!TableAttackBehavior.isNeededAtHome(ai, ozai, combat, SHARE_AT_RISK)
                || wipes(ai).stream().anyMatch(sa -> isBetterAfterAttack(ai, ozai, sa))) { // rule 12: then there is no swing back
            return false;
        }
        final CardCollection away = new CardCollection();
        if (combat != null) {
            away.addAll(CardLists.filter(combat.getAttackers(), a -> !a.equals(ozai) && a.getController().equals(ai) && !a.hasKeyword(Keyword.VIGILANCE)));
        }
        final int withHim = TableAttackBehavior.lifeLostNextTurn(ai, away);
        away.add(ozai);
        final int withoutHim = TableAttackBehavior.lifeLostNextTurn(ai, away);
        return ai.getLife() - withoutHim < LIFE_TO_KEEP || withoutHim - withHim >= ozai.getNetCombatDamage();
    }

    private static boolean isInsurrection(final Player ai) {
        return ai.getGame().getPhaseHandler().isPlayerTurn(ai) && castThisTurn(ai, Set.of(INSURRECTION));
    }

    private static boolean isBorrowed(final Player ai, final Card c) {
        return !c.getOwner().equals(ai) && c.hasKeyword(Keyword.HASTE) && castThisTurn(ai, Set.of(BRAINWASHING));
    }

    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getController().equals(ai)) {
            return null;
        }
        if (!(defender instanceof Player player)) { // rule 3
            return attacker.getName().equals(OZAI) || defender instanceof Card walker && !isBorrowed(ai, attacker) && !isInsurrection(ai)
                    && !TableAttackBehavior.survives(ai, attacker, walker.getController()) ? Boolean.FALSE : null;
        }
        if (isInsurrection(ai) || isBorrowed(ai, attacker)) { // rules 16 and 17
            return Boolean.TRUE;
        }
        if (attacker.getName().equals(OZAI) ? wantsToAttack(ai, attacker, player, combat) : attacksWithTeam(ai, attacker, player)) {
            return Boolean.TRUE;
        }
        return attacker.getName().equals(AVATAR) && !TableAttackBehavior.survives(ai, attacker, player) ? Boolean.FALSE : null; // rule 3
    }

    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.getController().equals(ai) && (isInsurrection(ai) || isBorrowed(ai, attacker)
                || ai.getOpponents().stream().anyMatch(o -> attacker.getName().equals(OZAI) ? wantsToAttack(ai, attacker, o, combat) : attacksWithTeam(ai, attacker, o)));
    }

    /** Rules 3 and 16. */
    @Override
    protected Player defender(final Player ai) {
        if (isInsurrection(ai)) {
            return ai.getOpponents().stream().min(Comparator.comparingInt(Player::getLife)).orElse(null);
        }
        final Player together = ai.getOpponents().stream().filter(o -> team(ai, o).stream().anyMatch(c -> attacksWithTeam(ai, c, o)))
                .max(Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
        if (together != null) {
            return together;
        }
        final Card ozai = ozais(ai).stream().filter(CombatUtil::canAttack).max(Comparator.comparing(Card::isCommander)).orElse(null);
        if (ozai == null) {
            return defenderWithoutHim(ai);
        }
        return ai.getOpponents().stream().filter(o -> wantsToAttack(ai, ozai, o, null))
                .max(Comparator.<Player>comparingInt(o -> knocksOut(ai, ozai, o) ? 1 : 0)
                        .thenComparingInt(o -> blockers(ai, ozai, o).isEmpty() ? 1 : 0).thenComparingInt(o -> o.getCommanderDamage(ozai))
                        .thenComparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
    }

    /** Rule 3; null when no attacker survives anywhere. */
    private static Player defenderWithoutHim(final Player ai) {
        final List<Card> attackers = CardLists.filter(ai.getCreaturesInPlay(), c -> CombatUtil.canAttack(c));
        return ai.getOpponents().stream().filter(o -> breaksThrough(ai, o) || survivors(ai, attackers, o) > 0)
                .max(Comparator.<Player>comparingInt(o -> breaksThrough(ai, o) ? 1 : 0).thenComparingInt(o -> survivors(ai, attackers, o))
                        .thenComparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
    }

    private static int survivors(final Player ai, final List<Card> attackers, final Player defender) {
        return CardLists.count(attackers, c -> CombatUtil.canAttack(c, defender) && TableAttackBehavior.survives(ai, c, defender));
    }

    // Triggers

    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        if (!sa.getHostCard().getName().equals("Smellerbee, Rebel Fighter") || sa.getApi() != ApiType.Draw) {
            return Advice.NONE;
        }
        final Combat combat = ai.getGame().getCombat(); // rule 15
        final int hand = ai.getCardsIn(ZoneType.Hand).size();
        return combat != null && combat.getAttackers().size() > hand ? Advice.NONE : Advice.HOLD;
    }
}
