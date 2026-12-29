package forge.adventure.champion;

import org.testng.annotations.Test;

import java.util.List;

import static forge.adventure.champion.InvocationCard.effect;
import static forge.adventure.champion.InvocationCore.*;
import static org.testng.Assert.*;

public class AdventureInvocationMagnitudeTest {
    @Test
    public void reducingMagnitudeNeverTurnsACombatTrickIntoRemovalOrReversesDamage() {
        for (InvocationCore core : List.of(Growth, Dampen, Ember)) {
            assertEquals(effect(core, -2), effect(core, 0), core.name());
        }
    }

    @Test
    public void reversingLifeKeepsTheSamePlayerAndPreservesFixedEffects() {
        var healing = effect(Healing, -2);
        assertEquals(healing.text(), "You lose 4 life.");
        assertEquals(healing.description(), "You lose -2M (4) life.");
        assertTrue(healing.script().startsWith("LoseLife | Defined$ You"));
        var dread = effect(Dread, -2);
        assertEquals(dread.text(), "Target opponent discards a card and gains 2 life.");
        assertEquals(dread.description(), "Target opponent discards a card and gains -M (2) life.");
        assertTrue(dread.followUp().startsWith("GainLife | Defined$ Targeted"));
        assertNull(effect(Dread, 0).followUp());
    }
}
