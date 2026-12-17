package com.example.nexusmind.ai.memory;

/** Which relation facts are allowed to be stored. */
public final class RelationLedger {

    public static final int MAX = 32;
    public static final float MIN_CONFIDENCE = 0.5F;

    public static boolean accept(RelationFact fact) {
        if (fact == null || fact.text() == null || fact.text().isBlank()) {
            return false;
        }
        if (fact.source() == null || fact.source().isBlank()
                || RelationFact.SOURCE_MODEL.equals(fact.source())) {
            return false;
        }
        return fact.confidence() >= MIN_CONFIDENCE;
    }

    private RelationLedger() {
    }
}
