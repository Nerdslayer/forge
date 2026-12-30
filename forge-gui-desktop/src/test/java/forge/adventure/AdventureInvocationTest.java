package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.Feat;
import forge.game.card.Card;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.List;

import static forge.adventure.champion.InvocationModifier.*;
import static org.testng.Assert.*;

public class AdventureInvocationTest extends ChampionGameTestBase {
    @Test
    public void bothSpeedsAndRanksCastThePrintedCoreWithTheRightTargets() {
        for (InvocationCore core : InvocationCore.STARTERS) {
            for (boolean instant : List.of(false, true)) {
                for (boolean mastered : List.of(false, true)) {
                    var game = initAndCreateGame();
                    var p = game.getPlayers().get(1);
                    var foe = p.getSingleOpponent();
                    var battle = new ChampionBattle();
                    battle.trackGame(game, p.getRegisteredPlayer());
                    var build = new InvocationBuild(core, instant, mastered, "Trial of " + core);
                    var paper = build.card();
                    String prevention = "Prevent the next 1 damage that would be dealt to any target this turn. ";
                    String description = switch (core) {
                        default -> throw new AssertionError(core);
                        case Healing -> prevention + (mastered ? "You gain 2M (6) life." : "You gain 2M (4) life.");
                        case Dampen -> "Target creature gets -M/-0 (" + (mastered ? "-5" : "-3") + "/-0) until end of turn.";
                        case Dread -> "Target opponent discards a card and loses M (" + (mastered ? 2 : 0) + ") life.";
                        case Ember -> "Trial of Ember deals M (" + (mastered ? 4 : 3) + ") damage to target opponent.";
                        case Growth -> "Target creature gets +M/+M (" + (mastered ? "+4/+4" : "+2/+2") + ") until end of turn.";
                    };
                    assertEquals(paper.coreDescription(), description);
                    String printed = switch (core) {
                        default -> throw new AssertionError(core);
                        case Healing -> prevention + (mastered ? "You gain 6 life." : "You gain 4 life.");
                        case Dampen -> "Target creature gets " + (mastered ? "-5" : "-3") + "/-0 until end of turn.";
                        case Dread -> "Target opponent discards a card" + (mastered ? " and loses 2 life." : ".");
                        case Ember -> "Trial of Ember deals " + (mastered ? 4 : 3) + " damage to target opponent.";
                        case Growth -> "Target creature gets " + (mastered ? "+4/+4" : "+2/+2") + " until end of turn.";
                    };
                    assertEquals(paper.getMainFace().getOracleText(), printed);
                    Card card = Card.fromPaperCard(paper, p);
                    p.getZone(ZoneType.Hand).add(card);
                    assertEquals(card.isInstant(), instant);
                    assertEquals(card.isSorcery(), !instant);
                    String expected = switch (core) {
                        case Healing -> instant ? "{1}{W}" : "{W}";
                        case Dampen -> instant ? "{1}{U}" : "{U}";
                        case Dread -> instant ? "{2}{B}" : "{B}";
                        case Ember -> instant ? "{2}{R}" : "{1}{R}";
                        case Growth -> instant ? "{1}{G}" : "{G}";
                        default -> throw new AssertionError(core);
                    };
                    assertEquals(card.getManaCost().toString(), expected);
                    var spell = card.getSpells().get(0);
                    spell.setActivatingPlayer(p);
                    Card bear = addCard("Runeclaw Bear", p);
                    int life = p.getLife(), enemyLife = foe.getLife();
                    switch (core) {
                        case Dampen, Growth -> {
                            assertTrue(spell.canTarget(bear));
                            assertFalse(spell.canTarget(foe));
                            spell.getTargets().add(bear);
                        }
                        case Ember, Dread -> {
                            assertTrue(spell.canTarget(foe));
                            assertFalse(spell.canTarget(p));
                            assertFalse(spell.canTarget(bear));
                            assertFalse(spell.canTarget(addCard("Runeclaw Bear", foe)));
                            spell.getTargets().add(foe);
                            addCardToZone("Forest", foe, ZoneType.Hand);
                        }
                        case Healing -> {
                            assertTrue(spell.canTarget(p) && spell.canTarget(foe));
                            assertTrue(spell.canTarget(bear));
                            spell.getTargets().add(bear);
                        }
                    }
                    spell.setHostCard(game.getAction().moveToStack(card, spell));
                    game.getStack().add(spell);
                    resolveTriggers(game);
                    switch (core) {
                        case Healing -> {
                            assertEquals(p.getLife(), life + (mastered ? 6 : 4));
                            castSpell(foe, "Shock", bear);
                            assertTrue(bear.isInPlay());
                            assertEquals(bear.getDamage(), 1);
                        }
                        case Dampen -> {
                            assertEquals(bear.getNetPower(), mastered ? -3 : -1);
                            assertEquals(bear.getNetToughness(), 2);
                        }
                        case Dread -> {
                            assertEquals(foe.getCardsIn(ZoneType.Graveyard).size(), 1);
                            assertEquals(foe.getLife(), enemyLife - (mastered ? 2 : 0));
                        }
                        case Ember -> assertEquals(foe.getLife(), enemyLife - (mastered ? 4 : 3));
                        case Growth -> {
                            assertEquals(bear.getNetPower(), mastered ? 6 : 4);
                            assertEquals(bear.getNetToughness(), mastered ? 6 : 4);
                        }
                    }
                    assertEquals(settle(game, battle).getOrDefault(core.masteryFeat(), 0).intValue(), 1);
                }
            }
        }
    }

    @Test
    public void splitUsesIndependentTargetsAndGlimpseResolvesOnceAfterBoth() {
        for (var core : List.of(InvocationCore.Dampen, InvocationCore.Growth)) {
            for (boolean mastered : List.of(false, true)) {
                var game = initAndCreateGame();
                var p = game.getPlayers().get(1);
                addCardsToLibrary(p, 6);
                var battle = new ChampionBattle();
                battle.trackGame(game, p.getRegisteredPlayer());
                var build = new InvocationBuild(core, true, false, null)
                        .with(Split, mastered).with(Amplify, mastered).with(Glimpse, mastered);
                boolean growth = core == InvocationCore.Growth;
                int amount = growth ? (mastered ? 3 : 1) : (mastered ? 4 : 2);
                assertEquals(build.magnitude(), amount);
                var card = Card.fromPaperCard(build.card(), p);
                p.getZone(ZoneType.Hand).add(card);
                assertEquals(card.getManaCost().toString(), growth
                        ? (mastered ? "{3}{G}" : "{4}{G}") : (mastered ? "{3}{U}" : "{4}{U}"));
                var spell = card.getSpells().get(0);
                spell.setActivatingPlayer(p);
                assertEquals(spell.getMinTargets(), 0);
                assertEquals(spell.getMaxTargets(), 2);
                var first = addCard("Runeclaw Bear", p);
                var second = addCard("Runeclaw Bear", p.getSingleOpponent());
                var other = addCard("Runeclaw Bear", p);
                castSpell(p, card, first, second);
                for (var target : List.of(first, second)) {
                    assertEquals(target.getNetPower(), growth ? 2 + amount : 2 - amount);
                    assertEquals(target.getNetToughness(), growth ? 2 + amount : 2);
                }
                assertEquals(other.getNetPower(), 2);
                var earned = settle(game, battle);
                for (var feat : List.of(Feat.SCRY, Feat.MULTI_TARGET, Feat.HEROIC, Feat.LARGE_SPELL)) {
                    assertEquals(earned.getOrDefault(feat, 0).intValue(), 1, feat.name());
                }
            }
        }
    }

    @Test
    public void ordinarySpellsAlsoEarnMasteryAndOnlyActualTargetsCount() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        addCardsToLibrary(p, 8);
        addCardsToLibrary(foe, 4);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var a = addCard("Runeclaw Bear", p);
        var b = addCard("Runeclaw Bear", p);
        castSpell(p, "Gird for Battle", a);
        castSpell(p, "Gird for Battle", a, b);
        castSpell(foe, "Gird for Battle", a, b);
        castSpell(p, "Divination");
        castSpell(foe, "Divination");
        castSpell(p, "Craw Wurm");
        castSpell(p, "Opt");
        castSpell(foe, "Opt");
        var earned = settle(game, battle);
        for (var feat : List.of(Feat.SCRY, Feat.MULTI_TARGET, Feat.LARGE_SPELL)) {
            assertEquals(earned.getOrDefault(feat, 0).intValue(), 1, feat.name());
        }
    }

    @Test
    public void dreadResolvesDiscardThenSignedLifeThenCasterScry() {
        for (int change : List.of(-1, 0, 1, 2)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var foe = p.getSingleOpponent();
            addCardsToLibrary(p, 6);
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            addCardToZone("Forest", foe, ZoneType.Hand);
            var build = new InvocationBuild(InvocationCore.Dread, false, change > 0, null)
                    .with(Glimpse, change % 2 == 0);
            assertEquals(build.magnitude(), change);
            var card = Card.fromPaperCard(build.card(), p);
            p.getZone(ZoneType.Hand).add(card);
            int before = foe.getLife();
            var spell = card.getSpells().get(0);
            spell.setActivatingPlayer(p);
            spell.getTargets().add(foe);
            spell.setHostCard(game.getAction().moveToStack(card, spell));
            game.getStack().add(spell);
            resolveTriggers(game);
            assertEquals(foe.getCardsIn(ZoneType.Graveyard).size(), 1);
            assertEquals(foe.getLife(), before - change);
            assertEquals(settle(game, battle).getOrDefault(Feat.SCRY, 0).intValue(), 1);
        }
    }

    @Test
    public void costAndMagnitudeStackForAllAllowedPartCombinations() {
        var p = initAndCreateGame().getPlayers().get(1);
        int starters = 0;
        for (var core : InvocationCore.values()) {
            for (int i = 0; i < 4; i++) {
                var bare = new InvocationBuild(core, i % 2 == 1, i >= 2, null);
                if (core.supports(false) && core.supports(true)) {
                    assertNotEquals(bare.cost(false), bare.cost(true), core.name());
                }
                if (!core.supports(i % 2 == 1)) {
                    assertEquals(bare.instant(), i % 2 == 0);
                    assertEquals(bare.cost(i % 2 == 1), "");
                    continue;
                }
                boolean splittable = Split.supports(core);
                int cmc = bare.card().getMainFace().getManaCost().getCMC();
                if (!splittable) assertThrows(IllegalArgumentException.class, () -> bare.with(Split, false));
                for (int split = 0; split <= (splittable ? 2 : 0); split++) {
                    for (int amplify = 0; amplify <= 2; amplify++) {
                        for (int glimpse = 0; glimpse <= 2; glimpse++) {
                            var build = bare;
                            if (split > 0) build = build.with(Split, split == 2);
                            if (amplify > 0) build = build.with(Amplify, amplify == 2);
                            if (glimpse > 0) build = build.with(Glimpse, glimpse == 2);
                            int m = bare.magnitude() + amplify - (split > 0 ? 1 : 0) - (glimpse == 1 ? 1 : 0);
                            assertEquals(build.magnitude(), m);
                            var paper = build.card();
                            if (!build.hasEffect()) {
                                assertEquals(core, InvocationCore.Thirst);
                                assertEquals(m, 0);
                                assertTrue(paper.getMainFace().getOracleText().contains("No effect"));
                                continue;
                            }
                            var card = Card.fromPaperCard(paper, p);
                            assertEquals(card.getCMC(), cmc
                                    + (split > 0 ? 3 - split : 0) + (amplify > 0 ? 1 : 0));
                            assertEquals(card.getManaCost().toString(), build.cost(build.instant()));
                            String text = paper.getMainFace().getOracleText();
                            assertEquals(card.isInstant(), bare.instant());
                            assertEquals(card.getSpells().size(), 1, build.toString());
                            assertFalse(text.isBlank(), build.toString());
                            if (glimpse > 0) assertTrue(text.endsWith("Scry 1."), build.toString());
                            if (split > 0 && card.getSpells().get(0).usesTargeting()) {
                                assertEquals(card.getSpells().get(0).getMaxTargets(), 2, build.toString());
                            }
                            assertFalse(text.contains("M ("));
                            assertTrue(paper.coreDescription().contains(" ("), build.toString());
                            if (core == InvocationCore.Growth && m == 0) {
                                assertEquals(text, "Scry 1.");
                                assertFalse(card.getSpells().get(0).usesTargeting());
                            }
                            if (core == InvocationCore.Healing) assertTrue(paper.coreDescription().contains("2M (" + 2 * m + ")"));
                            if (core == InvocationCore.Ember) assertTrue(text.contains("deals " + m + " damage"));
                            if (InvocationCore.STARTERS.contains(core)) starters++;
                        }
                    }
                }
            }
        }
        // Healing, Dampen and Growth can take Split at either rank.
        assertEquals(starters, 396);
    }

    @Test
    public void multicolorSpellsAdvanceEachMatchingCoreOnceAndCreaturesDoNotCount() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Boros Reckoner");
        castSpell(p, "Call of the Conclave");
        castSpell(p.getSingleOpponent(), "Chaplain's Blessing");
        var earned = settle(game, battle);
        for (InvocationCore core : InvocationCore.STARTERS) {
            int expected = core == InvocationCore.Growth || core == InvocationCore.Healing ? 1 : 0;
            assertEquals(earned.getOrDefault(core.masteryFeat(), 0).intValue(), expected, core.name());
        }
    }
}
