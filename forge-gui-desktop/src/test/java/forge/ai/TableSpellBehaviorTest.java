package forge.ai;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.GameType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The table behavior commander-safety, board-wipes and save-removal, and that a deck's behavior goes before them. */
public class TableSpellBehaviorTest extends PodAITest {
    private Game game;
    private Player ai;
    private Player first;
    private Player second;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        game.getPlayers().forEach(p -> fillLibrary(p, 20));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        game.getRules().addAppliedVariant(GameType.Commander);
        rules("all");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
    }

    private void rules(final String text) {
        game.getPlayers().forEach(p -> ((LobbyPlayerAi) p.getLobbyPlayer()).setTableBehavior(TableBehavior.parse(text)));
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private boolean plays(final SpellAbility sa) {
        return ((PlayerControllerAi) ai.getController()).getAi().canPlaySa(sa) == AiPlayDecision.WillPlay;
    }

    private void behavior(final DeckBehavior behavior) {
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(behavior);
    }

    private Card commander(final String name) {
        final Card c = creature(name, ai);
        c.setCommander(true);
        return c;
    }

    private boolean attacks(final Card c, final Player defender) {
        return new AiAttackController(ai).shouldAttack(c, defender.getCreaturesInPlay(), new Combat(ai), defender);
    }

    @Test
    public void ownUpkeepSpendsNoMana() {
        addCards("Swamp", 4, ai);
        final SpellAbility bauble = addCard("Wayfarer's Bauble", ai).getSpellAbilities().stream().filter(SpellAbility::isActivatedAbility).findFirst().orElseThrow();
        bauble.setActivatingPlayer(ai);
        final SpellAbility ring = spell("Memnite");
        game.getPhaseHandler().devModeSet(PhaseType.UPKEEP, ai);
        Assert.assertTrue(TableSpellBehavior.waitsForMain(ai, bauble));
        Assert.assertFalse(plays(bauble));
        Assert.assertFalse(TableSpellBehavior.waitsForMain(ai, ring), "it is free");
        behavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.PLAY;
            }
        });
        Assert.assertTrue(plays(bauble), "the deck goes first");
        game.getPhaseHandler().devModeSet(PhaseType.UPKEEP, first);
        Assert.assertFalse(TableSpellBehavior.waitsForMain(ai, bauble), "their upkeep");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        Assert.assertFalse(TableSpellBehavior.waitsForMain(ai, bauble));
    }

    @Test
    public void defenceDoesNotCountOnPreventionThatEndsThisTurn() {
        ai.setLife(15, null);
        creature("Craw Wurm", first);
        final int lost = TableAttackBehavior.lifeLostNextTurn(ai, new CardCollection());
        Assert.assertEquals(lost, 6);
        final Card squire = creature("Selfless Squire", ai);
        final SpellAbility prevent = squire.getTriggers().get(0).ensureAbility();
        prevent.setActivatingPlayer(ai);
        forge.game.ability.AbilityUtils.resolve(prevent);
        Assert.assertEquals(TableAttackBehavior.lifeLostNextTurn(ai, new CardCollection(squire)), lost);
    }

    @Test
    public void commanderStaysHomeWhenItCouldDie() {
        final Card giant = commander("Hill Giant");
        creature("Craw Wurm", first);
        Assert.assertTrue(TableAttackBehavior.keepsCommanderHome(ai, giant, first));
        Assert.assertFalse(TableAttackBehavior.keepsCommanderHome(ai, giant, second), "nobody there");
        Assert.assertFalse(attacks(giant, first));
        rules("mulligan");
        Assert.assertFalse(TableAttackBehavior.keepsCommanderHome(ai, giant, first), "rule off");
    }

    @Test
    public void commanderCountsDoubleBlocksAndIndestructible() {
        final Card wurm = commander("Craw Wurm"); // 6/4
        creature("Runeclaw Bear", first);
        Assert.assertFalse(TableAttackBehavior.keepsCommanderHome(ai, wurm, first));
        creature("Runeclaw Bear", first);
        Assert.assertTrue(TableAttackBehavior.keepsCommanderHome(ai, wurm, first), "two bears deal 4");
        wurm.addIntrinsicKeyword("Indestructible");
        Assert.assertFalse(TableAttackBehavior.keepsCommanderHome(ai, wurm, first));
    }

    @Test
    public void commanderTakesTheRiskForAKnockout() {
        final Card wurm = commander("Craw Wurm");
        wurm.addIntrinsicKeyword("Trample");
        creature("Hill Giant", first);
        creature("Hill Giant", first);
        Assert.assertTrue(TableAttackBehavior.keepsCommanderHome(ai, wurm, first));
        first.setLife(1, null);
        Assert.assertTrue(TableAttackBehavior.keepsCommanderHome(ai, wurm, first), "both giants together take 6");
        first.getCreaturesInPlay().get(0).setTapped(true);
        creature("Typhoid Rats", first);
        first.setLife(2, null);
        Assert.assertFalse(TableAttackBehavior.keepsCommanderHome(ai, wurm, first), "2 damage tramples over a giant and a rat");
    }

    @Test
    public void stratOverrulesCommanderSafety() {
        final Card giant = commander("Hill Giant");
        creature("Craw Wurm", first);
        behavior(new DeckBehavior() {
            @Override
            protected Boolean attacks(final Player p, final Card attacker, final forge.game.GameEntity defender, final Combat combat) {
                return true;
            }
        });
        Assert.assertTrue(attacks(giant, first));
    }

    @Test
    public void stratKeepsACreatureOutOfAKnockout() {
        final Card bear = creature("Runeclaw Bear", ai);
        final Card giant = creature("Hill Giant", ai);
        creature("Storm Crow", second);
        first.setLife(3, null);
        behavior(new DeckBehavior() {
            @Override
            protected Boolean joinsKnockout(final Player p, final Card attacker, final Player defender) {
                return attacker.equals(giant) ? Boolean.FALSE : null;
            }

            @Override
            protected Boolean attacks(final Player p, final Card attacker, final forge.game.GameEntity defender, final Combat combat) {
                return attacker.equals(giant) ? Boolean.FALSE : null;
            }
        });
        final Combat combat = new Combat(ai);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, combat);
        Assert.assertFalse(combat.isAttacking(giant));
        behavior(null);
        final Combat without = new Combat(ai);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, without);
        Assert.assertTrue(without.isAttacking(giant, first));
        Assert.assertNotNull(bear);
    }

    @Test
    public void wipeCountsAllOpponentsTogether() {
        final SpellAbility wrath = spell("Wrath of God");
        creature("Craw Wurm", second);
        creature("Craw Wurm", second);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.FALSE, "two creatures");
        creature("Craw Wurm", first);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.TRUE);
        creature("Craw Wurm", ai);
        creature("Craw Wurm", ai);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.FALSE, "we lose too much");
        rules("mulligan");
        Assert.assertNull(TableSpellBehavior.judgeWipe(ai, wrath));
    }

    @Test
    public void aWipeGoesBeforeOurCreatures() {
        final SpellAbility bear = spell("Runeclaw Bear");
        final SpellAbility wrath = spell("Wrath of God");
        final java.util.List<SpellAbility> all = new java.util.ArrayList<>(java.util.List.of(bear, wrath));
        DeckBehavior.sortByPriority(ai, all);
        Assert.assertEquals(all.get(0), bear, "nothing to wipe");
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        DeckBehavior.sortByPriority(ai, all);
        Assert.assertEquals(all.get(0), wrath);
    }

    @Test
    public void wipeCountsOnlyWhatIsReallyLost() {
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        creature("Darksteel Colossus", ai);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, spell("Wrath of God")), Boolean.TRUE, "the Colossus stays");
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, spell("Languish")), Boolean.TRUE, "-4/-4 takes the wurms, not the Colossus");
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, spell("Pyroclasm")), Boolean.FALSE, "2 damage takes nothing");
    }

    @Test
    public void wipeToStayAlive() {
        creature("Craw Wurm", first);
        creature("Craw Wurm", ai).setTapped(true);
        final SpellAbility wrath = spell("Wrath of God");
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.FALSE);
        ai.getCreaturesInPlay().get(0).addIntrinsicKeyword("CARDNAME can't block.");
        ai.setLife(6, null);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.TRUE);
    }

    @Test
    public void wipesThatBringCreaturesBackAreNotJudged() {
        Assert.assertNull(TableSpellBehavior.judgeWipe(ai, spell("Living Death")));
    }

    @Test
    public void stratOverrulesBoardWipes() {
        addCards("Plains", 4, ai);
        final SpellAbility wrath = spell("Wrath of God");
        Assert.assertFalse(plays(wrath));
        behavior(always());
        Assert.assertTrue(plays(wrath));
    }

    private static DeckBehavior always() {
        return new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.PLAY;
            }
        };
    }

    /** The rule itself: Forge's own timing of removal depends on chance. */
    @Test
    public void removalIsKeptForWhatMatters() {
        final Card bear = creature("Runeclaw Bear", first);
        final SpellAbility murder = spell("Murder");
        murder.getTargets().add(bear);
        Assert.assertFalse(TableSpellBehavior.removalIsWorthIt(ai, murder));
        rules("mulligan");
        Assert.assertTrue(TableSpellBehavior.removalIsWorthIt(ai, murder), "without the rule");
        rules("all");
        final Card dragon = creature("Shivan Dragon", second);
        Assert.assertTrue(TableSpellBehavior.removalIsWorthIt(ai, murder));
        Assert.assertEquals(murder.getTargetCard(), dragon);
    }

    @Test
    public void whatMatters() {
        final Card bear = creature("Runeclaw Bear", first);
        Assert.assertFalse(TableSpellBehavior.matters(ai, bear));
        ai.setLife(2, null);
        Assert.assertTrue(TableSpellBehavior.matters(ai, bear), "it kills us");
        ai.setLife(40, null);
        creature("Craw Wurm", ai);
        first.setLife(6, null);
        Assert.assertTrue(TableSpellBehavior.matters(ai, bear), "the last blocker before a knockout");
        first.setLife(40, null);
        bear.setCommander(true);
        Assert.assertTrue(TableSpellBehavior.matters(ai, bear));
        Assert.assertFalse(TableSpellBehavior.matters(ai, addCard("Mind Stone", first)));
        Assert.assertFalse(TableSpellBehavior.matters(ai, addCard("Worn Powerstone", first)));
        Assert.assertTrue(TableSpellBehavior.matters(ai, addCard("Rhystic Study", first)));
    }

    @Test
    public void fullHandLowersTheBar() {
        final SpellAbility murder = spell("Murder");
        murder.getTargets().add(creature("Runeclaw Bear", first));
        addCardsToZone("Forest", 5, ai);
        Assert.assertFalse(TableSpellBehavior.removalIsWorthIt(ai, murder), "six cards");
        addCardsToZone("Forest", 1, ai);
        Assert.assertTrue(TableSpellBehavior.removalIsWorthIt(ai, murder));
    }

    private void addCardsToZone(final String name, final int count, final Player p) {
        for (int i = 0; i < count; i++) {
            addCardToZone(name, p, ZoneType.Hand);
        }
    }

    @Test
    public void stratOverrulesSaveRemoval() {
        addCards("Swamp", 3, ai);
        final Card bear = creature("Runeclaw Bear", first);
        final SpellAbility murder = spell("Murder");
        behavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return playOn(sa, bear);
            }
        });
        Assert.assertTrue(plays(murder));
    }

    @Test
    public void strongCreaturesAreAboveTheBar() {
        for (final String name : new String[] {"Craw Wurm", "Serra Angel", "Sun Titan"}) {
            final Card c = creature(name, first);
            Assert.assertTrue(TableSpellBehavior.matters(ai, c), name);
            first.getZone(ZoneType.Battlefield).remove(c);
        }
        for (final String name : new String[] {"Hill Giant", "Llanowar Elves", "Solemn Simulacrum"}) {
            Assert.assertFalse(TableSpellBehavior.matters(ai, creature(name, first)), name);
        }
    }

    @Test
    public void manaRocksComeFirst() {
        addCards("Plains", 3, ai);
        final SpellAbility ring = spell("Sol Ring");
        final SpellAbility signet = spell("Arcane Signet");
        final SpellAbility bear = spell("Savannah Lions");
        Assert.assertTrue(plays(ring) && plays(signet));
        final java.util.List<SpellAbility> all = new java.util.ArrayList<>(java.util.List.of(bear, ring));
        DeckBehavior.sortByPriority(ai, all);
        Assert.assertEquals(all.get(0), ring);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, first);
        Assert.assertFalse(TableSpellBehavior.isManaRockNow(ai, ring), "not our turn");
    }

    @Test
    public void whatIsAManaRock() {
        Assert.assertTrue(TableSpellBehavior.isManaRock(addCard("Mind Stone", ai)));
        Assert.assertFalse(TableSpellBehavior.isManaRock(addCard("Lotus Petal", ai)), "used up");
        Assert.assertFalse(TableSpellBehavior.isManaRock(addCard("Palladium Myr", ai)), "a creature");
        Assert.assertFalse(TableSpellBehavior.isManaRock(addCard("Skullclamp", ai)));
    }

    @Test
    public void keepDefenceWhenTheSwingBackHurts() {
        final Card giant = creature("Craw Wurm", ai);
        creature("Hill Giant", first).setTapped(true);
        ai.setLife(9, null);
        Assert.assertFalse(TableAttackBehavior.isNeededAtHome(ai, giant, new Combat(ai)), "3 of 9 is a third");
        ai.setLife(8, null);
        Assert.assertTrue(TableAttackBehavior.isNeededAtHome(ai, giant, new Combat(ai)));
        Assert.assertFalse(attacks(giant, second));
        giant.addIntrinsicKeyword("Vigilance");
        Assert.assertFalse(TableAttackBehavior.isNeededAtHome(ai, giant, new Combat(ai)));
    }

    @Test
    public void keepDefenceCountsWhoIsAlreadyAttacking() {
        final Card one = creature("Craw Wurm", ai);
        final Card two = creature("Craw Wurm", ai);
        creature("Hill Giant", first).setTapped(true);
        ai.setLife(8, null);
        final Combat combat = new Combat(ai);
        Assert.assertFalse(TableAttackBehavior.isNeededAtHome(ai, one, combat), "the other one can block");
        combat.addAttacker(one, second);
        Assert.assertTrue(TableAttackBehavior.isNeededAtHome(ai, two, combat));
    }

    @Test
    public void aDeckGoesBeforeKeepDefence() {
        final Card giant = creature("Craw Wurm", ai);
        creature("Hill Giant", first).setTapped(true);
        ai.setLife(8, null);
        Assert.assertFalse(attacks(giant, second));
        behavior(new DeckBehavior() {
            @Override
            protected Boolean attacks(final Player p, final Card attacker, final forge.game.GameEntity defender, final Combat combat) {
                return true;
            }
        });
        Assert.assertTrue(attacks(giant, second));
    }

    @Test
    public void expiringCardsGoFirst() {
        final Card swamp = addCardToZone("Swamp", ai, ZoneType.Library);
        final Card giant = addCardToZone("Hill Giant", ai, ZoneType.Library);
        game.getAction().moveToLibrary(swamp, 0, null);
        game.getAction().moveToLibrary(giant, 0, null);
        forge.game.ability.AbilityUtils.resolve(spell("Light Up the Stage"));
        game.getAction().checkStateEffects(true);
        final Card exiled = ai.getCardsIn(ZoneType.Exile).stream().filter(c -> c.getName().equals("Hill Giant")).findFirst().orElseThrow();
        Assert.assertFalse(TableSpellBehavior.expiresNow(ai, exiled), "also playable next turn");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai, game.getPhaseHandler().getTurn() + 3);
        Assert.assertTrue(TableSpellBehavior.expiresNow(ai, exiled));
        final Card inHand = addCardToZone("Mountain", ai, ZoneType.Hand);
        final forge.game.card.CardCollection lands = TableSpellBehavior.expiringFirst(ai, ComputerUtilAbility.getAvailableLandsToPlay(game, ai));
        Assert.assertEquals(lands.size(), 1);
        Assert.assertFalse(lands.contains(inHand));
        final SpellAbility late = exiled.getFirstSpellAbility();
        late.setActivatingPlayer(ai);
        final java.util.List<SpellAbility> all = new java.util.ArrayList<>(java.util.List.of(spell("Hill Giant"), late));
        DeckBehavior.sortByPriority(ai, all);
        Assert.assertEquals(all.get(0), late);
        rules("none");
        Assert.assertFalse(TableSpellBehavior.expiresNow(ai, exiled));
    }

    @Test
    public void deckGoesBeforeExpiringCards() {
        final SpellAbility other = spell("Hill Giant");
        behavior(new DeckBehavior() {
            @Override
            protected int priority(final Player p, final SpellAbility sa) {
                return sa == other ? 90 : 0;
            }
        });
        final java.util.List<SpellAbility> all = new java.util.ArrayList<>(java.util.List.of(spell("Grizzly Bears"), other));
        DeckBehavior.sortByPriority(ai, all);
        Assert.assertEquals(all.get(0), other);
    }

    @Test
    public void drawsWhenShortOfLands() {
        addCards("Island", 4, ai);
        final SpellAbility stock = spell("Stock Up");
        final SpellAbility giant = spell("Hill Giant");
        Assert.assertTrue(TableSpellBehavior.findsLandsNow(ai, stock));
        Assert.assertTrue(plays(stock));
        Assert.assertFalse(TableSpellBehavior.findsLandsNow(ai, giant));
        final java.util.List<SpellAbility> all = new java.util.ArrayList<>(java.util.List.of(giant, stock));
        DeckBehavior.sortByPriority(ai, all);
        Assert.assertEquals(all.get(0), stock);
        final Card land = addCardToZone("Island", ai, ZoneType.Hand);
        Assert.assertFalse(TableSpellBehavior.findsLandsNow(ai, stock), "a land in hand");
        ai.getZone(ZoneType.Hand).remove(land);
        addCards("Island", 2, ai);
        Assert.assertFalse(TableSpellBehavior.findsLandsNow(ai, stock), "six lands");
    }

    @Test
    public void drawingForLandsKeepsLifeAndTheRest() {
        addCards("Swamp", 4, ai);
        final SpellAbility whisper = spell("Night's Whisper");
        Assert.assertTrue(TableSpellBehavior.findsLandsNow(ai, whisper));
        ai.setLife(11, null);
        Assert.assertFalse(TableSpellBehavior.findsLandsNow(ai, whisper));
        Assert.assertTrue(TableSpellBehavior.findsLandsNow(ai, spell("Cultivate")));
        Assert.assertFalse(TableSpellBehavior.findsLandsNow(ai, spell("Stargaze")), "X");
        Assert.assertFalse(TableSpellBehavior.findsLandsNow(ai, spell("Together as One")), "a target");
        rules("none");
        Assert.assertFalse(TableSpellBehavior.findsLandsNow(ai, spell("Stock Up")));
    }

    @Test
    public void takesALandWhenShortOfThem() {
        addCards("Island", 3, ai);
        final SpellAbility alchemy = spell("Forbidden Alchemy");
        final CardCollection seen = new CardCollection(java.util.List.of(addCardToZone("Craw Wurm", ai, ZoneType.Library), addCardToZone("Mountain", ai, ZoneType.Library)));
        Assert.assertEquals(CardBehavior.choose(ai, alchemy, seen), seen.get(1));
        final Card land = addCardToZone("Island", ai, ZoneType.Hand);
        Assert.assertNull(CardBehavior.choose(ai, alchemy, seen), "a land in hand");
        ai.getZone(ZoneType.Hand).remove(land);
        behavior(new DeckBehavior() {
            @Override
            protected forge.game.GameEntity choose(final Player p, final SpellAbility sa, final java.util.Collection<? extends forge.game.GameEntity> options) {
                return seen.get(0);
            }
        });
        Assert.assertEquals(CardBehavior.choose(ai, alchemy, seen), seen.get(0), "the deck goes first");
    }

    @Test
    public void keepsTenCardsInTheLibrary() {
        addCards("Island", 7, ai);
        final int more = ai.getCardsIn(ZoneType.Library).size() - 14;
        for (int i = 0; i < more; i++) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
        final SpellAbility fact = spell("Fact or Fiction");
        final SpellAbility alchemy = spell("Forbidden Alchemy");
        final SpellAbility stock = spell("Stock Up");
        Assert.assertTrue(TableSpellBehavior.emptiesLibrary(ai, fact), "five of 14");
        Assert.assertFalse(plays(fact));
        Assert.assertFalse(TableSpellBehavior.emptiesLibrary(ai, alchemy), "four of 14");
        Assert.assertFalse(TableSpellBehavior.emptiesLibrary(ai, stock), "two of 14");
        Assert.assertFalse(TableSpellBehavior.emptiesLibrary(ai, spell("Hill Giant")));
        behavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.PLAY;
            }
        });
        Assert.assertTrue(plays(fact), "the deck goes first");
        behavior(null);
        rules("none");
        Assert.assertFalse(TableSpellBehavior.emptiesLibrary(ai, fact));
    }

    @Test
    public void whoCantLoseMayDrawEverything() {
        final int more = ai.getCardsIn(ZoneType.Library).size() - 5;
        for (int i = 0; i < more; i++) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
        final SpellAbility stock = spell("Stock Up");
        Assert.assertTrue(TableSpellBehavior.emptiesLibrary(ai, stock));
        addCard("Darksteel Angel", ai);
        game.getAction().checkStateEffects(true);
        Assert.assertFalse(TableSpellBehavior.emptiesLibrary(ai, stock));
    }

    @Test
    public void wipesThatExileOrDrawFirstCountToo() {
        addCards("Plains", 6, ai);
        for (final String name : new String[] {"Beyond the Quiet", "Shatter the Sky"}) {
            Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, spell(name)), Boolean.FALSE, name);
        }
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", i % 2 == 0 ? first : second);
        }
        creature("Runeclaw Bear", ai);
        for (final String name : new String[] {"Beyond the Quiet", "Shatter the Sky"}) {
            final SpellAbility wipe = spell(name);
            Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wipe), Boolean.TRUE, name);
            Assert.assertTrue(plays(wipe), name);
            final java.util.List<SpellAbility> both = new java.util.ArrayList<>(java.util.List.of(spell("Serra Angel"), wipe));
            DeckBehavior.sortByPriority(ai, both);
            Assert.assertEquals(both.get(0), wipe, "before creatures");
            behavior(new DeckBehavior() {
                @Override
                protected Advice judge(final Player p, final SpellAbility sa) {
                    return Advice.HOLD;
                }
            });
            Assert.assertFalse(plays(wipe), "the deck goes first");
            behavior(null);
        }
    }

    @Test
    public void manaForTheAttackTax() {
        addCards("Plains", 5, ai);
        creature("Serra Angel", ai);
        final SpellAbility spell = spell("Shivan Dragon");
        final SpellAbility small = spell("Runeclaw Bear");
        addCard("Ghostly Prison", first);
        Assert.assertFalse(TableSpellBehavior.takesAttackMana(ai, spell), "the other one is free to attack");
        addCard("Ghostly Prison", second);
        Assert.assertTrue(TableSpellBehavior.takesAttackMana(ai, spell));
        Assert.assertFalse(TableSpellBehavior.takesAttackMana(ai, small), "enough is left");
        behavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.PLAY;
            }
        });
        Assert.assertTrue(plays(spell("Baneslayer Angel")), "the deck goes first");
        behavior(null);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertFalse(TableSpellBehavior.takesAttackMana(ai, spell));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        rules("mulligan");
        Assert.assertFalse(TableSpellBehavior.takesAttackMana(ai, spell), "rule off");
    }

    @Test
    public void aWipeWaitsForAKnockout() {
        for (int i = 0; i < 3; i++) {
            creature("Serra Angel", second);
        }
        creature("Runeclaw Bear", ai);
        final SpellAbility wipe = spell("Day of Judgment");
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wipe), Boolean.TRUE);
        first.setLife(2, null);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wipe), Boolean.FALSE, "the bear knocks him out first");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wipe), Boolean.TRUE);
    }

    @Test
    public void promiseOfLoyaltyIsAWipe() {
        final SpellAbility promise = spell("Promise of Loyalty");
        for (int i = 0; i < 3; i++) {
            creature("Serra Angel", second);
        }
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, promise), Boolean.FALSE, "two are lost");
        creature("Serra Angel", second);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, promise), Boolean.TRUE);
        creature("Serra Angel", ai);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, promise), Boolean.TRUE, "we keep ours");
        creature("Shivan Dragon", ai);
        creature("Shivan Dragon", ai);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, promise), Boolean.FALSE);
    }

    @Test
    public void aCommanderThatMayBeCastForLessStaysInExile() {
        final Card angel = addCardToZone("Serra Angel", ai, ZoneType.Exile);
        angel.setCommander(true);
        Assert.assertFalse(TableSpellBehavior.staysInExile(ai, angel), "nothing lets us cast it");
        final Card effect = addCardToZone("Plains", ai, ZoneType.Command);
        effect.addRemembered(angel);
        effect.addStaticAbility("Mode$ Continuous | MayPlay$ True | MayPlayAltManaCost$ 2 | EffectZone$ Command | Affected$ Card.IsRemembered+nonLand | AffectedZone$ Exile");
        Assert.assertTrue(TableSpellBehavior.staysInExile(ai, angel));
        final SpellAbility sa = angel.getFirstSpellAbility();
        final forge.game.player.PlayerActionConfirmMode mode = forge.game.player.PlayerActionConfirmMode.ChangeZoneToAltDestination;
        Assert.assertFalse(((PlayerControllerAi) ai.getController()).getAi().confirmAction(sa, mode, "", null));
        rules("mulligan");
        Assert.assertTrue(((PlayerControllerAi) ai.getController()).getAi().confirmAction(sa, mode, "", null), "rule off");
    }

    @Test
    public void theTappedLandWhenNothingNeedsTheMana() {
        final Card forest = addCardToZone("Forest", ai, ZoneType.Hand);
        final Card bivouac = addCardToZone("Frontier Bivouac", ai, ZoneType.Hand); // green, blue or red
        addCards("Forest", 2, ai);
        addCardToZone("Shivan Dragon", ai, ZoneType.Hand);
        final CardCollection lands = new CardCollection(java.util.List.of(forest, bivouac));
        Assert.assertEquals(TableSpellBehavior.tappedLand(ai, lands, bivouac::equals), bivouac);
        Assert.assertNull(TableSpellBehavior.tappedLand(ai, lands, c -> false));
        addCardToZone("Nightmare", ai, ZoneType.Hand);
        addCardToZone("Phantom Warrior", ai, ZoneType.Hand); // {1}{U}{U}
        Assert.assertEquals(TableSpellBehavior.tappedLand(ai, lands, bivouac::equals), bivouac, "no blue mana from a Forest");
        final Card shade = addCard("Frozen Shade", ai); // {B}: +1/+1
        Assert.assertNull(TableSpellBehavior.tappedLand(ai, lands, bivouac::equals), "it can use the mana");
        game.getAction().exile(shade, null, null);
        addCardToZone("Centaur Courser", ai, ZoneType.Hand);
        Assert.assertNull(TableSpellBehavior.tappedLand(ai, lands, bivouac::equals), "the third mana casts it");
        rules("mulligan");
        Assert.assertNull(TableSpellBehavior.tappedLand(ai, lands, bivouac::equals), "rule off");
    }


    @Test
    public void wipeDoesNotCountWhatIsMadeIndestructible() {
        final SpellAbility wrath = spell("Wrath of God");
        for (int i = 0; i < 3; i++) {
            creature("Craw Wurm", first);
        }
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.TRUE);
        creature("Selfless Spirit", first);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.FALSE, "only the Spirit is lost");
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, spell("Languish")), Boolean.TRUE, "indestructible doesn't help against -4/-4");
    }

    @Test
    public void wipeIsNotForSmallCreatures() {
        final SpellAbility wrath = spell("Wrath of God");
        for (int i = 0; i < 5; i++) {
            creature("Llanowar Elves", first);
        }
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.FALSE, "5 power");
        creature("Llanowar Elves", second);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wrath), Boolean.TRUE);
    }
}
