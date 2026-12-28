package forge.adventure.champion;

import com.google.common.eventbus.Subscribe;
import forge.game.Game;
import forge.game.GameStage;
import forge.game.card.Card;
import forge.game.card.CardView;
import forge.game.card.CounterEnumType;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventBlockersDeclared;
import forge.game.event.GameEventCardChangeZone;
import forge.game.event.GameEventCardCounters;
import forge.game.event.GameEventCardDamaged;
import forge.game.event.GameEventGameOutcome;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.event.GameEventPlayerLivesChanged;
import forge.game.event.GameEventScry;
import forge.game.event.GameEventSpellAbilityCast;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.player.PlayerView;
import forge.game.player.RegisteredPlayer;
import forge.game.spellability.SpellAbility;
import forge.game.spellability.SpellAbilityStackInstance;
import forge.game.zone.ZoneType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Only installed on the real Adventure games, never AI simulations. Keep the game thread off the save. */
public final class ChampionBattle {
    private final List<Map<Feat, Integer>> finished = new ArrayList<>();

    public void trackGame(Game game, RegisteredPlayer adventurer) {
        for (Player player : game.getPlayers()) {
            if (player.getRegisteredPlayer() == adventurer) {
                game.subscribeToEvents(new Round(player));
                return;
            }
        }
    }

    /** Called on the Adventure thread once the match closes, including losses. */
    public synchronized List<String> settle(ChampionProgress progress) {
        List<String> notices = new ArrayList<>();
        for (Map<Feat, Integer> game : finished) {
            notices.addAll(progress.record(game));
        }
        finished.clear();
        return notices;
    }

    private final class Round {
        private final Player player;
        private final Map<Feat, Integer> earned = new EnumMap<>(Feat.class);
        private boolean ended;

        Round(Player player) {
            this.player = player;
        }

        private boolean mine(PlayerView view) {
            return view != null && view.getId() == player.getId();
        }

        private void add(Feat feat, int amount) {
            // Opening hands, mulligans and pregame effects aren't battle actions.
            if (!ended && amount > 0 && player.getGame().getAge() == GameStage.Play) {
                earned.merge(feat, amount, Integer::sum);
            }
        }

        @Subscribe
        public void cast(GameEventSpellAbilityCast event) {
            if (!event.sa().isSpell() || !mine(event.si().getActivatingPlayer())) {
                return;
            }
            for (SpellAbilityStackInstance si : player.getGame().getStack()) {
                if (si.getId() == event.si().getId()) {
                    SpellAbility spell = si.getSpellAbility();
                    if (!spell.isCopied()) {
                        cast(spell.getHostCard());
                    }
                    return;
                }
            }
        }

        private void cast(Card card) {
            if (player.getGame().getPhaseHandler().getPlayerTurn() != player) {
                add(Feat.FLASH, 1);
            }
            if (card.getCastFrom() != null && card.getCastFrom().is(ZoneType.Graveyard)) {
                add(Feat.GRAVE_CAST, 1);
            }
            if (!card.isCreature()) {
                add(Feat.NONCREATURE, 1);
                return;
            }
            var type = card.getType();
            if (type.hasCreatureType("Human")) add(Feat.HUMAN, 1);
            if (type.hasCreatureType("Goblin")) add(Feat.GOBLIN, 1);
            if (type.hasCreatureType("Elf")) add(Feat.ELF, 1);
            if (type.hasCreatureType("Zombie")) add(Feat.ZOMBIE, 1);
            if (type.hasCreatureType("Shapeshifter")) add(Feat.SHAPESHIFTER, 1);
            if (type.hasCreatureType("Elemental")) add(Feat.ELEMENTAL, 1);
            if (card.isWhite()) add(Feat.WHITE, 1);
            if (card.isBlue()) add(Feat.BLUE, 1);
            if (card.isBlack()) add(Feat.BLACK, 1);
            if (card.isRed()) add(Feat.RED, 1);
            if (card.isGreen()) add(Feat.GREEN, 1);
            if (card.getColor().isMulticolor()) add(Feat.MULTICOLOR, 1);
            if (card.hasKeyword(Keyword.FLYING)) add(Feat.FLYER, 1);
            if (card.getNetPower() == 0) add(Feat.ZERO, 1);
            if (card.getNetPower() >= 5) add(Feat.BIG, 1);
            if (card.getCMC() >= 6) add(Feat.EXPENSIVE, 1);
        }

        @Subscribe
        public void attack(GameEventAttackersDeclared event) {
            int attackers = 0;
            int flyers = 0;
            for (CardView attacker : event.attackersMap().values()) {
                if (!mine(attacker.getController())) continue;
                attackers++;
                var state = attacker.getCurrentState();
                if (state.hasKeyword(Keyword.FLYING)) flyers++;
                if (state.hasHaste()) add(Feat.HASTE, 1);
                if (state.hasKeyword(Keyword.MENACE)) add(Feat.MENACE, 1);
                if (state.hasKeyword(Keyword.VIGILANCE)) add(Feat.VIGILANCE, 1);
                if (state.hasKeyword(Keyword.FIRST_STRIKE)) add(Feat.FIRST_STRIKE, 1);
                if (state.getPower() >= 5) add(Feat.LARGE_ATTACK, 1);
            }
            add(Feat.ATTACK, attackers);
            if (attackers >= 3) add(Feat.PACK, 1);
            if (attackers >= 5) add(Feat.ARMY, 1);
            if (flyers >= 3) add(Feat.FLOCK, 1);
        }

        @Subscribe
        public void block(GameEventBlockersDeclared event) {
            for (var blockers : event.blockers().values()) {
                for (var pair : blockers.entries()) {
                    CardView attacker = pair.getKey();
                    CardView blocker = pair.getValue();
                    // PhaseHandler represents an unblocked attacker as a self-pair.
                    if (attacker.getId() == blocker.getId() || !mine(blocker.getController())) continue;
                    add(Feat.BLOCK, 1);
                    if (blocker.getCurrentState().hasKeyword(Keyword.DEFENDER)) add(Feat.DEFENDER, 1);
                    if (attacker.getCurrentState().hasKeyword(Keyword.FLYING)) add(Feat.BLOCK_FLYER, 1);
                    if (blocker.getCurrentState().hasKeyword(Keyword.FLYING)) add(Feat.FLYING_BLOCK, 1);
                }
            }
        }

        @Subscribe
        public void damage(GameEventPlayerDamaged event) {
            CardView card = event.source();
            if (card == null || !mine(card.getController()) || mine(event.target())) return;
            if (!event.combat()) {
                add(Feat.BURN, event.amount());
                return;
            }
            var state = card.getCurrentState();
            add(Feat.HIT, event.amount());
            if (state.hasKeyword(Keyword.FLYING)) add(Feat.FLYING_HIT, event.amount());
            if (state.hasKeyword(Keyword.SKULK)) add(Feat.SKULK, event.amount());
            if (state.hasTrample()) add(Feat.TRAMPLE, event.amount());
            if (state.hasKeyword(Keyword.DOUBLE_STRIKE)) add(Feat.DOUBLE, event.amount());
        }

        @Subscribe
        public void creatureDamage(GameEventCardDamaged event) {
            if (event.source() != null && mine(event.source().getController()) && event.source().getCurrentState().hasDeathtouch()
                    && event.card().getCurrentState().isCreature()) {
                add(Feat.DEATHTOUCH, event.amount());
            }
        }

        @Subscribe
        public void zone(GameEventCardChangeZone event) {
            if (event.to() == null || event.card() == null) return;
            ZoneType from = event.from() == null ? null : event.from().zoneType();
            ZoneType to = event.to().zoneType();
            var state = event.card().getCurrentState();
            if (from == ZoneType.Battlefield && to == ZoneType.Graveyard && mine(event.from().player()) && state.isCreature()) {
                add(Feat.DEATH, 1);
            }
            if (!mine(event.to().player())) return;
            if (to == ZoneType.Hand && from == ZoneType.Library) add(Feat.CARD, 1);
            if (to != ZoneType.Battlefield || from == ZoneType.Battlefield) return;
            if (state.getType().isLand()) {
                add(Feat.LAND, 1);
                if (from == ZoneType.Library) add(Feat.RAMP, 1);
            }
            if (state.isCreature() && event.card().isToken()) add(Feat.TOKEN, 1);
            if (state.isCreature() && from == ZoneType.Graveyard) add(Feat.REVIVE, 1);
        }

        @Subscribe
        public void counters(GameEventCardCounters event) {
            if (mine(event.card().getController()) && event.card().getCurrentState().isCreature() && event.type().is(CounterEnumType.P1P1)) {
                add(Feat.COUNTERS, event.newValue() - event.oldValue());
            }
        }

        @Subscribe
        public void life(GameEventPlayerLivesChanged event) {
            if (mine(event.player())) add(Feat.LIFE, event.newLives() - event.oldLives());
        }

        @Subscribe
        public void scry(GameEventScry event) {
            if (mine(event.player())) add(Feat.SCRY, 1);
        }

        @Subscribe
        public void finish(GameEventGameOutcome event) {
            if (!ended) {
                ended = true;
                // GameStage is already GameOver here. Don't count a token, clone or stolen Champion.
                var result = player.getGame().getOutcome();
                if (result != null && result.isWinner(player.getRegisteredPlayer())) {
                    for (Card card : player.getCreaturesInPlay()) {
                        if (!card.isToken() && card.getOwner() == player && card.getPaperCard() instanceof ChampionCard) {
                            earned.put(Feat.WIN, 1);
                            break;
                        }
                    }
                }
                synchronized (ChampionBattle.this) {
                    finished.add(earned);
                }
            }
        }
    }
}
