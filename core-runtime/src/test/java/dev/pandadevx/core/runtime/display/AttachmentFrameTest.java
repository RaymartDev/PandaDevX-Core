package dev.pandadevx.core.runtime.display;

import dev.pandadevx.core.runtime.packet.DisplayTransform;
import org.bukkit.Location;
import org.bukkit.entity.Pose;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AttachmentFrameTest {
    private static final double BACK_HEIGHT = 1.25;
    private static final double BACK_BEHIND = 0.38;
    private static final double HEAD_HEIGHT = 2.10;
    private static final double HEAD_BEHIND = 0.0;

    @Test
    void standingBackAnchorUsesBodyYawAndOffsetBelowMountPoint() {
        Location feet = new Location(null, 10.0, 64.0, 20.0, 90.0f, 15.0f);

        AttachmentFrame frame = AttachmentFrame.passenger(
                feet, new Vector(), Pose.STANDING, 0.0f, 1.8, BACK_HEIGHT, BACK_BEHIND);
        DisplayTransform transform = frame.transform();

        assertEquals(65.8, frame.position().y(), 1e-4);
        assertEquals(0.0f, transform.x(), 1e-4f);
        assertEquals(-0.55f, transform.y(), 1e-4f);
        assertEquals(-0.38f, transform.z(), 1e-4f);
        assertEquals(0.0f, transform.yaw(), 1e-4f);
        assertEquals(0.0f, transform.pitch(), 1e-4f);
    }

    @Test
    void standingHeadAnchorSitsAboveMountPoint() {
        Location feet = new Location(null, 0.0, 64.0, 0.0, 0.0f, 0.0f);

        AttachmentFrame frame = AttachmentFrame.passenger(
                feet, new Vector(), Pose.STANDING, 0.0f, 1.8, HEAD_HEIGHT, HEAD_BEHIND);
        DisplayTransform transform = frame.transform();

        assertEquals(0.0f, transform.x(), 1e-4f);
        assertEquals(0.30f, transform.y(), 1e-4f);
        assertEquals(0.0f, transform.z(), 1e-4f);
    }

    @Test
    void sneakingTiltsTorsoForwardAndLowersPivot() {
        Location feet = new Location(null, 0.0, 64.0, 0.0, 0.0f, 0.0f);

        AttachmentFrame frame = AttachmentFrame.passenger(
                feet, new Vector(), Pose.SNEAKING, 0.0f, 1.5, BACK_HEIGHT, BACK_BEHIND);
        DisplayTransform transform = frame.transform();

        assertEquals(20.0f, transform.pitch(), 1e-4f);
        assertEquals(0.0f, transform.x(), 1e-4f);
    }

    @Test
    void glidingAlignsWithVelocityDirectionInsteadOfLaggedBodyYawOrHeadPitch() {
        Location feet = new Location(null, 0.0, 100.0, 0.0, 180.0f, -60.0f);
        Vector levelSouthFlight = new Vector(0.0, 0.0, 1.2);

        AttachmentFrame frame = AttachmentFrame.passenger(
                feet, levelSouthFlight, Pose.FALL_FLYING, 90.0f, 0.6, BACK_HEIGHT, BACK_BEHIND);
        DisplayTransform transform = frame.transform();

        assertEquals(0.0f, transform.yaw(), 1e-4f);
        assertEquals(90.0f, transform.pitch(), 1e-4f);
        assertEquals(0.0f, transform.x(), 1e-4f);
        assertEquals(0.08f, transform.y(), 1e-4f);
        assertEquals(0.35f, transform.z(), 1e-4f);
    }

    @Test
    void glidingFallsBackToLookDirectionWhenNearlyStationary() {
        Location feet = new Location(null, 0.0, 100.0, 0.0, -90.0f, 30.0f);

        AttachmentFrame frame = AttachmentFrame.passenger(
                feet, new Vector(0.0, -0.1, 0.0), Pose.FALL_FLYING, 45.0f, 0.6, BACK_HEIGHT, BACK_BEHIND);
        DisplayTransform transform = frame.transform();

        assertEquals(-90.0f, transform.yaw(), 1e-4f);
        assertEquals(120.0f, transform.pitch(), 1e-4f);
    }

    @Test
    void swimmingAlignsToLookYawAndClampsPitch() {
        Location feet = new Location(null, 0.0, 60.0, 0.0, 90.0f, 80.0f);

        AttachmentFrame frame = AttachmentFrame.passenger(
                feet, new Vector(), Pose.SWIMMING, 0.0f, 0.6, BACK_HEIGHT, BACK_BEHIND);
        DisplayTransform transform = frame.transform();

        assertEquals(90.0f, transform.yaw(), 1e-4f);
        assertEquals(135.0f, transform.pitch(), 1e-4f);
    }
}
