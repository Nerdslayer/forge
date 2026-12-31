package forge.player;

import forge.ai.AITest;
import forge.game.GameActionUtil;
import forge.game.ability.ApiType;
import forge.game.cost.CostPayLife;
import forge.game.cost.CostPayment;
import forge.game.cost.CostSacrifice;
import forge.game.zone.ZoneType;
import org.mockito.Mockito;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

public class FetchLandPaymentTest extends AITest {
    @Test
    public void lifeConfirmationAlsoCoversTheFetchLandSacrifice() {
        checkPayment("Flooded Strand", ApiType.ChangeZone, true, 19, List.of(CostPayLife.class));
        checkPayment("Prismatic Vista", ApiType.ChangeZone, true, 19, List.of(CostPayLife.class));
    }

    @Test
    public void decliningLifeLeavesTheLandUntappedAndLifeUnchanged() {
        checkPayment("Flooded Strand", ApiType.ChangeZone, false, 20, List.of(CostPayLife.class));
    }

    @Test
    public void fetchWithoutLifeStillConfirmsSacrifice() {
        checkPayment("Evolving Wilds", ApiType.ChangeZone, true, 20, List.of(CostSacrifice.class));
        checkPayment("Evolving Wilds", ApiType.ChangeZone, false, 20, List.of(CostSacrifice.class));
    }

    @Test
    public void unrelatedLifePaymentDoesNotSuppressSacrificeConfirmation() {
        checkPayment("Sinister Monolith", ApiType.Draw, true, 18, List.of(CostPayLife.class, CostSacrifice.class));
    }

    private void checkPayment(String name, ApiType api, boolean accept, int expectedLife, List<Class<?>> expectedPrompts) {
        final var game = initAndCreateGame();
        final var player = game.getPlayers().get(1);
        player.setLife(20, null);
        final var source = addCard(name, player);
        final var ability = source.getSpellAbilities().stream()
                .filter(sa -> sa.getApi() == api).findFirst().orElseThrow();
        ability.setActivatingPlayer(player);
        final var human = Mockito.mock(PlayerControllerHuman.class);
        final List<Class<?>> prompts = new ArrayList<>();
        Mockito.when(human.confirmPayment(Mockito.any(), Mockito.anyString(), Mockito.eq(ability)))
                .thenAnswer(call -> {
                    prompts.add(call.getArgument(0).getClass());
                    return accept;
                });

        final var payment = new CostPayment(ability.getPayCosts(), ability);
        final int mark = game.getTriggerHandler().getWaitingTriggerCount();
        final boolean paid = payment.payCost(new HumanCostDecision(human, player, ability, false, null));
        if (!paid) {
            GameActionUtil.rollbackAbility(ability, null, 0, payment, source, mark);
        }

        Assert.assertEquals(prompts, expectedPrompts, name);
        Assert.assertEquals(paid, accept, name);
        Assert.assertEquals(player.getLife(), expectedLife, name);
        Assert.assertTrue(source.isInZone(accept ? ZoneType.Graveyard : ZoneType.Battlefield), name);
        if (!accept) {
            Assert.assertFalse(source.isTapped(), name);
        }
    }
}
