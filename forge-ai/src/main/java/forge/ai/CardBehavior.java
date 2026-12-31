package forge.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import forge.ai.DeckBehavior.Advice;
import forge.card.CardType;
import forge.card.MagicColor;
import forge.card.mana.ManaCostShard;
import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.ability.effects.CharmEffect;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.cost.CostExile;
import forge.game.keyword.Keyword;
import forge.game.mana.ManaCostBeingPaid;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.AbilitySub;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;
import forge.util.AITimeoutTracker;

/*
 * HOW ANYONE PLAYS THESE CARDS
 *
 * What makes sense with a card in whatever deck it is. What a deck wants from it belongs in its DeckBehavior, which is
 * asked first; what holds for all cards of a kind, such as board wipes, belongs in TableBehavior, which comes after this.
 *
 * Living Death: only when we gain clearly from it (a good flyer's worth or more), gain more than every opponent, and
 *     have the best creatures afterwards. What we have in play counts as lost.
 * Reanimate: for a strong creature in any graveyard, the best one, as long as we keep at least 10 life. With eight mana sources a decent one will do.
 * Extract from Darkness: once a strong creature is in any graveyard; it takes the best one.
 * Too Greedily, Too Deep: for the strong creature that leaves us best off, counting what its damage kills on both sides.
 * Subjugate the Hobbits: when it takes at least three creatures from the opponents.
 * Knollspine Dragon: after combat. It swaps our hand only if that gives us more cards.
 * Summons of Saruman: only for 3 or more. The flashback leaves strong creatures and cards with flashback in the
 *     graveyard, and we keep 15 cards in the library.
 * Shiny Impetus: on an opponent's creature, the one that hits hardest and can attack someone else. With one opponent
 *     left Forge decides.
 * Haunting Voyage: for at least two good creatures of the type it takes. Foretell it after combat with spare mana.
 * Jubilation: before combat when at least two other creatures can attack, otherwise after combat.
 * Jubilation, Subterfuge: encore only before combat, with the mana for every token to attack.
 * Jegantha, the Wellspring: its mana can't pay generic costs, so only for what asks for all five colors or for nothing generic.
 * Endurance, Fury: pay mana for them. Exiling a card instead only when we would die next turn, and Endurance also when an
 *     opponent has three strong creatures in the graveyard.
 * Foundation Breaker: it doesn't have to destroy anything, so never something of ours.
 * Any spell that an effect lets us cast without paying, such as with Etali or Impulsivity: not with X, and a board wipe only when
 *     the opponents lose more than twice what we do. Living Death by its own rule.
 * Return of the Wildspeaker: draw from 4 power on, after combat, with at most four other cards in hand. +3/+3 when that knocks out a player who did not block.
 * Ashling, the Limitless: evoke for {4} before combat what costs 5 or more and does something when it enters: it does so
 *     twice, and the copy can attack. Anything else is cast instead: then we keep it.
 * Celes, Rune Knight: she draws one more than we discard, so discard what the deck wants in the graveyard, lands we no
 *     longer need and cards we can't cast soon.
 * Priest of Fell Rites: sacrifice him for a strong creature in our graveyard, if that leaves us 5 life. Unearth him only for
 *     that.
 * Stitch Together: for a strong creature, once there are seven cards in the graveyard.
 * Phoenix Down: for the best creature it can return, if that is a decent one.
 * Coin of Fate: with two strong creatures in the graveyard, because an opponent chooses which one we get.
 * Anger: belongs in the graveyard and is never returned from it, also before we have a Mountain.
 * The Warring Triad: only a creature worth returning with eight other cards in the graveyard.
 * Commander's Sphere, Mind Stone: not sacrificed for a card before we have eight mana sources, unless we would lose them.
 * Toxic Deluge: as the table behavior board-wipes, with the smallest X that does it best. We keep 10 life, unless it saves us.
 * Final Act: as the table behavior board-wipes; it then also destroys planeswalkers and exiles graveyards. Also for two
 *     planeswalkers of the opponents, and then it leaves the creatures alone.
 * Culling Ritual: before combat, when the opponents lose at least three permanents more than we do.
 * Planar Engineering: in our own main phase, as long as there are four basic lands left to find.
 * Restorative Technique: in our own main phase, for ourselves; the counter goes to our best creature, but it doesn't need one.
 * Hermit Druid: at the end of the turn before ours, or before our land when we have none in hand, as long as 30 cards are left
 *     in the library.
 * Exsanguinate: after combat, for 5 or more, or when it knocks a player out.
 * Culling the Weak: before combat, for a creature of mana value 2 or less, when the mana lets us cast a card that we couldn't
 *     cast otherwise.
 * Wight of the Reliquary: sacrifice only a token or a creature worth less than a land, at the end of the turn before ours.
 * Ribtruss Roaster: devour every token with 2 power or less: each one gives a Pest every turn.
 * Beledros Witherbloom: pay 10 life for our lands when that leaves 15, we don't die next turn without that life, and
 *     there is a card with mana value 6 or more in hand to cast with them.
 * Stensian Sanguinist: deathtouch goes to the attacker that is hardest to block, because it has to hit a player.
 * Deadly Brew: with no creature of our own, or one that is worth little.
 * The Legend of Kyoshi: with a creature with 3 or more power.
 * Insurrection: before combat, when all creatures together have enough power to knock an opponent out, and at least two of
 *     them are not ours.
 * The Rise of Sozin: it destroys all creatures at once, so as the table behavior board-wipes. The second chapter searches the
 *     opponent whose card Forge names.
 * Rakdos Carnarium and the other lands that return a land: with any other land in play, also when that is no basic. After combat and
 *     after all spells, and it returns a tapped land: it gives no mana this turn itself.
 * Archfiend of Despair: what its controller's opponents lose in a turn counts double, in our attacks and in what we expect
 *     from theirs. With it we attack the player that this knocks out.
 * Electro, Assaulting Battery: when he leaves play we pay all we can.
 * Koh, the Face Stealer: takes the abilities of the best creature he exiled, not of one that makes us sacrifice something every
 *     turn. Without such a creature he doesn't choose, because every choice costs a life.
 * Foggy Swamp Visions, Waterbender's Restoration: never, because Forge only casts them for X=0.
 * Kindred Summons: name the type with which it finds most, so one that is in our library too.
 * Kazuul, Tyrant of the Cliffs: attacking its controller costs {3} for each attacker, because each one that we don't pay for gives them
 *     a blocker. So only to knock them out, with that paid.
 * Ash Barrens: trade it for a basic land with the mana that is left after combat, when we lack a color and don't need it as our land this
 *     turn. Another land is played first.
 * Light Up the Stage: for its full cost only after combat and after all other spells.
 * Iroh's Demonstration: 4 damage when that kills a creature that matters (as the table behavior save-removal), otherwise 1 damage
 *     to each when that kills at least two.
 * Erebos's Intervention: on a creature that matters (as the table behavior save-removal), with X no larger than it takes. Never on graveyards.
 * Headliner Scarlett: before combat; the opponent who can't block is one that we can then knock out, or the biggest threat
 *     with creatures.
 * Smellerbee, Urabrask the Hidden: they give haste, so before combat when there is mana for another creature after them.
 *     Otherwise after combat.
 * Expedite: before combat on a creature with 3 or more power that can't attack yet, otherwise after combat for the card.
 * The Last Agni Kai: only when our creature survives and kills one that matters.
 * Arcane Denial: for commanders, spells with mana value 5 or more, board wipes, spells aimed at our creatures with 5 or more
 *     power, and tricks during our own combat. Not for a creature that is evoked.
 * Everflowing Chalice: never without a counter. Before combat with up to four mana, later with what is left after
 *     the other spells of our second main phase.
 * Decree of Pain: as the table behavior board-wipes. Cycle it when -2/-2 kills at least two creatures of the opponents, worth twice
 *     what we lose, or when that saves us. Not during our own attack.
 * Rakdos Charm: when the damage knocks an opponent out and leaves us alive; on an artifact that matters (as the table behavior
 *     save-removal); or on a graveyard with three strong creatures.
 * Rakdos Joins Up: for a strong creature in our graveyard, the best one.
 * Borne Upon a Wind: for the card, at the end of the turn before ours or after combat, with mana that nothing else needs. When we need
 *     lands (table behavior find-lands) it goes before other spells.
 * Grishnákh, Brash Instigator: before combat when there is a creature to take, otherwise after it.
 * Monstrosity of the Lake: before combat when there are {5} more for its ability, creatures to tap and creatures of ours to attack.
 *     Otherwise Forge decides. Cycle it only with fewer than six lands and none in hand.
 * The Balrog of Moria: cycle it only while it costs at least three mana more than we have.
 * Diluvian Primordial, Sepulchral Primordial: after combat also when the graveyards have nothing for them.
 * Dream Harvest: before combat when there is mana, so that what it finds can still attack or help.
 * Chainer, Nightmare Adept: use his ability before combat, for the best creature that we can cast from our graveyard.
 * Thanos, the Mad Titan: he destroys the odd or the even creatures, whichever is better for us, when that takes at least two from the
 *     opponents, worth twice what we lose: in our main phase or at the end of the turn before ours. In a combat when it saves us.
 * Kang the Conqueror: take the extra turn as soon as there is mana.
 * Nick Fury, Agent of S.H.I.E.L.D.: use his ability in our main phase as soon as there is mana.
 * Black Panther, Wakandan King: at the end of the turn before ours, move the counters from a land to our hardest hitter for a card.
 * Tony Stark: look for an artifact at the end of the turn before ours.
 * Sensational Spider-Man: remove the stun counters again, for cards.
 * Austere Command: the two modes that hurt the opponents most compared with us, when the creatures lost are a good trade (as the table
 *     behavior board-wipes). Never without paying, because Forge then takes any two modes.
 * Cosmic Cube: when we have no creature to attack with, a creature from our hand goes first.
 * Hour of Revelation: as the table behavior board-wipes, or when the opponents lose at least four permanents, worth twice ours.
 * Thor, God of Thunder, Carnage, Crimson Chaos: after combat also when the graveyard has nothing for them.
 * True Conviction: with at least two creatures.
 * Wondrous Revival: for at least two Heroes, the best three.
 * Stargaze: after combat, for 3 or more, as long as we keep 10 life.
 * The Thriving lands: they get the color that we lack most.
 * Spider-Man 2099: his damage goes to a player it knocks out, otherwise to a creature that it kills and that matters (as the table
 *     behavior save-removal), otherwise to the biggest threat among the players who can lose.
 * Strength of Will: on our best creature that would otherwise die, from the third-best kind up (a 3/3 with an ability): in combat after
 *     blocks, or in answer to a spell or ability that destroys or deals damage.
 *
 * Trading a creature for what the library has. The creature we give up is always the least one we have, never a land or a commander, nor
 *     Darksteel Angel with 10 life or less,
 *     and only when the cards we may find are on average worth clearly more (about a 4/4 more than a 1/1 token):
 * Polymorph, Proteus Staff: a creature of ours, never one of an opponent, because its controller gets the new one.
 * Jace, Multiverse Architect, Identity Echo: also a Jace Token with less than 3 loyalty, or another planeswalker with 1 loyalty that we have used.
 * Mass Polymorph: after combat, with at least two creatures, when what we may expect is worth much more than all of them.
 * Synthetic Destiny: the same, in the second main phase of the turn before ours, so that the new creatures can attack at once. Also
 *     in answer to a board wipe.
 *
 * Planeswalkers use their best ability in our first main phase, and in the end step of other turns when they may:
 * Jace, Multiverse Architect: trade a creature (-3) when he keeps loyalty, and with his last loyalty only when we have no strong creature.
 *     Otherwise draw, also with a full hand, as long as 10 cards are left in the library.
 * Jace Token: draw a card with 3 loyalty or more. With Way of the Deathbringer it turns a small token into a Beast, unless something of ours
 *     trades creatures. Otherwise it gains loyalty with Way of the Pyromancer, or surveils.
 * Ajani Steadfast: not before combat without a creature or another planeswalker. The emblem; counters with at least four other creatures and planeswalkers; otherwise he helps our hardest hitter.
 * Ajani Unrelenting: 4 damage when that kills at least two creatures of the opponents worth twice what we lose, or saves us. A new
 *     hand only instead of at most three cards, and when it is at least three cards larger. Otherwise haste.
 * Chandra, Torch of Defiance: the emblem; 4 damage when that kills a creature that matters (as the table behavior save-removal); mana when it
 *     lets us cast a permanent; otherwise the top card.
 * Elspeth, Sun's Champion: destroy the big creatures as Ajani Unrelenting does; the emblem with at least four creatures; otherwise Soldiers.
 * Garruk, Veiled Butcher: sacrifice when we have nothing or something small to give and at least two opponents have a creature; discard when
 *     he keeps loyalty and two opponents have two cards; otherwise weaken their hardest hitter.
 * Kasmina, Enigmatic Mentor: a Wizard, as long as she can and 10 cards are left in the library.
 * Teferi, Temporal Archmage: untap lands and mana rocks when that lets us do something more, otherwise a card after combat.
 * The Eternal Wanderer: each opponent keeps the worst creature and we keep the best one (Darksteel Angel with 10 life or less), when that is worth it as with Ajani Unrelenting.
 *     Otherwise exile a big token, which does not come back, or make a Samurai.
 * Vraska, Betrayal's Sting: poison; a Treasure of a creature that matters; otherwise draw, with more than 5 life.
 *
 * Martial Coup, White Sun's Twilight: for 5 or more as the table behavior board-wipes. For 3 or 4 when we have a card that trades
 *     creatures and too few of them.
 * Secure the Wastes, Grand Crescendo: at the end of the turn before ours for 4 or more, or 2 when we want creatures to trade. Grand
 *     Crescendo also in answer to a board wipe when we have a strong creature.
 * United Front: before combat, when we then have at least five creatures, or for 2 when we want creatures to trade; not while we can cast a permanent for 4 or more.
 * Shark Typhoon: before other spells. Cycle it only for 3 or more at the end of the turn before ours, when we can't make 6 mana.
 * Return to the Light Realms: for permanents worth two strong creatures.
 * Martial Coup, White Sun's Twilight and Avatar's Wrath go before other spells when they are worth it as a board wipe.
 * Creatures that do something when a land enters: with the mana for one of them, the land waits until it is cast.
 * Mob Verdict: before combat. Prisoner's Dilemma: before combat when 4 damage knocks a player out, otherwise after it. Both also with flashback.
 * Sevinne's Reclamation: before combat, for the best creature or other permanent it can return; no lands or mana rocks once we have eight mana sources.
 * Vow of Duty, Vow of Lightning: on a creature that can attack us, the hardest hitter.
 * Dack Fayden, Helping Hand: not with one opponent left: his creature would attack us.
 * Jace's Machinations: at the end of the turn before ours: our Jaces then act in that turn and again in ours.
 * Ripples of Potential: in our own end step with at least two planeswalkers, which are then safe until our next turn.
 *
 * Agrus Kos, Spirit of Justice: exile the best suspected creature of an opponent. Without one, suspect the best that they have.
 * Alexios, Deimos of Kosmos: he goes to the next player in the next upkeep, so equipment goes on someone else.
 * Blackblade Reforged: not for {7} while a legendary creature of ours can carry it for {3}.
 * Coral Sword: after blocks when we attack, on the best attacker that first strike saves, or else on one that is not blocked. Not before
 *     combat, and not while Alexios is our only creature.
 * Crackling Doom: when an opponent loses a creature that matters (as the table behavior save-removal), or is knocked out. It goes
 *     before our creatures, so that nothing takes its three colors and their best blocker is gone.
 * Demolition Field: before combat for a basic land with a color that no source of ours makes and a card in our hand needs.
 *     Otherwise Forge decides.
 * Fancy Footwork: after blocks, on our best creature that would otherwise die and that +2/+2 saves.
 * Immortal Obligation: for the best strong creature that opponents have in a graveyard, unless something happens when it enters that
 *     can hurt us: its owner aims that.
 * Joshua, Phoenix's Dominant: discard as with Celes, at most two cards.
 * Katara, Waterbending Master: without experience counters her attack only costs a card, so then we don't.
 * Reliquary Tower: it is the land to play when we would otherwise have to discard this turn.
 * Scavenger Grounds: when an opponent has two strong creatures in the graveyard, and we have six lands.
 * Throne of the High City: after combat, with seven lands, a creature to defend the monarchy, and nothing in hand that this mana could cast.
 * Vile Entomber: the best creature.
 *
 * Avatar's Wrath: before combat, sparing our best creature, when the others are a good trade (as the table behavior board-wipes) or when it saves us.
 *     It only sends creatures away for {2}.
 * Bribery: the best creature; The Warring Triad only with eight cards in our graveyard.
 * Flawless Maneuver: when a creature of ours from the third-best kind up (a 3/3 with an ability) would otherwise die, or three others: in combat
 *     after blocks, or in answer to a spell or ability that destroys or deals damage.
 * Fury: its damage kills the best creatures of the opponents that it can. Never on Brash Taunter or Boros Reckoner of an opponent, who
 *     deal it back.
 * Hoofprints of the Stag: make the 4/4 after combat, with the mana that nothing else needed.
 * Rite of the Raging Storm: when someone else has it, every opponent has 5 more damage for us next turn. A wipe doesn't change that.
 * Rogue's Passage, Access Tunnel, Whispersilk Cloak: before other spells, on the creature that knocks a player out when nobody can block
 *     it. The Cloak then needs mana to equip as well. Otherwise Forge decides.
 * Taunt from the Rampart: before combat, when the opponents have at least two creatures. With one opponent left only when our attack then
 *     knocks them out.
 * Tokens that enter attacking, such as with Captain's Claws: at a player whom that knocks out, otherwise where the creature that makes them attacks.
 * Water Whip: in our main phase, on the two best creatures of the opponents, never on ours.
 */

/** The rules above; off unless asked for. One object serves one player in one game. */
public final class CardBehavior {
    private static final String LIVING_DEATH = "Living Death";
    private static final String SHINY_IMPETUS = "Shiny Impetus";
    private static final String SUMMONS = "Summons of Saruman";
    private static final String EXTRACT = "Extract from Darkness";
    private static final String KNOLLSPINE = "Knollspine Dragon";
    private static final Comparator<Card> BEST = Comparator.comparingInt(CardBehavior::valueOnArrival).thenComparingInt(c -> -c.getId());
    /** About what Forge gives a 4/4 flyer. */
    private static final int GOOD_CREATURE = 320;

    /** From what Forge gives a 5/5 for five mana: what is worth bringing back. */
    private static final int STRONG_CREATURE = 250;
    private static final int ARRIVAL_BONUS = 50;
    private static final int LIFE_TO_KEEP = 10;
    /** He costs 3. */
    private static final int LIFE_FOR_PRIEST = 8;
    private static final int SMALLEST_ARMY = 3;
    private static final int LIBRARY_TO_KEEP = 15;
    private static final String ANGER = "Anger";
    private static final String COIN = "Coin of Fate";
    private static final String ALEXIOS = "Alexios, Deimos of Kosmos";
    private static final String KATARA = "Katara, Waterbending Master";
    private static final String JOSHUA = "Joshua, Phoenix's Dominant";
    private static final String DEMOLITION = "Demolition Field";
    private static final int LANDS_FOR_THRONE = 7;
    private static final int LEGENDARY_EQUIP = 3;
    private static final String DOOM = "Crackling Doom";
    private static final String CORAL_SWORD = "Coral Sword";
    private static final int DOOM_DAMAGE = 2;
    private static final int FOOTWORK_TOUGHNESS = 2;
    /** What can hurt us when an opponent's creature enters. */
    private static final Set<ApiType> HURTS = Set.of(ApiType.DealDamage, ApiType.DamageAll, ApiType.Destroy, ApiType.DestroyAll, ApiType.Sacrifice,
            ApiType.SacrificeAll, ApiType.LoseLife, ApiType.GainControl, ApiType.ChangeZone, ApiType.Discard);
    private static final String ARCHFIEND = "Archfiend of Despair";
    private static final String KOH = "Koh, the Face Stealer";
    private static final String STAGE = "Light Up the Stage";
    private static final String RISE = "The Rise of Sozin";
    private static final String TRIAD = "The Warring Triad";
    /** From what Forge gives a 3/3 with an ability. */
    private static final int DECENT_CREATURE = 200;
    private static final int THRESHOLD = 7;
    private static final int TRIADS_GRAVEYARD = 8;
    private static final int ENOUGH_MANA_SOURCES = 8;
    private static final int ENOUGH_LANDS = 6;
    private static final int SOON = 2;

    private static final String SCARLETT = "Headliner Scarlett";
    private static final String VOYAGE = "Haunting Voyage";
    static final Set<ApiType> WIPES = Set.of(ApiType.DestroyAll, ApiType.DamageAll, ApiType.SacrificeAll);
    private static final String ENDURANCE = "Endurance";
    private static final int POWER_TO_DRAW = 4;
    private static final int HAND_TO_DRAW = 4;
    private static final int WILDSPEAKER_BONUS = 3;
    private static final int WORTH_EVOKING = 5;
    private static final String BRIBERY = "Bribery";
    private static final String CLOAK = "Whispersilk Cloak";
    private static final String BARRENS = "Ash Barrens";
    private static final String KAZUUL = "Kazuul, Tyrant of the Cliffs";
    private static final int OGRE_COSTS = 3;
    private static final int CLOAK_EQUIP = 2;
    private static final Set<String> UNBLOCKABLE_LANDS = Set.of("Rogue's Passage", "Access Tunnel");
    private static final Set<String> DEALS_IT_BACK = Set.of("Brash Taunter", "Boros Reckoner");
    private static final int FURY_DAMAGE = 4;
    private static final int RAGER_DAMAGE = 5;
    private static final String JEGANTHA = "Jegantha, the Wellspring";
    private static final String WRATH = "Avatar's Wrath";
    private static final Set<String> WIPES_OF_ITS_OWN = Set.of(WRATH, "Martial Coup", "White Sun's Twilight");
    private static final int DILEMMA_DAMAGE = 4;
    private static final int SEVERAL = 3;

    private static final int LIBRARY_FOR_DRUID = 30;
    private static final int WORTH_DRAINING = 5;
    private static final int RITUAL_GAIN = 3;
    private static final int LIFE_FOR_BELEDROS = 25;
    private static final int BELEDROS_COSTS = 10;
    private static final int LANDS_FOR_BELEDROS = 5;
    private static final int POWER_FOR_KYOSHI = 3;
    private static final int SMALL_POWER = 2;
    private static final int POWER_FOR_HASTE = 3;
    /** What a life less counts for when choosing X for Toxic Deluge. */
    private static final int LIFE_VALUE = 15;
    private static final int LIFE_AT_START = 40;
    private static final int BIG_POWER = 5;
    private static final int EXPENSIVE = 5;
    private static final int EARLY_MANA = 4;
    private static final int MANY_STRONG = 3;
    private static final int GRISHNAKHS_ARMY = 2;
    private static final String JOINS_UP = "Rakdos Joins Up";
    private static final String CHAINER = "Chainer, Nightmare Adept";
    private static final String MONSTROSITY = "Monstrosity of the Lake";
    private static final int MONSTROSITY_ABILITY = 5;
    private static final String DECREE = "Decree of Pain";
    private static final String WIGHT = "Wight of the Reliquary";

    static final String THANOS = "Thanos, the Mad Titan";
    static final String AUSTERE = "Austere Command";
    private static final int SAVES_US = 100000;
    private static final int DEMONSTRATION = 4;
    private static final int MANY_PERMANENTS = 4;
    private static final int HEROES_TO_REVIVE = 3;
    private static final double NEED_OF_COMMANDER = 3;
    private static final double NEED_IN_LIBRARY = 0.05;

    private int failures;

    /** How often this crashed and Forge decided instead. */
    public int getFailures() {
        return failures;
    }

    // What the hooks ask: first the deck, then the card.

    static Advice judge(final Player ai, final SpellAbility sa) {
        final Advice deck = DeckBehavior.ask(ai, d -> d.judge(ai, sa), Advice.NONE);
        return deck != Advice.NONE ? deck : guarded(ai, () -> judgeCard(ai, sa), Advice.NONE);
    }

    static Advice aimTrigger(final Player ai, final SpellAbility sa) {
        final Advice deck = DeckBehavior.ask(ai, d -> d.aimTrigger(ai, sa), Advice.NONE);
        return deck != Advice.NONE ? deck : guarded(ai, () -> aimCard(ai, sa), Advice.NONE);
    }

    static GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        final GameEntity deck = DeckBehavior.ask(ai, d -> d.choose(ai, sa, options), null);
        if (deck != null) {
            return deck;
        }
        final GameEntity card = guarded(ai, () -> chooseCard(ai, sa, options), null);
        return card != null ? card : TableSpellBehavior.landToTake(ai, sa, options);
    }

    /** Picks what to sacrifice as a cost; null: no opinion. */
    static Card sacrifice(final Player ai, final SpellAbility sa) {
        final Card deck = DeckBehavior.ask(ai, d -> d.sacrifice(ai, sa), null);
        return deck != null ? deck : guarded(ai, () -> switch (sa.getHostCard().getName()) {
        case WIGHT -> forWight(ai, sa);
        case PlaneswalkerCards.JACE_TOKEN -> PlaneswalkerCards.toBeast(ai);
        default -> null;
        }, null);
    }

    /** For "sacrifice any number of permanents"; null: no opinion. */
    static CardCollection sacrificeAnyNumber(final Player ai, final SpellAbility sa, final CardCollectionView options, final int max) {
        return guarded(ai, () -> {
            if (!sa.getHostCard().getName().equals("Ribtruss Roaster") || !sa.isKeyword(Keyword.DEVOUR)) {
                return null;
            }
            final CardCollection small = CardLists.filter(options, CardBehavior::isSmallToken);
            return small.size() <= max ? small : new CardCollection(small.subList(0, max));
        }, null);
    }

    /** What to exile as a cost; null: no opinion. */
    static CardCollection exile(final Player ai, final SpellAbility sa, final int amount) {
        return guarded(ai, () -> {
            final List<Card> cards = sa.getHostCard().getName().equals(SUMMONS) && sa.isFlashback() ? toExile(ai, sa)
                    : sa.getHostCard().getName().equals(COIN) ? strongOnes(ai) : List.of();
            return cards.size() < amount || amount < 1 ? null : new CardCollection(cards.subList(0, amount));
        }, null);
    }

    /** For "discard any number of cards"; null: no opinion. */
    static CardCollection discardAnyNumber(final Player ai, final CardCollection options, final SpellAbility sa, final int max) {
        return guarded(ai, () -> {
            final String name = sa.getHostCard().getName();
            if (!name.equals("Celes, Rune Knight") && !name.equals(JOSHUA)) {
                return null;
            }
            final CardCollection wanted = discardToCeles(ai, options, sa);
            return wanted.size() <= max ? wanted : new CardCollection(wanted.subList(0, max));
        }, null);
    }

    /** Which land to play: what the deck wants, and then Reliquary Tower; null: no opinion. */
    static Card land(final Player ai, final CardCollectionView options) {
        final Card deck = DeckBehavior.ask(ai, d -> d.land(ai, options), null);
        return deck != null ? deck : guarded(ai, () -> {
            // the land itself leaves our hand
            final Card tower = ai.isUnlimitedHandSize() || ai.getCardsIn(ZoneType.Hand).size() - 1 <= ai.getMaxHandSize() ? null
                    : options.stream().filter(c -> c.getName().equals("Reliquary Tower")).findFirst().orElse(null);
            final List<Card> others = CardLists.filter(options, c -> !c.getName().equals(BARRENS));
            if (tower != null || others.isEmpty() || others.size() == options.size() || basicToFind(ai) == null) {
                return tower;
            }
            final String lacking = colorWeLack(ai, MagicColor.Constant.ONLY_COLORS, List.of());
            return others.stream().filter(c -> lacking != null && c.getManaAbilities().stream().anyMatch(m -> m.canProduce(MagicColor.toShortString(lacking))))
                    .findFirst().orElse(others.get(0));
        }, null);
    }

    /** The color that no source of ours makes and that we need most, if there is a basic land for it in our library; or null. */
    private static String basicToFind(final Player ai) {
        final List<String> missing = MagicColor.Constant.ONLY_COLORS.stream().filter(color -> {
            final String letter = MagicColor.toShortString(color);
            return !ai.getCardsIn(List.of(ZoneType.Battlefield, ZoneType.Hand)).anyMatch(c -> makes(c, letter))
                    && ai.getCardsIn(ZoneType.Library).anyMatch(c -> c.isBasicLand() && makes(c, letter));
        }).collect(Collectors.toList());
        return missing.isEmpty() ? null : colorWeLack(ai, missing, List.of());
    }

    /** What attacking this player costs for each creature, besides what Forge counts. */
    static int priceOfAttacking(final Player ai, final GameEntity defender) {
        final Player player = defender instanceof Player p ? p : defender instanceof Card c ? c.getController() : null;
        return player == null || player.equals(ai) ? 0 : guarded(ai, () -> player.isCardInPlay(KAZUUL) ? OGRE_COSTS : 0, 0);
    }

    /** We can't pay for all that it takes to knock this player out, and what we don't pay for gives them blockers. */
    static boolean stopsKnockout(final Player ai, final Player defender, final List<Card> attackers) {
        if (priceOfAttacking(ai, defender) == 0) {
            return false;
        }
        final List<Card> needed = DeckBehavior.hittersNeeded(ai, defender, attackers, null);
        return needed.isEmpty() || needed.stream().mapToInt(c -> TableAttackBehavior.attackTax(c, defender)).sum() > ComputerUtilMana.getAvailableManaEstimate(ai);
    }

    /** Which creature type to name; null: no opinion. */
    static String chooseType(final Player ai, final SpellAbility sa, final Collection<String> options) {
        return guarded(ai, () -> {
            if (!sa.getHostCard().getName().equals("Kindred Summons")) {
                return null;
            }
            final List<Card> library = CardLists.filter(ai.getCardsIn(ZoneType.Library), Card::isCreature);
            return options.stream().filter(t -> library.stream().anyMatch(c -> c.getType().hasSubtype(t))).max(Comparator.comparingInt(t ->
                    Math.min(CardLists.count(ai.getCreaturesInPlay(), c -> c.getType().hasCreatureType(t)), CardLists.count(library, c -> c.getType().hasCreatureType(t)))))
                    .orElse(null);
        }, null);
    }

    /** A land that returns a land to our hand: Forge wants a basic land in play for it, but any other land will do. */
    static boolean canReturnLand(final Player ai, final Card land) {
        return guarded(ai, () -> returnsLand(land) && ai.getLandsInPlay().anyMatch(l -> !l.equals(land)), false);
    }

    private static boolean returnsLand(final Card land) {
        return land.isLand() && land.getSVar("NeedsToPlay").startsWith("Land.Basic") && land.getTriggers().stream().anyMatch(t -> t.ensureAbility() != null
                && t.ensureAbility().getApi() == ApiType.ChangeZone && "Land.YouCtrl".equals(t.ensureAbility().getParam("ChangeType")));
    }

    /** After Forge has chosen who gets this equipment: false to leave it. Moves it from Alexios to a creature that stays. */
    static boolean carrierStays(final Player ai, final SpellAbility sa) {
        return guarded(ai, () -> {
            final Card target = sa.getApi() == ApiType.Attach && sa.getHostCard().isEquipment() ? sa.getTargetCard() : null;
            return target == null || !target.getName().equals(ALEXIOS) || DeckBehavior.playOn(sa, carrier(ai, sa)) == Advice.PLAY;
        }, true);
    }

    private static Card carrier(final Player ai, final SpellAbility sa) {
        final Card now = sa.getHostCard().getEquipping();
        return DeckBehavior.hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), c -> !c.getName().equals(ALEXIOS) && !c.equals(now) && sa.canTarget(c)));
    }

    /** Whether to play this land only when there is no spell left to cast; before combat it then waits for the second main phase. */
    static boolean comesAfterSpells(final Player ai, final Card land) {
        return guarded(ai, () -> returnsLand(land) || waitsForLandfall(ai), false);
    }

    /** We can cast a creature now that does something when a land enters. */
    private static boolean waitsForLandfall(final Player ai) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature() && c.getCMC() <= mana && c.getTriggers().stream().anyMatch(t -> t.getMode() == TriggerType.ChangesZone
                && "Battlefield".equals(t.getParam("Destination")) && t.getParamOrDefault("ValidCard", "").startsWith("Land"))
                && ComputerUtilMana.canPayManaCost(asOurs(ai, c), ai, 0, false));
    }

    private static SpellAbility asOurs(final Player ai, final Card c) {
        final SpellAbility sa = c.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    /** This source can't help to pay this cost, whatever Forge thinks. */
    static boolean cantPay(final Player ai, final Card source, final ManaCostBeingPaid cost) {
        return source.getName().equals(JEGANTHA) && guarded(ai, () -> cost.getGenericManaAmount() > 0 && !asksForAllColors(cost), false);
    }

    private static boolean asksForAllColors(final ManaCostBeingPaid cost) {
        int asked = 0;
        for (final ManaCostShard shard : cost.getDistinctShards()) {
            asked |= shard.getColorMask();
        }
        return (asked & MagicColor.ALL_COLORS) == MagicColor.ALL_COLORS;
    }

    /** A wipe with X or a creature it spares, which the rule board-wipes doesn't judge. */
    static boolean wipesNow(final Player ai, final SpellAbility sa) {
        return sa.isSpell() && WIPES_OF_ITS_OWN.contains(sa.getHostCard().getName()) && guarded(ai, () -> judgeCard(ai, sa) == Advice.PLAY
                && (sa.getHostCard().getName().equals(WRATH) || PlaneswalkerCards.isWipe(ai, sa)), false);
    }

    /** Which opponent to attack first; null: no opinion. */
    static Player defender(final Player ai) {
        final Player deck = DeckBehavior.ask(ai, d -> d.defender(ai), null);
        return deck != null ? deck : guarded(ai, () -> !hasArchfiend(ai) ? null : ai.getOpponents().stream().filter(o -> DeckBehavior.breaksThrough(ai, o))
                .max(Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null), null);
    }

    private static boolean hasArchfiend(final Player p) {
        return p.getCreaturesInPlay().anyMatch(c -> c.getName().equals(ARCHFIEND));
    }

    /** How much damage of ours it takes this turn to knock this player out. */
    static int lifeToTake(final Player ai, final Player defender) {
        return guarded(ai, () -> hasArchfiend(ai) && defender.canLoseLife() ? Math.max(1, (defender.getLife() - defender.getLifeLostThisTurn() + 1) / 2)
                : defender.getLife(), defender.getLife());
    }

    /** What this much damage costs us by the end of the turn. */
    static int lifeLostTo(final Player ai, final int damage) {
        return guarded(ai, () -> ai.getOpponents().anyMatch(CardBehavior::hasArchfiend) ? 2 * damage : damage, damage);
    }

    private static <T> T guarded(final Player ai, final Supplier<T> question, final T fallback) {
        final CardBehavior cards = ai.getLobbyPlayer() instanceof LobbyPlayerAi p ? p.getCardBehavior() : null;
        if (cards == null) {
            return fallback;
        }
        try {
            return question.get();
        } catch (final AITimeoutTracker.Expired e) {
            throw e;
        } catch (final RuntimeException e) {
            if (cards.failures++ == 0) {
                System.err.println("Card behavior of " + ai + " crashed");
                e.printStackTrace();
            }
            return fallback;
        }
    }

    /** Whether to cast this card when an effect lets us do so without paying. */
    static boolean allowsForFree(final Player ai, final Card c) {
        return guarded(ai, () -> isGoodForFree(ai, c), true);
    }

    /** What goes before our other spells. */
    static boolean comesFirst(final Player ai, final SpellAbility sa) {
        return sa.isSpell() && guarded(ai, () -> sa.getHostCard().getName().equals(DOOM) && judgeCard(ai, sa) == Advice.PLAY, false);
    }

    /** Makes a creature unblockable that then knocks a player out this turn. */
    static boolean knocksOut(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        return (name.equals(CLOAK) || UNBLOCKABLE_LANDS.contains(name) && sa.usesTargeting()) && guarded(ai, () -> finisher(ai, sa) != null, false);
    }

    /** Before combat: our creature with which we knock a player out when it can't be blocked, and not otherwise. */
    private static Card finisher(final Player ai, final SpellAbility sa) {
        if (!isMain(ai, PhaseType.MAIN1)) {
            return null;
        }
        final int left = ComputerUtilMana.getAvailableManaEstimate(ai) - DeckBehavior.cost(sa) - (sa.isSpell() ? CLOAK_EQUIP : UNBLOCKABLE_LANDS.contains(sa.getHostCard().getName()) ? 1 : 0);
        for (final Player o : ai.getOpponents()) {
            if (DeckBehavior.breaksThrough(ai, o)) {
                continue;
            }
            // who carries it now can be blocked again without it
            final List<Card> ours = CardLists.filter(ai.getCreaturesInPlay(), c -> !c.equals(sa.getHostCard().getEquipping()));
            final Card best = ours.stream().filter(c -> CombatUtil.canAttack(c, o) && (sa.isSpell() || sa.canTarget(c)))
                    .filter(c -> DeckBehavior.hittersNeeded(ai, o, ours, c).stream().mapToInt(a -> TableAttackBehavior.attackTax(a, o)).reduce(Integer::sum).orElse(Integer.MAX_VALUE) <= left)
                    .max(Comparator.<Card>comparingInt(DeckBehavior::damage).thenComparingInt(c -> -c.getId())).orElse(null);
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** What every opponent can hit us with next turn, whatever they have in play now. */
    static int damageComing(final Player ai) {
        return guarded(ai, () -> RAGER_DAMAGE * CardLists.count(ai.getOpponents().getCardsIn(ZoneType.Battlefield), c -> c.getName().equals("Rite of the Raging Storm")), 0);
    }

    /** What only gets the mana that nothing else has a use for. */
    static boolean comesLast(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        return sa.isSpell() && guarded(ai, () -> name.equals("Everflowing Chalice") && !isMain(ai, PhaseType.MAIN1)
                || name.equals("Borne Upon a Wind") && !TableSpellBehavior.findsLandsNow(ai, sa)
                || name.equals(STAGE) && !sa.isSpectacle(), false);
    }

    // The cards

    static Advice judgeCard(final Player ai, final SpellAbility sa) {
        if (sa.isForetelling() && sa.getHostCard().getName().equals(VOYAGE)) {
            return isMain(ai, PhaseType.MAIN2) ? Advice.PLAY : Advice.HOLD;
        }
        if (!sa.isSpell()) {
            return sa.isActivatedAbility() && !sa.isManaAbility() ? judgeAbility(ai, sa) : Advice.NONE;
        }
        if (sa.isEvoke() && !sa.getPayCosts().hasSpecificCostType(CostExile.class)
                && ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals("Ashling, the Limitless"))) {
            final Card evoked = sa.getHostCard();
            return DeckBehavior.cost(sa) < evoked.getCMC() && evoked.getCMC() >= WORTH_EVOKING && isMain(ai, PhaseType.MAIN1)
                    && arrives(evoked) ? Advice.PLAY : Advice.HOLD;
        }
        if (sa.getHostCard().isInZone(ZoneType.Graveyard) && sa.getHostCard().isCreature() && hasChainer(ai)) {
            return isMain(ai, PhaseType.MAIN1) ? Advice.PLAY : Advice.NONE;
        }
        return switch (sa.getHostCard().getName()) {
        case "Polymorph" -> isMain(ai, PhaseType.MAIN1) || isMain(ai, PhaseType.MAIN2) ? DeckBehavior.playOn(sa, PlaneswalkerCards.toTrade(ai, sa, false)) : Advice.HOLD;
        case PlaneswalkerCards.STAFF -> DeckBehavior.isOwnMain(ai) ? Advice.PLAY : Advice.HOLD;
        case "Mass Polymorph" -> isMain(ai, PhaseType.MAIN2) && PlaneswalkerCards.swapIsGood(ai) ? Advice.PLAY : Advice.HOLD;
        case "Synthetic Destiny" -> PlaneswalkerCards.judgeDestiny(ai);
        case "Martial Coup", "White Sun's Twilight" -> PlaneswalkerCards.judgeTokensAndWipe(ai, sa);
        case "Secure the Wastes" -> PlaneswalkerCards.judgeWastes(ai, sa);
        case "Grand Crescendo" -> PlaneswalkerCards.judgeCrescendo(ai, sa);
        case "United Front" -> PlaneswalkerCards.judgeFront(ai, sa);
        case "Shark Typhoon" -> isMain(ai, PhaseType.MAIN1) ? Advice.PLAY : Advice.NONE;
        case "Return to the Light Realms" -> PlaneswalkerCards.judgeLightRealms(ai);
        case "Ajani Steadfast" -> isMain(ai, PhaseType.MAIN1) && ai.getCreaturesInPlay().isEmpty() && ai.getPlaneswalkersInPlay().isEmpty() ? Advice.HOLD : Advice.NONE;
        case "Dack Fayden, Helping Hand" -> ai.getOpponents().size() < 2 ? Advice.HOLD : Advice.NONE;
        case "Jace's Machinations" -> isEndBeforeOurs(ai) ? Advice.PLAY : Advice.HOLD;
        case "Ripples of Potential" -> PlaneswalkerCards.judgeRipples(ai);
        case WRATH -> judgeWrath(ai, sa);
        case "Mob Verdict" -> DeckBehavior.isOwnMain(ai) ? Advice.PLAY : Advice.HOLD;
        case "Prisoner's Dilemma" -> isMain(ai, PhaseType.MAIN2) || isMain(ai, PhaseType.MAIN1) && ai.getOpponents().anyMatch(o -> o.canLoseLife()
                && !o.cantLoseForZeroOrLessLife() && o.getLife() <= DILEMMA_DAMAGE) ? Advice.PLAY : Advice.HOLD;
        case "Sevinne's Reclamation" -> DeckBehavior.isOwnMain(ai) ? DeckBehavior.playOn(sa, toReclaim(ai, sa)) : Advice.HOLD;
        case "Flawless Maneuver" -> {
            final List<Card> dying = dying(ai);
            yield dying.size() >= SEVERAL || dying.stream().anyMatch(c -> ComputerUtilCard.evaluateCreature(c) >= DECENT_CREATURE) ? Advice.PLAY : Advice.HOLD;
        }
        case CLOAK -> finisher(ai, sa) != null ? Advice.PLAY : Advice.NONE;
        case "Taunt from the Rampart" -> judgeTaunt(ai);
        case "Water Whip" -> judgeWhip(ai, sa);
        case CORAL_SWORD -> judgeCoralSword(ai);
        case DOOM -> DeckBehavior.isOwnMain(ai) && ai.getOpponents().stream().anyMatch(o -> doomHurts(ai, o)) ? Advice.PLAY : Advice.HOLD;
        case "Fancy Footwork" -> judgeFootwork(ai, sa);
        case "Immortal Obligation" -> DeckBehavior.isOwnMain(ai) ? DeckBehavior.playOn(sa, best(graveyards(ai), c -> sa.canTarget(c) && !hurtsWhenItEnters(c))) : Advice.HOLD;
        case "Arcane Denial" -> judgeDenial(ai, sa);
        case "Everflowing Chalice" -> judgeChalice(ai);
        case DECREE -> DeckBehavior.isOwnMain(ai) && Boolean.TRUE.equals(TableSpellBehavior.judgeWipe(ai, sa)) ? Advice.PLAY : Advice.HOLD;
        case "Rakdos Charm" -> judgeCharm(ai, sa);
        case STAGE -> !sa.isSpectacle() && isMain(ai, PhaseType.MAIN1) ? Advice.HOLD : Advice.NONE;
        case "Iroh's Demonstration" -> judgeDemonstration(ai, sa);
        case JOINS_UP -> DeckBehavior.isOwnMain(ai) && !strongOnes(ai).isEmpty() ? Advice.PLAY : Advice.HOLD;
        case "Borne Upon a Wind" -> isEndBeforeOurs(ai) || isMain(ai, PhaseType.MAIN2) || TableSpellBehavior.findsLandsNow(ai, sa) ? Advice.PLAY : Advice.HOLD;
        case "Strength of Will" -> DeckBehavior.playOn(sa, toSave(ai, sa));
        case "Grishnákh, Brash Instigator" -> !isMain(ai, PhaseType.MAIN1) ? Advice.NONE : grishnakhTakes(ai) ? Advice.PLAY : Advice.HOLD;
        case "Diluvian Primordial", "Sepulchral Primordial", "Thor, God of Thunder", "Carnage, Crimson Chaos" -> isMain(ai, PhaseType.MAIN2) ? Advice.PLAY : Advice.NONE;
        case "Cosmic Cube" -> ai.getCreaturesInPlay().isEmpty() && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature()
                && c.getCMC() <= ComputerUtilMana.getAvailableManaEstimate(ai)) ? Advice.HOLD : Advice.NONE;
        case AUSTERE -> judgeAustere(ai, sa, true);
        case "Hour of Revelation" -> judgeHour(ai);
        case "True Conviction" -> ai.getCreaturesInPlay().size() < 2 ? Advice.HOLD : isMain(ai, PhaseType.MAIN1) ? Advice.PLAY : Advice.NONE;
        case "Wondrous Revival" -> judgeRevival(ai, sa);
        case "Stargaze" -> judgeStargaze(ai, sa);
        case "Dream Harvest" -> isMain(ai, PhaseType.MAIN1) ? Advice.PLAY : Advice.NONE;
        case MONSTROSITY -> isMain(ai, PhaseType.MAIN1) && monstrosityHelps(ai) && ComputerUtilMana.getAvailableManaEstimate(ai) - DeckBehavior.cost(sa) >= MONSTROSITY_ABILITY
                ? Advice.PLAY : Advice.NONE;
        case CHAINER -> DeckBehavior.isOwnMain(ai) ? Advice.PLAY : Advice.HOLD;
        case VOYAGE -> judgeVoyage(ai);
        case "Jubilation" -> !isMain(ai, PhaseType.MAIN1) ? Advice.NONE
                : CardLists.count(ai.getCreaturesInPlay(), CombatUtil::canAttack) >= 2 ? Advice.PLAY : Advice.HOLD;
        case ENDURANCE, "Fury" -> !sa.isEvoke() || !sa.getPayCosts().hasSpecificCostType(CostExile.class) || isWorthACard(ai, sa)
                ? Advice.NONE : Advice.HOLD;
        case "Return of the Wildspeaker" -> judgeWildspeaker(ai, sa);
        case LIVING_DEATH -> DeckBehavior.isOwnMain(ai) && livingDeathIsGood(ai) ? Advice.PLAY : Advice.HOLD;
        case SHINY_IMPETUS -> ai.getOpponents().size() < 2 ? Advice.NONE : DeckBehavior.playOn(sa, bestToGoad(ai, sa, false));
        case "Reanimate" -> {
            final List<Card> able = CardLists.filter(graveyards(ai), c -> sa.canTarget(c) && c.isCreature() && ai.getLife() - c.getCMC() >= LIFE_TO_KEEP);
            final Card strong = best(able, c -> true);
            yield !DeckBehavior.isOwnMain(ai) ? Advice.HOLD : DeckBehavior.playOn(sa, strong != null || manaSources(ai) < ENOUGH_MANA_SOURCES ? strong
                    : able.stream().filter(c -> !isBetterDead(c) && ComputerUtilCard.evaluateCreature(c) >= DECENT_CREATURE).max(BEST).orElse(null));
        }
        case EXTRACT -> DeckBehavior.isOwnMain(ai) && best(graveyards(ai), c -> true) != null ? Advice.PLAY : Advice.HOLD;
        case "Too Greedily, Too Deep" -> judgeGreedily(ai, sa);
        case "Subjugate the Hobbits" -> DeckBehavior.isOwnMain(ai) && CardLists.getValidCards(DeckBehavior.opposingCreatures(ai),
                sa.getParam("AllValid"), ai, sa.getHostCard(), sa).size() >= 3 ? Advice.PLAY : Advice.HOLD;
        case KNOLLSPINE -> DeckBehavior.isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN2) ? Advice.PLAY : Advice.HOLD;
        case SUMMONS -> judgeSummons(ai, sa);
        case "Toxic Deluge" -> judgeDeluge(ai, sa);
        case "Planar Engineering" -> DeckBehavior.isOwnMain(ai) && CardLists.count(ai.getCardsIn(ZoneType.Library), Card::isBasicLand) >= 4
                ? Advice.PLAY : Advice.HOLD;
        case "Restorative Technique" -> judgeTechnique(ai, sa);
        case "Final Act" -> judgeFinalAct(ai, sa);
        case "Culling Ritual" -> isMain(ai, PhaseType.MAIN1) && ritualLead(ai) >= 3 ? Advice.PLAY : Advice.HOLD;
        case "Exsanguinate" -> judgeExsanguinate(ai, sa);
        case "Culling the Weak" -> isMain(ai, PhaseType.MAIN1) && ritualHelps(ai) ? Advice.PLAY : Advice.HOLD;
        case "Deadly Brew" -> DeckBehavior.isOwnMain(ai) && ai.getCreaturesInPlay().stream().mapToInt(ComputerUtilCard::evaluateCreature).min()
                .orElse(0) < DECENT_CREATURE / 2 + ARRIVAL_BONUS ? Advice.NONE : Advice.HOLD;
        case "The Legend of Kyoshi" -> ai.getCreaturesInPlay().anyMatch(c -> c.getNetPower() >= POWER_FOR_KYOSHI) ? Advice.NONE : Advice.HOLD;
        case "Insurrection" -> judgeInsurrection(ai);
        case RISE -> DeckBehavior.isOwnMain(ai) && (TableSpellBehavior.isGoodTrade(ai, lostToRise(ai))
                || TableSpellBehavior.savesUs(ai, lostToRise(ai))) ? Advice.PLAY : Advice.HOLD;
        case "Erebos's Intervention" -> judgeIntervention(ai, sa);
        case "Foggy Swamp Visions", "Waterbender's Restoration" -> Advice.HOLD;
        case SCARLETT -> isMain(ai, PhaseType.MAIN1) ? Advice.PLAY : Advice.NONE;
        case "Smellerbee, Rebel Fighter", "Urabrask the Hidden" -> !isMain(ai, PhaseType.MAIN1) || hastensAnother(ai, sa) ? Advice.NONE : Advice.HOLD;
        case "Expedite" -> judgeExpedite(ai, sa);
        case "The Last Agni Kai" -> judgeAgniKai(ai, sa);
        case "Stitch Together" -> DeckBehavior.isOwnMain(ai) && ai.getCardsIn(ZoneType.Graveyard).size() >= THRESHOLD
                ? DeckBehavior.playOn(sa, best(ai.getCardsIn(ZoneType.Graveyard), sa::canTarget)) : Advice.HOLD;
        default -> Advice.NONE;
        };
    }

    /** The most valuable permanent this can return. */
    private static Card toReclaim(final Player ai, final SpellAbility sa) {
        final boolean enough = manaSources(ai) >= ENOUGH_MANA_SOURCES;
        return ai.getCardsIn(ZoneType.Graveyard).stream().filter(c -> sa.canTarget(c) && !isBetterDead(c) && !c.isAura() && !(enough && (c.isLand() || TableSpellBehavior.isManaRock(c))))
                .max(Comparator.<Card>comparingInt(c -> c.isCreature() ? valueOnArrival(c) : TableSpellBehavior.strength(c)).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    /** Encore: every token attacks another opponent this turn, which may cost mana. */
    private static Advice judgeEncore(final Player ai, final SpellAbility sa) {
        final int taxes = ai.getOpponents().stream().mapToInt(o -> TableAttackBehavior.attackTax(sa.getHostCard(), o)).sum();
        return isMain(ai, PhaseType.MAIN1) && ComputerUtilMana.getAvailableManaEstimate(ai) - DeckBehavior.cost(sa) >= taxes ? Advice.PLAY : Advice.HOLD;
    }

    private static Advice judgeWrath(final Player ai, final SpellAbility sa) {
        final Card spared = ComputerUtilCard.getBestCreatureAI(CardLists.filter(ai.getCreaturesInPlay(), sa::canTarget));
        final List<Card> lost = CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && !c.equals(spared));
        if (!isMain(ai, PhaseType.MAIN1) || !TableSpellBehavior.isGoodTrade(ai, lost) && !TableSpellBehavior.savesUs(ai, lost)) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        if (spared != null) {
            sa.getTargets().add(spared);
        }
        return Advice.PLAY;
    }

    private static Advice judgeTaunt(final Player ai) {
        final List<Card> theirs = DeckBehavior.opposingCreatures(ai);
        if (!isMain(ai, PhaseType.MAIN1) || theirs.isEmpty()) {
            return Advice.HOLD;
        }
        if (ai.getOpponents().size() > 1) {
            return theirs.size() >= 2 ? Advice.PLAY : Advice.HOLD;
        }
        final Player last = ai.getOpponents().getFirst();
        final int damage = ai.getCreaturesInPlay().stream().filter(c -> CombatUtil.canAttack(c, last)).mapToInt(DeckBehavior::damage).sum();
        return damage >= lifeToTake(ai, last) && !DeckBehavior.breaksThrough(ai, last) ? Advice.PLAY : Advice.HOLD;
    }

    private static Advice judgeWhip(final Player ai, final SpellAbility sa) {
        final List<Card> best = DeckBehavior.opposingCreatures(ai).stream().filter(c -> sa.canTarget(c))
                .sorted(Comparator.<Card>comparingInt(c -> -ComputerUtilCard.evaluateCreature(c)).thenComparingInt(Card::getId)).limit(2).collect(Collectors.toList());
        if (!DeckBehavior.isOwnMain(ai) || best.isEmpty()) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        best.forEach(sa.getTargets()::add);
        return Advice.PLAY;
    }

    /** Divides the damage of Fury so that it kills what is worth most together. */
    private static Advice aimFury(final Player ai, final SpellAbility sa) {
        final List<List<Card>> best = new ArrayList<>();
        for (int i = 0; i <= FURY_DAMAGE; i++) {
            best.add(new ArrayList<>());
        }
        for (final Card c : ai.getOpponents().getCardsIn(ZoneType.Battlefield)) {
            final int needed = furyNeeds(sa, c);
            for (int i = FURY_DAMAGE; i >= needed; i--) {
                final List<Card> with = new ArrayList<>(best.get(i - needed));
                with.add(c);
                if (value(with) > value(best.get(i))) {
                    best.set(i, with);
                }
            }
        }
        final List<Card> targets = best.get(FURY_DAMAGE);
        sa.resetTargets();
        int left = FURY_DAMAGE - targets.stream().mapToInt(c -> furyNeeds(sa, c)).sum();
        for (final Card c : targets) {
            sa.getTargets().add(c);
            sa.addDividedAllocation(c, furyNeeds(sa, c) + left);
            left = 0;
        }
        return Advice.PLAY; // also without targets: it has to do nothing then
    }

    private static int furyNeeds(final SpellAbility sa, final Card c) {
        if (!c.isCreature() && !c.isPlaneswalker() || !sa.canTarget(c) || DEALS_IT_BACK.contains(c.getName()) || c.hasKeyword(Keyword.INDESTRUCTIBLE)) {
            return Integer.MAX_VALUE;
        }
        final int needed = Math.max(1, c.isCreature() ? ComputerUtilCombat.getDamageToKill(c, false) : c.getCurrentLoyalty());
        return needed <= FURY_DAMAGE && ComputerUtilCombat.predictDamageTo(c, needed, sa.getHostCard(), false) < needed ? Integer.MAX_VALUE : needed;
    }

    private static Advice judgeCoralSword(final Player ai) {
        if (!ai.getCreaturesInPlay().isEmpty() && ai.getCreaturesInPlay().allMatch(c -> c.getName().equals(ALEXIOS))) {
            return Advice.HOLD;
        }
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (!ph.isPlayerTurn(ai) || ph.getPhase().isAfter(PhaseType.COMBAT_DECLARE_BLOCKERS)) {
            return Advice.NONE;
        }
        return swordBearer(ai) != null ? Advice.PLAY : Advice.HOLD;
    }

    /** After blocks; null when nobody of ours attacks with a use for the sword. */
    private static Card swordBearer(final Player ai) {
        final Combat combat = ai.getGame().getCombat();
        if (combat == null || !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS, ai)) {
            return null;
        }
        final List<Card> able = CardLists.filter(combat.getAttackers(), c -> c.getController().equals(ai) && !c.getName().equals(ALEXIOS));
        final List<Card> saved = CardLists.filter(able, c -> combat.isBlocked(c) && ComputerUtilCombat.attackerWouldBeDestroyed(ai, c, combat)
                && combat.getBlockers(c).stream().allMatch(b -> !b.hasFirstStrike() && !b.hasDoubleStrike())
                && combat.getBlockers(c).stream().mapToInt(Card::getLethalDamage).sum() <= c.getNetCombatDamage() + 1);
        return DeckBehavior.hardestHitter(saved.isEmpty() ? CardLists.filter(able, c -> !combat.isBlocked(c)) : saved);
    }

    /** Each opponent sacrifices a creature with the greatest power; between equals they keep the best one. */
    private static boolean doomHurts(final Player ai, final Player opponent) {
        final int most = opponent.getCreaturesInPlay().stream().mapToInt(Card::getNetPower).max().orElse(0);
        final Card lost = opponent.getCreaturesInPlay().stream().filter(c -> c.getNetPower() == most).min(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature)
                .thenComparingInt(Card::getId)).orElse(null);
        return lost != null && TableSpellBehavior.matters(ai, lost) || opponent.canLoseLife() && !opponent.cantLoseForZeroOrLessLife() && opponent.getLife() <= DOOM_DAMAGE;
    }

    private static boolean hurtsWhenItEnters(final Card c) {
        return c.getTriggers().stream().anyMatch(t -> t.getMode() == TriggerType.ChangesZone && "Battlefield".equals(t.getParam("Destination"))
                && t.getParamOrDefault("ValidCard", "").startsWith("Card.Self") && t.ensureAbility() != null && HURTS.contains(t.ensureAbility().getApi()));
    }

    /** A basic land in our library makes a color that a card in our hand asks for, that we have the mana for, and that nothing of ours makes. */
    private static boolean lacksColor(final Player ai) {
        final List<Card> basics = CardLists.filter(ai.getCardsIn(ZoneType.Library), Card::isBasicLand);
        for (final byte color : MagicColor.WUBRG) {
            final String letter = MagicColor.toShortString(color);
            if (basics.stream().anyMatch(b -> makes(b, letter)) && !ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getManaAbilities().stream().anyMatch(m -> m.canProduce(letter)))
                    && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> !c.isLand() && asksFor(c, color) > 0 && c.getCMC() <= manaSources(ai) + 1)) {
                return true;
            }
        }
        return false;
    }

    private static Advice judgeDemolition(final Player ai, final SpellAbility sa) {
        if (!isMain(ai, PhaseType.MAIN1) || !lacksColor(ai)) {
            return Advice.NONE;
        }
        final Card target = ai.getOpponents().getCardsIn(ZoneType.Battlefield).stream().filter(sa::canTarget)
                .max(Comparator.<Card>comparingInt(c -> ComputerUtil.evaluateBoardPosition(ai, c.getController())).thenComparingInt(c -> -c.getId())).orElse(null);
        return target == null ? Advice.NONE : DeckBehavior.playOn(sa, target);
    }

    private static Advice judgeThrone(final Player ai) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return isMain(ai, PhaseType.MAIN2) && !ai.isMonarch() && ai.getLandsInPlay().size() >= LANDS_FOR_THRONE && !ai.getCreaturesInPlay().isEmpty()
                && !ai.getCardsIn(ZoneType.Hand).anyMatch(c -> !c.isLand() && c.getCMC() <= mana) ? Advice.PLAY : Advice.HOLD;
    }

    private static Advice judgeDenial(final Player ai, final SpellAbility sa) {
        if (ai.getGame().getStack().isEmpty()) {
            return Advice.HOLD;
        }
        final SpellAbility top = ai.getGame().getStack().peekAbility();
        if (top == null || !top.isSpell() || !top.getActivatingPlayer().isOpponentOf(ai) || !isWorthCountering(ai, top)) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        if (!sa.canTargetSpellAbility(top)) {
            return Advice.HOLD;
        }
        sa.getTargets().add(top);
        return Advice.PLAY;
    }

    private static boolean isWorthCountering(final Player ai, final SpellAbility spell) {
        final Card card = spell.getHostCard();
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (spell.isEvoke()) {
            return false;
        }
        if (card.isCommander() || card.getCMC() >= EXPENSIVE || ph.isPlayerTurn(ai) && ph.inCombat()) {
            return true;
        }
        for (SpellAbility s = spell; s != null; s = s.getSubAbility()) {
            if ((WIPES.contains(s.getApi()) || s.getApi() == ApiType.ChangeZoneAll) || s.usesTargeting() && isAimedAtOurBigOnes(ai, s)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAimedAtOurBigOnes(final Player ai, final SpellAbility s) {
        final List<Card> big = CardLists.filter(ai.getCreaturesInPlay(), c -> c.getNetCombatDamage() >= BIG_POWER);
        return s.getTargets().getTargetCards().stream().anyMatch(big::contains);
    }

    private static Advice judgeChalice(final Player ai) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return mana >= 2 && (isMain(ai, PhaseType.MAIN1) && mana <= EARLY_MANA || isMain(ai, PhaseType.MAIN2)) ? Advice.PLAY : Advice.HOLD;
    }

    private static Advice judgeCharm(final Player ai, final SpellAbility sa) {
        if (!ai.getGame().getStack().isEmpty()) {
            return Advice.HOLD;
        }
        final boolean kills = ai.getOpponents().anyMatch(o -> o.canLoseLife() && o.getCreaturesInPlay().size() >= o.getLife())
                && ai.getCreaturesInPlay().size() < ai.getLife();
        for (final AbilitySub mode : CharmEffect.makePossibleOptions(sa)) {
            mode.setActivatingPlayer(ai);
            GameEntity target = null;
            if (mode.getApi() == ApiType.Destroy && DeckBehavior.isOwnMain(ai)) {
                target = ai.getOpponents().getCardsIn(ZoneType.Battlefield).stream().filter(c -> c.isArtifact() && mode.canTarget(c) && TableSpellBehavior.matters(ai, c))
                        .max(Comparator.<Card>comparingInt(TableSpellBehavior::strength).thenComparingInt(c -> -c.getId())).orElse(null);
            } else if (mode.getApi() == ApiType.ChangeZoneAll && isEndBeforeOurs(ai)) {
                target = ai.getOpponents().stream().filter(o -> mode.canTarget(o)
                        && CardLists.count(o.getCardsIn(ZoneType.Graveyard), CardBehavior::isStrong) >= MANY_STRONG).findFirst().orElse(null);
            }
            if (kills ? mode.getApi() != ApiType.RepeatEach : target == null) {
                continue;
            }
            if (!kills) {
                mode.resetTargets();
                mode.getTargets().add(target);
            }
            sa.setSubAbility(null);
            final List<AbilitySub> chosen = new ArrayList<>(List.of(mode));
            sa.setChosenList(chosen);
            CharmEffect.chainAbilities(sa, chosen);
            return Advice.PLAY;
        }
        return Advice.HOLD;
    }

    /** There is a creature that his trigger can take and that then hits. */
    private static boolean monstrosityHelps(final Player ai) {
        return DeckBehavior.opposingCreatures(ai).stream().anyMatch(Card::isUntapped) && ai.getCreaturesInPlay().anyMatch(CombatUtil::canAttack);
    }

    private static boolean grishnakhTakes(final Player ai) {
        final int army = ai.getCreaturesInPlay().stream().filter(c -> c.getType().hasSubtype("Army")).mapToInt(Card::getNetPower).max().orElse(0) + GRISHNAKHS_ARMY;
        return DeckBehavior.opposingCreatures(ai).stream().anyMatch(c -> !c.getType().isLegendary() && c.getNetPower() >= SMALL_POWER && c.getNetPower() <= army);
    }

    private static boolean hasChainer(final Player ai) {
        return ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals(CHAINER));
    }

    private static Advice judgeChainer(final Player ai) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return isMain(ai, PhaseType.MAIN1) && !ai.getCardsIn(ZoneType.Hand).isEmpty()
                && strongOnes(ai).stream().anyMatch(c -> c.getCMC() <= mana) ? Advice.PLAY : Advice.HOLD;
    }

    /** All creatures get -2/-2. */
    private static Advice cycleDecree(final Player ai) {
        final List<Card> lost = CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && (c.getNetToughness() <= SMALL_POWER
                || !c.hasKeyword(Keyword.INDESTRUCTIBLE) && ComputerUtilCombat.getDamageToKill(c, false) <= SMALL_POWER));
        final List<Card> theirs = CardLists.filter(lost, c -> c.getController().isOpponentOf(ai));
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ai.getGame().getStack().isEmpty() && !(ph.isPlayerTurn(ai) && ph.inCombat()) && (theirs.size() >= 2 && DeckBehavior.worth(theirs) >= 2 * (DeckBehavior.worth(lost) - DeckBehavior.worth(theirs))
                || TableSpellBehavior.savesUs(ai, lost)) ? Advice.PLAY : Advice.HOLD;
    }

    static Advice judgeInsurrection(final Player ai) {
        final List<Card> theirs = DeckBehavior.opposingCreatures(ai);
        final int power = theirs.stream().mapToInt(Card::getNetCombatDamage).sum() + ai.getCreaturesInPlay().stream().mapToInt(Card::getNetCombatDamage).sum();
        return isMain(ai, PhaseType.MAIN1) && theirs.size() >= 2 && ai.getOpponents().stream().anyMatch(o -> o.getLife() <= power) ? Advice.PLAY : Advice.HOLD;
    }

    static List<Card> lostToRise(final Player ai) {
        return CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && !c.hasKeyword(Keyword.INDESTRUCTIBLE));
    }

    private static Advice judgeIntervention(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai) && (ai.getGame().getCombat() == null || !ai.getGame().getStack().isEmpty())) {
            return Advice.HOLD;
        }
        final int most = ComputerUtilMana.determineLeftoverMana(sa, ai, false);
        for (final AbilitySub mode : CharmEffect.makePossibleOptions(sa)) {
            if (mode.getApi() != ApiType.Pump) {
                continue;
            }
            mode.setActivatingPlayer(ai);
            final Card target = DeckBehavior.opposingCreatures(ai).stream().filter(c -> mode.canTarget(c) && c.getNetToughness() <= most && TableSpellBehavior.matters(ai, c))
                    .max(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId())).orElse(null);
            if (target == null) {
                return Advice.HOLD;
            }
            sa.setXManaCostPaid(Math.max(1, target.getNetToughness()));
            mode.resetTargets();
            mode.getTargets().add(target);
            sa.setSubAbility(null);
            final List<AbilitySub> chosen = new ArrayList<>(List.of(mode));
            sa.setChosenList(chosen);
            CharmEffect.chainAbilities(sa, chosen);
            return Advice.PLAY;
        }
        return Advice.HOLD;
    }

    private static Advice judgeDemonstration(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai)) {
            return Advice.HOLD;
        }
        final Map<ApiType, AbilitySub> modes = new LinkedHashMap<>();
        CharmEffect.makePossibleOptions(sa).forEach(m -> modes.put(m.getApi(), m));
        final AbilitySub one = modes.get(ApiType.DealDamage);
        final AbilitySub all = modes.get(ApiType.DamageAll);
        if (one != null) {
            one.setActivatingPlayer(ai);
            final Card target = DeckBehavior.opposingCreatures(ai).stream().filter(c -> one.canTarget(c) && !c.hasKeyword(Keyword.INDESTRUCTIBLE)
                    && TableSpellBehavior.matters(ai, c) && ComputerUtilCombat.predictDamageTo(c, DEMONSTRATION, sa.getHostCard(), false) >= ComputerUtilCombat.getDamageToKill(c, false))
                    .max(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId())).orElse(null);
            if (target != null) {
                one.resetTargets();
                one.getTargets().add(target);
                return chooseMode(sa, one);
            }
        }
        if (all == null) {
            return Advice.HOLD;
        }
        all.setActivatingPlayer(ai);
        return TableSpellBehavior.lostTo(ai, all).size() >= 2 ? chooseMode(sa, all) : Advice.HOLD;
    }

    private static Advice chooseMode(final SpellAbility sa, final AbilitySub mode) {
        sa.setSubAbility(null);
        final List<AbilitySub> chosen = new ArrayList<>(List.of(mode));
        sa.setChosenList(chosen);
        CharmEffect.chainAbilities(sa, chosen);
        return Advice.PLAY;
    }

    private static boolean hastensAnother(final Player ai, final SpellAbility sa) {
        final int left = ComputerUtilMana.getAvailableManaEstimate(ai) - DeckBehavior.cost(sa);
        return ai.getCreaturesInPlay().anyMatch(c -> c.isSick() && !c.hasKeyword(Keyword.HASTE))
                || ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature() && !c.equals(sa.getHostCard()) && c.getCMC() <= left);
    }

    private static Advice judgeExpedite(final Player ai, final SpellAbility sa) {
        final List<Card> ours = CardLists.filter(ai.getCreaturesInPlay(), sa::canTarget);
        if (isMain(ai, PhaseType.MAIN1)) {
            return DeckBehavior.playOn(sa, DeckBehavior.hardestHitter(CardLists.filter(ours, c -> c.isSick() && !c.isTapped() && c.getNetPower() >= POWER_FOR_HASTE)));
        }
        return isMain(ai, PhaseType.MAIN2) ? DeckBehavior.playOn(sa, DeckBehavior.hardestHitter(ours)) : Advice.HOLD;
    }

    private static Advice judgeAgniKai(final Player ai, final SpellAbility sa) {
        final SpellAbility fight = sa.getSubAbility();
        if (!DeckBehavior.isOwnMain(ai) || fight == null) {
            return Advice.HOLD;
        }
        Card fighter = null;
        Card victim = null;
        for (final Card theirs : DeckBehavior.opposingCreatures(ai)) {
            if (!fight.canTarget(theirs) || !TableSpellBehavior.matters(ai, theirs)
                    || victim != null && ComputerUtilCard.evaluateCreature(theirs) <= ComputerUtilCard.evaluateCreature(victim)) {
                continue;
            }
            // the one that has most power to spare: that is mana
            final Card ours = ai.getCreaturesInPlay().stream().filter(c -> sa.canTarget(c) && kills(c, theirs) && !kills(theirs, c))
                    .max(Comparator.<Card>comparingInt(Card::getNetPower).thenComparingInt(c -> -c.getId())).orElse(null);
            if (ours != null) {
                fighter = ours;
                victim = theirs;
            }
        }
        if (victim == null) {
            return Advice.HOLD;
        }
        fight.resetTargets();
        fight.getTargets().add(victim);
        return DeckBehavior.playOn(sa, fighter);
    }

    /** With damage equal to its power. */
    private static boolean kills(final Card source, final Card target) {
        final int damage = ComputerUtilCombat.predictDamageTo(target, source.getNetPower(), source, false);
        return damage > 0 && !target.hasKeyword(Keyword.INDESTRUCTIBLE)
                && (source.hasKeyword(Keyword.DEATHTOUCH) || damage >= ComputerUtilCombat.getDamageToKill(target, false));
    }

    /** The opponent whose creatures can't block this turn. */
    private static Advice aimScarlett(final Player ai, final SpellAbility sa) {
        final int power = ai.getCreaturesInPlay().stream().filter(CombatUtil::canAttack).mapToInt(Card::getNetCombatDamage).sum();
        final Player best = ai.getOpponents().stream().filter(sa::canTarget)
                .max(Comparator.<Player>comparingInt(o -> o.getLife() <= power ? 1 : 0).thenComparingInt(o -> o.getCreaturesInPlay().isEmpty() ? 0 : 1)
                        .thenComparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
        if (best == null) {
            return Advice.NONE;
        }
        sa.resetTargets();
        sa.getTargets().add(best);
        return Advice.PLAY;
    }

    static boolean isMain(final Player ai, final PhaseType phase) {
        return DeckBehavior.isOwnMain(ai) && ai.getGame().getPhaseHandler().is(phase);
    }

    private static Advice judgeVoyage(final Player ai) {
        final CardCollection dead = CardLists.filter(ai.getCardsIn(ZoneType.Graveyard), Card::isCreature);
        final String type = ComputerUtilCard.getMostProminentType(dead, CardType.getAllCreatureTypes());
        return DeckBehavior.isOwnMain(ai) && CardLists.count(dead, c -> c.getType().hasCreatureType(type)
                && valueOnArrival(c) >= DECENT_CREATURE) >= 2 ? Advice.PLAY : Advice.HOLD;
    }

    /** Endurance or Fury for a card from our hand instead of mana. */
    private static boolean isWorthACard(final Player ai, final SpellAbility sa) {
        return TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), null) || sa.getHostCard().getName().equals(ENDURANCE)
                && ai.getOpponents().stream().anyMatch(o -> CardLists.count(o.getCardsIn(ZoneType.Graveyard), CardBehavior::isStrong) >= 3);
    }

    private static Advice judgeWildspeaker(final Player ai, final SpellAbility sa) {
        final List<Card> ours = CardLists.filter(ai.getCreaturesInPlay(), c -> !c.getType().hasCreatureType("Human"));
        if (ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS, ai) && ai.getGame().getStack().isEmpty()) {
            return bonusKnocksOut(ai, ours) ? playMode(ai, sa, ApiType.PumpAll) : Advice.HOLD;
        }
        final int power = ours.stream().mapToInt(Card::getNetPower).max().orElse(0);
        return isMain(ai, PhaseType.MAIN2) && power >= POWER_TO_DRAW && ai.getCardsIn(ZoneType.Hand).size() - 1 <= HAND_TO_DRAW
                && ai.getCardsIn(ZoneType.Library).size() - power >= LIBRARY_TO_KEEP
                ? playMode(ai, sa, ApiType.Draw) : Advice.HOLD;
    }

    private static boolean bonusKnocksOut(final Player ai, final List<Card> ours) {
        final Combat combat = ai.getGame().getCombat();
        return combat != null && ai.getOpponents().stream().anyMatch(o -> {
            final List<Card> through = CardLists.filter(combat.getAttackersOf(o), combat::isUnblocked);
            final int damage = ComputerUtilCombat.sumDamageIfUnblocked(through, o);
            return damage < o.getLife() && damage + WILDSPEAKER_BONUS * CardLists.count(through, ours::contains) >= o.getLife();
        });
    }

    private static Advice playMode(final Player ai, final SpellAbility sa, final ApiType wanted) {
        for (final AbilitySub mode : CharmEffect.makePossibleOptions(sa)) {
            if (mode.getApi() == wanted) {
                mode.setActivatingPlayer(ai);
                sa.setSubAbility(null);
                final List<AbilitySub> chosen = new ArrayList<>(List.of(mode));
                sa.setChosenList(chosen);
                CharmEffect.chainAbilities(sa, chosen);
                return Advice.PLAY;
            }
        }
        return Advice.HOLD;
    }

    private static Advice judgeAbility(final Player ai, final SpellAbility sa) {
        final Card host = sa.getHostCard();
        if (sa.isPwAbility()) {
            return PlaneswalkerCards.judge(ai, sa);
        }
        return switch (host.getName()) {
        case "Jubilation", "Subterfuge" -> host.isInZone(ZoneType.Graveyard) ? judgeEncore(ai, sa) : Advice.NONE;
        case PlaneswalkerCards.STAFF, PlaneswalkerCards.ECHO -> !DeckBehavior.isOwnMain(ai) ? Advice.HOLD
                : DeckBehavior.playOn(sa, PlaneswalkerCards.toTrade(ai, sa, host.getName().equals(PlaneswalkerCards.ECHO)));
        case "Shark Typhoon" -> sa.isCycling() ? PlaneswalkerCards.cycleTyphoon(ai, sa) : Advice.NONE;
        case "Priest of Fell Rites" -> {
            if (!DeckBehavior.isOwnMain(ai)) {
                yield Advice.HOLD;
            }
            if (host.isInZone(ZoneType.Graveyard)) { // unearth
                yield strongOnes(ai).isEmpty() || ai.getLife() < LIFE_FOR_PRIEST ? Advice.HOLD : Advice.PLAY;
            }
            yield DeckBehavior.playOn(sa, ai.getLife() < LIFE_FOR_PRIEST ? null : best(ai.getCardsIn(ZoneType.Graveyard), sa::canTarget));
        }
        case "Blackblade Reforged" -> sa.isEquip() && DeckBehavior.cost(sa) > LEGENDARY_EQUIP && ai.getCreaturesInPlay().anyMatch(c -> c.getType().isLegendary()
                && !c.getName().equals(ALEXIOS) && sa.canTarget(c)) ? Advice.HOLD : Advice.NONE;
        case "Rogue's Passage", "Access Tunnel", CLOAK -> {
            final Card finisher = sa.usesTargeting() ? finisher(ai, sa) : null;
            yield finisher == null ? Advice.NONE : DeckBehavior.playOn(sa, finisher);
        }
        case "Hoofprints of the Stag" -> isMain(ai, PhaseType.MAIN2) ? Advice.PLAY : Advice.HOLD;
        case BARRENS -> !sa.isCycling() ? Advice.NONE : isMain(ai, PhaseType.MAIN2) && basicToFind(ai) != null && (ai.getLandsPlayedThisTurn() > 0
                || ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isLand() && !c.equals(host))) ? Advice.PLAY : Advice.HOLD;
        case DEMOLITION -> sa.getApi() == ApiType.Destroy ? judgeDemolition(ai, sa) : Advice.NONE;
        case "Throne of the High City" -> judgeThrone(ai);
        case "Scavenger Grounds" -> DeckBehavior.isOwnMain(ai) && ai.getLandsInPlay().size() >= ENOUGH_LANDS && ai.getOpponents().stream()
                .anyMatch(o -> CardLists.count(o.getCardsIn(ZoneType.Graveyard), CardBehavior::isStrong) >= 2) ? Advice.PLAY : Advice.HOLD;
        case "Phoenix Down" -> judgePhoenixDown(ai, sa);
        case THANOS -> sa.isPowerUp() ? judgeThanos(ai, host) : Advice.NONE;
        case "Kang the Conqueror", "Nick Fury, Agent of S.H.I.E.L.D." -> !sa.isPowerUp() ? Advice.NONE : DeckBehavior.isOwnMain(ai) ? Advice.PLAY : Advice.HOLD;
        case "Black Panther, Wakandan King" -> judgePanther(ai, sa);
        case "Tony Stark" -> sa.getApi() != ApiType.Dig ? Advice.NONE : isEndBeforeOurs(ai) ? Advice.PLAY : Advice.HOLD;
        case DECREE -> sa.isCycling() ? cycleDecree(ai) : Advice.NONE;
        case MONSTROSITY -> !sa.isCycling() || ai.getLandsInPlay().size() < ENOUGH_LANDS && !ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand)
                ? Advice.NONE : Advice.HOLD;
        case "The Balrog of Moria" -> !sa.isCycling() || host.getCMC() > manaSources(ai) + SOON ? Advice.NONE : Advice.HOLD;
        case CHAINER -> judgeChainer(ai);
        case "Hermit Druid" -> sa.getApi() != ApiType.DigUntil ? Advice.NONE : ai.getCardsIn(ZoneType.Library).size() > LIBRARY_FOR_DRUID
                && (isEndBeforeOurs(ai) || isMain(ai, PhaseType.MAIN1) && ai.getLandsPlayedThisTurn() == 0
                && !ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand)) ? Advice.PLAY : Advice.HOLD;
        case WIGHT -> isEndBeforeOurs(ai) && forWight(ai, sa) != null ? Advice.PLAY : Advice.HOLD;
        case "Beledros Witherbloom" -> isMain(ai, PhaseType.MAIN2) && ai.getLife() >= LIFE_FOR_BELEDROS && isWorthUntapping(ai)
                && TableAttackBehavior.lifeLostNextTurn(ai, null) < ai.getLife() - BELEDROS_COSTS ? Advice.PLAY : Advice.HOLD;
        case KOH -> sa.getApi() != ApiType.ChooseCard ? Advice.NONE : host.getGame().getCardsIn(ZoneType.Exile).anyMatch(c -> isFromKoh(host, c) && isGoodForKoh(c))
                ? Advice.NONE : Advice.HOLD;
        case COIN -> DeckBehavior.isOwnMain(ai) && strongOnes(ai).size() >= 2 ? Advice.PLAY : Advice.HOLD;
        case "Commander's Sphere", "Mind Stone" -> manaSources(ai) >= ENOUGH_MANA_SOURCES
                || ComputerUtil.predictThreatenedObjects(ai, sa).contains(host) ? Advice.NONE : Advice.HOLD;
        default -> Advice.NONE;
        };
    }

    private static Advice judgeThanos(final Player ai, final Card thanos) {
        if (!ai.getGame().getStack().isEmpty()) {
            return Advice.HOLD;
        }
        final Boolean odd = betterHalf(ai, thanos);
        if (odd == null) {
            return Advice.HOLD;
        }
        return DeckBehavior.isOwnMain(ai) || isEndBeforeOurs(ai)
                || ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_ATTACKERS) && TableSpellBehavior.savesUs(ai, half(ai, thanos, odd)) ? Advice.PLAY : Advice.HOLD;
    }

    /** The creatures with an odd or even mana value that Thanos destroys. */
    private static List<Card> half(final Player ai, final Card thanos, final boolean odd) {
        return CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && !c.equals(thanos) && (c.getCMC() % 2 == 1) == odd
                && !c.hasKeyword(Keyword.INDESTRUCTIBLE) && c.getCounters(CounterEnumType.SHIELD) == 0);
    }

    /** Whether Thanos does best to destroy the odd ones; null when neither half is worth it. */
    static Boolean betterHalf(final Player ai, final Card thanos) {
        Boolean best = null;
        int most = Integer.MIN_VALUE;
        for (final boolean odd : new boolean[] { true, false }) {
            final List<Card> lost = half(ai, thanos, odd);
            final int theirs = DeckBehavior.worth(CardLists.filter(lost, c -> c.getController().isOpponentOf(ai)));
            final int ours = DeckBehavior.worth(lost) - theirs;
            final boolean saves = TableSpellBehavior.savesUs(ai, lost);
            if (!saves && (CardLists.count(lost, c -> c.getController().isOpponentOf(ai)) < 2 || theirs < 2 * ours)) {
                continue;
            }
            final int gain = theirs - ours + (saves ? SAVES_US : 0);
            if (gain > most) {
                most = gain;
                best = odd;
            }
        }
        return best;
    }

    /** What to answer when a card asks for odd or even: true for odd, null for no opinion. */
    static Boolean isOdd(final Player ai, final SpellAbility sa) {
        return guarded(ai, () -> sa.getHostCard().getName().equals(THANOS) ? betterHalf(ai, sa.getHostCard()) : null, null);
    }

    private static Advice judgePanther(final Player ai, final SpellAbility sa) {
        final SpellAbility move = sa.getSubAbility();
        if (!isEndBeforeOurs(ai) || move == null) {
            return Advice.HOLD;
        }
        final Card land = ai.getLandsInPlay().stream().filter(l -> l.getCounters(CounterEnumType.P1P1) > 0 && sa.canTarget(l))
                .max(Comparator.<Card>comparingInt(l -> l.getCounters(CounterEnumType.P1P1)).thenComparingInt(l -> -l.getId())).orElse(null);
        final Card hitter = DeckBehavior.hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), move::canTarget));
        if (land == null || hitter == null) {
            return Advice.HOLD;
        }
        move.resetTargets();
        move.getTargets().add(hitter);
        return DeckBehavior.playOn(sa, land);
    }

    static Advice judgeAustere(final Player ai, final SpellAbility sa, final boolean artifacts) {
        if (!DeckBehavior.isOwnMain(ai)) {
            return Advice.HOLD;
        }
        final List<AbilitySub> modes = CharmEffect.makePossibleOptions(sa);
        modes.removeIf(m -> !artifacts && m.getParamOrDefault("ValidCards", "").equals("Artifact"));
        List<AbilitySub> best = null;
        int most = 0;
        for (int i = 0; i < modes.size(); i++) {
            for (int j = i + 1; j < modes.size(); j++) {
                final Set<Card> lost = new LinkedHashSet<>(destroyedBy(ai, sa, modes.get(i)));
                lost.addAll(destroyedBy(ai, sa, modes.get(j)));
                final List<Card> creatures = CardLists.filter(lost, Card::isCreature);
                if (!TableSpellBehavior.isGoodTrade(ai, creatures) && !TableSpellBehavior.savesUs(ai, creatures)) {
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

    static int value(final Collection<Card> cards) {
        return cards.stream().mapToInt(c -> c.isCreature() ? ComputerUtilCard.evaluateCreature(c) : 50 + 30 * c.getCMC()).sum();
    }

    private static Advice judgeHour(final Player ai) {
        final List<Card> lost = CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> !c.isLand() && !c.hasKeyword(Keyword.INDESTRUCTIBLE));
        final List<Card> creatures = CardLists.filter(lost, Card::isCreature);
        final List<Card> theirs = CardLists.filter(lost, c -> c.getController().isOpponentOf(ai));
        final boolean worthIt = 2 * (value(lost) - value(theirs)) <= value(theirs);
        return DeckBehavior.isOwnMain(ai) && (worthIt && (theirs.size() >= MANY_PERMANENTS || TableSpellBehavior.isGoodTrade(ai, creatures))
                || TableSpellBehavior.savesUs(ai, creatures)) ? Advice.PLAY : Advice.HOLD;
    }

    /** For Strength of Will: our best creature that dies in this combat, or to what is about to resolve. */
    private static Card toSave(final Player ai, final SpellAbility sa) {
        return dying(ai).stream().filter(c -> sa.canTarget(c) && ComputerUtilCard.evaluateCreature(c) >= DECENT_CREATURE)
                .max(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    /** Our creatures that die in this combat, or to what is about to resolve. */
    private static List<Card> dying(final Player ai) {
        final Combat combat = ai.getGame().getCombat();
        final SpellAbility threat = ai.getGame().getStack().isEmpty() ? null : ai.getGame().getStack().peekAbility();
        if (threat != null) {
            final boolean kills = threat.getActivatingPlayer().isOpponentOf(ai) && Set.of(ApiType.Destroy, ApiType.DestroyAll, ApiType.DealDamage, ApiType.DamageAll).contains(threat.getApi());
            // without naming this spell: Forge doesn't know that it saves anything
            final List<?> threatened = kills ? ComputerUtil.predictThreatenedObjects(ai, null) : List.of();
            return CardLists.filter(ai.getCreaturesInPlay(), threatened::contains);
        }
        if (combat != null && ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS)) {
            return CardLists.filter(ai.getCreaturesInPlay(), c -> combat.isAttacking(c) && ComputerUtilCombat.attackerWouldBeDestroyed(ai, c, combat)
                    || combat.isBlocking(c) && ComputerUtilCombat.blockerWouldBeDestroyed(ai, c, combat));
        }
        return List.of();
    }

    private static Advice judgeFootwork(final Player ai, final SpellAbility sa) {
        final Combat combat = ai.getGame().getCombat();
        final Card saved = ai.getGame().getStack().isEmpty() ? toSave(ai, sa) : null;
        if (saved == null) {
            return Advice.HOLD;
        }
        final List<Card> against = combat.isAttacking(saved) ? combat.getBlockers(saved) : combat.getAttackersBlockedBy(saved);
        final int damage = against.stream().mapToInt(Card::getNetCombatDamage).sum();
        return against.stream().noneMatch(c -> c.hasKeyword(Keyword.DEATHTOUCH)) && damage < saved.getLethalDamage() + FOOTWORK_TOUGHNESS ? DeckBehavior.playOn(sa, saved) : Advice.HOLD;
    }

    /** The damage of Spider-Man 2099. */
    private static Advice aimSpiderMan(final Player ai, final SpellAbility sa) {
        final Card spider = sa.getHostCard();
        final int damage = spider.getNetPower();
        final Comparator<Player> threat = Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o));
        final List<Player> players = ai.getOpponents().stream().filter(o -> sa.canTarget(o) && !TableAttackBehavior.isUnbeatable(ai, o)).collect(Collectors.toList());
        GameEntity target = players.stream().filter(o -> !o.cantLoseForZeroOrLessLife() && ComputerUtilCombat.predictDamageTo(o, damage, spider, false) >= lifeToTake(ai, o))
                .max(threat).orElse(null);
        if (target == null) {
            target = DeckBehavior.opposingCreatures(ai).stream().filter(c -> sa.canTarget(c) && !c.hasKeyword(Keyword.INDESTRUCTIBLE) && TableSpellBehavior.matters(ai, c)
                    && ComputerUtilCombat.predictDamageTo(c, damage, spider, false) >= ComputerUtilCombat.getDamageToKill(c, false))
                    .max(Comparator.<Card>comparingInt(TableSpellBehavior::strength).thenComparingInt(c -> -c.getId())).orElse(null);
        }
        if (target == null) {
            target = players.stream().max(threat).orElse(null);
        }
        if (target == null) {
            return Advice.NONE;
        }
        sa.resetTargets();
        sa.getTargets().add(target);
        return Advice.PLAY;
    }

    private static Advice judgeRevival(final Player ai, final SpellAbility sa) {
        final List<Card> heroes = ai.getCardsIn(ZoneType.Graveyard).stream().filter(c -> sa.canTarget(c)
                && !(c.getType().isLegendary() && ai.getCardsIn(ZoneType.Battlefield).anyMatch(b -> b.getName().equals(c.getName()))))
                .sorted(BEST.reversed()).limit(HEROES_TO_REVIVE).collect(Collectors.toList());
        if (!DeckBehavior.isOwnMain(ai) || heroes.size() < 2) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        heroes.forEach(sa.getTargets()::add);
        return Advice.PLAY;
    }

    private static Advice judgeStargaze(final Player ai, final SpellAbility sa) {
        final int x = Math.min(ComputerUtilCost.setMaxXValue(sa, ai, false), Math.min(ai.getLife() - LIFE_TO_KEEP, (ai.getCardsIn(ZoneType.Library).size() - LIBRARY_TO_KEEP) / 2));
        if (!isMain(ai, PhaseType.MAIN2) || x < SMALLEST_ARMY) {
            return Advice.HOLD;
        }
        sa.setXManaCostPaid(x);
        return Advice.PLAY;
    }

    /** For "choose a color"; null: no opinion. */
    static String color(final Player ai, final SpellAbility sa, final Collection<String> options) {
        return guarded(ai, () -> sa.getHostCard().getName().startsWith("Thriving ") && sa.getHostCard().isLand() ? colorWeLack(ai, options, List.of(sa.getHostCard())) : null, null);
    }

    /**
     * Of these colors (such as "white") the one that our commander, hand and library ask for most and that we can make least; null when
     * nobody asks. The other cards are lands on their way to us.
     */
    static String colorWeLack(final Player ai, final Collection<String> options, final Collection<Card> coming) {
        final Set<Card> sources = new LinkedHashSet<>(ai.getCardsIn(ZoneType.Battlefield));
        ai.getCardsIn(ZoneType.Hand).stream().filter(Card::isLand).forEach(sources::add);
        sources.addAll(coming);
        String best = null;
        double most = 0;
        for (final String color : options) {
            final double score = lackOf(ai, MagicColor.fromName(color), sources);
            if (score > most) {
                most = score;
                best = color;
            }
        }
        return best;
    }

    private static double lackOf(final Player ai, final byte color, final Collection<Card> sources) {
        final String letter = MagicColor.toShortString(color);
        double need = 0;
        for (final Card c : ai.getCardsIn(List.of(ZoneType.Command, ZoneType.Hand, ZoneType.Library))) {
            need += asksFor(c, color) * (c.isInZone(ZoneType.Library) ? NEED_IN_LIBRARY : c.isCommander() ? NEED_OF_COMMANDER : 1);
        }
        final int have = CardLists.count(sources, c -> c.getManaAbilities().stream().anyMatch(m -> m.canProduce(letter)));
        return need / ((1 + have) * (1 + have));
    }

    /** Whether this land and what is untapped of ours can make the colored mana in the cost of this card, each source for one of them. */
    static boolean hasColorsFor(final Player ai, final Card c, final Card land) {
        final List<Card> sources = CardLists.filter(ai.getCardsIn(ZoneType.Battlefield), s -> !s.isTapped() && !s.getManaAbilities().isEmpty());
        sources.add(land);
        final Map<Card, Byte> used = new LinkedHashMap<>();
        for (final ManaCostShard shard : c.getManaCost()) {
            if (shard.getColorMask() != 0 && !findSource(shard.getColorMask(), sources, used, new LinkedHashSet<>())) {
                return false;
            }
        }
        return true;
    }

    /** Finds a source for one more colored mana, and gives those that are in use another task where needed. */
    private static boolean findSource(final byte colors, final List<Card> sources, final Map<Card, Byte> used, final Set<Card> tried) {
        for (final Card s : sources) {
            if (makesOneOf(s, colors) && tried.add(s) && (!used.containsKey(s) || findSource(used.get(s), sources, used, tried))) {
                used.put(s, colors);
                return true;
            }
        }
        return false;
    }

    private static boolean makesOneOf(final Card source, final byte colors) {
        for (final byte color : MagicColor.WUBRG) {
            if ((colors & color) != 0 && makes(source, MagicColor.toShortString(color))) {
                return true;
            }
        }
        return false;
    }

    /** How much we lack the colors that this land makes, counting what we have in play. */
    static double colorsWeLack(final Player ai, final Card land) {
        double sum = 0;
        for (final byte color : MagicColor.WUBRG) {
            sum += makes(land, MagicColor.toShortString(color)) ? lackOf(ai, color, ai.getCardsIn(ZoneType.Battlefield)) : 0;
        }
        return sum;
    }

    private static int asksFor(final Card c, final byte color) {
        int asked = 0;
        for (final ManaCostShard shard : c.getManaCost()) {
            asked += (shard.getColorMask() & color) != 0 ? 1 : 0;
        }
        return asked;
    }

    static boolean isEndBeforeOurs(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ph.is(PhaseType.END_OF_TURN) && !ph.isPlayerTurn(ai) && ph.isPlayerNextTurn(ai) && ai.getGame().getStack().isEmpty();
    }

    private static boolean isSmallToken(final Card c) {
        return c.isToken() && c.isCreature() && !c.isLand() && c.getNetPower() <= SMALL_POWER;
    }

    private static Card forWight(final Player ai, final SpellAbility sa) {
        return ai.getCreaturesInPlay().stream().filter(c -> !c.equals(sa.getHostCard()) && !c.isCommander() && c.canBeSacrificedBy(sa, false)
                && (isSmallToken(c) || ComputerUtilCard.evaluateCreature(c) < DECENT_CREATURE / 2 + ARRIVAL_BONUS))
                .min(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(Card::getId)).orElse(null);
    }

    private static boolean isWorthUntapping(final Player ai) {
        final int tapped = CardLists.count(ai.getLandsInPlay(), Card::isTapped);
        return tapped >= LANDS_FOR_BELEDROS && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> !c.isLand() && c.getCMC() <= tapped && c.getCMC() > LANDS_FOR_BELEDROS);
    }

    private static Advice judgeDeluge(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai)) {
            return Advice.HOLD;
        }
        int best = 0;
        int most = Integer.MIN_VALUE;
        final Map<Card, Integer> diesTo = new LinkedHashMap<>();
        ai.getGame().getCardsIn(ZoneType.Battlefield).stream().filter(Card::isCreature).forEach(c -> diesTo.put(c, Math.max(1, c.hasKeyword(Keyword.INDESTRUCTIBLE)
                ? c.getNetToughness() : Math.min(c.getNetToughness(), ComputerUtilCombat.getDamageToKill(c, false)))));
        // only the sizes that take one more creature: with a life total in the thousands, trying every size takes minutes
        for (final int x : new TreeSet<>(diesTo.values())) {
            if (x >= ai.getLife()) {
                break;
            }
            final List<Card> lost = diesTo.keySet().stream().filter(c -> diesTo.get(c) <= x).collect(Collectors.toList());
            final boolean saves = TableSpellBehavior.savesUs(ai, lost);
            if (!saves && (ai.getLife() - x < LIFE_TO_KEEP || !TableSpellBehavior.isGoodTrade(ai, lost))) {
                continue;
            }
            final int gain = lost.stream().mapToInt(c -> (c.getController().isOpponentOf(ai) ? 1 : -2) * ComputerUtilCard.evaluateCreature(c)).sum()
                    - x * LIFE_VALUE * LIFE_AT_START / Math.max(LIFE_AT_START, ai.getLife());
            if (gain > most) {
                most = gain;
                best = x;
            }
        }
        if (best == 0) {
            return Advice.HOLD;
        }
        sa.setXManaCostPaid(best);
        return Advice.PLAY;
    }

    private static Advice judgeTechnique(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai) || !ai.getCardsIn(ZoneType.Library).anyMatch(Card::isBasicLand)) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        sa.getTargets().add(ai);
        for (AbilitySub sub = sa.getSubAbility(); sub != null; sub = sub.getSubAbility()) {
            if (sub.getApi() == ApiType.PutCounter) {
                final Card best = ai.getCreaturesInPlay().stream().filter(sub::canTarget).max(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature)
                        .thenComparingInt(c -> -c.getId())).orElse(null);
                sub.resetTargets();
                if (best != null) {
                    sub.getTargets().add(best);
                }
            }
        }
        return Advice.PLAY;
    }

    private static Advice judgeFinalAct(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai)) {
            return Advice.HOLD;
        }
        final List<Card> creatures = CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && !c.hasKeyword(Keyword.INDESTRUCTIBLE));
        final boolean wipe = TableSpellBehavior.isGoodTrade(ai, creatures) || TableSpellBehavior.savesUs(ai, creatures);
        final int walkers = CardLists.count(ai.getOpponents().getCardsIn(ZoneType.Battlefield), Card::isPlaneswalker);
        if (!wipe && walkers < 2) {
            return Advice.HOLD;
        }
        final List<AbilitySub> chosen = new ArrayList<>();
        for (final AbilitySub mode : CharmEffect.makePossibleOptions(sa)) {
            if (mode.getApi() == ApiType.DestroyAll && (mode.getParam("ValidCards").equals("Creature") ? wipe
                    : mode.getParam("ValidCards").equals("Planeswalker") && walkers > 0) || mode.getApi() == ApiType.ChangeZoneAll) {
                mode.setActivatingPlayer(ai);
                chosen.add(mode);
            }
        }
        sa.setSubAbility(null);
        sa.setChosenList(chosen);
        CharmEffect.chainAbilities(sa, chosen);
        return Advice.PLAY;
    }

    /** How many more permanents the opponents together lose to Culling Ritual than we do. */
    private static int ritualLead(final Player ai) {
        return ai.getGame().getCardsIn(ZoneType.Battlefield).stream().filter(c -> !c.isLand() && c.getCMC() <= 2 && !c.hasKeyword(Keyword.INDESTRUCTIBLE))
                .mapToInt(c -> c.getController().isOpponentOf(ai) ? 1 : -1).sum();
    }

    private static Advice judgeExsanguinate(final Player ai, final SpellAbility sa) {
        if (!isMain(ai, PhaseType.MAIN2)) {
            return Advice.HOLD;
        }
        final int x = ComputerUtilCost.setMaxXValue(sa, ai, false);
        return x >= WORTH_DRAINING || ai.getOpponents().stream().anyMatch(o -> o.canLoseLife() && o.getLife() <= x) ? Advice.PLAY : Advice.HOLD;
    }

    private static boolean ritualHelps(final Player ai) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        final List<Card> green = CardLists.filter(ai.getLandsInPlay(), l -> !l.isTapped() && makes(l, "G"));
        // the ritual itself costs {B}
        final int greens = green.size() - (ai.getLandsInPlay().anyMatch(l -> !l.isTapped() && !green.contains(l) && makes(l, "B")) ? 0 : 1);
        return ai.getCreaturesInPlay().anyMatch(c -> !c.isCommander() && c.getCMC() <= 2 && isSmallToken(c) || c.getCMC() == 1)
                && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature() && c.getCMC() > mana && c.getCMC() <= mana + RITUAL_GAIN
                && c.getManaCost().getShardCount(ManaCostShard.GREEN) <= greens);
    }

    /** Not counting filter lands, which want mana first. */
    private static boolean makes(final Card land, final String color) {
        return land.getManaAbilities().stream().anyMatch(m -> m.canProduce(color) && (m.getPayCosts() == null || m.getPayCosts().getTotalMana().isZero()));
    }

    static int manaSources(final Player ai) {
        return CardLists.count(ai.getCardsIn(ZoneType.Battlefield), c -> !c.isCreature() && !c.getManaAbilities().isEmpty());
    }

    private static Advice judgePhoenixDown(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai)) {
            return Advice.HOLD;
        }
        for (final AbilitySub mode : CharmEffect.makePossibleOptions(sa)) {
            if (!"Graveyard".equals(mode.getParam("Origin"))) {
                continue;
            }
            mode.setActivatingPlayer(ai);
            final Card best = bestForPhoenixDown(ai);
            if (best == null || !mode.canTarget(best)) {
                return Advice.HOLD;
            }
            mode.resetTargets();
            mode.getTargets().add(best);
            sa.setSubAbility(null);
            final List<AbilitySub> chosen = new ArrayList<>(List.of(mode));
            sa.setChosenList(chosen);
            CharmEffect.chainAbilities(sa, chosen);
            return Advice.PLAY;
        }
        return Advice.HOLD;
    }

    static Card bestForPhoenixDown(final Player ai) {
        return ai.getCardsIn(ZoneType.Graveyard).stream().filter(c -> c.isCreature() && c.getCMC() <= 4 && valueOnArrival(c) >= DECENT_CREATURE)
                .max(BEST).orElse(null);
    }

    /** The strong creatures in our graveyard, the best first. */
    static List<Card> strongOnes(final Player ai) {
        return ai.getCardsIn(ZoneType.Graveyard).stream().filter(CardBehavior::isStrong).sorted(BEST.reversed()).collect(Collectors.toList());
    }

    private static CardCollection discardToCeles(final Player ai, final CardCollection options, final SpellAbility sa) {
        final CardCollection result = new CardCollection();
        final Card wanted = options.isEmpty() ? null : DeckBehavior.ask(ai, d -> d.discard(ai, options, sa), null);
        if (wanted != null) {
            result.add(wanted);
        }
        final int lands = ai.getLandsInPlay().size();
        int landsToKeep = lands >= ENOUGH_LANDS ? 0 : ENOUGH_LANDS - lands;
        for (final Card c : options) {
            if (c.isLand() ? landsToKeep-- <= 0 : c.getCMC() > manaSources(ai) + SOON) {
                result.add(c);
            }
        }
        final int most = Math.max(0, ai.getCardsIn(ZoneType.Library).size() - LIBRARY_TO_KEEP);
        return result.size() <= most ? result : new CardCollection(result.subList(0, most));
    }

    private static Advice aimCard(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (name.equals("Agrus Kos, Spirit of Justice") && sa.getApi() == ApiType.Branch) {
            final List<Card> able = CardLists.filter(DeckBehavior.opposingCreatures(ai), sa::canTarget);
            final List<Card> suspected = CardLists.filter(able, Card::isSuspected);
            final Card target = (suspected.isEmpty() ? able : suspected).stream().max(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature)
                    .thenComparingInt(c -> -c.getId())).orElse(null);
            return target == null ? Advice.NONE : DeckBehavior.playOn(sa, target);
        }
        if (name.equals("Fury") && sa.getApi() == ApiType.DealDamage && sa.isDividedAsYouChoose()) {
            return aimFury(ai, sa);
        }
        if (name.equals(KATARA) && sa.getApi() == ApiType.Discard) {
            return ai.getCounters(CounterEnumType.EXPERIENCE) > 0 ? Advice.NONE : Advice.HOLD;
        }
        if (name.equals(CORAL_SWORD) && sa.getApi() == ApiType.Attach && swordBearer(ai) != null) {
            return DeckBehavior.playOn(sa, swordBearer(ai));
        }
        if (sa.getApi() == ApiType.Attach && sa.getHostCard().isEquipment() && ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals(ALEXIOS))) {
            final Card carrier = carrier(ai, sa);
            return carrier == null ? Advice.NONE : DeckBehavior.playOn(sa, carrier);
        }
        if (name.equals("Foundation Breaker") && sa.getApi() == ApiType.Destroy) {
            return ai.getOpponents().getCardsIn(ZoneType.Battlefield).anyMatch(sa::canTarget) ? Advice.NONE : Advice.HOLD;
        }
        if (name.equals("Stensian Sanguinist") && sa.getApi() == ApiType.Pump) {
            final Combat combat = ai.getGame().getCombat();
            return combat == null ? Advice.NONE : DeckBehavior.playOn(sa, combat.getAttackers().stream().filter(c -> c.getController().equals(ai) && sa.canTarget(c)
                    && combat.getDefenderPlayerByAttacker(c) != null && combat.getDefenderByAttacker(c) instanceof Player)
                    .min(Comparator.<Card>comparingInt(c -> TableAttackBehavior.blockersAgainst(c, combat.getDefenderPlayerByAttacker(c)).size())
                            .thenComparingInt(c -> -c.getNetPower()).thenComparingInt(Card::getId)).orElse(null));
        }
        if (name.equals(JOINS_UP) && sa.getApi() == ApiType.ChangeZone) {
            final Card best = best(ai.getCardsIn(ZoneType.Graveyard), sa::canTarget);
            return best == null ? Advice.NONE : DeckBehavior.playOn(sa, best);
        }
        if (name.equals("Spider-Man 2099") && sa.getApi() == ApiType.DealDamage) {
            return aimSpiderMan(ai, sa);
        }
        if (name.equals(MONSTROSITY) && sa.getApi() == ApiType.TapAll) {
            return ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai) && monstrosityHelps(ai) ? Advice.PLAY : Advice.NONE;
        }
        if (name.equals(SCARLETT) && sa.getApi() == ApiType.Effect && sa.usesTargeting()) {
            return aimScarlett(ai, sa);
        }
        if (name.equals(RISE) && sa.getApi() == ApiType.NameCard && sa.getSubAbility() != null) {
            final SpellAbility search = sa.getSubAbility();
            // Forge names the best card of all opponents
            final Card named = ComputerUtilCard.getBestAI(CardLists.filter(CardLists.filterControlledBy(ai.getGame().getCardsInGame(), ai.getOpponents()), c -> !c.isLand()));
            if (named == null || !search.canTarget(named.getOwner())) {
                return Advice.NONE;
            }
            search.resetTargets();
            search.getTargets().add(named.getOwner());
            return Advice.PLAY;
        }
        if (name.equals("Electro, Assaulting Battery") && sa.costHasManaX()) {
            final int most = ComputerUtilCost.setMaxXValue(sa, ai, true);
            sa.setXManaCostPaid(most);
            return most > 0 ? Advice.PLAY : Advice.HOLD;
        }
        if (name.equals("Impulsivity") && sa.getApi() == ApiType.Play) {
            final List<Card> good = CardLists.filter(graveyards(ai), c -> sa.canTarget(c) && isGoodForFree(ai, c));
            return !good.isEmpty() && ComputerUtil.targetPlayableSpellCard(ai, good, sa, true, true) ? Advice.PLAY : Advice.HOLD;
        }
        final SpellAbility draw = sa.getSubAbility();
        if (!sa.getHostCard().getName().equals(KNOLLSPINE) || sa.getApi() != ApiType.Discard || draw == null || !draw.usesTargeting()) {
            return Advice.NONE;
        }
        final Player hurt = ai.getOpponents().stream().filter(draw::canTarget).max(Comparator.comparingInt(GameEntity::getAssignedDamage)).orElse(null);
        if (hurt == null || hurt.getAssignedDamage() <= ai.getCardsIn(ZoneType.Hand).size()) {
            return Advice.HOLD;
        }
        draw.resetTargets();
        draw.getTargets().add(hurt);
        return Advice.PLAY;
    }

    private static boolean isGoodForFree(final Player ai, final Card c) {
        if (c.getName().equals(LIVING_DEATH)) {
            return livingDeathIsGood(ai);
        }
        if (c.getName().equals(AUSTERE)) {
            return false;
        }
        for (SpellAbility part = c.getFirstSpellAbility(); part != null; part = part.getSubAbility()) {
            if (WIPES.contains(part.getApi()) || TableSpellBehavior.takesAllCreatures(part)) {
                return DeckBehavior.worth(DeckBehavior.opposingCreatures(ai)) > 2 * DeckBehavior.worth(ai.getCreaturesInPlay());
            }
        }
        return c.getManaCost().countX() == 0;
    }

    private static GameEntity chooseCard(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        if (sa.getApi() == ApiType.ChooseCard && sa.getHostCard().getName().equals(PlaneswalkerCards.WANDERER)) {
            return PlaneswalkerCards.keptByWanderer(ai, options.stream().map(Card.class::cast).collect(Collectors.toList()));
        }
        if (sa.getApi() == ApiType.ChooseCard && sa.getHostCard().getName().equals(KOH)) {
            final List<Card> good = options.stream().filter(Card.class::isInstance).map(Card.class::cast).filter(CardBehavior::isGoodForKoh).collect(Collectors.toList());
            return good.isEmpty() ? null : ComputerUtilCard.getBestAI(good);
        }
        if (sa.getApi() == ApiType.RemoveCounter && sa.getHostCard().getName().equals("Sensational Spider-Man")) {
            return options.stream().findFirst().orElse(null);
        }
        if (sa.getApi() == ApiType.ChangeZone && sa.getHostCard().getName().equals(BRIBERY)) {
            final boolean lives = ai.getCardsIn(ZoneType.Graveyard).size() >= TRIADS_GRAVEYARD;
            return options.stream().filter(Card.class::isInstance).map(Card.class::cast).filter(c -> lives || !c.getName().equals(TRIAD)).max(BEST).orElse(null);
        }
        if (sa.getApi() == ApiType.Token && sa.hasParam("TokenAttacking") && ai.equals(sa.getActivatingPlayer())) {
            return whereTokenAttacks(ai, sa, options);
        }
        if (sa.getApi() == ApiType.ChangeZone && sa.getHostCard().getName().equals("Vile Entomber")) {
            return options.stream().filter(Card.class::isInstance).map(Card.class::cast).filter(Card::isCreature).max(BEST).orElse(null);
        }
        if (sa.getApi() == ApiType.ChangeZone && returnsLand(sa.getHostCard())) {
            return options.stream().filter(Card.class::isInstance).map(Card.class::cast).filter(c -> c.isTapped() && !c.equals(sa.getHostCard()))
                    .max(Comparator.<Card>comparingInt(c -> c.isBasicLand() ? 1 : 0).thenComparingInt(c -> -c.getId())).orElse(null);
        }
        return !sa.getHostCard().getName().equals(EXTRACT) ? null : options.stream().filter(Card.class::isInstance).map(Card.class::cast)
                .max(BEST).orElse(null);
    }

    /** A token of 1 power, which is the least it can be, attacks someone it knocks out, or goes along with the creature that made it. */
    private static GameEntity whereTokenAttacks(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        final Combat combat = ai.getGame().getCombat();
        if (combat == null) {
            return null;
        }
        for (final GameEntity e : options) {
            if (!(e instanceof Player o) || o.cantLoseForZeroOrLessLife()) {
                continue;
            }
            final int blockers = CardLists.count(o.getCreaturesInPlay(), CombatUtil::canBlock);
            final List<Integer> hits = combat.getAttackersOf(o).stream().map(DeckBehavior::damage).sorted(Comparator.reverseOrder()).collect(Collectors.toList());
            final int without = hits.stream().skip(blockers).mapToInt(Integer::intValue).sum();
            final int with = without + (blockers <= hits.size() ? 1 : 0);
            if (without < lifeToTake(ai, o) && with >= lifeToTake(ai, o)) {
                return o;
            }
        }
        final Card maker = sa.getHostCard().getEquipping() != null ? sa.getHostCard().getEquipping() : sa.getHostCard();
        final GameEntity same = combat.isAttacking(maker) ? combat.getDefenderByAttacker(maker) : null;
        return options.contains(same) ? same : null;
    }

    private static boolean isFromKoh(final Card koh, final Card c) {
        return c.isCreature() && koh.equals(c.getExiledWith());
    }

    /** It has an ability that works in play, and none that makes us sacrifice something every turn. */
    private static boolean isGoodForKoh(final Card c) {
        final boolean costs = c.getTriggers().stream().anyMatch(t -> t.getMode() == TriggerType.Phase && t.ensureAbility() != null
                && t.ensureAbility().getApi() == ApiType.Sacrifice && !t.ensureAbility().hasParam("Optional"));
        return !costs && (c.getSpellAbilities().stream().anyMatch(a -> a.isActivatedAbility() && a.getRestrictions().getZone() == ZoneType.Battlefield)
                || c.getTriggers().stream().anyMatch(t -> !"Card.Self".equals(t.getParam("ValidCard")) || t.getMode() != TriggerType.ChangesZone
                && t.getMode() != TriggerType.SpellCast));
    }

    private static Collection<Card> graveyards(final Player ai) {
        return ai.getGame().getCardsIn(ZoneType.Graveyard);
    }

    /** What a creature is worth when it is put into play now: with a bonus if something happens then. */
    static int valueOnArrival(final Card c) {
        if (isBetterDead(c)) {
            return 0;
        }
        return ComputerUtilCard.evaluateCreature(c) + (arrives(c) ? ARRIVAL_BONUS : 0);
    }

    /** Something happens when it enters. */
    private static boolean arrives(final Card c) {
        return c.getTriggers().stream().anyMatch(t -> t.getMode() == TriggerType.ChangesZone && !t.isKeyword(Keyword.EVOKE)
                && "Battlefield".equals(t.getParam("Destination")) && t.getParamOrDefault("ValidCard", "").startsWith("Card.Self"));
    }


    /** In the graveyard, and doing more there than in play. */
    static boolean isBetterDead(final Card c) {
        return c.isInZone(ZoneType.Graveyard) && switch (c.getName()) {
        case ANGER -> true;
        case TRIAD -> c.getOwner().getCardsIn(ZoneType.Graveyard).size() <= 8;
        default -> false;
        };
    }

    static boolean hasMountain(final Player p) {
        return p.getLandsInPlay().anyMatch(l -> l.getType().hasSubtype("Mountain"));
    }

    static boolean isStrong(final Card c) {
        return c.isCreature() && !isBetterDead(c) && ComputerUtilCard.evaluateCreature(c) >= STRONG_CREATURE;
    }

    private static Card best(final Collection<Card> cards, final Predicate<Card> allowed) {
        return cards.stream().filter(c -> isStrong(c) && allowed.test(c)).max(BEST).orElse(null);
    }

    private static Advice judgeGreedily(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai)) {
            return Advice.HOLD;
        }
        final Card best = graveyards(ai).stream().filter(c -> isStrong(c) && sa.canTarget(c))
                .max(Comparator.<Card>comparingInt(c -> gainWith(ai, c)).thenComparingInt(c -> -c.getId())).orElse(null);
        return best == null || gainWith(ai, best) < STRONG_CREATURE ? Advice.HOLD : DeckBehavior.playOn(sa, best);
    }

    private static int gainWith(final Player ai, final Card c) {
        int gain = valueOnArrival(c);
        for (final Card other : ai.getGame().getCardsIn(ZoneType.Battlefield)) {
            if (other.isCreature() && !other.hasKeyword(Keyword.INDESTRUCTIBLE)
                    && ComputerUtilCombat.predictDamageTo(other, c.getNetPower(), c, false) >= ComputerUtilCombat.getDamageToKill(other, false)) {
                gain += (other.getController().isOpponentOf(ai) ? 1 : -1) * ComputerUtilCard.evaluateCreature(other);
            }
        }
        return gain;
    }

    private static List<Card> toExile(final Player ai, final SpellAbility sa) {
        return CardLists.filter(ai.getCardsIn(ZoneType.Graveyard), c -> !c.equals(sa.getHostCard()) && !isStrong(c) && !c.hasKeyword(Keyword.FLASHBACK));
    }

    private static Advice judgeSummons(final Player ai, final SpellAbility sa) {
        if (!DeckBehavior.isOwnMain(ai)) {
            return Advice.HOLD;
        }
        final int x;
        if (sa.costHasManaX()) {
            x = ComputerUtilCost.setMaxXValue(sa, ai, false);
        } else {
            x = toExile(ai, sa).size();
        }
        final int size = Math.min(x, ai.getCardsIn(ZoneType.Library).size() - LIBRARY_TO_KEEP);
        if (size < SMALLEST_ARMY) {
            return Advice.HOLD;
        }
        sa.setXManaCostPaid(size);
        return Advice.PLAY;
    }

    private static boolean livingDeathIsGood(final Player ai) {
        final int after = DeckBehavior.worth(ai.getCardsIn(ZoneType.Graveyard));
        final int gain = after - DeckBehavior.worth(ai.getCreaturesInPlay());
        return gain >= GOOD_CREATURE && ai.getOpponents().stream().allMatch(o -> {
            final int theirs = DeckBehavior.worth(o.getCardsIn(ZoneType.Graveyard));
            return after > theirs && gain > theirs - DeckBehavior.worth(o.getCreaturesInPlay());
        });
    }

    /** The hardest hitter that can attack someone else, rather one that isn't goaded yet; null without any. */
    static Card bestToGoad(final Player ai, final SpellAbility sa, final boolean oneLeft) {
        // a spell on a creature of someone we knock out this turn is wasted
        final Player leaving = sa.isSpell() && ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai) ? TableAttackBehavior.knockout(ai) : null;
        final boolean isVow = sa.isSpell() && sa.getHostCard().getName().startsWith("Vow of ");
        final Collection<Card> able = CardLists.filter(DeckBehavior.opposingCreatures(ai), c -> sa.canTarget(c) && !c.getController().equals(leaving)
                && (!isVow || ComputerUtilCombat.canAttackNextTurn(c, ai)) && (oneLeft || c.getNetCombatDamage() > 0 && DeckBehavior.canAttackAnotherThan(ai, c)));
        final List<Card> fresh = CardLists.filter(able, c -> !c.isGoadedBy(ai) && !c.isSuspected());
        return DeckBehavior.hardestHitter(fresh.isEmpty() ? able : fresh);
    }
}
