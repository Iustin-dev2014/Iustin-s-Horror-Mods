package com.horror.monstervillager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Deque;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class StalkerEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FACING = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> SMILING = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GUARDIAN = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BRUTAL = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.BOOLEAN);
    /** Modul cu 6 maini: mai multe tinte deodata. */
    private static final EntityDataAccessor<Boolean> MULTI = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> EMOTE = SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.INT);
    private static final ResourceKey<DamageType> COMPOST_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(MonsterMod.ID, "punch"));
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.9F, 0.02F, 0.02F), 1.8F);
    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.2F, 0.95F, 1F), 1.6F);
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1F, 0.8F, 0.2F), 1.6F);
    /** Tine chunk-ul prietenului incarcat ca sa nu ramana in urma. */
    private static final TicketType<ChunkPos> PET_TICKET =
            TicketType.create("monstervillager_pet", Comparator.comparingLong(ChunkPos::toLong), 100);

    public static final int FOLLOW = 0, STAY = 1, GUARD = 2;
    public static final int MORPH_TICKS = 30;

    public int stateTicks;
    public int morphTicks = MORPH_TICKS;
    public boolean releasing;

    private BlockPos bin;
    private BlockState binOriginal;
    private Vec3 dragFrom = Vec3.ZERO, dragTo = Vec3.ZERO;
    private int dragLength = 20;
    private float turnFrom, turnTo;

    private int mode = FOLLOW;
    private int giftTimer = 2400;
    private String ownerName = "";
    private final Deque<UUID> targets = new ArrayDeque<>();
    private final Set<UUID> ownerTargets = new java.util.HashSet<>();
    private LivingEntity held;
    private boolean ownerDesignatedTarget;
    private ItemStack devouredHead = ItemStack.EMPTY;
    private ItemEntity spatHead;
    private boolean corpseSpawned;
    private Vec3 bloodPool = Vec3.ZERO;

    // atac multiplu
    private final List<LivingEntity> waiting = new ArrayList<>();
    private final List<LivingEntity> group = new ArrayList<>();
    private Vec3 home = Vec3.ZERO;
    private int quarrelStep;
    // duel cu alt Monster Villager
    private UUID rival;
    private int duelTicks;
    private int provoked;
    private UUID provokedBy;

    public StalkerEntity(EntityType<? extends StalkerEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.5D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5D) {
            @Override
            public boolean canUse() { return !isTamed() && super.canUse(); }

            @Override
            public boolean canContinueToUse() { return !isTamed() && super.canContinueToUse(); }
        });
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, 0);
        entityData.define(VICTIM, -1);
        entityData.define(FACING, 0F);
        entityData.define(OWNER, Optional.empty());
        entityData.define(SMILING, false);
        entityData.define(GUARDIAN, false);
        entityData.define(BRUTAL, false);
        entityData.define(MULTI, false);
        entityData.define(EMOTE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PHASE.equals(key)) stateTicks = 0;
        if (EMOTE.equals(key)) emoteTicks = 0;
        if (GUARDIAN.equals(key)) {
            refreshDimensions();
            setMaxUpStep(isGuardian() ? 1.2F : 0.6F);
            morphTicks = 0;
        }
        if (BRUTAL.equals(key)) refreshDimensions();
    }

    public Choreo.Phase phase() { return Choreo.Phase.values()[entityData.get(PHASE)]; }
    public boolean isActive() { return phase() != Choreo.Phase.NONE; }
    public int victimId() { return entityData.get(VICTIM); }
    public float facing() { return entityData.get(FACING); }
    public boolean isTamed() { return entityData.get(OWNER).isPresent(); }
    public UUID ownerId() { return entityData.get(OWNER).orElse(null); }
    public boolean isOwner(Entity e) { return e != null && e.getUUID().equals(ownerId()); }
    public String ownerName() { return ownerName; }
    public boolean isSmiling() { return entityData.get(SMILING); }
    public boolean isGuardian() { return entityData.get(GUARDIAN); }
    public boolean isBrutal() { return entityData.get(BRUTAL); }
    public boolean isMulti() { return entityData.get(MULTI); }
    public int mode() { return mode; }

    public void setMode(int m) {
        mode = Mth.clamp(m, FOLLOW, GUARD);
        getNavigation().stop();
    }

    @Nullable
    public ServerPlayer owner() {
        UUID id = ownerId();
        return id == null || level().getServer() == null ? null : level().getServer().getPlayerList().getPlayer(id);
    }

    /** Timpul animatiei, lin intre tick-uri. */
    public float animTime(float partial) { return Math.max(0F, stateTicks - 1 + partial); }

    private void setPhase(Choreo.Phase next) {
        entityData.set(PHASE, next.ordinal());
        stateTicks = 0;
    }

    public Vec3 forwardVec() {
        float a = facing() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(a), 0, Mth.cos(a));
    }

    private static float yawOf(double dx, double dz) {
        return (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
    }

    /** Pozitia in lume a unui punct {inainte, sus, dreapta} fata de baza data. */
    public Vec3 toWorld(Vec3 base, float[] p) {
        Vec3 f = forwardVec();
        return new Vec3(base.x + f.x * p[0] - f.z * p[2], base.y + p[1], base.z + f.z * p[0] + f.x * p[2]);
    }

    public Vec3 victimCenter() {
        return toWorld(position(), Choreo.point(Choreo.victim(phase(), stateTicks), 0F));
    }

    // ------------------------------------------------------------ imblanzire

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        boolean cursed = player.getItemInHand(hand).is(MonsterMod.CURSED.get());
        if (isActive() || player.isSpectator()) return InteractionResult.PASS;
        if (!cursed && (hand != InteractionHand.MAIN_HAND || !isTamed())) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        ServerPlayer p = (ServerPlayer) player;
        if (isTamed() && !isOwner(p)) {
            p.displayClientMessage(Component.literal("El il are deja de stapan pe " + ownerName + ". Doar " + ownerName + " poate renunta la el.")
                    .withStyle(ChatFormatting.RED), false);
            sound(SoundEvents.VILLAGER_NO, 1F, 0.6F);
            return InteractionResult.CONSUME;
        }
        if (!isTamed()) {
            tame(p);
            if (!p.getAbilities().instabuild) p.getItemInHand(hand).shrink(1);
        } else if (p.isShiftKeyDown()) {
            Pet.open(p, this);
        } else if (isGuardian()) {
            if (p.startRiding(this)) Pet.award(p, "rider");
        } else if (isSmiling()) {
            setGuardian(true);
        } else {
            p.displayClientMessage(Component.literal("Asteapta sa iti zambeasca..."), true);
        }
        return InteractionResult.CONSUME;
    }

    private void tame(ServerPlayer p) {
        ServerLevel level = (ServerLevel) level();
        entityData.set(OWNER, Optional.of(p.getUUID()));
        ownerName = p.getGameProfile().getName();
        mode = FOLLOW;
        giftTimer = 1200;
        targets.clear();
        setHealth(getMaxHealth());
        burst(level, ParticleTypes.SOUL_FIRE_FLAME, position().add(0, 1, 0), 60, 0.6);
        burst(level, ParticleTypes.HEART, position().add(0, 2.1, 0), 14, 0.5);
        burst(level, ParticleTypes.ENCHANT, position().add(0, 1.8, 0), 90, 0.8);
        sound(SoundEvents.EVOKER_PREPARE_SUMMON, 2F, 0.6F);
        sound(SoundEvents.VILLAGER_CELEBRATE, 2F, 0.7F);
        Pet.award(p, "tamed");
        p.sendSystemMessage(Component.literal("Monstrul te considera STAPAN. Apasa G pentru panoul de comanda.")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
    }

    /** Stapanul renunta la el: abia acum il poate imblanzi altcineva. */
    public void untame() {
        abort();
        targets.clear();
        ownerTargets.clear();
        cancelDuel();
        setGuardian(false);
        entityData.set(SMILING, false);
        entityData.set(OWNER, Optional.empty());
        ownerName = "";
        sound(SoundEvents.VILLAGER_NO, 2F, 0.5F);
    }

    public void setGuardian(boolean value) {
        if (value == isGuardian() || level().isClientSide) return;
        if (!value) ejectForMorph();
        entityData.set(GUARDIAN, value);
        ServerLevel level = (ServerLevel) level();
        Vec3 c = position().add(0, 1.4, 0);
        if (isBrutal() && !value) {
            burst(level, RED, c, 180, 0.9);
        } else {
            burst(level, ParticleTypes.TOTEM_OF_UNDYING, c, 180, 0.9);
            burst(level, ParticleTypes.END_ROD, c, 90, 1.2);
            burst(level, CYAN, c, 80, 1.4);
            burst(level, GOLD, c, 80, 1.4);
            level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        }
        if (value) {
            sound(SoundEvents.TOTEM_USE, 1.5F, 1F);
            sound(SoundEvents.ENDER_DRAGON_GROWL, 1.5F, 1.5F);
            sound(SoundEvents.BEACON_ACTIVATE, 2F, 1.2F);
        } else {
            sound(SoundEvents.BEACON_DEACTIVATE, 2F, 1F);
        }
    }

    private void ejectForMorph() {
        if (!isActive()) ejectPassengers();
    }

    // ------------------------------------------------------------ tinte

    public static boolean validTarget(StalkerEntity self, LivingEntity e) {
        if (e == self || !e.isAlive() || e instanceof ArmorStand || self.isOwner(e) || e.isSpectator()) return false;
        // alt Monster Villager e tinta valida, dar nu un prieten al aceluiasi stapan
        return !(e instanceof StalkerEntity other && self.isTamed() && self.ownerId().equals(other.ownerId()));
    }

    /** Ce ataca singur: monstri si Monster Villageri neimblanziti. */
    public static boolean isThreat(StalkerEntity self, LivingEntity e) {
        boolean wild = e instanceof StalkerEntity other && !other.isTamed();
        return (e instanceof Enemy || wild) && validTarget(self, e);
    }

    /** Pune o tinta la coada; executia porneste cand e liber. */
    public boolean command(LivingEntity target) {
        if (!validTarget(this, target) || target.level() != level() || targets.size() >= 512) return false;
        if (target == held || targets.contains(target.getUUID()) || target.getUUID().equals(rival)) return false;
        if (group.contains(target) || waiting.contains(target)) return false;
        targets.add(target.getUUID());
        return true;
    }

    public boolean commandByOwner(LivingEntity target) {
        if (!command(target)) return false;
        ownerTargets.add(target.getUUID());
        return true;
    }

    public void stopAll() {
        targets.clear();
        ownerTargets.clear();
        cancelDuel();
        if (isActive()) abort();
    }

    // ------------------------------------------------------------ animatii si dialog

    private int emoteSeq;
    public int emoteTicks;
    public static final int EMOTE_LENGTH = 60;

    public int emoteId() { return entityData.get(EMOTE) % 100; }

    public void emote(int id) {
        if (isActive() || id < 1 || id > 12) return;
        emoteSeq = (emoteSeq + 1) % 1000;
        entityData.set(EMOTE, emoteSeq * 100 + id);
    }

    private void emoteStep() {
        if (emoteId() == 0) return;
        emoteTicks++;
        if (level().isClientSide) return;
        if (emoteTicks >= EMOTE_LENGTH || isActive()) {
            entityData.set(EMOTE, 0);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        int id = emoteId();
        if (emoteTicks == 1) {
            SoundEvent s = switch (id) {
                case 1, 2, 9 -> SoundEvents.VILLAGER_CELEBRATE;
                case 3, 11 -> SoundEvents.VILLAGER_YES;
                case 4 -> SoundEvents.VILLAGER_NO;
                case 5 -> SoundEvents.WARDEN_ROAR;
                case 6 -> SoundEvents.BEACON_ACTIVATE;
                case 7, 8 -> SoundEvents.ENDERMAN_TELEPORT;
                case 10 -> SoundEvents.ZOMBIE_VILLAGER_CONVERTED;
                default -> SoundEvents.EVOKER_PREPARE_SUMMON;
            };
            sound(s, 1.5F, 1F);
        }
        if (emoteTicks % 5 == 0) {
            ParticleOptions fx = switch (id) {
                case 1 -> ParticleTypes.NOTE;
                case 2 -> ParticleTypes.HAPPY_VILLAGER;
                case 3 -> ParticleTypes.HEART;                          case 4, 5 -> ParticleTypes.ANGRY_VILLAGER;
                case 6 -> ParticleTypes.END_ROD;
                case 7 -> ParticleTypes.PORTAL;                          case 8 -> ParticleTypes.CRIT;
                case 9 -> ParticleTypes.TOTEM_OF_UNDYING;
                case 10 -> ParticleTypes.SMOKE;
                case 11 -> ParticleTypes.ENCHANT;                          default -> ParticleTypes.SOUL_FIRE_FLAME;
            };
            burst(level, fx, position().add(0, 2.2, 0), 8, 0.6);
        }
    }

    private static final String[][] TALK = {
        { // salut
            "Hmm. Ai venit. Te asteptam de trei minute si patru zile.",
            "Salut, stapane. Am pastrat un loc langa composter. Pentru altcineva.",
            "Buna! Azi zambesc doar cu gura.",
            "Ma bucur sa te vad. Cu toti ochii.",
            "Hrmm! Adica: buna ziua.",
            "Stapane! Nu am facut nimic. Inca." },
        { // glume                      "De ce nu joaca golemul de fier ascunselea? Rugineste de emotie.",
            "Am spus o gluma unui creeper. A explodat de ras.",
            "Ce face un schelet la targ? Nimic, n-are stomac pentru asta.",
            "Enderman-ul nu ma place. Zice ca ma uit prea mult la el.",
            "Vand smaralde. Glumeam. Le mananc.",
            "Cum numesti un zombie politicos? Imposibil." },
        { // povesti
            "Odata am fost un satean obisnuit. Cam zece minute.",
            "In pestera de sub sat ceva imi raspundea. Era ecoul. Cred.",
            "Fierarul m-a vazut fara masca. Acum vinde in alta dimensiune.",
            "Am dormit intr-un pat odata. Patul inca tremura.",
            "Clopotul din sat suna singur cand trec eu. Ii place de mine.",
            "Am numarat toate usile din sat. Una lipseste. Nu intreba." },
        { // groaza
            "Ai auzit? Ceva a ras sub podea. Nu eram eu. De data asta.",
            "Nu te uita in spate. Glumesc. Uita-te. Sau nu.",
            "Noaptea iti numar pasii. Azi ai facut 4012.",
            "Torta din stanga ta tocmai a clipit.",
            "Cineva bate din interiorul composterului.",
            "Umbra mea are program separat." },
        { // complimente
            "Ai o casa frumoasa. Patru pereti, foarte curajos.",
            "Lupti bine. Aproape la fel de bine ca o gaina furioasa.",
            "Esti stapanul meu preferat. Si singurul ramas.",
            "Imi place sabia ta. Straluceste cand te sperii.",
            "Ai crescut mult de cand m-ai imblanzit.",
            "Pe tine nu te-as pune in composter. Niciodata." },
        { // sfaturi
            "Nu sapa drept in jos. Nici drept in sus. Sapa cu umilinta.",
            "Pune torte. Eu vad oricum, tu nu.",
            "Tine mereu un bucket de apa la tine.",
            "Daca auzi fas, nu intreba cine e.",
            "Doarme devreme. Phantomii sunt nepoliticosi.",
            "Nu da diamantele tale unui strain. Da-mi-le mie." },
        { // filozofie
            "Daca un bloc cade si nimeni nu il vede, e totusi nisip.",
            "Sunt monstru sau satean? Depinde de pret.",
            "Composterul primeste tot si nu judeca pe nimeni.",
            "Timpul trece. Douazeci de tick-uri pe secunda, fara intoarcere.",
            "Fiecare sat are un secret. Eu sunt al acestuia.",
            "Smaraldul nu aduce fericirea. Aduce carti cu Mending." },
        { // foame
            "Mi-e foame. Nu de paine.",
            "Un morcov ar fi bun. Unul de aur, mai bun.",
            "Am gustat un cartof otravit. Am cerut inca unul.",
            "Supa de ciuperci? Doar daca ciupercile nu tipa.",
            "Tortul e o minciuna. L-am mancat eu.",
            "Fermierul imi arunca paine si fuge. Relatie frumoasa." }
    };

    public void talk(ServerPlayer p, int category) {
        if (category < 0 || category >= TALK.length) return;
        say(p, "Villager", TALK[category][random.nextInt(TALK[category].length)]);
        sound(SoundEvents.VILLAGER_YES, 1F, 0.6F);
    }

    private void nextTarget(ServerLevel level) {
        // 1) un rival are prioritate: duel
        for (UUID uid : new ArrayList<>(targets)) {
            if (level.getEntity(uid) instanceof StalkerEntity other && validTarget(this, other) && distanceTo(other) <= 80) {
                targets.remove(uid);
                startDuel(other);
                return;
            }
        }
        // 2) doua sau mai multe creaturi (fara jucatori): atacul cu 6 maini
        List<LivingEntity> many = new ArrayList<>();
        for (UUID uid : targets) {
            if (level.getEntity(uid) instanceof LivingEntity e && !(e instanceof Player) && !(e instanceof EnderDragon)
                    && validTarget(this, e) && distanceTo(e) <= 190) {
                many.add(e);
            }
        }
        if (many.size() >= 2) {
            for (LivingEntity e : many) targets.remove(e.getUUID());
            startGroup(level, many);
            return;
        }
        // 3) o singura tinta: exact ca inainte
        UUID id = targets.poll();
        if (id == null) return;
        boolean designated = ownerTargets.remove(id);
        if (!(level.getEntity(id) instanceof LivingEntity e) || !validTarget(this, e) || distanceTo(e) > 190) return;
        if (e instanceof EnderDragon) {
            // prea mare pentru composter: il loveste direct
            burst(level, ParticleTypes.EXPLOSION_EMITTER, e.position(), 3, 2);
            burst(level, RED, e.position(), 300, 3);
            sound(SoundEvents.WARDEN_SONIC_BOOM, 4F, 0.7F);
            e.kill();
            return;
        }
        if (isTamed() && designated && e instanceof ServerPlayer) startDesignated(e);
        else start(e);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer p && !p.isSpectator() && p.isAlive()) {
            boolean weaponized = isWeaponAttack(source, p);
            if (isTamed()) {
                // Stalker-ul imblanzit nu isi devoreaza stapanul sau aliatii.
                if (isOwner(p)) {
                    burst((ServerLevel) level(), ParticleTypes.HEART, position().add(0, 2.1, 0), 3, 0.3);
                } else {
                    command(p);
                }
            } else if (!isActive()) {
                start(p, weaponized);
            }
        }
        return false;
    }

    private static boolean isWeaponAttack(DamageSource source, ServerPlayer attacker) {
        return source.getDirectEntity() == attacker
                && attacker.getMainHandItem().getItem() instanceof SwordItem;
    }

    private void start(LivingEntity p) {
        start(p, false);
    }

    private void startDesignated(LivingEntity p) {
        start(p, false);
        ownerDesignatedTarget = p instanceof ServerPlayer;
    }

    private void start(LivingEntity p, boolean weaponized) {
        ownerDesignatedTarget = false;
        ServerLevel level = (ServerLevel) level();
        entityData.set(BRUTAL, weaponized);
        refreshDimensions();
        if (isGuardian()) setGuardian(false);
        ejectPassengers();
        p.stopRiding();
        p.ejectPassengers();
        double dx = getX() - p.getX();
        double dz = getZ() - p.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.01) { dx = 0; dz = 1; len = 1; }
        dx /= len;
        dz /= len;
        getNavigation().stop();
        teleportTo(p.getX() + dx * 2.2, p.getY(), p.getZ() + dz * 2.2);
        entityData.set(FACING, yawOf(-dx, -dz));
        entityData.set(VICTIM, p.getId());
        entityData.set(SMILING, false);
        held = p;
        freeze(p, true);
        if (weaponized) p.startRiding(this, true);
        setPhase(weaponized ? Choreo.Phase.WEAPON_TRANSFORM : Choreo.Phase.TRANSFORM);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 10, false, false));
        burst(level, RED, position().add(0, 1.4, 0), 30, 0.3);
        sound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.5F, 0.5F);
        sound(SoundEvents.WARDEN_HEARTBEAT, 3F, 1F);
    }

    // ------------------------------------------------------------ duel cu un rival

    private void startDuel(StalkerEntity other) {
        rival = other.getUUID();
        duelTicks = 0;
        if (isGuardian()) setGuardian(false);
        ejectPassengers();
    }

    private void cancelDuel() {
        if (rival != null && level() instanceof ServerLevel level && level.getEntity(rival) instanceof StalkerEntity other) {
            other.provoked = 0;
        }
        rival = null;
        duelTicks = 0;
    }

    private void duel(ServerLevel level) {
        if (!(level.getEntity(rival) instanceof StalkerEntity other) || !validTarget(this, other) || distanceTo(other) > 96) {
            cancelDuel();
            return;
        }
        ServerPlayer o = owner();
        if (o == null || o.level() != level || !o.isAlive() || o.isSpectator()) {
            cancelDuel();
            start(other);
            return;
        }
        duelTicks++;
        entityData.set(SMILING, false);
        getLookControl().setLookAt(other, 60F, 60F);
        if (duelTicks == 1) {
            Pet.tell(o, Component.literal("Te vad, impostorule. Vin dupa tine."));
            sound(SoundEvents.WARDEN_HEARTBEAT, 3F, 1F);
        }
        if (duelTicks < 45 && duelTicks % 5 == 1) getNavigation().moveTo(other, 0.7D);
        if (duelTicks == 20) {
            if (other.isActive()) other.abort();
            other.provoked = 100;
            other.provokedBy = o.getUUID();
            other.sound(SoundEvents.WARDEN_ANGRY, 3F, 1.3F);
            say(o, "Monster Villager rival", "Vii dupa MINE?! Atunci il iau pe stapanul tau!");
        }
        if (duelTicks == 45) {
            // se teleporteaza instant intre stapan si rival
            Vec3 dir = other.position().subtract(o.position());
            dir = new Vec3(dir.x, 0, dir.z);
            dir = dir.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : dir.normalize();
            Vec3 spot = o.position().add(dir.scale(Math.min(1.6, o.distanceTo(other) * 0.5)));
            burst(level, ParticleTypes.PORTAL, position().add(0, 1, 0), 60, 0.4);
            getNavigation().stop();
            teleportTo(spot.x, spot.y, spot.z);
            setYRot(yawOf(dir.x, dir.z));
            yBodyRot = yHeadRot = getYRot();
            burst(level, RED, spot.add(0, 1.4, 0), 120, 0.7);
            sound(SoundEvents.ENDERMAN_TELEPORT, 3F, 0.6F);
            sound(SoundEvents.WARDEN_ROAR, 3F, 1F);
            Pet.tell(o, Component.literal("PE STAPANUL MEU?! Ai facut CEA MAI MARE greseala din viata ta!"));
        }
        if (duelTicks >= 65) {
            rival = null;
            duelTicks = 0;
            other.provoked = 0;
            if (other.isActive()) other.abort();
            start(other);
        }
    }

    /** Rivalul enervat se repede spre stapanul celuilalt. */
    private void rage(ServerLevel level) {
        provoked--;
        Player target = provokedBy == null ? null : level.getPlayerByUUID(provokedBy);
        if (target == null) {
            provoked = 0;
            return;
        }
        getLookControl().setLookAt(target, 60F, 60F);
        if (distanceTo(target) > 2) {
            if (tickCount % 5 == 0) getNavigation().moveTo(target, 0.75D);
        } else {
            getNavigation().stop();
        }
        if (tickCount % 4 == 0) burst(level, ParticleTypes.ANGRY_VILLAGER, position().add(0, 2.2, 0), 2, 0.3);
    }

    // ------------------------------------------------------------ atacul cu 6 maini

    private void startGroup(ServerLevel level, List<LivingEntity> list) {
        if (isGuardian()) setGuardian(false);
        ejectPassengers();
        getNavigation().stop();
        waiting.clear();
        group.clear();
        waiting.addAll(list);
        for (LivingEntity e : waiting) freeze(e, true);
        home = position();
        quarrelStep = 0;
        LivingEntity first = waiting.get(0);
        entityData.set(MULTI, true);
        entityData.set(FACING, yawOf(first.getX() - getX(), first.getZ() - getZ()));
        entityData.set(VICTIM, first.getId());
        entityData.set(SMILING, false);
        held = first;
        setPhase(Choreo.Phase.TRANSFORM);
        sound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.5F, 0.4F);
        sound(SoundEvents.WARDEN_HEARTBEAT, 3F, 1F);
    }

    /** Actualizeaza grupul. Intoarce true daca tick-ul s-a terminat aici. */
    private boolean tickGroup(ServerLevel level) {
        waiting.removeIf(e -> lost(level, e));
        group.removeIf(e -> lost(level, e));
        if (waiting.isEmpty() && group.isEmpty()) {
            abort();
            return true;
        }
        held = group.isEmpty() ? waiting.get(0) : group.get(0);
        entityData.set(VICTIM, held.getId());
        if (phase() == Choreo.Phase.TRANSFORM) {
            transform(level, stateTicks);
            if (stateTicks >= Choreo.Phase.TRANSFORM.length) setPhase(Choreo.Phase.COLLECT);
            return true;
        }
        for (LivingEntity e : group) {
            if (e.getVehicle() != this) e.startRiding(this, true);
        }
        if (phase() == Choreo.Phase.COLLECT) {
            collect(level);
            return true;
        }
        quarrel();
        return false;
    }

    private boolean lost(ServerLevel level, LivingEntity e) {
        boolean gone = !e.isAlive() || e.isRemoved() || e.level() != level;
        if (gone) freeze(e, false);
        return gone;
    }

    /** Sare de la o tinta la alta, apoi se intoarce cu toate. */
    private void collect(ServerLevel level) {
        if (stateTicks % 6 != 3) return;
        ServerPlayer o = owner();
        if (!waiting.isEmpty()) {
            LivingEntity e = waiting.remove(0);
            Vec3 away = position().subtract(e.position());
            away = new Vec3(away.x, 0, away.z);
            away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            burst(level, ParticleTypes.PORTAL, position().add(0, 1, 0), 30, 0.4);
            teleportTo(e.getX() + away.x * 1.4, e.getY(), e.getZ() + away.z * 1.4);
            entityData.set(FACING, yawOf(-away.x, -away.z));
            e.stopRiding();
            e.ejectPassengers();
            e.startRiding(this, true);
            group.add(e);
            burst(level, RED, position().add(0, 2, 0), 25, 0.6);
            sound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.8F);
            sound(SoundEvents.WARDEN_ATTACK_IMPACT, 2F, 0.8F);
            return;
        }
        if (o != null && o.level() == level && o.isAlive()) {
            teleportNear(o);
            entityData.set(FACING, yawOf(getX() - o.getX(), getZ() - o.getZ()));
        } else {
            teleportTo(home.x, home.y, home.z);
        }
        sound(SoundEvents.WARDEN_ROAR, 3F, 0.7F);
        setPhase(Choreo.Phase.SLAM);
    }

    /** Pozitia mainii (0..5): {inainte, sus, dreapta}. In composter se strang. */
    public float[] handSlot(int hand) {
        Choreo.Phase ph = phase();
        boolean inBin = ph == Choreo.Phase.TRIES || ph == Choreo.Phase.PUNCH1 || ph == Choreo.Phase.PUNCH2;
        int row = hand / 2;
        float side = hand % 2 == 0 ? 1F : -1F;
        return new float[]{0F, row * (inBin ? 0.12F : 0.45F), side * (inBin ? 0.1F + row * 0.1F : 0.7F + row * 0.45F)};
    }

    /** Cat e deplasata o victima fata de pozitia normala (zero la atacul simplu). */
    public Vec3 groupOffset(Entity victim) {
        int i = getPassengers().indexOf(victim);
        if (!isMulti() || i < 0) return Vec3.ZERO;
        float[] slot = handSlot(i % 6);
        slot[1] += (i / 6) * 0.2F;
        return toWorld(Vec3.ZERO, slot);
    }

    private void say(ServerPlayer o, String who, String text) {
        Component line = Component.literal("<" + who + "> ").withStyle(ChatFormatting.RED)
                .append(Component.literal(text).withStyle(ChatFormatting.WHITE));
        Net.send(o, new Net.LogMsg(line));
        o.sendSystemMessage(line);
    }

    private static final String[][] QUARREL = {
            {"Toata lumea in composter. ACUM.", "Lasa-ma jos, ciudatule cu sase maini!"},
            {"Ati indraznit sa va apropiati de stapanul meu?", "Doar ne uitam la el!"},
            {"Uitatul costa. Platiti in pumni.", "Am sa te reclam la golemul de fier!"},
            {"Golemul imi e dator. Urmatorul!", "Nu incapem toti acolo!"},
            {"Ba incapeti. Va indes eu.", "Au! Ala era capul meu!"},
            {"Mai comentati?", "Da! Ai maini prea multe!"},
            {"Am cate una pentru fiecare.", "Bine, bine, ne cerem scuze!"},
            {"Scuzele se primesc ca ingrasamant.", "NUUU!"}
                    , {"Cine a zis ca am prea multe maini?", "Vecinul! A fost vecinul!"},
                    {"Vecinul e deja sub tine.", "Salut..."},
                    {"Stati cuminti, se framanta compostul.", "Vreau la mama golem!"},
                    {"Mama golem nu raspunde la apeluri.", "Atunci lasa un mesaj!"},
                    {"Mesajul e: PUMN.", "Ce mesaj scurt!"},
                    {"Aveti ceva de declarat?", "Ca miroase urat aici!"}
    };

    private void quarrel() {
        ServerPlayer o = owner();
        if (o == null || group.isEmpty()) return;
        Choreo.Phase ph = phase();
        int t = stateTicks;
        boolean now = switch (ph) {
            case SLAM -> t == 2 || t == 40;
            case REGRAB -> t == 10;
            case DRAG -> t % 40 == 15;
            case TRIES -> t == 12 || t == 40;
            case PUNCH1 -> t == Choreo.HIT1;
            case PUNCH2 -> t == Choreo.HIT2;
            default -> false;
        };
        if (!now) return;
        String[] line = QUARREL[quarrelStep++ % QUARREL.length];
        Pet.tell(o, Component.literal(line[0]));
        say(o, group.get(random.nextInt(group.size())).getName().getString(), line[1]);
    }

    /** Opreste AI-ul unui mob prins; marcajul permite repararea dupa o repornire. */
    private static void freeze(LivingEntity e, boolean on) {
        if (!(e instanceof Mob m)) return;
        CompoundTag data = m.getPersistentData();
        if (on) {
            if (!m.isNoAi()) {
                m.setNoAi(true);
                data.putBoolean("mv_frozen", true);
            }
        } else if (data.getBoolean("mv_frozen")) {
            m.setNoAi(false);
            data.remove("mv_frozen");
        }
    }

    private void release() {
        releasing = true;
        ejectPassengers();
        releasing = false;
        if (held != null) {
            freeze(held, false);
            held = null;
        }
        for (LivingEntity e : group) freeze(e, false);
        for (LivingEntity e : waiting) freeze(e, false);
        group.clear();
        waiting.clear();
    }

    private void restoreBin() {
        if (bin != null && binOriginal != null && level().getBlockState(bin).is(Blocks.COMPOSTER)) {
            level().setBlockAndUpdate(bin, binOriginal);
        }
        bin = null;
        binOriginal = null;
    }

    public void abort() {                  release();
        restoreBin();
        entityData.set(VICTIM, -1);                  entityData.set(MULTI, false);
        entityData.set(BRUTAL, false);
        refreshDimensions();
        ownerDesignatedTarget = false;                  devouredHead = ItemStack.EMPTY;
        bloodPool = Vec3.ZERO;
        if (spatHead != null && spatHead.isAlive()) spatHead.discard();
        spatHead = null;
        corpseSpawned = false;
        setPhase(Choreo.Phase.NONE);
        noPhysics = false;
        setNoGravity(false);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && isActive()) {
            release();
            restoreBin();
        }
        super.remove(reason);
    }

    @Override
    public void tick() {
        noPhysics = isActive();
        super.tick();
        if (morphTicks < MORPH_TICKS) morphTicks++;
        if (!level().isClientSide) setNoGravity(isActive() || getControllingPassenger() != null);
        if (!isActive()) {
            if (!level().isClientSide) {
                if (bin != null) restoreBin();
                if (isTamed() && isAlive() && tickCount % 20 == 0) {
                    ((ServerLevel) level()).getChunkSource().addRegionTicket(PET_TICKET, chunkPosition(), 2, chunkPosition());
                }
            }
            return;
        }
        stateTicks++;
        float yaw = facing();
        setYRot(yaw);
        yBodyRot = yaw;
        yBodyRotO = yaw;
        yHeadRot = yaw;
        yHeadRotO = yaw;
        setXRot(0);
        if (!level().isClientSide) sequence((ServerLevel) level());
    }
    private void sequence(ServerLevel level) {
        Choreo.Phase phase = phase();
        int t = stateTicks;
        if (phase == Choreo.Phase.WEAPON_TRANSFORM || phase == Choreo.Phase.DEVOUR_GRAB
                || phase == Choreo.Phase.DEVOUR || phase == Choreo.Phase.SPIT) {
            weaponSequence(level, phase, t);
            return;
        }
        if (phase == Choreo.Phase.AFTER) {
            if (isBrutal()) {
                if (t % 4 == 0 && t < 56) bloodPool(level);
                if (t == 24) sound(SoundEvents.WARDEN_ROAR, 3F, 0.6F);
                if (t == 35 && spatHead != null && spatHead.isAlive()) {
                    spatHead.discard();
                    spatHead = null;
                }
                if (t >= phase.length) {
                    Entity victim = level.getEntity(victimId());
                    if (victim instanceof ServerPlayer player && player.isAlive()) {
                        DamageSource source = new DamageSource(level.registryAccess()
                                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(COMPOST_DAMAGE), this);
                        player.invulnerableTime = 0;
                        player.hurt(source, Float.MAX_VALUE);
                        if (player.isAlive()) player.kill();
                    }
                    abort();
                }
            } else {
                if (t == 24) sound(SoundEvents.WARDEN_ROAR, 3F, 0.6F);
                if (t >= phase.length) abort();
            }
            return;
        }
        if (isMulti() && tickGroup(level)) return;
        Entity entity = level.getEntity(victimId());
        if (!(entity instanceof LivingEntity p) || !p.isAlive() || p.level() != level
                || (p instanceof ServerPlayer sp && sp.hasDisconnected())) {
            abort();
            return;
        }
        if (phase.ordinal() > Choreo.Phase.GRAB.ordinal() || (phase == Choreo.Phase.GRAB && t >= 14)) {
            if (p.getVehicle() != this) p.startRiding(this, true);
        }
        switch (phase) {
            case TRANSFORM -> {
                transform(level, t);
                if (ownerDesignatedTarget && t == 1) victimSay(p, "Te-a ales stapanul meu. Nu mai esti o tinta, esti deja prins.");
                if (ownerDesignatedTarget && t == 28) victimSay(p, "Poti incerca sa fugi. Eu am tot timpul din lume.");
            }
            case GRAB -> {
                if (t == 14) {
                    p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    sound(SoundEvents.WARDEN_ATTACK_IMPACT, 2F, 0.7F);
                }
                if (t == 30) sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2F, 0.5F);
            }
            case SLAM -> {
                if (t == Choreo.SLAM1 - 5 || t == Choreo.SLAM2 - 5) sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2F, 0.4F);
            }
            case REGRAB -> {
                if (t == 1 && !planDrag(level)) {
                    abort();
                    return;
                }
                entityData.set(FACING, Mth.rotLerp(Choreo.key(t, 4, 0F, 28, 1F), turnFrom, turnTo));
            }
            case DRAG -> drag(level, t);
            case TRIES -> {
                if (t % 8 == 0) sound(SoundEvents.PLAYER_HURT, 1F, 1.2F);
            }
            case PUNCH1, PUNCH2 -> {
                int at = phase == Choreo.Phase.PUNCH1 ? Choreo.HIT1 : Choreo.HIT2;
                if (t == 4) sound(SoundEvents.WARDEN_SONIC_CHARGE, 2F, 1.8F);
                if (t == at - 3) sound(SoundEvents.PLAYER_ATTACK_SWEEP, 3F, 0.4F);
                if (phase == Choreo.Phase.PUNCH2 && t == Choreo.GONE) {
                    level.setBlockAndUpdate(bin, Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, 6));
                    burst(level, ParticleTypes.COMPOSTER, top(), 60, 0.4);
                    sound(SoundEvents.COMPOSTER_READY, 3F, 0.8F);
                }
            }
            default -> { }
        }
        float force = Choreo.hit(phase, t);
        if (force > 0F) {
            strike(level, p, phase, force);
            // pumnii lovesc toate victimele in acelasi timp
            if (isMulti()) {
                for (LivingEntity e : group) {
                    if (e == p) continue;
                    e.setHealth(Math.min(e.getHealth(), Math.max(1F, e.getHealth() - 2F)));
                    level.broadcastDamageEvent(e, level.damageSources().generic());
                    burst(level, RED, (phase == Choreo.Phase.SLAM ? victimCenter() : top()).add(groupOffset(e)), 12, 0.3);
                }
            }
        }
        if (phase == Choreo.Phase.PUNCH2 && t >= phase.length) {
            finish(level, p);
        } else if (phase == Choreo.Phase.DRAG) {
            if (t >= dragLength) setPhase(Choreo.Phase.LIFT);
        } else if (t >= phase.length) {
            setPhase(Choreo.Phase.values()[phase.ordinal() + 1]);
        }
    }

    private void weaponSequence(ServerLevel level, Choreo.Phase phase, int t) {
        Entity entity = level.getEntity(victimId());
        if (phase == Choreo.Phase.SPIT) {
            if (t == 7) spitHead(level);
            if (t >= phase.length) setPhase(Choreo.Phase.AFTER);
            return;
        }
        if (!(entity instanceof LivingEntity victim) || !victim.isAlive() || victim.level() != level
                || (victim instanceof ServerPlayer sp && sp.hasDisconnected())) {
            abort();
            return;
        }
        if (phase == Choreo.Phase.WEAPON_TRANSFORM) {
            brutalTransform(level, t);
            if (t == 1) victimSay(victim, "Ai ales arma. Acum o sa afli cat de putin te ajuta.");
            if (t == 16) victimSay(victim, "Nu te mai zbate. Aud fiecare bataie a inimii tale.");
            if (t == 30) victimSay(victim, "Uita-te bine la mine. Asta e ultima ta sansa sa fugi.");
            if (t >= phase.length) setPhase(Choreo.Phase.DEVOUR_GRAB);
            return;
        }
        if (phase == Choreo.Phase.DEVOUR_GRAB) {
            if (victim.getVehicle() != this) victim.startRiding(this, true);
            if (t == 2) victimSay(victim, "Te-am prins. Nu exista niciun loc in care sa te ascunzi acum.");
            if (t == 17) victimSay(victim, "Poti sa strigi. Satul nu te mai aude.");
            if (t % 5 == 0) burst(level, RED, position().add(0, 1.8, 0), 10, 0.45);
            if (t >= phase.length) setPhase(Choreo.Phase.DEVOUR);
            return;
        }
        if (phase == Choreo.Phase.DEVOUR) {
            if (victim.getVehicle() != this) victim.startRiding(this, true);
            if (t == 3) victimSay(victim, "O sa te inghit de viu. Vreau sa simti fiecare secunda.");
            if (t == 24) victimSay(victim, "Nu mai ai putere sa te zbati. Simt cum te misti tot mai greu.");
            if (t == 52) victimSay(victim, "Ultima privire. Apoi nu mai ramane nimic din tine.");
            if (t % 3 == 0) burst(level, RED, position().add(forwardVec().scale(0.65)).add(0, 2.0, 0), 18, 0.34);
            if (t == 38) sound(SoundEvents.PLAYER_HURT, 2F, 0.55F);
            if (t == 58) sound(SoundEvents.WARDEN_ATTACK_IMPACT, 2.5F, 0.45F);
            if (t >= phase.length) {
                devouredHead = playerHead(victim);
                victimSay(victim, "Prea tarziu. Nu mai poti scapa.");
                setPhase(Choreo.Phase.SPIT);
            }
        }
    }

    private void victimSay(LivingEntity victim, String line) {
        if (victim instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.literal("<Monster Villager> ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                    .append(Component.literal(line).withStyle(ChatFormatting.RED)));
        }
    }

    private ItemStack playerHead(LivingEntity victim) {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        if (victim instanceof ServerPlayer player) {
            CompoundTag owner = NbtUtils.writeGameProfile(new CompoundTag(), player.getGameProfile());
            head.getOrCreateTag().put("SkullOwner", owner);
        } else {
            head.setHoverName(victim.getDisplayName().copy());
        }
        return head;
    }

    private void spitHead(ServerLevel level) {
        Vec3 mouth = position().add(forwardVec().scale(0.9)).add(0, 2.3, 0);
        if (!devouredHead.isEmpty()) {
            Vec3 velocity = forwardVec().scale(0.22).add(0, 0.18, 0);
            ItemEntity head = new ItemEntity(level, mouth.x, mouth.y, mouth.z, devouredHead.copy());
            head.setDeltaMovement(velocity);
            head.setPickUpDelay(40);
            level.addFreshEntity(head);
            spatHead = head;
            devouredHead = ItemStack.EMPTY;
        }
        bloodPool = position().add(forwardVec().scale(2.6));
        Entity victim = level.getEntity(victimId());
        if (!corpseSpawned && victim instanceof ServerPlayer player) {
            spawnCorpse(level, player);
            corpseSpawned = true;
        }
        burst(level, RED, mouth, 150, 0.8);
        sound(SoundEvents.WARDEN_ATTACK_IMPACT, 3F, 0.55F);
        sound(SoundEvents.PLAYER_HURT, 2F, 0.55F);
    }

    private static ItemStack fleshArmor(ItemStack worn, ItemStack fallback) {
        if (!worn.isEmpty()) return worn.copy();
        ItemStack flesh = fallback.copy();
        if (flesh.getItem() instanceof net.minecraft.world.item.DyeableLeatherItem dyeable) dyeable.setColor(flesh, 0xB88970);
        return flesh;
    }

    private void spawnCorpse(ServerLevel level, ServerPlayer player) {
        Vec3 origin = bloodPool == Vec3.ZERO ? position().add(forwardVec().scale(2.6)) : bloodPool;
        BlockPos support = BlockPos.containing(origin);
        int searched = 0;
        while (support.getY() > level.getMinBuildHeight() + 1 && searched++ < 48
                && level.getBlockState(support).getCollisionShape(level, support).isEmpty()) {
            support = support.below();
        }
        BlockPos feet = support.above();
        ArmorStand corpse = new ArmorStand(level, feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
        corpse.setYRot(facing());
        corpse.setNoGravity(true);
        corpse.setInvulnerable(true);
        corpse.setSilent(true);
        corpse.setNoBasePlate(true);
        corpse.setShowArms(true);
        corpse.setCustomNameVisible(false);
        corpse.setCustomName(net.minecraft.network.chat.Component.literal("monstervillager_corpse"));
        corpse.setBodyPose(new Rotations(90F, 0F, 0F));
        corpse.setHeadPose(new Rotations(78F, 0F, 0F));
        corpse.setLeftArmPose(new Rotations(155F, 0F, 28F));
        corpse.setRightArmPose(new Rotations(142F, 0F, -34F));
        corpse.setLeftLegPose(new Rotations(-82F, 0F, -12F));
        corpse.setRightLegPose(new Rotations(-112F, 0F, 16F));
        corpse.setItemSlot(EquipmentSlot.HEAD, playerHead(player));
        corpse.setItemSlot(EquipmentSlot.CHEST, fleshArmor(player.getItemBySlot(EquipmentSlot.CHEST), new ItemStack(Items.LEATHER_CHESTPLATE)));
        corpse.setItemSlot(EquipmentSlot.LEGS, fleshArmor(player.getItemBySlot(EquipmentSlot.LEGS), new ItemStack(Items.LEATHER_LEGGINGS)));
        corpse.setItemSlot(EquipmentSlot.FEET, player.getItemBySlot(EquipmentSlot.FEET).copy());
        corpse.getPersistentData().putBoolean("monstervillager_corpse", true);
        level.addFreshEntity(corpse);

        BlockState stain = Blocks.REDSTONE_WIRE.defaultBlockState();
        int[][] splatter = {{0,0},{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,-1},{2,0},{-2,0},{0,2},{0,-2},{2,1},{-2,-1},{1,-2},{-1,2},{2,-1},{-2,1}};
        for (int[] offset : splatter) {
            BlockPos stainPos = support.offset(offset[0], 0, offset[1]).above();
            if (level.getBlockState(stainPos).isAir() && stain.canSurvive(level, stainPos)) {
                level.setBlockAndUpdate(stainPos, stain);
            }
        }
        bloodPool = new Vec3(feet.getX() + 0.5D, feet.getY() + 0.08D, feet.getZ() + 0.5D);
        burst(level, RED, bloodPool.add(0, 0.1, 0), 260, 0.9);
        spawnRemains(level, bloodPool, Items.ROTTEN_FLESH, 2);
        spawnRemains(level, bloodPool, Items.BONE, 1);
    }

    private void spawnRemains(ServerLevel level, Vec3 origin, net.minecraft.world.item.Item item, int count) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / Math.max(1, count);
            ItemEntity remains = new ItemEntity(level, origin.x + Math.cos(angle) * 0.65D,
                    origin.y + 0.12D, origin.z + Math.sin(angle) * 0.65D, new ItemStack(item));
            remains.setDeltaMovement(Math.cos(angle) * 0.025D, 0.035D, Math.sin(angle) * 0.025D);
            remains.setPickUpDelay(100);
            remains.setExtendedLifetime();
            level.addFreshEntity(remains);
        }
    }

    private void bloodPool(ServerLevel level) {
        for (int i = 0; i < 16; i++) {
            double angle = (Math.PI * 2.0 * i) / 16.0;
            double x = bloodPool.x + Math.cos(angle) * 0.8;
            double z = bloodPool.z + Math.sin(angle) * 0.8;
            level.sendParticles(RED, x, bloodPool.y + 0.08, z, 3, 0.12, 0.025, 0.12, 0.005);
        }
        level.sendParticles(RED, bloodPool.x, bloodPool.y + 0.12, bloodPool.z, 10, 0.35, 0.04, 0.35, 0.005);
    }

    private void brutalTransform(ServerLevel level, int t) {
        if (t == 8 || t == 14 || t == 20 || t == 28) sound(SoundEvents.BONE_BLOCK_BREAK, 2F, 0.5F);
        if (t % 3 == 0 && t < Choreo.APPEAR) burst(level, RED, position().add(0, 1.4, 0), 18, 0.45);
        if (t == Choreo.APPEAR) {
            sound(SoundEvents.WARDEN_EMERGE, 2F, 1.4F);
            burst(level, RED, position().add(0, 1.8, 0), 220, 1.0);
        }
        if (t > Choreo.APPEAR && t % 4 == 0) burst(level, RED, position().add(0, 2.0, 0), 12, 0.35);
        if (t == 36) sound(SoundEvents.WARDEN_ROAR, 3F, 0.8F);
    }

    private void transform(ServerLevel level, int t) {
        if (t == 8 || t == 14 || t == 20 || t == 28) sound(SoundEvents.BONE_BLOCK_BREAK, 2F, 0.5F);
        if (t < Choreo.APPEAR && t % 3 == 0) {
            burst(level, ParticleTypes.LARGE_SMOKE, position().add(0, 1, 0), 8, 0.4);
        }
        if (t == Choreo.APPEAR) {
            sound(SoundEvents.WARDEN_EMERGE, 2F, 1.4F);
            burst(level, ParticleTypes.SQUID_INK, position().add(0, 1.5, 0), 60, 0.7);
            burst(level, RED, position().add(0, 1.5, 0), 80, 0.8);
        }
        if (t == 36) sound(SoundEvents.WARDEN_ROAR, 3F, 0.8F);
    }

    private void burst(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread) {
        level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, 0.15);
    }

    private void ground(ServerLevel level, Vec3 at, int count) {
        BlockState state = level.getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z));
        if (!state.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, getY() + 0.1, at.z, count, 0.5, 0.05, 0.5, 0.15);
        }
    }

    private Vec3 top() {
        return Vec3.atCenterOf(bin).add(0, 0.7, 0);
    }

    /** Efectele unei lovituri: particule rosii, sunet, tresarire. */
    private void strike(ServerLevel level, LivingEntity p, Choreo.Phase phase, float force) {
        boolean slam = phase == Choreo.Phase.SLAM;
        Vec3 at = slam ? victimCenter() : top();
        burst(level, RED, at, (int) (35 * force), 0.45);
        burst(level, ParticleTypes.DAMAGE_INDICATOR, at, (int) (8 * force), 0.3);
        burst(level, ParticleTypes.CRIT, at, (int) (14 * force), 0.4);
        if (slam) {
            ground(level, at, 90);
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, getY() + 0.3, at.z, 2, 0.4, 0.1, 0.4, 0);
            sound(SoundEvents.GENERIC_EXPLODE, 1F, 1.5F);
            sound(SoundEvents.PLAYER_BIG_FALL, 2F, 0.6F);
        } else {
            burst(level, ParticleTypes.COMPOSTER, at, 25, 0.4);
            sound(SoundEvents.COMPOSTER_FILL_SUCCESS, 3F, 0.7F);
            if (force > 1.5F) {
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
                sound(SoundEvents.GENERIC_EXPLODE, 2F, 1.2F);
                sound(SoundEvents.PLAYER_ATTACK_CRIT, 3F, 0.5F);
            } else {
                sound(SoundEvents.PLAYER_ATTACK_STRONG, 3F, 0.6F);
            }
        }
        if (p instanceof ServerPlayer sp) {
            if (!sp.getAbilities().invulnerable) p.setHealth(Math.max(2F, p.getHealth() - 2F));
            sp.connection.send(new ClientboundHurtAnimationPacket(sp));
        } else {
            p.setHealth(Math.min(p.getHealth(), Math.max(1F, p.getHealth() - 2F)));
            level.broadcastDamageEvent(p, level.damageSources().generic());
        }
    }

    private boolean freeSpot(ServerLevel level, BlockPos pos) {
        if (pos.getY() <= level.getMinBuildHeight()
                || pos.getY() + 2 >= level.getMaxBuildHeight()
                || !level.hasChunkAt(pos)) {
            return false;
        }
        BlockPos above = pos.above();
        BlockPos aboveTwo = pos.above(2);
        BlockPos below = pos.below();
        return level.getBlockState(pos).canBeReplaced()
                && level.getBlockState(above).canBeReplaced()
                && level.getBlockState(aboveTwo).canBeReplaced()
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    private BlockPos findBin(ServerLevel level) {
        BlockPos origin = blockPosition();
        BlockPos best = null;
        double bestDistance = 20.5 * 20.5;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-20, -5, -20), origin.offset(20, 5, 20))) {
            double d = pos.distSqr(origin);
            if (d < bestDistance && level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.COMPOSTER)
                    && level.getBlockState(pos.above()).canBeReplaced()) {
                best = pos.immutable();
                bestDistance = d;
            }
        }
        return best;
    }

    private BlockPos newBinSpot(ServerLevel level) {
        float base = facing() + 180F;
        for (int distance = 15; distance >= 3; distance -= 2) {
            for (int i = 0; i < 16; i++) {
                float a = (base + i * 22.5F) * Mth.DEG_TO_RAD;
                int x = Mth.floor(getX() - Mth.sin(a) * distance);
                int z = Mth.floor(getZ() + Mth.cos(a) * distance);
                for (int dy = 6; dy >= -6; dy--) {
                    BlockPos pos = new BlockPos(x, Mth.floor(getY()) + dy, z);
                    if (freeSpot(level, pos)) return pos;
                }
            }
        }
        return null;
    }

    private boolean planDrag(ServerLevel level) {
        bin = findBin(level);
        if (bin != null) {
            binOriginal = level.getBlockState(bin);
            level.setBlockAndUpdate(bin, Blocks.COMPOSTER.defaultBlockState());
        } else {
            bin = newBinSpot(level);
            if (bin == null) return false;
            binOriginal = level.getBlockState(bin);
            if (!binOriginal.canBeReplaced()) {
                bin = null;
                binOriginal = null;
                return false;
            }
            level.setBlockAndUpdate(bin, Blocks.COMPOSTER.defaultBlockState());
            if (!level.getBlockState(bin).is(Blocks.COMPOSTER)) {
                bin = null;
                binOriginal = null;
                return false;
            }
            Vec3 c = Vec3.atCenterOf(bin);
            burst(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, c, 20, 0.4);
            burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), c, 120, 0.7);
            level.playSound(null, bin, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 3F, 0.6F);
        }
        double tx = bin.getX() + 0.5, tz = bin.getZ() + 0.5;
        double dx = tx - getX(), dz = tz - getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.01) { dx = 1; dz = 0; len = 1; }
        dx /= len;
        dz /= len;
        dragFrom = position();
        dragTo = new Vec3(tx - dx * Choreo.BIN, bin.getY(), tz - dz * Choreo.BIN);
        dragLength = Math.max(20, (int) (dragFrom.distanceTo(dragTo) / 0.17));
        turnFrom = facing();
        turnTo = yawOf(dx, dz);
        return true;
    }

    private void drag(ServerLevel level, int t) {
        float k = Mth.clamp(t / (float) dragLength, 0F, 1F);
        Vec3 at = dragFrom.lerp(dragTo, k);
        double y = at.y;
        if (k < 1F) {
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos below = BlockPos.containing(at.x, at.y + dy - 1, at.z);
                if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                        && level.getBlockState(below.above()).canBeReplaced()) {
                    y = below.getY() + 1;
                    break;
                }
            }
        }
        setPos(at.x, y, at.z);
        if (t % 2 == 0) ground(level, victimCenter(), 10);
        if (t % 4 == 0) burst(level, RED, victimCenter(), 2, 0.2);
        if (t % 8 == 0) sound(SoundEvents.GRAVEL_STEP, 2F, 0.6F);
        if (t % 30 == 15) sound(SoundEvents.PLAYER_HURT, 1F, 1.3F);
    }

    private void finish(ServerLevel level, LivingEntity p) {
        Vec3 spot = position().add(forwardVec().scale(2.9));
        List<LivingEntity> others = new ArrayList<>(group);
        others.remove(p);
        release();
        p.teleportTo(spot.x, getY() + 0.1, spot.z);
        setPhase(Choreo.Phase.AFTER);
        DamageSource source = new DamageSource(level.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(COMPOST_DAMAGE), this);
        p.invulnerableTime = 0;
        p.hurt(source, Float.MAX_VALUE);
        if (p.isAlive() && !(p instanceof Player)) p.kill();
        for (LivingEntity e : others) {
            e.teleportTo(spot.x, getY() + 0.1, spot.z);
            e.invulnerableTime = 0;
            e.hurt(source, Float.MAX_VALUE);
            if (e.isAlive()) e.kill();
        }
        ServerPlayer o = owner();
        if (isMulti() && o != null) Pet.tell(o, Component.literal("Gata. Toti compost. Cine mai vrea sa se certe cu mine?"));
    }

    public void sound(SoundEvent s, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, volume, pitch);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (bin != null && binOriginal != null) {
            tag.put("BinPos", NbtUtils.writeBlockPos(bin));
            tag.put("BinState", NbtUtils.writeBlockState(binOriginal));
        }
        if (isTamed()) {
            tag.putUUID("Stapan", ownerId());
            tag.putString("StapanNume", ownerName);
            tag.putInt("Mod", mode);
            tag.putInt("Cadou", giftTimer);
            tag.putBoolean("Gardian", isGuardian());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BinPos")) {
            bin = NbtUtils.readBlockPos(tag.getCompound("BinPos"));
            binOriginal = NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("BinState"));
        }
        if (tag.hasUUID("Stapan")) {                      entityData.set(OWNER, Optional.of(tag.getUUID("Stapan")));
            ownerName = tag.getString("StapanNume");
            mode = tag.getInt("Mod");
            giftTimer = tag.getInt("Cadou");                      entityData.set(GUARDIAN, tag.getBoolean("Gardian"));
        }              }

    // ------------------------------------------------------------ comportament

    @Override
    public void aiStep() {
        super.aiStep();
        emoteStep();
        if (!level().isClientSide && isAlive() && !isActive() && isTamed() && random.nextInt(2400) == 0) {
            ServerPlayer chat = owner();
            if (chat != null && chat.level() == level() && distanceTo(chat) < 16) talk(chat, random.nextInt(TALK.length));
        }
        if (level().isClientSide || isActive() || !isAlive()) return;
        ServerLevel level = (ServerLevel) level();
        if (getVehicle() instanceof StalkerEntity) return; // prins de alt Monster Villager
        if (provoked > 0) {
            rage(level);
            return;
        }
        if (isTamed()) {
            friend(level);
            return;
        }
        Player p = level().getNearestPlayer(this, 16);
        if (p == null || p.isSpectator()) return;
        getLookControl().setLookAt(p, 60F, 60F);
        Vec3 toMe = position().subtract(p.position()).normalize();
        boolean watched = p.getViewVector(1F).dot(toMe) > 0.55;
        double dist = distanceTo(p);
        if (watched) {
            getNavigation().stop();
            yBodyRot = yHeadRot;
        } else if (dist > 3.5 && tickCount % 10 == 0) {
            getNavigation().moveTo(p, 0.55D);
        } else if (dist <= 3.5) {
            getNavigation().stop();
        }
    }

    /** Viata de prieten: zambeste, urmeaza, pazeste, aduce cadouri. */
    private void friend(ServerLevel level) {
        if (rival != null) {
            duel(level);
            return;
        }
        if (!targets.isEmpty()) {
            nextTarget(level);
            return;
        }
        ServerPlayer o = owner();
        boolean here = o != null && o.level() == level && o.isAlive() && !o.isSpectator();
        boolean ridden = getControllingPassenger() != null;
        boolean smile = here && !ridden && distanceTo(o) < 10 && hasLineOfSight(o);
        entityData.set(SMILING, smile);
        if (ridden) {
            rideEffects(level, (ServerPlayer) getControllingPassenger());
            return;
        }
        if (isGuardian() && tickCount % 4 == 0) {
            burst(level, tickCount % 8 == 0 ? CYAN : GOLD, position().add(0, 1.5, 0), 2, 1.0);
        }
        // planeaza usor daca a ramas in aer
        if (isGuardian() && !onGround() && getDeltaMovement().y < -0.12) {
            setDeltaMovement(getDeltaMovement().x, -0.12, getDeltaMovement().z);
        }
        if (!here) return;
        double dist = distanceTo(o);
        if (smile) {
            getLookControl().setLookAt(o, 60F, 60F);
            if (tickCount % 50 == 0) burst(level, ParticleTypes.HEART, position().add(0, isGuardian() ? 2.8 : 2.2, 0), 2, 0.3);
        }
        if (mode != STAY) {
            if (dist > 24) {
                teleportNear(o);
            } else if (dist > (isGuardian() ? 6 : 3.5)) {
                if (tickCount % 10 == 0) getNavigation().moveTo(o, 0.7D);
            } else {
                getNavigation().stop();
            }
        }
        if (mode == GUARD && tickCount % 20 == 0) {
            level.getEntitiesOfClass(LivingEntity.class, o.getBoundingBox().inflate(10, 5, 10),
                            e -> isThreat(this, e) && o.hasLineOfSight(e))
                    .forEach(this::command);
        }
        if (dist < 16 && --giftTimer <= 0) {
            Pet.gift(o, this);
            giftTimer = 3600 + random.nextInt(4800);
        }
    }

    public void teleportNear(ServerPlayer o) {
        ServerLevel to = o.serverLevel();
        Vec3 spot = o.position();
        Vec3 back = o.position().subtract(Vec3.directionFromRotation(0, o.getYRot()).scale(2.5));
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos pos = BlockPos.containing(back.x, o.getY() + dy, back.z);
            if (freeSpot(to, pos)) {
                spot = Vec3.atBottomCenterOf(pos);
                break;
            }
        }
        getNavigation().stop();
        if (to == level()) {
            teleportTo(spot.x, spot.y, spot.z);
            burst(to, ParticleTypes.PORTAL, spot.add(0, 1, 0), 40, 0.4);
        } else {
            teleportTo(to, spot.x, spot.y, spot.z, Set.of(), o.getYRot(), 0F);
        }
    }

    // ------------------------------------------------------------ calarit

    private void rideEffects(ServerLevel level, ServerPlayer rider) {
        rider.resetFallDistance();
        if (tickCount % 40 == 0) {
            rider.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, false, false));
            rider.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 100, 0, false, false));
        }
        Vec3 tail = position().subtract(Vec3.directionFromRotation(0, getYRot()).scale(2.2)).add(0, 1.2, 0);
        burst(level, ParticleTypes.END_ROD, tail, 1, 0.15);
        float hue = (tickCount % 60) / 60F;
        int rgb = Mth.hsvToRgb(hue, 0.8F, 1F);
        burst(level, new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F), 1.5F),
                tail, 3, 0.3);
        if (!onGround() && tickCount % 16 == 0) sound(SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 1.3F);
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        if (isGuardian() && !isActive() && getFirstPassenger() instanceof Player p && isOwner(p)) return p;
        return null;
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        setRot(player.getYRot(), player.getXRot() * 0.4F);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 input) {
        return new Vec3(player.xxa, 0, player.zza);
    }

    @Override
    public void travel(Vec3 input) {
        if (isActive()) {
            setDeltaMovement(Vec3.ZERO);
            return;                  }
        if (getControllingPassenger() instanceof Player p) {
            fly(p, input);
            return;
        }
        super.travel(input);
    }

    /** Zbor: mergi incotro te uiti, Space urca, X coboara, Ctrl = turbo. */
    private void fly(Player rider, Vec3 input) {
        Vec3 look = rider.getLookAngle();
        Vec3 left = new Vec3(look.z, 0, -look.x).normalize();
        Controls.State controls = level().isClientSide
                ? Controls.local() : Controls.forPlayer(rider.getUUID());
        double speed = controls.boost() ? 1.4 : 0.6;
        Vec3 wanted = look.scale(input.z).add(left.scale(input.x * 0.7)).scale(speed);
        if (controls.up()) wanted = wanted.add(0, 0.5, 0);
        if (controls.down()) wanted = wanted.add(0, -0.5, 0);
        Vec3 now = getDeltaMovement().lerp(wanted, 0.2);
        setDeltaMovement(now);
        move(MoverType.SELF, now);
        calculateEntityAnimation(false);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        if (isActive()) {
            Vec3 c = victimCenter();
            Vec3 g = groupOffset(passenger);
            move.accept(passenger, c.x + g.x, c.y + g.y - passenger.getBbHeight() / 2F, c.z + g.z);
        } else {
            move.accept(passenger, getX(), getY() + 1.85, getZ());
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide && passenger instanceof ServerPlayer p) {
            Controls.clear(p.getUUID());
            if (isGuardian() && !onGround()) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
            }
        }
    }

    @Override
    public boolean shouldRiderSit() { return !isActive(); }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (isBrutal()) return EntityDimensions.scalable(3.0F, 4.2F);
        return isGuardian() ? EntityDimensions.scalable(2.0F, 2.3F) : super.getDimensions(pose);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(6); }

    @Override
    public boolean isPushable() { return !isActive() && !isVehicle(); }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }
}
