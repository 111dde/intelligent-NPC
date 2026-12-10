package com.example.ollamanpc.world;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Pure bind rule: unbound world accepts the first writer; afterwards only the
 * bound UUID may change memory / persona / actions. Safe for unit tests.
 */
public final class BoundPlayerGate {

    public static boolean mayWrite(@Nullable UUID playerId, @Nullable UUID boundId) {
        if (playerId == null) {
            return false;
        }
        return boundId == null || boundId.equals(playerId);
    }

    private BoundPlayerGate() {
    }
}
