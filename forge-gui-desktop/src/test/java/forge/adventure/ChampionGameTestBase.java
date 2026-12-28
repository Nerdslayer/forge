package forge.adventure;

import forge.adventure.champion.ChampionBuild;
import forge.ai.AITest;
import forge.game.Game;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import static forge.adventure.champion.ChampionPart.named;
import static org.testng.Assert.fail;

/** Play a Champion in a real game with the same trigger handling for every slot. */
abstract class ChampionGameTestBase extends AITest {
    protected void addCardsToLibrary(Player player, int count) {
        for (int i = 0; i < count; i++)
            addCardToZone("Forest", player, ZoneType.Library);
    }

    protected static Card play(Player player, ChampionBuild build) {
        Card card = Card.fromPaperCard(build.card(), player);
        player.getZone(ZoneType.Hand).add(card);
        Card permanent = player.getGame().getAction().moveToPlay(card, null, AbilityKey.newMap());
        resolveTriggers(player.getGame());
        return permanent;
    }

    protected static ChampionBuild baseBuild(String... names) {
        ChampionBuild build = ChampionBuild.starter();
        for (String name : names) build = build.with(named(name), false);
        return build;
    }

    protected void castSpell(Player player, String name) {
        Game game = player.getGame();
        Card card = addCardToZone(name, player, ZoneType.Hand);
        var spell = card.getSpells().get(0);
        spell.setActivatingPlayer(player);
        spell.setHostCard(game.getAction().moveToStack(card, spell));
        game.getStack().add(spell);
        resolveTriggers(game);
    }

    protected static void resolveTriggers(Game game) {
        // Multiple copied permanents can each bring several doubled enter triggers.
        for (int i = 0; i < 32; i++) {
            game.getAction().checkStateEffects(true);
            game.getStack().addAllTriggeredAbilitiesToStack();
            if (game.getStack().isEmpty()) {
                return;
            }
            game.getStack().resolveStack();
        }
        fail("Champion triggers didn't terminate");
    }
}
