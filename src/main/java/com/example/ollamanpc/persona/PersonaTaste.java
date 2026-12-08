package com.example.ollamanpc.persona;

/**
 * Gift preference from persona JSON lists. Model output never changes these lists.
 */
public final class PersonaTaste {

    public enum Kind {
        LIKED,
        DISLIKED,
        NEUTRAL
    }

    /**
     * @param flowerFallback true when the item is a flower and the persona left likedItems empty
     * @param decayFallback true for wither rose / rotten flesh when dislikedItems is empty
     */
    public static Kind of(Persona persona, String itemId, boolean flowerFallback, boolean decayFallback) {
        if (persona == null || itemId == null || itemId.isBlank()) {
            return Kind.NEUTRAL;
        }
        if (persona.dislikedItems().contains(itemId)) {
            return Kind.DISLIKED;
        }
        if (persona.likedItems().contains(itemId)) {
            return Kind.LIKED;
        }
        if (persona.dislikedItems().isEmpty() && decayFallback) {
            return Kind.DISLIKED;
        }
        if (persona.likedItems().isEmpty() && flowerFallback) {
            return Kind.LIKED;
        }
        return Kind.NEUTRAL;
    }

    private PersonaTaste() {
    }
}
