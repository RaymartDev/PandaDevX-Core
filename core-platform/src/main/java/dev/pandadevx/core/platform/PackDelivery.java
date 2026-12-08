package dev.pandadevx.core.platform;

import dev.pandadevx.core.api.AssetService.PackDeliveryStatus;
import dev.pandadevx.core.api.AssetService.PackInfo;
import dev.pandadevx.core.api.AssetService.PlayerPackState;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;

/** Internal contract between {@code AssetService} and the platform resource pack delivery tracker. */
public interface PackDelivery {
    PackDelivery UNAVAILABLE = new PackDelivery() {
        @Override
        public Optional<PackInfo> activePack() {
            return Optional.empty();
        }

        @Override
        public PlayerPackState packState(UUID playerId) {
            Objects.requireNonNull(playerId, "playerId");
            return new PlayerPackState(playerId, null, PackDeliveryStatus.UNAVAILABLE);
        }

        @Override
        public boolean hasLoadedPack(UUID playerId) {
            Objects.requireNonNull(playerId, "playerId");
            return false;
        }

        @Override
        public boolean deliverPack(Player player) {
            Objects.requireNonNull(player, "player");
            return false;
        }
    };

    Optional<PackInfo> activePack();

    PlayerPackState packState(UUID playerId);

    boolean hasLoadedPack(UUID playerId);

    boolean deliverPack(Player player);
}
