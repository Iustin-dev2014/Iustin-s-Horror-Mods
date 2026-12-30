package com.horror.monstervillager;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Tot ce face serverul pentru prietenul tau: GUI, comenzi, cadouri. */
public final class Pet {
    private static final Item[] RARE = {
            Items.ELYTRA, Items.DRAGON_EGG, Items.NETHER_STAR, Items.ENCHANTED_GOLDEN_APPLE, Items.TOTEM_OF_UNDYING,
            Items.NETHERITE_BLOCK, Items.BEACON, Items.CONDUIT, Items.TRIDENT, Items.DRAGON_HEAD, Items.HEART_OF_THE_SEA,
            Items.MUSIC_DISC_PIGSTEP, Items.MUSIC_DISC_OTHERSIDE, Items.COMMAND_BLOCK, Items.CHAIN_COMMAND_BLOCK,
            Items.REPEATING_COMMAND_BLOCK, Items.COMMAND_BLOCK_MINECART, Items.BARRIER, Items.BEDROCK, Items.DEBUG_STICK,
            Items.SPAWNER, Items.END_PORTAL_FRAME, Items.STRUCTURE_BLOCK, Items.STRUCTURE_VOID, Items.JIGSAW,
            Items.LIGHT, Items.REINFORCED_DEEPSLATE, Items.PETRIFIED_OAK_SLAB, Items.KNOWLEDGE_BOOK
    };

    private static Component prefix() {
        return Component.literal("[Monstru] ").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
    }

    /** Raspunsul apare in chat si in jurnalul din GUI. */
    public static void tell(ServerPlayer p, Component text) {
        Net.send(p, new Net.LogMsg(text));
        p.sendSystemMessage(Component.empty().append(prefix()).append(text));
    }

    private static void tell(ServerPlayer p, String text) {
        tell(p, Component.literal(text));
    }

    public static void award(ServerPlayer p, String name) {
        Advancement a = p.server.getAdvancements().getAdvancement(new ResourceLocation(MonsterMod.ID, name));
        if (a != null) p.getAdvancements().award(a, "done");
    }

    /** Toti prietenii incarcati ai unui jucator, din toate dimensiunile. */
    public static List<StalkerEntity> owned(ServerPlayer p) {
        List<StalkerEntity> out = new ArrayList<>();
        for (ServerLevel level : p.server.getAllLevels()) {
            out.addAll(level.getEntities(MonsterMod.STALKER.get(), s -> s.isAlive() && s.isOwner(p)));
        }
        return out;
    }

    @Nullable
    public static StalkerEntity nearest(ServerPlayer p) {
        StalkerEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (StalkerEntity s : owned(p)) {
            double d = s.level() == p.level() ? s.distanceToSqr(p) : 1.0E12;
            if (d < bestDistance) {
                best = s;
                bestDistance = d;
            }
        }
        return best;
    }

    public static void open(ServerPlayer p, StalkerEntity s) {
        String info = s.level() == p.level()
                ? "La " + (int) s.distanceTo(p) + " blocuri de tine"
                : "In alta dimensiune";
        Net.send(p, new Net.OpenMsg(s.getUUID(), s.mode(), s.isGuardian(), s.isActive(), info));
    }

    public static void handle(ServerPlayer p, Net.ActionMsg m) {
        if (m.action() == Net.Action.OPEN) {
            StalkerEntity s = nearest(p);
            if (s != null) open(p, s);
            else p.displayClientMessage(Component.literal("Nu ai inca un prieten monstru (sau e intr-o zona neincarcata).")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        // verificare pe server: doar stapanul poate da ordine
        StalkerEntity s = null;
        for (StalkerEntity candidate : owned(p)) {
            if (candidate.getUUID().equals(m.monster())) s = candidate;
        }
        if (s == null || !p.isAlive()) return;
        run(p, s, m.action(), m.arg(), m.target());
    }

    private static void run(ServerPlayer p, StalkerEntity s, Net.Action action, String arg, int target) {
        switch (action) {
            case COMMAND -> execute(p, s, arg);
            case MODE -> {
                int mode = arg.equals("1") ? StalkerEntity.STAY : arg.equals("2") ? StalkerEntity.GUARD : StalkerEntity.FOLLOW;
                s.setMode(mode);
                tell(p, mode == StalkerEntity.STAY ? "Stau aici." : mode == StalkerEntity.GUARD ? "Te pazesc. Nimeni nu se apropie." : "Te urmez.");
            }
            case TRANSFORM -> {
                if (s.isActive()) tell(p, "Acum sunt ocupat.");
                else s.setGuardian(!s.isGuardian());
            }
            case CALL -> {
                if (s.isActive()) s.stopAll();
                if (s.isVehicle()) return;
                s.teleportNear(p);
                tell(p, "Am venit.");
            }
            case GIFT -> {
                long now = p.level().getGameTime();
                long wait = s.getPersistentData().getLong("mv_gift") - now;
                if (s.level() != p.level() || s.distanceTo(p) > 24) tell(p, "Cheama-ma mai aproape intai.");
                else if (wait > 0 && wait <= 1200) tell(p, "Caut ceva rar... mai stai " + (wait / 20 + 1) + " secunde.");
                else {
                    s.getPersistentData().putLong("mv_gift", now + 1200);
                    gift(p, s);
                }
            }
            case RELEASE -> {
                s.untame();
                ItemStack back = new ItemStack(MonsterMod.CURSED.get());
                if (!p.getInventory().add(back)) p.drop(back, false);
                tell(p, "Nu mai am stapan... Acum ma poate imblanzi altcineva.");
            }
            case STOP -> {
                s.stopAll();
                tell(p, "M-am oprit.");
            }
            case KILL -> {
                Entity e = ((ServerLevel) s.level()).getEntity(target);
                if (e instanceof LivingEntity living && s.commandByOwner(living)) {
                    tell(p, Component.literal("Il iau pe ").append(living.getDisplayName()));
                } else {
                    tell(p, "Nu pot ajunge la tinta asta.");
                }
            }
            case KILL_HOSTILES -> {
                // 16x16 chunk-uri in jurul monstrului: aceeasi secventa completa ca la atacul normal
                net.minecraft.world.level.ChunkPos c = s.chunkPosition();
                net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(
                        (c.x - 8) * 16, s.level().getMinBuildHeight(), (c.z - 8) * 16,
                        (c.x + 8) * 16, s.level().getMaxBuildHeight(), (c.z + 8) * 16);
                int count = 0;
                for (LivingEntity e : s.level().getEntitiesOfClass(LivingEntity.class, area,
                        e -> StalkerEntity.isThreat(s, e))) {
                    if (s.command(e)) count++;
                }
                tell(p, count == 0 ? "Nu vad niciun monstru in 16x16 chunks." : "Vanatoare mare! " + count + " tinte.");
            }
            case EMOTE -> {
                try {
                    s.emote(Integer.parseInt(arg));
                } catch (NumberFormatException ignored) { }
            }
            case TALK -> {
                try {
                    s.talk(p, Integer.parseInt(arg));
                } catch (NumberFormatException ignored) { }
            }
            case KILL_MANY -> {
                int count = 0;
                for (String part : arg.split(",")) {
                    int id;
                    try {
                        id = Integer.parseInt(part.trim());
                    } catch (NumberFormatException ex) {
                        continue;
                    }
                    Entity e = ((ServerLevel) s.level()).getEntity(id);
                    if (e instanceof LivingEntity living && s.command(living)) count++;
                }
                tell(p, count == 0 ? "Nu pot ajunge la tintele astea." : "Le iau pe toate! " + count + " tinte.");
            }
            default -> { }
        }
    }

    /** Ruleaza orice comanda Minecraft, cu acces complet (nivel 4). @s = stapanul. */
    public static void execute(ServerPlayer p, StalkerEntity s, String raw) {
        String command = raw.trim();
        while (command.startsWith("/")) command = command.substring(1);
        if (command.isEmpty()) return;
        CommandSource output = new CommandSource() {
            @Override
            public void sendSystemMessage(Component text) { tell(p, text); }

            @Override
            public boolean acceptsSuccess() { return true; }

            @Override
            public boolean acceptsFailure() { return true; }

            @Override
            public boolean shouldInformAdmins() { return false; }
        };
        MutableComponent name = Component.literal("Monstrul");
        CommandSourceStack source = new CommandSourceStack(output, p.position(), p.getRotationVector(), p.serverLevel(),
                4, "Monstrul", name, p.server, p);
        Net.send(p, new Net.LogMsg(Component.literal("> /" + command).withStyle(ChatFormatting.GRAY)));
        if (s.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ENCHANT, s.getX(), s.getY() + 2.2, s.getZ(), 40, 0.5, 0.4, 0.5, 0.2);
            s.sound(SoundEvents.EVOKER_CAST_SPELL, 1F, 1.2F);
        }
        p.server.getCommands().performPrefixedCommand(source, command);
    }

    /** Arunca spre stapan un obiect foarte rar. */
    public static void gift(ServerPlayer p, StalkerEntity s) {
        if (!(s.level() instanceof ServerLevel level)) return;                  ItemStack stack = new ItemStack(RARE[p.getRandom().nextInt(RARE.length)]);
        Vec3 from = s.position().add(0, 1.4, 0);
        Vec3 to = p.position().subtract(s.position()).normalize().scale(0.25);
        ItemEntity item = new ItemEntity(level, from.x, from.y, from.z, stack, to.x, 0.25, to.z);
        item.setTarget(p.getUUID());                  item.setGlowingTag(true);                  item.setUnlimitedLifetime();
        level.addFreshEntity(item);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, from.x, from.y + 0.5, from.z, 30, 0.5, 0.5, 0.5, 0.1);
        s.sound(SoundEvents.VILLAGER_YES, 1.5F, 0.8F);
        s.sound(SoundEvents.PLAYER_LEVELUP, 1F, 1.4F);
        tell(p, Component.literal("Ti-am adus ceva: ").append(stack.getDisplayName()));
    }

    /** Ordine din chat: mesajele care incep cu "!". */
    public static void chat(ServerPlayer p, StalkerEntity s, String text) {
        String[] parts = text.trim().split("\\s+", 2);
        switch (parts[0].toLowerCase()) {
            case "vino" -> run(p, s, Net.Action.CALL, "", 0);
            case "urmeaza" -> run(p, s, Net.Action.MODE, "0", 0);
            case "stai" -> run(p, s, Net.Action.MODE, "1", 0);
            case "pazeste" -> run(p, s, Net.Action.MODE, "2", 0);
            case "transforma" -> run(p, s, Net.Action.TRANSFORM, "", 0);
            case "cadou" -> run(p, s, Net.Action.GIFT, "", 0);
            case "stop" -> {
                if (parts.length == 1) run(p, s, Net.Action.STOP, "", 0);
                else execute(p, s, text);
            }
            case "omoara" -> {
                if (parts.length < 2) {
                    run(p, s, Net.Action.KILL_HOSTILES, "", 0);
                    return;
                }
                String wanted = parts[1].toLowerCase();
                LivingEntity found = s.level().getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(48, 24, 48),
                                e -> StalkerEntity.validTarget(s, e)
                                        && (e.getName().getString().equalsIgnoreCase(wanted)
                                        || e.getType().builtInRegistryHolder().key().location().getPath().equals(wanted)))
                        .stream().min((a, b) -> Double.compare(a.distanceToSqr(s), b.distanceToSqr(s))).orElse(null);
                if (found == null) tell(p, "Nu gasesc \"" + parts[1] + "\" in apropiere.");
                else run(p, s, Net.Action.KILL, "", found.getId());
            }
            default -> execute(p, s, text);
        }
    }

    public static UUID none() { return new UUID(0L, 0L); }
}
