package com.example.nexusmind.persona;

/**
 * Stage events that tell the model how this persona takes a gift or touch.
 * Text comes from the persona id, not from the model.
 */
public final class PersonaReactions {

    public static String giftEvent(String personaId, String itemName, boolean disliked) {
        String name = itemName == null || itemName.isBlank() ? "东西" : itemName;
        if ("yukino".equals(personaId)) {
            return disliked
                    ? "（玩家把" + name + "塞给了你。你笑着收下，语气却冷了下来）"
                    : "（玩家把" + name + "送给了你。你立刻高兴起来，把东西抱得更紧）";
        }
        return disliked
                ? "（玩家把" + name + "塞给了你。你很反感这样东西，只想快点结束）"
                : "（玩家把" + name + "送给了你。你收下了，嘴上不说好）";
    }

    public static String touchEvent(String personaId, String action) {
        if ("yukino".equals(personaId)) {
            return switch (action) {
                case "pat_head" -> "（玩家伸手摸了摸你的头。你眯起眼，声音软下来）";
                case "hold_hand" -> "（玩家牵起了你的手。你握得更紧，不肯先放开）";
                case "touch_face" -> "（玩家碰了碰你的脸。你先愣住，然后轻轻蹭过去）";
                default -> "（玩家碰了你一下。你贴得更近了）";
            };
        }
        return switch (action) {
            case "pat_head" -> "（玩家伸手摸了摸你的头。你没躲开，却也不肯承认舒服）";
            case "hold_hand" -> "（玩家牵起了你的手。你停了一下，还是让他牵着）";
            case "touch_face" -> "（玩家碰了碰你的脸。你偏开一点，又没真的躲开）";
            default -> "（玩家碰了你一下。你皱了皱眉）";
        };
    }

    /** Same scene affinity, scaled by how this persona takes the touch. */
    public static double touchScale(String personaId, String action) {
        if ("yukino".equals(personaId)) {
            return switch (action) {
                case "hold_hand" -> 1.35D;
                case "pat_head" -> 1.2D;
                case "touch_face" -> 1.15D;
                default -> 1.1D;
            };
        }
        return switch (action) {
            case "hold_hand" -> 0.85D;
            case "pat_head" -> 1.0D;
            case "touch_face" -> 0.75D;
            default -> 0.9D;
        };
    }

    private PersonaReactions() {
    }
}
