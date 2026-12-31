package forge.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import forge.card.MagicColor;
import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.util.AITimeoutTracker;

/**
 * How one deck is meant to be played; the rules are at the top of each deck's class. Forge asks the deck first, then the
 * {@link TableBehavior}, and decides itself wherever those have no opinion, so a behavior only holds what is special
 * about its deck. One behavior object serves one player in one game.
 */
public abstract class DeckBehavior {
    /** What a behavior says about a spell or ability that Forge considers. */
    protected enum Advice {
        /** Play it, with the targets the behavior has set. */
        PLAY,
        /** Not now. */
        HOLD,
        /** Let Forge decide. */
        NONE
    }

    /** All decks that have a behavior. */
    private static final Map<String, Supplier<DeckBehavior>> BEHAVIORS = Map.ofEntries(
            Map.entry("black-panther", BlackPantherBehavior::new),
            Map.entry("cloud", CloudBehavior::new),
            Map.entry("dina", DinaBehavior::new),
            Map.entry("elementals", ElementalsBehavior::new),
            Map.entry("jace", JaceBehavior::new),
            Map.entry("nelly-borca", NellyBehavior::new),
            Map.entry("nelly-upgraded", NellyBehavior::new),
            Map.entry("ozai", OzaiBehavior::new),
            Map.entry("sauron", SauronBehavior::new),
            Map.entry("sauron-dark-lord", SauronDarkLordBehavior::new),
            Map.entry("terra", TerraBehavior::new),
            Map.entry("terra-upgraded", TerraBehavior::new),
            Map.entry("teval", TevalBehavior::new),
            Map.entry("thanos", ThanosBehavior::new));

    /** Where a mana rock comes when the behavior doesn't say. */
    private static final int MANA_ROCK_PRIORITY = 100;
    /** What lets our attack knock a player out this turn. */
    private static final int KNOCKOUT_PRIORITY = 90;
    /** Before our own creatures, which it would take along. */
    private static final int WIPE_PRIORITY = 80;
    /** Before what we have mana for: a land may still come this turn. */
    private static final int FIND_LANDS_PRIORITY = 70;
    /** What we can't play after this turn. */
    private static final int EXPIRING_PRIORITY = 60;
    private static final int CARD_PRIORITY = 10;
    private static final int LAST_PRIORITY = -10;

    private int failures;
    /** The basic lands we searched for this turn: they may still be on their way. */
    private final List<Card> fetched = new ArrayList<>();
    private int fetchedOn;

    public static boolean exists(final String deck) {
        return BEHAVIORS.containsKey(deck);
    }

    public static DeckBehavior create(final String deck) {
        return BEHAVIORS.get(deck).get();
    }

    static DeckBehavior of(final Player p) {
        return p.getLobbyPlayer() instanceof LobbyPlayerAi ai ? ai.getDeckBehavior() : null;
    }

    /** How often this behavior crashed and Forge decided instead. */
    public int getFailures() {
        return failures;
    }

    /** Asks a player's behavior; the fallback when there is no behavior, or when it crashes. */
    static <T> T ask(final Player p, final Function<DeckBehavior, T> question, final T fallback) {
        final DeckBehavior behavior = of(p);
        if (behavior == null) {
            return fallback;
        }
        try {
            return question.apply(behavior);
        } catch (final AITimeoutTracker.Expired e) {
            throw e;
        } catch (final RuntimeException e) {
            if (behavior.failures++ == 0) {
                System.err.println("Deck behavior of " + p + " crashed");
                e.printStackTrace();
            }
            return fallback;
        }
    }

    // What a behavior can decide. These are the defaults: no opinion.

    protected Advice judge(final Player ai, final SpellAbility sa) {
        return Advice.NONE;
    }

    /** Higher is considered first; Forge's own order holds between equals. */
    protected int priority(final Player ai, final SpellAbility sa) {
        return 0;
    }

    /** A triggered ability of ours: PLAY after setting its targets, HOLD to do without it if that is allowed. */
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        return Advice.NONE;
    }

    /** Whether a creature attacks this defender; null: no opinion. */
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        return null;
    }

    /** Which opponent to attack first; null: no opinion. */
    protected Player defender(final Player ai) {
        return null;
    }

    /** Whether to do something optional while an ability resolves; null: no opinion. */
    protected Boolean confirm(final Player ai, final SpellAbility sa) {
        return null;
    }

    /** Whether a creature may attack though Forge wants to keep it as a blocker; then attacks() decides. */
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return false;
    }

    /** Whether a creature takes part in an attack that knocks this player out; null: no opinion. */
    protected Boolean joinsKnockout(final Player ai, final Card attacker, final Player defender) {
        return null;
    }

    /** How many creatures of this player can't block us because of what our attack itself does. */
    protected int blockersTakenOut(final Player ai, final Player defender, final Collection<Card> attackers) {
        return 0;
    }

    /** Picks a card or player while an effect resolves; null: no opinion. */
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        return null;
    }

    /** Picks what to sacrifice as a cost; null: no opinion. */
    protected Card sacrifice(final Player ai, final SpellAbility sa) {
        return null;
    }

    /** Picks the first card to discard from these; null: no opinion. */
    protected Card discard(final Player ai, final CardCollectionView options, final SpellAbility sa) {
        return null;
    }

    /** Picks the land to play from these; null: no opinion. */
    protected Card land(final Player ai, final CardCollectionView options) {
        return null;
    }

    /** The graveyard in the order in which delve exiles it; null: no opinion. */
    protected List<Card> delveOrder(final Player ai, final List<Card> graveyard) {
        return null;
    }

    // Shared building blocks.

    /** One of our main phases, with nothing waiting to resolve. */
    protected static boolean isOwnMain(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ph.isPlayerTurn(ai) && ph.getPhase().isMain() && ai.getGame().getStack().isEmpty();
    }

    /** When we search our library for a basic land: one that makes the color we lack most. Null for anything else. */
    protected GameEntity basicWeLack(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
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
                .collect(Collectors.toMap(DeckBehavior::colorOf, c -> c, (a, b) -> a, LinkedHashMap::new));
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

    static int cost(final SpellAbility sa) {
        return sa.getPayCosts() == null ? 0 : sa.getPayCosts().getTotalMana().getCMC();
    }

    /** Our commander can be cast from the command zone or our hand. */
    protected static boolean isCommanderWaiting(final Player ai) {
        // not getCommanders(): those cards don't know where they went after their first move
        return ai.getCardsIn(List.of(ZoneType.Command, ZoneType.Hand)).anyMatch(Card::isCommander);
    }

    /** What our commander costs now, with the extra cost for having been cast before. */
    protected static int costOfCommander(final Player ai) {
        return ai.getCommanders().stream().mapToInt(c -> c.getCMC() + 2 * ai.getCommanderCast(c)).sum();
    }

    /** This rock would leave too little mana for the commander, who can be cast without it. */
    protected static boolean rockDelaysCommander(final Player ai, final SpellAbility sa) {
        if (!TableSpellBehavior.isManaRockNow(ai, sa) || !isCommanderWaiting(ai)) {
            return false;
        }
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return mana >= costOfCommander(ai) && mana - cost(sa) + manaAtOnce(sa.getHostCard()) < costOfCommander(ai);
    }

    /** What a rock gives back this turn. */
    protected static int manaAtOnce(final Card rock) {
        return switch (rock.getName()) {
        case "Sol Ring", "Relic of Sauron" -> 2;
        case "Basalt Monolith" -> 3;
        case "Worn Powerstone", "Everflowing Chalice" -> 0;
        default -> 1;
        };
    }

    protected static int worth(final Collection<Card> cards) {
        return cards.stream().filter(Card::isCreature).mapToInt(ComputerUtilCard::evaluateCreature).sum();
    }

    static void sortByPriority(final Player ai, final List<SpellAbility> all) {
        final Map<SpellAbility, Integer> priorities = new IdentityHashMap<>();
        for (final SpellAbility sa : all) {
            final int deck = ask(ai, behavior -> behavior.priority(ai, sa), 0);
            priorities.put(sa, deck != 0 ? deck : tablePriority(ai, sa));
        }
        all.sort(Comparator.comparingInt(sa -> -priorities.get(sa))); // keeps the order of what is equal
    }

    private static int tablePriority(final Player ai, final SpellAbility sa) {
        if (TableSpellBehavior.isManaRockNow(ai, sa)) {
            return MANA_ROCK_PRIORITY;
        }
        if (CardBehavior.knocksOut(ai, sa)) {
            return KNOCKOUT_PRIORITY;
        }
        if (CardBehavior.comesLast(ai, sa)) {
            return LAST_PRIORITY;
        }
        if (sa.isSpell() && isOwnMain(ai) && Boolean.TRUE.equals(TableSpellBehavior.judgeWipe(ai, sa)) || CardBehavior.wipesNow(ai, sa)) {
            return WIPE_PRIORITY;
        }
        if (TableSpellBehavior.findsLandsNow(ai, sa)) {
            return FIND_LANDS_PRIORITY;
        }
        if (sa.isSpell() && TableSpellBehavior.expiresNow(ai, sa.getHostCard())) {
            return EXPIRING_PRIORITY;
        }
        return CardBehavior.comesFirst(ai, sa) ? CARD_PRIORITY : 0;
    }

    protected static Advice playOn(final SpellAbility sa, final Card target) {
        if (target == null) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        sa.getTargets().add(target);
        return Advice.PLAY;
    }

    protected static List<Card> opposingCreatures(final Player ai) {
        return CardLists.filter(ai.getOpponents().getCardsIn(ZoneType.Battlefield), CardPredicates.CREATURES);
    }

    /** The one with the most combat damage, and among equals the best one. */
    protected static Card hardestHitter(final Collection<Card> creatures) {
        return creatures.stream().max(Comparator.comparingInt(Card::getNetCombatDamage)
                .thenComparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    protected static int damage(final Card c) {
        return c.getNetCombatDamage() * (c.hasKeyword(Keyword.DOUBLE_STRIKE) ? 2 : 1);
    }

    /** We can knock this player out, also when every creature that can block stops one of our hardest hitters. */
    protected static boolean breaksThrough(final Player ai, final Player defender) {
        return breaksThrough(ai, defender, ai.getCreaturesInPlay(), null);
    }

    /** The same with only these creatures, one of which nobody can block. */
    static boolean breaksThrough(final Player ai, final Player defender, final Collection<Card> ours, final Card unblockable) {
        return !hittersNeeded(ai, defender, ours, unblockable).isEmpty();
    }

    /** The fewest attackers with which we break through, those that will be blocked included; none when we can't. */
    static List<Card> hittersNeeded(final Player ai, final Player defender, final Collection<Card> ours, final Card unblockable) {
        if (defender.cantLoseForZeroOrLessLife()) {
            return List.of();
        }
        final List<Card> blockers = CardLists.filter(defender.getCreaturesInPlay(), CombatUtil::canBlock);
        final List<Card> free = new ArrayList<>();
        final List<Card> stoppable = new ArrayList<>();
        ours.stream().filter(c -> damage(c) > 0 && CombatUtil.canAttack(c, defender)).sorted(Comparator.<Card>comparingInt(c -> -damage(c)).thenComparingInt(Card::getId))
                .forEach(c -> (c.equals(unblockable) || blockers.stream().noneMatch(b -> CombatUtil.canBlock(c, b)) ? free : stoppable).add(c));
        final int stopped = Math.max(0, blockers.size() - (blockers.isEmpty() ? 0 : ask(ai, behavior -> behavior.blockersTakenOut(ai, defender, ours), 0)));
        int left = CardBehavior.lifeToTake(ai, defender);
        final List<Card> needed = new ArrayList<>();
        for (final Card c : free) {
            if (left > 0) {
                needed.add(c);
                left -= damage(c);
            }
        }
        for (int i = 0; i < stoppable.size() && left > 0; i++) {
            needed.add(stoppable.get(i));
            left -= i < stopped ? 0 : damage(stoppable.get(i));
        }
        return left > 0 ? List.of() : needed;
    }

    protected static boolean canAttackAnotherThan(final Player ai, final Card c) {
        return ai.getOpponents().stream().anyMatch(o -> !o.equals(c.getController()) && ComputerUtilCombat.canAttackNextTurn(c, o));
    }

    protected static boolean castThisTurn(final Player ai, final Collection<String> names) {
        return ai.getGame().getStack().getSpellsCastThisTurn().stream()
                .anyMatch(sa -> ai.equals(sa.getActivatingPlayer()) && names.contains(sa.getHostCard().getName()));
    }
}
