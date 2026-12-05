package dev.pandadevx.core.runtime.display;

import dev.pandadevx.core.api.VirtualDisplayService.Appearance;
import dev.pandadevx.core.runtime.packet.DisplayTransform;
import dev.pandadevx.core.runtime.packet.PacketEventsDisplayTransport.Position;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.util.Vector;

/** One subject-relative transform shared by all viewers processed this tick. */
record AttachmentFrame(Position position, DisplayTransform transform) {
    private static final double STANDING_PIVOT = 0.9;
    private static final double MIN_GLIDE_HORIZONTAL_SPEED = 0.05;
    private static final float MAX_SWIM_PITCH = 45.0f;
    private static final float MAX_GLIDE_PITCH = 75.0f;

    static AttachmentFrame reference(Location feet, Appearance appearance) {
        float yaw = Location.normalizeYaw(feet.getYaw());
        double radians = Math.toRadians(yaw);
        return new AttachmentFrame(new Position(feet.getX() + Math.sin(radians) * appearance.behind(),
                feet.getY() + appearance.height(), feet.getZ() - Math.cos(radians) * appearance.behind(), yaw), null);
    }

    static AttachmentFrame attachment(Player subject, Appearance appearance, PlayerAttachmentGeometry geometry) {
        return passenger(subject.getLocation(), subject.getVelocity(), subject.getPose(),
                geometry.bodyYaw(subject), geometry.passengerHeight(subject),
                appearance.height(), appearance.behind());
    }

    static AttachmentFrame passenger(Location feet, Vector velocity, Pose pose, float bodyYaw,
                                     double mountHeight, double anchorHeight, double behind) {
        float yaw = Location.normalizeYaw(bodyYaw);
        double pivot = STANDING_PIVOT;
        float tilt = 0.0f;
        switch (pose) {
            case SNEAKING -> {
                pivot = 0.6;
                tilt = 20.0f;
            }
            case SWIMMING, SPIN_ATTACK -> {
                yaw = Location.normalizeYaw(feet.getYaw());
                pivot = 0.3;
                tilt = 90.0f + clamp(feet.getPitch(), -MAX_SWIM_PITCH, MAX_SWIM_PITCH);
            }
            case FALL_FLYING -> {
                pivot = 0.3;
                double horizontalSpeed = Math.hypot(velocity.getX(), velocity.getZ());
                if (horizontalSpeed > MIN_GLIDE_HORIZONTAL_SPEED) {
                    yaw = Location.normalizeYaw((float) Math.toDegrees(Math.atan2(-velocity.getX(), velocity.getZ())));
                    float flightPitch = (float) Math.toDegrees(Math.atan2(-velocity.getY(), horizontalSpeed));
                    tilt = 90.0f + clamp(flightPitch, -MAX_GLIDE_PITCH, MAX_GLIDE_PITCH);
                } else {
                    yaw = Location.normalizeYaw(feet.getYaw());
                    tilt = 90.0f + clamp(feet.getPitch(), -MAX_GLIDE_PITCH, MAX_GLIDE_PITCH);
                }
            }
            default -> { }
        }
        double tiltRadians = Math.toRadians(tilt);
        double upper = anchorHeight - STANDING_PIVOT;
        double pitchCosine = Math.cos(tiltRadians);
        double pitchSine = Math.sin(tiltRadians);
        double height = pivot + upper * pitchCosine + behind * pitchSine;
        double forward = upper * pitchSine - behind * pitchCosine;
        double yawRadians = Math.toRadians(yaw);
        double x = -Math.sin(yawRadians) * forward;
        double z = Math.cos(yawRadians) * forward;
        return new AttachmentFrame(new Position(feet.getX(), feet.getY() + mountHeight, feet.getZ(), 0),
                new DisplayTransform((float) x, (float) (height - mountHeight), (float) z, yaw, tilt));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
