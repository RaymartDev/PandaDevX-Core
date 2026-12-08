package dev.pandadevx.core.runtime.packet;

/** An item key, optional custom item model key, and display scale. Item or scale may be absent in a partial update. */
public record DisplayUpdate(String itemKey, String itemModelKey, Scale scale) {
    public DisplayUpdate(String itemKey, Scale scale) {
        this(itemKey, null, scale);
    }

    public DisplayUpdate {
        if (itemKey == null && scale == null) {
            throw new IllegalArgumentException("A display update needs an item key or scale");
        }
        if (itemModelKey != null && itemKey == null) {
            throw new IllegalArgumentException("A display update with an item model key requires an item key");
        }
    }

    public record Scale(float x, float y, float z) {
        public Scale {
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) {
                throw new IllegalArgumentException("Display scale must be finite");
            }
        }
    }
}
