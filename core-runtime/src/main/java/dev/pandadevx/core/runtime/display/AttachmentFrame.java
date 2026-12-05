package dev.pandadevx.core.runtime.display;

import dev.pandadevx.core.api.VirtualDisplayService.Appearance;
import dev.pandadevx.core.runtime.packet.DisplayTransform;
import dev.pandadevx.core.runtime.packet.PacketEventsDisplayTransport.Pose;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** One subject-relative transform shared by all viewers processed this tick. */
record AttachmentFrame(Pose position, DisplayTransform transform) {
    static AttachmentFrame reference(Location feet, Appearance appearance) {
        float yaw = Location.normalizeYaw(feet.getYaw());
        double radians = Math.toRadians(yaw);
        return new AttachmentFrame(new Pose(feet.getX() + Math.sin(radians) * appearance.behind(),
                feet.getY() + appearance.height(), feet.getZ() - Math.cos(radians) * appearance.behind(), yaw), null);
    }

    static AttachmentFrame attachment(Player subject, Appearance appearance, PlayerAttachmentGeometry geometry,
                                      boolean mounted) {
        Location feet = subject.getLocation();
        float yaw = Location.normalizeYaw(geometry.bodyYaw(subject));
        // Tilt around the torso. Prone players have their torso near the center of their hitbox.
        double standingPivot = 0.9;
        double pivot = standingPivot;
        float tilt = 0;
        switch (subject.getPose()) {
            case SNEAKING -> {
                pivot = 0.6;
                tilt = 20;
            }
            case SWIMMING, SPIN_ATTACK -> {
                pivot = 0.3;
                tilt = 90;
            }
            case FALL_FLYING -> {
                pivot = 0.3;
                tilt = 90 + feet.getPitch();
            }
            default -> { }
        }
        double tiltRadians = Math.toRadians(tilt);
        double upper = appearance.height() - standingPivot;
        double pitchCosine = Math.cos(tiltRadians);
        double pitchSine = Math.sin(tiltRadians);
        double height = pivot + upper * pitchCosine + appearance.behind() * pitchSine;
        double forward = upper * pitchSine - appearance.behind() * pitchCosine;
        double yawRadians = Math.toRadians(yaw);
        double x = -Math.sin(yawRadians) * forward;
        double z = Math.cos(yawRadians) * forward;
        if (mounted) {
            double mountHeight = geometry.passengerHeight(subject);
            return new AttachmentFrame(new Pose(feet.getX(), feet.getY() + mountHeight, feet.getZ(), 0),
                    new DisplayTransform((float) x, (float) (height - mountHeight), (float) z, yaw, tilt));
        }
        return new AttachmentFrame(new Pose(feet.getX() + x, feet.getY() + height, feet.getZ() + z, 0),
                new DisplayTransform(0, 0, 0, yaw, tilt));
    }
}
