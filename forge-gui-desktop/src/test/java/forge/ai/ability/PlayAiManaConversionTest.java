package forge.ai.ability;

import forge.ai.AITest;
import forge.game.ability.AbilityFactory;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertSame;

public class PlayAiManaConversionTest extends AITest {
    @Test
    public void optionalPlayUsesTheEffectsManaConversionForItsChoice() {
        final var game = initAndCreateGame();
        final var ai = game.getPlayers().get(1);
        final var source = addCard("Grizzly Bears", ai);
        final var island = addCard("Island", ai);
        final var bolt = addCardToZone("Lightning Bolt", ai, ZoneType.Exile);
        final var play = AbilityFactory.getAbility("DB$ Play | Optional$ True | CopyCard$ True", source);
        play.setActivatingPlayer(ai);
        final var logic = new PlayAi();

        assertNull(logic.chooseSingleCard(ai, play, List.of(bolt), true, null, Map.of()));
        play.putParam("ManaConversion", "AnyType->AnyType");
        assertSame(logic.chooseSingleCard(ai, play, List.of(bolt), true, null, Map.of()), bolt);
        assertFalse(bolt.getFirstSpellAbility().hasParam("ManaConversion"));

        island.setTapped(true);
        assertNull(logic.chooseSingleCard(ai, play, List.of(bolt), true, null, Map.of()));
    }
}
