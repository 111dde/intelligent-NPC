package com.example.ollamanpc.world;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * One flag per world: has the companion already been placed?
 * <p>
 * A new world gets a new file, so each save gets its own companion, while
 * reloading the same world never produces a second one.
 */
public final class CompanionData extends SavedData {

    private static final String KEY_SPAWNED = "Spawned";

    public static final SavedData.Factory<CompanionData> FACTORY =
            new SavedData.Factory<>(CompanionData::new, CompanionData::load);

    private boolean spawned;

    public static CompanionData load(CompoundTag tag, HolderLookup.Provider registries) {
        CompanionData data = new CompanionData();
        data.spawned = tag.getBoolean(KEY_SPAWNED);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(KEY_SPAWNED, this.spawned);
        return tag;
    }

    public boolean hasSpawned() {
        return this.spawned;
    }

    public void markSpawned() {
        this.spawned = true;
        setDirty();
    }
}
