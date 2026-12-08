package dev.pandadevx.core.testconsumer;

import dev.pandadevx.core.api.AssetService;
import dev.pandadevx.core.api.AssetService.ModelAsset;
import dev.pandadevx.core.api.AssetService.RegistrationState;
import dev.pandadevx.core.api.AssetService.TextureAsset;
import dev.pandadevx.core.api.ItemIdentity;
import dev.pandadevx.core.api.ItemService;
import dev.pandadevx.core.api.ItemService.ItemDefinition;
import dev.pandadevx.core.api.NamespacedKeys;
import dev.pandadevx.core.api.PandaCore;
import dev.pandadevx.core.api.VirtualDisplayService;
import dev.pandadevx.core.api.VirtualDisplayService.Appearance;
import dev.pandadevx.core.api.VirtualDisplayService.Display;
import dev.pandadevx.core.api.VirtualDisplayService.WearerVisibility;
import dev.pandadevx.core.testconsumer.RealDisplayBaseline.Anchor;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Dependent plugin for the PandaCore server checks. */
public final class PandaCoreTestConsumer extends JavaPlugin {
    private static final NamespacedKey SAMPLE_MODEL_ID = NamespacedKeys.parse("testconsumer:item/traveler_backpack");
    private static final NamespacedKey SAMPLE_ITEM_ID = NamespacedKeys.parse("testconsumer:traveler_backpack");

    private PandaCore core;
    private RealDisplayBaseline displays;
    private VirtualDisplayService.Scope virtualScope;
    private Display virtualDisplay;
    private AssetService.Scope assetScope;
    private ItemService.Scope itemScope;
    private ItemDefinition sampleBackpack;

    @Override
    public void onEnable() {
        PluginManager plugins = getServer().getPluginManager();
        // A server can enable the consumer after PandaCore disabled itself and unloaded its API.
        if (!plugins.isPluginEnabled("PandaCore")) {
            serviceUnavailable(plugins);
            return;
        }
        ServicesManager services = getServer().getServicesManager();
        core = services.load(PandaCore.class);
        if (core == null) {
            serviceUnavailable(plugins);
            return;
        }
        int providers = services.getRegistrations(PandaCore.class).size();
        if (providers != 1) {
            getLogger().severe("Expected one PandaCore service provider, found " + providers);
            plugins.disablePlugin(this);
            return;
        }
        displays = new RealDisplayBaseline(this);
        virtualScope = core.virtualDisplays().openScope(this);
        registerSampleAssetsAndItems();
        plugins.registerEvents(displays, this);
        getLogger().info("Acquired the PandaCore service from its sole provider");
    }

    @Override
    public void onDisable() {
        if (itemScope != null) {
            itemScope.close();
        }
        if (assetScope != null) {
            assetScope.close();
        }
        if (virtualScope != null) {
            virtualScope.close();
        }
        if (displays != null) {
            displays.remove();
        }
    }

    private void registerSampleAssetsAndItems() {
        if (core.assets().registrationState() == RegistrationState.OPEN) {
            assetScope = core.assets().openScope(this);
            assetScope.registerTexture(new TextureAsset(SAMPLE_MODEL_ID, solidPng16x16(0x34, 0xC9, 0xA5, 0xFF)));
            assetScope.registerModel(new ModelAsset(SAMPLE_MODEL_ID, """
                    {
                      "parent": "minecraft:item/generated",
                      "textures": {
                        "layer0": "testconsumer:item/traveler_backpack"
                      }
                    }
                    """));
        }
        itemScope = core.items().openScope(this);
        sampleBackpack = itemScope.register(ItemService.builder(SAMPLE_ITEM_ID, Material.LEATHER_CHESTPLATE)
                .modelId(SAMPLE_MODEL_ID)
                .displayName("Traveler's Backpack")
                .lore(List.of("PandaCore custom item smoke test"))
                .uniqueInstance(true)
                .build());
    }

    private void serviceUnavailable(PluginManager plugins) {
        getLogger().severe("PandaCore service unavailable");
        plugins.disablePlugin(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return false;
        }
        switch (args[0]) {
            case "display" -> {
                return displayCommand(sender, args);
            }
            case "virtual" -> {
                return virtualCommand(sender, args);
            }
            case "item" -> {
                return itemCommand(sender, args);
            }
            case "text" -> {
                if (sender instanceof Player player) {
                    String input = args.length == 1 ? "<red>literal</red>"
                            : String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                    core.text().send(player, "<#34c9a5><bold>PandaCore</bold></#34c9a5> <gray><input></gray>",
                            Map.of("input", input));
                } else {
                    sender.sendMessage("Run this check in game to see the styled message.");
                }
                return true;
            }
            case "identity" -> {
                new ItemIdentitySmokeCheck(this, core.itemIdentity()).run();
                sender.sendMessage("Item identity smoke check passed");
                return true;
            }
            default -> {
                if (args.length != 1 || !SchedulerSmokeCheck.supports(args[0])) {
                    return false;
                }
                new SchedulerSmokeCheck(this, core.scheduler()).start(args[0]);
                return true;
            }
        }
    }

    private boolean itemCommand(CommandSender sender, String[] args) {
        if (args.length == 2 && args[1].equals("check")) {
            ItemService items = core.items();
            ItemStack created = items.createItem(SAMPLE_ITEM_ID);
            ItemIdentity before = items.identify(created).orElseThrow();
            if (before.instanceId().isEmpty()) {
                throw new IllegalStateException("Expected unique instance UUID");
            }
            ItemMeta meta = created.getItemMeta();
            meta.setDisplayName("Anvil Renamed Pack");
            created.setItemMeta(meta);
            String payload = items.serialize(created);
            ItemStack restored = items.deserialize(payload);
            ItemIdentity after = items.identify(restored).orElseThrow();
            if (!before.equals(after)) {
                throw new IllegalStateException("Identity did not survive serialization round-trip");
            }
            if (!items.boundModel(restored).equals(sampleBackpack.modelId())) {
                throw new IllegalStateException("Custom item model did not survive serialization round-trip");
            }
            if (!"Anvil Renamed Pack".equals(restored.getItemMeta().getDisplayName())) {
                throw new IllegalStateException("Display name did not survive serialization round-trip");
            }
            sender.sendMessage("Custom item round-trip check passed (" + after.instanceId().orElseThrow() + ")");
            return true;
        }
        if (args.length == 3 && args[1].equals("give")) {
            Player target = onlinePlayer(sender, args[2]);
            if (target != null) {
                ItemStack stack = core.items().createItemFor(target.getUniqueId(), SAMPLE_ITEM_ID);
                target.getInventory().addItem(stack);
                boolean loaded = core.assets().hasLoadedPack(target.getUniqueId());
                sender.sendMessage("Gave " + SAMPLE_ITEM_ID + " to " + target.getName()
                        + " (packLoaded=" + loaded + ", model=" + core.items().boundModel(stack).orElse(null) + ")");
            }
            return true;
        }
        return false;
    }

    private boolean virtualCommand(CommandSender sender, String[] args) {
        if (args.length == 2 && args[1].equals("remove")) {
            sender.sendMessage(removeVirtualDisplay() ? "Removed the virtual ItemDisplay" : "No active virtual ItemDisplay");
            return true;
        }
        if (args.length == 3 && (args[1].equals("show") || args[1].equals("hide"))) {
            if (virtualDisplay == null) {
                sender.sendMessage("No active virtual ItemDisplay");
                return true;
            }
            Player viewer = onlinePlayer(sender, args[2]);
            if (viewer != null) {
                boolean eligible = args[1].equals("show");
                virtualDisplay.setVisible(viewer.getUniqueId(), eligible);
                sender.sendMessage("Virtual ItemDisplay eligibility for " + viewer.getName() + ": " + eligible);
            }
            return true;
        }
        if (args.length < 4 || args.length > 5
                || !(args[1].equals("back") || args[1].equals("head") || args[1].equals("custom"))) {
            return false;
        }
        WearerVisibility wearerVisibility = null;
        if (args.length == 5) {
            wearerVisibility = switch (args[4]) {
                case "passenger", "hidden" -> WearerVisibility.HIDDEN;
                case "pitch" -> WearerVisibility.PITCH_CULLED;
                case "always" -> WearerVisibility.ALWAYS;
                default -> null;
            };
            if (wearerVisibility == null) {
                return false;
            }
        }
        Player subject = onlinePlayer(sender, args[2]);
        Player viewer = onlinePlayer(sender, args[3]);
        if (subject != null && viewer != null) {
            Appearance appearance;
            if (args[1].equals("custom")) {
                appearance = Appearance.ofItem(sampleBackpack, 0.7f, 1.25, 0.38);
                if (wearerVisibility == null) {
                    wearerVisibility = WearerVisibility.HIDDEN;
                }
            } else {
                Anchor anchor = args[1].equals("back") ? Anchor.BACK : Anchor.HEAD;
                appearance = anchor.appearance();
            }
            removeVirtualDisplay();
            virtualDisplay = wearerVisibility == null ? virtualScope.create(subject.getUniqueId(), appearance)
                    : virtualScope.createAttachment(subject.getUniqueId(), appearance, wearerVisibility);
            virtualDisplay.setVisible(viewer.getUniqueId(), true);
            sender.sendMessage("Created the virtual ItemDisplay for " + subject.getName() + " with viewer " + viewer.getName());
        }
        return true;
    }

    private boolean removeVirtualDisplay() {
        if (virtualDisplay == null) {
            return false;
        }
        virtualDisplay.close();
        virtualDisplay = null;
        return true;
    }

    private Player onlinePlayer(CommandSender sender, String name) {
        Player player = getServer().getPlayerExact(name);
        if (player == null || player.isDead()) {
            sender.sendMessage("No live player online named " + name);
            return null;
        }
        return player;
    }

    private boolean displayCommand(CommandSender sender, String[] args) {
        if (args.length == 2) {
            switch (args[1]) {
                case "remove" -> sender.sendMessage(displays.remove()
                        ? "Removed the reference ItemDisplay" : "No active reference ItemDisplay");
                case "disable" -> getServer().getPluginManager().disablePlugin(this);
                default -> {
                    return false;
                }
            }
            return true;
        }
        if (args.length != 3) {
            return false;
        }
        return switch (args[1]) {
            case "back" -> showDisplay(sender, args[2], Anchor.BACK);
            case "head" -> showDisplay(sender, args[2], Anchor.HEAD);
            case "count" -> {
                World world = getServer().getWorld(args[2]);
                if (world == null) {
                    sender.sendMessage("Unknown loaded world: " + args[2]);
                } else {
                    sender.sendMessage("Loaded ItemDisplays in " + world.getName() + ": "
                            + world.getEntitiesByClass(ItemDisplay.class).size());
                }
                yield true;
            }
            default -> false;
        };
    }

    private boolean showDisplay(CommandSender sender, String subjectName, Anchor anchor) {
        Player subject = onlinePlayer(sender, subjectName);
        if (subject == null) {
            return true;
        }
        if (displays.show(subject, anchor)) {
            sender.sendMessage("Created the reference ItemDisplay for " + subject.getName());
        } else {
            sender.sendMessage("Could not spawn the reference ItemDisplay for " + subject.getName());
        }
        return true;
    }

    private static byte[] solidPng16x16(int red, int green, int blue, int alpha) {
        int size = 16;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

            ByteArrayOutputStream ihdr = new ByteArrayOutputStream();
            DataOutputStream ihdrData = new DataOutputStream(ihdr);
            ihdrData.writeInt(size);
            ihdrData.writeInt(size);
            ihdrData.writeByte(8);
            ihdrData.writeByte(6);
            ihdrData.writeByte(0);
            ihdrData.writeByte(0);
            ihdrData.writeByte(0);
            writeChunk(out, "IHDR", ihdr.toByteArray());

            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            for (int y = 0; y < size; y++) {
                raw.write(0);
                for (int x = 0; x < size; x++) {
                    raw.write(red);
                    raw.write(green);
                    raw.write(blue);
                    raw.write(alpha);
                }
            }
            Deflater deflater = new Deflater();
            deflater.setInput(raw.toByteArray());
            deflater.finish();
            ByteArrayOutputStream idat = new ByteArrayOutputStream();
            byte[] buffer = new byte[256];
            while (!deflater.finished()) {
                int count = deflater.deflate(buffer);
                idat.write(buffer, 0, count);
            }
            deflater.end();
            writeChunk(out, "IDAT", idat.toByteArray());
            writeChunk(out, "IEND", new byte[0]);
            return out.toByteArray();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        DataOutputStream stream = new DataOutputStream(out);
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        stream.writeInt(data.length);
        stream.write(typeBytes);
        stream.write(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        stream.writeInt((int) crc.getValue());
    }
}
