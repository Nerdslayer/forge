package forge.adventure.champion;

import org.testng.annotations.Test;

import java.util.List;

import static forge.adventure.champion.InvocationCore.*;
import static org.testng.Assert.*;

public class AdventureInvocationMagnitudeTest {
    private static InvocationEffect effect(InvocationCore core, int m) {
        return InvocationEffect.of(core, m, null, false);
    }

    @Test
    public void reducingMagnitudeNeverTurnsACombatTrickIntoRemovalOrReversesDamage() {
        for (InvocationCore core : List.of(Growth, Dampen, Ember)) {
            assertEquals(effect(core, -2), effect(core, 0), core.name());
        }
    }

    @Test
    public void reversingLifeKeepsTheSamePlayerAndPreservesFixedEffects() {
        var healing = effect(Healing, -2);
        assertTrue(healing.text().endsWith("You lose 4 life."));
        assertTrue(healing.description().endsWith("You lose -2M (4) life."));
        assertTrue(healing.steps().get(0).startsWith("PreventDamage"));
        assertTrue(healing.steps().get(1).startsWith("LoseLife | Defined$ You"));
        assertEquals(effect(Healing, 0).steps().size(), 1);
        var dread = effect(Dread, -2);
        assertEquals(dread.text(), "Target opponent discards a card and gains 2 life.");
        assertEquals(dread.description(), "Target opponent discards a card and gains -M (2) life.");
        assertTrue(dread.steps().get(1).startsWith("GainLife | Defined$ Targeted"));
        assertEquals(effect(Dread, 0).steps().size(), 1);
    }
}
