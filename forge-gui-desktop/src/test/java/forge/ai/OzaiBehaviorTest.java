package forge.ai;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.card.mana.ManaAtom;
import forge.game.Game;
import forge.game.GameType;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.mana.Mana;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link OzaiBehavior}, by number. */
public class OzaiBehaviorTest extends PodAITest {
    private static final String OZAI = "Ozai, the Phoenix King";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private OzaiBehavior behavior;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new OzaiBehavior();
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(behavior);
        lobby.setCardBehavior(new CardBehavior());
        lobby.setTableBehavior(TableBehavior.ALL);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> fillLibrary(p, 40));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private Card ozai() {
        final Card c = creature(OZAI, ai);
        c.setCommander(true);
        ai.addCommander(c);
        return c;
    }

    private Card ozaiWaiting() {
        final Card c = addCardToZone(OZAI, ai, ZoneType.Command);
        c.setCommander(true);
        ai.addCommander(c);
        return c;
    }

    private void lands(final int swamps, final int mountains) {
        addCards("Swamp", swamps, ai);
        addCards("Mountain", mountains, ai);
    }

    private void floating(final int amount) {
        final Card source = addCard("Commander's Sphere", ai);
        source.setTapped(true);
        for (int i = 0; i < amount; i++) {
            ai.getManaPool().addMana(new Mana((byte) ManaAtom.RED, source, null, ai));
        }
        game.getAction().checkStateEffects(true);
    }

    private SpellAbility of(final Card c) {
        final SpellAbility sa = c.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility spell(final String name) {
        return of(addCardToZone(name, ai, ZoneType.Hand));
    }

    private SpellAbility mana(final String land) {
        final SpellAbility sa = ai.getLandsInPlay().stream().filter(c -> c.getName().equals(land)).findFirst().orElseThrow().getManaAbilities().get(0);
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility ability(final Card c, final ApiType api) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private Combat attack(final PhaseType step, final Player defender, final Card... attackers) {
        game.getPhaseHandler().devModeSet(step, ai);
        final Combat combat = new Combat(ai);
        for (final Card c : attackers) {
            combat.addAttacker(c, defender);
        }
        game.getPhaseHandler().setCombat(combat);
        return combat;
    }

    private void main2() {
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
    }

    private SpellAbility chosen() {
        game.getAction().checkStateEffects(true);
        final java.util.List<SpellAbility> all = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        return all == null || all.isEmpty() ? null : all.get(0);
    }

    @Test
    public void rule1OzaiFirst() {
        final SpellAbility ozai = of(ozaiWaiting());
        lands(3, 3);
        Assert.assertEquals(behavior.judge(ai, ozai), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, ozai) > behavior.priority(ai, spell("Zuko, Exiled Prince")));
        Assert.assertTrue(behavior.priority(ai, spell("Cursed Mirror")) < behavior.priority(ai, ozai), "that would delay him");
        Assert.assertEquals(chosen().getHostCard().getName(), OZAI);
        lands(1, 1);
        Assert.assertEquals(behavior.priority(ai, spell("Arcane Signet")), 0, "mana for both: the table behavior puts it first");
        for (int i = 0; i < 3; i++) {
            ai.incCommanderCast(ozai.getHostCard());
        }
        Assert.assertTrue(behavior.priority(ai, ozai) < 0, "he costs 12");
    }

    @Test
    public void rule2AttacksWhenHeWillFly() {
        final Card ozai = ozai();
        for (int i = 0; i < 3; i++) {
            creature("Craw Wurm", first);
        }
        final Combat combat = new Combat(ai);
        Assert.assertNull(behavior.attacks(ai, ozai, first, combat), "only four mana");
        lands(0, 2);
        Assert.assertEquals(behavior.attacks(ai, ozai, first, combat), Boolean.TRUE);
        Assert.assertTrue(behavior.leavesHome(ai, ozai, combat));
        ai.setLife(14, null);
        Assert.assertNull(behavior.attacks(ai, ozai, first, combat), "needed at home");
        Assert.assertFalse(behavior.leavesHome(ai, ozai, combat));
    }

    private Combat declared() {
        game.getAction().checkStateEffects(true);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, ai);
        final Combat combat = new Combat(ai);
        game.getPhaseHandler().setCombat(combat);
        new AiAttackController(ai).declareAttackers(combat);
        return combat;
    }

    @Test
    public void rule2WhenAttackersAreChosen() {
        final Card ozai = ozai();
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        creature("Craw Wurm", second);
        Assert.assertTrue(declared().getAttackers().isEmpty(), "only four mana");
        lands(0, 2);
        Assert.assertTrue(declared().isAttacking(ozai), "the mana of this attack counts");
    }

    @Test
    public void rule3PlayerBehindPlaneswalkers() {
        final Card ozai = ozai();
        creature("Craw Wurm", second);
        addCard("Ajani Unrelenting", first).setCounters(forge.game.card.CounterEnumType.LOYALTY, 4);
        Assert.assertEquals(declared().getDefenderByAttacker(ozai), first);
        final Card jace = addCard("Jace, Multiverse Architect", first);
        jace.setCounters(forge.game.card.CounterEnumType.LOYALTY, 9);
        final SpellAbility closed = jace.getTriggers().get(0).ensureAbility();
        closed.setActivatingPlayer(first);
        closed.setTriggeringObject(forge.game.ability.AbilityKey.Player, ai);
        forge.game.ability.AbilityUtils.resolve(closed);
        game.getAction().checkStateEffects(true);
        Assert.assertFalse(forge.game.combat.CombatUtil.canAttack(ozai, jace));
        Assert.assertEquals(declared().getDefenderByAttacker(ozai), first);
    }

    @Test
    public void rule3WhenEveryoneCanBlockHim() {
        final Card ozai = ozai();
        lands(0, 6);
        creature("Wind Drake", first);
        creature("Wind Drake", second);
        second.addCommanderDamage(ozai, 7);
        Assert.assertEquals(behavior.defender(ai), second);
    }

    @Test
    public void rule2StaysHomeOnlyWhenThatHelps() {
        final Card ozai = ozai();
        lands(0, 2);
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", first);
        }
        ai.setLife(40, null);
        final Combat combat = new Combat(ai);
        Assert.assertEquals(behavior.attacks(ai, ozai, first, combat), Boolean.TRUE);
        ai.setLife(36, null);
        Assert.assertEquals(behavior.attacks(ai, ozai, first, combat), Boolean.TRUE, "24 or 18 makes little difference");
        ai.setLife(24, null);
        Assert.assertNull(behavior.attacks(ai, ozai, first, combat), "that would kill us");
    }

    @Test
    public void rule2TapsAfterAttacking() {
        final Card ozai = ozai();
        lands(1, 4);
        Assert.assertEquals(behavior.judge(ai, mana("Mountain")), Advice.NONE);
        attack(PhaseType.COMBAT_DECLARE_ATTACKERS, first, ozai);
        floating(4);
        Assert.assertEquals(behavior.judge(ai, mana("Mountain")), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, mana("Mountain")) > behavior.priority(ai, mana("Swamp")));
        final SpellAbility sa = chosen();
        Assert.assertNotNull(sa);
        Assert.assertEquals(sa.getHostCard().getName(), "Mountain");
        floating(2);
        Assert.assertTrue(ozai.hasKeyword(forge.game.keyword.Keyword.INDESTRUCTIBLE));
        Assert.assertEquals(behavior.judge(ai, mana("Mountain")), Advice.NONE, "six is enough");
    }

    @Test
    public void rule3CommanderDamageFirst() {
        final Card ozai = ozai();
        lands(0, 2);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        second.addCommanderDamage(ozai, 7);
        Assert.assertEquals(behavior.defender(ai), second);
        first.setLife(7, null);
        Assert.assertEquals(behavior.defender(ai), first, "he knocks this one out");
        creature("Wind Drake", first);
        creature("Wind Drake", first);
        Assert.assertEquals(behavior.defender(ai), second, "flying blockers");
    }

    @Test
    public void rule3NoPlaneswalkers() {
        final Card ozai = ozai();
        lands(0, 2);
        final Card jace = addCard("Jace, Multiverse Architect", first);
        Assert.assertEquals(behavior.attacks(ai, ozai, jace, new Combat(ai)), Boolean.FALSE);
        Assert.assertNull(behavior.attacks(ai, creature("Fire Sages", ai), jace, new Combat(ai)));
    }

    @Test
    public void rule4BanksAtTheEndOfTheTurn() {
        lands(1, 1);
        creature("Electro, Assaulting Battery", ai);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, ai);
        Assert.assertEquals(behavior.judge(ai, mana("Mountain")), Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, first);
        Assert.assertEquals(behavior.judge(ai, mana("Mountain")), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, mana("Swamp")), Advice.NONE);
        ozai();
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, ai);
        Assert.assertEquals(behavior.judge(ai, mana("Swamp")), Advice.PLAY);
        Assert.assertTrue(chosen().isManaAbility());
    }

    @Test
    public void rule5KeepsWhatOzaiNeeds() {
        ozai();
        lands(2, 2);
        final SpellAbility conquest = spell("Fire Nation's Conquest");
        Assert.assertEquals(behavior.judge(ai, conquest), Advice.HOLD, "one left, and he makes four");
        main2();
        Assert.assertEquals(behavior.judge(ai, conquest), Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        lands(0, 1);
        Assert.assertEquals(behavior.judge(ai, conquest), Advice.NONE);
    }

    @Test
    public void rule6WaitsForCombat() {
        ozai();
        lands(4, 6);
        final SpellAbility opportunist = spell("Morbid Opportunist");
        Assert.assertEquals(behavior.judge(ai, opportunist), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, spell("Fire Nation's Conquest")), Advice.NONE);
        main2();
        Assert.assertEquals(behavior.judge(ai, opportunist), Advice.NONE);
    }

    @Test
    public void rule7SpendsCombatMana() {
        final Card zuko = creature("Zuko, Exiled Prince", ai);
        final SpellAbility dig = ability(zuko, ApiType.Dig);
        Assert.assertEquals(behavior.judge(ai, dig), Advice.HOLD);
        attack(PhaseType.COMBAT_DECLARE_BLOCKERS, first, zuko);
        Assert.assertEquals(behavior.judge(ai, dig), Advice.HOLD, "no mana");
        floating(3);
        Assert.assertEquals(behavior.judge(ai, dig), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, spell("Solstice Revelations")), Advice.PLAY);
        ozai();
        Assert.assertEquals(behavior.judge(ai, dig), Advice.HOLD, "the mana stays");
    }

    @Test
    public void rule7PumpsWhatGetsThrough() {
        final Card roku = creature("Avatar Roku, Firebender", ai);
        final SpellAbility pump = ability(roku, ApiType.Pump);
        final Combat combat = attack(PhaseType.COMBAT_DECLARE_BLOCKERS, first, roku);
        floating(6);
        combat.setBlocked(roku, true);
        Assert.assertEquals(behavior.judge(ai, pump), Advice.HOLD);
        combat.setBlocked(roku, false);
        Assert.assertEquals(behavior.judge(ai, pump), Advice.PLAY);
        Assert.assertEquals(pump.getTargetCard(), roku);
    }

    @Test
    public void rule8LeftoverMana() {
        final SpellAbility dig = ability(creature("Zuko, Exiled Prince", ai), ApiType.Dig);
        lands(0, 3);
        main2();
        Assert.assertEquals(behavior.judge(ai, dig), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, dig) < 0);
        final SpellAbility warden = ability(creature("Vindictive Warden", ai), ApiType.DealDamage);
        Assert.assertTrue(behavior.priority(ai, dig) > behavior.priority(ai, warden));
        ozai();
        Assert.assertEquals(behavior.judge(ai, dig), Advice.HOLD, "rather six floating");
        lands(0, 3);
        Assert.assertEquals(behavior.judge(ai, dig), Advice.HOLD, "exactly six");
        lands(0, 3);
        Assert.assertEquals(behavior.judge(ai, dig), Advice.PLAY);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, first);
        lands(0, 6);
        Assert.assertEquals(behavior.judge(ai, dig), Advice.HOLD, "not our turn");
    }

    @Test
    public void rule9HallOfEchoes() {
        final Card ozai = ozai();
        final SpellAbility hall = ability(addCard("Hall of Echoes", ai), ApiType.Clone);
        lands(0, 6);
        Assert.assertEquals(behavior.judge(ai, hall), Advice.HOLD, "it could tap itself");
        floating(5);
        Assert.assertEquals(behavior.judge(ai, hall), Advice.PLAY);
        Assert.assertEquals(hall.getTargetCard(), ozai);
        main2();
        Assert.assertEquals(behavior.judge(ai, hall), Advice.HOLD);
    }

    @Test
    public void rule10SozinsComet() {
        final SpellAbility comet = spell("Sozin's Comet");
        lands(0, 7);
        creature("Fire Sages", ai);
        creature("Rough Rhino Cavalry", ai);
        Assert.assertEquals(behavior.judge(ai, comet), Advice.HOLD, "the mana would be lost");
        ozai();
        Assert.assertEquals(behavior.judge(ai, comet), Advice.PLAY);
    }

    @Test
    public void rule10NotWhenOzaiStaysHome() {
        final SpellAbility comet = spell("Sozin's Comet");
        lands(0, 7);
        creature("Rough Rhino Cavalry", ai);
        ozai();
        Assert.assertEquals(behavior.judge(ai, comet), Advice.PLAY);
        for (int i = 0; i < 3; i++) {
            creature("Craw Wurm", first);
        }
        ai.setLife(14, null);
        Assert.assertEquals(behavior.judge(ai, comet), Advice.HOLD, "Ozai stays home");
    }

    @Test
    public void rule11FatedFirepower() {
        final SpellAbility sa = spell("Fated Firepower");
        lands(0, 6);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        creature("Fire Sages", ai);
        creature("Rough Rhino Cavalry", ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(3));
    }

    @Test
    public void rule12WipesSpareOzai() {
        ozai();
        final SpellAbility act = spell("Blasphemous Act");
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", first);
        }
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        lands(4, 5); // it costs 4
        Assert.assertEquals(behavior.judge(ai, mana("Swamp")), Advice.NONE);
        lands(1, 0);
        Assert.assertEquals(behavior.judge(ai, act), Advice.HOLD, "tap first");
        Assert.assertEquals(behavior.judge(ai, mana("Swamp")), Advice.PLAY);
        floating(10);
        Assert.assertEquals(behavior.judge(ai, act), Advice.PLAY);
    }

    @Test
    public void rule12WipesThatTakeOzai() {
        ozai();
        final SpellAbility act = spell("Blasphemous Act");
        lands(3, 3);
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", first);
        }
        Assert.assertEquals(behavior.judge(ai, act), Advice.HOLD);
        for (int i = 0; i < 8; i++) {
            creature("Craw Wurm", second);
        }
        ai.getLandsInPlay().stream().limit(4).forEach(l -> l.setTapped(true));
        Assert.assertEquals(behavior.judge(ai, act), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, act) > 90);
    }

    @Test
    public void rule16EverythingAttacksAfterInsurrection() {
        final Card sages = creature("Fire Sages", ai);
        creature("Craw Wurm", first);
        final Combat combat = new Combat(ai);
        second.setLife(10, null);
        Assert.assertNull(behavior.attacks(ai, sages, first, combat));
        final SpellAbility sa = spell("Insurrection");
        game.getStack().add(sa);
        game.getStack().resolveStack();
        Assert.assertEquals(behavior.attacks(ai, sages, first, combat), Boolean.TRUE);
        Assert.assertTrue(behavior.leavesHome(ai, sages, combat));
        Assert.assertEquals(behavior.defender(ai), second);
    }

    @Test
    public void rule12TheLastAgniKaiKeepsOzaiIndestructible() {
        ozai();
        final SpellAbility fight = spell("The Last Agni Kai");
        creature("Craw Wurm", first);
        floating(6);
        Assert.assertEquals(behavior.judge(ai, fight), Advice.HOLD);
        lands(0, 2);
        Assert.assertEquals(behavior.judge(ai, fight), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, mana("Mountain")), Advice.PLAY, "tap first");
        floating(2);
        Assert.assertEquals(behavior.judge(ai, fight), Advice.NONE);
    }

    @Test
    public void rule17BorrowedCreaturesAttack() {
        final Card goblin = creature("Raging Goblin", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        final SpellAbility sa = spell("Jet's Brainwashing");
        sa.getTargets().add(goblin);
        game.getStack().add(sa);
        goblin.addTempController(ai, game.getNextTimestamp());
        game.getAction().controllerChangeZoneCorrection(goblin);
        final Card ours = ai.getCreaturesInPlay().get(0);
        final Combat combat = new Combat(ai);
        Assert.assertEquals(behavior.attacks(ai, ours, first, combat), Boolean.TRUE);
        Assert.assertTrue(behavior.leavesHome(ai, ours, combat));
        Assert.assertNull(behavior.attacks(ai, creature("Craw Wurm", ai), first, combat));
    }

    @Test
    public void rule5KeepsSixInTheTurnsOfOpponents() {
        final SpellAbility fists = spell("Fists of Flame");
        final SpellAbility conviction = spell("Zuko's Conviction");
        ozai();
        floating(6);
        main2();
        Assert.assertEquals(behavior.judge(ai, fists), Advice.NONE);
        Assert.assertEquals(behavior.judge(ai, conviction), Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.UPKEEP, first);
        Assert.assertEquals(behavior.judge(ai, conviction), Advice.HOLD);
        floating(9);
        Assert.assertEquals(behavior.judge(ai, conviction), Advice.NONE);
        Assert.assertEquals(behavior.judge(ai, fists), Advice.HOLD);
    }

    @Test
    public void rule5DamagedOzaiKeepsSix() {
        final Card ozai = ozai();
        floating(7);
        main2();
        lands(3, 0);
        final SpellAbility sages = spell("Fire Sages");
        Assert.assertEquals(behavior.judge(ai, sages), Advice.NONE);
        ozai.setDamage(7);
        Assert.assertEquals(behavior.judge(ai, sages), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, mana("Swamp")), Advice.PLAY, "tap first");
        floating(1);
        Assert.assertEquals(behavior.judge(ai, sages), Advice.NONE);
    }

    @Test
    public void rule11FatedFirepowerKnocksOut() {
        final Card ozai = ozai();
        lands(0, 19);
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", first);
        }
        ai.setLife(20, null);
        final SpellAbility sa = spell("Fated Firepower");
        Assert.assertNull(behavior.attacks(ai, ozai, second, new Combat(ai)), "he is needed at home");
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(14));
        final Card played = addCard("Fated Firepower", ai);
        played.setCounters(forge.game.card.CounterEnumType.FIRE, 14);
        ai.getLandsInPlay().stream().limit(17).forEach(l -> l.setTapped(true));
        Assert.assertEquals(behavior.attacks(ai, ozai, first, new Combat(ai)), Boolean.TRUE);
    }

    @Test
    public void rule11RokuFinishesWithCommanderDamage() {
        final Card ozai = ozai();
        final Card roku = creature("Avatar Roku, Firebender", ai);
        creature("Craw Wurm", second);
        first.addCommanderDamage(ozai, 9);
        final SpellAbility pump = ability(roku, ApiType.Pump);
        attack(PhaseType.COMBAT_DECLARE_BLOCKERS, first, ozai).setBlocked(ozai, false);
        floating(5);
        Assert.assertEquals(behavior.judge(ai, pump), Advice.HOLD);
        floating(1);
        Assert.assertEquals(behavior.judge(ai, pump), Advice.PLAY);
        Assert.assertEquals(pump.getTargetCard(), ozai);
    }

    @Test
    public void rule14PhyrexianArenaNeedsLife() {
        lands(3, 0);
        main2();
        final SpellAbility arena = spell("Phyrexian Arena");
        Assert.assertEquals(behavior.judge(ai, arena), Advice.NONE);
        ai.setLife(10, null);
        Assert.assertEquals(behavior.judge(ai, arena), Advice.HOLD);
    }

    @Test
    public void rule13HeartlessSummoning() {
        ozaiWaiting();
        final SpellAbility sa = spell("Heartless Summoning");
        lands(1, 1);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        addCardToZone("Fire Sages", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        lands(2, 2);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD, "late");
    }

    @Test
    public void rule14DrawsForLand() {
        final SpellAbility sa = spell("Night's Whisper");
        lands(2, 2);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, sa) > 0);
        addCardToZone("Swamp", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.NONE);
    }

    @Test
    public void rule15Smellerbee() {
        final Card bee = creature("Smellerbee, Rebel Fighter", ai);
        final SpellAbility draw = bee.getTriggers().get(0).ensureAbility();
        draw.setActivatingPlayer(ai);
        attack(PhaseType.COMBAT_DECLARE_ATTACKERS, first, bee);
        Assert.assertEquals(behavior.aimTrigger(ai, draw), Advice.NONE);
        addCardToZone("Swamp", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.aimTrigger(ai, draw), Advice.HOLD);
    }

    @Test
    public void rule3WithoutOzaiWhereAttackersSurvive() {
        creature("Fire Sages", ai);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        second.getCreaturesInPlay().get(0).setTapped(true);
        Assert.assertEquals(behavior.defender(ai), second, "nobody there can block");
        second.getCreaturesInPlay().get(0).setTapped(false);
        Assert.assertNull(behavior.defender(ai), "no attacker survives: Forge chooses");
    }

    @Test
    public void rule7FistsOfFlameWaitsForCombatMana() {
        final Card zuko = creature("Zuko, Exiled Prince", ai);
        lands(0, 2);
        final SpellAbility fists = spell("Fists of Flame");
        Assert.assertEquals(behavior.judge(ai, fists), Advice.HOLD);
        attack(PhaseType.COMBAT_DECLARE_BLOCKERS, first, zuko);
        floating(3);
        Assert.assertEquals(behavior.judge(ai, fists), Advice.PLAY);
        Assert.assertEquals(fists.getSubAbility().getTargetCard(), zuko);
        zuko.setTapped(true);
        game.getPhaseHandler().setCombat(null);
        main2();
        Assert.assertEquals(behavior.judge(ai, fists), Advice.NONE);
    }

    @Test
    public void rule8SolsticeComesAfterOtherSpells() {
        main2();
        final int solstice = behavior.priority(ai, spell("Solstice Revelations"));
        Assert.assertTrue(solstice < behavior.priority(ai, spell("Harvester of Souls")));
        Assert.assertTrue(solstice > behavior.priority(ai, ability(creature("Zuko, Exiled Prince", ai), ApiType.Dig)));
    }

    @Test
    public void rule12OzaiGoesFirstWhenHeKnocksOut() {
        final SpellAbility ozai = of(ozaiWaiting());
        lands(2, 4);
        final SpellAbility act = spell("Blasphemous Act");
        for (int i = 0; i < 6; i++) {
            creature("Craw Wurm", first).setTapped(true);
        }
        Assert.assertEquals(behavior.judge(ai, act), Advice.PLAY);
        first.addCommanderDamage(ozai.getHostCard(), 14);
        Assert.assertEquals(behavior.judge(ai, act), Advice.HOLD);
        Assert.assertTrue(behavior.priority(ai, act) < behavior.priority(ai, ozai));
        lands(2, 2);
        Assert.assertEquals(behavior.judge(ai, act), Advice.PLAY, "mana for both");
    }

    @Test
    public void rule12AttacksBeforeAWipeThatWouldTakeHim() {
        final Card ozai = ozai();
        lands(4, 4);
        final SpellAbility rise = spell("The Rise of Sozin"); // it costs 6
        for (int i = 0; i < 8; i++) {
            creature("Craw Wurm", first);
        }
        ai.setLife(30, null);
        Assert.assertEquals(behavior.judge(ai, rise), Advice.HOLD);
        Assert.assertEquals(behavior.attacks(ai, ozai, first, new Combat(ai)), Boolean.TRUE, "after the wipe there is no swing back");
        main2();
        floating(4);
        Assert.assertEquals(behavior.judge(ai, mana("Swamp")), Advice.PLAY, "tap first");
        floating(8);
        Assert.assertEquals(behavior.judge(ai, rise), Advice.PLAY);
    }

    @Test
    public void rule12PayingTakesAwayHisProtection() {
        ozai();
        floating(6);
        for (int i = 0; i < 3; i++) {
            creature("Craw Wurm", first);
        }
        main2();
        Assert.assertEquals(behavior.judge(ai, spell("Blasphemous Act")), Advice.HOLD, "he is only indestructible until we pay");
    }

    @Test
    public void rule14DrawsLastWithALandInHand() {
        lands(2, 0);
        addCardToZone("Swamp", ai, ZoneType.Hand);
        for (int i = 0; i < 6; i++) {
            addCardToZone("Harvester of Souls", ai, ZoneType.Hand);
        }
        final SpellAbility whisper = spell("Night's Whisper");
        Assert.assertEquals(behavior.judge(ai, whisper), Advice.NONE);
        main2();
        Assert.assertEquals(behavior.judge(ai, whisper), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, whisper) < 0);
        ai.setLife(10, null);
        Assert.assertEquals(behavior.judge(ai, whisper), Advice.NONE);
    }

    @Test
    public void rule1InsurrectionBeforeOzai() {
        final SpellAbility ozai = of(ozaiWaiting());
        lands(2, 6);
        final SpellAbility insurrection = spell("Insurrection");
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        Assert.assertTrue(behavior.priority(ai, insurrection) < behavior.priority(ai, ozai), "nobody dies");
        second.setLife(12, null);
        Assert.assertTrue(behavior.priority(ai, insurrection) > behavior.priority(ai, ozai));
    }

    @Test
    public void rule2TogetherTheyKnockOut() {
        final Card ozai = ozai();
        final Card vulture = creature("Lion Vulture", ai);
        floating(6);
        for (int i = 0; i < 5; i++) {
            creature("Craw Wurm", first);
        }
        ai.setLife(31, null);
        second.setLife(10, null);
        Assert.assertNull(behavior.attacks(ai, vulture, second, new Combat(ai)));
        second.setLife(9, null); // 7 and 2
        Assert.assertEquals(behavior.attacks(ai, ozai, second, new Combat(ai)), Boolean.TRUE);
        Assert.assertEquals(behavior.attacks(ai, vulture, second, new Combat(ai)), Boolean.TRUE);
        Assert.assertTrue(behavior.leavesHome(ai, vulture, new Combat(ai)));
        Assert.assertEquals(behavior.defender(ai), second);
        creature("Serra Angel", second);
        Assert.assertNull(behavior.attacks(ai, vulture, second, new Combat(ai)), "it can block both");
    }

    @Test
    public void rule2FatedFirepowerCountsForOthers() {
        final Card vulture = creature("Lion Vulture", ai);
        second.setLife(12, null);
        final Card fire = addCard("Fated Firepower", ai);
        fire.setCounters(forge.game.card.CounterEnumType.FIRE, 9);
        Assert.assertFalse(behavior.leavesHome(ai, vulture, new Combat(ai)));
        fire.setCounters(forge.game.card.CounterEnumType.FIRE, 10);
        Assert.assertTrue(behavior.leavesHome(ai, vulture, new Combat(ai)));
        Assert.assertEquals(behavior.defender(ai), second);
    }

    @Test
    public void rule2CountsRokusPumps() {
        final Card ozai = ozai();
        for (int i = 0; i < 6; i++) {
            creature("Craw Wurm", first);
        }
        ai.setLife(40, null);
        second.setLife(19, null);
        floating(3);
        Assert.assertNotEquals(behavior.attacks(ai, ozai, second, new Combat(ai)), Boolean.TRUE, "he is needed at home");
        creature("Avatar Roku, Firebender", ai); // 13 mana: four times +3
        Assert.assertEquals(behavior.defender(ai), second);
        Assert.assertEquals(behavior.attacks(ai, ozai, second, new Combat(ai)), Boolean.TRUE);
        second.setLife(20, null);
        Assert.assertNull(behavior.defender(ai), "one too many, so he stays home");
    }

    @Test
    public void rule3WhoIsTooGoodToLose() {
        final Card roku = creature("The Legend of Roku", ai);
        roku.setState(forge.card.CardStateName.Backside, true);
        roku.setSickness(false);
        Assert.assertNull(behavior.attacks(ai, roku, first, new Combat(ai)));
        creature("Typhoid Rats", first);
        Assert.assertEquals(behavior.attacks(ai, roku, first, new Combat(ai)), Boolean.FALSE);
        final Card sages = creature("Fire Sages", ai);
        final Card walker = addCard("Jace, the Mind Sculptor", first);
        Assert.assertEquals(behavior.attacks(ai, sages, walker, new Combat(ai)), Boolean.FALSE);
        Assert.assertNull(behavior.attacks(ai, sages, first, new Combat(ai)));
        Assert.assertNull(behavior.attacks(ai, sages, addCard("Jace, the Mind Sculptor", second), new Combat(ai)));
    }

    @Test
    public void rule6RokuBeforeCombat() {
        lands(0, 7);
        final SpellAbility roku = spell("Avatar Roku, Firebender");
        Assert.assertEquals(behavior.judge(ai, roku), Advice.NONE, "nobody attacks");
        ozai();
        Assert.assertEquals(behavior.judge(ai, roku), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, roku) > behavior.priority(ai, spell("Iroh, Dragon of the West")));
        main2();
        Assert.assertNotEquals(behavior.judge(ai, roku), Advice.PLAY);
    }

    @Test
    public void rule7PaysForLifelinkOfBlockers() {
        final Card ozai = ozai();
        final Card sages = creature("Fire Sages", ai);
        final Card roku = creature("Avatar Roku, Firebender", ai);
        final Card nighthawk = creature("Vampire Nighthawk", second); // 2 power
        final SpellAbility pump = ability(roku, ApiType.Pump);
        final Combat combat = attack(PhaseType.COMBAT_DECLARE_BLOCKERS, second, ozai, sages);
        combat.addBlocker(sages, nighthawk);
        combat.setBlocked(sages, true);
        combat.setBlocked(ozai, false);
        floating(3);
        second.setLife(6, null);
        Assert.assertEquals(behavior.judge(ai, pump), Advice.PLAY, "7 damage, and 8 needed");
        second.setLife(5, null);
        Assert.assertEquals(behavior.judge(ai, pump), Advice.HOLD, "enough already");
    }
}
