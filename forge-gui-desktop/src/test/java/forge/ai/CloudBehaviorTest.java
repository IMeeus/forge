package forge.ai;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.GameType;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link CloudBehavior}, by number. */
public class CloudBehaviorTest extends PodAITest {
    private static final String CLOUD = "Cloud, Ex-SOLDIER";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private CloudBehavior behavior;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new CloudBehavior();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(behavior);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> ((LobbyPlayerAi) p.getLobbyPlayer()).setTableBehavior(TableBehavior.ALL));
        game.getPlayers().forEach(p -> fillLibrary(p, 30));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        phase(PhaseType.MAIN1);
    }

    private void phase(final PhaseType p) {
        game.getPhaseHandler().devModeSet(p, ai);
        game.getAction().checkStateEffects(true);
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private Card cloud(final String... wearing) {
        final Card c = creature(CLOUD, ai);
        c.setCommander(true);
        for (final String gear : wearing) {
            addCard(gear, ai).attachToEntity(c, null);
        }
        game.getAction().checkStateEffects(true);
        return c;
    }

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private DeckBehavior.Advice judge(final String name) {
        return behavior.judge(ai, spell(name));
    }

    private SpellAbility equip(final Card gear) {
        final SpellAbility sa = gear.getSpellAbilities().stream().filter(SpellAbility::isEquip).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private void goesOn(final String gear, final Card wearer) {
        final SpellAbility sa = equip(addCard(gear, ai));
        Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.PLAY, gear);
        Assert.assertEquals(sa.getTargetCard(), wearer, gear);
    }

    private SpellAbility trigger(final Card c, final ApiType api) {
        final SpellAbility sa = c.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rules1To3CloudWaitsForEquipment() {
        addCards("Forest", 6, ai);
        Assert.assertEquals(judge(CLOUD), DeckBehavior.Advice.HOLD, "nothing to wear, before combat");
        phase(PhaseType.MAIN2);
        Assert.assertEquals(judge(CLOUD), DeckBehavior.Advice.PLAY, "the mana would go unused");
        phase(PhaseType.MAIN1);
        addCard("Explorer's Scope", ai);
        Assert.assertEquals(judge(CLOUD), DeckBehavior.Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, spell(CLOUD)) > behavior.priority(ai, spell("Mask of Memory")));
    }

    @Test
    public void rule2EquipmentFirst() {
        addCards("Forest", 6, ai);
        phase(PhaseType.MAIN2);
        spell("Mask of Memory");
        Assert.assertEquals(judge(CLOUD), DeckBehavior.Advice.HOLD);
        Assert.assertEquals(judge("Explorer's Scope"), DeckBehavior.Advice.PLAY);
    }

    @Test
    public void rule5PowerThenTheRest() {
        final Card cloud = cloud("Explorer's Scope");
        creature("Hill Giant", ai);
        addCards("Forest", 4, ai);
        goesOn("Conqueror's Flail", cloud);
        goesOn("Hero's Blade", cloud);
        Assert.assertTrue(behavior.priority(ai, equip(addCard("Hero's Blade", ai))) > behavior.priority(ai, equip(addCard("Champion's Helm", ai))));
    }

    @Test
    public void rule5FreeAttachTakesTheHammer() {
        final Card cloud = cloud();
        addCard("Hero's Blade", ai);
        addCard("Champion's Helm", ai);
        addCard("Lightning Greaves", ai);
        final Card hammer = addCard("Colossus Hammer", ai);
        final SpellAbility sa = trigger(cloud, ApiType.Attach);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), hammer);
    }

    @Test
    public void rule5AtSevenPowerTheRestGoesToTheTeam() {
        final Card cloud = cloud("Hero's Blade");
        final Card giant = creature("Hill Giant", ai);
        goesOn("Champion's Helm", cloud);
        goesOn("Trailblazer's Boots", cloud);
        goesOn("Mask of Memory", giant);
        goesOn("Conqueror's Flail", giant);
    }

    @Test
    public void rule5CloudAlwaysWearsSomething() {
        final Card cloud = cloud();
        creature("Hill Giant", ai);
        goesOn("Mask of Memory", cloud);
    }

    @Test
    public void rule5GreavesGoLast() {
        final Card cloud = cloud("Explorer's Scope");
        final Card giant = creature("Hill Giant", ai);
        addCards("Forest", 4, ai);
        final Card blade = addCard("Hero's Blade", ai);
        final Card greaves = addCard("Lightning Greaves", ai);
        Assert.assertEquals(behavior.judge(ai, equip(greaves)), DeckBehavior.Advice.HOLD, "the Blade first");
        greaves.attachToEntity(cloud, null);
        game.getAction().checkStateEffects(true);
        final SpellAbility aside = equip(greaves);
        Assert.assertEquals(behavior.judge(ai, aside), DeckBehavior.Advice.PLAY, "make room for the Blade");
        Assert.assertEquals(aside.getTargetCard(), giant);
        Assert.assertEquals(behavior.judge(ai, equip(greaves)), DeckBehavior.Advice.HOLD, "only once a turn");
        greaves.attachToEntity(giant, null);
        blade.attachToEntity(cloud, null);
        game.getAction().checkStateEffects(true);
        final SpellAbility back = equip(greaves);
        Assert.assertEquals(behavior.judge(ai, back), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(back.getTargetCard(), cloud);
    }

    @Test
    public void rule7SkullclampGoesOnOneToughness() {
        cloud("Hero's Blade");
        creature("Hill Giant", ai);
        goesOn("Skullclamp", creature("Elvish Mystic", ai));
    }

    @Test
    public void rule8AutomatonLeavesCloudHisEquipment() {
        cloud("Explorer's Scope");
        final Card automaton = creature("Armory Automaton", ai);
        final Card blade = addCard("Hero's Blade", ai);
        final Card mask = addCard("Mask of Memory", ai);
        final Card theirs = addCard("Swiftfoot Boots", first);
        final SpellAbility sa = trigger(automaton, ApiType.Attach);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
        final List<Card> taken = List.copyOf(sa.getTargets().getTargetCards());
        Assert.assertTrue(taken.contains(mask) && taken.contains(theirs), taken.toString());
        Assert.assertFalse(taken.contains(blade));
    }

    @Test
    public void rules9And10CloudAttacksWhereHeSurvives() {
        final Card cloud = cloud("Explorer's Scope");
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.attacks(ai, cloud, first, new Combat(ai)), Boolean.FALSE);
        Assert.assertEquals(behavior.attacks(ai, cloud, second, new Combat(ai)), Boolean.TRUE);
        second.addCommanderDamage(cloud, 18);
        Assert.assertEquals(behavior.attacks(ai, cloud, second, new Combat(ai)), Boolean.TRUE, "21 commander damage");
        first.getCreaturesInPlay().get(0).setTapped(true);
        Assert.assertEquals(behavior.attacks(ai, cloud, first, new Combat(ai)), Boolean.FALSE, "the other one can be finished");
    }

    @Test
    public void rule11CloudStaysHomeToStayAlive() {
        final Card cloud = cloud("Explorer's Scope");
        creature("Hill Giant", first).setTapped(true);
        Assert.assertEquals(behavior.attacks(ai, cloud, second, new Combat(ai)), Boolean.TRUE);
        ai.setLife(3, null);
        Assert.assertEquals(behavior.attacks(ai, cloud, second, new Combat(ai)), Boolean.FALSE);
        second.setLife(4, null);
        Assert.assertEquals(behavior.attacks(ai, cloud, second, new Combat(ai)), Boolean.TRUE, "a knockout goes first");
    }

    @Test
    public void rules12And13TheTeam() {
        final Card cloud = cloud("Explorer's Scope");
        creature("Craw Wurm", first);
        final Card giant = creature("Hill Giant", ai);
        final Card bear = creature("Runeclaw Bear", ai);
        final Card hojo = creature("Professor Hojo", ai);
        addCard("Mask of Memory", ai).attachToEntity(bear, null);
        addCard("Trailblazer's Boots", ai).attachToEntity(hojo, null);
        final Combat combat = new Combat(ai);
        Assert.assertEquals(behavior.attacks(ai, bear, first, combat), Boolean.TRUE, "cheap and equipped");
        Assert.assertEquals(behavior.attacks(ai, hojo, first, combat), Boolean.FALSE, "worth more alive");
        Assert.assertEquals(behavior.attacks(ai, giant, first, combat), Boolean.FALSE, "not equipped");
        cloud.setTapped(true);
        Assert.assertEquals(behavior.attacks(ai, bear, first, combat), Boolean.FALSE, "no cards without Cloud");
    }

    @Test
    public void rule17HelpersBeforeEquipment() {
        addCards("Plains", 4, ai);
        spell("Mask of Memory");
        final SpellAbility paladin = spell("Puresteel Paladin");
        Assert.assertEquals(behavior.judge(ai, paladin), DeckBehavior.Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, paladin) > behavior.priority(ai, spell("Explorer's Scope")));
    }

    @Test
    public void rule17BladeBeforeCloud() {
        addCard("Explorer's Scope", ai);
        addCards("Forest", 6, ai);
        Assert.assertTrue(behavior.priority(ai, spell("Hero's Blade")) < behavior.priority(ai, spell(CLOUD)), "not enough for both");
        addCard("Forest", ai);
        Assert.assertTrue(behavior.priority(ai, spell("Hero's Blade")) > behavior.priority(ai, spell(CLOUD)));
    }

    @Test
    public void rule21TifaForABigAttacker() {
        final Card cloud = cloud("Hero's Blade");
        Assert.assertEquals(judge("Tifa, Martial Artist"), DeckBehavior.Advice.PLAY);
        cloud.setTapped(true);
        Assert.assertEquals(judge("Tifa, Martial Artist"), DeckBehavior.Advice.NONE);
    }

    /** An opponent casts this at a target of ours, or at everything. */
    private void opponentCasts(final String name, final Card target) {
        final SpellAbility sa = addCardToZone(name, first, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(first);
        if (target != null) {
            sa.getTargets().add(target);
        }
        sa.setHostCard(game.getAction().moveToStack(sa.getHostCard(), sa));
        game.getStack().add(sa);
    }

    private SpellAbility zack() {
        final SpellAbility sa = creature("Zack Fair", ai).getSpellAbilities().stream().filter(SpellAbility::isActivatedAbility).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rule22ZackSavesCloudFromDestroy() {
        final Card cloud = cloud("Hero's Blade");
        addCards("Plains", 8, ai);
        final SpellAbility zack = zack();
        Assert.assertEquals(behavior.judge(ai, zack), DeckBehavior.Advice.HOLD);
        opponentCasts("Murder", cloud);
        Assert.assertEquals(behavior.judge(ai, zack), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(zack.getTargetCard(), cloud);
        Assert.assertEquals(judge("Ultimate Magic: Holy"), DeckBehavior.Advice.HOLD, "Zack is cheaper");
    }

    @Test
    public void rule23OnlyConcealmentHelpsAgainstExile() {
        final Card cloud = cloud("Hero's Blade");
        addCards("Plains", 8, ai);
        opponentCasts("Swords to Plowshares", cloud);
        Assert.assertEquals(judge("Ultimate Magic: Holy"), DeckBehavior.Advice.HOLD);
        final SpellAbility concealment = spell("Clever Concealment");
        Assert.assertEquals(behavior.judge(ai, concealment), DeckBehavior.Advice.PLAY);
        Assert.assertTrue(List.copyOf(concealment.getTargets().getTargetCards()).contains(cloud));
    }

    @Test
    public void rule24HolyAgainstAWipe() {
        creature("Hill Giant", ai);
        addCards("Plains", 8, ai);
        opponentCasts("Wrath of God", null);
        Assert.assertEquals(judge("Ultimate Magic: Holy"), DeckBehavior.Advice.HOLD, "one creature");
        creature("Craw Wurm", ai);
        Assert.assertEquals(judge("Ultimate Magic: Holy"), DeckBehavior.Advice.PLAY);
        spell("Ultimate Magic: Holy");
        Assert.assertEquals(judge("Clever Concealment"), DeckBehavior.Advice.HOLD, "Holy will do");
    }

    @Test
    public void rule27KeepsManaForATrick() {
        cloud("Hero's Blade");
        addCards("Plains", 6, ai);
        spell("Ultimate Magic: Holy");
        Assert.assertEquals(judge("Harmonize"), DeckBehavior.Advice.NONE, "six mana");
        addCard("Plains", ai);
        Assert.assertEquals(judge("Harmonize"), DeckBehavior.Advice.NONE, "leaves three");
        Assert.assertEquals(judge("Hellkite Tyrant"), DeckBehavior.Advice.HOLD, "leaves one");
    }

    @Test
    public void rule29HolyBeforeOurOwnWipe() {
        creature("Hill Giant", ai);
        for (int i = 0; i < 3; i++) {
            creature("Craw Wurm", first);
        }
        addCards("Plains", 9, ai);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(judge("Ultimate Magic: Holy"), DeckBehavior.Advice.HOLD, "no wipe in hand");
        spell("Vanquish the Horde");
        Assert.assertEquals(judge("Ultimate Magic: Holy"), DeckBehavior.Advice.PLAY);
    }

    @Test
    public void rule30AustereCommandSparesArtifacts() {
        cloud("Hero's Blade");
        final SpellAbility austere = spell("Austere Command");
        Assert.assertEquals(behavior.judge(ai, austere), DeckBehavior.Advice.HOLD);
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", first);
        }
        Assert.assertEquals(behavior.judge(ai, austere), DeckBehavior.Advice.PLAY);
        final List<String> modes = austere.getChosenList().stream().map(m -> m.getParam("ValidCards")).toList();
        Assert.assertTrue(modes.contains("Creature.cmcGE4") && !modes.contains("Artifact"), modes.toString());
    }

    @Test
    public void rule32LimitBreakOnDangerousTappedCreatures() {
        final Card dragon = creature("Shivan Dragon", first);
        Assert.assertEquals(judge("Cloud's Limit Break"), DeckBehavior.Advice.HOLD);
        dragon.setTapped(true);
        Assert.assertEquals(judge("Cloud's Limit Break"), DeckBehavior.Advice.NONE);
    }

    @Test
    public void rules33And34DispatchFirst() {
        final Card dragon = creature("Shivan Dragon", first);
        final SpellAbility dispatch = spell("Dispatch");
        Assert.assertEquals(behavior.judge(ai, dispatch), DeckBehavior.Advice.HOLD, "no metalcraft");
        Assert.assertEquals(judge("Chaos Warp"), DeckBehavior.Advice.NONE);
        addCards("Mind Stone", 3, ai);
        Assert.assertEquals(behavior.judge(ai, dispatch), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(dispatch.getTargetCard(), dragon);
        Assert.assertEquals(judge("Chaos Warp"), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule35DecimateNeedsTwoGoodTargets() {
        cloud("Hero's Blade");
        addCard("Furious Rise", ai);
        addCards("Forest", 1, ai);
        addCard("Mind Stone", first);
        addCard("Rhystic Study", first);
        addCard("Island", second);
        final Card bear = creature("Runeclaw Bear", second);
        final SpellAbility decimate = spell("Decimate");
        Assert.assertEquals(behavior.judge(ai, decimate), DeckBehavior.Advice.HOLD);
        final Card dragon = creature("Shivan Dragon", first);
        Assert.assertEquals(behavior.judge(ai, decimate), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(decimate.getSubAbility().getTargetCard(), dragon);
        Assert.assertNotNull(bear);
    }

    @Test
    public void rule37YuffieTakesTheBestArtifact() {
        addCard("Mind Stone", first);
        final Card batterskull = addCard("Batterskull", second);
        final SpellAbility sa = trigger(creature("Yuffie, Materia Hunter", ai), ApiType.GainControl);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), batterskull);
    }

    @Test
    public void rule38TheCellGoesOnAPlainAttacker() {
        final Card cloud = cloud("Hero's Blade");
        final Card sephiroth = creature("Sephiroth, Fallen Hero", ai);
        final Card bear = creature("Runeclaw Bear", ai);
        final Combat combat = new Combat(ai);
        combat.addAttacker(cloud, first);
        combat.addAttacker(sephiroth, first);
        combat.addAttacker(bear, first);
        game.getPhaseHandler().setCombat(combat);
        final SpellAbility sa = trigger(sephiroth, ApiType.PutCounter);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), bear);
        game.getPhaseHandler().setCombat(null);
    }

    @Test
    public void rule40TyrantAttacksTheMostArtifacts() {
        final Card tyrant = creature("Hellkite Tyrant", ai);
        addCards("Mind Stone", 2, first);
        addCard("Mind Stone", second);
        Assert.assertEquals(behavior.attacks(ai, tyrant, first, new Combat(ai)), Boolean.TRUE);
        Assert.assertEquals(behavior.attacks(ai, tyrant, second, new Combat(ai)), Boolean.FALSE);
    }

    @Test
    public void rule41BlessingFromSevenPower() {
        phase(PhaseType.MAIN2);
        final Card cloud = cloud();
        Assert.assertEquals(judge("Lifestream's Blessing"), DeckBehavior.Advice.HOLD);
        addCard("Hero's Blade", ai).attachToEntity(cloud, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(judge("Lifestream's Blessing"), DeckBehavior.Advice.PLAY);
    }

    @Test
    public void rule42RendezvousForTheSmallestThreat() {
        phase(PhaseType.MAIN2);
        creature("Shivan Dragon", first);
        final SpellAbility sa = spell("Secret Rendezvous");
        Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedPlayer(), second);
    }

    @Test
    public void rules44And45TheGraveyard() {
        creature("Hill Giant", ai);
        creature("Hill Giant", ai);
        Assert.assertEquals(judge("Red XIII, Proud Warrior"), DeckBehavior.Advice.HOLD, "nothing to get back");
        addCardToZone("Mask of Memory", ai, ZoneType.Graveyard);
        final Card hammer = addCardToZone("Colossus Hammer", ai, ZoneType.Graveyard);
        Assert.assertEquals(judge("Red XIII, Proud Warrior"), DeckBehavior.Advice.NONE);
        final SpellAbility sa = trigger(creature("Red XIII, Proud Warrior", ai), ApiType.ChangeZone);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), hammer);
    }

    @Test
    public void rule44UnfinishedBusiness() {
        final SpellAbility sa = spell("Unfinished Business");
        Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.HOLD);
        addCardToZone("Craw Wurm", ai, ZoneType.Graveyard);
        final Card sephiroth = addCardToZone("Sephiroth, Fallen Hero", ai, ZoneType.Graveyard);
        final Card blade = addCardToZone("Hero's Blade", ai, ZoneType.Graveyard);
        Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), sephiroth);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), blade);
    }

    @Test
    public void rule46SephirothNeverCostsCloud() {
        cloud("Hero's Blade");
        final Card sephiroth = addCardToZone("Sephiroth, Fallen Hero", ai, ZoneType.Graveyard);
        final SpellAbility back = sephiroth.getSpellAbilities().stream().filter(SpellAbility::isActivatedAbility).findFirst().orElseThrow();
        back.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, back), DeckBehavior.Advice.HOLD);
        final Card bear = creature("Runeclaw Bear", ai);
        addCard("Mask of Memory", ai).attachToEntity(bear, null);
        Assert.assertEquals(behavior.judge(ai, back), DeckBehavior.Advice.NONE);
        Assert.assertEquals(behavior.sacrifice(ai, back), bear);
    }

    @Test
    public void rule47ScavengerGroundsWaits() {
        final SpellAbility exile = creature("Scavenger Grounds", ai).getSpellAbilities().stream()
                .filter(s -> s.getApi() == ApiType.ChangeZoneAll).findFirst().orElseThrow();
        exile.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, exile), DeckBehavior.Advice.HOLD);
        for (int i = 0; i < 12; i++) {
            addCardToZone("Forest", first, ZoneType.Graveyard);
        }
        Assert.assertEquals(behavior.judge(ai, exile), DeckBehavior.Advice.NONE);
        addCardToZone("Hero's Blade", ai, ZoneType.Graveyard);
        Assert.assertEquals(behavior.judge(ai, exile), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void neverCrashed() {
        cloud("Hero's Blade");
        creature("Hill Giant", ai);
        creature("Craw Wurm", first);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, new Combat(ai));
        Assert.assertEquals(behavior.getFailures(), 0);
    }

    @Test
    public void rule1CloudBeforeARockWhenThereIsNoManaForBoth() {
        addCard("Explorer's Scope", ai);
        final Card cloud = addCardToZone(CLOUD, ai, ZoneType.Command);
        cloud.setCommander(true);
        ai.addCommander(cloud);
        addCards("Forest", 5, ai);
        final SpellAbility cast = cloud.getFirstSpellAbility();
        cast.setActivatingPlayer(ai);
        Assert.assertTrue(behavior.priority(ai, cast) > behavior.priority(ai, spell("Arcane Signet")) && behavior.priority(ai, spell("Arcane Signet")) > 0);
        Assert.assertEquals(behavior.priority(ai, spell("Sol Ring")), 0, "mana for both: the table behavior puts it first");
    }

    @Test
    public void filterLandsFixColors() {
        for (final String[] cards : new String[][] {{"Fire-Lit Thicket", "Plains", "Bonders' Enclave", "Rootbound Crag", "Ash Barrens", "Sol Ring"},
                {"Hero's Heirloom", "Fire-Lit Thicket", "Plains", "Bonders' Enclave", "Rootbound Crag", "Ash Barrens", "Sol Ring"}, {"Fire-Lit Thicket", "Plains", "Rootbound Crag", "Ash Barrens", "Sol Ring"}}) {
            table();
            for (final String c : cards) {
                addCard(c, ai);
            }
            game.getAction().checkStateEffects(true);
            Assert.assertTrue(ComputerUtilMana.canPayManaCost(spell(CLOUD), ai, 0, false), String.join(", ", cards));
        }
    }

    @Test
    public void rule11CloudStaysHomeWhenItCostsTooMuch() {
        final Card cloud = cloud("Explorer's Scope");
        creature("Hill Giant", first).setTapped(true);
        ai.setLife(9, null);
        Assert.assertEquals(behavior.attacks(ai, cloud, second, new Combat(ai)), Boolean.TRUE, "3 of 9 is a third");
        ai.setLife(8, null);
        Assert.assertEquals(behavior.attacks(ai, cloud, second, new Combat(ai)), Boolean.FALSE);
    }

    @Test
    public void rule9ThreeSmallBlockersKillCloud() {
        final Card cloud = cloud("Hero's Heirloom"); // 6/5
        for (int i = 1; i <= 3; i++) {
            creature("Runeclaw Bear", first);
            Assert.assertEquals(behavior.attacks(ai, cloud, first, new Combat(ai)), i < 3, i + " bears");
        }
    }

    @Test
    public void rule2ACreatureFirstWhenNobodyCanBlock() {
        addCards("Forest", 4, ai);
        final SpellAbility giant = spell("Hill Giant");
        final SpellAbility mask = spell("Mask of Memory");
        Assert.assertEquals(behavior.judge(ai, giant), DeckBehavior.Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, giant) > behavior.priority(ai, mask));
        creature("Runeclaw Bear", ai);
        Assert.assertEquals(behavior.judge(ai, giant), DeckBehavior.Advice.NONE);
        Assert.assertTrue(behavior.priority(ai, giant) < behavior.priority(ai, mask));
    }
}
