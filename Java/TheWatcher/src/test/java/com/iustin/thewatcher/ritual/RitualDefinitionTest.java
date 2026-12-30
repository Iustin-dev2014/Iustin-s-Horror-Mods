package com.iustin.thewatcher.ritual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RitualDefinitionTest {
    @Test
    void exposesTheEchoBanishmentDefinition() {
        assertEquals("echo_banishment", RitualDefinition.ECHO_BANISHMENT.id());
        assertEquals(64, RitualDefinition.ECHO_BANISHMENT.activationRadius());
        assertEquals(240, RitualDefinition.ECHO_BANISHMENT.interruptionCooldownTicks());
    }

    @Test
    void rejectsInvalidDefinitions() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RitualDefinition("invalid", 0, 3, 100)
        );
    }
}
