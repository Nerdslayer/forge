package forge.ai.effect;

import forge.ai.AITest;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCopyService;
import forge.game.keyword.Keyword;
import forge.game.zone.ZoneType;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.HashSet;
import java.util.Set;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class SharedKeywordDependencyTest extends AITest {
    @Test
    public void escapedShapeshifterFollowsKeywordsFromLaterEffects() {
        final var game = initAndCreateGame();
        final var player = game.getPlayers().get(0);
        final var opponent = game.getPlayers().get(1);
        final Card shapeshifter = addCard("Escaped Shapeshifter", player);
        final Card donor = addCard("Grizzly Bears", opponent);
        final Card aura = addCard("Angelic Gift", opponent);
        aura.attachToEntity(donor, null);

        game.getAction().checkStaticAbilities(false);
        assertTrue(donor.hasKeyword(Keyword.FLYING));
        assertTrue(shapeshifter.hasKeyword(Keyword.FLYING), "The later Aura must apply before the shared grant");

        donor.setController(player, game.getNextTimestamp());
        game.getAction().checkStaticAbilities(false);
        assertFalse(shapeshifter.hasKeyword(Keyword.FLYING));

        donor.setController(opponent, game.getNextTimestamp());
        game.getAction().checkStaticAbilities(false);
        assertTrue(shapeshifter.hasKeyword(Keyword.FLYING));

        game.getAction().exile(aura, null, null);
        game.getAction().checkStaticAbilities(false);
        assertFalse(shapeshifter.hasKeyword(Keyword.FLYING));
    }

    @Test
    public void sharingPreservesDifferentHexproofVariants() {
        final var game = initAndCreateGame();
        final var player = game.getPlayers().get(0);
        final Card recipient = addCard("Grizzly Bears", player);
        recipient.addStaticAbility("Mode$ Continuous | AffectedDefined$ Self | AddKeyword$ Hexproof"
                + " | SharedKeywordsZone$ Battlefield | SharedRestrictions$ Creature.Other+YouCtrl");
        final Card blueSource = addCard("Sporeweb Weaver", player);
        final Card wearer = addCard("Grizzly Bears", player);
        final Card equipment = addCard("Dragonfire Blade", player);
        equipment.attachToEntity(wearer, null);

        game.getAction().checkStaticAbilities(false);
        assertTrue(recipient.hasKeyword("Hexproof:Blue"));
        assertTrue(recipient.hasKeyword("Hexproof:Card.MonoColor:monocolored"));
        assertFalse(recipient.hasKeyword("Hexproof"));

        game.getAction().exile(blueSource, null, null);
        game.getAction().checkStaticAbilities(false);
        assertFalse(recipient.hasKeyword("Hexproof:Blue"));
        assertTrue(recipient.hasKeyword("Hexproof:Card.MonoColor:monocolored"));
    }

    @Test
    public void sharingReadsProjectedDonorsDuringStaticRecalculation() {
        final var game = initAndCreateGame();
        final var player = game.getPlayers().get(0);
        final var opponent = game.getPlayers().get(1);
        final Card shapeshifter = addCard("Escaped Shapeshifter", player);
        final Card donor = addCard("Grizzly Bears", opponent);
        final Card aura = addCard("Angelic Gift", opponent);

        final Card donorCopy = CardCopyService.getLKICopy(donor);
        final Card auraCopy = CardCopyService.getLKICopy(aura);
        auraCopy.setEntityAttachedTo(donorCopy);
        donorCopy.addAttachedCard(auraCopy);
        final CardCollection preList = new CardCollection(Set.of(donorCopy, auraCopy));

        game.getAction().checkStaticAbilities(false, new HashSet<>(Set.of(donorCopy, auraCopy)), preList);
        assertTrue(donorCopy.hasKeyword(Keyword.FLYING));
        assertTrue(shapeshifter.hasKeyword(Keyword.FLYING));
        assertFalse(donor.hasKeyword(Keyword.FLYING));

        game.getAction().checkStaticAbilities(false);
        assertFalse(shapeshifter.hasKeyword(Keyword.FLYING));
    }

    @DataProvider
    public Object[][] sharedKeywordLayers() {
        return new Object[][] {{""}, {" | AddType$ Spirit"}};
    }

    @Test(dataProvider = "sharedKeywordLayers")
    public void simultaneousEntryUsesTheSameDonorsForDependencyAndApplication(String earlierLayer) {
        final var game = initAndCreateGame();
        final var player = game.getPlayers().get(0);
        final Card recipient = addCard("Grizzly Bears", player);
        recipient.addStaticAbility("Mode$ Continuous | AffectedDefined$ Self | AddKeyword$ Flying & Vigilance"
                + " | SharedKeywordsZone$ Battlefield | SharedRestrictions$ Creature.namedStorm Crow,Creature.namedRuneclaw Bear"
                + earlierLayer);
        final Card grant = addCard("Hill Giant", player);
        grant.addStaticAbility("Mode$ Continuous | Affected$ Creature.withFlying+YouCtrl,Creature.namedRuneclaw Bear"
                + " | AddKeyword$ Vigilance");
        final Card donor = addCard("Runeclaw Bear", player);
        final Card incoming = addCardToZone("Storm Crow", player, ZoneType.Graveyard);
        final Card incomingCopy = CardCopyService.getLKICopy(incoming);
        incomingCopy.setLastKnownZone(player.getZone(ZoneType.Battlefield));

        game.getAction().checkStaticAbilities(false, new HashSet<>(), new CardCollection(incomingCopy), Set.of(recipient));

        assertTrue(donor.hasKeyword(Keyword.VIGILANCE));
        assertTrue(recipient.hasKeyword(Keyword.VIGILANCE), "The earlier permanent should share vigilance from the live donor");
        assertFalse(recipient.hasKeyword(Keyword.FLYING), "The earlier permanent should not see the incoming donor yet");
    }
}
