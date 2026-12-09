package com.example.ollamanpc.ai.behavior;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelationTest {

    @Test
    void stagesMatchAffinityBands() {
        assertEquals(RelationStage.Id.STRANGER, RelationStage.of(0.0F));
        assertEquals(RelationStage.Id.STRANGER, RelationStage.of(24.9F));
        assertEquals(RelationStage.Id.FAMILIAR, RelationStage.of(25.0F));
        assertEquals(RelationStage.Id.CLOSE, RelationStage.of(50.0F));
        assertEquals(RelationStage.Id.TRUSTED, RelationStage.of(75.0F));
        assertEquals("亲近", RelationStage.label(RelationStage.Id.CLOSE));
    }

    @Test
    void higherStagesStandCloser() {
        assertTrue(RelationStage.followStart(RelationStage.Id.STRANGER)
                > RelationStage.followStart(RelationStage.Id.TRUSTED));
        assertTrue(RelationStage.followStop(RelationStage.Id.STRANGER)
                > RelationStage.followStop(RelationStage.Id.TRUSTED));
        assertFalse(RelationStage.allowsGreeting(RelationStage.Id.STRANGER));
        assertTrue(RelationStage.allowsGreeting(RelationStage.Id.FAMILIAR));
        assertTrue(RelationStage.allowsProactiveCare(RelationStage.Id.CLOSE));
        assertFalse(RelationStage.allowsProactiveCare(RelationStage.Id.FAMILIAR));
    }

    @Test
    void repeatedActionBlocksAffinityGain() {
        AffinityCooldown cooldown = new AffinityCooldown();
        AffinityGain.Outcome first = AffinityGain.apply(cooldown, "gift", 100L, 1.0D);
        assertFalse(first.blocked());
        assertEquals(1.0D, first.applied());

        AffinityGain.Outcome again = AffinityGain.apply(cooldown, "gift", 120L, 1.0D);
        assertTrue(again.blocked());
        assertEquals(0.0D, again.applied());

        AffinityGain.Outcome later = AffinityGain.apply(
                cooldown, "gift", 100L + AffinityGain.COOLDOWN_TICKS, 1.0D);
        assertFalse(later.blocked());
        assertEquals(1.0D, later.applied());
    }

    @Test
    void followDecisionUsesStageDistances() {
        assertEquals(FollowDecision.Action.NONE,
                FollowDecision.choose(true, false, 10, 0, 6.0D, true, true, 0, 32, false, 8.0D, 5.0D));
        assertEquals(FollowDecision.Action.PATH,
                FollowDecision.choose(true, false, 10, 0, 6.0D, true, true, 0, 32, false, 5.0D, 2.5D));
    }
}
