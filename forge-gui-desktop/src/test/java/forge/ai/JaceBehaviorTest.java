package forge.ai;

import java.util.List;
import java.util.Random;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.GameType;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.util.MyRandom;

/** The rules at the top of {@link JaceBehavior}, by number, and those of {@link CardBehavior} for its cards. */
public class JaceBehaviorTest extends AITest {
    private static final String JACE = PlaneswalkerCards.JACE;
    private static final String SOLDIER = "w_1_1_soldier";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private JaceBehavior behavior;

    @BeforeMethod
    public void table() {
        MyRandom.setRandom(new Random(0));
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new JaceBehavior();
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(behavior);
        lobby.setCardBehavior(new CardBehavior());
        lobby.setTableBehavior(TableBehavior.ALL);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> {
            for (int i = 0; i < 40; i++) {
                addCardToZone("Island", p, ZoneType.Library);
            }
        });
        game.getPlayers().forEach(p -> p.setLife(40, null));
        for (final String n : List.of("Archon of Cruelty", "Archfiend of Despair", "Memnarch, the Warden", "The Ur-Sphinx")) {
            addCardToZone(n, ai, ZoneType.Library);
        }
        phase(PhaseType.MAIN1);
    }

    private void phase(final PhaseType phase) {
        game.getPhaseHandler().devModeSet(phase, ai);
    }

    private Player before() {
        return game.getNextPlayerAfter(first).equals(ai) ? first : second;
    }

    /** A phase of the turn before ours. */
    private void before(final PhaseType phase) {
        game.getPhaseHandler().devModeSet(phase, before());
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private Card token(final String script, final Player p) {
        final Card c = addToken(script, p);
        c.setSickness(false);
        return c;
    }

    private Card walker(final String name, final int loyalty) {
        final Card c = addCard(name, ai);
        c.setCounters(CounterEnumType.LOYALTY, loyalty);
        return c;
    }

    private Card jaceToken(final int loyalty) {
        final Card c = addToken("u_empower_jace", ai);
        c.setCounters(CounterEnumType.LOYALTY, loyalty);
        return c;
    }

    private Card commander(final ZoneType zone) {
        final Card c = addCardToZone(JACE, ai, zone);
        c.setCommander(true);
        ai.addCommander(c);
        return c;
    }

    private Card jace(final int loyalty) {
        final Card c = commander(ZoneType.Battlefield);
        c.setCounters(CounterEnumType.LOYALTY, loyalty);
        return c;
    }

    private SpellAbility of(final Card c) {
        final SpellAbility sa = c.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility spell(final String name) {
        return of(addCardToZone(name, ai, ZoneType.Hand));
    }

    private SpellAbility ability(final Card c, final ApiType api) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    /** The loyalty ability that the card behavior wants; null when none or more than one. */
    private ApiType wanted(final Card walker) {
        game.getAction().checkStateEffects(true);
        ApiType result = null;
        for (final SpellAbility sa : walker.getSpellAbilities()) {
            sa.setActivatingPlayer(ai);
            if (sa.isPwAbility() && CardBehavior.judge(ai, sa) == Advice.PLAY) {
                Assert.assertNull(result, "two at once");
                result = sa.getApi();
            }
        }
        return result;
    }

    private void lands(final int each) {
        for (final String n : List.of("Plains", "Island", "Swamp", "Mountain")) {
            addCards(n, each, ai);
        }
    }

    private String played() {
        game.getAction().checkStateEffects(true);
        final List<SpellAbility> chosen = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        return chosen == null || chosen.isEmpty() ? "" : chosen.get(0).getHostCard().getName();
    }

    private void theirBoard() {
        creature("Craw Wurm", first);
        creature("Hill Giant", second);
        creature("Hill Giant", second);
    }

    // The deck

    @Test
    public void rule1SearchesForTheColorWeLack() {
        commander(ZoneType.Command);
        addCard("Swamp", ai);
        addCard("Plains", ai);
        addCard("Mountain", ai);
        final CardCollection options = new CardCollection();
        List.of("Plains", "Swamp", "Island", "Mountain").forEach(n -> options.add(addCardToZone(n, ai, ZoneType.Library)));
        final SpellAbility search = ability(addCard("Fabled Passage", ai), ApiType.ChangeZone);
        Assert.assertEquals(CardBehavior.choose(ai, search, options).getName(), "Island");
    }

    @Test
    public void rule2JaceFirstWhileHeIsCheap() {
        final SpellAbility jace = of(commander(ZoneType.Command));
        lands(2);
        spell("Kasmina, Enigmatic Mentor");
        Assert.assertEquals(played(), JACE);
        ai.incCommanderCast(jace.getHostCard());
        ai.incCommanderCast(jace.getHostCard());
        Assert.assertEquals(behavior.judge(ai, jace), Advice.HOLD, "he costs 9");
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.judge(ai, jace), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, jace) < 0);
    }

    @Test
    public void rule2TheRockFirstWithManaForBoth() {
        final SpellAbility jace = of(commander(ZoneType.Command));
        lands(1);
        addCard("Island", ai);
        final SpellAbility rock = spell("Talisman of Progress");
        Assert.assertTrue(behavior.priority(ai, rock) != 0 && behavior.priority(ai, rock) < behavior.priority(ai, jace), "no mana for both");
        addCard("Island", ai);
        Assert.assertEquals(played(), "Talisman of Progress");
    }

    @Test
    public void rule3PlaneswalkersBeforeCombat() {
        final SpellAbility elspeth = spell("Elspeth, Sun's Champion");
        lands(2);
        Assert.assertEquals(behavior.judge(ai, elspeth), Advice.PLAY);
        addCardToZone("Archfiend of Despair", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, elspeth), Advice.NONE, "the giant first");
        lands(2);
        Assert.assertEquals(behavior.judge(ai, elspeth), Advice.PLAY, "mana for both");
    }

    @Test
    public void rule3TheTokenForJaceGoesBeforeAGiant() {
        lands(2);
        final SpellAbility elspeth = spell("Elspeth, Sun's Champion");
        addCardToZone("Archfiend of Despair", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, elspeth), Advice.NONE);
        jace(4);
        Assert.assertEquals(behavior.judge(ai, elspeth), Advice.PLAY);
        Assert.assertEquals(played(), "Elspeth, Sun's Champion");
    }

    @Test
    public void rule3AjaniSteadfastNeedsSomebody() {
        lands(1);
        final SpellAbility ajani = spell("Ajani Steadfast");
        spell("Kasmina, Enigmatic Mentor");
        Assert.assertEquals(played(), "Kasmina, Enigmatic Mentor");
        Assert.assertEquals(CardBehavior.judge(ai, ajani), Advice.HOLD);
        token(SOLDIER, ai);
        Assert.assertEquals(CardBehavior.judge(ai, ajani), Advice.PLAY);
    }

    @Test
    public void rule4OnlyTokensGoAfterPlaneswalkers() {
        lands(2);
        final SpellAbility coup = spell("Martial Coup");
        addCardToZone("Synthetic Destiny", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.priority(ai, coup), 45);
        theirBoard();
        Assert.assertEquals(behavior.priority(ai, coup), 110);
    }

    @Test
    public void rule6MassPolymorphFirst() {
        commander(ZoneType.Command);
        lands(2);
        spell("Mass Polymorph");
        Assert.assertEquals(played(), JACE);
        for (int i = 0; i < 3; i++) {
            token(SOLDIER, ai);
        }
        final Card elspeth = walker("Elspeth, Sun's Champion", 4);
        Assert.assertEquals(played(), "Elspeth, Sun's Champion", "more tokens");
        elspeth.addPlaneswalkerAbilityActivated();
        Assert.assertEquals(played(), "Mass Polymorph");
        creature("Archon of Cruelty", ai);
        Assert.assertEquals(played(), JACE, "the giant attacks first");
    }

    @Test
    public void rule6KeepsTheManaForSyntheticDestiny() {
        final SpellAbility jace = of(commander(ZoneType.Command));
        lands(2);
        addCardToZone("Synthetic Destiny", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, jace), Advice.PLAY);
        for (int i = 0; i < 3; i++) {
            token(SOLDIER, ai);
        }
        Assert.assertEquals(behavior.judge(ai, jace), Advice.HOLD);
        final Card giant = creature("Archon of Cruelty", ai);
        Assert.assertEquals(behavior.judge(ai, jace), Advice.PLAY, "a giant to keep");
        game.getAction().exile(giant, null, null);
        Assert.assertEquals(behavior.judge(ai, jace), Advice.HOLD);
        lands(1);
        Assert.assertEquals(behavior.judge(ai, jace), Advice.PLAY, "mana for both");
    }

    @Test
    public void rule7LandsDoNotTakeTheManaForACreature() {
        lands(1);
        final SpellAbility bird = ability(addCard("Restless Anchorage", ai), ApiType.Animate);
        phase(PhaseType.COMBAT_BEGIN);
        Assert.assertEquals(behavior.judge(ai, bird), Advice.NONE);
        spell("Kasmina, Enigmatic Mentor");
        Assert.assertEquals(behavior.judge(ai, bird), Advice.HOLD);
        lands(1);
        Assert.assertEquals(behavior.judge(ai, bird), Advice.NONE);
    }

    @Test
    public void rule8DiscardsWhatWeCannotCast() {
        lands(1);
        final Card wipe = addCardToZone("Ruinous Ultimatum", ai, ZoneType.Hand);
        final Card mammoth = addCardToZone("Rampaging War Mammoth", ai, ZoneType.Hand);
        final Card land = addCardToZone("Island", ai, ZoneType.Hand);
        final CardCollection hand = new CardCollection(List.of(wipe, mammoth, land));
        Assert.assertEquals(behavior.discard(ai, hand, null), mammoth);
        lands(1);
        Assert.assertNull(behavior.discard(ai, hand, null), "we can cast it soon");
    }

    @Test
    public void rule4TokensThenTheTrade() {
        jace(4);
        final Card elspeth = walker("Elspeth, Sun's Champion", 4);
        Assert.assertEquals(played(), "Elspeth, Sun's Champion");
        elspeth.addPlaneswalkerAbilityActivated();
        token(SOLDIER, ai);
        Assert.assertEquals(played(), JACE);
    }

    @Test
    public void rule4JaceWaitsForAToken() {
        final Card jace = jace(4);
        Assert.assertEquals(wanted(jace), ApiType.Draw);
        lands(2);
        spell("Elspeth, Sun's Champion");
        Assert.assertNull(wanted(jace));
        phase(PhaseType.MAIN2);
        Assert.assertEquals(wanted(jace), ApiType.Draw);
    }

    @Test
    public void rule4WhirlwindGoesFirst() {
        commander(ZoneType.Command);
        lands(3);
        spell("Whirlwind of Thought");
        spell("Azorius Signet");
        Assert.assertEquals(played(), "Whirlwind of Thought");
    }

    @Test
    public void rule5CreaturesBeforeCombatForTheirHaste() {
        lands(3);
        final SpellAbility fiend = spell("Archfiend of Despair");
        Assert.assertEquals(behavior.judge(ai, fiend), Advice.NONE);
        walker(PlaneswalkerCards.UNRELENTING, 5);
        Assert.assertEquals(behavior.judge(ai, fiend), Advice.PLAY);
        Assert.assertEquals(played(), "Archfiend of Despair");
    }

    @Test
    public void rule8GiantsGoBack() {
        lands(1);
        final SpellAbility storm = spell("Brainstorm");
        final Card mammoth = addCardToZone("Rampaging War Mammoth", ai, ZoneType.Hand);
        final Card archon = addCardToZone("Archon of Cruelty", ai, ZoneType.Hand);
        final Card wastes = addCardToZone("Secure the Wastes", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.choose(ai, storm.getSubAbility(), List.of(mammoth, archon, wastes)), archon, "the most expensive");
        Assert.assertEquals(behavior.judge(ai, storm), Advice.NONE);
        jace(4);
        token(SOLDIER, ai);
        Assert.assertEquals(behavior.judge(ai, storm), Advice.PLAY);
        Assert.assertEquals(CardBehavior.choose(ai, storm.getSubAbility(), List.of(mammoth, archon, wastes)), archon, "Jace finds it");
        Assert.assertEquals(played(), "Brainstorm");
    }

    @Test
    public void rule8LandsWeDoNotNeed() {
        lands(2);
        final SpellAbility draw = ability(jace(4), ApiType.Draw).getSubAbility();
        final Card one = addCardToZone("Island", ai, ZoneType.Hand);
        final Card two = addCardToZone("Swamp", ai, ZoneType.Hand);
        final Card path = addCardToZone("Path to Exile", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.choose(ai, draw, List.of(one, path, two)), two);
    }

    @Test
    public void rule10GiantsAttackAndTokensStayHome() {
        final Card fiend = creature("Archfiend of Despair", ai);
        final Card soldier = token(SOLDIER, ai);
        Assert.assertEquals(behavior.attacks(ai, fiend, first, new Combat(ai)), Boolean.TRUE);
        Assert.assertNull(behavior.attacks(ai, soldier, first, new Combat(ai)));
        jace(4);
        Assert.assertEquals(behavior.attacks(ai, soldier, first, new Combat(ai)), Boolean.FALSE);
        creature("Serra Angel", second);
        ai.setLife(9, null);
        Assert.assertNull(behavior.attacks(ai, fiend, first, new Combat(ai)), "needed against the Angel");
        Assert.assertEquals(behavior.attacks(ai, creature("Niv-Mizzet, Ghost Counsel", ai), first, new Combat(ai)), Boolean.FALSE);
    }

    @Test
    public void darksteelAngelKeepsUsAlive() {
        final Card angel = creature("Darksteel Angel", ai);
        final Card staff = addCard(PlaneswalkerCards.STAFF, ai);
        ai.setLife(5, null);
        Assert.assertEquals(PlaneswalkerCards.keptByWanderer(ai, List.of(angel, creature("Archon of Cruelty", ai))), angel);
        ai.getCreaturesInPlay().stream().filter(c -> !c.equals(angel)).findFirst().ifPresent(c -> game.getAction().exile(c, null, null));
        Assert.assertEquals(CardBehavior.judge(ai, ability(staff, ApiType.ChangeZone)), Advice.HOLD);
        token(SOLDIER, ai);
        token(SOLDIER, ai);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, spell("Mass Polymorph")), Advice.HOLD);
    }

    @Test
    public void rule4TheCoupMakesTheTokenForJace() {
        final Card jace = jace(4);
        lands(1);
        addCard("Plains", ai);
        addCard("Plains", ai);
        spell("Martial Coup");
        Assert.assertNull(wanted(jace));
        Assert.assertEquals(played(), "Martial Coup");
    }

    @Test
    public void rule4InstantTokensForJace() {
        lands(1);
        addCard("Plains", ai);
        spell("Secure the Wastes");
        Assert.assertEquals(played(), "", "at the end of their turn");
        final Card jace = jace(4);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(played(), "Secure the Wastes");
        jace.setCounters(CounterEnumType.LOYALTY, 3);
        Assert.assertEquals(played(), JACE, "he can't stay");
        jace.setCounters(CounterEnumType.LOYALTY, 4);
        addCard("Kher Keep", ai);
        Assert.assertEquals(played(), "Kher Keep", "the cheapest token");
        token(SOLDIER, ai);
        Assert.assertEquals(played(), JACE);
    }

    @Test
    public void rule8KeepsWhatWeCanCastNextTurn() {
        lands(1);
        addCard("Island", ai);
        final Card niv = addCardToZone("Niv-Mizzet, Ghost Counsel", ai, ZoneType.Hand);
        final Card path = addCardToZone("Path to Exile", ai, ZoneType.Hand);
        ai.getLandsInPlay().forEach(c -> c.setTapped(true));
        Assert.assertNull(behavior.discard(ai, new CardCollection(List.of(niv, path)), null));
    }

    @Test
    public void rule9KeepsCardsInTheLibrary() {
        final Card memnarch = creature("Memnarch, the Warden", ai);
        final SpellAbility rock = spell("Azorius Signet");
        addCard("Whirlwind of Thought", ai);
        Assert.assertEquals(behavior.judge(ai, rock), Advice.NONE);
        Assert.assertEquals(behavior.attacks(ai, memnarch, first, new Combat(ai)), Boolean.TRUE);
        final List<Card> library = List.copyOf(ai.getCardsIn(ZoneType.Library));
        library.subList(0, library.size() - 17).forEach(c -> game.getAction().exile(c, null, null));
        Assert.assertEquals(behavior.judge(ai, rock), Advice.NONE, "17 cards, and Memnarch is an artifact");
        addCard("Mind Stone", ai);
        Assert.assertEquals(behavior.judge(ai, rock), Advice.HOLD, "he draws two");
        library.subList(library.size() - 17, library.size() - 5).forEach(c -> game.getAction().exile(c, null, null));
        Assert.assertEquals(behavior.judge(ai, rock), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, spell("Archfiend of Despair")), Advice.NONE);
        Assert.assertEquals(behavior.attacks(ai, memnarch, first, new Combat(ai)), Boolean.FALSE);
        first.setLife(1, null);
        final Combat combat = new Combat(ai);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, combat);
        Assert.assertFalse(combat.isAttacking(memnarch), "not for a knockout either");
        Assert.assertNull(wanted(walker("Kasmina, Enigmatic Mentor", 3)));
    }

    @Test
    public void rule11WhoIsAttackedFirst() {
        creature("Archfiend of Despair", ai);
        theirBoard();
        first.setLife(5, null);
        creature("Craw Wurm", second);
        Assert.assertEquals(behavior.defender(ai), second, "the threat");
        first.getCreaturesInPlay().forEach(c -> c.setTapped(true));
        Assert.assertEquals(behavior.defender(ai), first, "a knockout");
    }

    // Trading creatures

    @Test
    public void jaceTradesTheLeast() {
        final Card jace = jace(4);
        final Card soldier = token(SOLDIER, ai);
        token("cadet", ai);
        creature("Archon of Cruelty", ai);
        final SpellAbility trade = ability(jace, ApiType.ChangeZone);
        Assert.assertEquals(wanted(jace), ApiType.ChangeZone);
        Assert.assertEquals(trade.getTargetCard(), soldier);
        jace.setCounters(CounterEnumType.LOYALTY, 3);
        Assert.assertEquals(wanted(jace), ApiType.Draw, "it would cost us Jace");
    }

    @Test
    public void jaceGivesHisLastLoyaltyForTheFirstGiant() {
        final Card jace = jace(3);
        token(SOLDIER, ai);
        Assert.assertEquals(wanted(jace), ApiType.ChangeZone);
    }

    @Test
    public void jaceDrawsWithAFullHand() {
        final Card jace = jace(4);
        for (int i = 0; i < 8; i++) {
            addCardToZone("Despark", ai, ZoneType.Hand);
        }
        Assert.assertEquals(wanted(jace), ApiType.Draw);
        creature("Archon of Cruelty", ai);
        Assert.assertEquals(wanted(jace), ApiType.Draw, "nothing to trade");
        Assert.assertEquals(played(), JACE);
    }

    @Test
    public void aSpentJaceTokenIsTraded() {
        final Card jace = jace(4);
        final Card token = jaceToken(5);
        Assert.assertEquals(wanted(jace), ApiType.Draw);
        token.setCounters(CounterEnumType.LOYALTY, 2);
        Assert.assertEquals(wanted(jace), ApiType.ChangeZone);
        Assert.assertEquals(ability(jace, ApiType.ChangeZone).getTargetCard(), token);
    }

    @Test
    public void staffEchoAndPolymorph() {
        lands(2);
        final Card staff = addCard(PlaneswalkerCards.STAFF, ai);
        final Card echo = addCard(PlaneswalkerCards.ECHO, ai);
        final SpellAbility polymorph = spell("Polymorph");
        final List<SpellAbility> all = List.of(ability(staff, ApiType.ChangeZone), ability(echo, ApiType.ChangeZone), polymorph);
        creature("Craw Wurm", first);
        all.forEach(sa -> Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "only one of theirs"));
        final Card soldier = token(SOLDIER, ai);
        for (final SpellAbility sa : all) {
            Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
            Assert.assertEquals(sa.getTargetCard(), soldier);
        }
        Assert.assertTrue(List.of(PlaneswalkerCards.STAFF, PlaneswalkerCards.ECHO).contains(played()), "Forge would never play them");
    }

    @Test
    public void theStaffReallyFindsAGiant() {
        final SpellAbility staff = ability(addCard(PlaneswalkerCards.STAFF, ai), ApiType.ChangeZone);
        token(SOLDIER, ai);
        Assert.assertEquals(CardBehavior.judge(ai, staff), Advice.PLAY);
        staff.resolve();
        staff.getSubAbility().resolve();
        Assert.assertEquals(ai.getCreaturesInPlay().size() - (int) ai.getCreaturesInPlay().stream().filter(Card::isToken).count(), 1);
    }

    @Test
    public void massPolymorphAfterCombat() {
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(new DeckBehavior() { });
        final SpellAbility mass = spell("Mass Polymorph");
        lands(2);
        phase(PhaseType.MAIN2);
        token(SOLDIER, ai);
        Assert.assertEquals(CardBehavior.judge(ai, mass), Advice.HOLD, "only one");
        token(SOLDIER, ai);
        Assert.assertEquals(played(), "Mass Polymorph");
        phase(PhaseType.MAIN1);
        Assert.assertEquals(CardBehavior.judge(ai, mass), Advice.HOLD);
        phase(PhaseType.MAIN2);
        creature("Archon of Cruelty", ai);
        creature("Archfiend of Despair", ai);
        for (final Card c : List.copyOf(ai.getCreaturesInPlay())) {
            if (c.isToken()) {
                game.getAction().exile(c, null, null);
            }
        }
        Assert.assertEquals(CardBehavior.judge(ai, mass), Advice.HOLD, "we have giants already");
    }

    @Test
    public void syntheticDestinyInTheTurnBeforeOurs() {
        final SpellAbility destiny = spell("Synthetic Destiny");
        token(SOLDIER, ai);
        token(SOLDIER, ai);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, destiny), Advice.HOLD);
        before(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, destiny), Advice.PLAY);
        before(PhaseType.END_OF_TURN);
        Assert.assertEquals(CardBehavior.judge(ai, destiny), Advice.HOLD, "too late for this end step");
    }

    @Test
    public void answersToABoardWipe() {
        final SpellAbility destiny = spell("Synthetic Destiny");
        final SpellAbility crescendo = spell("Grand Crescendo");
        lands(1);
        creature("Archon of Cruelty", ai);
        before(PhaseType.MAIN1);
        Assert.assertEquals(CardBehavior.judge(ai, crescendo), Advice.HOLD);
        final SpellAbility wrath = addCardToZone("Wrath of God", before(), ZoneType.Hand).getFirstSpellAbility();
        wrath.setActivatingPlayer(before());
        game.getStack().add(wrath);
        Assert.assertEquals(CardBehavior.judge(ai, crescendo), Advice.PLAY);
        Assert.assertEquals(CardBehavior.judge(ai, destiny), Advice.PLAY);
    }

    // Planeswalkers

    @Test
    public void jaceTokenDrawsCards() {
        final Card token = jaceToken(5);
        Assert.assertEquals(wanted(token), ApiType.Draw);
        token.setCounters(CounterEnumType.LOYALTY, 2);
        Assert.assertEquals(wanted(token), ApiType.Surveil);
        addCard("Way of the Pyromancer", ai);
        Assert.assertEquals(wanted(token), ApiType.Mana);
    }

    @Test
    public void jaceTokenMakesABeast() {
        final Card token = jaceToken(5);
        final Card soldier = token(SOLDIER, ai);
        final Card giant = creature("Archon of Cruelty", ai);
        addCard("Way of the Deathbringer", ai);
        Assert.assertEquals(wanted(token), ApiType.Token);
        final SpellAbility beast = ability(token, ApiType.Token);
        Assert.assertEquals(CardBehavior.sacrifice(ai, beast), soldier);
        Assert.assertTrue(giant.isInPlay());
        jace(1);
        Assert.assertEquals(wanted(token), ApiType.Draw, "Jace makes more of it");
    }

    @Test
    public void ajaniSteadfast() {
        final Card ajani = walker("Ajani Steadfast", 4);
        Assert.assertEquals(wanted(ajani), ApiType.Pump, "also without a creature");
        final Card giant = creature("Archon of Cruelty", ai);
        Assert.assertEquals(wanted(ajani), ApiType.Pump);
        Assert.assertEquals(ability(ajani, ApiType.Pump).getTargetCard(), giant);
        for (int i = 0; i < 3; i++) {
            token(SOLDIER, ai);
        }
        Assert.assertEquals(wanted(ajani), ApiType.PutCounterAll);
        ajani.setCounters(CounterEnumType.LOYALTY, 7);
        Assert.assertEquals(wanted(ajani), ApiType.Effect);
    }

    @Test
    public void ajaniUnrelenting() {
        final Card ajani = walker(PlaneswalkerCards.UNRELENTING, 5);
        for (final String n : List.of("Ruinous Ultimatum", "Island", "Despark")) {
            addCardToZone(n, ai, ZoneType.Hand);
        }
        Assert.assertEquals(wanted(ajani), ApiType.PumpAll);
        for (int i = 0; i < 4; i++) {
            token(SOLDIER, ai);
        }
        Assert.assertEquals(wanted(ajani), ApiType.PumpAll, "our hand is worth as much");
        token(SOLDIER, ai);
        Assert.assertEquals(wanted(ajani), ApiType.Discard);
        theirBoard();
        Assert.assertEquals(wanted(ajani), ApiType.DamageAll);
        creature("Tamiyo, Upriser Crowned", ai);
        creature("Dack Fayden, Helping Hand", ai);
        creature("Venser, Fervent Forger", ai);
        creature("Hill Giant", ai);
        creature("Hill Giant", ai);
        Assert.assertNotEquals(wanted(ajani), ApiType.DamageAll, "it would cost us as much");
    }

    @Test
    public void chandra() {
        final Card chandra = walker("Chandra, Torch of Defiance", 4);
        Assert.assertEquals(wanted(chandra), ApiType.Dig);
        lands(1);
        spell("Elspeth, Sun's Champion");
        Assert.assertEquals(wanted(chandra), ApiType.Mana, "six mana");
        final Card angel = creature("Baneslayer Angel", first);
        Assert.assertNotEquals(wanted(chandra), ApiType.DealDamage, "she survives it");
        angel.setDamage(2);
        Assert.assertEquals(wanted(chandra), ApiType.DealDamage);
        chandra.setCounters(CounterEnumType.LOYALTY, 7);
        Assert.assertEquals(wanted(chandra), ApiType.Effect);
    }

    @Test
    public void elspeth() {
        final Card elspeth = walker("Elspeth, Sun's Champion", 4);
        Assert.assertEquals(wanted(elspeth), ApiType.Token);
        creature("Craw Wurm", first);
        Assert.assertEquals(wanted(elspeth), ApiType.Token, "only one");
        creature("Craw Wurm", second);
        Assert.assertEquals(wanted(elspeth), ApiType.DestroyAll);
        creature("Archfiend of Despair", ai);
        Assert.assertEquals(wanted(elspeth), ApiType.Token, "it would cost us a giant");
    }

    @Test
    public void garruk() {
        final Card garruk = walker("Garruk, Veiled Butcher", 5);
        Assert.assertEquals(wanted(garruk), ApiType.Pump, "nobody has anything");
        for (int i = 0; i < 2; i++) {
            addCardToZone("Island", first, ZoneType.Hand);
            addCardToZone("Island", second, ZoneType.Hand);
        }
        Assert.assertEquals(wanted(garruk), ApiType.Discard);
        theirBoard();
        Assert.assertEquals(wanted(garruk), ApiType.Sacrifice);
        creature("Archfiend of Despair", ai);
        Assert.assertEquals(wanted(garruk), ApiType.Discard, "not our giant");
        token(SOLDIER, ai);
        Assert.assertEquals(wanted(garruk), ApiType.Sacrifice);
    }

    @Test
    public void teferiUntapsWhenItHelps() {
        final Card teferi = walker(PlaneswalkerCards.TEFERI, 5);
        lands(1);
        Assert.assertNull(wanted(teferi), "nothing is tapped");
        ai.getLandsInPlay().forEach(c -> c.setTapped(true));
        Assert.assertNull(wanted(teferi), "nothing to cast");
        spell("Chandra, Torch of Defiance");
        Assert.assertEquals(wanted(teferi), ApiType.Untap);
        Assert.assertEquals(ability(teferi, ApiType.Untap).getTargets().size(), 4);
        ai.getLandsInPlay().forEach(c -> c.setTapped(false));
        phase(PhaseType.MAIN2);
        Assert.assertEquals(wanted(teferi), ApiType.Dig);
    }

    @Test
    public void theEternalWanderer() {
        final Card wanderer = walker(PlaneswalkerCards.WANDERER, 5);
        Assert.assertEquals(wanted(wanderer), ApiType.Token);
        theirBoard();
        final Card wurm = creature("Craw Wurm", second);
        Assert.assertEquals(wanted(wanderer), ApiType.RepeatEach);
        final SpellAbility keep = ability(wanderer, ApiType.RepeatEach).getAdditionalAbility("RepeatSubAbility");
        Assert.assertEquals(CardBehavior.choose(ai, keep, second.getCreaturesInPlay()).getName(), "Hill Giant", "they keep the worst");
        Assert.assertTrue(wurm.isInPlay());
        final Card giant = creature("Archfiend of Despair", ai);
        token(SOLDIER, ai);
        Assert.assertEquals(CardBehavior.choose(ai, keep, ai.getCreaturesInPlay()), giant, "we keep the best");
        Assert.assertEquals(wanted(wanderer), ApiType.RepeatEach);
        creature("Archon of Cruelty", ai);
        Assert.assertEquals(wanted(wanderer), ApiType.Token);
    }

    @Test
    public void vraska() {
        final Card vraska = walker("Vraska, Betrayal's Sting", 6);
        Assert.assertEquals(wanted(vraska), ApiType.Draw);
        final Card angel = creature("Baneslayer Angel", first);
        Assert.assertEquals(wanted(vraska), ApiType.Animate);
        Assert.assertEquals(ability(vraska, ApiType.Animate).getTargetCard(), angel);
        vraska.setCounters(CounterEnumType.LOYALTY, 9);
        Assert.assertEquals(wanted(vraska), ApiType.Poison);
        Assert.assertEquals(ability(vraska, ApiType.Poison).getTargets().size(), 1);
        first.setPoisonCounters(9, ai);
        second.setPoisonCounters(9, ai);
        Assert.assertNotEquals(wanted(vraska), ApiType.Poison);
    }

    @Test
    public void kasmina() {
        final Card kasmina = walker("Kasmina, Enigmatic Mentor", 3);
        Assert.assertEquals(wanted(kasmina), ApiType.Token);
        kasmina.setCounters(CounterEnumType.LOYALTY, 1);
        Assert.assertNull(wanted(kasmina));
    }

    // Tokens and big spells

    @Test
    public void martialCoup() {
        final SpellAbility coup = spell("Martial Coup");
        lands(2);
        Assert.assertEquals(CardBehavior.judge(ai, coup), Advice.HOLD);
        addCardToZone("Mass Polymorph", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, coup), Advice.PLAY);
        Assert.assertEquals(coup.getXManaCostPaid(), Integer.valueOf(4), "without destroying everything");
        theirBoard();
        Assert.assertEquals(CardBehavior.judge(ai, coup), Advice.PLAY);
        Assert.assertEquals(coup.getXManaCostPaid(), Integer.valueOf(6));
    }

    @Test
    public void tokensAtTheEndOfTheirTurn() {
        final SpellAbility wastes = spell("Secure the Wastes");
        final SpellAbility crescendo = spell("Grand Crescendo");
        lands(1);
        before(PhaseType.END_OF_TURN);
        Assert.assertEquals(CardBehavior.judge(ai, wastes), Advice.HOLD, "only 3");
        addCard("Proteus Staff", ai);
        addCard("Plains", ai);
        Assert.assertEquals(CardBehavior.judge(ai, wastes), Advice.PLAY);
        Assert.assertEquals(CardBehavior.judge(ai, crescendo), Advice.PLAY);
        phase(PhaseType.MAIN1);
        Assert.assertEquals(CardBehavior.judge(ai, wastes), Advice.HOLD);
    }

    @Test
    public void unitedFront() {
        final SpellAbility front = spell("United Front");
        lands(1);
        addCard("Plains", ai);
        Assert.assertEquals(CardBehavior.judge(ai, front), Advice.HOLD);
        for (int i = 0; i < 3; i++) {
            token(SOLDIER, ai);
        }
        Assert.assertEquals(CardBehavior.judge(ai, front), Advice.PLAY);
        spell("Garruk, Veiled Butcher");
        lands(1);
        Assert.assertEquals(CardBehavior.judge(ai, front), Advice.HOLD, "Garruk first");
    }

    @Test
    public void sharkTyphoon() {
        final Card typhoon = addCardToZone("Shark Typhoon", ai, ZoneType.Hand);
        final SpellAbility cycle = typhoon.getSpellAbilities().stream().filter(SpellAbility::isCycling).findFirst()
                .orElseGet(() -> typhoon.getAllPossibleAbilities(ai, false).stream().filter(SpellAbility::isCycling).findFirst().orElseThrow());
        cycle.setActivatingPlayer(ai);
        lands(1);
        before(PhaseType.END_OF_TURN);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.HOLD, "only 2");
        addCard("Island", ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.PLAY);
        addCard("Island", ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.HOLD, "we can cast it");
    }

    @Test
    public void returnToTheLightRealms() {
        final SpellAbility realms = spell("Return to the Light Realms");
        addCardToZone("Archon of Cruelty", ai, ZoneType.Graveyard);
        Assert.assertEquals(CardBehavior.judge(ai, realms), Advice.HOLD);
        addCardToZone("Elspeth, Sun's Champion", ai, ZoneType.Graveyard);
        Assert.assertEquals(CardBehavior.judge(ai, realms), Advice.PLAY);
    }

    @Test
    public void dackNeedsTwoOpponents() {
        final SpellAbility dack = spell("Dack Fayden, Helping Hand");
        Assert.assertEquals(CardBehavior.judge(ai, dack), Advice.NONE);
        second.loseConditionMet(forge.game.player.GameLossReason.Conceded, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(CardBehavior.judge(ai, dack), Advice.HOLD);
    }

    @Test
    public void jacesMachinationsAndRipples() {
        final SpellAbility machinations = spell("Jace's Machinations");
        final SpellAbility ripples = spell("Ripples of Potential");
        walker("Kasmina, Enigmatic Mentor", 3);
        phase(PhaseType.END_OF_TURN);
        Assert.assertEquals(CardBehavior.judge(ai, ripples), Advice.HOLD);
        walker("Elspeth, Sun's Champion", 3);
        Assert.assertEquals(CardBehavior.judge(ai, ripples), Advice.PLAY);
        Assert.assertEquals(CardBehavior.judge(ai, machinations), Advice.HOLD);
        before(PhaseType.END_OF_TURN);
        Assert.assertEquals(CardBehavior.judge(ai, ripples), Advice.HOLD);
        Assert.assertEquals(CardBehavior.judge(ai, machinations), Advice.PLAY);
    }

    @Test
    public void theDeckGoesBeforeTheCards() {
        final Card jace = jace(4);
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.HOLD;
            }
        });
        Assert.assertNull(wanted(jace));
    }

    @Test
    public void neverCrashed() {
        jace(4);
        lands(4);
        theirBoard();
        for (final String n : List.of("Elspeth, Sun's Champion", PlaneswalkerCards.TEFERI, PlaneswalkerCards.WANDERER, "Vraska, Betrayal's Sting", "Garruk, Veiled Butcher")) {
            walker(n, 5);
        }
        for (final String n : List.of("Archon of Cruelty", "Dack Fayden, Helping Hand", "Proteus Staff", "Skrelv's Hive", "Identity Echo", "Way of the Pyromancer")) {
            creature(n, ai);
        }
        for (final String n : List.of("Mass Polymorph", "Synthetic Destiny", "Brainsurge", "Ruinous Ultimatum", "Ajani Unrelenting", "Venser, Fervent Forger")) {
            spell(n);
        }
        game.getAction().checkStateEffects(true);
        ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, new Combat(ai));
        Assert.assertEquals(behavior.getFailures(), 0);
        Assert.assertEquals(((LobbyPlayerAi) ai.getLobbyPlayer()).getCardBehavior().getFailures(), 0);
    }
}
