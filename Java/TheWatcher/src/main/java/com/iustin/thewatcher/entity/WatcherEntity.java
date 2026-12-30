package com.iustin.thewatcher.entity;

import com.iustin.thewatcher.ai.WatcherAiController;
import com.iustin.thewatcher.ai.WatcherState;
import com.iustin.thewatcher.admin.AdminPermissionPolicy;
import com.iustin.thewatcher.config.WatcherConfig;
import com.iustin.thewatcher.encounter.EncounterDirector;
import com.iustin.thewatcher.gamemode.GameModeOwnershipService;
import com.iustin.thewatcher.manipulation.WorldManipulationService;
import com.iustin.thewatcher.persistence.RecoveryService;
import com.iustin.thewatcher.persistence.WatcherCoordinator;
import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

public final class WatcherEntity extends Monster {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String NEXT_ENCOUNTER_EVALUATION_KEY = "next_encounter_evaluation";
    private static final String DISAPPEARANCE_RESTORED_KEY = "the_watcher_disappearance_restored";
    private final WatcherAiController aiController = new WatcherAiController();
    private long nextEncounterEvaluationGameTime;

    public WatcherEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ARMOR, 12.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 40.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (!WatcherConfig.SERVER.enabled.get()) {
                setTarget(null);
                setAggressive(false);
                getNavigation().stop();
                return;
            }
            EncounterDirector.tick(this);
            aiController.tick(this);
            if (getCurrentState() == WatcherState.DISAPPEARING) {
                if (!getPersistentData().getBoolean(DISAPPEARANCE_RESTORED_KEY)
                        && level() instanceof ServerLevel serverLevel) {
                    try {
                        RecoveryService.recover(serverLevel.getServer());
                        getPersistentData().putBoolean(DISAPPEARANCE_RESTORED_KEY, true);
                    } catch (RuntimeException exception) {
                        LOGGER.error("Failed to restore owned mutations during Watcher disappearance.", exception);
                    }
                }
            } else {
                getPersistentData().remove(DISAPPEARANCE_RESTORED_KEY);
            }
            WorldManipulationService.tick(this);
            GameModeOwnershipService.tick(this);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        aiController.save(tag);
        tag.putLong(NEXT_ENCOUNTER_EVALUATION_KEY, nextEncounterEvaluationGameTime);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        long currentGameTime = level().getGameTime();
        aiController.load(tag, currentGameTime);
        long persistedEvaluation = tag.getLong(NEXT_ENCOUNTER_EVALUATION_KEY);
        nextEncounterEvaluationGameTime = persistedEvaluation < currentGameTime
                ? currentGameTime
                : persistedEvaluation;
    }

    public WatcherState getCurrentState() {
        return aiController.currentState();
    }

    public long getNextEncounterEvaluationGameTime() {
        return nextEncounterEvaluationGameTime;
    }

    public void setNextEncounterEvaluationGameTime(long gameTime) {
        if (gameTime < 0L) {
            throw new IllegalArgumentException("Encounter evaluation game time must not be negative.");
        }
        nextEncounterEvaluationGameTime = gameTime;
    }

    public boolean administratorOverride(ServerPlayer actor, WatcherState state, long gameTime) {
        if (actor == null
                || actor.level().isClientSide
                || !AdminPermissionPolicy.isAuthorized(
                        actor.hasPermissions(AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL)
                                ? AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL
                                : 0
                )
                || actor.serverLevel().getServer() != getServer()) {
            throw new SecurityException("Watcher AI overrides require an OP4 actor on the same server.");
        }
        return aiController.administratorOverride(state, gameTime);
    }

    public void interruptRitual(ServerPlayer channeler, long gameTime) {
        if (level().isClientSide || channeler == null || channeler.serverLevel() != level()) {
            throw new IllegalArgumentException("Ritual interruption requires a channeler in the Watcher's server level.");
        }
        aiController.ritualInterrupted(this, channeler, gameTime);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPersistenceRequired() {
        return true;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel serverLevel) {
            try {
                RecoveryService.recover(serverLevel.getServer());
            } catch (RuntimeException exception) {
                LOGGER.error(
                        "Failed to restore Watcher-owned gameplay mutations after entity removal {}.",
                        getUUID(),
                        exception
                );
            }
        }
        super.remove(reason);
        if (reason.shouldDestroy()) {
            try {
                WatcherCoordinator.release(this, reason);
            } catch (RuntimeException exception) {
                LOGGER.error(
                        "Failed to release the canonical Watcher lease for entity {} after removal.",
                        getUUID(),
                        exception
                );
            }
        }
    }
}
