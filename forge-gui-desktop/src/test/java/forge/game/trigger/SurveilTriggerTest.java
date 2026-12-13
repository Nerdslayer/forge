package forge.game.trigger;

import forge.ai.AITest;
import forge.ai.PlayerControllerAi;
import forge.game.Game;
import forge.game.ability.AbilityFactory;
import forge.game.ability.AbilityKey;
import forge.game.ability.AbilityUtils;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertSame;

public class SurveilTriggerTest extends AITest {
    @Test
    public void countIncludesCardsRemovedFromThePickerInput() {
        Game game = initAndCreateGame();
        Player player = game.getPlayers().get(1);
        Card observer = addCard("Mirko, Obsessive Theorist", player);
        addCardToZone("Island", player, ZoneType.Library);
        addCardToZone("Island", player, ZoneType.Library);
        player.dangerouslySetController(new PlayerControllerAi(game, player, player.getLobbyPlayer()) {
            @Override
            public ImmutablePair<CardCollection, CardCollection> arrangeForSurveil(CardCollection cards) {
                CardCollection toGraveyard = new CardCollection(cards);
                cards.clear();
                return ImmutablePair.of(cards, toGraveyard);
            }
        });
        game.getAction().checkStateEffects(true);
        game.copyLastState();

        SpellAbility surveil = AbilityFactory.getAbility("DB$ Surveil | Amount$ 3", observer);
        surveil.setActivatingPlayer(player);
        AbilityUtils.resolve(surveil);
        game.getTriggerHandler().runWaitingTriggers();
        game.getStack().addAllTriggeredAbilitiesToStack();

        assertEquals(player.getCardsIn(ZoneType.Graveyard).size(), 2);
        assertEquals(game.getStack().size(), 1);
        SpellAbility trigger = game.getStack().peekAbility();
        assertSame(trigger.getHostCard(), observer);
        assertSame(trigger.getTriggeringObject(AbilityKey.Player), player);
        assertEquals(trigger.getTriggeringObject(AbilityKey.Amount), 2);
    }
}
