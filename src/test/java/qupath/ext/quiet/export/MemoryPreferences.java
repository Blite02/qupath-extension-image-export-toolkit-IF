// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;
import java.util.*;
import java.util.prefs.*;
/** Isolate test runs from the user's real QuPath preferences on Windows. */
public final class MemoryPreferences implements PreferencesFactory {
    private final Node root = new Node(null, "");
    public Preferences userRoot() { return root; }
    public Preferences systemRoot() { return root; }
    private static class Node extends AbstractPreferences {
        private final Map<String,String> values = new HashMap<>();
        private final Map<String,Node> children = new HashMap<>();
        Node(Node parent, String name) { super(parent,name); }
        protected String[] keysSpi() { return values.keySet().toArray(String[]::new); }
        protected String[] childrenNamesSpi() { return children.keySet().toArray(String[]::new); }
        protected void putSpi(String k,String v) { values.put(k,v); }
        protected String getSpi(String k) { return values.get(k); }
        protected void removeSpi(String k) { values.remove(k); }
        protected void removeNodeSpi() { values.clear(); }
        protected Node childSpi(String n) { return children.computeIfAbsent(n,k->new Node(this,k)); }
        protected void syncSpi() {}
        protected void flushSpi() {}
    }
}
