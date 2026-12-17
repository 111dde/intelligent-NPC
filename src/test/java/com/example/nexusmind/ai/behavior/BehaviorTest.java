package com.example.nexusmind.ai.behavior;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BehaviorTest {

    @Test
    void nearFollowPathsAndAFarOrOtherDimensionTeleports() {
        assertEquals(FollowDecision.Action.NONE, choose(2.0D, true, true, 0, false));
        assertEquals(FollowDecision.Action.PATH, choose(8.0D, true, true, 0, false));
        assertEquals(FollowDecision.Action.PATH, choose(4.0D, true, true, 0, true));
        assertEquals(FollowDecision.Action.TELEPORT, choose(40.0D, true, true, 0, false));
        assertEquals(FollowDecision.Action.TELEPORT, choose(3.0D, false, true, 0, false));
        assertEquals(FollowDecision.Action.TELEPORT, choose(3.0D, true, false, 0, false));
        assertEquals(FollowDecision.Action.NONE, choose(40.0D, true, true, 0, false, true));
    }

    @Test
    void stuckPathingTeleportsOnlyAfterSheHasFallenBehind() {
        int stuck = FollowDecision.STUCK_SECONDS * 20;
        assertEquals(FollowDecision.Action.PATH, choose(8.0D, true, true, stuck - 1, true));
        assertEquals(FollowDecision.Action.TELEPORT, choose(8.0D, true, true, stuck, true));
        assertEquals(FollowDecision.Action.NONE, choose(2.0D, true, true, stuck, true));
    }

    @Test
    void landingCandidatesStayTwoToFourBlocksAway() {
        List<int[]> spots = LandingSpots.candidates(10, 20);
        assertFalse(spots.isEmpty());
        for (int[] spot : spots) {
            double distance = Math.hypot(spot[0] - 10, spot[1] - 20);
            assertTrue(distance >= 2.0D - 0.01D);
            assertTrue(distance <= 4.0D + 0.6D);
        }
    }

    @Test
    void affinityTiersAnnounceOnceAndAJumpUsesTheHighest() {
        AffinityTiers.Result first = AffinityTiers.claim(0, 30.0F);
        assertEquals(25, first.tier());
        assertEquals(0, AffinityTiers.claim(first.told(), 40.0F).tier());
        AffinityTiers.Result jump = AffinityTiers.claim(0, 80.0F);
        assertEquals(75, jump.tier());
        assertEquals(0, AffinityTiers.claim(jump.told(), 90.0F).tier());
    }

    @Test
    void idleWanderAndRestNeedQuietConditions() {
        assertFalse(IdleBehavior.canWander(true, true, 3.0D, 0.0D, 200));
        assertFalse(IdleBehavior.canWander(false, true, 3.0D, 0.2D, 200));
        assertTrue(IdleBehavior.canWander(false, true, 3.0D, 0.0D, IdleBehavior.STILL_SECONDS * 20));
        assertFalse(IdleBehavior.canRest(false, true, false, 0));
        assertTrue(IdleBehavior.canRest(false, true, true, 0));
        assertTrue(IdleBehavior.canRest(false, false, false, 0));
        assertFalse(IdleBehavior.canRest(false, false, true, 2));
        assertTrue(IdleBehavior.dailyBlocked(false, false, true, false, false));
    }

    @Test
    void worldEdgesFireOncePerChange() {
        assertTrue(BehaviorSignals.healthDropped(false, 5.0F));
        assertFalse(BehaviorSignals.healthDropped(true, 4.0F));
        assertFalse(BehaviorSignals.healthDropped(false, 0.0F));
        assertTrue(BehaviorSignals.enteredNight(false, true, false));
        assertFalse(BehaviorSignals.enteredNight(false, true, true));
        assertFalse(BehaviorSignals.enteredNight(true, true, false));
        assertTrue(BehaviorSignals.rainStarted(false, true));
        assertFalse(BehaviorSignals.rainStarted(true, true));
        assertFalse(BehaviorSignals.cooledDown(10, 20));
        assertTrue(BehaviorSignals.cooledDown(20, 20));
    }

    private static FollowDecision.Action choose(double distance, boolean sameDimension, boolean loaded,
                                                int stuckTicks, boolean alreadyFollowing) {
        return choose(distance, sameDimension, loaded, stuckTicks, alreadyFollowing, false);
    }

    private static FollowDecision.Action choose(double distance, boolean sameDimension, boolean loaded,
                                                int stuckTicks, boolean alreadyFollowing, boolean waiting) {
        return FollowDecision.choose(true, waiting, 10.0D, 0.0D, distance,
                sameDimension, loaded, stuckTicks, 32, alreadyFollowing);
    }
}
