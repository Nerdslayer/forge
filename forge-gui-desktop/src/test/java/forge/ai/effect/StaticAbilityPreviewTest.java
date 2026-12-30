package forge.ai.effect;

import java.util.HashSet;
import java.util.List;

import forge.ai.AITest;
import forge.game.Game;
import forge.game.ability.AbilityFactory;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCopyService;
import forge.game.card.CounterEnumType;
import forge.game.zone.ZoneType;
import forge.trackable.TrackableProperty;
import org.testng.Assert;
import org.testng.annotations.Test;

public class StaticAbilityPreviewTest extends AITest {
    @Test
    public void previewUpdatesOnlyItsCopiesAndRestoreUsesTheLiveCard() {
        final Game game = initAndCreateGame();
        final var player = game.getPlayers().get(0);
        final Card crusader = addCard("Crusader of Odric", player);
        final Card bears = addCard("Grizzly Bears", player);
        final Card anthem = addCardToZone("Glorious Anthem", player, ZoneType.Hand);
        game.getAction().checkStaticAbilities(false);
        assertDisplayedStats(crusader, 2, 2);
        assertDisplayedStats(bears, 2, 2);

        final Card copy = CardCopyService.getLKICopy(crusader);
        final Card incoming = CardCopyService.getLKICopy(anthem);
        incoming.setLastKnownZone(player.getZone(ZoneType.Battlefield));
        final var preview = new CardCollection(List.of(copy, incoming));
        game.getAction().checkStaticAbilities(false, new HashSet<>(), preview);
        assertDisplayedStats(copy, 3, 3);
        Assert.assertEquals(bears.getNetPower(), 3);
        for (final Card card : List.of(crusader, bears)) {
            Assert.assertEquals(card.getView().getCurrentState().getPower(), 2);
            Assert.assertEquals(card.getView().getCurrentState().getToughness(), 2);
        }

        // The first normal pass must refresh the live Crusader even if the copy was cleared first.
        addCards("Savannah Lions", 2, player);
        game.getAction().checkStaticAbilities(false);
        assertDisplayedStats(crusader, 4, 4);
        assertDisplayedStats(bears, 2, 2);
    }

    @Test
    public void equipPreviewKeepsBothCreaturesDisplayedAtFullStrength() {
        final Game game = initAndCreateGame();
        final var ai = game.getPlayers().get(1);
        final Card wearer = addCard("Crusader of Odric", ai);
        wearer.setCounters(CounterEnumType.P1P1, 1);
        final Card target = addCard("Grizzly Bears", ai);
        addCard("Glorious Anthem", ai);
        final Card equipment = addCard("Bonesplitter", ai);
        equipment.attachToEntity(wearer, null);
        game.getAction().checkStaticAbilities(false);
        assertDisplayedStats(wearer, 6, 4);
        assertDisplayedStats(target, 3, 3);

        // Dirty properties catch even a transient change that the restore pass corrects.
        final var creatures = List.of(wearer, target);
        for (final Card creature : creatures) {
            creature.getView().getCurrentState().registerConsumer(1);
        }
        final var attach = AbilityFactory.getAbility("AB$ Attach | Cost$ 1 | ValidTgts$ Creature.YouCtrl", equipment);
        attach.setActivatingPlayer(ai);
        attach.getTargets().add(target);
        final var state = new OutcomeState();
        AttachmentOutcomeEvaluator.INSTANCE.evaluateOutcome(attach, new OutcomeEvaluationContext(ai, null, state));
        Assert.assertSame(state.card(equipment).getAttachedTo(), state.card(target));
        for (final Card creature : creatures) {
            final var dirty = creature.getView().getCurrentState().getAndClearDirtyProps(1);
            Assert.assertFalse(dirty.contains(TrackableProperty.Power) || dirty.contains(TrackableProperty.Toughness),
                    creature + " published preview stats");
        }
        Assert.assertSame(equipment.getAttachedTo(), wearer);
        assertDisplayedStats(wearer, 6, 4);
        assertDisplayedStats(target, 3, 3);

        equipment.attachToEntity(target, null);
        game.getAction().checkStaticAbilities(false);
        assertDisplayedStats(wearer, 4, 4);
        assertDisplayedStats(target, 5, 3);
    }

    private static void assertDisplayedStats(final Card card, final int power, final int toughness) {
        final var view = card.getView().getCurrentState();
        Assert.assertEquals(view.getPower(), power, card.getName());
        Assert.assertEquals(view.getToughness(), toughness, card.getName());
        Assert.assertEquals(view.getPower(), card.getNetPower());
        Assert.assertEquals(view.getToughness(), card.getNetToughness());
    }
}
