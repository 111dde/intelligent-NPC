package com.example.ollamanpc.entity;

import com.example.ollamanpc.ai.Conversation;
import com.example.ollamanpc.ai.NpcBrain;
import com.example.ollamanpc.ai.QueuedTalk;
import com.example.ollamanpc.ai.RequestGate;
import com.example.ollamanpc.ai.memory.DialogueSession;
import com.example.ollamanpc.ai.memory.RoleState;
import com.example.ollamanpc.ai.memory.Sessions;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.persona.Persona;
import com.example.ollamanpc.persona.PersonaRegistry;
import com.example.ollamanpc.entity.ai.CompanionGoals;
import com.example.ollamanpc.world.CompanionEvents;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class AiNpcEntity extends PathfinderMob implements GeoEntity {

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    /**
     * Affinity is stored in tenths. Half-point gains are common and there is no
     * float serializer we want to hand-roll, so the synced int carries units.
     */
    public static final int AFFINITY_UNITS_PER_POINT = 10;
    public static final int MAX_AFFINITY_UNITS = 100 * AFFINITY_UNITS_PER_POINT;
    public static final int MIN_AFFINITY_UNITS = 0;

    /** 30 s of company is worth one slice of the per-minute rate. */
    private static final int COMPANION_INTERVAL_TICKS = 20 * 30;
    private static final double COMPANION_RADIUS = 12.0D;
    private static final int MAX_SPEECH_LENGTH = 200;

    private static final EntityDataAccessor<Boolean> DATA_THINKING =
            SynchedEntityData.defineId(AiNpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_SPEECH =
            SynchedEntityData.defineId(AiNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_PERSONA =
            SynchedEntityData.defineId(AiNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_AFFINITY =
            SynchedEntityData.defineId(AiNpcEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Conversation conversation = new Conversation();
    private final RoleState roleState = new RoleState();
    private final DialogueSession session = new DialogueSession();

    private int speechTtl;
    private int companionTicks;
    private final RequestGate requests = new RequestGate();
    private final List<Runnable> budgetReleases = Collections.synchronizedList(new ArrayList<>());
    /** Newest line waiting behind the in-flight call. Not saved. */
    private QueuedTalk queued;
    private final Object requestLock = new Object();
    /**
     * The model HTTP future. Cancelling the dialogue chain does not abort the
     * socket, so this has to be that HTTP future. Not saved.
     */
    private volatile CompletableFuture<?> activeRequest;
    private boolean eventRequest;
    private boolean panelOpen;
    private boolean orderedWait;
    private boolean hasHome;
    private BlockPos homePos = BlockPos.ZERO;
    private long teleportNotBefore;

    public AiNpcEntity(EntityType<? extends AiNpcEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        applyPersonaName();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void registerGoals() {
        // 0 float, 1 flee, 2 wait, 3 follow, 4 threat, 5 player, 6 glance, 7 home.
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, CompanionGoals.flee(this));
        this.goalSelector.addGoal(2, CompanionGoals.wait(this));
        this.goalSelector.addGoal(3, CompanionGoals.follow(this));
        this.goalSelector.addGoal(4, CompanionGoals.lookAtThreat(this));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(7, CompanionGoals.returnHome(this));
    }

    /**
     * She is a companion, not a target. Players cannot hurt her at all - returning
     * false here means no damage, no red flash, no knockback, so hitting her simply
     * does nothing. Everything else still lands, but scaled down, and health is
     * floored so she can be roughed up without ever actually dying.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        // A player's arrow has the player as owner but the arrow as direct entity,
        // so both ends of the source are checked.
        if (source.getEntity() instanceof Player || source.getDirectEntity() instanceof Player) {
            return false;
        }
        if (this.level().isClientSide || amount <= 0.0F) {
            return false;
        }

        ModConfig.Snapshot config = ModConfig.snapshot();
        float floor = (float) config.minHealth();
        float health = this.getHealth();
        if (health <= floor) {
            return false;
        }

        float multiplier = isMobAttack(source)
                ? (float) config.mobDamageMultiplier()
                : (float) config.environmentDamageMultiplier();

        // Stop exactly on the floor rather than blowing past it.
        float scaled = Math.min(amount * multiplier, health - floor);
        boolean hurt = super.hurt(source, scaled);
        if (hurt) {
            CompanionEvents.onNpcHurt(this);
        }
        return hurt;
    }

    private static boolean isMobAttack(DamageSource source) {
        return source.getEntity() instanceof Monster || source.getEntity() instanceof LivingEntity;
    }

    /** She is a fixture of the world, not a wandering mob - never despawn her. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_THINKING, false);
        builder.define(DATA_SPEECH, "");
        builder.define(DATA_PERSONA, PersonaRegistry.DEFAULT_ID);
        builder.define(DATA_AFFINITY, Math.round((float) ModConfig.snapshot().affinityInitial()
                * AFFINITY_UNITS_PER_POINT));
    }

    public String personaId() {
        String id = this.entityData.get(DATA_PERSONA);
        return id == null || id.isEmpty() ? PersonaRegistry.DEFAULT_ID : id;
    }

    public Persona persona() {
        return PersonaRegistry.get(personaId());
    }

    public void setPersona(String id) {
        this.entityData.set(DATA_PERSONA, PersonaRegistry.exists(id) ? id : PersonaRegistry.DEFAULT_ID);
        applyPersonaName();
    }

    private void applyPersonaName() {
        setCustomName(Component.literal(persona().displayName()));
    }

    public int affinityUnits() {
        return this.entityData.get(DATA_AFFINITY);
    }

    public float affinity() {
        return affinityUnits() / (float) AFFINITY_UNITS_PER_POINT;
    }

    public void setAffinityUnits(int units) {
        this.entityData.set(DATA_AFFINITY,
                Math.max(MIN_AFFINITY_UNITS, Math.min(MAX_AFFINITY_UNITS, units)));
    }

    /** Server only. Accepts fractional points. */
    public void addAffinity(double points) {
        float before = affinity();
        setAffinityUnits(affinityUnits() + (int) Math.round(points * AFFINITY_UNITS_PER_POINT));
        if (!this.level().isClientSide && affinity() > before) {
            CompanionEvents.onAffinity(this, affinity());
        }
    }

    /** Passive gain for simply keeping the NPC around. */
    private void tickCompanionAffinity() {
        if (++this.companionTicks < COMPANION_INTERVAL_TICKS) {
            return;
        }
        this.companionTicks = 0;
        Player nearby = this.level().getNearestPlayer(this, COMPANION_RADIUS);
        if (nearby == null || nearby.isSpectator() || !nearby.isAlive()) {
            return;
        }
        // The configured rate is per minute; this fires every 30 seconds.
        addAffinity(ModConfig.snapshot().affinityCompanionPerMinute() / 2.0D);
    }

    public boolean isThinking() {
        return this.entityData.get(DATA_THINKING);
    }

    public void setThinking(boolean thinking) {
        this.entityData.set(DATA_THINKING, thinking);
    }

    public String getSpeech() {
        return this.entityData.get(DATA_SPEECH);
    }

    public void showSpeech(String text, int ttlTicks) {
        String trimmed = text.length() > MAX_SPEECH_LENGTH ? text.substring(0, MAX_SPEECH_LENGTH) : text;
        this.entityData.set(DATA_SPEECH, trimmed);
        this.speechTtl = ttlTicks;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            if (!this.hasHome) {
                this.hasHome = true;
                this.homePos = this.blockPosition();
            }
            CompanionTracker.onNpcTick(this);
            Sessions.tick(this);
            if (this.requests.expired(this.level().getGameTime())) {
                NpcBrain.abandon(this);
            }
            tickCompanionAffinity();
            if (this.speechTtl > 0) {
                this.speechTtl--;
                if (this.speechTtl == 0 && !this.getSpeech().isEmpty()) {
                    this.entityData.set(DATA_SPEECH, "");
                }
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Persona", personaId());
        tag.putInt("AffinityUnits", affinityUnits());
        tag.put("Conversation", this.conversation.save());
        tag.put("RoleState", this.roleState.save());
        tag.putBoolean("HasHome", this.hasHome);
        tag.putInt("HomeX", this.homePos.getX());
        tag.putInt("HomeY", this.homePos.getY());
        tag.putInt("HomeZ", this.homePos.getZ());
        tag.putBoolean("OrderedWait", this.orderedWait);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_PERSONA, tag.getString("Persona"));
        if (tag.contains("AffinityUnits")) {
            setAffinityUnits(tag.getInt("AffinityUnits"));
        } else if (tag.contains("Affinity")) {
            // Saves written before affinity went fractional stored whole points.
            setAffinityUnits(tag.getInt("Affinity") * AFFINITY_UNITS_PER_POINT);
        }
        this.conversation.load(tag.getList("Conversation", Tag.TAG_COMPOUND));
        if (tag.contains("RoleState", Tag.TAG_COMPOUND)) {
            this.roleState.load(tag.getCompound("RoleState"));
        }
        this.hasHome = tag.getBoolean("HasHome");
        if (this.hasHome) {
            this.homePos = new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ"));
        }
        this.orderedWait = tag.getBoolean("OrderedWait");
        applyPersonaName();
    }

    public Conversation conversation() {
        return this.conversation;
    }

    public RoleState roleState() {
        return this.roleState;
    }

    public DialogueSession session() {
        return this.session;
    }

    public boolean isEventRequest() {
        return this.eventRequest;
    }

    public void setEventRequest(boolean eventRequest) {
        this.eventRequest = eventRequest;
    }

    public boolean isPanelOpen() {
        return this.panelOpen;
    }

    public void setPanelOpen(boolean panelOpen) {
        this.panelOpen = panelOpen;
    }

    public boolean isOrderedWait() {
        return this.orderedWait;
    }

    public void setOrderedWait(boolean orderedWait) {
        this.orderedWait = orderedWait;
    }

    public boolean hasHome() {
        return this.hasHome;
    }

    public BlockPos homePos() {
        return this.hasHome ? this.homePos : null;
    }

    public boolean canTeleport(long gameTime) {
        return gameTime >= this.teleportNotBefore;
    }

    public void delayTeleport(long gameTime, int ticks) {
        this.teleportNotBefore = gameTime + ticks;
    }

    /**
     * Remembers the HTTP future only while a request is still open.
     * Returns false when the gate already closed, and does not keep the future.
     */
    public boolean trackIfOpen(CompletableFuture<?> request) {
        synchronized (this.requestLock) {
            if (!this.requests.isOpen()) {
                return false;
            }
            this.activeRequest = request;
            return true;
        }
    }

    public boolean cancelRequest() {
        CompletableFuture<?> current;
        synchronized (this.requestLock) {
            current = this.activeRequest;
            this.activeRequest = null;
        }
        return current != null && current.cancel(true);
    }

    public RequestGate requests() {
        return this.requests;
    }

    public Object requestLock() {
        return this.requestLock;
    }

    public void queueLatest(QueuedTalk talk) {
        this.queued = talk;
    }

    public QueuedTalk pollQueued() {
        QueuedTalk current = this.queued;
        this.queued = null;
        return current;
    }

    public void clearQueued() {
        this.queued = null;
    }

    public void trackBudget(Runnable release) {
        if (release != null) {
            this.budgetReleases.add(release);
        }
    }

    public void releaseBudgets() {
        List<Runnable> copy;
        synchronized (this.budgetReleases) {
            copy = new ArrayList<>(this.budgetReleases);
            this.budgetReleases.clear();
        }
        for (Runnable release : copy) {
            release.run();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide()) {
            NpcBrain.abandon(this);
        }
        super.remove(reason);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<AiNpcEntity> controller = new AnimationController<>(this, "main", 5, state -> {
            if (state.isMoving()) {
                return state.setAndContinue(WALK);
            }
            return state.setAndContinue(IDLE);
        });
        // One-shot reactions, played via triggerAnim("main", name) when the player
        // interacts. They take over the controller, then fall back to idle/walk.
        controller.triggerableAnim("pat_head", RawAnimation.begin().thenPlay("pat_head"));
        controller.triggerableAnim("hold_hand", RawAnimation.begin().thenPlay("hold_hand"));
        controller.triggerableAnim("touch_face", RawAnimation.begin().thenPlay("touch_face"));
        controller.triggerableAnim("gift_react", RawAnimation.begin().thenPlay("gift_react"));
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
