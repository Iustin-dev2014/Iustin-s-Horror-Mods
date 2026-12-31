package com.iustin.thewatcher.hallucination;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Pure selection policy for independently configurable hallucination categories. */
public final class HallucinationPolicy {
    private HallucinationPolicy() {
        throw new IllegalStateException("Utility class");
    }

    public static List<HallucinationType> enabledTypes(
            boolean distantFootsteps,
            boolean whispers,
            boolean falseSilhouette,
            boolean peripheralMovement,
            boolean cameraDistortion,
            boolean shadowGlitch
    ) {
        List<HallucinationType> enabled = new ArrayList<>(HallucinationType.values().length);
        if (distantFootsteps) {
            enabled.add(HallucinationType.DISTANT_FOOTSTEPS);
        }
        if (whispers) {
            enabled.add(HallucinationType.WHISPER);
        }
        if (falseSilhouette) {
            enabled.add(HallucinationType.FALSE_SILHOUETTE);
        }
        if (peripheralMovement) {
            enabled.add(HallucinationType.PERIPHERAL_MOVEMENT);
        }
        if (cameraDistortion) {
            enabled.add(HallucinationType.CAMERA_DISTORTION);
        }
        if (shadowGlitch) {
            enabled.add(HallucinationType.SHADOW_GLITCH);
        }
        return List.copyOf(enabled);
    }

    public static HallucinationType select(List<HallucinationType> enabledTypes, int index) {
        Objects.requireNonNull(enabledTypes, "enabledTypes");
        if (enabledTypes.isEmpty()) {
            throw new IllegalArgumentException("At least one hallucination type must be enabled.");
        }
        if (index < 0 || index >= enabledTypes.size()) {
            throw new IndexOutOfBoundsException("Hallucination selection index is outside the enabled list.");
        }
        return Objects.requireNonNull(enabledTypes.get(index), "enabled hallucination type");
    }
}
