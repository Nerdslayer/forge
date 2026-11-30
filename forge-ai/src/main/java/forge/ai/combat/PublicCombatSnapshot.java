package forge.ai.combat;

import java.util.Collections;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

import forge.ai.effect.ScheduledTriggerParser;
import forge.ai.effect.CombatTriggerDescription;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.phase.PhaseType;
import forge.game.zone.ZoneType;

/** Public, frozen mechanics for one attack declaration; subsequent block search is game-free.
 * Unsupported reasons veto the model; ignored effects describe explicit approximations. */
public record PublicCombatSnapshot(int observingPlayerId, int attackingPlayerId, int defendingPlayerId,
        Map<Integer, Creature> creatures, Map<Integer, LifeState> players,
        Map<Integer, Integer> attackersToDefenders, Map<Integer, Set<Integer>> legalBlockers,
        List<String> unavailableReasons, List<String> unsupportedReasons, boolean legacyDamageOrder,
        Map<Integer, CombatPlayerResources> resources, List<CombatTriggerDescription> triggers,
        Set<Integer> observedAttackers, Set<Integer> observedBlockers, List<CombatDamagePreventionRule> preventionRules,
        PreparedCombatStaticWorlds staticWorlds, List<String> ignoredEffects,
        Map<Integer, Planeswalker> planeswalkers, boolean singletonPermutationSafe, PreparedCombatProtection protection,
        PreparedCombatDepartures departures, Set<Integer> temporaryCrew, PreparedCombatExalted exalted) {
    public PublicCombatSnapshot {
        creatures = Map.copyOf(creatures);
        players = Map.copyOf(players);
        attackersToDefenders = Map.copyOf(attackersToDefenders);
        final Map<Integer, Set<Integer>> blocks = new LinkedHashMap<>();
        legalBlockers.forEach((id, group) -> blocks.put(id, Set.copyOf(group)));
        legalBlockers = Map.copyOf(blocks);
        unavailableReasons = List.copyOf(unavailableReasons);
        unsupportedReasons = List.copyOf(unsupportedReasons);
        ignoredEffects = List.copyOf(ignoredEffects);
        resources = Map.copyOf(resources);
        planeswalkers = Map.copyOf(planeswalkers);
        triggers = List.copyOf(triggers);
        observedAttackers = Set.copyOf(observedAttackers);
        observedBlockers = Set.copyOf(observedBlockers);
        preventionRules = List.copyOf(preventionRules);
        temporaryCrew = Set.copyOf(temporaryCrew);
        exalted = exalted.forDeclaration(attackingPlayerId, attackersToDefenders.keySet());
        if (staticWorlds == null) { throw new IllegalArgumentException("Explicit static coverage required"); }
        if (protection == null) { throw new IllegalArgumentException("Explicit protection coverage required"); }
        if (departures == null) { throw new IllegalArgumentException("Explicit departure coverage required"); }
    }

    public PublicCombatSnapshot(final int observer, final int attacker, final int defender,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attacks, final Map<Integer, Set<Integer>> blocks,
            final List<String> unavailable, final List<String> unsupported, final boolean legacy,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttacks, final Set<Integer> observedBlocks,
            final List<CombatDamagePreventionRule> prevention, final PreparedCombatStaticWorlds worlds,
            final List<String> ignored, final Map<Integer, Planeswalker> walkers, final boolean permutationSafe,
            final PreparedCombatProtection protection, final PreparedCombatDepartures departures) {
        this(observer, attacker, defender, creatures, players, attacks, blocks, unavailable, unsupported, legacy,
                resources, triggers, observedAttacks, observedBlocks, prevention, worlds, ignored, walkers,
                permutationSafe, protection, departures, Set.of(), PreparedCombatExalted.empty());
    }

    /** Existing synthetic fixtures have no established scheduled departures. */
    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttackers, final Set<Integer> observedBlockers,
            final List<CombatDamagePreventionRule> preventionRules, final PreparedCombatStaticWorlds staticWorlds,
            final List<String> ignoredEffects, final Map<Integer, Planeswalker> planeswalkers,
            final boolean singletonPermutationSafe, final PreparedCombatProtection protection) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders,
                legalBlockers, unavailableReasons, unsupportedReasons, legacyDamageOrder, resources, triggers,
                observedAttackers, observedBlockers, preventionRules, staticWorlds, ignoredEffects, planeswalkers,
                singletonPermutationSafe, protection, PreparedCombatDepartures.empty());
    }

    /** Compatibility for explicitly understood snapshots with no Protection. */
    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttackers, final Set<Integer> observedBlockers,
            final List<CombatDamagePreventionRule> preventionRules, final PreparedCombatStaticWorlds staticWorlds,
            final List<String> ignoredEffects, final Map<Integer, Planeswalker> planeswalkers, final boolean singletonPermutationSafe) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders,
                legalBlockers, unavailableReasons, unsupportedReasons, legacyDamageOrder, resources, triggers,
                observedAttackers, observedBlockers, preventionRules, staticWorlds, ignoredEffects, planeswalkers,
                singletonPermutationSafe, PreparedCombatProtection.empty());
    }

    /** Without explicit capture metadata, unknown effects conservatively forbid reuse. */
    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttackers, final Set<Integer> observedBlockers,
            final List<CombatDamagePreventionRule> preventionRules, final PreparedCombatStaticWorlds staticWorlds,
            final List<String> ignoredEffects, final Map<Integer, Planeswalker> planeswalkers) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders,
                legalBlockers, unavailableReasons, unsupportedReasons, legacyDamageOrder, resources, triggers,
                observedAttackers, observedBlockers, preventionRules, staticWorlds, ignoredEffects, planeswalkers, ignoredEffects.isEmpty());
    }

    /** Player-only compatibility, including existing synthetic tests. */
    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttackers, final Set<Integer> observedBlockers,
            final List<CombatDamagePreventionRule> preventionRules, final PreparedCombatStaticWorlds staticWorlds,
            final List<String> ignoredEffects) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders,
                legalBlockers, unavailableReasons, unsupportedReasons, legacyDamageOrder, resources, triggers,
                observedAttackers, observedBlockers, preventionRules, staticWorlds, ignoredEffects, Map.of());
    }

    public record Planeswalker(int id, int controllerId, String name, int loyalty, int ultimateThreshold, int urgencyValue,
            int manaValue, PlaneswalkerUltimateThreatEvaluator.Threat ultimateThreat) {
        public Planeswalker {
            if (id < 0 || controllerId < 0 || name == null || loyalty < 0 || urgencyValue < 0 || manaValue < 0 || ultimateThreat == null) {
                throw new IllegalArgumentException("Public nonnegative planeswalker state required");
            }
        }
        public Planeswalker(final int id, final int controllerId, final String name, final int loyalty,
                final int ultimateThreshold, final int urgencyValue) {
            this(id, controllerId, name, loyalty, ultimateThreshold, urgencyValue, 0,
                    new PlaneswalkerUltimateThreatEvaluator.Threat(ultimateThreshold, ultimateThreshold > 0 && loyalty >= ultimateThreshold, List.of()));
        }
        public Planeswalker withLoyalty(final int remaining) {
            return new Planeswalker(id, controllerId, name, remaining, ultimateThreshold, urgencyValue, manaValue,
                    new PlaneswalkerUltimateThreatEvaluator.Threat(ultimateThreshold, ultimateThreat.potential()
                            && (ultimateThreshold < 0 || remaining >= ultimateThreshold), ultimateThreat.reasons()));
        }
    }

    /** Compatibility for explicitly understood synthetic snapshots. */
    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttackers, final Set<Integer> observedBlockers,
            final List<CombatDamagePreventionRule> preventionRules, final PreparedCombatStaticWorlds staticWorlds) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders, legalBlockers,
                unavailableReasons, unsupportedReasons, legacyDamageOrder, resources, triggers, observedAttackers, observedBlockers,
                preventionRules, staticWorlds, List.of());
    }

    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttackers, final Set<Integer> observedBlockers, final List<CombatDamagePreventionRule> preventionRules) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders, legalBlockers,
                unavailableReasons, unsupportedReasons, legacyDamageOrder, resources, triggers, observedAttackers, observedBlockers,
                preventionRules, PreparedCombatStaticWorlds.empty());
    }

    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder,
            final Map<Integer, CombatPlayerResources> resources, final List<CombatTriggerDescription> triggers,
            final Set<Integer> observedAttackers, final Set<Integer> observedBlockers) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders, legalBlockers,
                unavailableReasons, unsupportedReasons, legacyDamageOrder, resources, triggers, observedAttackers, observedBlockers, List.of());
    }

    public PublicCombatSnapshot(final int observingPlayerId, final int attackingPlayerId, final int defendingPlayerId,
            final Map<Integer, Creature> creatures, final Map<Integer, LifeState> players,
            final Map<Integer, Integer> attackersToDefenders, final Map<Integer, Set<Integer>> legalBlockers,
            final List<String> unavailableReasons, final List<String> unsupportedReasons, final boolean legacyDamageOrder) {
        this(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players, attackersToDefenders,
                legalBlockers, unavailableReasons, unsupportedReasons, legacyDamageOrder, Map.of(), List.of(), Set.of(), Set.of());
    }

    public record Creature(int id, int controllerId, int combatDamage, int toughness,
            int markedDamage, boolean markedDeathtouch, boolean firstStrike, boolean doubleStrike,
            boolean deathtouch, boolean indestructible, boolean trample, boolean lifelink,
            boolean vigilance, boolean tapped, int minimumBlockers, int maximumBlockers, int stunCounters, int shieldCounters) {
        public Creature {
            if (minimumBlockers < 0 || maximumBlockers < 0) { throw new IllegalArgumentException("Nonnegative blocker bounds required"); }
            if (stunCounters < 0) { throw new IllegalArgumentException("Nonnegative stun count required"); }
            if (shieldCounters < 0) { throw new IllegalArgumentException("Nonnegative shield count required"); }
        }

        public Creature(final int id, final int controllerId, final int combatDamage, final int toughness,
                final int markedDamage, final boolean markedDeathtouch, final boolean firstStrike, final boolean doubleStrike,
                final boolean deathtouch, final boolean indestructible, final boolean trample, final boolean lifelink,
                final boolean vigilance, final boolean tapped, final int minimumBlockers, final int maximumBlockers, final int stunCounters) {
            this(id, controllerId, combatDamage, toughness, markedDamage, markedDeathtouch, firstStrike, doubleStrike,
                    deathtouch, indestructible, trample, lifelink, vigilance, tapped, minimumBlockers, maximumBlockers, stunCounters, 0);
        }

        public Creature(final int id, final int controllerId, final int combatDamage, final int toughness,
                final int markedDamage, final boolean markedDeathtouch, final boolean firstStrike, final boolean doubleStrike,
                final boolean deathtouch, final boolean indestructible, final boolean trample, final boolean lifelink,
                final boolean vigilance, final boolean tapped, final int minimumBlockers, final int maximumBlockers) {
            this(id, controllerId, combatDamage, toughness, markedDamage, markedDeathtouch, firstStrike, doubleStrike,
                    deathtouch, indestructible, trample, lifelink, vigilance, tapped, minimumBlockers, maximumBlockers, 0);
        }

        public Creature(final int id, final int controllerId, final int combatDamage, final int toughness,
                final int markedDamage, final boolean markedDeathtouch, final boolean firstStrike, final boolean doubleStrike,
                final boolean deathtouch, final boolean indestructible, final boolean trample, final boolean lifelink,
                final boolean vigilance, final boolean tapped) {
            this(id, controllerId, combatDamage, toughness, markedDamage, markedDeathtouch, firstStrike, doubleStrike,
                    deathtouch, indestructible, trample, lifelink, vigilance, tapped, 1, Integer.MAX_VALUE);
        }

        /** These bounds constrain declaration, not the surviving group after first strike. */
        public boolean permitsBlockerCount(final int count) {
            return count == 0 || count >= minimumBlockers && count <= maximumBlockers;
        }

        public Creature withShieldCounters(final int count) {
            return new Creature(id, controllerId, combatDamage, toughness, markedDamage, markedDeathtouch,
                    firstStrike, doubleStrike, deathtouch, indestructible, trample, lifelink, vigilance, tapped,
                    minimumBlockers, maximumBlockers, stunCounters, count);
        }

        public Creature withPowerToughness(final int damage, final int newToughness) {
            return new Creature(id, controllerId, damage, newToughness, markedDamage, markedDeathtouch,
                    firstStrike, doubleStrike, deathtouch, indestructible, trample, lifelink, vigilance, tapped,
                    minimumBlockers, maximumBlockers, stunCounters, shieldCounters);
        }
    }

    public Creature creatureAfterLosses(final int id, final Set<Integer> losses) {
        final Creature original = creatures.get(id);
        final var changed = staticWorlds.afterLosses(losses).get(id);
        return changed == null ? original : original.withPowerToughness(changed.combatDamage(), changed.toughness());
    }

    Creature combatCreature(final int id, final Set<Integer> losses) {
        final Creature original = creatures.get(id);
        final var changed = staticWorlds.afterLosses(losses).get(id);
        final Creature enduring = changed == null ? original : original.withPowerToughness(changed.combatDamage(), changed.toughness());
        return exalted.apply(enduring, changed);
    }

    Creature combatCreature(final int id) {
        return exalted.apply(creatures.get(id), null);
    }

    PublicCombatSnapshot withCrew(final Set<Integer> vehicles) {
        return new PublicCombatSnapshot(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players,
                attackersToDefenders, legalBlockers, unavailableReasons, unsupportedReasons, legacyDamageOrder,
                resources, triggers, observedAttackers, observedBlockers, preventionRules, staticWorlds, ignoredEffects,
                planeswalkers, false, protection, departures, vehicles, exalted);
    }

    PublicCombatSnapshot withModeledCrew(final Player observer, final Set<Integer> vehicles) {
        final List<String> ignored = new ArrayList<>(ignoredEffects);
        for (final Card card : observer.getGame().getCardsIn(ZoneType.Battlefield)) {
            if (!vehicles.contains(card.getId())) { continue; }
            ignored.remove("Unprojected public keyword: Crew on " + card.getId());
            if (card.getSpellAbilities().stream().noneMatch(sa -> sa.isActivatedAbility() && !sa.isManaAbility() && !sa.isCrew())) {
                ignored.remove("Unprojected public activation: " + card.getId());
            }
        }
        return new PublicCombatSnapshot(observingPlayerId, attackingPlayerId, defendingPlayerId, creatures, players,
                attackersToDefenders, legalBlockers, unavailableReasons, unsupportedReasons, legacyDamageOrder,
                resources, triggers, observedAttackers, observedBlockers, preventionRules, staticWorlds, ignored,
                planeswalkers, false, protection, departures, temporaryCrew, exalted);
    }

    public record LifeState(int life, boolean canLoseLife, boolean canGainLife,
            boolean cannotLoseAtZero, boolean cannotWin) { }

    private static final Set<Keyword> SUPPORTED_KEYWORDS = Set.of(
            Keyword.FLYING, Keyword.REACH, Keyword.FIRST_STRIKE, Keyword.DOUBLE_STRIKE,
            Keyword.DEATHTOUCH, Keyword.INDESTRUCTIBLE, Keyword.TRAMPLE, Keyword.LIFELINK,
            Keyword.VIGILANCE, Keyword.HASTE, Keyword.DEFENDER, Keyword.HEXPROOF, Keyword.SHROUD, Keyword.MENACE);

    /** Capture reads only public zones/current characteristics, never a controller's predictions. */
    public static PublicCombatSnapshot capture(final Player observer, final Combat declaration) {
        return capture(observer, declaration, false);
    }

    /** Revalidation only: does not admit new search decisions after combat damage has started. */
    static PublicCombatSnapshot captureForExecution(final Player observer, final Combat declaration) {
        return capture(observer, declaration, true);
    }

    /** Cancellation never publishes a partial mechanical/static snapshot. */
    public static Optional<PublicCombatSnapshot> capture(final Player observer, final Combat declaration,
            final BooleanSupplier checkpoint) {
        return Optional.ofNullable(capture(observer, declaration, false, checkpoint));
    }

    static Optional<PublicCombatSnapshot> captureForExecution(final Player observer, final Combat declaration,
            final BooleanSupplier checkpoint) {
        return Optional.ofNullable(capture(observer, declaration, true, checkpoint));
    }

    private static PublicCombatSnapshot capture(final Player observer, final Combat declaration, final boolean execution) {
        return capture(observer, declaration, execution, () -> true);
    }

    private static PublicCombatSnapshot capture(final Player observer, final Combat declaration, final boolean execution,
            final BooleanSupplier checkpoint) {
        return captureViews(observer, declaration, execution, checkpoint, Map.of());
    }

    /** Analysis-only public overlays; no copies are installed in the game. */
    static PublicCombatSnapshot captureViews(final Player observer, final Combat declaration, final boolean execution,
            final BooleanSupplier checkpoint, final Map<Integer, Card> overrides) {
        if (checkpoint == null) { throw new IllegalArgumentException("An explicit capture checkpoint is required"); }
        if (observer == null || declaration == null || observer.getGame() != declaration.getAttackingPlayer().getGame()) {
            throw new IllegalArgumentException("An observer and declaration in the same game are required");
        }
        if (!checkpoint.getAsBoolean()) { return null; }
        final List<String> reasons = new ArrayList<>();
        final List<String> ignored = new ArrayList<>();
        final List<String> unavailable = new ArrayList<>();
        final List<Card> battlefield = observer.getGame().getCardsIn(ZoneType.Battlefield).stream()
                .map(card -> overrides.getOrDefault(card.getId(), card)).collect(Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList));
        final List<Card> sources = observer.getGame().getCardsIn(ZoneType.STATIC_ABILITIES_SOURCE_ZONES).stream()
                .map(card -> overrides.getOrDefault(card.getId(), card)).collect(Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList));
        final boolean newDeclaration = !execution && declaration != observer.getGame().getCombat();
        final var preparedProtection = CombatProtectionPreparation.prepare(observer, checkpoint, battlefield, overrides.keySet());
        if (preparedProtection.isEmpty()) { return null; }
        final var protection = preparedProtection.orElseThrow();
        reasons.addAll(protection.unsupportedReasons());
        boolean permutationSafe = true;
        final Map<Integer, Creature> creatures = new LinkedHashMap<>();
        final Map<Integer, Planeswalker> walkers = new LinkedHashMap<>();
        final Map<Integer, LifeState> players = new LinkedHashMap<>();
        final Map<Integer, Integer> attacks = new LinkedHashMap<>();
        final Map<Integer, Set<Integer>> blocks = new LinkedHashMap<>();
        final Player attacking = declaration.getAttackingPlayer();
        Player defending = null;
        for (final Player player : observer.getGame().getPlayers()) {
            if (!checkpoint.getAsBoolean()) { return null; }
            players.put(player.getId(), new LifeState(player.getLife(), player.canLoseLife(), player.canGainLife(),
                    player.cantLoseForZeroOrLessLife(), player.cantWin()));
            if (player != attacking) { defending = player; }
        }
        if (players.size() != 2 || defending == null || !attacking.isOpponentOf(defending)) {
            reasons.add("Only opposing two-player combat is supported");
        }
        if (!observer.getGame().getStack().isEmpty()) { reasons.add("Unresolved stack effects"); }
        if (!execution && observer.getGame().getPhaseHandler().getPhase().isAfter(PhaseType.COMBAT_DECLARE_BLOCKERS)) {
            reasons.add("Projection must begin before combat damage");
        }
        for (final Player player : observer.getGame().getPlayers()) {
            if (player.getPreventNextDamageTotalShields() > 0 || player.cantWin()) {
                reasons.add("Unprojected player prevention or win restriction: " + player.getId());
            }
        }
        for (final Card card : sources) {
            if (!checkpoint.getAsBoolean()) { return null; }
            if (card.isPhasedOut()) { continue; }
            final int ignoredBefore = ignored.size();
            auditPublicEffects(card, reasons, ignored);
            if (ignored.size() != ignoredBefore && !inertWalkerBookkeeping(card)) { permutationSafe = false; }
            if (card.isInPlay() && card.isPlaneswalker() && !card.isCreature()) {
                final boolean enabled = forge.ai.AiProfileUtil.getBoolProperty(observer,
                        forge.ai.AiProps.ENABLE_COMBAT_ATTACK_DESTINATION_PLANNING);
                final var threat = PlaneswalkerUltimateThreatEvaluator.describe(card);
                walkers.put(card.getId(), new Planeswalker(card.getId(), card.getController().getId(), card.getName(),
                        card.getCounters(CounterEnumType.LOYALTY), threat.threshold(),
                        enabled ? Math.max(0, forge.ai.AiProfileUtil.getIntProperty(observer,
                                forge.ai.AiProps.COMBAT_PLANESWALKER_ULTIMATE_PREVENTION_VALUE)) : 0, Math.max(0, card.getCMC()), threat));
            }
            if (card.isInPlay() && card.isCreature()) {
                final Player recipient = observer.getGame().getPlayers().stream()
                        .filter(player -> player.isOpponentOf(card.getController())).findFirst().orElse(null);
                final var bounds = card.isFaceDown() ? org.apache.commons.lang3.tuple.Pair.of(1, Integer.MAX_VALUE)
                        : forge.game.staticability.StaticAbilityCantAttackBlock.getMinMaxBlocker(card, recipient);
                creatures.put(card.getId(), new Creature(card.getId(), card.getController().getId(),
                        Math.max(0, card.getNetCombatDamage()), card.getNetToughness(), card.getDamage(),
                        card.hasBeenDealtDeathtouchDamage(), card.hasFirstStrike(), card.hasDoubleStrike(),
                        card.hasKeyword(Keyword.DEATHTOUCH), card.hasKeyword(Keyword.INDESTRUCTIBLE),
                        card.hasKeyword(Keyword.TRAMPLE), card.hasKeyword(Keyword.LIFELINK),
                        card.attackVigilance(), card.isTapped(), Math.max(0, bounds.getLeft()), Math.max(0, bounds.getRight()),
                        card.getCounters(CounterEnumType.STUN), card.getCounters(CounterEnumType.SHIELD)));
                if (card.getNetToughness() <= 0 || !card.hasKeyword(Keyword.INDESTRUCTIBLE)
                        && (card.getDamage() >= card.getNetToughness() || card.hasBeenDealtDeathtouchDamage())) {
                    reasons.add("Pending state-based creature loss: " + card.getId());
                }
            }
        }
        // An already declared live attack may have tapped attackers. Proposed detached attacks
        // must pass engine declaration validation before their legality is frozen.
        if (declaration != observer.getGame().getPhaseHandler().getCombat()) {
            // Combat caches constraints at construction. Refresh on a detached declaration so
            // adding creatures since construction cannot make an illegal proposal look legal.
            final Combat currentDeclaration = new Combat(attacking);
            for (final Card card : declaration.getAttackers()) {
                if (!checkpoint.getAsBoolean()) { return null; }
                currentDeclaration.addAttackerForValidation(card, declaration.getDefenderByAttacker(card));
            }
            if (!CombatUtil.validateAttackers(currentDeclaration)) { unavailable.add("Invalid attack declaration"); }
        }
        for (final Card attacker : declaration.getAttackers()) {
            if (!checkpoint.getAsBoolean()) { return null; }
            final var destination = declaration.getDefenderByAttacker(attacker);
            final boolean walker = destination instanceof Card target && walkers.containsKey(target.getId())
                    && defending != null && target.getController() == defending;
            if (defending == null || destination != defending && !walker
                    || attacker.getController() != attacking || !creatures.containsKey(attacker.getId())) {
                reasons.add("Only ordinary creature attacks against the opposing player/planeswalkers are supported");
                continue;
            }
            attacks.put(attacker.getId(), walker
                    ? new CombatAttackDestination(CombatAttackDestination.Kind.PLANESWALKER, ((Card) destination).getId()).key()
                    : defending.getId());
            if (walker) {
                final Card target = (Card) destination;
                // TODO: Shield/protection and destination-specific damage replacements, walker
                // LKI/death triggers, and special trample-over-planeswalker keywords.
                if (target.getCounters(CounterEnumType.LOYALTY) <= 0 || target.getCounters(CounterEnumType.SHIELD) > 0
                        || PlaneswalkerUltimateThreatEvaluator.hasCombatReplacement(target)) {
                    reasons.add("Planeswalker damage/replacement mechanics need projection: " + target.getId());
                }
            }
            if (!execution && declaration.isBlocked(attacker) && declaration.getBlockers(attacker).isEmpty()) {
                reasons.add("Previously blocked attacker with no remaining blocker: " + attacker.getId());
            }
            if (CombatUtil.getAttackCost(observer.getGame(), attacker, destination) != null) {
                reasons.add("Unprojected attack payment: " + attacker.getId());
            }
            final Set<Integer> eligible = new LinkedHashSet<>();
            for (final Card blocker : battlefield) {
                if (!blocker.isCreature() || blocker.getController() != defending) { continue; }
                if (!checkpoint.getAsBoolean()) { return null; }
                // Pair eligibility and group-size legality are different. In particular, a
                // creature may be a legal member of a menace gang but not a legal solo block.
                if (CombatUtil.canBlock(attacker, blocker)) {
                    if (CombatUtil.getBlockCost(observer.getGame(), blocker, attacker) != null) {
                        reasons.add("Unprojected block payment: " + blocker.getId());
                    } else { eligible.add(blocker.getId()); }
                }
                if (!blocker.getMustBlockCards().isEmpty()) { reasons.add("Unprojected required block: " + blocker.getId()); }
            }
            blocks.put(attacker.getId(), eligible);
        }
        // TODO: Capture richer whole-declaration constraints and hybrid/Battle destinations,
        // special group restrictions, static recipient transitions, concrete triggers and prevention/replacements.
        final Map<Integer, CombatPlayerResources> resources = new LinkedHashMap<>();
        for (final Player player : observer.getGame().getPlayers()) {
            resources.put(player.getId(), new CombatPlayerResources(player.getCardsIn(ZoneType.Hand).size(),
                    player.getCardsIn(ZoneType.Library).size()));
        }
        final List<CombatTriggerDescription> triggers = new ArrayList<>();
        final List<PreparedCombatExalted.Source> exaltedSources = new ArrayList<>();
        final Map<Integer, Integer> resolvedExalted = new LinkedHashMap<>();
        final List<CombatDamagePreventionRule> preventionRules = new ArrayList<>();
        for (final Card card : sources) {
            if (!checkpoint.getAsBoolean()) { return null; }
            if (card.isPhasedOut() || card.isFaceDown()) { continue; }
            card.getStaticAbilities().forEach(ability -> CombatDamagePreventionRule.parse(ability).ifPresent(preventionRules::add));
        }
        for (final Card card : battlefield) {
            if (!checkpoint.getAsBoolean()) { return null; }
            if (card.isPhasedOut() || card.isFaceDown()) { continue; }
            for (final var trigger : card.getTriggers()) {
                if (PreparedCombatExalted.isActive(trigger)) {
                    exaltedSources.add(PreparedCombatExalted.source(card, trigger));
                } else {
                    CombatTriggerDescription.parse(trigger).ifPresent(triggers::add);
                }
            }
            final int boost = card.getExaltedBoost();
            if (boost != 0) { resolvedExalted.put(card.getId(), boost); }
        }
        final var exalted = PreparedCombatExalted.capture(exaltedSources, resolvedExalted, battlefield, sources,
                newDeclaration, checkpoint);
        if (exalted == null) { return null; }
        ignored.addAll(exalted.limitations());
        // A fixed declaration on the real combat has already generated its triggers. Additional
        // detached alternatives must not redraw those cards from the now-updated hand/library.
        final Combat live = observer.getGame().getPhaseHandler().getCombat();
        final Set<Integer> observedAttacks = new LinkedHashSet<>();
        final Set<Integer> observedBlocks = new LinkedHashSet<>();
        if (live != null && live.getAttackingPlayer() == attacking) {
            live.getAttackers().forEach(card -> observedAttacks.add(card.getId()));
            live.getAllBlockers().forEach(card -> observedBlocks.add(card.getId()));
        }
        PreparedCombatStaticWorlds staticWorlds = PreparedCombatStaticWorlds.empty();
        final boolean needsStaticWorld = battlefield.stream()
                .filter(card -> !card.isFaceDown() && !card.isPhasedOut())
                .anyMatch(card -> card.getStaticAbilities().stream().anyMatch(ability -> !ability.isSuppressed()
                        && forge.ai.effect.CombatStaticProjectionPreparation.supportsFixedPowerToughness(ability)));
        if (needsStaticWorld) {
            final var prepared = forge.ai.effect.CombatStaticProjectionPreparation.prepare(observer, checkpoint, battlefield);
            if (prepared.isEmpty()) { return null; }
            staticWorlds = prepared.orElseThrow();
            if (!staticWorlds.supported()) {
                // TODO: Project broader interacting layers. Freeze current public characteristics
                // rather than using an incomplete provider-loss table or vetoing the entire combat.
                ignored.addAll(staticWorlds.reasons());
                staticWorlds = PreparedCombatStaticWorlds.empty();
            }
        }
        if (!checkpoint.getAsBoolean()) { return null; }
        final var preparedDepartures = PreparedCombatDepartures.prepare(observer, checkpoint);
        if (preparedDepartures.isEmpty()) { return null; }
        var departures = preparedDepartures.orElseThrow();
        final List<String> departureLimits = new ArrayList<>(departures.futureUnsupportedReasons());
        for (final Card card : observer.getGame().getCardsIn(ZoneType.Battlefield)) {
            if (!departures.expiringIds().contains(card.getId())) { continue; }
            if (!checkpoint.getAsBoolean()) { return null; }
            if (!staticWorlds.providers().contains(card.getId()) && card.getStaticAbilities().stream().anyMatch(ability ->
                    !ability.isSuppressed() && forge.ai.effect.CombatStaticProjectionPreparation.supportsFixedPowerToughness(ability))) {
                departureLimits.add("Scheduled static-source departure lacks prepared recipient worlds: " + card.getId());
            }
        }
        departures = new PreparedCombatDepartures(departures.entries(), departures.unsupportedReasons(), departureLimits);
        reasons.addAll(departures.unsupportedReasons());
        return new PublicCombatSnapshot(observer.getId(), attacking.getId(), defending == null ? -1 : defending.getId(),
                creatures, players, attacks, blocks, unavailable, reasons, observer.getGame().getRules().hasOrderCombatants(),
                resources, triggers, observedAttacks, observedBlocks, preventionRules, staticWorlds, ignored, walkers,
                permutationSafe && protection.creatures().isEmpty(), protection, departures, Set.of(), exalted);
    }

    /** Structured admission, independent of diagnostic wording and lethal certification. */
    private static boolean inertWalkerBookkeeping(final Card card) {
        // TODO: Audit broader opaque effects before allowing their creature-ID permutations.
        return card.isInPlay() && card.isPlaneswalker() && !card.isCreature() && !card.isFaceDown()
                && !card.isCommander() && !card.isGoaded() && card.getPreventNextDamageTotalShields() == 0
                && card.getKeywords().isEmpty() && card.getTriggers().isEmpty()
                && card.getStaticAbilities().isEmpty() && card.getHiddenStaticAbilities().isEmpty()
                && card.getSpellAbilities().stream().noneMatch(ability -> ability.isActivatedAbility())
                && card.getCounters().entrySet().stream().allMatch(entry -> entry.getElement() == CounterEnumType.LOYALTY)
                && !PlaneswalkerUltimateThreatEvaluator.hasCombatReplacement(card);
    }

    private static void auditPublicEffects(final Card card, final List<String> reasons, final List<String> ignored) {
        // TODO: Project the ignored keywords, counter-dependent effects, broader triggers,
        // static transitions and replacements. Their current valuation/fallback allowance
        // remains in CombatValuationEvaluator; this audit never adds a per-ability bonus.
        if (card.isFaceDown()) {
            // Never inspect the underlying face/activation costs to decide whether a hidden
            // combat trick exists. TODO: Admit known public face-down mechanics explicitly.
            if (card.isInPlay()) { reasons.add("Face-down combat mechanics need public-only handling: " + card.getId()); }
            return;
        }
        if (card.isInPlay() && (card.getPreventNextDamageTotalShields() > 0 || card.isCommander() || card.isGoaded())) {
            reasons.add("Unprojected prevention, commander damage or goad: " + card.getId());
        }
        // Printed keywords, counters and activations on departed cards are not combat
        // mechanics. Active off-battlefield triggers/statics are audited separately below.
        if (card.isInPlay()) {
            for (final var keyword : card.getKeywords()) {
                // Preparation owns Protection's structural admission, including lifetime/quality coverage.
                if (keyword.getKeyword() == Keyword.PROTECTION || keyword.getKeyword() == Keyword.EXALTED) { continue; }
                if (!SUPPORTED_KEYWORDS.contains(keyword.getKeyword())) {
                    // These change damage representation, prevention or assignment ownership;
                    // ignoring them would not even preserve the baseline combat calculation.
                    final boolean structural = Set.of(Keyword.INFECT, Keyword.WITHER,
                            Keyword.BANDING, Keyword.ABSORB).contains(keyword.getKeyword());
                    (structural ? reasons : ignored).add("Unprojected public keyword: " + keyword.getKeyword() + " on " + card.getId());
                }
            }
            for (final var entry : card.getCounters().entrySet()) {
                if (entry.getElement() != CounterEnumType.P1P1 && entry.getElement() != CounterEnumType.M1M1
                        && entry.getElement() != CounterEnumType.STUN && entry.getElement() != CounterEnumType.SHIELD) {
                    ignored.add("Unprojected counter mechanic: " + entry.getElement() + " on " + card.getId());
                }
            }
            for (final var ability : card.getSpellAbilities()) {
                if (ability.isActivatedAbility() && !ability.isManaAbility()) {
                    // TODO: Project affordable public combat abilities with coupled state
                    // changes, repeated uses and a shared mana budget. Ignoring is approximate.
                    ignored.add("Unprojected public activation: " + card.getId());
                }
            }
        }
        for (final var trigger : card.getTriggers()) {
            if (!trigger.isSuppressed() && trigger.zonesCheck(card.getZone())
                    && !PreparedCombatExalted.isActive(trigger)
                    && ScheduledTriggerParser.parse(trigger.getMapParams()).isEmpty()
                    && CombatTriggerDescription.parse(trigger).isEmpty()) {
                ignored.add("Unprojected public trigger: " + trigger.getMode() + " on " + card.getId());
            }
        }
        for (final var ability : card.getStaticAbilities()) {
            if (!ability.isSuppressed() && (ability.getActiveZone() == null
                    || ability.getActiveZone().contains(card.getZone().getZoneType())) && (ability.getKeyword() == null
                    || !SUPPORTED_KEYWORDS.contains(ability.getKeyword().getKeyword())) && !fixedSelfBlockerBounds(ability)
                    && !CombatDamagePreventionRule.supported(ability)
                    && !CombatProtectionPreparation.isPersistentSelfGrant(ability)
                    && !ability.isKeyword(Keyword.PROTECTION)
                    && !forge.ai.effect.CombatStaticProjectionPreparation.supportsFixedPowerToughness(ability)) {
                final boolean structural = Set.of("CantPreventDamage", "MinMaxBlocker")
                        .contains(ability.getMapParams().getOrDefault("Mode", ""));
                (structural ? reasons : ignored).add("Unprojected static effect: " + card.getId());
            }
        }
        for (final var ability : card.getHiddenStaticAbilities()) {
            if (!ability.isSuppressed() && (ability.getActiveZone() == null
                    || ability.getActiveZone().contains(card.getZone().getZoneType()))) {
                ignored.add("Unprojected hidden static effect: " + card.getId());
            }
        }
        for (final var effect : card.getReplacementEffects()) {
            if (!effect.isSuppressed() && effect.zonesCheck(card.getZone())
                    && !fixedSelfStunReplacement(card, effect) && !fixedSelfShieldReplacement(card, effect)
                    && !effect.isKeyword(Keyword.PROTECTION)) {
                final boolean damage = "DamageDone".equals(effect.getMapParams().get("Event"));
                (damage ? reasons : ignored).add("Unprojected replacement: " + card.getId());
            }
        }
    }

    private static boolean fixedSelfShieldReplacement(final Card card,
            final forge.game.replacement.ReplacementEffect effect) {
        final var params = effect.getMapParams();
        final var outcome = effect.getOverridingAbility();
        final boolean damage = "DamageDone".equals(params.get("Event"))
                && "Card.Self".equals(params.get("ValidTarget")) && "True".equals(params.get("PreventionEffect"))
                && "True".equals(params.get("AlwaysReplace"))
                && Set.of("Event", "ActiveZones", "ValidTarget", "PreventionEffect", "AlwaysReplace", "Secondary", "Description")
                        .containsAll(params.keySet());
        final boolean destroy = "Destroy".equals(params.get("Event")) && "Card.Self".equals(params.get("ValidCard"))
                && "SpellAbility".equals(params.get("ValidCause")) && "True".equals(params.get("ShieldCounter"))
                && Set.of("Event", "ActiveZones", "ValidCard", "ValidCause", "ShieldCounter", "Secondary", "Description")
                        .containsAll(params.keySet());
        // TODO: Other prevention/replacement effects and shield-dependent statics need their
        // own audited transitions. Shield counters do not rescue an already pending SBA death.
        return (card.isCreature() || card.getType().hasSubtype("Vehicle") && !card.isPlaneswalker())
                && card.getCounters(CounterEnumType.SHIELD) > 0 && !effect.isSuppressed()
                && "Battlefield".equals(params.get("ActiveZones")) && "True".equals(params.get("Secondary"))
                && (damage || destroy) && outcome != null && outcome.getApi() == forge.game.ability.ApiType.RemoveCounter
                && outcome.getSubAbility() == null && !outcome.usesTargeting()
                && "Self".equals(outcome.getParam("Defined")) && "Shield".equals(outcome.getParam("CounterType"))
                && "1".equals(outcome.getParam("CounterNum"))
                && Set.of("DB", "Defined", "CounterType", "CounterNum", "SpellDescription")
                        .containsAll(outcome.getMapParams().keySet());
    }

    private static boolean fixedSelfStunReplacement(final Card card,
            final forge.game.replacement.ReplacementEffect effect) {
        final var params = effect.getMapParams();
        final var outcome = effect.getOverridingAbility();
        // Only the engine's counter-generated self untap replacement is mechanically admitted.
        // TODO: General untap replacements, optional untaps and counter-changing triggers need
        // chronological event projection rather than ignoring all replacement text on this card.
        return (card.isCreature() || card.getType().hasSubtype("Vehicle") && !card.isPlaneswalker())
                && card.getCounters(CounterEnumType.STUN) > 0
                && !effect.isSuppressed() && "Untap".equals(params.get("Event"))
                && "Battlefield".equals(params.get("ActiveZones")) && "Card.Self".equals(params.get("ValidCard"))
                && "True".equals(params.get("Secondary"))
                && Set.of("Event", "ActiveZones", "ValidCard", "Secondary", "Description").containsAll(params.keySet())
                && outcome != null && outcome.getApi() == forge.game.ability.ApiType.RemoveCounter
                && outcome.getSubAbility() == null && !outcome.usesTargeting()
                && "Self".equals(outcome.getParam("Defined")) && "Stun".equals(outcome.getParam("CounterType"))
                && "1".equals(outcome.getParam("CounterNum"))
                && Set.of("DB", "Defined", "CounterType", "CounterNum", "SpellDescription")
                        .containsAll(outcome.getMapParams().keySet());
    }

    private static boolean fixedSelfBlockerBounds(final forge.game.staticability.StaticAbility ability) {
        final var params = ability.getMapParams();
        // TODO: Conditional, all-recipient and expression/"All" blocker bounds need survivor
        // static recalculation. Only unconditional fixed bounds on the source survive unchanged.
        return "MinMaxBlocker".equals(params.get("Mode"))
                && Set.of("Card.Self", "Creature.Self").contains(params.getOrDefault("ValidCard", ""))
                && Set.of("Mode", "ValidCard", "Min", "Max", "Description", "Secondary").containsAll(params.keySet())
                && (params.containsKey("Min") || params.containsKey("Max"))
                && params.getOrDefault("Min", "1").matches("[0-9]{1,4}")
                && params.getOrDefault("Max", "1").matches("[0-9]{1,4}");
    }
}
