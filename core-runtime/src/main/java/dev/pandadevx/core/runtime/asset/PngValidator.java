package dev.pandadevx.core.runtime.asset;

import dev.pandadevx.core.api.AssetValidationException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import org.bukkit.NamespacedKey;

/** Structural PNG check: signature, leading IHDR, per-chunk CRC and a terminating IEND chunk. */
final class PngValidator {
    private static final int SIGNATURE_LENGTH = 8;
    private static final int CHUNK_OVERHEAD = 12;

    private PngValidator() {}

    static void validate(NamespacedKey textureId, byte[] png) {
        int offset = SIGNATURE_LENGTH;
        boolean first = true;
        while (offset + CHUNK_OVERHEAD <= png.length) {
            long length = readUnsignedInt(png, offset);
            if (length > png.length - offset - CHUNK_OVERHEAD) {
                throw corrupt(textureId, "truncated chunk at byte " + offset);
            }
            int dataLength = (int) length;
            String type = new String(png, offset + 4, 4, StandardCharsets.US_ASCII);
            if (first) {
                if (!"IHDR".equals(type) || dataLength != 13) {
                    throw corrupt(textureId, "first chunk must be a 13-byte IHDR");
                }
                if (readUnsignedInt(png, offset + 8) == 0 || readUnsignedInt(png, offset + 12) == 0) {
                    throw corrupt(textureId, "image width and height must be positive");
                }
                first = false;
            }
            CRC32 crc = new CRC32();
            crc.update(png, offset + 4, 4 + dataLength);
            if (crc.getValue() != readUnsignedInt(png, offset + 8 + dataLength)) {
                throw corrupt(textureId, "CRC mismatch in " + type + " chunk");
            }
            offset += CHUNK_OVERHEAD + dataLength;
            if ("IEND".equals(type)) {
                return;
            }
        }
        throw corrupt(textureId, first ? "missing IHDR chunk" : "missing IEND chunk");
    }

    private static long readUnsignedInt(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xFFL) << 24)
                | ((bytes[offset + 1] & 0xFFL) << 16)
                | ((bytes[offset + 2] & 0xFFL) << 8)
                | (bytes[offset + 3] & 0xFFL);
    }

    private static AssetValidationException corrupt(NamespacedKey textureId, String reason) {
        return new AssetValidationException("Texture '" + textureId + "' is not a valid PNG: " + reason,
                textureId.toString());
    }
}
