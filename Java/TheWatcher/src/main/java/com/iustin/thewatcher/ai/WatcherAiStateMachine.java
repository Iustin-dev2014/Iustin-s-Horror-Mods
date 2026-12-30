package com.iustin.thewatcher.ai;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class WatcherAiStateMachine {
    private static final Map<WatcherState, Set<WatcherState>> ALLOWED_TRANSITIONS = createTransitionMap();

    private WatcherState currentState;
    private long lastTransitionGameTime = -1L;

    public WatcherAiStateMachine() {
        this(WatcherState.DORMANT);
    }

    public WatcherAiStateMachine(WatcherState initialState) {
        currentState = Objects.requireNonNull(initialState, "initialState");
    }

    public WatcherState currentState() {
        return currentState;
    }

    public long lastTransitionGameTime() {
        return lastTransitionGameTime;
    }

    public boolean canTransitionTo(WatcherState nextState) {
        Objects.requireNonNull(nextState, "nextState");
        return ALLOWED_TRANSITIONS.get(currentState).contains(nextState);
    }

    public void restoreState(WatcherState restoredState, long transitionGameTime) {
        Objects.requireNonNull(restoredState, "restoredState");
        if (transitionGameTime < -1L) {
            throw new IllegalArgumentException("Transition game time must be -1 or non-negative.");
        }
        currentState = restoredState;
        lastTransitionGameTime = transitionGameTime;
    }

    public Optional<Transition> transitionTo(
            WatcherState nextState,
            TransitionReason reason,
            long gameTime
    ) {
        Objects.requireNonNull(nextState, "nextState");
        Objects.requireNonNull(reason, "reason");
        if (gameTime < 0L) {
            throw new IllegalArgumentException("Game time must not be negative.");
        }
        if (gameTime < lastTransitionGameTime) {
            throw new IllegalArgumentException("Game time cannot move backwards.");
        }
        if (reason != TransitionReason.ADMIN_OVERRIDE && !canTransitionTo(nextState)) {
            return Optional.empty();
        }
        if (nextState == currentState) {
            return Optional.empty();
        }

        Transition transition = new Transition(currentState, nextState, reason, gameTime);
        currentState = nextState;
        lastTransitionGameTime = gameTime;
        return Optional.of(transition);
    }

    private static Map<WatcherState, Set<WatcherState>> createTransitionMap() {
        EnumMap<WatcherState, Set<WatcherState>> transitions = new EnumMap<>(WatcherState.class);
        transitions.put(WatcherState.DORMANT, EnumSet.of(
                WatcherState.OBSERVATION,
                WatcherState.DISAPPEARING,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.OBSERVATION, EnumSet.of(
                WatcherState.SUSPICION,
                WatcherState.STALKING,
                WatcherState.DORMANT,
                WatcherState.DISAPPEARING,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.SUSPICION, EnumSet.of(
                WatcherState.OBSERVATION,
                WatcherState.STALKING,
                WatcherState.HUNTING,
                WatcherState.RETREAT,
                WatcherState.DISAPPEARING,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.STALKING, EnumSet.of(
                WatcherState.SUSPICION,
                WatcherState.HUNTING,
                WatcherState.ATTACK,
                WatcherState.RETREAT,
                WatcherState.DISAPPEARING,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.HUNTING, EnumSet.of(
                WatcherState.STALKING,
                WatcherState.ATTACK,
                WatcherState.RETREAT,
                WatcherState.DISAPPEARING,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.ATTACK, EnumSet.of(
                WatcherState.HUNTING,
                WatcherState.RETREAT,
                WatcherState.RITUAL_INTERRUPTED,
                WatcherState.DISAPPEARING
        ));
        transitions.put(WatcherState.RETREAT, EnumSet.of(
                WatcherState.STALKING,
                WatcherState.COOLDOWN,
                WatcherState.DISAPPEARING,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.DISAPPEARING, EnumSet.of(
                WatcherState.COOLDOWN,
                WatcherState.DORMANT,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.COOLDOWN, EnumSet.of(
                WatcherState.DORMANT,
                WatcherState.OBSERVATION,
                WatcherState.DISAPPEARING,
                WatcherState.RITUAL_INTERRUPTED
        ));
        transitions.put(WatcherState.RITUAL_INTERRUPTED, EnumSet.of(
                WatcherState.RETREAT,
                WatcherState.DISAPPEARING,
                WatcherState.COOLDOWN
        ));
        return Map.copyOf(transitions);
    }

    public record Transition(
            WatcherState from,
            WatcherState to,
            TransitionReason reason,
            long gameTime
    ) {
        public Transition {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
            Objects.requireNonNull(reason, "reason");
        }
    }
}
