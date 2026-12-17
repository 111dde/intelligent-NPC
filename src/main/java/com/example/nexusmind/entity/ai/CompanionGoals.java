package com.example.nexusmind.entity.ai;

import com.example.nexusmind.ai.behavior.FollowDecision;
import com.example.nexusmind.ai.behavior.IdleBehavior;
import com.example.nexusmind.ai.behavior.RelationStage;
import com.example.nexusmind.config.ModConfig;
import com.example.nexusmind.entity.AiNpcEntity;
import com.example.nexusmind.world.CompanionData;
import com.example.nexusmind.world.CompanionEvents;
import com.example.nexusmind.world.CompanionMover;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;

/**
 * Goal order is stable. A smaller number runs first and blocks later goals
 * that share a flag.
 * <p>
 * 0 Float — already registered.
 * 1 Flee — lava or low health.
 * 2 Wait — panel, sneak, or ordered wait.
 * 3 Combat assist — look and back away. No attack.
 * 4 Follow — path / teleport.
 * 5 Sit — ordered. Interrupted by follow when sit is cleared.
 * 6 Rest — night and safe.
 * 7 Wander — player standing still nearby.
 * 8 Look at threat when assist is off.
 * 9 Look at player / 10 random look — registered on the entity.
 * 11 Return home — ordered go-home, or spawn home while follow is off.
 */
public final class CompanionGoals {

    public static Goal flee(AiNpcEntity npc) {
        return new FleeGoal(npc);
    }

    public static Goal wait(AiNpcEntity npc) {
        return new WaitGoal(npc);
    }

    public static Goal combatAssist(AiNpcEntity npc) {
        return new CombatAssistGoal(npc);
    }

    public static Goal follow(AiNpcEntity npc) {
        return new FollowGoal(npc);
    }

    public static Goal sit(AiNpcEntity npc) {
        return new SitGoal(npc);
    }

    public static Goal rest(AiNpcEntity npc) {
        return new RestGoal(npc);
    }

    public static Goal wander(AiNpcEntity npc) {
        return new WanderGoal(npc);
    }

    public static Goal lookAtThreat(AiNpcEntity npc) {
        return new LookAtThreatGoal(npc);
    }

    public static Goal returnHome(AiNpcEntity npc) {
        return new ReturnHomeGoal(npc);
    }

    @Nullable
    private static ServerPlayer boundPlayer(AiNpcEntity npc) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return null;
        }
        var id = CompanionData.get(level.getServer()).boundPlayerUuid();
        if (id == null) {
            return null;
        }
        Player player = level.getServer().getPlayerList().getPlayer(id);
        if (!(player instanceof ServerPlayer serverPlayer) || !serverPlayer.isAlive() || serverPlayer.isSpectator()) {
            return null;
        }
        return serverPlayer;
    }

    private static boolean fleeing(AiNpcEntity npc) {
        ModConfig.Snapshot config = ModConfig.snapshot();
        return npc.isInLava() || npc.getHealth() <= config.fleeBelowHealth();
    }

    private static boolean dailyBlocked(AiNpcEntity npc) {
        return IdleBehavior.dailyBlocked(
                npc.isPanelOpen(),
                npc.isOrderedWait(),
                npc.isOrderedSit(),
                npc.isOrderedGoHome(),
                fleeing(npc));
    }

    @Nullable
    private static Monster nearestMonster(AiNpcEntity npc, double range) {
        List<Monster> monsters = npc.level().getEntitiesOfClass(
                Monster.class, npc.getBoundingBox().inflate(range));
        Monster nearest = null;
        double best = Double.MAX_VALUE;
        for (Monster monster : monsters) {
            if (!monster.isAlive()) {
                continue;
            }
            double distance = monster.distanceToSqr(npc);
            if (distance < best) {
                best = distance;
                nearest = monster;
            }
        }
        return nearest;
    }

    private static final class FleeGoal extends Goal {
        private final AiNpcEntity npc;

        private FleeGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return fleeing(this.npc);
        }

        @Override
        public void tick() {
            Monster threat = nearestMonster(this.npc, 8.0D);
            if (threat != null) {
                Vec3 away = this.npc.position().subtract(threat.position()).normalize().scale(6.0D);
                this.npc.getNavigation().moveTo(
                        this.npc.getX() + away.x, this.npc.getY(), this.npc.getZ() + away.z, 1.2D);
                return;
            }
            if (this.npc.isInLava()) {
                this.npc.getNavigation().moveTo(
                        this.npc.getX() + this.npc.getRandom().nextInt(7) - 3,
                        this.npc.getY(),
                        this.npc.getZ() + this.npc.getRandom().nextInt(7) - 3,
                        1.2D);
            } else {
                this.npc.getNavigation().stop();
            }
        }
    }

    private static final class WaitGoal extends Goal {
        private final AiNpcEntity npc;

        private WaitGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return waiting();
        }

        @Override
        public boolean canContinueToUse() {
            return waiting();
        }

        @Override
        public void tick() {
            this.npc.getNavigation().stop();
            ServerPlayer player = boundPlayer(this.npc);
            if (player != null) {
                this.npc.getLookControl().setLookAt(player, 30.0F, 30.0F);
            }
        }

        private boolean waiting() {
            if (this.npc.isPanelOpen() || this.npc.isOrderedWait()) {
                return true;
            }
            ServerPlayer player = boundPlayer(this.npc);
            return player != null && player.isCrouching() && this.npc.distanceTo(player) <= 8.0D;
        }
    }

    private static final class CombatAssistGoal extends Goal {
        private final AiNpcEntity npc;
        @Nullable
        private Monster threat;

        private CombatAssistGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!ModConfig.snapshot().combatAssist() || fleeing(this.npc)) {
                return false;
            }
            if (this.npc.isPanelOpen() || this.npc.isOrderedWait() || this.npc.isOrderedSit()) {
                return false;
            }
            this.threat = nearestMonster(this.npc, 10.0D);
            return this.threat != null;
        }

        @Override
        public boolean canContinueToUse() {
            return ModConfig.snapshot().combatAssist()
                    && this.threat != null
                    && this.threat.isAlive()
                    && this.npc.distanceTo(this.threat) <= 12.0D
                    && !this.npc.isPanelOpen()
                    && !this.npc.isOrderedWait()
                    && !this.npc.isOrderedSit();
        }

        @Override
        public void start() {
            CompanionEvents.onCombatAlert(this.npc);
        }

        @Override
        public void tick() {
            if (this.threat == null) {
                return;
            }
            this.npc.getLookControl().setLookAt(this.threat, 30.0F, 30.0F);
            if (this.npc.distanceTo(this.threat) < 6.0D) {
                Vec3 away = this.npc.position().subtract(this.threat.position()).normalize().scale(4.0D);
                this.npc.getNavigation().moveTo(
                        this.npc.getX() + away.x, this.npc.getY(), this.npc.getZ() + away.z, 1.05D);
            } else {
                this.npc.getNavigation().stop();
            }
        }
    }

    private static final class FollowGoal extends Goal {
        private final AiNpcEntity npc;
        private int stuckTicks;
        private boolean running;
        private Vec3 lastPos = Vec3.ZERO;

        private FollowGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            this.running = false;
            return action() != FollowDecision.Action.NONE;
        }

        @Override
        public boolean canContinueToUse() {
            this.running = true;
            return action() != FollowDecision.Action.NONE;
        }

        @Override
        public void stop() {
            this.npc.getNavigation().stop();
            this.npc.setSprinting(false);
            this.stuckTicks = 0;
            this.running = false;
        }

        @Override
        public void tick() {
            ServerPlayer player = boundPlayer(this.npc);
            if (player == null) {
                return;
            }
            if (this.npc.position().distanceTo(this.lastPos) < 0.2D) {
                this.stuckTicks++;
            } else {
                this.stuckTicks = 0;
            }
            this.lastPos = this.npc.position();
            if (action() == FollowDecision.Action.TELEPORT) {
                this.npc.setSprinting(false);
                if (this.npc.level() instanceof ServerLevel level) {
                    CompanionMover.bring(level.getServer(), player);
                }
                this.stuckTicks = 0;
                return;
            }
            RelationStage.Id stage = RelationStage.of(this.npc.affinity());
            double standoff = this.npc.isCareApproaching()
                    ? 1.5D
                    : RelationStage.followStop(stage);
            double distance = this.npc.distanceTo(player);
            Vec3 away = this.npc.position().subtract(player.position());
            if (away.lengthSqr() < 0.01D) {
                away = new Vec3(standoff, 0.0D, 0.0D);
            } else {
                away = away.normalize().scale(standoff);
            }
            // Match the player's pace: walk nearby, sprint when they sprint or fall behind.
            boolean sprintFollow = player.isSprinting() || distance > 6.0D;
            double speed = !sprintFollow ? 1.05D
                    : distance > 12.0D ? 1.6D
                    : distance > 8.0D ? 1.45D
                    : 1.35D;
            this.npc.setSprinting(sprintFollow && distance > standoff + 0.4D);
            this.npc.getNavigation().moveTo(
                    player.getX() + away.x, player.getY(), player.getZ() + away.z, speed);
            tryJumpWithPlayer(player, distance);
        }

        /** Step up / jump when the player climbs or hops while she is still nearby. */
        private void tryJumpWithPlayer(ServerPlayer player, double distance) {
            if (!this.npc.onGround() || distance > 5.5D) {
                return;
            }
            double dy = player.getY() - this.npc.getY();
            boolean playerAbove = dy > 0.55D;
            boolean playerJumping = !player.onGround() && player.getDeltaMovement().y > 0.05D;
            boolean pathBlocked = this.stuckTicks >= 8 && dy > -0.25D;
            if (playerAbove || playerJumping || pathBlocked) {
                this.npc.getJumpControl().jump();
            }
        }

        private FollowDecision.Action action() {
            if (this.npc.isOrderedSit() || this.npc.isOrderedGoHome() || this.npc.isOrderedWait()
                    || this.npc.isPanelOpen()) {
                return FollowDecision.Action.NONE;
            }
            ServerPlayer player = boundPlayer(this.npc);
            if (player == null) {
                return FollowDecision.Action.NONE;
            }
            ModConfig.Snapshot config = ModConfig.snapshot();
            boolean sameDimension = this.npc.level().dimension().equals(player.level().dimension());
            RelationStage.Id stage = RelationStage.of(this.npc.affinity());
            double start = this.npc.isCareApproaching() ? 2.0D : RelationStage.followStart(stage);
            double stop = this.npc.isCareApproaching() ? 1.5D : RelationStage.followStop(stage);
            return FollowDecision.choose(
                    config.followEnabled(),
                    false,
                    this.npc.affinity(),
                    config.followMinAffinity(),
                    sameDimension ? this.npc.distanceTo(player) : config.followTeleportBlocks(),
                    sameDimension,
                    true,
                    this.stuckTicks,
                    config.followTeleportBlocks(),
                    this.running,
                    start,
                    stop);
        }
    }

    private static final class SitGoal extends Goal {
        private final AiNpcEntity npc;

        private SitGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.npc.isOrderedSit() && !this.npc.isPanelOpen() && !fleeing(this.npc);
        }

        @Override
        public void start() {
            this.npc.setResting(false);
            this.npc.getNavigation().stop();
        }

        @Override
        public void tick() {
            this.npc.getNavigation().stop();
        }
    }

    private static final class RestGoal extends Goal {
        private final AiNpcEntity npc;

        private RestGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (dailyBlocked(this.npc)) {
                return false;
            }
            if (ModConfig.snapshot().followEnabled()) {
                ServerPlayer player = boundPlayer(this.npc);
                if (player == null
                        || this.npc.distanceTo(player) > IdleBehavior.PLAYER_NEAR
                        || this.npc.playerStillTicks() < IdleBehavior.STILL_SECONDS * 20) {
                    return false;
                }
            }
            boolean day = this.npc.level().isDay();
            boolean sheltered = !this.npc.level().canSeeSky(this.npc.blockPosition());
            int hostiles = this.npc.level().getEntitiesOfClass(
                    Monster.class, this.npc.getBoundingBox().inflate(12.0D)).size();
            return IdleBehavior.canRest(false, day, sheltered, hostiles);
        }

        @Override
        public void start() {
            this.npc.setResting(true);
            this.npc.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.npc.setResting(false);
        }

        @Override
        public void tick() {
            this.npc.getNavigation().stop();
        }
    }

    private static final class WanderGoal extends Goal {
        private final AiNpcEntity npc;
        private int cooldown;

        private WanderGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.cooldown > 0) {
                this.cooldown--;
                return false;
            }
            if (dailyBlocked(this.npc)) {
                return false;
            }
            ServerPlayer player = boundPlayer(this.npc);
            if (player == null) {
                return false;
            }
            return IdleBehavior.canWander(
                    false,
                    ModConfig.snapshot().followEnabled(),
                    this.npc.distanceTo(player),
                    player.getDeltaMovement().horizontalDistance(),
                    this.npc.playerStillTicks());
        }

        @Override
        public void start() {
            ServerPlayer player = boundPlayer(this.npc);
            if (player == null) {
                return;
            }
            double angle = this.npc.getRandom().nextDouble() * Math.PI * 2.0D;
            double radius = 2.0D + this.npc.getRandom().nextDouble() * (IdleBehavior.WANDER_RADIUS - 2.0D);
            this.npc.getNavigation().moveTo(
                    player.getX() + Math.cos(angle) * radius,
                    player.getY(),
                    player.getZ() + Math.sin(angle) * radius,
                    0.85D);
            this.cooldown = 40 + this.npc.getRandom().nextInt(40);
        }

        @Override
        public boolean canContinueToUse() {
            return this.npc.getNavigation().isInProgress();
        }
    }

    private static final class LookAtThreatGoal extends Goal {
        private final AiNpcEntity npc;
        @Nullable
        private LivingEntity threat;

        private LookAtThreatGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (ModConfig.snapshot().combatAssist()) {
                return false;
            }
            this.threat = nearestMonster(this.npc, 8.0D);
            return this.threat != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.threat != null && this.threat.isAlive() && this.npc.distanceTo(this.threat) <= 8.0D;
        }

        @Override
        public void tick() {
            if (this.threat != null) {
                this.npc.getLookControl().setLookAt(this.threat, 30.0F, 30.0F);
            }
        }
    }

    private static final class ReturnHomeGoal extends Goal {
        private final AiNpcEntity npc;

        private ReturnHomeGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            BlockPos home = target();
            if (home == null) {
                return false;
            }
            if (this.npc.isOrderedGoHome()) {
                return true;
            }
            if (ModConfig.snapshot().followEnabled() || this.npc.isOrderedSit() || this.npc.isOrderedWait()) {
                return false;
            }
            return this.npc.distanceToSqr(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D) > 24.0D * 24.0D;
        }

        @Override
        public boolean canContinueToUse() {
            BlockPos home = target();
            if (home == null) {
                return false;
            }
            if (this.npc.isOrderedGoHome()) {
                return this.npc.distanceToSqr(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D) > 2.25D;
            }
            return canUse();
        }

        @Override
        public void tick() {
            BlockPos home = target();
            if (home == null) {
                return;
            }
            String homeDim = this.npc.hasPlayerHome() ? this.npc.playerHomeDimension() : "";
            String here = this.npc.level().dimension().location().toString();
            if (!homeDim.isBlank() && !homeDim.equals(here)) {
                if (!(this.npc.level() instanceof ServerLevel level)) {
                    return;
                }
                ServerLevel destination = CompanionMover.levelOf(level.getServer(), homeDim);
                if (destination == null) {
                    this.npc.setOrderedGoHome(false);
                    return;
                }
                CompanionMover.bringNear(level.getServer(), this.npc, destination, home, this.npc.getYRot());
                return;
            }
            this.npc.getNavigation().moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 0.85D);
            if (this.npc.isOrderedGoHome()
                    && this.npc.distanceToSqr(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D) <= 2.25D) {
                this.npc.setOrderedGoHome(false);
                this.npc.getNavigation().stop();
            }
        }

        @Nullable
        private BlockPos target() {
            if (this.npc.isOrderedGoHome() || this.npc.hasPlayerHome()) {
                return this.npc.destinationHome();
            }
            return this.npc.homePos();
        }
    }

    private CompanionGoals() {
    }
}
