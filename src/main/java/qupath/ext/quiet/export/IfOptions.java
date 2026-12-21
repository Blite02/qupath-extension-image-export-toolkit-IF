// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.util.List;
import java.util.Objects;

/** Immutable settings for the rendered IF path. A null options field keeps legacy recipes intact. */
public record IfOptions(Scope scope, String nameContains, Level level, boolean mask,
                        boolean merge, boolean visibleOnly, List<String> channels,
                        Layout layout, Existing existing, Bar bar, boolean rawOme) {
    public IfOptions(Scope scope, String nameContains, Level level, boolean mask, boolean merge,
                     boolean visibleOnly, List<String> channels, Layout layout, Existing existing, Bar bar) {
        this(scope,nameContains,level,mask,merge,visibleOnly,channels,layout,existing,bar,false);
    }
    public enum Scope { WHOLE_IMAGE, ALL_ANNOTATIONS, SELECTED_ANNOTATIONS, BY_CLASSIFICATION }
    public enum Level { ALL, TOP_LEVEL, LEAVES, PARENTS, NESTED }
    public enum Layout { SLIDE_ANNOTATION, SLIDE, ANNOTATION, CHANNEL }
    public enum Existing { RENAME, SKIP, OVERWRITE }
    public enum Style { PUBLICATION_WHITE, PUBLICATION_BLACK, CUSTOM, ORIGINAL;
        @Override public String toString() {
            return switch (this) {
                case PUBLICATION_WHITE -> "Publication White";
                case PUBLICATION_BLACK -> "Publication Black";
                case CUSTOM -> "Custom";
                case ORIGINAL -> "Original";
            };
        }
    }
    /** Null channel selection means every available channel, even on a different slide. */
    public IfOptions {
        Objects.requireNonNull(scope);
        Objects.requireNonNull(level);
        Objects.requireNonNull(layout);
        Objects.requireNonNull(existing);
        Objects.requireNonNull(bar);
        nameContains = nameContains == null ? "" : nameContains.strip();
        if (channels != null) {
            channels = channels.stream().map(PortableNames::nfc).toList();
            if (channels.isEmpty()) throw new IllegalArgumentException("Select at least one channel");
        }
    }
    public record Bar(Style style, double microns, int thickness, String font, String textColor,
                      int gap, int marginX, int marginY, boolean outline, boolean contrast) {
        public Bar {
            Objects.requireNonNull(style);
            if (!Double.isFinite(microns) || microns < 0 || thickness < 0 || gap < -1 || marginX < -1 || marginY < -1)
                throw new IllegalArgumentException("Invalid scale bar dimension");
        }
        public static Bar defaults() {
            return new Bar(Style.PUBLICATION_WHITE, 0, 0, "Arial", "#FFFFFF", -1,-1,-1,false,false);
        }
    }
    public static IfOptions defaults() {
        return new IfOptions(Scope.ALL_ANNOTATIONS, "", Level.ALL, false, true, false,
            null, Layout.SLIDE_ANNOTATION, Existing.RENAME, Bar.defaults());
    }
}
