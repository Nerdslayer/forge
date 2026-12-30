package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.ChampionWeb;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCard;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.Soulforge;
import forge.adventure.champion.SoulforgePart;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.SaveFileData;
import forge.deck.Deck;
import forge.deck.DeckSection;
import org.testng.annotations.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static forge.adventure.champion.InvocationCore.*;
import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

public class AdventureInvocationProgressTest extends ChampionGameTestBase {
    @Test
    public void eachPairNeedsSeparateSpellsInOneBattleAndCanOnlyCountOnce() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Call of the Conclave");
        castSpell(p, "Memnite");
        castSpell(p.getSingleOpponent(), "Giant Growth", p.getCreaturesInPlay().getFirst());
        castSpell(p, "Ornithopter");
        var first = settle(game, battle);
        assertFalse(first.containsKey(Feat.PAIR_GW));
        assertEquals(first.get(Feat.GREEN_MAGIC).intValue(), 1);
        assertEquals(first.get(Feat.WHITE_MAGIC).intValue(), 1);

        game = initAndCreateGame();
        p = game.getPlayers().get(1);
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Call of the Conclave");
        castSpell(p, "Chaplain's Blessing");
        castSpell(p, "Chaplain's Blessing");
        castSpell(p, "Call of the Conclave");
        addCardsToLibrary(p, 5);
        castSpell(p, "Opt");
        var second = settle(game, battle);
        assertEquals(second.get(Feat.PAIR_GW).intValue(), 1);
        assertEquals(second.get(Feat.WHITE_MAGIC).intValue(), 4);
        assertEquals(second.get(Feat.GREEN_MAGIC).intValue(), 2);
        assertEquals(second.get(Feat.PAIR_WU).intValue(), 1);
        assertEquals(second.get(Feat.PAIR_GU).intValue(), 1);
    }

    @Test
    public void preWebSaveKeepsChampionKeysStarterMasteriesAndDeckPlacement() {
        // Deliberately write the previous version's keys rather than round-tripping the new writer.
        var old = new SaveFileData();
        old.store("casts:Growth", 11);
        old.store("coreMastery:Ember", true);
        old.store("modifierCount:Split", 6);
        old.store("modifierMastery:Amplify", true);
        old.store("tracked", "Human Soldier");
        old.store("count:Human Soldier", 5);
        old.store("invocationFavorite", true);
        var spell = new SaveFileData();
        spell.store("name", "Red Sky");
        spell.store("core", "Ember");
        spell.store("instant", true);
        spell.store("mastered", true);
        spell.store("Catalyst", "Amplify");
        spell.store("mastered:Catalyst", true);
        spell.store("section", "Sideboard");
        old.store("invocation:0", spell);
        var file = new SaveFileData();
        file.store("soulforge", old);

        var forge = new Soulforge();
        var deck = new Deck("Older deck");
        var expected = new InvocationBuild(Ember, true, true, "Red Sky").with(InvocationModifier.Amplify, true);
        for (int pass = 0; pass < 2; pass++) {
            forge.load(file, List.of(deck));
            var progress = forge.progress();
            assertSame(progress.tracked(), ChampionPart.named("Soldier"));
            assertEquals(progress.count(progress.tracked()), 0);
            assertEquals(progress.count(Growth), 0);
            assertEquals(progress.count(InvocationModifier.Split), 0);
            assertTrue(progress.canEquip(expected));
            assertTrue(forge.isInvocationFavorite());
            assertEquals(forge.invocation(deck), expected);
            assertEquals(Soulforge.placement(deck, InvocationCard.class), DeckSection.Sideboard);
            assertEquals(deck.get(DeckSection.Sideboard).count(expected.card()), 1);
            assertFalse(progress.unlocked(Spark));
            file = new SaveFileData();
            forge.save(file, List.of(deck));
        }
    }

    @Test
    public void aBridgeShowsFromOneParentButOnlyEarnsAfterBothAndNeverBackfills() {
        Soulforge forge = new Soulforge();
        var progress = forge.progress();
        var buyer = mock(AdventurePlayer.class);
        Deck one = new Deck("Bridge"), two = new Deck("Tempo");
        var spell = new InvocationBuild(ArcaneBolt, true, false, "Lightning Lesson").with(InvocationModifier.Split, false);
        assertFalse(progress.visible(ArcaneBolt));
        assertFalse(forge.equipInvocation(one, spell));
        wins(progress, Study.target(), Map.of(Feat.SECOND_DRAW, 1, Feat.PAIR_UR, 1));
        assertTrue(progress.visible(ArcaneBolt));
        assertTrue(progress.isNew(Study));
        assertFalse(progress.available(ArcaneBolt));
        progress.track(ArcaneBolt);
        wins(progress, Spark.target(), Map.of(Feat.BURN, 12, Feat.PAIR_UR, 1));
        assertTrue(progress.available(ArcaneBolt));
        assertEquals(progress.count(ArcaneBolt), 0);
        assertTrue(forge.equipInvocation(two, spell.withCore(Spark, false)));
        wins(progress, 2, Map.of(Feat.PAIR_UR, 1));
        var save = new SaveFileData();
        forge.save(save, List.of(one, two));
        forge.load(save, List.of(one, two));
        assertSame(progress.tracked(), ArcaneBolt);
        assertEquals(progress.count(ArcaneBolt), 2);
        assertTrue(progress.isNew(Study) && progress.isNew(Spark) && progress.isNew(InvocationModifier.Cinders));
        assertEquals(progress.newCount(true), 3);
        progress.markAllSeen(false);
        assertTrue(progress.isNew(Study));
        wins(progress, ArcaneBolt.target() - 2, Map.of(Feat.PAIR_UR, 1, Feat.SPELL_PAIR, 90));
        assertTrue(progress.ready(ArcaneBolt));
        assertFalse(forge.equipInvocation(one, spell));
        assertFalse(progress.master(buyer, ArcaneBolt));
        when(buyer.getShards()).thenReturn(1);
        assertFalse(progress.purchase(buyer, ArcaneBolt, false));
        when(buyer.getShards()).thenReturn(50);
        assertTrue(progress.purchase(buyer, ArcaneBolt, false));
        verify(buyer).takeShards(2);
        assertFalse(progress.purchase(buyer, ArcaneBolt, false));
        assertEquals(progress.count(ArcaneBolt), 0);
        assertNull(progress.tracked());
        assertTrue(forge.equipInvocation(one, spell));
        one.getMain().add(spell.card());
        var mastered = spell.withCore(ArcaneBolt, true);
        assertFalse(forge.equipInvocation(one, mastered));
        qualify(progress, ArcaneBolt, ArcaneBolt.masteryTarget());
        assertTrue(progress.master(buyer, ArcaneBolt));
        verify(buyer).takeShards(10);
        assertTrue(forge.equipInvocation(one, mastered));
        forge.save(save, List.of(one, two));
        forge.load(save, List.of(one, two));
        assertEquals(forge.invocation(one), mastered);
        assertEquals(forge.invocation(two), spell.withCore(Spark, false));
        assertEquals(one.getMain().count(mastered.card()), 1);
        assertEquals(Soulforge.placement(one, InvocationCard.class), DeckSection.Main);
    }

    @Test
    public void allCoresAreReachableAndTheirWebIncludesEveryLocalAndFocusedLink() {
        var progress = new ChampionProgress();
        var buyer = mock(AdventurePlayer.class);
        when(buyer.getShards()).thenReturn(1000);
        var events = new EnumMap<Feat, Integer>(Feat.class);
        for (var feat : Feat.values()) events.put(feat, 1000);
        var keys = new HashSet<String>();
        for (var part : SoulforgePart.all()) assertTrue(keys.add(part.key()), part.key());
        var web = ChampionWeb.cores();
        var shown = new HashSet<String>();
        for (var link : web.links()) shown.add(link.from().part().name() + "/" + link.to().part().name());
        for (var core : values()) {
            assertEquals(progress.unlocked(core), STARTERS.contains(core), core.name());
            assertTrue(core.supports(true) || core.supports(false));
            var neighbors = new HashSet<>(core.parents());
            var node = web.node(core);
            for (var key : core.parents()) {
                var parent = valueOf(key);
                if (!core.central()) assertTrue(node.distance() > web.node(parent).distance(), core.label());
                if (parent.color == core.color) assertTrue(shown.contains(key + "/" + core.name()), core.label());
            }
            for (var other : values()) {
                if (other.parents().contains(core.name())) neighbors.add(other.name());
                if (other == core) continue;
                var b = web.node(other);
                assertTrue(Math.hypot(node.x() - b.x(), node.y() - b.y()) > 68, core.label() + " / " + other.label());
            }
            var focused = ChampionWeb.focus(core);
            for (var link : focused.links()) {
                var other = link.from().part() == core ? link.to() : link.from();
                assertTrue(neighbors.remove(other.part().name()));
            }
            assertTrue(neighbors.isEmpty(), core.name());
        }
        for (int round = 0; round < 180; round++) {
            progress.record(events, true);
            for (var core : values()) {
                if (progress.ready(core)) assertTrue(progress.purchase(buyer, core, progress.unlocked(core)));
            }
        }
        for (var core : values()) assertTrue(progress.mastered(core), core.label());
    }
}
