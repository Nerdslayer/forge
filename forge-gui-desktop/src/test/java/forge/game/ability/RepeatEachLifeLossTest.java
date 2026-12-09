package forge.game.ability;

import forge.ai.AITest;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;

public class RepeatEachLifeLossTest extends AITest {
    @DataProvider
    public Object[][] lifeLossBatches() {
        return new Object[][] {{"", 2}, {" | LoseLifeMap$ True", 1}};
    }

    @Test(dataProvider = "lifeLossBatches")
    public void repeatedLifeLossUsesTheRequestedBatch(String batching, int expectedTriggers) {
        final var game = initAndCreateThreePlayerGame();
        final var caster = game.getPlayers().get(1);
        final var opponents = caster.getOpponents();
        addCard("Ob Nixilis, Captive Kingpin", caster);
        final var source = addCard("Grizzly Bears", caster);
        source.setSVar("DrainOne", "DB$ LoseLife | Defined$ Player.IsRemembered | LifeAmount$ 1");
        final var repeat = AbilityFactory.getAbility("DB$ RepeatEach | RepeatPlayers$ Opponent"
                + " | RepeatSubAbility$ DrainOne" + batching, source);
        repeat.setActivatingPlayer(caster);
        game.getAction().checkStaticAbilities(false);
        game.getTriggerHandler().resetActiveTriggers();

        AbilityUtils.resolve(repeat);
        game.getTriggerHandler().runWaitingTriggers();
        game.getStack().addAllTriggeredAbilitiesToStack();

        assertEquals(opponents.size(), 2);
        for (final var opponent : opponents) {
            assertEquals(opponent.getLife(), 19);
        }
        assertEquals(game.getStack().size(), expectedTriggers);
    }
}
