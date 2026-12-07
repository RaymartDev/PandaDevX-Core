package dev.pandadevx.core.runtime.asset;

/** Version-specific resource pack metadata for the pinned Minecraft client. */
public interface ResourcePackLayout {
    /** Major/minor pack format used by {@code min_format} and {@code max_format}. */
    record PackFormatVersion(int major, int minor) {
        public PackFormatVersion {
            if (major <= 0 || minor < 0) {
                throw new IllegalArgumentException("Invalid pack format " + major + "." + minor);
            }
        }
    }

    String minecraftVersion();

    /** Legacy integer {@code pack_format} kept for tools that do not read the range fields. */
    int packFormat();

    PackFormatVersion minFormat();

    PackFormatVersion maxFormat();
}
