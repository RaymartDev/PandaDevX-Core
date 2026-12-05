package dev.pandadevx.core.runtime.display;

import dev.pandadevx.core.api.VirtualDisplayService.WearerVisibility;
import org.bukkit.entity.Pose;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WearerVisibilityPolicyTest {
    private static final double BACK_BEHIND = 0.38;
    private static final double HEAD_BEHIND = 0.0;

    @Test
    void hiddenNeverShowsToWearer() {
        assertFalse(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.HIDDEN, Pose.STANDING, 0.0f, BACK_BEHIND));
        assertFalse(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.HIDDEN, Pose.STANDING, 0.0f, HEAD_BEHIND));
    }

    @Test
    void alwaysShowsToWearerRegardlessOfPoseOrPitch() {
        assertTrue(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.ALWAYS, Pose.FALL_FLYING, 85.0f, BACK_BEHIND));
        assertTrue(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.ALWAYS, Pose.SWIMMING, -85.0f, HEAD_BEHIND));
    }

    @Test
    void pitchCulledShowsBackAtLevelPitchAndHidesOnSteepPitchOrFlight() {
        assertTrue(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.STANDING, 0.0f, BACK_BEHIND));
        assertTrue(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.SNEAKING, 45.0f, BACK_BEHIND));
        assertFalse(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.STANDING, 60.0f, BACK_BEHIND));
        assertFalse(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.STANDING, -60.0f, BACK_BEHIND));
        assertFalse(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.FALL_FLYING, 0.0f, BACK_BEHIND));
        assertFalse(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.SWIMMING, 0.0f, BACK_BEHIND));
    }

    @Test
    void pitchCulledHidesHeadWhenLookingUp() {
        assertTrue(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.STANDING, 40.0f, HEAD_BEHIND));
        assertFalse(WearerVisibilityPolicy.shouldShowToWearer(
                WearerVisibility.PITCH_CULLED, Pose.STANDING, -50.0f, HEAD_BEHIND));
    }
}
