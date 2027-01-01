package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.Feat;
import forge.adventure.champion.SoulforgePart;
import forge.ai.AITest;
import forge.game.Game;
import forge.game.GameEntity;
import forge.game.GameEntityCounterTable;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.card.CardDamageTable;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.cost.CostAdjustment;
import forge.game.event.GameEventGameOutcome;
import forge.game.mana.ManaCostBeingPaid;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static forge.adventure.champion.ChampionPart.named;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.testng.Assert.fail;

/** Play a Champion in a real game with the same trigger handling for every slot. */
abstract class ChampionGameTestBase extends AITest {
    protected void addCardsToLibrary(Player player, int count) {
        for (int i = 0; i < count; i++)
            addCardToZone("Forest", player, ZoneType.Library);
    }

    protected static Card play(Player player, ChampionBuild build) {
        Card card = Card.fromPaperCard(build.card(), player);
        player.getZone(ZoneType.Hand).add(card);
        Card permanent = player.getGame().getAction().moveToPlay(card, null, AbilityKey.newMap());
        resolveTriggers(player.getGame());
        return permanent;
    }

    protected static ChampionBuild baseBuild(String... names) {
        ChampionBuild build = ChampionBuild.starter();
        for (String name : names) build = build.with(named(name), false);
        return build;
    }

    protected void castSpell(Player player, String name, Card... targets) {
        castSpell(player, addCardToZone(name, player, ZoneType.Hand), targets);
    }

    protected static void castSpell(Player player, Card card, Card... targets) {
        Game game = player.getGame();
        var spell = card.getSpells().get(0);
        spell.setActivatingPlayer(player);
        for (Card target : targets) spell.getTargets().add(target);
        spell.setHostCard(game.getAction().moveToStack(card, spell));
        game.getStack().add(spell);
        resolveTriggers(game);
    }

    protected int payable(Player p, String name) {
        var card = addCardToZone(name, p, ZoneType.Hand);
        var spell = card.getSpells().get(0);
        spell.setActivatingPlayer(p);
        var cost = new ManaCostBeingPaid(card.getManaCost());
        CostAdjustment.adjust(cost, spell, p, null, true, false);
        return cost.getConvertedManaCost();
    }

    protected static void wins(ChampionProgress progress, int games, Map<Feat, Integer> feats) {
        for (int i = 0; i < games; i++) progress.record(feats, true);
    }

    protected static void qualify(ChampionProgress progress, SoulforgePart part, int games) {
        var goal = progress.objective(part);
        var results = new java.util.EnumMap<Feat, Integer>(Feat.class);
        results.put(goal.first().feat(), goal.first().minimum());
        if (goal.second() != null) results.put(goal.second().feat(), goal.second().minimum());
        wins(progress, games, results);
    }

    protected static void win(Player player) {
        player.getSingleOpponent().concede();
        player.getGame().getAction().checkStateEffects(true);
        org.testng.Assert.assertTrue(player.getGame().isGameOver());
    }

    protected static Map<Feat, Integer> settle(Game game, ChampionBattle battle) {
        game.fireEvent(new GameEventGameOutcome(1, List.of(), "", ""));
        ChampionProgress progress = mock(ChampionProgress.class);
        battle.settle(progress);
        ArgumentCaptor<List<ChampionBattle.Result>> games = ArgumentCaptor.captor();
        verify(progress).recordMatch(games.capture());
        org.testng.Assert.assertEquals(games.getValue().size(), 1);
        return games.getValue().get(0).feats();
    }

    protected static void phase(Player active, PhaseType phase) {
        var game = active.getGame();
        game.getPhaseHandler().devModeSet(phase, active, false);
        // Like the regular phase runner, refresh triggers restricted to the new phase.
        game.getTriggerHandler().resetActiveTriggers();
        game.getTriggerHandler().runTrigger(TriggerType.Phase, AbilityKey.mapFromPlayer(active), false);
        resolveTriggers(game);
    }

    protected static void attack(Card c, Card... others) {
        var owner = c.getController();
        var combat = new Combat(owner);
        combat.addAttacker(c, owner.getSingleOpponent());
        for (Card other : others) combat.addAttacker(other, owner.getSingleOpponent());
        Game game = owner.getGame();
        game.getStack().freezeStack(null);
        CombatUtil.checkDeclaredAttacker(game, c, combat, true);
        game.getStack().unfreezeStack();
        resolveTriggers(game);
    }

    protected static void hit(Card source, GameEntity target, int amount, boolean combat) {
        Game game = source.getGame();
        var damage = new CardDamageTable();
        damage.put(source, target, amount);
        game.getAction().dealDamage(combat, damage, new CardDamageTable(), new GameEntityCounterTable(), null);
        resolveTriggers(game);
    }

    protected static void resolveTriggers(Game game) {
        // Multiple copied permanents can each bring several doubled enter triggers.
        for (int i = 0; i < 32; i++) {
            game.getAction().checkStateEffects(true);
            game.getStack().addAllTriggeredAbilitiesToStack();
            if (game.getStack().isEmpty()) {
                return;
            }
            game.getStack().resolveStack();
        }
        fail("Champion triggers didn't terminate");
    }
}
