package com.iustin.thewatcher.ai;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatcherAiStateMachineTest {
    @Test
    void followsApprovedStateTransitions() {
        WatcherAiStateMachine machine = new WatcherAiStateMachine();

        assertTrue(machine.transitionTo(
                WatcherState.OBSERVATION,
                TransitionReason.SPAWNED,
                100L
        ).isPresent());
        assertTrue(machine.transitionTo(
                WatcherState.SUSPICION,
                TransitionReason.SENSOR_UPDATE,
                120L
        ).isPresent());
        assertTrue(machine.transitionTo(
                WatcherState.STALKING,
                TransitionReason.TARGET_ACQUIRED,
                140L
        ).isPresent());
        assertEquals(WatcherState.STALKING, machine.currentState());
    }

    @Test
    void rejectsTransitionsNotInTheStateGraph() {
        WatcherAiStateMachine machine = new WatcherAiStateMachine();

        assertFalse(machine.transitionTo(
                WatcherState.ATTACK,
                TransitionReason.ATTACK_TRIGGERED,
                10L
        ).isPresent());
        assertEquals(WatcherState.DORMANT, machine.currentState());
    }

    @Test
    void administratorOverrideCanForceAState() {
        WatcherAiStateMachine machine = new WatcherAiStateMachine();

        assertTrue(machine.transitionTo(
                WatcherState.ATTACK,
                TransitionReason.ADMIN_OVERRIDE,
                10L
        ).isPresent());
        assertEquals(WatcherState.ATTACK, machine.currentState());
    }

    @Test
    void ritualInterruptionIsReachableFromEveryOperationalState() {
        List<WatcherState> operationalStates = List.of(
                WatcherState.DORMANT,
                WatcherState.OBSERVATION,
                WatcherState.SUSPICION,
                WatcherState.STALKING,
                WatcherState.HUNTING,
                WatcherState.ATTACK,
                WatcherState.RETREAT,
                WatcherState.DISAPPEARING,
                WatcherState.COOLDOWN
        );
        for (WatcherState state : operationalStates) {
            assertTrue(
                    new WatcherAiStateMachine(state).canTransitionTo(WatcherState.RITUAL_INTERRUPTED),
                    "Ritual interruption must be reachable from " + state
            );
        }
    }

    @Test
    void rejectsTimeMovingBackwards() {
        WatcherAiStateMachine machine = new WatcherAiStateMachine();
        machine.transitionTo(WatcherState.OBSERVATION, TransitionReason.SPAWNED, 50L);

        assertThrows(
                IllegalArgumentException.class,
                () -> machine.transitionTo(WatcherState.SUSPICION, TransitionReason.SENSOR_UPDATE, 49L)
        );
    }

    @Test
    void rejectsNegativeGameTime() {
        WatcherAiStateMachine machine = new WatcherAiStateMachine();

        assertThrows(
                IllegalArgumentException.class,
                () -> machine.transitionTo(WatcherState.OBSERVATION, TransitionReason.SPAWNED, -1L)
        );
    }
}
