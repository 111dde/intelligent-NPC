package com.example.nexusmind.ai.memory;

import com.example.nexusmind.ai.behavior.AffinityCooldown;
import com.example.nexusmind.ai.prompt.Mood;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Structured companion state stored on the entity. Working memory stays on
 * {@code Conversation}; this tag holds mood, last snapshot, and (later) episodes.
 */
public final class RoleState {

    public static final int VERSION = 1;

    private static final String KEY_VERSION = "RoleStateVersion";
    private static final String KEY_MOOD = "Mood";
    private static final String KEY_MOOD_EXPIRE = "MoodExpireTick";
    private static final String KEY_BOUND = "BoundPlayerUuid";
    private static final String KEY_LAST_SEEN = "LastSeenTick";
    private static final String KEY_RELATION = "Relation";
    private static final String KEY_SNAPSHOT = "WorldSnapshot";
    private static final String KEY_EPISODES = "Episodes";
    private static final String KEY_FACTS = "RelationFacts";
    private static final String KEY_TRUST = "Trust";
    private static final String KEY_FAMILIARITY = "Familiarity";
    private static final String KEY_AFFINITY_ACTIONS = "AffinityActions";
    private static final String KEY_NEXT_GREET = "NextGreetTick";

    private Mood mood = Mood.CALM;
    private long moodExpireTick;
    @Nullable
    private UUID boundPlayerUuid;
    private long lastSeenTick;
    private String relation = "";
    /** Reserved 0–100. Not used in 0.5 calculations. */
    private float trust;
    /** Reserved 0–100. Not used in 0.5 calculations. */
    private float familiarity;
    private long nextGreetTick;
    private final AffinityCooldown affinityCooldown = new AffinityCooldown();
    private WorldSnapshot worldSnapshot = WorldSnapshot.empty();
    private final List<Episode> episodes = new ArrayList<>();
    private final List<RelationFact> relationFacts = new ArrayList<>();

    public Mood mood() {
        return this.mood;
    }

    public void setResolvedMood(Mood mood) {
        this.mood = mood == null ? Mood.CALM : mood;
    }

    /** Disliked gift: stay cold until {@code expireTick}, even if combat overlays mood. */
    public void setColdUntil(long expireTick) {
        this.mood = Mood.COLD;
        this.moodExpireTick = expireTick;
    }

    public boolean coldActive(long gameTime) {
        return this.moodExpireTick > 0L && gameTime < this.moodExpireTick;
    }

    @Nullable
    public UUID boundPlayerUuid() {
        return this.boundPlayerUuid;
    }

    public void setBoundPlayerUuid(@Nullable UUID boundPlayerUuid) {
        this.boundPlayerUuid = boundPlayerUuid;
    }

    public long lastSeenTick() {
        return this.lastSeenTick;
    }

    public void setLastSeenTick(long lastSeenTick) {
        this.lastSeenTick = lastSeenTick;
    }

    public String relation() {
        return this.relation;
    }

    public void setRelation(String relation) {
        this.relation = relation == null ? "" : relation;
    }

    public float trust() {
        return this.trust;
    }

    public void setTrust(float trust) {
        this.trust = clampMetric(trust);
    }

    public float familiarity() {
        return this.familiarity;
    }

    public void setFamiliarity(float familiarity) {
        this.familiarity = clampMetric(familiarity);
    }

    public AffinityCooldown affinityCooldown() {
        return this.affinityCooldown;
    }

    public boolean canGreet(long gameTime) {
        return gameTime >= this.nextGreetTick;
    }

    public void markGreet(long gameTime, int cooldownTicks) {
        this.nextGreetTick = gameTime + Math.max(1, cooldownTicks);
    }

    public WorldSnapshot worldSnapshot() {
        return this.worldSnapshot;
    }

    public void setWorldSnapshot(WorldSnapshot snapshot) {
        this.worldSnapshot = snapshot == null ? WorldSnapshot.empty() : snapshot;
    }

    public List<Episode> episodes() {
        return List.copyOf(this.episodes);
    }

    public void addEpisode(Episode episode, int maxEpisodes) {
        if (episode == null) {
            return;
        }
        String text = Episode.clip(episode.text());
        if (text.isBlank()) {
            return;
        }
        for (Episode existing : this.episodes) {
            if (text.equals(existing.text())) {
                return;
            }
        }
        this.episodes.add(new Episode(
                episode.id() == null || episode.id().isBlank() ? UUID.randomUUID().toString() : episode.id(),
                episode.createdTick(),
                episode.kind() == null || episode.kind().isBlank() ? "fact" : episode.kind(),
                episode.salience(),
                text,
                episode.relatedPlayerUuid() == null ? "" : episode.relatedPlayerUuid()));
        int cap = Math.max(1, maxEpisodes);
        while (this.episodes.size() > cap) {
            this.episodes.remove(lowestSalienceIndex());
        }
    }

    public List<RelationFact> relationFacts() {
        return List.copyOf(this.relationFacts);
    }

    /** @return false when the fact is a model guess, too uncertain, or already stored */
    public boolean addRelationFact(RelationFact fact) {
        if (!RelationLedger.accept(fact)) {
            return false;
        }
        String text = Episode.clip(fact.text());
        for (RelationFact existing : this.relationFacts) {
            if (text.equals(existing.text())) {
                return false;
            }
        }
        this.relationFacts.add(new RelationFact(
                fact.id() == null || fact.id().isBlank() ? UUID.randomUUID().toString() : fact.id(),
                fact.createdTick(),
                fact.source(),
                fact.confidence(),
                text,
                fact.playerUuid() == null ? "" : fact.playerUuid()));
        while (this.relationFacts.size() > RelationLedger.MAX) {
            this.relationFacts.remove(0);
        }
        return true;
    }

    public void clearEpisodes() {
        this.episodes.clear();
        this.relationFacts.clear();
        this.relation = "";
    }

    public void clearCold() {
        this.moodExpireTick = 0L;
        if (this.mood == Mood.COLD) {
            this.mood = Mood.CALM;
        }
    }

    private int lowestSalienceIndex() {
        int worst = 0;
        for (int i = 1; i < this.episodes.size(); i++) {
            Episode a = this.episodes.get(i);
            Episode b = this.episodes.get(worst);
            if (a.salience() < b.salience()
                    || (a.salience() == b.salience() && a.createdTick() < b.createdTick())) {
                worst = i;
            }
        }
        return worst;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt(KEY_VERSION, VERSION);
        tag.putString(KEY_MOOD, this.mood.id());
        tag.putLong(KEY_MOOD_EXPIRE, this.moodExpireTick);
        if (this.boundPlayerUuid != null) {
            tag.putUUID(KEY_BOUND, this.boundPlayerUuid);
        }
        tag.putLong(KEY_LAST_SEEN, this.lastSeenTick);
        tag.putString(KEY_RELATION, this.relation);
        tag.putFloat(KEY_TRUST, this.trust);
        tag.putFloat(KEY_FAMILIARITY, this.familiarity);
        tag.putLong(KEY_NEXT_GREET, this.nextGreetTick);
        tag.put(KEY_AFFINITY_ACTIONS, saveAffinityActions());
        tag.put(KEY_SNAPSHOT, saveSnapshot(this.worldSnapshot));
        ListTag list = new ListTag();
        for (Episode episode : this.episodes) {
            list.add(saveEpisode(episode));
        }
        tag.put(KEY_EPISODES, list);
        ListTag facts = new ListTag();
        for (RelationFact fact : this.relationFacts) {
            facts.add(saveFact(fact));
        }
        tag.put(KEY_FACTS, facts);
        return tag;
    }

    public void load(CompoundTag tag) {
        this.mood = Mood.fromId(tag.getString(KEY_MOOD));
        this.moodExpireTick = tag.getLong(KEY_MOOD_EXPIRE);
        this.boundPlayerUuid = tag.hasUUID(KEY_BOUND) ? tag.getUUID(KEY_BOUND) : null;
        this.lastSeenTick = tag.getLong(KEY_LAST_SEEN);
        this.relation = tag.getString(KEY_RELATION);
        this.trust = tag.contains(KEY_TRUST) ? clampMetric(tag.getFloat(KEY_TRUST)) : 0.0F;
        this.familiarity = tag.contains(KEY_FAMILIARITY)
                ? clampMetric(tag.getFloat(KEY_FAMILIARITY)) : 0.0F;
        this.nextGreetTick = tag.getLong(KEY_NEXT_GREET);
        HashMap<String, Long> loadedActions = new HashMap<>();
        if (tag.contains(KEY_AFFINITY_ACTIONS, Tag.TAG_LIST)) {
            ListTag actions = tag.getList(KEY_AFFINITY_ACTIONS, Tag.TAG_COMPOUND);
            for (int i = 0; i < actions.size(); i++) {
                CompoundTag entry = actions.getCompound(i);
                String action = entry.getString("Action");
                if (!action.isBlank()) {
                    loadedActions.put(action, entry.getLong("Next"));
                }
            }
        }
        this.affinityCooldown.load(loadedActions);
        if (tag.contains(KEY_SNAPSHOT, Tag.TAG_COMPOUND)) {
            this.worldSnapshot = loadSnapshot(tag.getCompound(KEY_SNAPSHOT));
        }
        this.episodes.clear();
        ListTag list = tag.getList(KEY_EPISODES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            this.episodes.add(loadEpisode(list.getCompound(i)));
        }
        this.relationFacts.clear();
        ListTag facts = tag.getList(KEY_FACTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < facts.size(); i++) {
            this.relationFacts.add(loadFact(facts.getCompound(i)));
        }
    }

    private ListTag saveAffinityActions() {
        ListTag list = new ListTag();
        for (Map.Entry<String, Long> entry : this.affinityCooldown.snapshot().entrySet()) {
            CompoundTag tag = new CompoundTag();
            tag.putString("Action", entry.getKey());
            tag.putLong("Next", entry.getValue());
            list.add(tag);
        }
        return list;
    }

    private static float clampMetric(float value) {
        return Math.max(0.0F, Math.min(100.0F, value));
    }

    private static CompoundTag saveSnapshot(WorldSnapshot snap) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Dimension", snap.dimension());
        tag.putBoolean("Day", snap.day());
        tag.putString("Weather", snap.weather());
        tag.putString("Biome", snap.biome());
        tag.putFloat("NpcHealth", snap.npcHealth());
        tag.putFloat("NpcMaxHealth", snap.npcMaxHealth());
        tag.putFloat("PlayerHealth", snap.playerHealth());
        tag.putFloat("PlayerMaxHealth", snap.playerMaxHealth());
        tag.putInt("PlayerHunger", snap.playerHunger());
        tag.putInt("NearbyHostiles", snap.nearbyHostiles());
        tag.putInt("NearbyVillagers", snap.nearbyVillagers());
        tag.putString("PlayerMainHand", snap.playerMainHand());
        tag.putString("SceneId", snap.sceneId());
        tag.putString("SceneLabel", snap.sceneLabel());
        return tag;
    }

    private static WorldSnapshot loadSnapshot(CompoundTag tag) {
        return new WorldSnapshot(
                tag.getString("Dimension"),
                tag.getBoolean("Day"),
                tag.getString("Weather"),
                tag.getString("Biome"),
                tag.getFloat("NpcHealth"),
                tag.getFloat("NpcMaxHealth"),
                tag.getFloat("PlayerHealth"),
                tag.getFloat("PlayerMaxHealth"),
                tag.getInt("PlayerHunger"),
                tag.getInt("NearbyHostiles"),
                tag.getInt("NearbyVillagers"),
                tag.getString("PlayerMainHand"),
                tag.getString("SceneId"),
                tag.getString("SceneLabel"));
    }

    private static CompoundTag saveEpisode(Episode episode) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", episode.id());
        tag.putLong("CreatedTick", episode.createdTick());
        tag.putString("Kind", episode.kind());
        tag.putFloat("Salience", episode.salience());
        tag.putString("Text", episode.text());
        if (episode.relatedPlayerUuid() != null && !episode.relatedPlayerUuid().isBlank()) {
            tag.putString("RelatedPlayerUuid", episode.relatedPlayerUuid());
        }
        return tag;
    }

    private static CompoundTag saveFact(RelationFact fact) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", fact.id());
        tag.putLong("CreatedTick", fact.createdTick());
        tag.putString("Source", fact.source());
        tag.putFloat("Confidence", fact.confidence());
        tag.putString("Text", fact.text());
        if (fact.playerUuid() != null && !fact.playerUuid().isBlank()) {
            tag.putString("PlayerUuid", fact.playerUuid());
        }
        return tag;
    }

    private static RelationFact loadFact(CompoundTag tag) {
        return new RelationFact(
                tag.getString("Id"),
                tag.getLong("CreatedTick"),
                tag.getString("Source"),
                tag.getFloat("Confidence"),
                tag.getString("Text"),
                tag.getString("PlayerUuid"));
    }

    private static Episode loadEpisode(CompoundTag tag) {
        return new Episode(
                tag.getString("Id"),
                tag.getLong("CreatedTick"),
                tag.getString("Kind"),
                tag.getFloat("Salience"),
                tag.getString("Text"),
                tag.getString("RelatedPlayerUuid"));
    }
}
