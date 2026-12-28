package forge.adventure.champion;

import com.google.common.eventbus.Subscribe;
import forge.game.Game;
import forge.game.GameStage;
import forge.game.card.Card;
import forge.game.card.CardView;
import forge.game.card.CounterEnumType;
import forge.game.event.CardDrawn;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventBlockersDeclared;
import forge.game.event.GameEventCardChangeZone;
import forge.game.event.GameEventCardCounters;
import forge.game.event.GameEventCardDamaged;
import forge.game.event.GameEventCardSacrificed;
import forge.game.event.GameEventGameOutcome;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.event.GameEventPlayerLivesChanged;
import forge.game.event.GameEventPlayerPoisoned;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Only installed on the real Adventure games, never AI simulations. Keep the game thread off the save. */
public final class ChampionBattle {
    private final List<Map<Feat, Integer>> finished = new ArrayList<>();

    // All qualifying creatures must share a single type. A Changeling counts once for each type.
    private static boolean shareType(List<Card> creatures, int minimum) {
        if (creatures.size() < minimum) return false;
        Map<String, Integer> counts = new HashMap<>();
        for (Card card : creatures) {
            for (String type : card.getType().getCreatureTypes()) {
                if (counts.merge(type, 1, Integer::sum) >= minimum) return true;
            }
        }
        return false;
    }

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
        private int spellTurn = -1;
        private int instantsAndSorceries;
        private int landTurn = -1;
        private int lands;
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
            var phase = player.getGame().getPhaseHandler();
            if (phase.getPlayerTurn() != player) {
                add(Feat.FLASH, 1);
            }
            if (card.getCastFrom() != null && card.getCastFrom().is(ZoneType.Graveyard)) {
                add(Feat.GRAVE_CAST, 1);
            }
            if (card.isArtifact()) add(Feat.ARTIFACT, 1);
            if (card.isEnchantment()) add(Feat.ENCHANTMENT, 1);
            if (card.isInstantOrSorcery()) {
                if (spellTurn != phase.getTurn()) {
                    spellTurn = phase.getTurn();
                    instantsAndSorceries = 0;
                }
                add(Feat.SPELL, 1);
                instantsAndSorceries++;
                if (instantsAndSorceries == 2) add(Feat.SPELL_PAIR, 1);
                if (instantsAndSorceries == 3 && phase.getPlayerTurn() == player) add(Feat.SPELL_CHAIN, 1);
            }
            if (!card.isCreature()) {
                add(Feat.NONCREATURE, 1);
                return;
            }
            var type = card.getType();
            if (player.getCreaturesInPlay().anyMatch(card::sharesCreatureTypeWith)) add(Feat.KIN_CAST, 1);
            for (Feat feat : Feat.CREATURE_TYPES) {
                if (type.hasCreatureType(feat.creatureType)) add(feat, 1);
            }
            if (card.isWhite()) add(Feat.WHITE, 1);
            if (card.isBlue()) add(Feat.BLUE, 1);
            if (card.isBlack()) add(Feat.BLACK, 1);
            if (card.isRed()) add(Feat.RED, 1);
            if (card.isGreen()) add(Feat.GREEN, 1);
            if (card.getColor().isMulticolor()) add(Feat.MULTICOLOR, 1);
            if (card.hasKeyword(Keyword.FLYING)) add(Feat.FLYER, 1);
            int power = card.getNetPower();
            if (power == 0) add(Feat.ZERO, 1);
            if (power >= 3) add(Feat.MIGHT, 1);
            if (power >= 5) add(Feat.BIG, 1);
            if (power >= 6) add(Feat.TITANIC, 1);
            if (card.getCMC() == 1) add(Feat.ONE_DROP, 1);
            if (card.getCMC() >= 6) add(Feat.EXPENSIVE, 1);
        }

        @Subscribe
        public void draw(CardDrawn event) {
            if (!mine(event.player())) return;
            if (player.getNumDrawnThisTurn() > 1) add(Feat.EXTRA_DRAW, 1);
            if (shareType(player.getCreaturesInPlay(), 3)) add(Feat.KIN_DRAW, 1);
        }

        @Subscribe
        public void attack(GameEventAttackersDeclared event) {
            Set<Integer> attackers = new HashSet<>();
            int flyers = 0;
            for (CardView attacker : event.attackersMap().values()) {
                if (!mine(attacker.getController())) continue;
                attackers.add(attacker.getId());
                if (attacker.isToken()) add(Feat.TOKEN_ATTACK, 1);
                var state = attacker.getCurrentState();
                if (state.hasKeyword(Keyword.FLYING)) flyers++;
                if (state.hasHaste()) add(Feat.HASTE, 1);
                if (state.hasKeyword(Keyword.MENACE)) add(Feat.MENACE, 1);
                if (state.hasKeyword(Keyword.VIGILANCE)) add(Feat.VIGILANCE, 1);
                if (state.hasKeyword(Keyword.FIRST_STRIKE)) add(Feat.FIRST_STRIKE, 1);
                if (state.getPower() >= 5) add(Feat.LARGE_ATTACK, 1);
            }
            if (attackers.isEmpty()) return;
            var attacking = player.getCreaturesInPlay().filter(c -> attackers.contains(c.getId()));
            for (Card card : attacking) {
                if (card.enteredThisTurn()) add(Feat.NEW_ATTACK, 1);
            }
            if (!earned.containsKey(Feat.KIN_ATTACK) && shareType(attacking, 5)) add(Feat.KIN_ATTACK, 1);
            add(Feat.ATTACK, attackers.size());
            if (attackers.size() == 1) add(Feat.ALONE, 1);
            if (attackers.size() >= 3) add(Feat.PACK, 1);
            if (attackers.size() >= 5) add(Feat.ARMY, 1);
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
                    if (attacker.getCurrentState().getPower() >= 4) add(Feat.LARGE_BLOCK, 1);
                    if (blocker.getCurrentState().getToughness() >= 4) add(Feat.TOUGH_BLOCK, 1);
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
            if (state.isCreature() && state.getPower() <= 2) add(Feat.SMALL_HIT, 1);
            if (state.isCreature() && state.hasHaste()) add(Feat.HASTE_HIT, event.amount());
            if (state.hasKeyword(Keyword.FLYING)) add(Feat.FLYING_HIT, event.amount());
            if (state.hasKeyword(Keyword.LIFELINK)) add(Feat.LIFELINK, event.amount());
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
        public void poison(GameEventPlayerPoisoned event) {
            if (mine(event.source()) && !mine(event.receiver())) add(Feat.POISON, event.amount());
        }

        @Subscribe
        public void sacrifice(GameEventCardSacrificed event) {
            if (mine(event.card().getController()) && event.card().getCurrentState().isCreature()) {
                add(Feat.SACRIFICE, 1);
            }
        }

        @Subscribe
        public void zone(GameEventCardChangeZone event) {
            if (event.to() == null || event.card() == null) return;
            // Pregame placements must not fill the first land entry for a turn.
            if (ended || player.getGame().getAge() != GameStage.Play) return;
            ZoneType from = event.from() == null ? null : event.from().zoneType();
            ZoneType to = event.to().zoneType();
            var state = event.card().getCurrentState();
            if (from == ZoneType.Battlefield && to == ZoneType.Graveyard && mine(event.from().player())) {
                // Use battlefield types and controllers even if a whole group died together.
                var before = player.getGame().getLastStateBattlefield();
                Card dying = before.stream().filter(c -> c.getId() == event.card().getId()).findFirst().orElse(null);
                var type = dying == null ? state.getType() : dying.getType();
                if (type.isCreature()) {
                    add(Feat.DEATH, 1);
                    var others = dying == null ? player.getCreaturesInPlay() : before;
                    if (others.anyMatch(c -> c.getId() != event.card().getId() && c.getController() == player
                            && c.isCreature() && type.sharesCreaturetypeWith(c.getType()))) add(Feat.KIN_DEATH, 1);
                }
            }
            if (!mine(event.to().player())) return;
            if (to == ZoneType.Hand && from == ZoneType.Library) add(Feat.CARD, 1);
            if (to == ZoneType.Hand && from == ZoneType.Battlefield && state.isCreature()
                    && !event.card().isToken()) add(Feat.RECALL, 1);
            if (to != ZoneType.Battlefield || from == ZoneType.Battlefield) return;
            if (state.getType().isLand()) {
                add(Feat.LAND, 1);
                if (!state.isBasicLand()) add(Feat.NONBASIC, 1);
                if (from == ZoneType.Library) add(Feat.RAMP, 1);
                int turn = player.getGame().getPhaseHandler().getTurn();
                if (turn != landTurn) {
                    landTurn = turn;
                    lands = 0;
                }
                if (++lands == 2) add(Feat.SECOND_LAND, 1);
            }
            if (state.isCreature() && from == ZoneType.Exile && !event.card().isToken()) add(Feat.FROM_EXILE, 1);
            if (state.isCreature() && event.card().isToken()) add(Feat.TOKEN, 1);
            if (state.isCreature() && from == ZoneType.Graveyard && mine(event.from().player())
                    && !event.card().isToken()) add(Feat.REVIVE, 1);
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
                    var creatures = player.getCreaturesInPlay();
                    if (earned.containsKey(Feat.REVIVE)) earned.put(Feat.REVIVE_WIN, 1);
                    if (shareType(creatures, 5)) earned.put(Feat.KIN_WIN, 1);
                    for (Card card : creatures) {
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
