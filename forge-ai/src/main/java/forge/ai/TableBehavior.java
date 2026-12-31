package forge.ai;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import forge.game.player.Player;

/**
 * How a player at Alex's Commander table plays in general: attacking, wiping, removal. Every rule is off unless asked for.
 * The {@link DeckBehavior} is asked first, and Forge's own judgement comes last. What the AI does with the mulligan rule
 * is here; that a mulligan is free is {@link forge.game.GameRules#hasFreeMulligans}.
 */
public record TableBehavior(Set<Rule> on) {
    public enum Rule {
        /** Redraw seven cards for free until the hand has three lands, then keep it whatever else is in it. */
        MULLIGAN,
        /**
         * Knock out a player with as few attackers as it takes, and not if a survivor could then kill the attacker; the
         * other attackers may go to the next opponent. A player who can be knocked out so is attacked rather than a bigger threat who can't.
         */
        SAFE_KNOCKOUTS,
        /** A commander attacks only if it survives, or if that knocks a player out. */
        COMMANDER_SAFETY,
        /**
         * Wipe the board when the opponents together lose much more than the caster, or to stay alive; before casting creatures, but after
         * combat when the attack can knock a player out. Small creatures are not worth it, and what its controller can make indestructible
         * for free is not lost.
         */
        BOARD_WIPES,
        /** Keep removal for what matters. */
        SAVE_REMOVAL,
        /** Mana rocks come before other spells in the first main phase. */
        MANA_ROCKS,
        /**
         * A creature stays home if the swing back would otherwise cost more than a third of our life, and it makes that less;
         * not when it has vigilance, or when it knocks a player out.
         */
        KEEP_DEFENCE,
        /** Spend no mana in our own upkeep and draw step: see the new card first. Counterspells and saving something of ours are fine. */
        OWN_UPKEEP,
        /** What we may play from exile only until the end of this turn goes before what stays in our hand. */
        EXPIRING_FIRST,
        /**
         * With at most five lands in play and none in hand, spells that draw or look for cards go before other spells, and among
         * the cards that we look at we take a land.
         */
        FIND_LANDS,
        /** No spell or ability that takes cards from our library when fewer than ten would be left. */
        SAVE_LIBRARY,
        /** A player who can't lose the game, such as with Darksteel Angel, is only attacked when there is nobody else. */
        SKIP_UNBEATABLE,
        /**
         * When attacking costs mana, whoever we attack, spells that do nothing for this combat wait until after it as long as they would take
         * the mana that the attack of Forge's choice costs. A player whom no creature of ours can pay to attack is passed over when there
         * is someone else.
         */
        ATTACK_TAX,
        /** Our commander stays in exile while an effect such as airbend lets us cast it from there for less than from the command zone. */
        AIRBENT_COMMANDER,
        /** When no land would let us cast anything more this turn, and nothing in play has an ability to spend its mana on, play one that enters tapped, if it makes the colors we lack at least as well. */
        TAPPED_LANDS,
        /**
         * When the attack that we want isn't allowed because a creature that has to attack is not in it, such as a goaded one, that creature
         * joins it. Forge then gives up the whole attack.
         */
        FORCED_ATTACKERS;

        @Override
        public String toString() {
            return name().toLowerCase().replace('_', '-');
        }
    }

    public static final TableBehavior NONE = new TableBehavior(Set.of());
    public static final TableBehavior ALL = new TableBehavior(EnumSet.allOf(Rule.class));

    public static final int LANDS_TO_KEEP = 3;

    /** "none", "all", or some of the rules, separated by commas. */
    public static TableBehavior parse(final String text) {
        if (text.equals("none")) {
            return NONE;
        }
        if (text.equals("all")) {
            return ALL;
        }
        final Set<Rule> on = EnumSet.noneOf(Rule.class);
        for (final String name : text.split(",")) {
            on.add(Arrays.stream(Rule.values()).filter(r -> r.toString().equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown table behavior " + name)));
        }
        return new TableBehavior(on);
    }

    /** Whether this player follows a rule. */
    static boolean has(final Player p, final Rule rule) {
        return p.getLobbyPlayer() instanceof LobbyPlayerAi ai && ai.getTableBehavior().has(rule);
    }

    public boolean has(final Rule rule) {
        return on.contains(rule);
    }

    /** What {@link #parse} reads; the same rules always give the same text. */
    @Override
    public String toString() {
        return on.isEmpty() ? "none" : on.stream().sorted().map(Rule::toString).collect(Collectors.joining(","));
    }
}
