package com.horror.monstervillager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Set;

public class VillageData extends SavedData {
    public final Set<Long> villages = new HashSet<>();

    public static VillageData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(VillageData::load, VillageData::new, "monstervillager_villages");
    }

    private static VillageData load(CompoundTag tag) {
        VillageData d = new VillageData();
        for (long v : tag.getLongArray("villages")) d.villages.add(v);
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLongArray("villages", villages.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
}
