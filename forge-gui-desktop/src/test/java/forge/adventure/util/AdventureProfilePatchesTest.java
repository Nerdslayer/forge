package forge.adventure.util;

import com.badlogic.gdx.utils.Array;
import forge.adventure.data.EnemyData;
import forge.adventure.data.RewardData;
import forge.ai.AITest;
import forge.deck.DeckSection;
import org.testng.annotations.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.testng.Assert.*;

public class AdventureProfilePatchesTest extends AITest {
    private static final String DECK = "common/decks/base.dck";
    private static final String ENEMIES = "common/world/enemies.json";
    private static final String SWAP = """
            {"add":"Lightning Bolt|M10","replace":["plains|M11","Plains"]}""";
    private static final String NAMED = """
            {"type":"card","count":1,"probability":0.2,"cardName":"Lightning Bolt|M10"}""";
    private static final String POOL = """
            {"type":"deckCard","count":1,"probability":0.4,"editions":["M10"],"cardTypes":["Instant"]}""";

    private static AdventureContentPacks load(AdventureContentPackTest.Fixture fixture, String swaps, String rewards)
            throws IOException {
        fixture.write("profile.json", """
                {"schemaVersion":1, "decks":{"%s":[%s]}, "rewards":{"%s":{"Wizard":[%s]}}}
                """.formatted(DECK, swaps, ENEMIES, rewards));
        return new AdventureContentPacks(fixture.root, "Other", fixture, fixture.root.resolve("profile.json"));
    }

    private static EnemyData wizard() {
        var enemy = new EnemyData();
        enemy.name = "Wizard";
        enemy.deck = new String[]{"decks/base.dck"};
        var gold = new RewardData();
        gold.type = "gold";
        enemy.rewards = new RewardData[]{gold};
        return enemy;
    }

    @Test public void reinstallPreservesNewStockCardsAndPatchedInstallsStayIdempotent() throws IOException {
        var f = new AdventureContentPackTest.Fixture();
        var packs = load(f, SWAP + ",{\"add\":\"Forest|M10\",\"section\":\"Sideboard\",\"replace\":[]}",
                NAMED + "," + POOL);
        for (String list : new String[]{"2 Plains|M10", "2 Lightning Bolt|M10\n[Sideboard]\n1 Forest|M10"}) {
            f.write(DECK, "[metadata]\nName=Upgraded\n[Main]\n1 Island|M10\n" + list + "\n");
            var deck = packs.loadDeck(f.root.resolve(DECK));
            assertEquals(deck.getMain().countAll(), 3);
            assertEquals(deck.getMain().countByName("Lightning Bolt"), 2);
            assertEquals(deck.getMain().countByName("Island"), 1);
            assertEquals(deck.get(DeckSection.Sideboard).countAll(), 1);
            var enemy = wizard();
            var entries = Array.with(enemy);
            packs.applyRewards(f.root.resolve(ENEMIES), entries);
            packs.applyRewards(f.root.resolve(ENEMIES), entries);
            assertEquals(enemy.rewards.length, 3);
            assertEquals(enemy.rewards[0].type, "gold");
            assertEquals(enemy.rewards[1].cardName, "Lightning Bolt|M10");
            assertEquals(enemy.rewards[2].editions, new String[]{"M10"});
            assertEquals(enemy.rewards[2].cardTypes, new String[]{"Instant"});
            assertEquals(enemy.rewards[2].probability, 0.4f);
        }
    }

    @Test public void conflictOrMissingEditionLeavesOtherSwapsAndRewardsAlone() throws IOException {
        var f = new AdventureContentPackTest.Fixture();
        f.write(DECK, "[metadata]\nName=Changed\n[Main]\n1 Plains|M10\n1 Island|M10\n");
        var packs = load(f, SWAP + """
                ,{"add":"Forest|INVALID","replace":["Plains"]},
                {"add":"Mountain|M10","replace":["Island"]}""", NAMED);
        var deck = packs.loadDeck(f.root.resolve(DECK));
        assertEquals(deck.getMain().countAll(), 2);
        assertEquals(deck.getMain().countByName("Plains"), 1);
        assertEquals(deck.getMain().countByName("Mountain"), 1);
        var enemy = wizard();
        packs.applyRewards(f.root.resolve(ENEMIES), Array.with(enemy));
        assertEquals(enemy.rewards.length, 1);
    }

    @Test public void planeOverridesAndMissingOrInvalidProfilesKeepStockBehavior() throws IOException {
        var f = new AdventureContentPackTest.Fixture();
        String override = "Other/decks/base.dck";
        String stock = "[metadata]\nName=Stock\n[Main]\n2 Plains|M10\n";
        f.write(override, stock);
        f.write(DECK, stock);
        var packs = load(f, SWAP, POOL);
        assertEquals(packs.loadDeck(f.root.resolve(override)).getMain().countByName("Plains"), 2);
        var enemy = wizard();
        packs.applyRewards(f.root.resolve("Other/world/enemies.json"), Array.with(enemy));
        assertEquals(enemy.rewards.length, 1);

        f.write("bad.json", "{broken");
        for (String name : new String[]{"bad.json", "missing.json"}) {
            var fallback = new AdventureProfilePatches(f.root, f.root.resolve(name));
            assertEquals(fallback.loadDeck(f.root.resolve(DECK)).getMain().countByName("Plains"), 2);
        }
    }

    @Test public void optionalReplacementsAndEnemyDefinitionsUseResolvedPaths() throws IOException {
        var f = new AdventureContentPackTest.Fixture();
        f.write("common/decks/optional.dck", "[metadata]\nName=Optional\n[Main]\n2 Plains|M10\n");
        f.write("profile.json", """
                {"schemaVersion":1,"decks":{"common/decks/optional.dck":[%s]},
                 "rewards":{"optional/sample/enemies.json":{"Optional Enemy":[%s]}}}
                """.formatted(SWAP, NAMED));
        Path profile = f.root.resolve("profile.json");
        var packs = new AdventureContentPacks(f.root, "Shandalar", f, profile);
        assertEquals(packs.findEnemy("Optional Display").rewards[0].cardName, "Lightning Bolt|M10");
        assertEquals(packs.loadDeck(f.resource(packs.resolveDeck("decks/base.dck"))).getMain().countByName("Lightning Bolt"), 2);
        f.cards.clear();
        var disabled = new AdventureContentPacks(f.root, "Shandalar", f, profile);
        assertNull(disabled.findEnemy("Optional Display").rewards);
        assertEquals(disabled.resolveDeck("decks/base.dck"), "decks/base.dck");
    }
}
