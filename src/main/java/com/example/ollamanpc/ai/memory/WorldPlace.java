package com.example.ollamanpc.ai.memory;

/** A place the companion and the bound player share. No full world map. */
public record WorldPlace(String kind, String dimension, int x, int y, int z) {

    public static final String BIRTH = "birth";
    public static final String VISIT = "visit";

    public String label() {
        String where = dimensionName(this.dimension);
        if (BIRTH.equals(this.kind)) {
            return "出生点在" + where;
        }
        return "一起去过" + where;
    }

    static String dimensionName(String dimension) {
        if (dimension == null || dimension.isBlank() || "minecraft:overworld".equals(dimension)) {
            return "主世界";
        }
        if ("minecraft:the_nether".equals(dimension)) {
            return "下界";
        }
        if ("minecraft:the_end".equals(dimension)) {
            return "末地";
        }
        int slash = dimension.indexOf(':');
        return slash >= 0 && slash < dimension.length() - 1
                ? dimension.substring(slash + 1)
                : dimension;
    }
}
