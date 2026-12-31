package forge.adventure;

import com.google.common.collect.HashMultimap;
import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.Feat;
import forge.card.MagicColor;
import forge.game.Game;
import forge.game.GameEntity;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.cost.CostAdjustment;
import forge.game.cost.CostSacrifice;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventCardSacrificed;
import forge.game.keyword.Keyword;
import forge.game.mana.ManaCostBeingPaid;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.List;

import static forge.adventure.champion.ChampionPart.named;
import static org.testng.Assert.*;

public class AdventureChampionArmsTest extends ChampionGameTestBase {
    // Put the activation on the stack directly. Costs are tested separately from resolution.
    private static void activate(Card source, Card... targets) {
        var ability = source.getSpellAbilities().stream().filter(sa -> sa.isActivatedAbility() && !sa.isManaAbility())
                .findFirst().orElseThrow();
        ability.setActivatingPlayer(source.getController());
        for (Card target : targets) ability.getTargets().add(target);
        source.getGame().getStack().add(ability);
        resolveTriggers(source.getGame());
    }

    @Test
    public void castsCountOncePerSpellAndEachModifiedAttackerCountsOnce() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        Card hero = play(p, baseBuild("Construct", "Engraved Grip"));
        Card ally = addCard("Runeclaw Bear", p);
        Card enemy = addCard("Craw Wurm", opponent);
        castSpell(p, "Gird for Battle", hero, ally);
        assertEquals(hero.getCounters(CounterEnumType.P1P1), 2);
        assertEquals(ally.getCounters(CounterEnumType.P1P1), 1);
        castSpell(opponent, "Giant Growth", hero);
        castSpell(p, "Giant Growth", enemy);
        assertEquals(hero.getCounters(CounterEnumType.P1P1), 2);
        castSpell(p, "Bonesplitter");
        castSpell(opponent, "Bonesplitter");
        castSpell(p, "Holy Strength", hero);
        castSpell(opponent, "Holy Strength", ally);
        Card blade = p.getCardsIn(ZoneType.Battlefield).stream().filter(Card::isEquipment).findFirst().orElseThrow();
        blade.attachToEntity(hero, null);
        resolveTriggers(game);
        var attackers = HashMultimap.<GameEntity, Card>create();
        attackers.put(opponent, hero);
        attackers.put(opponent, ally);
        game.fireEvent(new GameEventAttackersDeclared(p, attackers));
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.EQUIPMENT), 1);
        assertEquals(scores.get(Feat.AURA), 1);
        assertEquals(scores.get(Feat.HEROIC), 2);
        assertEquals(scores.get(Feat.EQUIPPED), 1);
        assertEquals(scores.get(Feat.ENCHANTED), 1);
        assertEquals(scores.get(Feat.MODIFIED), 2);
    }

    @Test
    public void spendingTreasureAndLosingArtifactsDoNotCountAsTargetingThem() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var treasure = addToken("c_a_treasure_sac", p);
        var mana = treasure.getManaAbilities().get(0);
        mana.setActivatingPlayer(p);
        game.copyLastState();
        var params = AbilityKey.newMap();
        AbilityKey.addCardZoneTableParams(params, mana);
        game.getAction().sacrifice(List.of(treasure), mana, false, params);
        assertFalse(treasure.isInPlay());

        castSpell(p.getSingleOpponent(), "Disenchant", addCard("Sol Ring", p));
        castSpell(p, "Regrowth", p.getCardsIn(ZoneType.Graveyard).getFirst());
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.SCRAP), 1);
        assertFalse(scores.containsKey(Feat.ARTIFACT_TARGET));
        assertFalse(scores.containsKey(Feat.RELIC_TARGET));
    }

    @Test
    public void targetingWithTriggersAndActivationsCountsWithoutSpellCredit() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var anthem = addCard("Glorious Anthem", foe);
        play(p, baseBuild("Ranger"));
        assertFalse(anthem.isInPlay());
        var artifact = addCard("Ornithopter", foe);
        activate(addCard("Icy Manipulator", p), artifact);
        assertTrue(artifact.isTapped());
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.RELIC_TARGET), 2);
        assertEquals(scores.get(Feat.ARTIFACT_TARGET), 1);
        assertFalse(scores.containsKey(Feat.OPP_TARGET));
        assertFalse(scores.containsKey(Feat.SPELL));
    }

    @Test
    public void artifactSacrificesSpellsAndNonmanaActivationsHaveDifferentOwnersAndUnits() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Ornithopter");
        castSpell(opponent, "Ornithopter");
        Card catapult = play(p, baseBuild("Construct", "Siege Bow"));
        Card enemy = addCard("Ancient Brontodon", opponent);
        activate(catapult, enemy);
        castSpell(p, "Shock", enemy);
        castSpell(p, "Shock", catapult);
        castSpell(opponent, "Shock", enemy);
        castSpell(p, "Scar", enemy);
        assertEquals(enemy.getCounters(CounterEnumType.M1M1), 1);
        Card artifact = addCard("Sol Ring", p);
        game.fireEvent(new GameEventCardSacrificed(artifact.getView()));
        game.fireEvent(new GameEventCardSacrificed(enemy.getView()));
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.ARTIFACT_CREATURE), 1);
        assertEquals(scores.get(Feat.TAP_ABILITY), 1);
        assertEquals(scores.get(Feat.SCRAP), 1);
        assertEquals(scores.get(Feat.BLAST), 2);
        assertEquals(scores.get(Feat.CORRODE), 1);
        assertFalse(scores.containsKey(Feat.SACRIFICE));
    }

    @Test
    public void conditionalStrikeUsesLiveAttachmentsAndMagnetsOnlyMoveYourEquipment() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card belt = play(p, baseBuild("Construct", "Sword Belt"));
        Card runes = play(p, baseBuild("Construct", "Rune Blades"));
        Card magnet = play(p, baseBuild("Construct", "Magnetic Grip"));
        Card sword = addCard("Short Sword", p), other = addCard("Bonesplitter", p);
        Card opposing = addCard("Bonesplitter", p.getSingleOpponent());
        sword.attachToEntity(belt, null);
        other.attachToEntity(runes, null);
        resolveTriggers(game);
        assertTrue(belt.hasDoubleStrike());
        assertFalse(runes.hasDoubleStrike());
        castSpell(p, "Holy Strength", runes);
        assertTrue(runes.hasDoubleStrike());
        activate(magnet);
        assertEquals(sword.getEquipping(), magnet);
        assertEquals(other.getEquipping(), magnet);
        assertNull(opposing.getEquipping());
        assertFalse(belt.hasDoubleStrike());
        assertTrue(runes.hasDoubleStrike());
    }

    @Test
    public void attachedGearDrawsOnAttackWhileBracersDrawOnlyOnCast() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 10);
        play(p, baseBuild("Scripted Bracers"));
        Card axes = play(p, baseBuild("Construct", "Twin Axes"));
        castSpell(p, "Bonesplitter");
        castSpell(p, "Holy Strength", axes);
        castSpell(p, "Ornithopter");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        Card sword = p.getCardsIn(ZoneType.Battlefield).stream().filter(Card::isEquipment).findFirst().orElseThrow();
        sword.attachToEntity(axes, null);
        addCard("Short Sword", p);
        attack(axes);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 4);
    }

    @Test
    public void workshopDiscountsStackOnlyWhereTypesOverlapAndKeepColoredPips() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        play(p, baseBuild("Runesmith"));
        play(p, baseBuild("Precision Tools"));
        assertEquals(payable(p, "Loxodon Warhammer"), 1);
        assertEquals(payable(p, "Pacifism"), 1);
        assertEquals(payable(p, "Grasp of Darkness"), 2);
        assertEquals(payable(p, "Holy Strength"), 1);
        assertEquals(payable(p, "Myr Retriever"), 1);
        assertEquals(payable(p.getSingleOpponent(), "Loxodon Warhammer"), 3);
    }

    @Test
    public void armorerDiscountsOnlyYourEquipActivations() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        play(p, baseBuild("Armorer"));
        assertEquals(payable(p, "Loxodon Warhammer"), 3);
        for (Player owner : game.getPlayers()) {
            Card gear = addCard("Loxodon Warhammer", owner);
            var equip = gear.getSpellAbilities().stream().filter(SpellAbility::isEquip).findFirst().orElseThrow();
            equip.setActivatingPlayer(owner);
            var cost = new ManaCostBeingPaid(equip.getPayCosts().getTotalMana());
            CostAdjustment.adjust(cost, equip, owner, null, true, false);
            assertEquals(cost.getConvertedManaCost(), owner == p ? 2 : 3);
        }
    }

    @Test
    public void finsCheckTheDefendersIslandsAtBothRanks() {
        for (boolean mastered : List.of(false, true)) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
            Card fish = play(p, baseBuild("Construct").with(named("Fins"), mastered));
            Card blocker = addCard("Wind Drake", opponent);
            addCard("Island", p);
            game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, p, false);
            Combat combat = new Combat(p);
            game.getPhaseHandler().setCombat(combat);
            combat.addAttacker(fish, opponent);
            resolveTriggers(game);
            assertFalse(fish.hasKeyword(Keyword.FLYING));
            assertTrue(CombatUtil.canBlock(fish, blocker));
            addCard("Hallowed Fountain", opponent);
            resolveTriggers(game);
            assertFalse(CombatUtil.canBlock(fish, blocker));
        }
    }

    @Test
    public void grapplingVinesOnlyGiveTheirBonusWhileBlocking() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        Card ground = addCard("Runeclaw Bear", p);
        Card vines = play(opponent, baseBuild("Construct", "Grappling Vines"));
        assertEquals(vines.getNetPower(), 2);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, p, false);
        Combat combat = new Combat(p);
        game.getPhaseHandler().setCombat(combat);
        combat.addAttacker(ground, opponent);
        resolveTriggers(game);
        combat.addBlocker(ground, vines);
        resolveTriggers(game);
        assertEquals(vines.getNetPower(), 4);
        assertEquals(vines.getNetToughness(), 4);
        game.getPhaseHandler().setCombat(null);
        resolveTriggers(game);
        assertEquals(vines.getNetPower(), 2);
    }

    @Test
    public void temporaryWeaknessAndWitherDamageRemainSeparateInTheSameBuild() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card enemy = addCard("Ancient Brontodon", p.getSingleOpponent());
        Card carrier = play(p, baseBuild("Construct", "Blight Claw", "Cinder Tongue"));
        activate(carrier, enemy);
        assertEquals(enemy.getCounters(CounterEnumType.M1M1), 1);
        assertEquals(enemy.getDamage(), 0);
        play(p, baseBuild("Construct", "Withering Touch"));
        assertEquals(enemy.getCounters(CounterEnumType.M1M1), 1);
        assertEquals(enemy.getNetToughness(), 6);
    }

    @Test
    public void artifactCastsCreateTokensWithoutRetriggeringAndRivetsOnlyStrengthenMachines() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        play(p, baseBuild("Human", "Thopter Rig"));
        Card hand = play(p, baseBuild("Human", "Modular Grip"));
        Card gun = play(p, baseBuild("Construct", "Rivet Gun"));
        Card wings = play(p, baseBuild("Human", "Clockwork Wings"));
        assertEquals(wings.getNetPower(), 1);
        castSpell(p, "Ornithopter");
        assertEquals(wings.getNetPower(), 3);
        assertEquals(hand.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(p.getCreaturesInPlay().stream().filter(Card::isToken).count(), 1L);
        activate(gun);
        assertEquals(gun.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(hand.getCounters(CounterEnumType.P1P1), 1);
        assertTrue(p.getCreaturesInPlay().stream().filter(Card::isArtifact)
                .allMatch(card -> card.getCounters(CounterEnumType.P1P1) == 1));
        game.getAction().moveToGraveyard(gun, null);
        resolveTriggers(game);
        assertEquals(wings.getNetPower(), 1);
    }

    @Test
    public void countersAndPreventionResolveThroughTheGameRules() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        Card protectedCard = play(p, baseBuild("Construct", "Mirror Buckler"));
        assertEquals(protectedCard.getCounters(CounterEnumType.SHIELD), 1);
        castSpell(opponent, "Lightning Bolt", protectedCard);
        assertEquals(protectedCard.getCounters(CounterEnumType.SHIELD), 0);
        assertTrue(protectedCard.isInPlay());
        assertEquals(protectedCard.getDamage(), 0);
        activate(play(p, baseBuild("Helping Hand")), protectedCard);
        castSpell(opponent, "Shock", protectedCard);
        assertEquals(protectedCard.getDamage(), 1);
        Card guard = play(p, baseBuild("Sheltering Palm"));
        activate(guard, protectedCard);
        assertTrue(protectedCard.hasKeyword(Keyword.INDESTRUCTIBLE));
        assertFalse(guard.hasKeyword(Keyword.INDESTRUCTIBLE));
        castSpell(opponent, "Lightning Bolt", protectedCard);
        assertTrue(protectedCard.isInPlay());
    }

    @Test
    public void tappingAndDecayApplyTheSpecifiedCounters() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card target = addCard("Ancient Brontodon", p.getSingleOpponent());
        play(p, baseBuild("Construct", "Frost Grip"));
        assertTrue(target.isTapped());
        assertEquals(target.getCounters(CounterEnumType.STUN), 1);
        target.setTapped(false);
        attack(play(p, baseBuild("Construct", "Kraken Grasp")));
        assertTrue(target.isTapped());
        assertEquals(target.getCounters(CounterEnumType.STUN), 2);
        play(p, baseBuild("Construct", "Plague Gauntlet"));
        assertEquals(target.getCounters(CounterEnumType.M1M1), 3);
        assertEquals(target.getNetPower(), 6);
    }

    @Test
    public void attachmentSearchAndRecoveryPutCardsIntoHandFromTheRightZone() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 3);
        addCardToZone("Bonesplitter", p, ZoneType.Library);
        play(p, baseBuild("Construct", "Relic Blade"));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        assertTrue(p.getCardsIn(ZoneType.Hand).getFirst().isEquipment());
        Card bear = addCardToZone("Runeclaw Bear", p, ZoneType.Graveyard);
        activate(play(p, baseBuild("Grave Stitcher")), bear);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        assertTrue(p.getCardsIn(ZoneType.Graveyard).isEmpty());
        int library = p.getCardsIn(ZoneType.Library).size();
        activate(play(p, baseBuild("Salvage Hook")));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
        assertEquals(p.getCardsIn(ZoneType.Library).size(), library - 1);
    }

    @Test
    public void projectileAndFightDamageUseDifferentPowerAndRetaliationRules() {
        for (String body : List.of("Construct", "Beast")) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            Card target = addCard("Ancient Brontodon", p.getSingleOpponent());
            Card grip = play(p, baseBuild(body, "Crushing Grip"));
            int power = grip.getNetPower();
            assertEquals(target.getDamage(), power);
            assertEquals(grip.getDamage(), 0);
            Card bow = play(p, baseBuild(body, "Power Shot"));
            activate(play(p, baseBuild("Construct", "Branching Fingers")), bow);
            activate(bow, target);
            assertEquals(target.getDamage(), 2 * power + 1);
            Card wrestler = play(p, baseBuild(body, "Wrestler"));
            activate(wrestler, target);
            assertFalse(wrestler.isInPlay());
            assertEquals(target.isInPlay(), power == 2);
        }
    }

    @Test
    public void deathShotUsesLastPowerAndDoubleProwessTriggersTwice() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        Card fists = play(p, baseBuild("Construct", "Flurry"));
        Card axe = play(p, baseBuild("Construct", "Last Throw"));
        castSpell(p, "Giant Growth", axe);
        assertEquals(fists.getNetPower(), 4);
        assertEquals(axe.getNetPower(), 6);
        int before = opponent.getLife();
        game.copyLastState();
        axe.setDamage(axe.getNetToughness());
        resolveTriggers(game);
        assertEquals(opponent.getLife(), before - 6);
    }

    @Test
    public void manaAndCountersScaleWithTheChosenBody() {
        for (String name : List.of("Harvest Hands", "Worldroot Arms")) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            Card source = play(p, baseBuild("Beast", name).with(named("Beast"), true));
            activate(play(p, baseBuild("Branching Fingers")), source);
            var mana = source.getManaAbilities().get(0);
            source.setSickness(false);
            mana.setActivatingPlayer(p);
            source.tap(true, mana, p);
            game.getStack().add(mana);
            assertEquals(p.getManaPool().getAmountOfColor(MagicColor.GREEN), name.equals("Harvest Hands") ? 2 : 5);
            Card brawler = play(p, baseBuild("Construct", "Briar Gauntlets"));
            assertEquals(brawler.getNetPower(), 3);
            attack(brawler);
            assertEquals(brawler.getNetPower(), 4);
            assertEquals(brawler.getCounters(CounterEnumType.P1P1), 1);
        }
    }

    @Test
    public void sacrificeOutletsRequireAnotherCreatureAndGiveDifferentRewards() {
        for (String name : List.of("Ritual Knife", "Grafting Hooks", "Bone Saw", "Executioner's Axe")) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            addCardsToLibrary(p, 3);
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            Card outlet = play(p, baseBuild("Construct", name));
            var ability = outlet.getSpellAbilities().stream().filter(SpellAbility::isActivatedAbility).findFirst().orElseThrow();
            ability.setActivatingPlayer(p);
            var cost = ability.getPayCosts().getCostParts().stream().filter(CostSacrifice.class::isInstance).findFirst().orElseThrow();
            Card target = addCard("Runeclaw Bear", p.getSingleOpponent());
            assertFalse(cost.canPay(ability, p, false), name);
            addCard("Ornithopter", p);
            assertTrue(cost.canPay(ability, p, false), name);
            if (name.equals("Executioner's Axe")) {
                assertFalse(ability.canTarget(addCard("Walking Corpse", p.getSingleOpponent())));
                activate(outlet, target);
                assertFalse(target.isInPlay());
            } else {
                activate(outlet);
                if (name.equals("Ritual Knife")) assertEquals(settle(game, battle).get(Feat.SCRY), 1);
                if (name.equals("Grafting Hooks")) assertEquals(outlet.getCounters(CounterEnumType.P1P1), 1);
                if (name.equals("Bone Saw")) {
                    assertEquals(outlet.getNetPower(), 4);
                    assertEquals(outlet.getCounters(CounterEnumType.P1P1), 0);
                }
            }
        }
    }

    @Test
    public void effectsOnFlyingCreaturesAndFriendlyFireAreDistinct() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        Card sky = addCard("Air Elemental", opponent);
        Card guard = addCard("Runeclaw Bear", opponent);
        play(p, baseBuild("Construct", "Sky Snare"));
        assertFalse(sky.isInPlay());
        assertTrue(guard.isInPlay());
        Card friend = addCard("Wind Drake", p);
        Card enemy = addCard("Wind Drake", opponent);
        activate(play(p, baseBuild("Construct", "Scatterbow")));
        assertEquals(friend.getDamage(), 1);
        assertEquals(enemy.getDamage(), 1);
        assertEquals(guard.getDamage(), 0);
    }

    @Test
    public void tapActivationsExcludeManaAbilitiesAndOtherPlayers() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        Card elf = play(p, baseBuild("Elf"));
        var mana = elf.getManaAbilities().get(0);
        mana.setActivatingPlayer(p);
        elf.setSickness(false);
        elf.tap(true, mana, p);
        game.getStack().add(mana);
        Card archer = play(opponent, baseBuild("Construct", "Siege Bow"));
        activate(archer, elf);
        Card hook = play(p, baseBuild("Construct", "Binding Coil"));
        activate(hook, archer);
        assertTrue(archer.isTapped());
        assertEquals(settle(game, battle).get(Feat.TAP_ABILITY), 1);
    }
}
