// Added by QuIET-IF contributors. SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/** Names used for exporting only. Original annotations remain in the metadata. */
final class PortableNames {
    private PortableNames() {}

    static String nfc(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFC);
    }

    static String key(String s) {
        return nfc(s.toLowerCase(Locale.ROOT));
    }

    // Allow for the extension, an integer collision counter and filesystem normalization.
    // Code point iteration avoids cutting a non-BMP character into two invalid surrogates.
    static String shorten(String name, int limit, int prefix) {
        int count = name.codePointCount(0, name.length());
        if (count <= limit && bytes(name) <= 216) return name;
        int end = name.offsetByCodePoints(0, Math.min(prefix, count));
        while (end > 0 && bytes(name.substring(0, end)) > 200)
            end = name.offsetByCodePoints(end, -1);
        return name.substring(0, end) + "_" + Integer.toHexString(name.hashCode());
    }

    private static int bytes(String s) {
        return Math.max(s.getBytes(StandardCharsets.UTF_8).length,
            Normalizer.normalize(s, Normalizer.Form.NFD).getBytes(StandardCharsets.UTF_8).length);
    }

    static String unique(String name, Set<String> used) {
        String base = nfc(name);
        String result = base;
        for (int i = 2; !used.add(key(result)); i++) result = base + "_" + i;
        return result;
    }
}
