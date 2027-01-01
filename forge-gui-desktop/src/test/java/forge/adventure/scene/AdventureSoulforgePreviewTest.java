package forge.adventure.scene;

import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionCard;
import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.SoulforgePart;
import forge.adventure.player.AdventurePlayer;
import forge.ai.AITest;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static forge.adventure.champion.ChampionPart.named;
import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

/** The part list and the selected part should describe the same card without a running GL context. */
public class AdventureSoulforgePreviewTest extends AITest {
    @Test
    public void descriptionsIncludeThePrintedManaAndCompleteRulesAtEachRank() {
        for (ChampionPart part : ChampionPart.all()) {
            for (boolean mastery : List.of(false, true)) {
                var form = part.form(mastery);
                String text = SoulforgePreview.effect(part, mastery);
                if (part.slot() == Slot.Body) {
                    var face = ChampionBuild.starter().with(part, mastery).card().getMainFace();
                    assertTrue(text.startsWith(face.getManaCost() + " "), part.name() + " " + text);
                    assertTrue(text.contains(face.getPower() + "/" + face.getToughness()), part.name());
                }
                for (String line : ChampionCard.abilityText(form.abilities()).split("\n")) {
                    assertTrue(text.contains(line), part.name() + " missing " + line);
                }
            }
        }
        assertTrue(SoulforgePreview.effect(named("Hydra"), false).startsWith("{X}{G}"));
        assertTrue(SoulforgePreview.effect(named("Fast"), false).startsWith("Cost −{1} +{R}"));
        assertEquals(SoulforgePreview.effect(named("Fast"), true), "Haste");
        assertTrue(SoulforgePreview.effect(named("Phoenix"), false).startsWith("Cost +{1}{R}"));
        assertTrue(SoulforgePreview.effect(named("Elf"), false).contains("{T}: Add {G}."));
        assertTrue(SoulforgePreview.effect(named("Prism Crest"), false).startsWith("Cost +{G}"));
        assertTrue(SoulforgePreview.effect(named("Shield"), true).contains("Ward {2}"));
    }

    @Test
    public void previewCountsTheProposedPartOnceAndKeepsSlotCostOutOfIndividualEffects() {
        var build = ChampionBuild.starter().with(named("Scholar"), true);
        assertEquals(new SoulforgePreview(build, false).slotCostLabel(), "1 add-on  ·  Slot cost +{0}");
        var preview = build.with(named("Fast"), true);
        assertEquals(new SoulforgePreview(preview, true).slotCostLabel(), "Preview  ·  2 add-ons +{1}");
        assertEquals(new SoulforgePreview(preview, false).slotCostLabel(), "2 add-ons  ·  Slot cost +{1}");
        assertEquals(SoulforgePreview.effect(named("Fast"), true, build), "Haste");
        var spell = InvocationBuild.starter().with(InvocationModifier.Amplify, false).with(InvocationModifier.Glimpse, false);
        assertEquals(spell.cost(false), "{1}{W}");
        assertEquals(spell.magnitudeCalculation(), "M = 2 + 1 - 1 (2)");
        assertEquals(new SoulforgePreview(spell.card(), true).slotCostLabel(), "");
    }

    @Test
    public void coloredDiscountsShowOnlyMatchesFromOtherSlotsAndRespectDiscovery() {
        var part = named("Flameheart");
        var old = ChampionBuild.starter().with(named("Ember"), false);
        assertEquals(SoulforgePreview.effect(part, false), "Cost −{R} if present");
        assertTrue(SoulforgePreview.effect(part, true, old).contains("no match"));
        assertEquals(SoulforgePreview.effect(part, false, old.with(named("Fast"), false)), "Cost −{R}");
        var progress = new ChampionProgress();
        var index = new SoulforgeIndex(progress, Slot.Essence, false, SoulforgeIndex.Filter.SLOT);
        assertTrue(results(index, "-R").isEmpty());
        var all = new SoulforgeIndex(progress, Slot.Essence, true, SoulforgeIndex.Filter.SLOT);
        assertEquals(results(all, "−{R}"), Set.of(part));
        assertEquals(results(all, "-R"), Set.of(part));
    }

    @Test
    public void cardFrameTracksTheFinalColorsWhileTheWebKeepsItsBodyColor() {
        var elf = ChampionBuild.starter().with(named("Elf"), true);
        var pair = elf.with(named("Fast"), false);
        var red = pair.with(named("Groveheart"), true);
        var colorless = elf.with(named("Groveheart"), true);
        assertEquals(SoulforgePreview.cardAccent(elf.card().getMainFace().getColor()), SoulforgeSkin.tint('G'));
        assertEquals(SoulforgePreview.cardAccent(pair.card().getMainFace().getColor()), SoulforgeSkin.GOLD);
        assertEquals(SoulforgePreview.cardAccent(red.card().getMainFace().getColor()), SoulforgeSkin.tint('R'));
        assertEquals(SoulforgePreview.cardAccent(colorless.card().getMainFace().getColor()), SoulforgeSkin.WHITE);
        assertEquals(colorless.get(Slot.Body).part().color(), 'G');
    }

    @Test
    public void almostThereFindsStartedGoalsAcrossSlotsAndLeavesCompletedRanksInReady() {
        var progress = new ChampionProgress();
        var spells = new SoulforgeIndex(progress, null, false, SoulforgeIndex.Filter.NEAR);
        var creatures = new SoulforgeIndex(progress, Slot.Body, false, SoulforgeIndex.Filter.NEAR);
        assertTrue(results(spells, "").isEmpty());
        assertTrue(results(creatures, "").isEmpty());
        for (int i = 0; i < 10; i++) progress.record(Map.of(Feat.WHITE_MAGIC, 1, Feat.SCRY, 1), true);
        progress.record(Map.of(Feat.WHITE_MAGIC, 1, Feat.HUMAN, 1, Feat.ELF, 2), true);
        assertTrue(results(spells, "").containsAll(List.of(InvocationCore.Healing, InvocationModifier.Glimpse)));
        assertTrue(results(creatures, "elf scout").contains(named("Elf Scout")));
        int remaining = 0;
        for (int page = 0; page <= spells.lastPage(); page++) {
            for (var row : spells.page(page)) {
                int left = progress.goal(row.part()) - progress.count(row.part());
                assertTrue(left > 0 && left <= 5 && left >= remaining);
                remaining = left;
            }
        }
        for (int i = 0; i < 4; i++) progress.record(Map.of(Feat.WHITE_MAGIC, 1, Feat.ELF, 2), true);
        assertFalse(results(spells, "").contains(InvocationCore.Healing));
        assertFalse(results(creatures, "").contains(named("Elf Scout")));
        spells.filter = SoulforgeIndex.Filter.READY;
        assertTrue(results(spells, "").contains(InvocationCore.Healing));
    }

    @Test
    public void completionCountsAllSlotsAndEachColorSectorOnce() {
        var progress = new ChampionProgress();
        for (int i = 0; i < 15; i++) progress.record(Map.of(Feat.WHITE_MAGIC, 1, Feat.HUMAN, 2), true);
        var player = mock(AdventurePlayer.class);
        when(player.getShards()).thenReturn(100);
        assertTrue(progress.purchase(player, InvocationCore.Healing, true));
        assertTrue(progress.purchase(player, named("Human"), true));
        var counts = new SoulforgeStatus(progress);
        assertEquals(counts.champion.total + counts.invocation.total, SoulforgePart.all().size());
        for (boolean spell : List.of(false, true)) {
            var groups = SoulforgeReport.groups(spell);
            var all = spell ? counts.invocation : counts.champion;
            assertEquals(all.mastered, 1);
            assertEquals(all.total, groups.stream().skip(1).mapToInt(key -> counts.slot(key).total).sum());
            for (String group : groups) {
                var scope = group.equals(groups.get(0)) ? all : counts.slot(group);
                int total = 0, unlocked = 0, mastered = 0;
                for (char sector : "WUBRGCM".toCharArray()) {
                    var color = counts.color(group, sector);
                    if (color == null) continue;
                    total += color.total;
                    unlocked += color.unlocked;
                    mastered += color.mastered;
                }
                assertEquals(total, scope.total, group);
                assertEquals(unlocked, scope.unlocked, group);
                assertEquals(mastered, scope.mastered, group);
                assertEquals(scope.percent(total), 100);
                assertTrue(scope.percent(total - 1) < 100);
            }
        }
        assertEquals(counts.color("Core", 'W').mastered, 1);
        assertEquals(counts.color("Body", 'W').mastered, 1);
    }

    @Test
    public void symbolSearchSupportsBothRanksAndDoesNotBypassDiscovery() {
        var progress = new ChampionProgress();
        var index = new SoulforgeIndex(progress, Slot.Body, false, SoulforgeIndex.Filter.ALL);
        assertEquals(results(index, "1U"), results(index, "{1}{U}"));
        assertTrue(results(index, "1U").contains(named("Bird")));
        assertTrue(results(index, "green tap").contains(named("Elf")));
        assertTrue(results(index, "-1R haste").contains(named("Fast")));
        assertTrue(results(index, "Phoenix").isEmpty());

        var debug = new SoulforgeIndex(progress, Slot.Body, true, SoulforgeIndex.Filter.ALL);
        assertTrue(results(debug, "{X}{G} Hydra").contains(named("Hydra")));
        assertTrue(results(debug, "1R Phoenix").contains(named("Phoenix")));
        assertTrue(results(debug, "1GW Healer").contains(named("Healer")));
        assertTrue(results(debug, "{1}{W}{G} Healer").contains(named("Healer")));
        assertTrue(results(debug, "tap any color").contains(named("Prism Crest")));
        assertFalse(progress.visible(named("Phoenix")));
        assertFalse(progress.unlocked(named("Phoenix")));
    }

    @Test
    public void slotAndTabBadgesIncludeUnequippedPartsWithoutDoubleCounting() {
        var progress = new ChampionProgress();
        for (int i = 0; i < 5; i++) progress.record(Map.of(Feat.LIFE, 4, Feat.HUMAN, 1), true);
        var fresh = new SoulforgeStatus(progress);
        assertEquals(fresh.champion.pending, progress.newCount(false));
        assertEquals(fresh.invocation.pending, progress.newCount(true));
        assertTrue(fresh.slot("Body").unread > 0);
        assertTrue(fresh.slot("Core").unread > 0);
        assertTrue(fresh.slot("Flourish").unread > 0);

        for (int i = 0; i < 15; i++) progress.record(Map.of(Feat.HEAL, 3, Feat.MULTI_PERMANENT, 1), true);
        var both = new SoulforgeStatus(progress);
        assertTrue(both.slot("Shape").ready > 0);
        assertTrue(both.slot("Flourish").ready > 0);
        assertTrue(both.invocation.pending < both.invocation.unread + both.invocation.ready);
        progress.markAllSeen(true);
        var seen = new SoulforgeStatus(progress);
        assertEquals(seen.invocation.unread, 0);
        assertEquals(seen.invocation.pending, both.invocation.ready);
        assertEquals(seen.champion.pending, both.champion.pending);
    }

    @Test
    public void previewChangesOnlyTheSelectedSlotAndIdentifiesConflicts() {
        var original = InvocationBuild.starter().with(InvocationModifier.Split, false)
                .with(InvocationModifier.Glimpse, true);
        var incompatible = InvocationPanel.preview(original, InvocationCore.Ember, false);
        assertEquals(InvocationPanel.displaced(original, incompatible, null), List.of(InvocationModifier.Split.label()));
        assertTrue(incompatible.usesMastery(InvocationModifier.Glimpse));
        var compatible = InvocationPanel.preview(original, InvocationCore.Growth, false);
        assertTrue(compatible.has(InvocationModifier.Split));
        var added = InvocationPanel.preview(original, InvocationModifier.Amplify, true);
        assertEquals(added.core(), original.core());
        assertTrue(added.has(InvocationModifier.Split));
        assertTrue(added.usesMastery(InvocationModifier.Amplify));
        assertTrue(added.usesMastery(InvocationModifier.Glimpse));
        assertSame(InvocationPanel.preview(incompatible, InvocationModifier.Split, true), incompatible);
        assertEquals(InvocationPanel.preview(original, InvocationModifier.Glimpse, false),
                original.with(InvocationModifier.Glimpse, false));
    }

    @Test
    public void invocationDetailsShowOnlyTheSelectedPartAtTheDisplayedRank() {
        var progress = new ChampionProgress();
        for (boolean rank : List.of(false, true)) {
            var spell = new InvocationBuild(InvocationCore.Healing, false, rank, null)
                    .with(InvocationModifier.Split, rank).with(InvocationModifier.Amplify, rank)
                    .with(InvocationModifier.Glimpse, rank);
            var core = new InvocationPanel(spell, spell, progress, null, null, true, !rank);
            assertEquals(core.effect, "Prevent the next 1 damage that would be dealt to any target this turn. "
                    + (rank ? "You gain 2M (6) life." : "You gain 2M (4) life."));
            assertEquals(core.coreStats, "Sorcery {W} / Instant {1}{W}  ·  " + (rank ? "M = 3 (3)" : "M = 2 (2)"));
            assertEquals(core.spellMagnitude, rank ? "M = 3 - 1 + 2 + 0 (4)" : "M = 2 - 1 + 1 - 1 (1)");
            assertTrue(spell.card().getMainFace().getOracleText().contains("up to two targets"));
            assertTrue(spell.card().getMainFace().getOracleText().contains("Scry 1."));
            for (var slot : InvocationModifier.Slot.values()) {
                var part = spell.part(slot);
                var panel = new InvocationPanel(spell, spell, progress, part, slot, true, !rank);
                assertEquals(panel.effect, part.description(rank));
                assertTrue(panel.coreStats.isEmpty());
            }
            var incompatible = InvocationModifier.Rebuttal;
            var panel = new InvocationPanel(spell, spell, progress, incompatible, incompatible.slot, true, rank);
            assertFalse(panel.compatible);
            assertEquals(panel.effect, incompatible.description(rank));
        }
    }

    @Test
    public void selectionKeepsTheFullWebAndAllowsZoomAndPanWithoutRevealingHiddenParts() {
        var map = new SoulforgeMap();
        var progress = new ChampionProgress();
        map.update(0, 0, 1079, 632, Slot.Body, null, progress, null, false);
        var unrelated = map.spot(named("Goblin"));
        var part = named("Soldier");
        assertNull(map.spot(named("Angel")));
        map.update(0, 0, 1079, 480, Slot.Body, part, progress, null, false);
        assertEquals(map.spot(unrelated.part).x, unrelated.x, .01f);
        assertEquals(map.spot(unrelated.part).y, unrelated.y, .01f);
        assertFalse(map.spot(unrelated.part).connected);
        var hint = map.spot(named("Angel"));
        assertTrue(hint.connected);
        assertFalse(hint.known);
        assertNotSame(map.hit(hint.x, hint.y), hint);
        assertTrue(map.spot(named("Human")).connected);
        assertNull(map.spot(named("Archangel")));
        map.zoom(1.25f, 540, 240);
        assertEquals(map.zoomPercent(), 125);
        float x = map.spot(part).x;
        map.pan(50, 0);
        assertEquals(map.spot(part).x, x + 50, .01f);
        map.update(0, 0, 1079, 632, Slot.Body, null, progress, null, false);
        assertNull(map.spot(named("Angel")));
        assertEquals(map.zoomPercent(), 125);

        map.updateCores(0, 0, 1079, 440, InvocationCore.Healing, progress, InvocationBuild.starter(), true);
        assertTrue(map.spot(InvocationCore.Relief).connected);
        assertFalse(map.spot(InvocationCore.Ember).connected);
        map.updateModifiers(0, 0, 1079, 440, InvocationModifier.Slot.Shape, InvocationModifier.Split, progress,
                InvocationBuild.starter(), InvocationBuild.starter(), true);
        assertTrue(map.spot(InvocationModifier.Curation).connected);
        assertNotNull(map.spot(InvocationModifier.Sealed));
    }

    @Test
    public void fullWebFitIncludesLongConnectionsUnderTheDetailsPanel() {
        var progress = new ChampionProgress();
        var map = new SoulforgeMap();
        map.update(0, 0, 920, 632, Slot.Body, null, progress, null, true);
        var part = named("Angel");
        map.update(0, 0, 920, 400, Slot.Body, part, progress, null, true);
        var distant = map.spot(named("Fallen Angel"));
        assertTrue(distant.connected);
        assertTrue(map.contains(distant.x, distant.y + distant.radius));
        var selected = map.spot(part);
        assertTrue(map.contains(selected.x, selected.y - selected.radius));
        assertNotNull(map.spot(named("Goblin")));
        assertTrue(selected.y < distant.y);
        map.update(0, 0, 920, 632, Slot.Body, null, progress, null, true);
        assertFalse(map.spot(distant.part).connected);
    }

    @Test
    public void lockedPartsKeepTheirBadgesWhenReturningToAZoomedOutWeb() {
        var progress = new ChampionProgress();
        var map = new SoulforgeMap();
        var equipped = ChampionBuild.starter().get(Slot.Body);
        map.update(0, 0, 1079, 632, Slot.Body, null, progress, equipped, false);
        map.zoom(.5f, map.width / 2, map.height / 2);
        var part = named("Soldier");
        progress.markSeen(part);
        map.update(0, 0, 1079, 490, Slot.Body, part, progress, equipped, false);
        map.update(0, 0, 1079, 632, Slot.Body, null, progress, equipped, false);

        assertEquals(map.zoomPercent(), 50);
        int locked = 0;
        for (var body : ChampionPart.in(Slot.Body)) {
            if (progress.visible(body) && !progress.unlocked(body) && !progress.ready(body)) locked++;
        }
        assertTrue(locked > 0);
        var skin = mock(SoulforgeSkin.class);
        map.draw(skin, null);
        var icons = ArgumentCaptor.forClass(String.class);
        verify(skin, atLeastOnce()).icon(icons.capture(), anyFloat(), anyFloat(), anyFloat(), anyInt(), anyFloat());
        List<String> drawn = icons.getAllValues();
        assertEquals(Collections.frequency(drawn, "locked"), locked);
        assertTrue(drawn.indexOf("locked") > drawn.lastIndexOf("node"), "A neighboring node could cover a lock");
    }

    @Test
    public void fullBodyWebKeepsAllStarterNamesClickableInBothOrientations() {
        for (int[] size : new int[][]{{660, 747}, {731, 744}, {857, 632}, {1079, 632}}) {
            var map = new SoulforgeMap();
            map.update(0, 0, size[0], size[1], Slot.Body, null, new ChampionProgress(), null, true);
            for (String name : List.of("Human", "Bird", "Skeleton", "Goblin", "Elf")) {
                var spot = map.spot(named(name));
                assertTrue(spot.labelWidth > 0, name + " at " + size[0]);
                assertSame(map.hit(spot.labelX + spot.labelWidth / 2, spot.labelY + 8), spot, name);
            }
        }
    }

    @Test
    public void searchTestsBothCoreColorsAndBothRanksWithinTheDiscoveryFrontier() {
        var progress = new ChampionProgress();
        var normal = new SoulforgeIndex(progress, null, false, SoulforgeIndex.Filter.ALL);
        var debug = new SoulforgeIndex(progress, null, true, SoulforgeIndex.Filter.ALL);
        assertTrue(results(normal, "blue red").isEmpty());
        assertTrue(results(normal, "red damage").contains(InvocationCore.Spark));
        assertEquals(results(normal, "red split damage"), Set.of(InvocationCore.Spark, InvocationCore.Sunfire));
        progress.track(InvocationCore.Spark);
        assertEquals(results(normal, "tracked"), Set.of(InvocationCore.Spark));
        assertEquals(results(debug, "blue red"), Set.of(InvocationCore.ArcaneBolt, InvocationCore.Resonance));
        assertEquals(results(debug, "{1}{U}{R} red draw"), Set.of(InvocationCore.ArcaneBolt, InvocationCore.Resonance));
        assertEquals(results(debug, "apex red draw"), Set.of(InvocationCore.Resonance));
        assertEquals(results(debug, "Study 2U"), Set.of(InvocationCore.Study));
        assertEquals(results(debug, "Study 3U"), Set.of(InvocationCore.Study));
        assertFalse(progress.visible(InvocationCore.ArcaneBolt));
        debug.filter = SoulforgeIndex.Filter.SLOT;
        var pairs = results(debug, "blue");
        assertTrue(pairs.contains(InvocationCore.ArcaneBolt));
        assertTrue(pairs.stream().allMatch(p -> ((InvocationCore) p).otherColor() != 0));
    }

    @Test
    public void fullCoreWebKeepsIconsAndStarterNamesClickableAtFitAndAllNamesWhenLocated() {
        for (int[] size : new int[][]{{660, 520}, {660, 653}, {731, 474}, {1079, 475}, {1079, 448}}) {
            var map = new SoulforgeMap();
            map.updateCores(0, 0, size[0], size[1], null, new ChampionProgress(), InvocationBuild.starter(), true);
            for (var core : InvocationCore.values()) {
                var spot = map.spot(core);
                assertSame(map.hit(spot.x, spot.y), spot, core.label());
                if (!InvocationCore.STARTERS.contains(core)) continue;
                assertTrue(spot.labelWidth > 0, core + " at " + size[0]);
                assertSame(map.hit(spot.labelX + spot.labelWidth / 2, spot.labelY + 8), spot, core.label());
            }
            for (var core : InvocationCore.values()) {
                map.locate(core);
                var spot = map.spot(core);
                assertTrue(spot.labelWidth > 0, core + " at " + size[0]);
                assertSame(map.hit(spot.labelX + spot.labelWidth / 2, spot.labelY + 8), spot, core.label());
            }
        }
    }

    @Test
    public void shapeSearchWorksBothWaysWithoutRevealingUndiscoveredBranches() {
        var progress = new ChampionProgress();
        var normal = new SoulforgeIndex(progress, null, false, SoulforgeIndex.Filter.SLOT, InvocationCore.Growth, InvocationModifier.Slot.Shape);
        assertEquals(results(normal, ""), Set.of(InvocationModifier.Split, InvocationModifier.GrandScale, InvocationModifier.BattleLine));
        normal.filter = SoulforgeIndex.Filter.ALL;
        assertTrue(results(normal, "any target").contains(InvocationModifier.FreeAim));
        assertFalse(results(normal, "Volley").contains(InvocationModifier.Volley));
        var cores = new SoulforgeIndex(progress, null, false, SoulforgeIndex.Filter.ALL);
        assertTrue(results(cores, "volley").isEmpty());
        var reverse = new SoulforgeIndex(progress, null, true, SoulforgeIndex.Filter.SLOT, InvocationModifier.Volley, null);
        assertEquals(results(reverse, ""), Set.of(InvocationCore.Ember, InvocationCore.Spark, InvocationCore.ArcaneBolt,
                InvocationCore.Thirst, InvocationCore.Sunfire));
        assertEquals(results(reverse, "blue red"), Set.of(InvocationCore.ArcaneBolt));
        var compatible = new SoulforgeIndex(progress, null, true, SoulforgeIndex.Filter.SLOT, InvocationCore.ArcaneBolt, InvocationModifier.Slot.Shape);
        assertTrue(results(compatible, "divide").contains(InvocationModifier.Volley));
        assertTrue(results(compatible, "").contains(InvocationModifier.Curation));
        assertFalse(results(compatible, "").contains(InvocationModifier.Masquerade));
    }

    @Test
    public void catalystSearchUsesTheWholeSpellAndHidesUndiscoveredApexParts() {
        var progress = new ChampionProgress();
        var web = InvocationModifier.Slot.Catalyst;
        var spell = new InvocationBuild(InvocationCore.Growth, true, true, null).with(InvocationModifier.Insight, true);
        var search = new SoulforgeIndex(progress, null, true, SoulforgeIndex.Filter.SLOT, spell.core(), web, spell);
        assertEquals(search.groupLabel(), "Fits spell");
        assertEquals(results(search, "apex"), Set.of(InvocationModifier.TidePrism, InvocationModifier.GrovePrism,
                InvocationModifier.Stormcall, InvocationModifier.Choir, InvocationModifier.BuriedFuel, InvocationModifier.Infiltration));
        assertEquals(results(search, "apex blue"), Set.of(InvocationModifier.TidePrism, InvocationModifier.Infiltration));
        assertTrue(search.page(0).stream().anyMatch(row -> row.part() == InvocationModifier.TidePrism
                && row.effect().startsWith("M = 4 - 1 + 0 (3)")));
        assertEquals(results(search, "cipher"), Set.of(InvocationModifier.Infiltration));
        assertTrue(search.page(0).get(0).effect().startsWith("M = 4 - 1 + 0 (3)"));
        var plain = new SoulforgeIndex(progress, null, true, SoulforgeIndex.Filter.SLOT, spell.core(), web,
                spell.without(InvocationModifier.Insight));
        assertEquals(results(plain, "apex"), Set.of(InvocationModifier.GrovePrism, InvocationModifier.Stormcall,
                InvocationModifier.Choir, InvocationModifier.BuriedFuel, InvocationModifier.Infiltration));
        assertEquals(results(plain, "storm"), Set.of(InvocationModifier.Stormcall));
        var limited = new SoulforgeIndex(progress, null, false, SoulforgeIndex.Filter.ALL, spell.core(), web, spell);
        assertTrue(results(limited, "apex").isEmpty());
        assertTrue(results(limited, "early").contains(InvocationModifier.Amplify));
    }

    @Test
    public void flourishSearchFiltersByAddedManaWithoutHidingLegalSplashes() {
        var progress = new ChampionProgress();
        var web = InvocationModifier.Slot.Flourish;
        var fresh = new SoulforgeIndex(progress, null, false, SoulforgeIndex.Filter.ALL, InvocationCore.Growth, web);
        assertTrue(results(fresh, "investigate").contains(InvocationModifier.Evidence));
        assertEquals(results(fresh, "clue token"), Set.of(InvocationModifier.Evidence));
        assertTrue(results(fresh, "Insight").isEmpty());
        var search = new SoulforgeIndex(progress, null, true, SoulforgeIndex.Filter.SLOT, InvocationCore.ArcaneBolt, web);
        var matches = results(search, "");
        assertTrue(matches.containsAll(Set.of(InvocationModifier.Provisions, InvocationModifier.Insight,
                InvocationModifier.Cinders, InvocationModifier.Glimpse)));
        assertFalse(matches.contains(InvocationModifier.SpiritBell));
        search.filter = SoulforgeIndex.Filter.ALL;
        assertEquals(results(search, ""), new HashSet<>(InvocationModifier.FLOURISHES));
        var reverse = new SoulforgeIndex(progress, null, true, SoulforgeIndex.Filter.SLOT, InvocationModifier.Escort, null);
        assertTrue(results(reverse, "").contains(InvocationCore.Covenant));
        assertFalse(results(reverse, "").contains(InvocationCore.Growth));
        reverse.filter = SoulforgeIndex.Filter.ALL;
        assertTrue(results(reverse, "").contains(InvocationCore.Growth));
        assertSame(reverse.previewPart(), InvocationModifier.Escort);
        reverse.filter = SoulforgeIndex.Filter.NEW;
        assertNull(reverse.previewPart());
    }

    @Test
    public void fullModifierWebsStayClickableIncludingIncompatibleAndUnownedParts() {
        for (int[] size : new int[][]{{660, 445}, {660, 520}, {660, 653}, {731, 474}, {1079, 475}, {1079, 448}}) {
            var map = new SoulforgeMap();
            for (var slot : InvocationModifier.Slot.values()) {
                map.updateModifiers(0, 0, size[0], size[1], slot, null, new ChampionProgress(),
                        InvocationBuild.starter(), new InvocationBuild(InvocationCore.ArcaneBolt, false, false, null), true);
                for (var part : InvocationModifier.parts(slot)) {
                    var spot = map.spot(part);
                    assertSame(map.hit(spot.x, spot.y), spot, part.label());
                    if (slot == InvocationModifier.Slot.Catalyst) {
                        assertTrue(spot.labelWidth > 0, part.label() + " at " + size[0] + "×" + size[1]);
                    }
                    if (spot.labelWidth > 0) assertSame(map.hit(spot.labelX + spot.labelWidth / 2, spot.labelY + 8), spot, part.label());
                }
            }
        }
    }

    private static Set<SoulforgePart> results(SoulforgeIndex index, String query) {
        index.search(query);
        Set<SoulforgePart> parts = new HashSet<>();
        for (int page = 0; page <= index.lastPage(); page++) {
            for (SoulforgeIndex.Row row : index.page(page)) {
                parts.add(row.part());
            }
        }
        return parts;
    }
}
