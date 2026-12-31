package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.Feat;
import forge.game.card.Card;
import forge.game.cost.CostAdjustment;
import forge.game.keyword.Keyword;
import forge.game.mana.ManaCostBeingPaid;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.List;

import static forge.adventure.champion.ChampionPart.named;
import static org.testng.Assert.*;

/** Cross-slot interactions that need a running game, including payment decisions and zone changes. */
public class AdventureChampionInteractionTest extends ChampionGameTestBase {
    private static Card put(Player p, ZoneType zone, ChampionBuild build) {
        Card card = Card.fromPaperCard(build.card(), p);
        p.getZone(zone).add(card);
        return card;
    }

    @Test
    public void slotCostDependsOnOccupiedSlotsAndIsIncludedBeforeGenericReductions() {
        var body = baseBuild("Construct");
        var parts = List.of("Claws", "Fast", "Courage", "Undying");
        int[] expected = {2, 2, 3, 3, 4};
        for (int mask = 0; mask < 16; mask++) {
            var build = body;
            for (int i = 0; i < parts.size(); i++) {
                if ((mask & (1 << i)) != 0) build = build.with(named(parts.get(i)), true);
            }
            assertEquals(build.card().getMainFace().getManaCost().getCMC(), expected[Integer.bitCount(mask)]);
        }
        var two = baseBuild("Elf", "Plating", "Fast").with(named("Elf"), true);
        assertEquals(two.card().getMainFace().getManaCost().toString(), "{R}{G}");
        assertEquals(two.with(named("Claws"), false).slotCost(), 1);
        assertEquals(two.without(Slot.Arms).slotCost(), 0);
    }

    @Test
    public void fullBuildsIncludeBothSlotCostsAndOneHeartDiscount() {
        var white = ChampionBuild.starter();
        for (String part : List.of("Dawnlight", "Fervent", "Dawnblade", "Last Stand", "Dawnheart")) {
            white = white.with(named(part), true);
        }
        assertEquals(white.card().getMainFace().getManaCost().toString(), "{3}{W}");
        assertEquals(white.with(named("Saint"), true).card().getMainFace().getManaCost().toString(), "{3}");
        var ramp = ChampionBuild.starter();
        for (String part : List.of("Elf", "Pack Alpha", "Forge Hammer", "Pioneer", "Groveheart")) {
            ramp = ramp.with(named(part), true);
        }
        assertEquals(ramp.card().getMainFace().getManaCost().toString(), "{3}{G}");
        assertEquals(ramp.with(named("Explorer"), true).card().getMainFace().getManaCost().toString(), "{3}");
    }

    @Test
    public void paymentMasteriesCountKeywordsOnYourSpellsRegardlessOfPayment() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 6);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());

        castSpell(p, "Triplicate Spirits");
        castSpell(p, "Reverse Engineer");
        castSpell(p, "Treasure Cruise");
        castSpell(p.getSingleOpponent(), "Siege Wurm");
        castSpell(p, put(p, ZoneType.Hand, baseBuild("Construct", "Call to Arms", "Artificer's Kit", "Sunken")));
        var earned = settle(game, battle);
        for (var name : List.of("Call to Arms", "Artificer's Kit", "Sunken")) {
            var part = named(name);
            boolean apex = !name.equals("Artificer's Kit");
            assertEquals(part.stage(), apex ? "Apex" : "Late", name);
            assertEquals(part.target(), apex ? 30 : 20, name);
            assertEquals(part.masteryTarget(), apex ? 50 : 35, name);
            assertEquals(earned.get(part.masteryFeat()), Integer.valueOf(2), name);
        }
        assertEquals(named("Call to Arms").masteryFeat(), Feat.CONVOKE);
        assertEquals(named("Artificer's Kit").masteryFeat(), Feat.IMPROVISE);
        assertEquals(named("Sunken").masteryFeat(), Feat.DELVE);
    }

    @Test
    public void convokePaysTheMatchingColorAndImproviseOnlyPaysGenericMana() {
        for (boolean convoke : List.of(false, true)) {
            for (boolean mastery : List.of(false, true)) {
                var game = initAndCreateGame();
                var p = game.getPlayers().get(1);
                game.getPhaseHandler().devModeSet(PhaseType.MAIN2, p, false);
                var white = addCard("Savannah Lions", p);
                var tapped = addCard("Ornithopter", p);
                tapped.setTapped(true);
                var helper = addCard("Memnite", p);
                var part = named(convoke ? "Call to Arms" : "Artificer's Kit");
                Card card = put(p, ZoneType.Hand, baseBuild("Soldier").with(part, mastery));
                var spell = card.getSpells().get(0);
                spell.setActivatingPlayer(p);
                assertTrue(card.hasKeyword(convoke ? Keyword.CONVOKE : Keyword.IMPROVISE));
                int value = card.getCMC();
                var cost = new ManaCostBeingPaid(card.getManaCost());
                CostAdjustment.adjust(cost, spell, p, null, false, false);
                assertEquals(cost.getConvertedManaCost(), value - (convoke ? 2 : 1));
                assertTrue(helper.isTapped());
                assertEquals(white.isTapped(), convoke);
                assertEquals(card.getCMC(), value);
                if (!convoke && mastery) assertEquals(cost.toManaCost().toString(), "{W}");
            }
        }
    }

    @Test
    public void unearthAndCyclingUseRankSpecificActivationCosts() {
        for (boolean mastery : List.of(false, true)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p, false);
            addCardsToLibrary(p, 8);
            var runner = put(p, ZoneType.Graveyard, baseBuild("Construct", "Researcher").with(named("Grave Rush"), mastery));
            var unearth = runner.getNonManaAbilities().stream().filter(sa -> sa.isActivatedAbility()).findFirst().orElseThrow();
            unearth.setActivatingPlayer(p);
            assertEquals(unearth.getPayCosts().getTotalMana().getCMC(), mastery ? 3 : 4);
            game.getStack().add(unearth);
            resolveTriggers(game);
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
            assertTrue(p.getCreaturesInPlay().get(0).hasKeyword(Keyword.HASTE));
            phase(p, PhaseType.END_OF_TURN);
            assertEquals(p.getCardsIn(ZoneType.Exile).size(), 1);
            assertTrue(p.getCreaturesInPlay().isEmpty());
            var c = put(p, ZoneType.Hand, baseBuild("Green Titan").with(named("Trail Guide"), mastery));
            var cycle = c.getNonManaAbilities().stream().filter(sa -> sa.isActivatedAbility()).findFirst().orElseThrow();
            cycle.setActivatingPlayer(p);
            assertEquals(cycle.getPayCosts().getTotalMana().getCMC(), mastery ? 1 : 2);
            // Pay the discard cost before resolving the search, even with a huge body.
            game.getAction().moveToGraveyard(c, cycle);
            game.getStack().add(cycle);
            resolveTriggers(game);
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
            assertTrue(p.getCardsIn(ZoneType.Hand).stream().allMatch(Card::isBasicLand));
        }
    }

    @Test
    public void growthRingsDrawsOnlyOnceForTheFirstBatchOfCountersOnThisCreature() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 6);
        var host = play(p, baseBuild("Construct", "Growth Rings"));
        var other = addCard("Runeclaw Bear", p.getSingleOpponent());
        castSpell(p, "Battlegrowth", other);
        assertTrue(p.getCardsIn(ZoneType.Hand).isEmpty());
        castSpell(p, "Dragonscale Boon", host);
        assertEquals(host.getNetPower(), 4);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        castSpell(p, "Battlegrowth", host);
        assertEquals(host.getNetPower(), 5);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
    }

    @Test
    public void recallChoosesOnlyYourOwnSpells() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardToZone("Divination", p.getSingleOpponent(), ZoneType.Graveyard);
        addCardToZone("Runeclaw Bear", p, ZoneType.Graveyard);
        play(p, baseBuild("Wizard", "Spell Recall"));
        assertTrue(p.getCardsIn(ZoneType.Hand).isEmpty());
        addCardToZone("Lightning Bolt", p, ZoneType.Graveyard);
        play(p, baseBuild("Wizard", "Spell Recall"));
        assertEquals(p.getCardsIn(ZoneType.Hand).get(0).getName(), "Lightning Bolt");
    }

    @Test
    public void targetedEntryEffectsDoNotHitFriendlyCreaturesOrPlayers() {
        for (boolean mastery : List.of(false, true)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var foe = p.getSingleOpponent();
            var ally = addCard("Savannah Lions", p);
            play(p, baseBuild("Construct", "Reaper's Brand", "Ember Breath"));
            assertTrue(ally.isInPlay());
            var target = addCard(mastery ? "Runeclaw Bear" : "Savannah Lions", foe);
            play(p, baseBuild("Construct").with(named("Ember Breath"), mastery));
            assertTrue(foe.getCreaturesInPlay().isEmpty(), target.toString());
            addCard("Ancient Brontodon", foe);
            play(p, baseBuild("Construct").with(named("Reaper's Brand"), mastery));
            assertTrue(foe.getCreaturesInPlay().isEmpty());
            assertEquals(foe.getLife(), foe.getStartingLife());
        }
    }

    @Test
    public void delveLeavesTheBlueAndExilesOnlyYourOwnCards() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        for (int i = 0; i < 5; i++) addCardToZone("Forest", p, ZoneType.Graveyard);
        addCardToZone("Island", p.getSingleOpponent(), ZoneType.Graveyard);
        var c = put(p, ZoneType.Hand, baseBuild("Construct", "Sunken"));
        var sa = c.getSpells().get(0);
        sa.setActivatingPlayer(p);
        var cost = new ManaCostBeingPaid(c.getManaCost());
        CostAdjustment.adjust(cost, sa, p, null, false, false);
        assertEquals(cost.toManaCost().toString(), "{U}");
        assertEquals(p.getCardsIn(ZoneType.Exile).size(), 4);
        assertEquals(p.getSingleOpponent().getCardsIn(ZoneType.Graveyard).size(), 1);
    }
}
