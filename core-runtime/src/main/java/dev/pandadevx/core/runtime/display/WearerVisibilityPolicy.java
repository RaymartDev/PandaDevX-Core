package dev.pandadevx.core.runtime.display;

import dev.pandadevx.core.api.VirtualDisplayService.Appearance;
import dev.pandadevx.core.api.VirtualDisplayService.WearerVisibility;
import org.bukkit.entity.Pose;

/** Evaluates whether the subject should currently see their own virtual attachment. */
final class WearerVisibilityPolicy {
    private static final float BACK_MAX_PITCH = 45.0f;
    private static final float BACK_MIN_PITCH = -45.0f;
    private static final float HEAD_MIN_PITCH = -35.0f;

    private WearerVisibilityPolicy() { }

    static boolean shouldShowToWearer(WearerVisibility policy, Pose pose, float pitch, Appearance appearance) {
        return shouldShowToWearer(policy, pose, pitch, appearance.behind());
    }

    static boolean shouldShowToWearer(WearerVisibility policy, Pose pose, float pitch, double behind) {
        return switch (policy) {
            case HIDDEN -> false;
            case ALWAYS -> true;
            case PITCH_CULLED -> isSafeForFirstPerson(pose, pitch, behind);
        };
    }

    private static boolean isSafeForFirstPerson(Pose pose, float pitch, double behind) {
        if (pose == Pose.FALL_FLYING || pose == Pose.SWIMMING || pose == Pose.SPIN_ATTACK) {
            return false;
        }
        if (behind > 0.0) {
            return pitch >= BACK_MIN_PITCH && pitch <= BACK_MAX_PITCH;
        }
        return pitch >= HEAD_MIN_PITCH;
    }
}
