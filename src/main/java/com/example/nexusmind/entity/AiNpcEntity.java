package com.example.nexusmind.entity;

import com.example.nexusmind.ai.Conversation;
import com.example.nexusmind.ai.NpcBrain;
import com.example.nexusmind.ai.QueuedTalk;
import com.example.nexusmind.ai.RequestGate;
import com.example.nexusmind.ai.behavior.CompanionPouch;
import com.example.nexusmind.ai.behavior.RelationStage;
import com.example.nexusmind.ai.memory.DialogueSession;
import com.example.nexusmind.ai.memory.RoleState;
import com.example.nexusmind.ai.memory.Sessions;
import com.example.nexusmind.config.ModConfig;
import com.example.nexusmind.persona.Persona;
import com.example.nexusmind.persona.PersonaRegistry;
import com.example.nexusmind.entity.ai.CompanionGoals;
import com.example.nexusmind.world.CompanionEvents;
import com.example.nexusmind.world.CompanionTracker;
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
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation SIT = RawAnimation.begin().thenLoop("sit");
    private static final RawAnimation REST = RawAnimation.begin().thenLoop("rest");

    public static final byte POSE_STAND = 0;
    public static final byte POSE_SIT = 1;
    public static final byte POSE_REST = 2;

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
    private static final EntityDataAccessor<Byte> DATA_POSE =
            SynchedEntityData.defineId(AiNpcEntity.class, EntityDataSerializers.BYTE);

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
    private boolean orderedSit;
    private boolean orderedGoHome;
    private boolean hasHome;
    private BlockPos homePos = BlockPos.ZERO;
    private boolean hasPlayerHome;
    private BlockPos playerHomePos = BlockPos.ZERO;
    private String playerHomeDimension = "";
    private final CompanionPouch pouch = new CompanionPouch();
    private int playerStillTicks;
    private long teleportNotBefore;
    private long careApproachUntil;

    public AiNpcEntity(EntityType<? extends AiNpcEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        applyPersonaName();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.JUMP_STRENGTH, 0.52D);
    }

    @Override
    protected void registerGoals() {
        // 0 float, 1 flee, 2 wait, 3 combat assist, 4 follow,
        // 5 sit, 6 rest, 7 wander, 8 look threat, 9 player, 10 glance, 11 home.
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, CompanionGoals.flee(this));
        this.goalSelector.addGoal(2, CompanionGoals.wait(this));
        this.goalSelector.addGoal(3, CompanionGoals.combatAssist(this));
        this.goalSelector.addGoal(4, CompanionGoals.follow(this));
        this.goalSelector.addGoal(5, CompanionGoals.sit(this));
        this.goalSelector.addGoal(6, CompanionGoals.rest(this));
        this.goalSelector.addGoal(7, CompanionGoals.wander(this));
        this.goalSelector.addGoal(8, CompanionGoals.lookAtThreat(this));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(11, CompanionGoals.returnHome(this));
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
        builder.define(DATA_POSE, POSE_STAND);
    }

    public String personaId() {
        return PersonaRegistry.canonicalize(this.entityData.get(DATA_PERSONA));
    }

    public Persona persona() {
        return PersonaRegistry.get(personaId());
    }

    public void setPersona(String id) {
        String resolved = PersonaRegistry.canonicalize(id);
        this.entityData.set(DATA_PERSONA, PersonaRegistry.exists(resolved) ? resolved : PersonaRegistry.DEFAULT_ID);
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
        if (!this.level().isClientSide) {
            this.roleState.setRelation(RelationStage.label(RelationStage.of(affinity())));
            if (affinity() > before) {
                CompanionEvents.onAffinity(this, affinity());
            }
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
            tickPlayerStill();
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
        tag.putBoolean("OrderedSit", this.orderedSit);
        tag.putBoolean("OrderedGoHome", this.orderedGoHome);
        tag.putBoolean("HasPlayerHome", this.hasPlayerHome);
        tag.putInt("PlayerHomeX", this.playerHomePos.getX());
        tag.putInt("PlayerHomeY", this.playerHomePos.getY());
        tag.putInt("PlayerHomeZ", this.playerHomePos.getZ());
        tag.putString("PlayerHomeDimension", this.playerHomeDimension);
        tag.put("Pouch", this.pouch.save(this.registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_PERSONA, PersonaRegistry.canonicalize(tag.getString("Persona")));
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
        this.orderedSit = tag.getBoolean("OrderedSit");
        this.orderedGoHome = tag.getBoolean("OrderedGoHome");
        this.hasPlayerHome = tag.getBoolean("HasPlayerHome");
        if (this.hasPlayerHome) {
            this.playerHomePos = new BlockPos(
                    tag.getInt("PlayerHomeX"), tag.getInt("PlayerHomeY"), tag.getInt("PlayerHomeZ"));
            this.playerHomeDimension = tag.getString("PlayerHomeDimension");
        }
        if (tag.contains("Pouch", Tag.TAG_COMPOUND)) {
            this.pouch.load(tag.getCompound("Pouch"), this.registryAccess());
        }
        applyPersonaName();
        syncIdlePose();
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
        if (orderedWait) {
            this.orderedSit = false;
            this.orderedGoHome = false;
            setResting(false);
            syncIdlePose();
        }
    }

    public boolean isOrderedSit() {
        return this.orderedSit;
    }

    public void setOrderedSit(boolean orderedSit) {
        this.orderedSit = orderedSit;
        if (orderedSit) {
            this.orderedWait = false;
            this.orderedGoHome = false;
            setResting(false);
            setSyncedPose(POSE_SIT);
        } else {
            syncIdlePose();
        }
    }

    public boolean isOrderedGoHome() {
        return this.orderedGoHome;
    }

    public void setOrderedGoHome(boolean orderedGoHome) {
        this.orderedGoHome = orderedGoHome;
        if (orderedGoHome) {
            this.orderedWait = false;
            this.orderedSit = false;
            setResting(false);
            syncIdlePose();
        }
    }

    public void resumeOrders() {
        this.orderedWait = false;
        this.orderedSit = false;
        this.orderedGoHome = false;
        setResting(false);
        syncIdlePose();
    }

    public boolean isSittingPose() {
        return this.entityData.get(DATA_POSE) == POSE_SIT;
    }

    public boolean isRestingPose() {
        return this.entityData.get(DATA_POSE) == POSE_REST;
    }

    public void setResting(boolean resting) {
        if (this.level().isClientSide) {
            return;
        }
        if (resting) {
            if (!this.orderedSit) {
                setSyncedPose(POSE_REST);
            }
        } else if (!this.orderedSit) {
            setSyncedPose(POSE_STAND);
        }
    }

    private void syncIdlePose() {
        if (!this.level().isClientSide) {
            setSyncedPose(this.orderedSit ? POSE_SIT : POSE_STAND);
        }
    }

    private void setSyncedPose(byte pose) {
        this.entityData.set(DATA_POSE, pose);
    }

    public boolean hasHome() {
        return this.hasHome;
    }

    public BlockPos homePos() {
        return this.hasHome ? this.homePos : null;
    }

    public boolean hasPlayerHome() {
        return this.hasPlayerHome;
    }

    public BlockPos playerHomePos() {
        return this.hasPlayerHome ? this.playerHomePos : null;
    }

    public String playerHomeDimension() {
        return this.playerHomeDimension;
    }

    public void setPlayerHome(String dimension, BlockPos pos) {
        if (dimension == null || dimension.isBlank() || pos == null) {
            return;
        }
        this.hasPlayerHome = true;
        this.playerHomeDimension = dimension;
        this.playerHomePos = pos.immutable();
    }

    public BlockPos destinationHome() {
        if (this.hasPlayerHome) {
            return this.playerHomePos;
        }
        return homePos();
    }

    public CompanionPouch pouch() {
        return this.pouch;
    }

    public int playerStillTicks() {
        return this.playerStillTicks;
    }

    public void beginCareApproach(int ticks) {
        if (this.level().isClientSide || ticks <= 0) {
            return;
        }
        this.careApproachUntil = this.level().getGameTime() + ticks;
    }

    public boolean isCareApproaching() {
        return this.level().getGameTime() < this.careApproachUntil;
    }

    private void tickPlayerStill() {
        if (!(this.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        var bound = CompanionTracker.findBoundPlayer(level.getServer());
        if (bound == null || this.distanceTo(bound) > 12.0D) {
            this.playerStillTicks = 0;
            return;
        }
        if (bound.getDeltaMovement().horizontalDistanceSqr() > 0.0025D) {
            this.playerStillTicks = 0;
        } else {
            this.playerStillTicks++;
        }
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
            if (isSittingPose()) {
                return state.setAndContinue(SIT);
            }
            if (isRestingPose()) {
                return state.setAndContinue(REST);
            }
            if (state.isMoving()) {
                return state.setAndContinue(this.isSprinting() ? RUN : WALK);
            }
            return state.setAndContinue(IDLE);
        });
        // One-shot reactions, played via triggerAnim("main", name) when the player
        // interacts. They take over the controller, then fall back to idle/walk.
        controller.triggerableAnim("pat_head", RawAnimation.begin().thenPlay("pat_head"));
        controller.triggerableAnim("hold_hand", RawAnimation.begin().thenPlay("hold_hand"));
        controller.triggerableAnim("touch_face", RawAnimation.begin().thenPlay("touch_face"));
        controller.triggerableAnim("gift_react", RawAnimation.begin().thenPlay("gift_react"));
        controller.triggerableAnim("mood_care", RawAnimation.begin().thenPlay("mood_care"));
        controller.triggerableAnim("mood_attached", RawAnimation.begin().thenPlay("mood_attached"));
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
