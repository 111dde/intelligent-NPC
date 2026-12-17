package com.example.nexusmind.world;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.ai.behavior.AffinityTiers;
import com.example.nexusmind.ai.memory.PlaceLog;
import com.example.nexusmind.ai.memory.WorldPlace;
import com.example.nexusmind.entity.AiNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Per-world companion record. The spawned flag is the 0.1.x contract; later
 * fields locate her after her chunk unloads and remember which player she is
 * bound to. Missing fields on old saves stay empty until she next loads.
 */
public final class CompanionData extends SavedData {

    public static final String DATA_NAME = "nexusmind_companion";
    /** Pre-rename save id; read once then rewritten under {@link #DATA_NAME}. */
    private static final String LEGACY_DATA_NAME = "ollamanpc_companion";

    private static final String KEY_SPAWNED = "Spawned";
    private static final String KEY_COMPANION_UUID = "CompanionUuid";
    private static final String KEY_BOUND_PLAYER_UUID = "BoundPlayerUuid";
    private static final String KEY_DIMENSION = "Dimension";
    private static final String KEY_HAS_POS = "HasLocation";
    private static final String KEY_LAST_X = "LastX";
    private static final String KEY_LAST_Y = "LastY";
    private static final String KEY_LAST_Z = "LastZ";
    private static final String KEY_LAST_SEEN = "LastSeenGameTime";
    private static final String KEY_NEARBY = "BoundPlayerNearby";
    private static final String KEY_PENDING_UNEASY = "PendingUneasy";
    private static final String KEY_AFFINITY_TOLD = "AffinityTold";
    private static final String KEY_PLACES = "Places";

    public static final SavedData.Factory<CompanionData> FACTORY =
            new SavedData.Factory<>(CompanionData::new, CompanionData::load);

    private boolean spawned;
    @Nullable
    private UUID companionUuid;
    @Nullable
    private UUID boundPlayerUuid;
    private String dimension = "";
    private boolean hasPos;
    private int lastX;
    private int lastY;
    private int lastZ;
    private final AbsenceClock absence = new AbsenceClock();
    private int affinityTold;
    private final PlaceLog places = new PlaceLog();

    public static CompanionData get(MinecraftServer server) {
        var storage = server.overworld().getDataStorage();
        CompanionData modern = storage.get(FACTORY, DATA_NAME);
        if (modern != null) {
            return modern;
        }
        CompanionData legacy = storage.get(FACTORY, LEGACY_DATA_NAME);
        if (legacy != null) {
            // Re-register under the new id so the next world save drops the old filename.
            CompanionData neu = storage.computeIfAbsent(FACTORY, DATA_NAME);
            neu.copyFrom(legacy);
            neu.setDirty();
            NexusMindMod.LOGGER.info("[NexusMind] migrated companion save {} -> {}",
                    LEGACY_DATA_NAME, DATA_NAME);
            return neu;
        }
        return storage.computeIfAbsent(FACTORY, DATA_NAME);
    }

    private void copyFrom(CompanionData other) {
        this.spawned = other.spawned;
        this.companionUuid = other.companionUuid;
        this.boundPlayerUuid = other.boundPlayerUuid;
        this.dimension = other.dimension;
        this.hasPos = other.hasPos;
        this.lastX = other.lastX;
        this.lastY = other.lastY;
        this.lastZ = other.lastZ;
        this.affinityTold = other.affinityTold;
        this.absence.load(
                other.absence.lastSeenGameTime(),
                other.absence.nearby(),
                other.absence.pendingUneasy());
        for (WorldPlace place : other.places.places()) {
            this.places.addLoaded(place);
        }
    }

    public static CompanionData load(CompoundTag tag, HolderLookup.Provider registries) {
        CompanionData data = new CompanionData();
        data.spawned = tag.getBoolean(KEY_SPAWNED);
        if (tag.hasUUID(KEY_COMPANION_UUID)) {
            data.companionUuid = tag.getUUID(KEY_COMPANION_UUID);
        }
        if (tag.hasUUID(KEY_BOUND_PLAYER_UUID)) {
            data.boundPlayerUuid = tag.getUUID(KEY_BOUND_PLAYER_UUID);
        }
        data.dimension = tag.getString(KEY_DIMENSION);
        data.hasPos = tag.getBoolean(KEY_HAS_POS);
        data.lastX = tag.getInt(KEY_LAST_X);
        data.lastY = tag.getInt(KEY_LAST_Y);
        data.lastZ = tag.getInt(KEY_LAST_Z);
        data.absence.load(
                tag.getLong(KEY_LAST_SEEN),
                tag.getBoolean(KEY_NEARBY),
                tag.getBoolean(KEY_PENDING_UNEASY));
        data.affinityTold = tag.getInt(KEY_AFFINITY_TOLD);
        ListTag places = tag.getList(KEY_PLACES, Tag.TAG_COMPOUND);
        for (int i = 0; i < places.size(); i++) {
            CompoundTag place = places.getCompound(i);
            data.places.addLoaded(new WorldPlace(
                    place.getString("Kind"),
                    place.getString("Dimension"),
                    place.getInt("X"),
                    place.getInt("Y"),
                    place.getInt("Z")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(KEY_SPAWNED, this.spawned);
        if (this.companionUuid != null) {
            tag.putUUID(KEY_COMPANION_UUID, this.companionUuid);
        }
        if (this.boundPlayerUuid != null) {
            tag.putUUID(KEY_BOUND_PLAYER_UUID, this.boundPlayerUuid);
        }
        tag.putString(KEY_DIMENSION, this.dimension);
        tag.putBoolean(KEY_HAS_POS, this.hasPos);
        tag.putInt(KEY_LAST_X, this.lastX);
        tag.putInt(KEY_LAST_Y, this.lastY);
        tag.putInt(KEY_LAST_Z, this.lastZ);
        tag.putLong(KEY_LAST_SEEN, this.absence.lastSeenGameTime());
        tag.putBoolean(KEY_NEARBY, this.absence.nearby());
        tag.putBoolean(KEY_PENDING_UNEASY, this.absence.pendingUneasy());
        tag.putInt(KEY_AFFINITY_TOLD, this.affinityTold);
        ListTag places = new ListTag();
        for (WorldPlace place : this.places.places()) {
            CompoundTag saved = new CompoundTag();
            saved.putString("Kind", place.kind());
            saved.putString("Dimension", place.dimension());
            saved.putInt("X", place.x());
            saved.putInt("Y", place.y());
            saved.putInt("Z", place.z());
            places.add(saved);
        }
        tag.put(KEY_PLACES, places);
        return tag;
    }

    public boolean hasSpawned() {
        return this.spawned;
    }

    public void markSpawned() {
        if (this.spawned) {
            return;
        }
        this.spawned = true;
        setDirty();
    }

    @Nullable
    public UUID companionUuid() {
        return this.companionUuid;
    }

    @Nullable
    public UUID boundPlayerUuid() {
        return this.boundPlayerUuid;
    }

    public String dimension() {
        return this.dimension;
    }

    @Nullable
    public BlockPos lastPos() {
        return this.hasPos ? new BlockPos(this.lastX, this.lastY, this.lastZ) : null;
    }

    public long lastSeenGameTime() {
        return this.absence.lastSeenGameTime();
    }

    public AbsenceClock absence() {
        return this.absence;
    }

    /** First caller wins. Returns true if {@code playerId} is (now) the bound player. */
    public boolean bindIfAbsent(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        if (this.boundPlayerUuid == null) {
            this.boundPlayerUuid = playerId;
            setDirty();
            NexusMindMod.LOGGER.info("[NexusMind] bound companion to player {}", playerId);
            return true;
        }
        return this.boundPlayerUuid.equals(playerId);
    }

    public void recordLocation(AiNpcEntity npc) {
        UUID id = npc.getUUID();
        String dim = npc.level().dimension().location().toString();
        BlockPos pos = npc.blockPosition();
        if (id.equals(this.companionUuid)
                && dim.equals(this.dimension)
                && this.hasPos
                && pos.getX() == this.lastX
                && pos.getY() == this.lastY
                && pos.getZ() == this.lastZ) {
            return;
        }
        this.companionUuid = id;
        this.dimension = dim;
        this.hasPos = true;
        this.lastX = pos.getX();
        this.lastY = pos.getY();
        this.lastZ = pos.getZ();
        setDirty();
    }

    public void onProximity(long gameTime, boolean nearby, int uneasyAfterSeconds) {
        boolean pending = this.absence.pendingUneasy();
        boolean wasNearby = this.absence.nearby();
        long lastSeen = this.absence.lastSeenGameTime();
        this.absence.onProximity(gameTime, nearby, Math.max(1, uneasyAfterSeconds) * 20L);
        if (pending != this.absence.pendingUneasy()
                || wasNearby != this.absence.nearby()
                || lastSeen != this.absence.lastSeenGameTime()) {
            setDirty();
        }
    }

    public int affinityTold() {
        return this.affinityTold;
    }

    /** @return the newly crossed tier, or 0 when nothing new was crossed */
    public int claimAffinityTier(float affinity) {
        AffinityTiers.Result result = AffinityTiers.claim(this.affinityTold, affinity);
        if (result.tier() == 0) {
            return 0;
        }
        this.affinityTold = result.told();
        setDirty();
        return result.tier();
    }

    public void noteBirth(String dimension, int x, int y, int z) {
        if (this.places.noteBirth(dimension, x, y, z)) {
            setDirty();
        }
    }

    public void noteVisit(String dimension, int x, int y, int z) {
        observeVisit(dimension, x, y, z);
    }

    public PlaceLog.VisitKind observeVisit(String dimension, int x, int y, int z) {
        PlaceLog.VisitKind kind = this.places.observeVisit(dimension, x, y, z);
        if (kind == PlaceLog.VisitKind.FIRST) {
            setDirty();
        }
        return kind;
    }

    public String placeLabel(String dimension) {
        return this.places.labelFor(dimension);
    }

    public List<String> placeLabels() {
        return this.places.labels();
    }

    public void consumeReturn(long gameTime) {
        this.absence.consumeReturn(gameTime);
        setDirty();
    }

    public String describe() {
        String pos = this.hasPos
                ? this.lastX + "," + this.lastY + "," + this.lastZ
                : "?";
        return "uuid=" + this.companionUuid
                + " dim=" + (this.dimension.isEmpty() ? "?" : this.dimension)
                + " pos=" + pos
                + " bound=" + this.boundPlayerUuid
                + " lastSeen=" + this.absence.lastSeenGameTime()
                + " pendingUneasy=" + this.absence.pendingUneasy();
    }
}
