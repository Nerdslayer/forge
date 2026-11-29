package forge.ai.ability;

import forge.ai.AITest;
import forge.ai.SpellApiToAi;
import forge.game.Game;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import org.testng.AssertJUnit;
import org.testng.annotations.Test;

public class CopySpellAbilityAiTest extends AITest {
    @Test
    public void abilityCopierRejectsFaceDownSpell() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        SpellAbility copy = getCopyAbility(addCard("Weaver of Harmony", ai), ai);
        putFaceDownSpellOnStack(game, ai);

        AssertJUnit.assertFalse(SpellApiToAi.Converter.get(copy).canPlayWithSubs(ai, copy).willingToPlay());
        AssertJUnit.assertTrue(copy.getTargets().isEmpty());
    }

    @Test
    public void creatureSpellCopierAcceptsFaceDownSpell() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        SpellAbility copy = getCopyAbility(addCardToZone("Double Major", ai, ZoneType.Hand), ai);
        copy.putParam("AILogic", "Always"); // Bypass the random chance to copy an AI's own spell.
        SpellAbility faceDown = putFaceDownSpellOnStack(game, ai);

        AssertJUnit.assertTrue(SpellApiToAi.Converter.get(copy).canPlayWithSubs(ai, copy).willingToPlay());
        AssertJUnit.assertSame(faceDown, copy.getTargets().getFirstTargetedSpell());
    }

    private SpellAbility getCopyAbility(Card card, Player ai) {
        SpellAbility copy = card.getSpellAbilities().stream()
                .filter(sa -> sa.getApi() == ApiType.CopySpellAbility).findFirst().orElseThrow();
        copy.setActivatingPlayer(ai);
        return copy;
    }

    private SpellAbility putFaceDownSpellOnStack(Game game, Player ai) {
        Card card = createCard("Hooded Hydra", ai);
        game.getStackZone().add(card);
        SpellAbility faceDown = card.getSpellAbilities().stream()
                .filter(SpellAbility::isCastFaceDown).findFirst().orElseThrow();
        card.turnFaceDown(true);
        faceDown.setActivatingPlayer(ai);
        game.getStack().add(faceDown);
        AssertJUnit.assertNull(game.getStack().peekAbility().getApi());
        return game.getStack().peekAbility();
    }
}
