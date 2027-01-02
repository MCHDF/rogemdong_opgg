package moe.mchdf.web;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.CRC32;

/**
 * Addresses of the site's own style and scripts. Each carries a checksum of the file, so browsers and the CDN,
 * which keep these files for hours, fetch a changed one as soon as a page asks for it.
 */
public final class Assets {

    private static final Map<String, String> URLS = new ConcurrentHashMap<>();

    /** "/style.css" becomes "/style.css?v=1a2b3c4d". */
    public static String url(String path) {
        return URLS.computeIfAbsent(path, Assets::withChecksum);
    }

    private static String withChecksum(String path) {
        try (InputStream in = Assets.class.getResourceAsStream("/static" + path)) {
            CRC32 crc = new CRC32();
            crc.update(in.readAllBytes());
            return path + "?v=" + Long.toHexString(crc.getValue());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Assets() {
    }
}
