package dev.pandadevx.core.runtime.minecraft;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import dev.pandadevx.core.runtime.asset.ResourcePackLayout;
import dev.pandadevx.core.runtime.display.PlayerAttachmentGeometry;
import dev.pandadevx.core.runtime.item.ItemModelBinder;
import dev.pandadevx.core.runtime.minecraft.v1_21_11.ItemDisplayMetadata;
import dev.pandadevx.core.runtime.minecraft.v1_21_11.ItemModelBinding;
import dev.pandadevx.core.runtime.minecraft.v1_21_11.PlayerAttachments;
import dev.pandadevx.core.runtime.minecraft.v1_21_11.ResourcePackFormat;
import dev.pandadevx.core.runtime.packet.DisplayMetadataCodec;

/** Selects the version-isolated Minecraft adapters for the running server at startup. */
public final class MinecraftVersionAdapters {
    private record DisplayAdapters(DisplayMetadataCodec metadata, PlayerAttachmentGeometry geometry) { }

    private final ServerVersion serverVersion;
    private final DisplayAdapters displays;
    private final ResourcePackLayout resourcePack;
    private final ItemModelBinder itemModel;

    public static MinecraftVersionAdapters detect() {
        return new MinecraftVersionAdapters(PacketEvents.getAPI().getServerManager().getVersion());
    }

    MinecraftVersionAdapters(ServerVersion serverVersion) {
        this.serverVersion = serverVersion;
        displays = switch (serverVersion) {
            case V_1_21_11 -> new DisplayAdapters(new ItemDisplayMetadata(), new PlayerAttachments());
            default -> null;
        };
        resourcePack = switch (serverVersion) {
            case V_1_21_11 -> new ResourcePackFormat();
            default -> null;
        };
        itemModel = switch (serverVersion) {
            case V_1_21_11 -> new ItemModelBinding();
            default -> null;
        };
    }

    public ResourcePackLayout resourcePackLayout() {
        if (resourcePack == null) {
            throw new IllegalStateException("No resource pack layout for Minecraft server " + serverVersion);
        }
        return resourcePack;
    }

    public ItemModelBinder itemModelBinder() {
        if (itemModel == null) {
            throw new IllegalStateException("No item model binder for Minecraft server " + serverVersion);
        }
        return itemModel;
    }

    public boolean acceptsClient(ClientVersion clientVersion) {
        return displays != null && displays.metadata().clientVersion() == clientVersion;
    }

    public boolean acceptsPacket(ServerVersion packetServer, ClientVersion clientVersion) {
        return packetServer == serverVersion && acceptsClient(clientVersion);
    }

    public DisplayMetadataCodec displayMetadata() {
        return requireDisplays().metadata();
    }

    public PlayerAttachmentGeometry attachmentGeometry() {
        return requireDisplays().geometry();
    }

    private DisplayAdapters requireDisplays() {
        if (displays == null) {
            throw new IllegalStateException("No display adapters for Minecraft server " + serverVersion);
        }
        return displays;
    }
}
