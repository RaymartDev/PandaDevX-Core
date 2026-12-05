package dev.pandadevx.core.runtime.packet;

/** A vanilla item key and display scale. Either field may be absent in a partial update. */
public record DisplayUpdate(String itemKey, Scale scale) {
    public DisplayUpdate {
        if (itemKey == null && scale == null) {
            throw new IllegalArgumentException("A display update needs an item key or scale");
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
