package forge.adventure;

import forge.adventure.champion.*;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.SaveFileData;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.card.Card;
import org.testng.annotations.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static forge.adventure.champion.InvocationCore.*;
import static forge.adventure.champion.InvocationModifier.*;
import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

public class AdventureInvocationShapeTest extends ChampionGameTestBase {
    @Test
    public void shapeUnlocksBelongToThePlayerWhileSelectionsAndRanksStayLocal() {
        var forge = new Soulforge();
        var progress = forge.progress();
        var buyer = mock(AdventurePlayer.class);
        when(buyer.getShards()).thenReturn(100);
        var first = new Deck("Guard");
        var second = new Deck("Army");
        var growth = new InvocationBuild(Growth, false, false, "Stand Together").with(Glimpse, false);
        var line = growth.with(BattleLine, false);
        assertTrue(line.instant());
        assertEquals(line.cost(false), "");
        assertTrue(line.withSpeed(false).instant());
        assertFalse(forge.equipInvocation(first, line));
        progress.record(Map.of(Feat.BLOCK, 10, Feat.COMBAT_TARGET, 50, Feat.FLYER, 20));
        assertTrue(progress.unlocked(BattleLine));
        assertEquals(progress.count(BattleLine), 0);
        assertEquals(progress.count(HighGround), 0);
        assertTrue(progress.isNew(BattleLine));
        progress.markAllSeen(false);
        assertTrue(progress.isNew(BattleLine));
        progress.markAllSeen(true);
        assertFalse(progress.isNew(BattleLine));
        progress.track(BattleLine);
        assertTrue(forge.equipInvocation(first, line));
        first.getMain().add(line.card());
        var two = line.with(Split, false).withSpeed(false);
        assertFalse(two.has(BattleLine));
        assertTrue(forge.equipInvocation(second, two));
        assertFalse(forge.equipInvocation(first, line.with(BattleLine, true)));
        progress.record(Map.of(Feat.COMBAT_TARGET, BattleLine.goal() - 1));
        var file = new SaveFileData();
        forge.save(file, List.of(first, second));
        forge.load(file, List.of(first, second));
        assertSame(progress.tracked(), BattleLine);
        assertEquals(progress.count(BattleLine), BattleLine.goal() - 1);
        progress.record(Map.of(Feat.COMBAT_TARGET, 1));
        assertTrue(progress.master(buyer, BattleLine));
        verify(buyer).takeShards(BattleLine.masteryPrice());
        assertNull(progress.tracked());
        var upgraded = line.with(BattleLine, true);
        assertTrue(forge.equipInvocation(first, upgraded));
        forge.save(file, List.of(first, second));
        forge.load(file, List.of(first, second));
        assertEquals(forge.invocation(first), upgraded);
        assertEquals(first.getMain().count(upgraded.card()), 1);
        assertEquals(forge.invocation(second), two);
        assertEquals(upgraded.withCore(Healing, false).modifiers(), Map.of(Glimpse, false));
    }

    @Test
    public void aLockedOrIncompatibleShapeInASaveCannotBypassOwnership() {
        var forge = new Soulforge();
        for (var shape : List.of(GrandScale, Split)) {
            var raw = new SaveFileData();
            raw.store("core", "Healing");
            raw.store("Shape", shape.name());
            raw.store("mastered:Shape", true);
            raw.store("Catalyst", "Amplify");
            raw.store("section", "Sideboard");
            var saved = new SaveFileData();
            saved.store("invocation:0", raw);
            var file = new SaveFileData();
            file.store("soulforge", saved);
            var deck = new Deck("Preserve");
            forge.load(file, List.of(deck));
            var expected = InvocationBuild.starter().with(Amplify, false);
            assertEquals(forge.invocation(deck), expected);
            assertEquals(deck.get(DeckSection.Sideboard).count(expected.card()), 1);
        }
    }

    @Test
    public void theWebHasOneFreeEntryAndEveryShapeHasBothReachableRanks() {
        var progress = new ChampionProgress();
        var web = ChampionWeb.shapes();
        var buyer = mock(AdventurePlayer.class);
        when(buyer.getShards()).thenReturn(100);
        for (var part : SHAPES) {
            assertEquals(progress.unlocked(part), part == Split);
            assertEquals(progress.visible(part), part == Split || part.parents().contains(Split.name()));
            var neighbors = new HashSet<>(part.parents());
            for (var other : SHAPES) {
                if (part == other) continue;
                if (other.parents().contains(part.name())) neighbors.add(other.name());
                var a = web.node(part);
                var b = web.node(other);
                assertTrue(Math.hypot(a.x() - b.x(), a.y() - b.y()) > 68, part + " / " + other);
                if (part.parents().contains(other.name())) assertTrue(a.distance() > b.distance(), part.label());
            }
            for (var link : ChampionWeb.focus(part).links()) {
                assertTrue(neighbors.remove((link.from().part() == part ? link.to() : link.from()).part().name()));
            }
            assertTrue(neighbors.isEmpty());
        }
        var events = new EnumMap<Feat, Integer>(Feat.class);
        for (var feat : Feat.values()) events.put(feat, 1000);
        for (int i = 0; i < 8; i++) {
            progress.record(events);
            for (var shape : SHAPES) {
                if (progress.ready(shape)) {
                    boolean rank = progress.unlocked(shape);
                    assertTrue(progress.purchase(buyer, shape, rank));
                    assertFalse(progress.purchase(buyer, shape, rank));
                }
            }
        }
        for (var part : SHAPES) assertTrue(progress.mastered(part), part.name());
    }

    @Test
    public void shapesCompileOnlyWithCompatibleCoresAndRespectTheCompleteCostAtBothSpeeds() {
        var player = initAndCreateGame().getPlayers().get(1);
        for (var shape : SHAPES) {
            int pairs = 0;
            for (var core : InvocationCore.values()) {
                var bare = new InvocationBuild(core, false, false, null);
                if (!shape.supports(core)) {
                    assertThrows(IllegalArgumentException.class, () -> bare.with(shape, false));
                    continue;
                }
                pairs++;
                for (boolean rank : List.of(false, true)) {
                    for (boolean fast : List.of(false, true)) {
                        if (!core.supports(fast) || !shape.supportsSpeed(fast)) continue;
                        var original = new InvocationBuild(core, fast, rank, null);
                        int mana = original.card().getMainFace().getManaCost().getCMC();
                        for (boolean enhanced : List.of(false, true)) {
                            var build = original.with(shape, enhanced);
                            assertSame(build.part(Slot.Shape), shape);
                            for (var spell : List.of(build, build.with(Glimpse, false), build.with(Amplify, true).with(Glimpse, true))) {
                                assertEquals(spell.instant(), fast);
                                var card = Card.fromPaperCard(spell.card(), player);
                                assertEquals(card.getSpells().size(), 1, spell.toString());
                                assertEquals(card.getCMC(), mana + shape.generic(enhanced) + (spell.has(Amplify) ? 1 : 0));
                                assertEquals(card.getManaCost().toString(), spell.cost(fast));
                                String oracle = spell.card().getMainFace().getOracleText();
                                assertFalse(oracle.isBlank() || oracle.contains("M (") || oracle.contains("CARDNAME"), spell.toString());
                                if (spell.has(Glimpse)) assertTrue(oracle.endsWith("Scry 1."));
                            }
                        }
                    }
                }
            }
            assertTrue(pairs > 0, shape.label());
        }
    }
}
