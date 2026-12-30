package forge.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import forge.card.MagicColor;
import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Thanos, the Mad Titan
 *
 * Five colors of strong Heroes and Villains. Thanos comes early and holds the ground, and once he can destroy half of all creatures.
 * The others attack: many of them draw or cast something when we attack or hit. So: get all colors, keep attacking with what
 * survives it, and let Thanos clean up when the opponents have more than we do.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * MANA
 *
 * 1. A basic land that we search for makes the color that we lack most: what Thanos needs counts most, then our hand, then our library.
 *
 * CASTING
 *
 * 2. Thanos goes before other spells while he costs less than 5, also after he has died. A mana rock goes first when there is mana for
 *    both. From 5 mana on he comes after combat and after the other spells.
 * 3. When his ability would be worth it (card behavior), he goes first whatever he costs, if there is mana for the ability too: that
 *    costs three more, one of it colorless.
 * 4. His ability goes before everything else, then Hour of Revelation, then mana rocks and Austere Command. A wipe takes our own rocks and
 *    creatures along, so they come after it.
 * 5. With mana for his extra turn, Kang the Conqueror goes before other spells. So do the abilities of Kang and Nick Fury, and
 *    Wondrous Revival.
 * 6. With Captain America, Team Leader, Heroes are cast before combat: they get haste. He goes before them, when there is mana for both. With Human Torch, so is the first spell of
 *    the turn that isn't a creature: he then flies and has double strike.
 * 7. Instants that draw are cast at the end of the turn before ours. In our own turn only with at most five lands and none in hand.
 *
 * ATTACKING
 *
 * 8. A creature with 3 or more power attacks when it survives any block and isn't needed at home. What it gains us with lifelink
 *    counts for that. It may cost us half of our life instead of a third when it does something by hitting a player, or
 *    when it is our first attacker and Cosmic Cube, Director Nick Fury or Daredevil give us something for attacking.
 *    Our first attacker and what does something by hitting a player may have less power.
 *    With True Conviction every creature gains us life and strikes twice, so then it is enough when no single blocker kills it.
 * 9. Who is attacked first: a player we can knock out, otherwise the biggest threat among those we can attack safely. Never one
 *    with more than 100 life while there are others.
 * 10. Tony Stark stays home: he looks for artifacts. The Invincible Iron Man, his other side, does attack.
 *     Black Panther, Wakandan King draws cards when we have mana to spare, so he attacks only when he survives it.
 *
 * NOT BUILT
 *
 * Infinite Guideline Station, Superior Spider-Man, Spark Double and Strength of Will: Forge plays those.
 */

/** Thanos, the Mad Titan. The numbers are those of the rules above. */
final class ThanosBehavior extends DeckBehavior {
    private static final String KANG = "Kang the Conqueror";
    private static final String TONY = "Tony Stark";
    private static final String KING = "Black Panther, Wakandan King";
    private static final String CONVICTION = "True Conviction";
    private static final String LEADER = "Captain America, Team Leader";
    private static final String TORCH = "Human Torch";
    private static final Set<String> DRAWS = Set.of("Fact or Fiction", "Forbidden Alchemy", "Thirst for Identity", "Abandon Attachments");
    private static final Set<String> REWARDS_ATTACKS = Set.of("Cosmic Cube", "Director Nick Fury", "Daredevil, Man Without Fear");
    private static final Set<String> REWARDS_HITS = Set.of("Scarlet Witch, Chaotic Avenger", "Power Pack", "Black Panther, Hope Enduring");
    private static final String UNHARMED = "Black Panther, Hope Enduring";
    private static final int EXPENSIVE_THANOS = 5;
    /** What an ability costs in the turn its creature came. */
    private static final int THANOS_ABILITY = 3;
    private static final int KANG_AND_TURN = 8;
    private static final int FEW_LANDS = 5;
    private static final int ENOUGH_POWER = 3;
    private static final int OUT_OF_REACH = 100;

    /** The basic lands we searched for this turn: they may still be on their way. */
    private final List<Card> fetched = new ArrayList<>();
    private int fetchedOn;

    private static boolean has(final Player ai, final String name) {
        return ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(name));
    }

    private static boolean isMain1(final Player ai) {
        return isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN1);
    }

    // Mana

    /** Rule 1. */
    @Override
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        if (sa.getApi() != ApiType.ChangeZone || !sa.getParamOrDefault("Origin", "").contains("Library")
                || !options.stream().allMatch(o -> o instanceof Card c && c.isBasicLand() && c.getOwner().equals(ai))) {
            return null;
        }
        final int turn = ai.getGame().getPhaseHandler().getTurn();
        if (turn != fetchedOn) {
            fetched.clear();
            fetchedOn = turn;
        }
        final Map<String, Card> byColor = options.stream().map(Card.class::cast).filter(c -> !c.getManaAbilities().isEmpty())
                .collect(Collectors.toMap(ThanosBehavior::colorOf, c -> c, (a, b) -> a, LinkedHashMap::new));
        final String wanted = CardBehavior.colorWeLack(ai, byColor.keySet(), fetched);
        final Card land = wanted == null ? null : byColor.get(wanted);
        if (land != null) {
            fetched.add(land);
        }
        return land;
    }

    private static String colorOf(final Card basic) {
        for (final byte color : MagicColor.WUBRG) {
            if (basic.getManaAbilities().stream().anyMatch(m -> m.canProduce(MagicColor.toShortString(color)))) {
                return MagicColor.toLongString(color);
            }
        }
        return MagicColor.Constant.COLORLESS;
    }

    // Casting

    /** Rule 3: his ability is worth it, and we can pay for it in the same turn. */
    private static boolean destroysAtOnce(final Player ai, final Card thanos) {
        final int price = costOfCommander(ai);
        // the extra cost for having been cast before may take one of them
        final int colorless = CardLists.count(ai.getCardsIn(ZoneType.Battlefield), c -> !c.isTapped() && c.getManaAbilities().stream().anyMatch(m -> m.canProduce("C")));
        return colorless > (price > thanos.getCMC() ? 1 : 0) && ComputerUtilMana.getAvailableManaEstimate(ai) >= price + THANOS_ABILITY
                && CardBehavior.betterHalf(ai, thanos) != null;
    }

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        if (!sa.isSpell()) {
            return Advice.NONE;
        }
        final Card card = sa.getHostCard();
        final String name = card.getName();
        if (card.isCommander() && name.equals(CardBehavior.THANOS)) { // rule 2
            if (!isOwnMain(ai)) {
                return Advice.HOLD;
            }
            return costOfCommander(ai) < EXPENSIVE_THANOS || !isMain1(ai) || destroysAtOnce(ai, card) ? Advice.PLAY : Advice.HOLD;
        }
        if (DRAWS.contains(name)) { // rule 7
            final PhaseHandler ph = ai.getGame().getPhaseHandler();
            final boolean before = ph.is(PhaseType.END_OF_TURN) && !ph.isPlayerTurn(ai) && ph.isPlayerNextTurn(ai) && ai.getGame().getStack().isEmpty();
            return before || isOwnMain(ai) && ai.getLandsInPlay().size() <= FEW_LANDS && !ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand)
                    || lightsTorch(ai, sa) ? Advice.PLAY : Advice.HOLD;
        }
        if (name.equals(KANG) && isMain1(ai) && !has(ai, KANG) && ComputerUtilMana.getAvailableManaEstimate(ai) >= KANG_AND_TURN) { // rule 5
            return Advice.PLAY;
        }
        if (leadsTheOthers(ai, sa)) { // rule 6
            return Advice.PLAY;
        }
        final boolean twice = card.getType().isLegendary() && has(ai, name);
        if (!isMain1(ai) || twice || CardBehavior.judgeCard(ai, sa) != Advice.NONE) {
            return Advice.NONE;
        }
        return card.isCreature() && card.getType().hasSubtype("Hero") && has(ai, LEADER) || lightsTorch(ai, sa) ? Advice.PLAY : Advice.NONE; // rule 6
    }

    /** Rule 6: the captain, with mana left for another Hero from our hand. */
    private static boolean leadsTheOthers(final Player ai, final SpellAbility sa) {
        final int left = ComputerUtilMana.getAvailableManaEstimate(ai) - sa.getHostCard().getCMC();
        return sa.getHostCard().getName().equals(LEADER) && isMain1(ai) && !has(ai, LEADER) && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature()
                && c.getType().hasSubtype("Hero") && !c.getName().equals(LEADER) && !has(ai, c.getName()) && c.getCMC() <= left);
    }

    /** Rule 6. */
    private static boolean lightsTorch(final Player ai, final SpellAbility sa) {
        return isMain1(ai) && !sa.getHostCard().isCreature() && !sa.usesTargeting() && !sa.costHasManaX() && has(ai, TORCH)
                && ai.getGame().getStack().getSpellsCastThisTurn().stream().noneMatch(s -> ai.equals(s.getActivatingPlayer()) && !s.getHostCard().isCreature());
    }

    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final Card card = sa.getHostCard();
        final String name = card.getName();
        if (sa.isActivatedAbility() && sa.isPowerUp()) {
            return name.equals(CardBehavior.THANOS) ? 110 : name.equals(KANG) ? 107 : 65; // rules 4 and 5
        }
        if (!sa.isSpell() || !isOwnMain(ai)) {
            return 0;
        }
        if (card.isCommander() && name.equals(CardBehavior.THANOS)) {
            return destroysAtOnce(ai, card) ? 108 : costOfCommander(ai) >= EXPENSIVE_THANOS ? -1 : 90; // rules 2 and 3
        }
        if (rockDelaysCommander(ai, sa) && costOfCommander(ai) < EXPENSIVE_THANOS) {
            return 85;
        }
        return switch (name) {
        case "Hour of Revelation" -> 105;
        case CardBehavior.AUSTERE -> 95;
        case KANG -> ComputerUtilMana.getAvailableManaEstimate(ai) >= KANG_AND_TURN ? 93 : 0;
        case "Wondrous Revival" -> 60;
        case LEADER -> leadsTheOthers(ai, sa) ? 50 : 0;
        default -> 0;
        };
    }

    // Attacking

    private static boolean isInReach(final Player ai, final Player opponent) {
        return opponent.getLife() <= OUT_OF_REACH || ai.getOpponents().stream().allMatch(o -> o.getLife() > OUT_OF_REACH);
    }

    private static boolean survives(final Player ai, final Card attacker, final Player defender) {
        return attacker.getName().equals(UNHARMED) || TableAttackBehavior.survives(ai, attacker, defender)
                || has(ai, CONVICTION) && TableAttackBehavior.blockersAgainst(attacker, defender).stream()
                        .noneMatch(b -> ComputerUtilCombat.canDestroyAttacker(ai, attacker, b, null, false));
    }

    private static int damage(final Card c) {
        return c.getNetCombatDamage() * (c.hasKeyword(Keyword.DOUBLE_STRIKE) ? 2 : 1);
    }

    /** Rule 8. */
    private static boolean mayLeave(final Player ai, final Card attacker, final Combat combat) {
        if (attacker.hasKeyword(Keyword.VIGILANCE)) {
            return true;
        }
        final boolean first = combat == null || combat.getAttackers().isEmpty();
        final int share = REWARDS_HITS.contains(attacker.getName())
                || first && ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> REWARDS_ATTACKS.contains(c.getName())) ? 2 : 3;
        if (!TableAttackBehavior.isNeededAtHome(ai, attacker, combat, share)) {
            return true;
        }
        if (!attacker.hasKeyword(Keyword.LIFELINK)) {
            return false;
        }
        int gained = damage(attacker);
        final CardCollection away = new CardCollection(attacker);
        for (final Card c : combat == null ? List.<Card>of() : combat.getAttackers()) {
            if (!c.equals(attacker) && c.getController().equals(ai)) {
                gained += c.hasKeyword(Keyword.LIFELINK) ? damage(c) : 0;
                if (!c.hasKeyword(Keyword.VIGILANCE)) {
                    away.add(c);
                }
            }
        }
        final int lost = TableAttackBehavior.lifeLostNextTurn(ai, away);
        return lost < ai.getLife() && 2 * (lost - gained) <= ai.getLife();
    }

    private static boolean wantsToAttack(final Player ai, final Card attacker, final Player defender, final Combat combat) {
        return isInReach(ai, defender) && !attacker.getName().equals(TONY) && attacker.getNetCombatDamage() > 0
                && (attacker.getNetPower() >= ENOUGH_POWER || combat == null || combat.getAttackers().isEmpty() || REWARDS_HITS.contains(attacker.getName()))
                && survives(ai, attacker, defender) && mayLeave(ai, attacker, combat);
    }

    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getController().equals(ai)) {
            return null;
        }
        if (attacker.getName().equals(TONY) || attacker.getName().equals(KING) && defender instanceof Player k && !survives(ai, attacker, k)
                || defender instanceof Player p && !isInReach(ai, p)) { // rules 9 and 10
            return Boolean.FALSE;
        }
        return defender instanceof Player player && wantsToAttack(ai, attacker, player, combat) ? Boolean.TRUE : null;
    }

    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.getController().equals(ai) && ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(attacker, o) && wantsToAttack(ai, attacker, o, combat));
    }

    /** Rule 9. */
    @Override
    protected Player defender(final Player ai) {
        final Comparator<Player> threat = Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o));
        final Player dying = ai.getOpponents().stream().filter(o -> canKnockOut(ai, o)).max(threat).orElse(null);
        if (dying != null) {
            return dying;
        }
        final List<Card> able = CardLists.filter(ai.getCreaturesInPlay(), c -> CombatUtil.canAttack(c));
        final Player safe = ai.getOpponents().stream().filter(o -> able.stream().anyMatch(c -> CombatUtil.canAttack(c, o) && wantsToAttack(ai, c, o, null)))
                .max(threat).orElse(null);
        return safe != null || ai.getOpponents().stream().allMatch(o -> isInReach(ai, o)) ? safe
                : ai.getOpponents().stream().filter(o -> isInReach(ai, o)).max(threat).orElse(null);
    }

    /** When every creature that can block stops one of our hardest hitters. */
    private static boolean canKnockOut(final Player ai, final Player defender) {
        final long blockers = defender.getCreaturesInPlay().stream().filter(CombatUtil::canBlock).count();
        return ai.getCreaturesInPlay().stream().filter(c -> CombatUtil.canAttack(c, defender)).map(ThanosBehavior::damage)
                .sorted(Comparator.reverseOrder()).skip(blockers).mapToInt(Integer::intValue).sum() >= defender.getLife();
    }
}
