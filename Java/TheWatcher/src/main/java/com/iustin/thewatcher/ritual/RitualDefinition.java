package com.iustin.thewatcher.ritual;

public record RitualDefinition(
        String id,
        int activationRadius,
        int channelerLeashRadius,
        int interruptionCooldownTicks
) {
    public static final RitualDefinition ECHO_BANISHMENT =
            new RitualDefinition("echo_banishment", 64, 3, 240);

    public RitualDefinition {
        if (id == null || id.isBlank()
                || activationRadius < 1
                || channelerLeashRadius < 1
                || interruptionCooldownTicks < 1) {
            throw new IllegalArgumentException("Invalid ritual definition.");
        }
    }
}
