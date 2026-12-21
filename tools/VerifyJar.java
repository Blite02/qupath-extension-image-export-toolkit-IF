// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ServiceLoader;
import java.util.jar.JarFile;
import qupath.lib.gui.extensions.GitHubProject;
import qupath.lib.gui.extensions.QuPathExtension;

/** Test the packaged extension on a QuPath classpath, without starting the GUI. */
public class VerifyJar {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected JAR path and version");
        Path path = Path.of(args[0]);
        String version = args[1];
        try (var jar = new JarFile(path.toFile())) {
            for (String name : new String[]{"licenses/LICENSE", "licenses/NOTICE",
                    "META-INF/services/qupath.lib.gui.extensions.QuPathExtension",
                    "qupath/ext/quiet/export/IfExport.class", "qupath/ext/quiet/export/PublicationBar.class"}) {
                if (jar.getEntry(name) == null) throw new IllegalStateException("Missing " + name);
            }
            if (jar.stream().anyMatch(e -> e.getName().startsWith("qupath/lib/")
                    || e.getName().matches("(?i).*\\.(jar|dll|so|dylib|jnilib|exe)")
                    || e.getName().endsWith("Test.class")))
                throw new IllegalStateException("Unexpected runtime or test dependency");
            for (var item : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                try (var in = new java.io.DataInputStream(jar.getInputStream(item))) {
                    if (in.readInt()!=0xcafebabe || in.readUnsignedShort()!=0 || in.readUnsignedShort()>65)
                        throw new IllegalStateException("Expected non-preview Java 21 or earlier: "+item.getName());
                }
            }
        }
        var providers = ServiceLoader.load(QuPathExtension.class).stream()
                .filter(p -> p.type().getName().equals("qupath.ext.quiet.QuietExtension")).toList();
        if (providers.size() != 1) throw new IllegalStateException("Unexpected provider count " + providers.size());
        var plugin = providers.getFirst().get();
        var type = plugin.getClass();
        if (!Files.isSameFile(path, Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()))
                || !version.equals(type.getPackage().getImplementationVersion())
                || !"QuIET-IF".equals(plugin.getName())
                || !plugin.getDescription().contains("QuIET-IF")
                || !"0.7.0".equals(plugin.getQuPathVersion().toString()))
            throw new IllegalStateException("Unexpected extension metadata or class origin");
        var repository = ((GitHubProject)plugin).getRepository();
        if (!"Blite02".equals(repository.getOwner()) || !"qupath-extension-image-export-toolkit-IF".equals(repository.getRepo()))
            throw new IllegalStateException("Unexpected GitHub project");
        System.out.println(plugin.getName() + " " + version + " for QuPath " + plugin.getQuPathVersion()
                + " | " + repository.getUrlString());
    }
}
