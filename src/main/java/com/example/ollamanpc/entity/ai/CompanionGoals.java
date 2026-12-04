package com.example.ollamanpc.entity.ai;

import com.example.ollamanpc.ai.behavior.FollowDecision;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.world.CompanionData;
import com.example.ollamanpc.world.CompanionMover;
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
 * 0 Float — already registered. In water.
 * 1 Flee — health is low, or she is in lava. Leave the dangerous block.
 * 2 Wait — dialogue panel, bound player sneaking, or /ollamanpc wait.
 *   Holds MOVE and LOOK, so Follow cannot run while the panel is open.
 * 3 Follow — path at 2–4 blocks; teleport when far, stuck, unloaded, or across dimensions.
 * 4 Look at a nearby hostile. Does not attack.
 * 5 Look at the player.
 * 6 Random look.
 * 7 Return home — only while follow is turned off.
 */
public final class CompanionGoals {

    public static Goal flee(AiNpcEntity npc) {
        return new FleeGoal(npc);
    }

    public static Goal wait(AiNpcEntity npc) {
        return new WaitGoal(npc);
    }

    public static Goal follow(AiNpcEntity npc) {
        return new FollowGoal(npc);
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

    private static final class FleeGoal extends Goal {
        private final AiNpcEntity npc;

        private FleeGoal(AiNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            ModConfig.Snapshot config = ModConfig.snapshot();
            return this.npc.isInLava() || this.npc.getHealth() <= config.fleeBelowHealth();
        }

        @Override
        public void tick() {
            Monster threat = nearestThreat();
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

        @Nullable
        private Monster nearestThreat() {
            List<Monster> monsters = this.npc.level().getEntitiesOfClass(
                    Monster.class, this.npc.getBoundingBox().inflate(8.0D));
            Monster nearest = null;
            double best = Double.MAX_VALUE;
            for (Monster monster : monsters) {
                double distance = monster.distanceToSqr(this.npc);
                if (distance < best) {
                    best = distance;
                    nearest = monster;
                }
            }
            return nearest;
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
                if (this.npc.level() instanceof ServerLevel level) {
                    CompanionMover.bring(level.getServer(), player);
                }
                this.stuckTicks = 0;
                return;
            }
            Vec3 away = this.npc.position().subtract(player.position());
            if (away.lengthSqr() < 0.01D) {
                away = new Vec3(3.0D, 0.0D, 0.0D);
            } else {
                away = away.normalize().scale(3.0D);
            }
            this.npc.getNavigation().moveTo(
                    player.getX() + away.x, player.getY(), player.getZ() + away.z, 1.1D);
        }

        private FollowDecision.Action action() {
            ServerPlayer player = boundPlayer(this.npc);
            if (player == null) {
                return FollowDecision.Action.NONE;
            }
            ModConfig.Snapshot config = ModConfig.snapshot();
            boolean sameDimension = this.npc.level().dimension().equals(player.level().dimension());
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
                    this.running);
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
            this.threat = nearest();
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

        @Nullable
        private Monster nearest() {
            List<Monster> monsters = this.npc.level().getEntitiesOfClass(
                    Monster.class, this.npc.getBoundingBox().inflate(8.0D));
            return monsters.isEmpty() ? null : monsters.get(0);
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
            if (ModConfig.snapshot().followEnabled() || !this.npc.hasHome()) {
                return false;
            }
            BlockPos home = this.npc.homePos();
            return home != null && this.npc.distanceToSqr(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D) > 24.0D * 24.0D;
        }

        @Override
        public void tick() {
            BlockPos home = this.npc.homePos();
            if (home != null) {
                this.npc.getNavigation().moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 0.7D);
            }
        }
    }

    private CompanionGoals() {
    }
}
