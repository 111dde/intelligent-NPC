package com.example.ollamanpc.ai.memory;

import java.util.ArrayList;
import java.util.List;

/** Birth once, then one shared visit per dimension. */
public final class PlaceLog {

    private final List<WorldPlace> places = new ArrayList<>();

    public List<WorldPlace> places() {
        return List.copyOf(this.places);
    }

    public List<String> labels() {
        List<String> labels = new ArrayList<>();
        for (WorldPlace place : this.places) {
            labels.add(place.label());
        }
        return labels;
    }

    public boolean hasBirth() {
        for (WorldPlace place : this.places) {
            if (WorldPlace.BIRTH.equals(place.kind())) {
                return true;
            }
        }
        return false;
    }

    public boolean noteBirth(String dimension, int x, int y, int z) {
        if (hasBirth() || dimension == null || dimension.isBlank()) {
            return false;
        }
        this.places.add(0, new WorldPlace(WorldPlace.BIRTH, dimension, x, y, z));
        return true;
    }

    public boolean noteVisit(String dimension, int x, int y, int z) {
        if (dimension == null || dimension.isBlank() || knownDimension(dimension)) {
            return false;
        }
        this.places.add(new WorldPlace(WorldPlace.VISIT, dimension, x, y, z));
        return true;
    }

    public void addLoaded(WorldPlace place) {
        if (place == null || place.dimension() == null || place.dimension().isBlank()) {
            return;
        }
        this.places.add(place);
    }

    private boolean knownDimension(String dimension) {
        for (WorldPlace place : this.places) {
            if (dimension.equals(place.dimension())) {
                return true;
            }
        }
        return false;
    }
}
