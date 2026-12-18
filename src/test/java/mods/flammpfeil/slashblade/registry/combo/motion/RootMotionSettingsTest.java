package mods.flammpfeil.slashblade.registry.combo.motion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RootMotionSettingsTest {
    private static RootMotionSettings legacy12(boolean enabled, boolean applyY) {
        return new RootMotionSettings(
            enabled, null, RootMotionSettings.DEFAULT_BONE_NAME,
            -1.0D, -1.0D, -1.0D,
            true, applyY, true,
            1.0F, false, false
        );
    }

    private static RootMotionSettings legacy11(boolean enabled, boolean applyY) {
        return new RootMotionSettings(
            enabled, null, RootMotionSettings.DEFAULT_BONE_NAME,
            -1.0D, -1.0D,
            true, applyY, true,
            1.0F, false, false
        );
    }

    @Test
    void legacyConstructorsInferEdgeBackoffFromEnabledAndVerticalAxis() {
        assertTrue(legacy12(true, false).backOffFromEdge());
        assertFalse(legacy12(true, true).backOffFromEdge());
        assertFalse(legacy12(false, false).backOffFromEdge());

        assertTrue(legacy11(true, false).backOffFromEdge());
        assertFalse(legacy11(true, true).backOffFromEdge());
        assertFalse(legacy11(false, false).backOffFromEdge());
    }

    @Test
    void builderUsesTheSameRuleAsLegacyConstructorsUnlessExplicitlyOverridden() {
        assertTrue(new RootMotionSettings.Builder().build().backOffFromEdge());
        assertFalse(new RootMotionSettings.Builder().axes(true, true, true).build().backOffFromEdge());
        assertTrue(new RootMotionSettings.Builder().axes(true, true, true).backOffFromEdge(true).build().backOffFromEdge());
        assertFalse(new RootMotionSettings.Builder().axes(true, false, true).backOffFromEdge(false).build().backOffFromEdge());
        assertFalse(new RootMotionSettings.Builder().enabled(false).backOffFromEdge(true).build().backOffFromEdge());
    }

    @Test
    void presetsKeepExpectedEdgeBackoffDefaultsAndAllowOverrides() {
        assertTrue(RootMotionSettings.horizontal().build().backOffFromEdge());
        assertFalse(RootMotionSettings.full3D().build().backOffFromEdge());
        assertFalse(RootMotionSettings.DISABLED.backOffFromEdge());

        assertFalse(RootMotionSettings.horizontal().backOffFromEdge(false).build().backOffFromEdge());
        assertTrue(RootMotionSettings.full3D().backOffFromEdge(true).build().backOffFromEdge());
    }
}
