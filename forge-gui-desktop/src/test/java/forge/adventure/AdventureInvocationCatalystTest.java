package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.Soulforge;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.SaveFileData;
import forge.deck.Deck;
import forge.game.GameActionUtil;
import forge.game.card.Card;
import forge.game.cost.CostAdjustment;
import forge.game.cost.CostPartMana;
import forge.game.cost.CostPayment;
import forge.game.cost.PaymentDecision;
import forge.game.keyword.Keyword;
import forge.game.mana.ManaCostBeingPaid;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.OptionalCost;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static forge.adventure.champion.InvocationCore.*;
import static forge.adventure.champion.InvocationModifier.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.testng.Assert.*;

public class AdventureInvocationCatalystTest extends ChampionGameTestBase {
    private static InvocationBuild build(InvocationCore core) {
        return new InvocationBuild(core, false, true, null);
    }

    private static SpellAbility spell(Player player, InvocationBuild build) {
        var card = Card.fromPaperCard(build.card(), player);
        player.getZone(ZoneType.Hand).add(card);
        var ability = card.getSpells().get(0);
        ability.setActivatingPlayer(player);
        return ability;
    }

    private static int payable(SpellAbility spell, boolean preview) {
        var cost = new ManaCostBeingPaid(spell.getHostCard().getManaCost());
        CostAdjustment.adjust(cost, spell, spell.getActivatingPlayer(), null, preview, false);
        return cost.getConvertedManaCost();
    }

    @Test
    public void deckSavesRestoreManaProvidersBeforeCheckingTheDiscount() {
        var forge = new Soulforge();
        var progress = forge.progress();
        var buyer = mock(AdventurePlayer.class);
        when(buyer.getShards()).thenReturn(1000);
        var events = new EnumMap<Feat, Integer>(Feat.class);
        for (var feat : Feat.values()) events.put(feat, 1000);
        for (int round = 0; round < 180; round++) {
            progress.record(events, true);
            if (progress.ready(Growth)) assertTrue(progress.master(buyer, Growth));
            for (var part : InvocationModifier.values()) {
                if (progress.ready(part)) assertTrue(progress.purchase(buyer, part, progress.unlocked(part)));
            }
        }
        for (var part : CATALYSTS) assertTrue(progress.mastered(part), part.name());
        var one = new Deck("Discount");
        var two = new Deck("Improvisation");
        var blue = build(Growth).with(Insight, true).with(TidePrism, true);
        var second = build(Growth).with(Ingenuity, false);
        assertEquals(blue.cost(true), "{G}{U}");
        assertNull(blue.without(Insight).part(Slot.Catalyst));
        assertNull(blue.with(WarDrums, true).part(Slot.Catalyst));
        assertTrue(forge.equipInvocation(one, blue));
        assertTrue(forge.equipInvocation(two, second));
        one.getMain().add(blue.card());
        var data = new SaveFileData();
        forge.save(data, List.of(one, two));
        forge.load(data, List.of(one, two));
        assertEquals(forge.invocation(one), blue);
        assertEquals(forge.invocation(two), second);
        assertEquals(one.getMain().count(blue.card()), 1);
    }

    @Test
    public void staleMasteryRecoversAPlayableSpellWithoutDroppingTheNameOrRemainingParts() {
        var forge = new Soulforge();
        qualify(forge.progress(), Condense, Condense.target());
        var buyer = mock(AdventurePlayer.class);
        when(buyer.getShards()).thenReturn(1000);
        assertTrue(forge.progress().purchase(buyer, Condense, false));

        var old = new SaveFileData();
        old.store("core", Dampen.name());
        old.store("mastered", true);
        old.store("name", "Mist Screen");
        old.store("instant", true);
        old.store("Shape", Split.name());
        old.store("Catalyst", Condense.name());
        old.store("section", "Main");
        var file = new SaveFileData();
        var deck = new Deck("Retain");
        forge.save(file, List.of(deck));
        var saved = file.readSubData("soulforge");
        saved.store("invocation:0", old);
        file.store("soulforge", saved);
        forge.load(file, List.of(deck));

        var expected = new InvocationBuild(Dampen, true, false, "Mist Screen").with(Split, false);
        assertFalse(expected.with(Condense, false).hasEffect());
        assertEquals(forge.invocation(deck), expected);
        assertEquals(deck.getMain().count(expected.card()), 1);
    }

    @Test
    public void spendingAllMagnitudeOmitsTheCoreAndItsTargetsButKeepsIndependentSteps() {
        for (var core : List.of(Erosion, Study, Survey, GraveMarch, Tithe, Armory, Plague, Compass, Brood, Forage)) {
            var empty = new InvocationBuild(core, false, false, null).with(Condense, false);
            assertFalse(empty.hasEffect(), core.name());
            assertTrue(empty.card().getMainFace().getOracleText().contains("No effect"));
            var finish = empty.with(Glimpse, true);
            assertTrue(finish.hasEffect());
            assertEquals(finish.card().getMainFace().getOracleText(), "Scry 1.");
        }
        var kindle = new InvocationBuild(Kindle, false, false, null).with(Condense, false);
        assertFalse(kindle.with(Provisions, false).card().getMainFace().getOracleText().contains("Add"));
        assertTrue(kindle.with(Provisions, true).card().getMainFace().getOracleText().contains("Add"));
        assertFalse(new InvocationBuild(Plague, false, false, null).with(Condense, false).with(Selective, true).hasEffect());
        assertTrue(build(BorrowedTime).with(Condense, false).hasEffect());
    }

    @Test
    public void eachPrismRemovesExactlyOneMatchingPipAndCanLeaveARealZeroCost() {
        var prisms = List.of(DawnPrism, TidePrism, DuskPrism, FlamePrism, GrovePrism);
        assertEquals(CATALYSTS.stream().filter(InvocationModifier::removesColor).toList(), prisms);
        assertTrue(prisms.stream().allMatch(p -> p.stage().equals("Apex")));
        var cores = List.of(Armory, Foresight, Burial, Impulse, Forage);
        for (int i = 0; i < cores.size(); i++) {
            var p = initAndCreateGame().getPlayers().get(1);
            addCardsToLibrary(p, 10);
            var prism = prisms.get(i);
            var original = build(cores.get(i));
            assertFalse(build(Compass).fits(prism));
            for (boolean rank : List.of(false, true)) {
                var discounted = original.with(prism, rank);
                assertEquals(discounted.magnitude(), original.magnitude() - (rank ? 0 : 1));
                assertEquals(discounted.cost(false), "{0}");
                var cast = spell(p, discounted);
                assertEquals(cast.getHostCard().getManaCost().toString(), "{0}");
                assertFalse(cast.getHostCard().getManaCost().isNoCost());
                castSpell(p, cast.getHostCard());
            }
        }
        assertEquals(build(Lens).with(Condense, true).cost(false), "{1}");
        assertEquals(build(Lens).with(Offering, true).cost(false), "{0}");
        assertEquals(build(Rebound).with(Condense, true).cost(true), "{U}");
        assertEquals(build(Study).with(TidePrism, true).cost(false), "{U}");
        assertEquals(build(Pardon).with(DawnPrism, true).cost(true), "{3}{B}");
        assertEquals(build(Trailblaze).with(Wayfinding, true).with(GrovePrism, true).cost(false), "{G}");
        assertThrows(IllegalArgumentException.class, () -> build(Spark).with(TidePrism, true));
    }

    @Test
    public void conditionalDiscountsAreCheckedAtCastTimeWithoutChangingThePrinting() {
        for (var part : List.of(Blessing, Flow, DeathKnell, Warpath, Instinct, Canopy)) {
            var p = initAndCreateGame().getPlayers().get(1);
            var initial = build(Archives).withSpeed(true);
            var base = spell(p, initial.with(part, false));
            var master = spell(p, initial.with(part, true));
            assertEquals(payable(base, true), 6, part.name());
            assertEquals(payable(master, true), 6, part.name());
            switch (part) {
                case Blessing -> p.gainLife(1, null, null);
                case Flow -> {
                    addCardsToLibrary(p, 3);
                    p.drawCard();
                    assertEquals(payable(master, true), 6);
                    p.drawCard();
                }
                case DeathKnell -> p.getGame().getAction().moveToGraveyard(addCard("Runeclaw Bear", p.getSingleOpponent()), null);
                case Warpath -> p.addCreaturesAttackedThisTurn(addCard("Runeclaw Bear", p), p.getSingleOpponent());
                case Instinct -> addCard("Craw Wurm", p);
                case Canopy -> {
                    for (int i = 0; i < 5; i++) addCard("Forest", p);
                    assertEquals(payable(master, true), 6);
                    addCard("Forest", p);
                }
                default -> throw new AssertionError(part);
            }
            assertEquals(payable(base, true), part == Canopy ? 3 : 5, part.name());
            assertEquals(payable(master, true), part == Canopy ? 2 : 4, part.name());
            assertEquals(master.getHostCard().getCMC(), 6);
            assertEquals(payable(spell(p, build(Study).with(part, true)), true), 2);
        }
    }

    @Test
    public void nativeAdditionalCostsRequireAndConsumeRealResourcesBeforeResolution() {
        for (var part : List.of(VotiveRite, BloodInk, Offering, Kindling, Uproot)) {
            var p = initAndCreateGame().getPlayers().get(1);
            var spell = spell(p, build(Compass).with(part, true));
            var cost = spell.getPayCosts();
            if (part == BloodInk) p.setLife(3, null);
            assertFalse(CostPayment.canPayAdditionalCosts(cost, spell, false), part.name());
            var source = switch (part) {
                case Kindling -> addCardToZone("Forest", p, ZoneType.Hand);
                case Uproot -> addCard("Forest", p);
                case BloodInk -> {
                    p.setLife(10, null);
                    yield null;
                }
                default -> addCard("Runeclaw Bear", p);
            };
            assertTrue(CostPayment.canPayAdditionalCosts(cost, spell, false), part.name());
            var payment = cost.getCostParts().stream().filter(x -> !(x instanceof CostPartMana)).findFirst().orElseThrow();
            var decision = source == null ? PaymentDecision.number(4) : PaymentDecision.card(source);
            assertTrue(payment.payAsDecided(p, decision, spell, false), part.name());
            switch (part) {
                case BloodInk -> assertEquals(p.getLife(), 6);
                case VotiveRite -> assertTrue(source.isTapped());
                case Uproot -> assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
                case Offering, Kindling -> assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
                default -> throw new AssertionError(part);
            }
        }
    }

    @Test
    public void apexCatalystsRequireSeparateUnlockAndKeywordWins() {
        var progress = new Soulforge().progress();
        var buyer = mock(AdventurePlayer.class);
        when(buyer.getShards()).thenReturn(100);
        qualify(progress, Blessing, Blessing.target());
        qualify(progress, DeathKnell, DeathKnell.target());
        qualify(progress, Flow, Flow.target());
        for (var prerequisite : List.of(MnemonicEcho, Refrain)) {
            qualify(progress, prerequisite, prerequisite.target());
            assertTrue(progress.purchase(buyer, prerequisite, false));
        }
        var catalysts = List.of(Choir, BuriedFuel, Infiltration);
        var resources = Map.of(Feat.TOKEN, 6, Feat.GRAVE_SIZE, 9, Feat.SMALL_HIT, 3);
        var casts = Map.of(Feat.CONVOKE, 1, Feat.DELVE, 1, Feat.CIPHER, 1);
        progress.record(Map.of(Feat.TOKEN, 5, Feat.GRAVE_SIZE, 8, Feat.SMALL_HIT, 2), true);
        progress.record(resources, false);
        wins(progress, 29, resources);
        for (var part : catalysts) {
            assertEquals(part.stage(), "Apex");
            assertEquals(progress.count(part), 29);
            assertFalse(progress.ready(part));
        }
        progress.record(resources, true);
        progress.record(casts, true);
        for (var part : catalysts) {
            assertTrue(progress.purchase(buyer, part, false));
            assertEquals(progress.count(part), 0);
        }
        wins(progress, 49, casts);
        assertFalse(progress.ready(Choir));
        assertFalse(progress.ready(BuriedFuel));
        progress.record(Map.of(Feat.CONVOKE, 1), true);
        assertTrue(progress.ready(Choir));
        assertFalse(progress.ready(BuriedFuel));
        progress.record(Map.of(Feat.DELVE, 1), true);
        assertTrue(progress.ready(BuriedFuel));
        assertFalse(progress.ready(Infiltration));
        progress.record(Map.of(Feat.CIPHER, 1), true);
        assertTrue(progress.ready(Infiltration));
    }

    @Test
    public void alternativePaymentsConsumeTheRightResourceAndCountAsKeywordCasts() {
        for (var part : List.of(Choir, Ingenuity, BuriedFuel)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            var payment = switch (part) {
                case Choir -> addCard("Runeclaw Bear", p);
                case Ingenuity -> addCard("Bonesplitter", p);
                case BuriedFuel -> addCardToZone("Forest", p, ZoneType.Graveyard);
                default -> throw new AssertionError(part);
            };
            var cast = spell(p, build(Compass).with(part, true));
            assertEquals(payable(cast, false), 1, part.name());
            if (part == BuriedFuel) assertEquals(p.getCardsIn(ZoneType.Exile).size(), 1);
            else assertTrue(payment.isTapped(), part.name());
            addCardsToLibrary(p, 5);
            castSpell(p, cast.getHostCard());
            assertEquals(settle(game, battle).get(part.masteryFeat()).intValue(), 1, part.name());
        }
    }

    private static void putOnStack(SpellAbility cast) {
        var game = cast.getActivatingPlayer().getGame();
        cast.setHostCard(game.getAction().moveToStack(cast.getHostCard(), cast));
        game.getStack().add(cast);
        resolveTriggers(game);
    }

    @Test
    public void buybackAndReplicateUseTheNativeOptionalPaymentAndRepeatTheWholeSpell() {
        var p = initAndCreateGame().getPlayers().get(1);
        var base = build(GraveMarch).with(Escort, true);
        var buyback = spell(p, base.with(Refrain, true));
        var paid = GameActionUtil.addOptionalCosts(buyback, GameActionUtil.getOptionalCostValues(buyback));
        assertTrue(paid.isOptionalCostPaid(OptionalCost.Buyback));
        assertEquals(paid.getPayCosts().toSimpleString(), "{4}{W}{B}{B}");
        putOnStack(paid);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        assertEquals(p.getCreaturesInPlay().size(), 3);

        var repeat = spell(p, base.with(ChainReaction, true));
        var keyword = repeat.getHostCard().getKeywords(Keyword.REPLICATE).iterator().next();
        assertEquals(keyword.getOriginal(), "Replicate:1 W B B");
        repeat.setOptionalKeywordAmount(keyword, 2);
        putOnStack(repeat);
        assertEquals(p.getCreaturesInPlay().size(), 12);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
    }

    @Test
    public void cipherEncodesAfterResolutionAndRepeatsTheWholeSpellOnlyOnCombatHits() {
        assertEquals(Infiltration.stage(), "Apex");
        for (boolean rank : List.of(false, true)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var opponent = p.getSingleOpponent();
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            var invocation = build(Warren).with(Infiltration, rank).with(Cinders, true);
            assertEquals(invocation.cost(false), (rank ? "{1}" : "{2}") + "{U}{R}{R}{R}");
            assertEquals(invocation.magnitudeCalculation(), "M = 3 - 1 + 0 (2)");
            var cast = spell(p, invocation);
            assertTrue(cast.getHostCard().hasKeyword(Keyword.CIPHER));
            int life = opponent.getLife();
            putOnStack(cast);
            assertEquals(p.getCreaturesInPlay().size(), 2);
            assertEquals(life - opponent.getLife(), 2);
            var encoded = p.getCardsIn(ZoneType.Exile).getFirst();
            var carrier = encoded.getEncodingCard();
            assertTrue(carrier.hasEncodedCard(encoded));
            hit(carrier, opponent, 1, false);
            assertEquals(p.getCreaturesInPlay().size(), 2);
            phase(p, PhaseType.COMBAT_DAMAGE);
            for (int hits = 1; hits <= 3; hits++) {
                hit(carrier, opponent, 1, true);
                assertEquals(p.getCreaturesInPlay().size(), 2 + 2 * hits);
                assertEquals(life - opponent.getLife(), 3 + 3 * hits);
                assertEquals(p.getCardsIn(ZoneType.Exile).size(), 1);
                assertTrue(carrier.hasEncodedCard(encoded));
            }
            var feats = settle(game, battle);
            assertTrue(Infiltration.unlockGoal().met(feats));
            assertTrue(Infiltration.masteryGoal().met(feats));
        }
    }

    @Test
    public void cipherCanResolveWithoutACreatureAndDropsFromUnsuitableCores() {
        var invocation = build(Study).withSpeed(true).with(Infiltration, true);
        for (var core : List.of(BorrowedTime, Onslaught, Leak, Resonance, Denial, Truce, EchoBlast)) {
            assertFalse(build(core).fits(Infiltration), core.name());
            assertNull(invocation.withCore(core, true).part(Slot.Catalyst));
        }
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        addCardsToLibrary(p, 4);
        putOnStack(spell(p, invocation));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
        assertTrue(p.getCardsIn(ZoneType.Exile).isEmpty());
        castSpell(p, "Last Thoughts");
        assertEquals(settle(game, battle).get(Feat.CIPHER).intValue(), 2);
    }

    @Test
    public void stormCopiesTheEntireSpellForBothPlayersCastsButOnlyTheOriginalCountsTowardProgress() {
        assertFalse(build(BorrowedTime).fits(Stormcall));
        assertEquals(Stormcall.stage(), "Apex");
        for (boolean rank : List.of(false, true)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var opponent = p.getSingleOpponent();
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            var invocation = build(Warren).with(Stormcall, rank).with(Cinders, true);
            assertNull(invocation.withCore(BorrowedTime, true).part(Slot.Catalyst));
            assertEquals(invocation.cost(false), (rank ? "{2}" : "{3}") + "{R}{R}{R}{R}");
            assertEquals(invocation.magnitudeCalculation(), "M = 3 - 1 + 0 (2)");
            var cast = spell(p, invocation);
            assertTrue(cast.getHostCard().hasKeyword(Keyword.STORM));
            castSpell(p, "Memnite");
            castSpell(opponent, "Ornithopter");
            castSpell(p, "Memnite");
            int life = opponent.getLife();
            putOnStack(cast);
            assertEquals(p.getCreaturesInPlay().stream().filter(c -> c.isToken() && c.hasKeyword(Keyword.HASTE)).count(), 8L);
            assertEquals(life - opponent.getLife(), 8);
            var feats = settle(game, battle);
            assertEquals(feats.get(Feat.STORM).intValue(), 1);
            assertEquals(feats.get(Feat.SPELL).intValue(), 1);
        }
    }

    @Test
    public void stormcallUsesTheBusiestTurnAndExcludesOpponentsAndCopies() {
        for (int casts : List.of(6, 7, 14)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var other = p.getSingleOpponent();
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p, 1);
            castSpell(other, "Ornithopter");
            for (int i = 1; i < casts; i++) castSpell(p, "Memnite");
            putOnStack(spell(p, build(Warren).with(Stormcall, false)));
            game.getPhaseHandler().devModeSet(PhaseType.MAIN1, other, 2);
            for (int i = 0; i < 6; i++) castSpell(p, "Angel's Mercy");
            var feats = settle(game, battle);
            assertEquals(feats.get(Feat.SPELLS_IN_TURN).intValue(), casts);
            assertEquals(Stormcall.unlockGoal().met(feats), casts >= 7);
        }
    }

    @Test
    public void flashbackPaysForTheFinalAssemblyAndRetraceRequiresAnotherLand() {
        for (boolean rank : List.of(false, true)) {
            var p = initAndCreateGame().getPlayers().get(1);
            var build = build(GraveMarch).with(WarDrums, true).with(MnemonicEcho, rank);
            assertTrue(build.card().coreDescription().contains("Flashback " + (rank ? "" : "{2}") + "{B}{B}{R}"));
            putOnStack(spell(p, build));
            var used = p.getCardsIn(ZoneType.Graveyard).getFirst().getSpells().get(0);
            used.setActivatingPlayer(p);
            var flashback = GameActionUtil.getAlternativeCosts(used, p, false).get(0);
            assertEquals(flashback.getPayCosts().toSimpleString(), (rank ? "" : "{2}") + "{B}{B}{R}");
            putOnStack(flashback);
            assertEquals(p.getCreaturesInPlay().size(), 4);
            assertEquals(p.getCardsIn(ZoneType.Exile).size(), 1);

            putOnStack(spell(p, build(GraveMarch).with(DeepRoots, rank)));
            var grave = p.getCardsIn(ZoneType.Graveyard).getFirst().getSpells().get(0);
            grave.setActivatingPlayer(p);
            var retrace = GameActionUtil.addOptionalCosts(grave, GameActionUtil.getOptionalCostValues(grave));
            assertTrue(retrace.isOptionalCostPaid(OptionalCost.Retrace));
            assertFalse(CostPayment.canPayAdditionalCosts(retrace.getPayCosts(), retrace, false));
            addCardToZone("Forest", p, ZoneType.Hand);
            assertTrue(CostPayment.canPayAdditionalCosts(retrace.getPayCosts(), retrace, false));
        }
    }

    @Test
    public void manaProducersCannotFundTheirOwnUnlimitedBuyback() {
        for (var core : List.of(Kindle, Brood)) {
            var engine = build(core).with(GrandScale, true);
            assertFalse(engine.fits(Refrain));
            assertThrows(IllegalArgumentException.class, () -> engine.with(Refrain, true));
            assertNull(build(Study).with(Refrain, true).withCore(core, true).part(Slot.Catalyst));
            assertTrue(engine.fits(Afterglow));
            assertTrue(engine.fits(MnemonicEcho));
        }
    }

    @Test
    public void reboundWaitsForOurUpkeepAndRejectsImpossibleSecondCasts() {
        var p = initAndCreateGame().getPlayers().get(1);
        putOnStack(spell(p, build(GraveMarch).with(Afterglow, true)));
        assertEquals(p.getCreaturesInPlay().size(), 2);
        assertEquals(p.getCardsIn(ZoneType.Exile).size(), 1);
        phase(p.getSingleOpponent(), PhaseType.UPKEEP);
        assertEquals(p.getCreaturesInPlay().size(), 2);
        phase(p, PhaseType.UPKEEP);
        assertEquals(p.getCreaturesInPlay().size(), 4);
        assertTrue(p.getCardsIn(ZoneType.Exile).isEmpty());
        for (var core : List.of(BorrowedTime, Truce, Deluge, WarCry, Onslaught, EchoBlast)) {
            assertFalse(build(core).fits(Afterglow), core.name());
            assertNull(build(GraveMarch).with(Afterglow, true).withCore(core, true).part(Slot.Catalyst));
        }
        assertFalse(build(Growth).with(BattleLine, true).fits(Afterglow));
        assertNull(build(Growth).with(Afterglow, true).with(BattleLine, true).part(Slot.Catalyst));
    }
}
