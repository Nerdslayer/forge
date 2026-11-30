package forge.ai.effect;

import java.util.Collections;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import forge.game.GameEntity;
import forge.game.ability.AbilityUtils;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardLists;
import forge.game.player.Player;
import forge.game.spellability.AbilitySub;
import forge.game.spellability.SpellAbility;
import forge.game.spellability.TargetRestrictions;
import forge.game.zone.ZoneType;

/** Adapts Forge's parsed abilities and target references into the shared outcome algebra. */
public final class SpellAbilityOutcomePlanner {
    private static final Set<String> MODAL_PARAMS = Set.of(
            "DB", "AB", "SP", "Cost", "Choices", "CharmNum", "MinCharmNum", "CanRepeatModes",
            "ChoiceAmount", "Defined", "Chooser", "Random", "AtRandom", "SpellDescription", "StackDescription", "SubAbility");
    private static final Set<String> SHARED_PLAYERS = Set.of(
            "Targeted", "TargetedPlayer", "ThisTargetedPlayer", "ParentTarget", "TargetedController");
    private static final Set<String> TARGET_PARAMS = Set.of("TargetMin", "TargetMax", "TargetUnique",
            "TargetsWithDefinedController", "TargetsWithSameController", "TargetsWithDifferentControllers",
            "TargetsWithDifferentCMC", "TargetsWithDifferentNames", "TargetsWithEqualToughness",
            "TargetsWithSameCreatureType", "TargetsWithoutSameCreatureType", "TargetsWithSameCardType",
            "MaxTotalTargetCMC", "MaxTotalTargetPower");
    private static final Set<String> SUPPORTED_CONDITIONS = Set.of(
            "ConditionDefined", "ConditionPresent", "ConditionCompare");

    // TODO(effect analysis): Adapt cost-bearing/restricted modes, secret/simultaneous choices,
    // divided targets, stack/hidden-zone targets and cross-mode targeting restrictions. The core
    // supports explicit binding constraints and weighted randomness; these script forms require
    // adapters that preserve their timing and probability rules. No live AI decisions are mutated.
    // TODO(effect analysis): Add adapters for library search/mill and hidden-card selection,
    // graveyard deployment/characteristic changes, emblem/static-permission creation,
    // repeat/variable-count modes, divided allocation, pile choices, clone/exchange and temporary
    // control/prevention effects, and remembered-card/player-dependent branches. These remain
    // unsupported until their hidden information, target binding, and persistent-state semantics
    // are modeled.
    private SpellAbilityOutcomePlanner() { }

    public static OutcomePlan<OutcomeState> evaluate(final SpellAbility ability,
            final Player evaluatingAi) {
        return evaluate(ability, evaluatingAi, (EffectEvent) null, null);
    }

    static OutcomePlan<OutcomeState> evaluate(final SpellAbility ability,
            final Player evaluatingAi, final EffectEvaluationBudget budget) {
        return evaluate(ability, evaluatingAi, null, budget);
    }

    static OutcomePlan<OutcomeState> evaluate(final SpellAbility ability,
            final Player evaluatingAi, final EffectEvent event) {
        return evaluate(ability, evaluatingAi, event, null);
    }

    static OutcomePlan<OutcomeState> evaluate(final SpellAbility ability,
            final Player evaluatingAi, final EffectEvent event,
            final EffectEvaluationBudget budget) {
        return evaluate(ability, evaluatingAi, event, budget, false);
    }

    static OutcomePlan<OutcomeState> evaluateVoluntary(final SpellAbility ability, final Player evaluatingAi) {
        return evaluate(ability, evaluatingAi, null, null, true);
    }

    private static OutcomePlan<OutcomeState> evaluate(final SpellAbility ability,
            final Player evaluatingAi, final EffectEvent event,
            final EffectEvaluationBudget budget, final boolean voluntaryAction) {
        final OutcomeState state = new OutcomeState();
        try {
            if (budget != null) {
                budget.check();
            }
            if (!supports(ability, budget)) {
                return OutcomePlan.unsupported(state, "Unsupported ability form");
            }
            Outcome<OutcomeState> outcome = compile(ability, evaluatingAi, event, 0);
            if (ability.getTrigger() != null) {
                final AbilityOptionality.Decision decision = AbilityOptionality.trigger(
                        ability.getTrigger().getMapParams());
                if (!decision.supported()) { return OutcomePlan.unsupported(state, decision.issue()); }
                if (decision.opponent() && ability.getActivatingPlayer().getOpponents().size() != 1) {
                    return OutcomePlan.unsupported(state, "Ambiguous multiplayer optional decider");
                }
                // TODO: Payment-trigger optionality needs projected costs and dependent continuations.
                if (ability.hasParam("Cost") && !"0".equals(ability.getParam("Cost"))) {
                    return OutcomePlan.unsupported(state, "Unmodeled trigger payment");
                }
                if (decision.optional()) {
                    final Player chooser = decision.opponent()
                            ? ability.getActivatingPlayer().getOpponents().get(0) : ability.getActivatingPlayer();
                    outcome = OutcomeChoices.optional("optional:trigger", outcome, chooser.isOpponentOf(evaluatingAi));
                }
            }
            if (voluntaryAction) {
                // This boundary is before activation, not a free decline after costs are paid.
                outcome = OutcomeChoices.optional("optional:activation", outcome,
                        ability.getActivatingPlayer().isOpponentOf(evaluatingAi));
            }
            return new OutcomePlanner<OutcomeState>(4096, budget).evaluate(outcome, state);
        } catch (final EffectEvaluationBudget.Exceeded exceeded) {
            throw exceeded;
        } catch (final forge.util.AITimeoutTracker.Expired | LiveGameRestorationException abort) {
            throw abort;
        } catch (final RuntimeException unsupported) {
            return OutcomePlan.unsupported(state, unsupported.getMessage());
        }
    }

    static boolean supports(final SpellAbility ability) {
        try {
            return supports(ability, 0, null);
        } catch (final forge.util.AITimeoutTracker.Expired | LiveGameRestorationException abort) {
            throw abort;
        } catch (final RuntimeException unsupported) {
            return false;
        }
    }

    private static boolean supports(final SpellAbility ability,
            final EffectEvaluationBudget budget) {
        return supports(ability, 0, budget);
    }

    private static boolean supports(final SpellAbility ability, final int depth,
            final EffectEvaluationBudget budget) {
        if (budget != null) {
            budget.check();
        }
        if (ability == null || depth > 24 || ability.getActivatingPlayer() == null) { return false; }
        final AbilityOutcomeDescription optionalDescription = new AbilityOutcomeDescription(
                "optional-validation", ability.getApi() == null ? "" : ability.getApi().name(),
                ability.getMapParams(), List.of(), null, "");
        final AbilityOptionality.Decision optionality = AbilityOptionality.effect(optionalDescription);
        if (!optionality.supported()
                || optionality.opponent() && ability.getActivatingPlayer().getOpponents().size() != 1) {
            return false;
        }
        if (ability.getApi() == ApiType.ImmediateTrigger
                && !supportsRememberedImmediateExecute(ability, depth, budget)) {
            return false;
        }
        if (ability.getApi() == ApiType.Cleanup
                && !Set.of("DB", "ClearRemembered", "SpellDescription", "StackDescription")
                        .containsAll(ability.getMapParams().keySet())) {
            return false;
        }
        if (handToBattlefield(ability) && !supportsHandDeployment(ability)) {
            return false;
        }
        if (!supportedConditionParams(ability)) { return false; }
        // TODO: Hoist every announcement-time target across stochastic modal/subability chains.
        // Until then, reject ambiguous timing instead of letting a target see future randomness.
        if (ability.getSubAbility() != null && contains(ability, true, 0) && contains(ability, false, 0)) {
            return false;
        }
        if (ability.usesTargeting() && (!simpleTargets(ability)
                || ability.hasParam("TargetsAtRandom"))) { return false; }
        if (ability.getApi() == ApiType.ImmediateTrigger
                || ability.getApi() == ApiType.Cleanup || handToBattlefield(ability)) {
            // These bounded control forms are adapted by part() below.
        } else if (modal(ability)) {
            if (!MODAL_PARAMS.containsAll(AbilityOptionality.effectParameters(optionalDescription).parameters().keySet())
                    || (ability.hasParam("Random") && !"True".equalsIgnoreCase(ability.getParam("Random")))
                    || (ability.hasParam("AtRandom") && !"True".equalsIgnoreCase(ability.getParam("AtRandom")))
                    || !Set.of("You", "Opponent").contains(ability.getParamOrDefault("Defined", "You"))
                    || (ability.hasParam("Chooser") && !"Opponent".equals(ability.getParam("Chooser")))) { return false; }
            if ((ability.hasParam("Chooser") || "Opponent".equals(ability.getParam("Defined")))
                    && ability.getActivatingPlayer().getOpponents().size() != 1) { return false; }
            final List<AbilitySub> options = ability.getAdditionalAbilityList("Choices");
            if (options == null || options.isEmpty()) { return false; }
            for (final SpellAbility option : options) {
                if (!supports(option, depth + 1, budget)
                        || crossModeReference(option, 0)) { return false; }
            }
            final int maximum = AbilityUtils.calculateAmount(ability.getHostCard(),
                    ability.getParamOrDefault(ability.getApi() == ApiType.Charm ? "CharmNum" : "ChoiceAmount", "1"), ability);
            if (maximum > 1 && options.stream().anyMatch(o -> contains(o, true, 0))
                    && options.stream().anyMatch(o -> contains(o, false, 0))) { return false; }
        } else if (counterChoice(ability)) {
            for (final String type : ability.getParam("CounterType").split(",")) {
                final SpellAbility part = evaluatorLeaf(ability);
                part.putParam("CounterType", type.trim());
                if (OutcomeEvaluatorRegistry.findAtomic(part) == null) { return false; }
            }
        } else if (OutcomeEvaluatorRegistry.findAtomic(evaluatorLeaf(ability)) == null) {
            return false;
        }
        return ability.getSubAbility() == null
                || supports(ability.getSubAbility(), depth + 1, budget);
    }

    private static boolean supportedConditionParams(final SpellAbility ability) {
        final boolean hasConditions = ability.getMapParams().keySet().stream()
                .anyMatch(param -> param.startsWith("Condition"));
        if (!hasConditions) {
            return true;
        }
        if (ability.getConditions() == null || ability.getMapParams().keySet().stream()
                .filter(param -> param.startsWith("Condition"))
                .anyMatch(param -> !SUPPORTED_CONDITIONS.contains(param))) {
            return false;
        }
        // The first Sorin +1 checks the selected creature's Vampire type. Its optional
        // sacrifice mode checks a remembered creature in the generated immediate trigger.
        return "GE1".equals(ability.getParam("ConditionCompare"))
                && ("Targeted".equals(ability.getParam("ConditionDefined"))
                        && "Card.Vampire".equals(ability.getParam("ConditionPresent"))
                    || "RememberedLKI".equals(ability.getParam("ConditionDefined"))
                        && "Creature".equals(ability.getParam("ConditionPresent")));
    }

    private static boolean supportedRememberedImmediate(final SpellAbility ability) {
        // TODO(planeswalker activation): Generalize beyond a remembered creature sacrifice and
        // the fixed follow-up forms described by Sorin, Imperious Bloodlord.
        final Set<String> allowed = Set.of("DB", "Execute", "SubAbility", "ConditionDefined",
                "ConditionPresent", "ConditionCompare", "SpellDescription", "StackDescription",
                "TriggerDescription");
        return allowed.containsAll(ability.getMapParams().keySet())
                && "RememberedLKI".equals(ability.getParam("ConditionDefined"))
                && (!ability.hasParam("ConditionPresent")
                        || "Creature".equals(ability.getParam("ConditionPresent")))
                && (!ability.hasParam("ConditionCompare")
                        || "GE1".equals(ability.getParam("ConditionCompare")))
                && ability.getMapParams().keySet().stream()
                        .filter(param -> param.startsWith("Condition"))
                        .allMatch(SUPPORTED_CONDITIONS::contains);
    }

    private static boolean supportsRememberedImmediateExecute(final SpellAbility ability,
            final int depth, final EffectEvaluationBudget budget) {
        if (!supportedRememberedImmediate(ability)) { return false; }
        final SpellAbility execute = ability.getAdditionalAbility("Execute");
        if (execute == null) { return false; }
        final SpellAbility copy = execute.copy(execute.getHostCard(), false);
        copy.setActivatingPlayer(ability.getActivatingPlayer());
        return supports(copy, depth + 1, budget);
    }

    private static SpellAbility evaluatorLeaf(final SpellAbility ability) {
        final SpellAbility result = leaf(ability);
        result.getMapParams().keySet().stream()
                .filter(param -> param.startsWith("Condition") || "Optional".equals(param)
                        || "OptionalDecider".equals(param))
                .collect(Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList)).forEach(result::removeParam);
        return result;
    }

    private static boolean handToBattlefield(final SpellAbility ability) {
        return ability != null && ability.getApi() == ApiType.ChangeZone
                && "Hand".equals(ability.getParam("Origin"))
                && "Battlefield".equals(ability.getParam("Destination"));
    }

    private static boolean supportsHandDeployment(final SpellAbility ability) {
        // TODO(planeswalker activation): Support other origins, multiple deployments, and
        // announcement targets only after their value and information boundaries are modeled.
        // These additional fields describe the activated loyalty mode/cost rather than its
        // ChangeZone outcome. The live engine remains responsible for paying and validating them.
        final Set<String> allowed = Set.of("DB", "AB", "SP", "Cost", "Ultimate", "Planeswalker",
                "Origin", "Destination", "ChangeType", "ChangeNum", "Optional",
                "SpellDescription", "StackDescription");
        return allowed.containsAll(ability.getMapParams().keySet())
                && !ability.usesTargeting() && ability.hasParam("ChangeType")
                && "1".equals(ability.getParamOrDefault("ChangeNum", "1"));
    }

    private static boolean crossModeReference(final SpellAbility ability, final int depth) {
        if (ability == null || depth > 24) { return false; }
        // Forge chains selected modes together at announcement. Global Targeted definitions and
        // uniqueness can therefore see other modes. ParentTarget/ThisTargeted references keep
        // their local ownership; global cross-mode bindings need a dedicated adapter (TODO).
        if (ability.hasParam("TargetUnique") || ability.hasParam("TargetsWithDefinedController")
                || ability.getMapParams().values().stream().anyMatch(v -> v.startsWith("Targeted"))) {
            return true;
        }
        return crossModeReference(ability.getSubAbility(), depth + 1);
    }

    private static boolean contains(final SpellAbility ability, final boolean random, final int depth) {
        if (ability == null || depth > 24) { return false; }
        if (random ? ability.hasParam("Random") || ability.hasParam("AtRandom")
                || "Random".equals(ability.getParam("Mode")) : ability.usesTargeting()) { return true; }
        if (contains(ability.getSubAbility(), random, depth + 1)) { return true; }
        final List<AbilitySub> choices = ability.getAdditionalAbilityList("Choices");
        return choices != null && choices.stream().anyMatch(c -> contains(c, random, depth + 1));
    }

    private static boolean simpleTargets(final SpellAbility ability) {
        if (ability.getMinTargets() < 0 || ability.getMaxTargets() > 4
                || ability.getMinTargets() > ability.getMaxTargets()) { return false; }
        for (final String param : ability.getMapParams().keySet()) {
            if ((param.startsWith("Target") && !TARGET_PARAMS.contains(param))
                    || param.startsWith("Divid")) { return false; }
        }
        return ability.getTargetRestrictions().getZone().stream().allMatch(z -> z == ZoneType.Battlefield);
    }

    private static boolean modal(final SpellAbility ability) {
        return ability.getApi() == ApiType.Charm || ability.getApi() == ApiType.GenericChoice;
    }

    private static boolean counterChoice(final SpellAbility ability) {
        return ability.getApi() == ApiType.PutCounter && ability.hasParam("CounterType")
                && ability.getParam("CounterType").contains(",");
    }

    private static Outcome<OutcomeState> compile(final SpellAbility first, final Player ai,
            final EffectEvent event, final int depth) {
        final java.util.Map<String, SpellAbility> bindings = new java.util.HashMap<>();
        final AbilityOutcomeDescription description = AbilityOutcomeParser.parse(first, "root", bindings);
        return new OutcomeDescriptionCompiler<>(new OutcomeDescriptionCompiler.Backend<OutcomeState>() {
            @Override
            public Outcome<OutcomeState> atomic(final AbilityOutcomeDescription node) {
                return part(bindings.get(node.path()), ai, event, depth);
            }

            @Override
            public boolean maximize(final AbilityOutcomeDescription node, final boolean opponentChooses) {
                final Player controller = bindings.get(node.path()).getActivatingPlayer();
                return (opponentChooses ? controller.getOpponents().get(0) : controller).isOpponentOf(ai);
            }

            @Override
            public String decisionId(final AbilityOutcomeDescription node, final boolean random) {
                return (random ? "random:" : "choice:") + bindings.get(node.path()).getId();
            }

            @Override
            public int amount(final AbilityOutcomeDescription node, final String expression) {
                final SpellAbility ability = bindings.get(node.path());
                return AbilityUtils.calculateAmount(ability.getHostCard(), expression, ability);
            }

            @Override
            public Outcome<OutcomeState> bindTargets(final List<AbilityOutcomeDescription> chain,
                    final Outcome<OutcomeState> child) {
                Outcome<OutcomeState> result = child;
                for (int i = chain.size() - 1; i >= 0; i--) {
                    final SpellAbility owner = bindings.get(chain.get(i).path());
                    if (owner != null && owner.usesTargeting()) {
                        result = new Outcome.Target<>("target:" + owner.getId(),
                                state -> targets(owner, state, event), (state, selected) -> state.bind(owner, selected),
                                result, owner.getActivatingPlayer().isOpponentOf(ai));
                    }
                }
                return result;
            }
        }).compile(description);
    }

    private static Outcome<OutcomeState> part(final SpellAbility ability, final Player ai,
            final EffectEvent event, final int depth) {
        if (ability.getApi() == ApiType.Cleanup) {
            return noEffect();
        }
        if (ability.getApi() == ApiType.ImmediateTrigger) {
            return new Outcome.Deferred<>(state -> {
                if (!state.hasRememberedSacrifice(ability)) {
                    return noEffect();
                }
                final SpellAbility execute = ability.getAdditionalAbility("Execute");
                final SpellAbility copy = execute.copy(execute.getHostCard(), false);
                copy.setActivatingPlayer(ai);
                return compile(copy, ai, event, depth + 1);
            });
        }
        if (handToBattlefield(ability)) {
            return handDeployment(ability, ai);
        }
        return partCore(ability, ai, event, depth);
    }

    private static Outcome<OutcomeState> partCore(final SpellAbility ability, final Player ai,
            final EffectEvent event, final int depth) {
        if (ability.getApi() == ApiType.Sacrifice
                && !"Self".equals(ability.getParamOrDefault("SacValid", "Self"))) {
            return new Outcome.Deferred<>(state -> knownDependencies(ability, state)
                    ? sacrifice(ability, ai, event, state) : new Outcome.Atomic<>(s -> null));
        }

        if (counterChoice(ability)) {
            final List<Outcome<OutcomeState>> options = new ArrayList<>();
            for (final String type : ability.getParam("CounterType").split(",")) {
                options.add(atomic(ability, ai, event, type.trim()));
            }
            return new Outcome.Choice<>("counter:" + ability.getId(), options, 1, 1,
                    false, ability.getActivatingPlayer().isOpponentOf(ai));
        }
        return atomic(ability, ai, event, null);
    }

    private static Outcome<OutcomeState> noEffect() {
        return new Outcome.Atomic<>(state -> new Outcome.Transition<>(0, state));
    }

    private static Outcome<OutcomeState> handDeployment(final SpellAbility ability,
            final Player ai) {
        final Player controller = ability.getActivatingPlayer();
        if (controller != ai) {
            return new Outcome.Unresolved<>("An opponent's hidden hand is not evaluated");
        }
        final List<Card> candidates = CardLists.getValidCards(
                controller.getCardsIn(ZoneType.Hand), ability.getParam("ChangeType").split(";"),
                controller, ability.getHostCard(), ability);
        final List<Outcome<OutcomeState>> choices = new ArrayList<>();
        choices.add(noEffect());
        for (final Card card : candidates) {
            choices.add(new Outcome.Atomic<>("Deploy " + card.getName(), state -> {
                if (!card.getTriggers().isEmpty()) {
                    // TODO(planeswalker activation): Distinguish ETB triggers from unrelated
                    // triggers and include supported entry outcomes. Until then, any scripted
                    // trigger makes this branch incomplete rather than under-valuing the card.
                    return null;
                }
                final OutcomeState next = state.copy();
                next.addPermanent(card, controller);
                final Card permanent = next.createdPermanents.get(
                        next.createdPermanents.size() - 1);
                final int value = CardStateDeltaEvaluator.evaluateEntry(
                        new OutcomeEvaluationContext(ai, null, next), permanent);
                return new Outcome.Transition<>((double) value, next, permanent);
            }));
        }
        return new Outcome.Choice<>("hand-deployment:" + ability.getId(), choices,
                1, 1, false, controller.isOpponentOf(ai));
    }

    private static Outcome<OutcomeState> sacrifice(final SpellAbility ability, final Player ai,
            final EffectEvent event, final OutcomeState initial) {
        final SpellAbility bound = boundCopy(ability, initial);
        final List<Player> affected = PlayerRecipientResolver.resolve(bound, new OutcomeEvaluationContext(ai, event, initial));
        final forge.game.Game game = ai.getGame();
        final List<Player> players = new ArrayList<>(game.getPhaseHandler().getPlayerTurn() == null
                ? game.getPlayersInTurnOrder() : game.getPlayersInTurnOrder(game.getPhaseHandler().getPlayerTurn()));
        players.removeIf(player -> !affected.contains(player));
        final List<java.util.function.Function<OutcomeState, List<forge.game.card.Card>>> preparations = new ArrayList<>();
        for (final Player player : players) {
            final String slot = "sacrifice:" + ability.getId() + ":" + player.getId();
            preparations.add(state -> state.sacrifices.get(slot));
        }
        // TODO(effect analysis): Shared-team choice ordering, replacements and death triggers.
        // Ordinary APNAP choices happen before any departure; the batch has one board delta.
        Outcome<OutcomeState> result = new Outcome.Batch<>("Simultaneous sacrifice " + ability.getMapParams(),
                preparations, (state, groups) -> {
                    final java.util.Map<forge.game.card.Card, forge.game.card.Card> changes = new java.util.LinkedHashMap<>();
                    for (final List<forge.game.card.Card> group : groups) {
                        for (final forge.game.card.Card selected : group) {
                            final forge.game.card.Card card = state.card(selected);
                            if (card != null) { changes.put(card, null); }
                        }
                    }
                    final OutcomeState next = state.copy();
                    final int value = CardStateDeltaEvaluator.evaluateBoardChanges(
                            new OutcomeEvaluationContext(ai, event, next), changes);
                    return new Outcome.Transition<>((double) value, next, bound);
                });
        for (int i = players.size() - 1; i >= 0; i--) {
            final Player player = players.get(i);
            final String slot = "sacrifice:" + ability.getId() + ":" + player.getId();
            result = new Outcome.Target<>(slot,
                    state -> SacrificeOutcomeEvaluator.choices(bound, player, state), (state, selected) -> {
                        final OutcomeState next = state.copy();
                        next.sacrifices.put(slot, selected);
                        if (selected.stream().anyMatch(Card::isCreature)
                                && ability.hasParam("RememberSacrificed")) {
                            next.rememberedSacrifices.add(ability);
                        }
                        return next;
                    }, result, player.isOpponentOf(ai));
        }
        return result;
    }

    private static Outcome<OutcomeState> atomic(final SpellAbility ability, final Player ai,
            final EffectEvent event, final String counterType) {
        final String description = ability.getApi() + " " + ability.getMapParams()
                + (counterType == null ? "" : " selectedCounter=" + counterType);
        return new Outcome.Atomic<>(description, state -> {
            final OutcomeState next = state.copy();
            if (!knownDependencies(ability, next)) { return null; }
            final SpellAbility copy = boundCopy(ability, next);
            final forge.game.card.Card projectedSource = next.card(ability.getHostCard());
            if (projectedSource != null) { copy.setHostCard(projectedSource); }
            normalize(copy);
            if (counterType != null) { copy.putParam("CounterType", counterType); }
            if (hasConditionParams(copy)) {
                if (copy.getConditions() == null || !copy.getConditions().areMet(copy)) {
                    return new Outcome.Transition<>(0, next, copy);
                }
                copy.getMapParams().keySet().stream()
                        .filter(param -> param.startsWith("Condition"))
                        .collect(Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList)).forEach(copy::removeParam);
            }
            copy.removeParam("Optional");
            copy.removeParam("OptionalDecider");
            final OutcomeEvaluator evaluator = OutcomeEvaluatorRegistry.findAtomic(copy);
            if (evaluator == null) { return null; }
            final int value = evaluator.evaluateOutcome(copy, new OutcomeEvaluationContext(ai, event, next));
            if (next.unsupported) { return null; }
            if (ability.getMapParams().keySet().stream().anyMatch(p -> p.startsWith("Remember") || p.startsWith("Imprint"))) {
                next.unprojectedBindings = true;
            }
            return new Outcome.Transition<>((double) value, next, copy);
        });
    }

    private static boolean hasConditionParams(final SpellAbility ability) {
        return ability.getMapParams().keySet().stream()
                .anyMatch(param -> param.startsWith("Condition"));
    }

    private static boolean knownDependencies(final SpellAbility ability, final OutcomeState state) {
        // TODO: Project remembered/imprinted objects and evaluate dynamic expressions against
        // the overlay. Never silently read their stale live-game values after earlier effects.
        if (state.unprojectedBindings && ability.getMapParams().values().stream().anyMatch(v ->
                v.contains("Remembered") || v.contains("Imprinted") || v.contains("Chosen"))) { return false; }
        if (state.cards.isEmpty() && state.createdTokens.isEmpty()
                && state.createdPermanents.isEmpty() && state.life.isEmpty()
                && state.hands.isEmpty() && !state.unprojectedBoard) {
            return true;
        }
        for (final String name : List.of("NumCards", "LifeAmount", "NumDmg", "CounterNum", "NumAtt", "NumDef", "Amount",
                "TokenAmount", "NumCopies")) {
            if (ability.hasParam(name)) {
                final String value = ability.getParam(name);
                if (!value.matches("-?\\d+") && !Set.of("AFLifeLost", "Double", "Triple").contains(value)) { return false; }
            }
        }
        return true;
    }



    private static SpellAbility leaf(final SpellAbility original) {
        final SpellAbility copy = original.copy(original.getHostCard(), false);
        copy.setSubAbility(null);
        normalize(copy);
        return copy;
    }

    private static void normalize(final SpellAbility copy) {
        copy.removeParam("SubAbility");
        // These are activation/AI metadata, not resolving-effect semantics. Keeping them in the
        // analysis copy makes otherwise-supported outcomes from real card scripts fail the
        // API-specific parameter allowlists.
        for (final String param : List.of("Planeswalker", "Ultimate", "AILogic",
                "AINoRecursiveCheck")) {
            copy.removeParam(param);
        }
        if (copy.usesTargeting()) {
            // Group cardinality is enforced once by the planner. Atomic evaluators receive the
            // complete bound group and never select recipients themselves in a planned context.
            final java.util.Map<String, String> params = new java.util.HashMap<>(copy.getMapParams());
            params.put("TargetMin", "1");
            params.put("TargetMax", "1");
            copy.setTargetRestrictions(new TargetRestrictions(params));
            TARGET_PARAMS.forEach(copy::removeParam);
        }
        if (copy.hasParam("AB") || copy.hasParam("SP")) {
            copy.putParam("DB", copy.getApi().name());
            copy.removeParam("AB");
            copy.removeParam("SP");
            copy.removeParam("Cost");
        }
    }

    private static SpellAbility boundCopy(final SpellAbility original, final OutcomeState state) {
        final SpellAbility copy = original.copy(original.getHostCard(), false);
        copy.setSubAbility(null);
        if (original instanceof AbilitySub sub && sub.getParent() != null) {
            final SpellAbility parent = boundCopy(sub.getParent(), state);
            parent.setSubAbility((AbilitySub) copy);
        }
        if (original.usesTargeting()) {
            copy.resetTargets();
            for (final GameEntity target : state.targets.getOrDefault(original, List.of())) {
                copy.getTargets().add(target);
            }
        }
        return copy;
    }

    private static List<List<GameEntity>> targets(final SpellAbility owner, final OutcomeState state,
            final EffectEvent event) {
        final List<GameEntity> candidates = new ArrayList<>();
        candidates.addAll(owner.getHostCard().getGame().getPlayers());
        candidates.addAll(owner.getHostCard().getGame().getCardsIn(ZoneType.Battlefield));
        if (event != null) {
            for (final EffectEvent.Subject subject : event.subjects()) {
                if (subject.value() instanceof forge.game.card.Card card && !candidates.contains(card)) {
                    candidates.add(card);
                }
            }
        }
        final List<List<GameEntity>> result = new ArrayList<>();
        targetGroups(owner, state, candidates, 0, new ArrayList<>(), result);
        return result;
    }

    private static void targetGroups(final SpellAbility owner, final OutcomeState state,
            final List<GameEntity> candidates, final int start, final List<GameEntity> selected,
            final List<List<GameEntity>> result) {
        if (result.size() > 1024) { throw new IllegalArgumentException("Target group limit exceeded"); }
        if (selected.size() >= owner.getMinTargets()) { result.add(List.copyOf(selected)); }
        if (selected.size() == owner.getMaxTargets()) { return; }
        final SpellAbility check = boundCopy(owner, state.bind(owner, selected));
        for (int i = start; i < candidates.size(); i++) {
            final GameEntity candidate = candidates.get(i);
            if (!check.canTarget(candidate)) { continue; }
            selected.add(candidate);
            targetGroups(owner, state, candidates, i + 1, selected, result);
            selected.remove(selected.size() - 1);
        }
    }

    static boolean sharedPlayer(final SpellAbility ability) {
        return SHARED_PLAYERS.contains(ability.getParamOrDefault("Defined", ""));
    }
}
