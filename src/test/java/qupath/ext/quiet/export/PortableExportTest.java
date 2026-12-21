// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.awt.Font;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static qupath.ext.quiet.export.IfAcceptanceTest.*;
import static qupath.ext.quiet.export.IfOptions.*;

class PortableExportTest {
    @Test void accentedFolderIdentityAndVisibility() {
        Set<String> used = new HashSet<>();
        assertEquals("Café", IfPlan.unique("Cafe\u0301", used));
        assertEquals("CAFÉ_2", IfPlan.unique("CAFÉ", used));
        assertEquals("_.隐藏", IfPlan.safe(".隐藏"));
        assertEquals("A_B", IfPlan.safe("A:B"));
        assertEquals("_CON", IfPlan.safe("CON"));
        assertEquals("Unnamed", IfPlan.safe(".."));
        assertEquals(List.of("Café","CAFÉ [2]"), IfPlan.names(List.of("Cafe\u0301","CAFÉ"), false));
    }

    @Test void longUnicodeNamesRemainValid() {
        String name="区".repeat(47)+"🔬"+"免疫荧光".repeat(25);
        String part=IfPlan.safe(name);
        assertTrue(part.startsWith("区".repeat(47)+"🔬"));
        for (String label : List.of(name,"各".repeat(100),"🔬".repeat(100),"각".repeat(90),"A".repeat(160))) {
            String result=PortableNames.shorten(label,135,110);
            assertTrue(StandardCharsets.UTF_8.newEncoder().canEncode(result));
            assertTrue(Normalizer.normalize(result+"_2147483647.ome.tif",Normalizer.Form.NFD)
                    .getBytes(StandardCharsets.UTF_8).length<=255);
        }
    }

    @Test void exportToFinderStylePaths(@TempDir Path tmp) throws Exception {
        var dir=tmp.resolve("免疫实验 Day 1").resolve("Zoe's IF $1");
        try (var data=sample(2)) {
            var annotations=new ArrayList<>(data.getHierarchy().getAnnotationObjects());
            annotations.get(0).setName(".Cafe\u0301"+"细胞".repeat(27));
            annotations.get(1).setName(".Café"+"细胞".repeat(27));
            var settings=new IfOptions(Scope.ALL_ANNOTATIONS,"CAFE\u0301",Level.ALL,false,
                    true,false,null,Layout.SLIDE_ANNOTATION,Existing.RENAME,Bar.defaults());
            String slide=IfPlan.safe("荧光切片".repeat(12));
            var cfg=config(dir,settings,true);
            var plan=run(data,cfg,slide);
            assertEquals(8,plan.files);
            assertEquals(2,plan.slides.getFirst().regions().stream().map(IfPlan.Region::folder).distinct().count());
            assertEquals(8,files(dir,".png").size());
            run(data,cfg,slide);
            assertEquals(16,files(dir,".png").size());
            for(var f:files(dir,".png")) {
                assertFalse(f.getParent().getFileName().toString().startsWith("."));
                assertEquals(100,read(f).getWidth());
            }
            assertTrue(Files.readString(dir.resolve("export_info.txt")).contains("Platform: "));
            assertTrue(Files.readString(dir.resolve("export_manifest.csv")).contains("细胞"));
        }
    }

    @Test void unavailableFontStillRendersCalibratedUnits() {
        var font=PublicationBar.labelFont("QuIET_NoSuchFamily_390121",Font.PLAIN,22,"50 µm");
        assertNotEquals("QuIET_NoSuchFamily_390121",font.getName());
        assertEquals(-1,font.canDisplayUpTo("50 µm"));
        assertEquals(22,font.getSize());
        var bar=new Bar(Style.PUBLICATION_WHITE,50,3,"QuIET_NoSuchFamily_390121",
                 "#FFFFFF",3,7,7,false,false);
        var settings=new IfOptions(Scope.ALL_ANNOTATIONS,"",Level.ALL,false,true,
                false,null,Layout.SLIDE,Existing.RENAME,bar);
        var layout=PublicationBar.layout(config(Path.of("."),settings,true),616,407,.3255);
        assertTrue(layout.enabled());
        assertEquals(50/.3255,layout.pixels(),1e-9);
        assertFalse(layout.label().getBounds().isEmpty());
    }

    @Test void macPathRoundTripsThroughGeneratedGroovy() {
        String path="/Volumes/研究 数据/Zoë's $IF/实验 1";
        String actual=(String)new groovy.lang.GroovyShell().evaluate("return "+ScriptGenerator.quote(path));
        assertEquals(path,actual);
    }
}
