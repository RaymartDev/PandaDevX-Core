package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.VirtualDisplayService.Appearance;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Owns the single real ItemDisplay used for the attachment comparison. */
final class RealDisplayBaseline implements Listener {
    private static final Material ITEM = Material.GOLDEN_AXE;
    private static final float SCALE = 0.5f;
    private final Plugin owner;
    private Attachment attachment;
    private BukkitTask followTask;

    RealDisplayBaseline(Plugin owner) {
        this.owner = owner;
    }

    boolean show(Player subject, Anchor anchor) {
        Location position = anchor.position(subject);
        ItemDisplay display = subject.getWorld().spawn(position, ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setBillboard(Billboard.FIXED);
            entity.setTeleportDuration(1);
            entity.setItemStack(new ItemStack(ITEM));
            entity.setItemDisplayTransform(ItemDisplayTransform.NONE);
            entity.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(SCALE), new Quaternionf()));
            entity.addScoreboardTag("pandacore_s31");
        });
        if (!display.isValid()) {
            display.remove();
            return false;
        }
        if (followTask == null) {
            try {
                followTask = owner.getServer().getScheduler().runTaskTimer(owner, this::follow, 1, 1);
            } catch (RuntimeException failure) {
                display.remove();
                throw failure;
            }
        }
        if (attachment != null) {
            attachment.display().remove();
        }
        attachment = new Attachment(subject.getUniqueId(), anchor, display);
        return true;
    }

    boolean remove() {
        if (attachment == null) {
            return false;
        }
        followTask.cancel();
        followTask = null;
        attachment.display().remove();
        attachment = null;
        return true;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (attachment != null && attachment.subjectId().equals(event.getPlayer().getUniqueId())) {
            remove();
        }
    }

    private void follow() {
        Player subject = owner.getServer().getPlayer(attachment.subjectId());
        ItemDisplay display = attachment.display();
        if (subject == null || subject.isDead() || !display.isValid() || !display.getWorld().equals(subject.getWorld())) {
            remove();
            return;
        }
        Location target = attachment.anchor().position(subject);
        if (!target.equals(display.getLocation()) && !display.teleport(target)) {
            remove();
        }
    }

    enum Anchor {
        BACK(1.25, 0.38),
        HEAD(2.10, 0.0);

        private final double height;
        private final double behind;

        Anchor(double height, double behind) {
            this.height = height;
            this.behind = behind;
        }

        Appearance appearance() {
            return new Appearance(ITEM, SCALE, height, behind);
        }

        private Location position(Player subject) {
            Location position = subject.getLocation();
            float yaw = Location.normalizeYaw(position.getYaw());
            double radians = Math.toRadians(yaw);
            position.add(Math.sin(radians) * behind, height, -Math.cos(radians) * behind);
            position.setYaw(yaw);
            position.setPitch(0);
            return position;
        }
    }

    private record Attachment(UUID subjectId, Anchor anchor, ItemDisplay display) { }
}
