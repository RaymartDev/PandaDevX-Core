package dev.pandadevx.core.runtime.minecraft.v1_21_11;

import dev.pandadevx.core.runtime.asset.ResourcePackLayout;

/** Resource pack format 75.0 used by Minecraft Java Edition 1.21.11. */
public final class ResourcePackFormat implements ResourcePackLayout {
    private static final PackFormatVersion FORMAT = new PackFormatVersion(75, 0);

    @Override
    public String minecraftVersion() {
        return "1.21.11";
    }

    @Override
    public int packFormat() {
        return FORMAT.major();
    }

    @Override
    public PackFormatVersion minFormat() {
        return FORMAT;
    }

    @Override
    public PackFormatVersion maxFormat() {
        return FORMAT;
    }
}
