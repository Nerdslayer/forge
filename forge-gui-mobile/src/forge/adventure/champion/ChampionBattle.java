package forge.adventure.champion;

import com.google.common.eventbus.Subscribe;
import forge.card.MagicColor;
import forge.game.Game;
import forge.game.GameStage;
import forge.game.card.Card;
import forge.game.card.CardView;
import forge.game.card.CounterEnumType;
import forge.game.event.CardDrawn;
import forge.game.event.DamagePrevented;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventBlockersDeclared;
import forge.game.event.GameEventCardChangeZone;
import forge.game.event.GameEventCardCounters;
import forge.game.event.GameEventCardStatsChanged;
import forge.game.event.GameEventTurnPhase;
import forge.game.event.GameEventCardDamaged;
import forge.game.event.GameEventCardSacrificed;
import forge.game.event.GameEventGameOutcome;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.event.GameEventPlayerLivesChanged;
import forge.game.event.GameEventPlayerPoisoned;
import forge.game.event.GameEventScry;
import forge.game.event.GameEventSpellAbilityCast;
import forge.game.event.GameEventSurveil;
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
    public record Result(boolean won, Map<Feat, Integer> feats) {}
    private final List<Result> finished = new ArrayList<>();

    // All qualifying creatures must share a single type. A Changeling counts once for each type.
    private static int largestGroup(List<Card> creatures) {
        int largest = 0;
        Map<String, Integer> counts = new HashMap<>();
        for (Card card : creatures) {
            for (String type : card.getType().getCreatureTypes()) {
                largest = Math.max(largest, counts.merge(type, 1, Integer::sum));
            }
        }
        return largest;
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
        if (finished.isEmpty()) return List.of();
        List<String> notices = progress.recordMatch(List.copyOf(finished));
        finished.clear();
        return notices;
    }

    private final class Round {
        private final Player player;
        private final Map<Feat, Integer> earned = new EnumMap<>(Feat.class);
        private int spellTurn = -1;
        private int spells;
        private int creatureSpells;
        private int instantsAndSorceries;
        private int spellColors, allSpellColors;
        private int deathTurn = -1, deaths;
        private int damageTurn = -1;
        private final Set<Integer> hitters = new HashSet<>();
        private int landTurn = -1;
        private int lands;
        private boolean ended;

        Round(Player player) {
            this.player = player;
        }

        private boolean mine(PlayerView view) {
            return view != null && view.getId() == player.getId();
        }

        private void peak(Feat feat, int value) {
            if (value > earned.getOrDefault(feat, 0)) earned.put(feat, value);
        }

        private void add(Feat feat, int amount) {
            // Opening hands, mulligans and pregame effects aren't battle actions.
            if (!ended && amount > 0 && player.getGame().getAge() == GameStage.Play) {
                earned.merge(feat, amount, Integer::sum);
            }
        }

        @Subscribe
        public void cast(GameEventSpellAbilityCast event) {
            if (ended || player.getGame().getAge() != GameStage.Play) return;
            if (!mine(event.si().getActivatingPlayer())) return;
            for (SpellAbilityStackInstance si : player.getGame().getStack()) {
                if (si.getId() != event.si().getId()) continue;
                SpellAbility ability = si.getSpellAbility();
                if (ability.isCopied() || ability.getHostCard() == null) return;
                recordTargets(ability);
                if (ability.isSpell()) {
                    recordSpell(ability);
                } else if (!ability.isTrigger() && ability.isActivatedAbility() && !ability.isManaAbility()
                        && ability.getHostCard().isCreature()
                        && ability.getPayCosts() != null && ability.getPayCosts().hasTapCost()) {
                    add(Feat.TAP_ABILITY, 1);
                }
                return;
            }
        }

        private void recordTargets(SpellAbility ability) {
            var choices = ability.getAllTargetChoices();
            if (choices.isEmpty()) return;
            // Count distinct targets across modes. Split also works on noncreature permanents.
            Set<Integer> permanents = new HashSet<>();
            int creatures = 0;
            boolean artifact = false, enchantment = false;
            boolean friendly = false, opposing = false, onStack = false, inCombat = false;
            var combat = player.getGame().getCombat();
            for (var targets : choices) {
                for (var target : targets.getTargetSpells()) {
                    if (target.isSpell()) onStack = true;
                }
                for (Card target : targets.getTargetCards()) {
                    if (!target.isInPlay() || !permanents.add(target.getId())) continue;
                    if (target.isArtifact()) artifact = true;
                    if (target.isEnchantment()) enchantment = true;
                    if (!ability.isSpell() || !target.isCreature()) continue;
                    creatures++;
                    if (combat != null && (combat.isAttacking(target) || combat.isBlocking(target))) inCombat = true;
                    if (target.getController() == player) friendly = true;
                    else if (target.getController().isOpponentOf(player)) opposing = true;
                }
            }
            // One action can advance both goals, even when a single trigger targets several permanents.
            if (artifact) add(Feat.ARTIFACT_TARGET, 1);
            if (artifact || enchantment) add(Feat.RELIC_TARGET, 1);
            if (!ability.isSpell()) return;
            if (inCombat) add(Feat.COMBAT_TARGET, 1);
            if (friendly) add(Feat.HEROIC, 1);
            if (opposing) add(Feat.OPP_TARGET, 1);
            if (onStack) add(Feat.STACK_TARGET, 1);
            if (permanents.size() >= 2) add(Feat.MULTI_PERMANENT, 1);
            if (creatures >= 2) add(Feat.MULTI_TARGET, 1);
        }

        private void recordSpell(SpellAbility spell) {
            Card card = spell.getHostCard();
            var phase = player.getGame().getPhaseHandler();
            if (spellTurn != phase.getTurn()) {
                spellTurn = phase.getTurn();
                spells = creatureSpells = instantsAndSorceries = 0;
            }
            if (++spells == 2) add(Feat.SECOND_SPELL, 1);
            peak(Feat.SPELLS_IN_TURN, spells);
            if (phase.getPlayerTurn() != player) {
                add(Feat.FLASH, 1);
            }
            var origin = card.getCastFrom();
            if (origin != null) {
                if (origin.is(ZoneType.Graveyard) && origin.getPlayer() == player) add(Feat.GRAVE_CAST, 1);
                if (origin.is(ZoneType.Exile)) add(Feat.EXILE_CAST, 1);
            }
            allSpellColors |= card.getColor().getColor();
            peak(Feat.SPELL_COLORS_COUNT, Integer.bitCount(allSpellColors));
            if (card.isHistoric()) add(Feat.HISTORIC, 1);
            if (card.isColorless()) add(Feat.COLORLESS, 1);
            // Count each keyword once per cast, regardless of how the spell was paid for.
            if (card.hasKeyword(Keyword.CONVOKE)) add(Feat.CONVOKE, 1);
            if (card.hasKeyword(Keyword.IMPROVISE)) add(Feat.IMPROVISE, 1);
            if (card.hasKeyword(Keyword.DELVE)) add(Feat.DELVE, 1);
            if (card.hasKeyword(Keyword.STORM)) add(Feat.STORM, 1);
            if (card.hasKeyword(Keyword.CIPHER)) add(Feat.CIPHER, 1);
            int[] symbols = card.getManaCost().getColorShardCounts();
            for (int i = 0; i < Feat.DOUBLE_COSTS.size(); i++) {
                if (symbols[i] >= 2) add(Feat.DOUBLE_COSTS.get(i), 1);
            }
            if (card.isArtifact()) add(Feat.ARTIFACT, 1);
            if (card.isEquipment()) add(Feat.EQUIPMENT, 1);
            if (card.isEquipment() || card.isAura()) add(Feat.GEAR, 1);
            if (card.isAura()) add(Feat.AURA, 1);
            if (card.isEnchantment()) add(Feat.ENCHANTMENT, 1);
            if (card.isInstantOrSorcery()) {
                add(Feat.SPELL, 1);
                if (card.getCMC() >= 3) add(Feat.LARGE_SPELL, 1);
                if (card.getCMC() >= 5) add(Feat.GREAT_SPELL, 1);
                recordSpellColors(card.getColor().getColor());
                instantsAndSorceries++;
                if (instantsAndSorceries == 2) add(Feat.SPELL_PAIR, 1);
                if (instantsAndSorceries == 3 && phase.getPlayerTurn() == player) add(Feat.SPELL_CHAIN, 1);
            }
            if (!card.isCreature()) {
                add(Feat.NONCREATURE, 1);
                return;
            }
            add(Feat.CREATURE, 1);
            if (card.hasETBTrigger(false)) add(Feat.ETB_CREATURE, 1);
            if (phase.getPlayerTurn() != player) add(Feat.FLASH_CREATURE, 1);
            if (card.hasKeyword(Keyword.REACH)) add(Feat.REACH, 1);
            if (card.hasKeyword(Keyword.DEFENDER)) add(Feat.CAST_DEFENDER, 1);
            if (card.hasKeyword(Keyword.DEATHTOUCH)) add(Feat.CAST_DEATHTOUCH, 1);
            if (card.hasKeyword(Keyword.FIRST_STRIKE)) add(Feat.CAST_FIRST_STRIKE, 1);
            if (card.hasKeyword(Keyword.VIGILANCE)) add(Feat.CAST_VIGILANCE, 1);
            peak(Feat.TOUGHNESS, card.getNetToughness());
            var type = card.getType();
            if (++creatureSpells == 2) add(Feat.SECOND_CREATURE, 1);
            if (type.isLegendary()) add(Feat.LEGEND, 1);
            if (card.isArtifact()) add(Feat.ARTIFACT_CREATURE, 1);
            if (card.isEnchantment()) add(Feat.ENCHANTMENT_CREATURE, 1);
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

        private void recordSpellColors(int colors) {
            if (ended || player.getGame().getAge() != GameStage.Play) return;
            for (int i = 0; i < MagicColor.WUBRG.length; i++) {
                if ((colors & MagicColor.WUBRG[i]) != 0) add(Feat.SPELL_COLORS.get(i), 1);
            }
            // Each color must be represented by a different spell. The first gold spell
            // can fill either role, but never earns a two-color battle by itself.
            for (Feat pair : Feat.PAIRS) {
                int now = colors & pair.pairMask;
                int before = spellColors & pair.pairMask;
                if (now != 0 && before != 0 && (now | before) == pair.pairMask) earned.put(pair, 1);
            }
            spellColors |= colors;
        }

        @Subscribe
        public void draw(CardDrawn event) {
            if (!mine(event.player())) return;
            if (player.getNumDrawnThisTurn() == 2) add(Feat.SECOND_DRAW, 1);
            if (player.getNumDrawnThisTurn() > 1) add(Feat.EXTRA_DRAW, 1);
            if (largestGroup(player.getCreaturesInPlay()) >= 3) add(Feat.KIN_DRAW, 1);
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
            int small = 0;
            for (Card card : attacking) {
                if (card.getNetPower() <= 2) small++;
                if (card.getType().isLegendary()) add(Feat.LEGEND_ATTACK, 1);
                if (card.enteredThisTurn()) add(Feat.NEW_ATTACK, 1);
                if (card.isEquipped()) add(Feat.EQUIPPED, 1);
                if (card.getEnchantedBy().anyMatch(aura -> aura.getController() == player)) add(Feat.ENCHANTED, 1);
                if (card.isModified()) add(Feat.MODIFIED, 1);
            }
            peak(Feat.SQUAD, attackers.size());
            if (attackers.size() >= 3) {
                peak(Feat.TYPED_ATTACKERS, largestGroup(attacking));
            }
            if (attackers.size() == 1) add(Feat.ALONE, 1);
            if (small >= 2) add(Feat.SMALL_SQUAD, 1);
            if (attackers.size() >= 3) add(Feat.PACK, 1);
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
                    if (blocker.getCurrentState().getToughness() >= 4) add(Feat.TOUGH_BLOCK, 1);
                    if (blocker.getCurrentState().hasKeyword(Keyword.DEFENDER)) add(Feat.DEFENDER, 1);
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
            // Double strike and extra combats still count a creature once towards this turn's team.
            int turn = player.getGame().getPhaseHandler().getTurn();
            if (turn != damageTurn) {
                damageTurn = turn;
                hitters.clear();
            }
            if (event.amount() > 0 && state.isCreature() && hitters.add(card.getId()) && hitters.size() == 3) {
                add(Feat.TEAM_HIT, 1);
            }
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
            if (event.source() == null || !mine(event.source().getController())
                    || !event.card().getCurrentState().isCreature()) return;
            var source = event.source().getCurrentState();
            if (source.hasDeathtouch()) add(Feat.DEATHTOUCH, event.amount());
            if ((source.isInstant() || source.isSorcery()) && !mine(event.card().getController())) {
                add(Feat.BLAST, event.amount());
            }
        }

        @Subscribe
        public void prevent(DamagePrevented event) {
            if (mine(event.controller())) add(Feat.PREVENT, event.amount());
        }

        @Subscribe
        public void poison(GameEventPlayerPoisoned event) {
            if (mine(event.source()) && !mine(event.receiver())) add(Feat.POISON, event.amount());
        }

        @Subscribe
        public void sacrifice(GameEventCardSacrificed event) {
            if (!mine(event.card().getController())) return;
            var state = event.card().getCurrentState();
            if (state.isCreature()) add(Feat.SACRIFICE, 1);
            if (state.isArtifact()) add(Feat.SCRAP, 1);
        }

        @Subscribe
        public void zone(GameEventCardChangeZone event) {
            if (event.to() == null || event.card() == null) return;
            // Pregame placements must not fill the first land entry for a turn.
            if (ended || player.getGame().getAge() != GameStage.Play) return;
            ZoneType from = event.from() == null ? null : event.from().zoneType();
            ZoneType to = event.to().zoneType();
            var state = event.card().getCurrentState();
            if (to == ZoneType.Battlefield && mine(event.to().player())) board();
            if (to == ZoneType.Graveyard && mine(event.to().player())) {
                if (from != ZoneType.Graveyard && state.getType().isLand() && !event.card().isToken()) {
                    add(Feat.LAND_TO_GRAVE, 1);
                }
                peak(Feat.GRAVE_SIZE, player.getCardsIn(ZoneType.Graveyard).size());
            }
            if (from == ZoneType.Graveyard && to == ZoneType.Exile && event.from().player() != null
                    && !mine(event.from().player())) add(Feat.GRAVE_EXILE, 1);
            if (to == ZoneType.Hand && from == ZoneType.Battlefield && state.isCreature()
                    && !event.card().isToken()) add(Feat.BOUNCE, 1);
            if (from == ZoneType.Battlefield && (to == ZoneType.Graveyard || to == ZoneType.Exile)) {
                // Use battlefield types and controllers even if a whole group died together.
                var before = player.getGame().getLastStateBattlefield();
                Card dying = before.stream().filter(c -> c.getId() == event.card().getId()).findFirst().orElse(null);
                var type = dying == null ? state.getType() : dying.getType();
                if (type.isCreature() && to == ZoneType.Graveyard) {
                    int turn = player.getGame().getPhaseHandler().getTurn();
                    if (deathTurn != turn) {
                        deathTurn = turn;
                        deaths = 0;
                    }
                    peak(Feat.DEATHS_IN_TURN, ++deaths);
                }
                boolean own = mine(event.from().player());
                if (type.isCreature() && !own && event.from().player() != null) {
                    add(to == ZoneType.Exile ? Feat.FOE_EXILE : Feat.FOE_DEATH, 1);
                }
                if (type.isCreature() && own && to == ZoneType.Graveyard) {
                    add(Feat.DEATH, 1);
                    var others = dying == null ? player.getCreaturesInPlay() : before;
                    if (others.anyMatch(c -> c.getId() != event.card().getId() && c.getController() == player
                            && c.isCreature() && type.sharesCreaturetypeWith(c.getType()))) add(Feat.KIN_DEATH, 1);
                }
            }
            // Count the actual path. Casting a spell and subsequently resolving it uses the stack.
            if (to == ZoneType.Graveyard && (from == ZoneType.Hand || from == ZoneType.Library)
                    && event.from().player() != null && event.from().player().equals(event.to().player())) {
                boolean own = mine(event.to().player());
                if (from == ZoneType.Library) add(own ? Feat.SELF_MILL : Feat.MILL, 1);
                if (from == ZoneType.Hand) add(own ? Feat.HAND_LOSS : Feat.FOE_HAND_LOSS, 1);
            }
            if (!mine(event.to().player())) return;
            if (to == ZoneType.Hand && from == ZoneType.Graveyard && mine(event.from().player())
                    && state.isCreature() && !event.card().isToken()) add(Feat.RECOVER, 1);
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
            if (event.card().isToken()) {
                if (state.isCreature()) add(Feat.TOKEN, 1);
                if (state.isArtifact()) add(Feat.ARTIFACT_TOKEN, 1);
            }
            if (state.isCreature() && from == ZoneType.Graveyard && !event.card().isToken()) {
                add(Feat.REANIMATE, 1);
                if (mine(event.from().player())) add(Feat.REVIVE, 1);
            }
        }

        @Subscribe
        public void counters(GameEventCardCounters event) {
            if (!event.card().getCurrentState().isCreature()) return;
            if (mine(event.card().getController()) && event.type().is(CounterEnumType.P1P1)) {
                add(Feat.COUNTERS, event.newValue() - event.oldValue());
            } else if (!mine(event.card().getController()) && event.type().is(CounterEnumType.M1M1)) {
                add(Feat.CORRODE, event.newValue() - event.oldValue());
            }
        }

        @Subscribe
        public void life(GameEventPlayerLivesChanged event) {
            if (!mine(event.player())) return;
            if (event.newLives() <= event.oldLives()) {
                if (player.getGame().getPhaseHandler().getPlayerTurn() == player) {
                    add(Feat.OWN_LIFE_LOSS, event.oldLives() - event.newLives());
                }
                return;
            }
            if (!ended && player.getGame().getAge() == GameStage.Play) {
                peak(Feat.LIFE_ABOVE_START, event.newLives() - player.getStartingLife());
            }
            add(Feat.LIFE, event.newLives() - event.oldLives());
            add(Feat.HEAL, 1);
        }

        @Subscribe
        public void surveil(GameEventSurveil event) {
            if (mine(event.player())) add(Feat.SURVEIL, 1);
        }

        @Subscribe
        public void scry(GameEventScry event) {
            if (mine(event.player())) add(Feat.SCRY, 1);
        }

        // Entering a zone is not the only way to gain a type, change control or change devotion.
        @Subscribe
        public void changed(GameEventCardStatsChanged event) {
            if (ended || player.getGame().getAge() != GameStage.Play) return;
            if (event.cards() == null) return;
            for (CardView card : event.cards()) {
                if (card != null && card.getZone() == ZoneType.Battlefield && mine(card.getController())) {
                    board();
                    return;
                }
            }
        }

        @Subscribe
        public void phase(GameEventTurnPhase event) {
            if (!ended && player.getGame().getAge() == GameStage.Play) position();
        }

        private void position() {
            peak(Feat.LIFE_ABOVE_START, player.getLife() - player.getStartingLife());
            peak(Feat.GRAVE_SIZE, player.getCardsIn(ZoneType.Graveyard).size());
            board();
        }

        private void board() {
            int artifacts = 0, enchantments = 0, lands = 0;
            int[] devotion = new int[Feat.DEVOTIONS.size()];
            for (Card permanent : player.getCardsIn(ZoneType.Battlefield)) {
                if (permanent.isArtifact()) artifacts++;
                if (permanent.isEnchantment()) enchantments++;
                if (permanent.isLand()) lands++;
                // Hybrid mana contributes to each color, with the player's adjustment added once.
                int[] symbols = permanent.getManaCost().getColorShardCounts();
                for (int i = 0; i < devotion.length; i++) devotion[i] += symbols[i];
            }
            peak(Feat.ARTIFACTS, artifacts);
            peak(Feat.ENCHANTMENTS, enchantments);
            peak(Feat.LANDS, lands);
            for (int i = 0; i < devotion.length; i++) {
                peak(Feat.DEVOTIONS.get(i), devotion[i] + player.getDevotionMod());
            }
            var creatures = player.getCreaturesInPlay();
            if (creatures.size() >= 3 && earned.getOrDefault(Feat.KIN_BOARD, 0) < 6) {
                peak(Feat.KIN_BOARD, largestGroup(creatures));
            }
        }

        @Subscribe
        public void finish(GameEventGameOutcome event) {
            if (ended) return;
            ended = true;
            var outcome = player.getGame().getOutcome();
            boolean won = outcome != null && outcome.isWinner(player.getRegisteredPlayer());
            if (won) position();
            synchronized (ChampionBattle.this) {
                finished.add(new Result(won, Map.copyOf(earned)));
            }
        }
    }
}
