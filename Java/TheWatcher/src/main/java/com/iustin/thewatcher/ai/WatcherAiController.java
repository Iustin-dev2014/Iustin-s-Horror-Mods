package com.iustin.thewatcher.ai;

import com.iustin.thewatcher.entity.WatcherEntity;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class WatcherAiController {
    private static final String STATE_KEY = "ai_state";
    private static final String STATE_ENTERED_KEY = "ai_state_entered";
    private static final String LAST_TRANSITION_KEY = "ai_last_transition";
    private static final String NEXT_ATTACK_KEY = "ai_next_attack";
    private static final String NEXT_PATH_REFRESH_KEY = "ai_next_path_refresh";
    private static final double STALK_SPEED = 0.72D;
    private static final double HUNT_SPEED = 1.12D;
    private static final double HUNT_DISTANCE_SQUARED = 18.0D * 18.0D;
    private static final double ATTACK_DISTANCE_SQUARED = 2.8D * 2.8D;
    private static final double ATTACK_RESET_DISTANCE_SQUARED = 3.8D * 3.8D;
    private static final long PATH_REFRESH_TICKS = 10L;
    private static final long ATTACK_COOLDOWN_TICKS = 24L;
    private static final long RETREAT_DURATION_TICKS = 60L;
    private static final long COOLDOWN_DURATION_TICKS = 100L;
    private static final long RITUAL_INTERRUPTED_DURATION_TICKS = 80L;

    private WatcherAiStateMachine stateMachine = new WatcherAiStateMachine();
    private long stateEnteredGameTime;
    private long nextAttackGameTime;
    private long nextPathRefreshGameTime;

    public WatcherState currentState() {
        return stateMachine.currentState();
    }

    public boolean administratorOverride(WatcherState nextState, long gameTime) {
        Objects.requireNonNull(nextState, "nextState");
        Optional<WatcherAiStateMachine.Transition> changed =
                stateMachine.transitionTo(nextState, TransitionReason.ADMIN_OVERRIDE, gameTime);
        changed.ifPresent(ignored -> stateEnteredGameTime = gameTime);
        return changed.isPresent();
    }

    public void ritualInterrupted(WatcherEntity watcher, ServerPlayer channeler, long gameTime) {
        Objects.requireNonNull(watcher, "watcher");
        Objects.requireNonNull(channeler, "channeler");
        if (watcher.level().isClientSide || channeler.serverLevel() != watcher.level()) {
            throw new IllegalArgumentException("Ritual channeler must be in the Watcher's server level.");
        }
        watcher.setTarget(channeler);
        Optional<WatcherAiStateMachine.Transition> changed =
                stateMachine.transitionTo(WatcherState.RITUAL_INTERRUPTED, TransitionReason.RITUAL_INTERRUPTED, gameTime);
        changed.ifPresent(ignored -> stateEnteredGameTime = gameTime);
        watcher.setAggressive(false);
        watcher.getNavigation().stop();
    }

    public void save(CompoundTag tag) {
        Objects.requireNonNull(tag, "tag");
        tag.putString(STATE_KEY, stateMachine.currentState().name());
        tag.putLong(STATE_ENTERED_KEY, stateEnteredGameTime);
        tag.putLong(LAST_TRANSITION_KEY, stateMachine.lastTransitionGameTime());
        tag.putLong(NEXT_ATTACK_KEY, nextAttackGameTime);
        tag.putLong(NEXT_PATH_REFRESH_KEY, nextPathRefreshGameTime);
    }

    public void load(CompoundTag tag, long currentGameTime) {
        Objects.requireNonNull(tag, "tag");
        if (currentGameTime < 0L) {
            throw new IllegalArgumentException("Current game time must not be negative.");
        }

        try {
            WatcherState restoredState = WatcherState.valueOf(tag.getString(STATE_KEY));
            long restoredEntered = tag.getLong(STATE_ENTERED_KEY);
            long restoredTransition = tag.getLong(LAST_TRANSITION_KEY);
            long restoredAttack = tag.getLong(NEXT_ATTACK_KEY);
            long restoredPath = tag.getLong(NEXT_PATH_REFRESH_KEY);
            if (restoredEntered < 0L || restoredEntered > currentGameTime
                    || restoredTransition < -1L || restoredTransition > currentGameTime
                    || restoredAttack < 0L || restoredPath < 0L) {
                throw new IllegalArgumentException("Persisted AI timestamps are outside the valid game-time range.");
            }

            stateMachine = new WatcherAiStateMachine();
            stateMachine.restoreState(restoredState, restoredTransition);
            stateEnteredGameTime = restoredEntered;
            nextAttackGameTime = restoredAttack;
            nextPathRefreshGameTime = restoredPath;
        } catch (IllegalArgumentException exception) {
            stateMachine = new WatcherAiStateMachine();
            stateEnteredGameTime = currentGameTime;
            nextAttackGameTime = currentGameTime;
            nextPathRefreshGameTime = currentGameTime;
        }
    }

    public void tick(WatcherEntity watcher) {
        Objects.requireNonNull(watcher, "watcher");
        Level level = watcher.level();
        if (level.isClientSide || watcher.isRemoved()) {
            return;
        }

        long gameTime = level.getGameTime();
        LivingEntity target = watcher.getTarget();
        if (!isValidTarget(watcher, target)) {
            watcher.setAggressive(false);
            watcher.getNavigation().stop();
            tickWithoutTarget(gameTime);
            return;
        }

        double distanceSquared = watcher.distanceToSqr(target);
        watcher.getLookControl().setLookAt(target, 30.0F, 30.0F);

        switch (stateMachine.currentState()) {
            case DORMANT -> transition(WatcherState.OBSERVATION, TransitionReason.TARGET_ACQUIRED, gameTime);
            case OBSERVATION -> transition(WatcherState.STALKING, TransitionReason.TARGET_ACQUIRED, gameTime);
            case SUSPICION -> transition(WatcherState.STALKING, TransitionReason.TARGET_ACQUIRED, gameTime);
            case STALKING -> tickStalking(watcher, target, distanceSquared, gameTime);
            case HUNTING -> tickHunting(watcher, target, distanceSquared, gameTime);
            case ATTACK -> tickAttack(watcher, target, distanceSquared, gameTime);
            case RETREAT -> tickRetreat(watcher, target, gameTime);
            case COOLDOWN -> tickCooldown(watcher, gameTime);
            case RITUAL_INTERRUPTED -> tickRitualInterrupted(watcher, target, gameTime);
            case DISAPPEARING -> {
                watcher.setAggressive(false);
                watcher.getNavigation().stop();
            }
        }
    }

    private boolean isValidTarget(WatcherEntity watcher, LivingEntity target) {
        return target != null
                && target.isAlive()
                && !target.isRemoved()
                && target.level() == watcher.level();
    }

    private void tickStalking(
            WatcherEntity watcher,
            LivingEntity target,
            double distanceSquared,
            long gameTime
    ) {
        watcher.setAggressive(false);
        navigateIfDue(watcher, target, STALK_SPEED, gameTime);
        if (distanceSquared <= HUNT_DISTANCE_SQUARED) {
            transition(WatcherState.HUNTING, TransitionReason.FEAR_ESCALATION, gameTime);
        }
    }

    private void tickHunting(
            WatcherEntity watcher,
            LivingEntity target,
            double distanceSquared,
            long gameTime
    ) {
        watcher.setAggressive(true);
        if (distanceSquared <= ATTACK_DISTANCE_SQUARED) {
            watcher.getNavigation().stop();
            transition(WatcherState.ATTACK, TransitionReason.ATTACK_TRIGGERED, gameTime);
            return;
        }
        navigateIfDue(watcher, target, HUNT_SPEED, gameTime);
    }

    private void tickAttack(
            WatcherEntity watcher,
            LivingEntity target,
            double distanceSquared,
            long gameTime
    ) {
        watcher.setAggressive(true);
        if (distanceSquared > ATTACK_RESET_DISTANCE_SQUARED) {
            transition(WatcherState.HUNTING, TransitionReason.TARGET_ACQUIRED, gameTime);
            return;
        }
        watcher.getNavigation().stop();
        if (gameTime >= nextAttackGameTime && watcher.hasLineOfSight(target)) {
            watcher.doHurtTarget(target);
            nextAttackGameTime = gameTime + ATTACK_COOLDOWN_TICKS;
        }
    }

    private void tickRetreat(WatcherEntity watcher, LivingEntity target, long gameTime) {
        watcher.setAggressive(false);
        if (gameTime - stateEnteredGameTime >= RETREAT_DURATION_TICKS) {
            watcher.getNavigation().stop();
            transition(WatcherState.COOLDOWN, TransitionReason.COOLDOWN_EXPIRED, gameTime);
            return;
        }
        if (target == null || !target.isAlive()) {
            watcher.getNavigation().stop();
            return;
        }

        watcher.getLookControl().setLookAt(target, 20.0F, 20.0F);
        if (gameTime >= nextPathRefreshGameTime) {
            Vec3 away = new Vec3(
                    watcher.getX() - target.getX(),
                    0.0D,
                    watcher.getZ() - target.getZ()
            );
            if (away.lengthSqr() < 1.0E-4D) {
                away = new Vec3(1.0D, 0.0D, 0.0D);
            }
            Vec3 destination = watcher.position().add(away.normalize().scale(24.0D));
            watcher.getNavigation().moveTo(
                    destination.x,
                    destination.y,
                    destination.z,
                    STALK_SPEED
            );
            nextPathRefreshGameTime = gameTime + PATH_REFRESH_TICKS;
        }
    }

    private void tickCooldown(WatcherEntity watcher, long gameTime) {
        watcher.setAggressive(false);
        watcher.getNavigation().stop();
        if (gameTime - stateEnteredGameTime >= COOLDOWN_DURATION_TICKS) {
            transition(WatcherState.DORMANT, TransitionReason.COOLDOWN_EXPIRED, gameTime);
        }
    }

    private void tickRitualInterrupted(WatcherEntity watcher, LivingEntity target, long gameTime) {
        watcher.setAggressive(false);
        watcher.getNavigation().stop();
        if (target != null && target.isAlive()) {
            watcher.getLookControl().setLookAt(target, 20.0F, 20.0F);
        }
        if (gameTime - stateEnteredGameTime >= RITUAL_INTERRUPTED_DURATION_TICKS) {
            transition(WatcherState.RETREAT, TransitionReason.RITUAL_INTERRUPTED, gameTime);
        }
    }

    private void tickWithoutTarget(long gameTime) {
        switch (stateMachine.currentState()) {
            case OBSERVATION -> transition(WatcherState.DORMANT, TransitionReason.TARGET_LOST, gameTime);
            case STALKING -> transition(WatcherState.SUSPICION, TransitionReason.TARGET_LOST, gameTime);
            case SUSPICION, HUNTING, ATTACK ->
                    transition(WatcherState.RETREAT, TransitionReason.TARGET_LOST, gameTime);
            case RETREAT -> {
                if (gameTime - stateEnteredGameTime >= RETREAT_DURATION_TICKS) {
                    transition(WatcherState.COOLDOWN, TransitionReason.COOLDOWN_EXPIRED, gameTime);
                }
            }
            case COOLDOWN -> tickCooldownWithoutTarget(gameTime);
            case RITUAL_INTERRUPTED ->
                    transition(WatcherState.RETREAT, TransitionReason.RITUAL_INTERRUPTED, gameTime);
            case DORMANT, DISAPPEARING -> {
                // No target-dependent work is required.
            }
        }
    }

    private void tickCooldownWithoutTarget(long gameTime) {
        if (gameTime - stateEnteredGameTime >= COOLDOWN_DURATION_TICKS) {
            transition(WatcherState.DORMANT, TransitionReason.COOLDOWN_EXPIRED, gameTime);
        }
    }

    private void navigateIfDue(
            WatcherEntity watcher,
            LivingEntity target,
            double speed,
            long gameTime
    ) {
        if (gameTime >= nextPathRefreshGameTime) {
            watcher.getNavigation().moveTo(target, speed);
            nextPathRefreshGameTime = gameTime + PATH_REFRESH_TICKS;
        }
    }

    private void transition(WatcherState next, TransitionReason reason, long gameTime) {
        Optional<WatcherAiStateMachine.Transition> changed =
                stateMachine.transitionTo(next, reason, gameTime);
        changed.ifPresent(ignored -> stateEnteredGameTime = gameTime);
    }
}
