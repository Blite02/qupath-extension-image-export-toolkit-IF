// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import com.google.gson.*;
import com.google.gson.stream.*;
import qupath.lib.images.ImageData;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectImageEntry;

/** Generated scripts re-enter the same Java renderer to keep channel selection and bars identical. */
public final class IfScript {
    private IfScript() {}
    private static final Gson GSON=new GsonBuilder().serializeSpecialFloatingPointValues().registerTypeAdapter(
        File.class,new TypeAdapter<File>() {
            public File read(JsonReader r) throws IOException { return new File(r.nextString()); }
            public void write(JsonWriter w,File f) throws IOException { w.value(f.getAbsolutePath()); }
        }.nullSafe()).create();

    public static String generate(RenderedExportConfig cfg,String prefix,String suffix,boolean strip) {
        if(cfg.overlays().classifierName()!=null && cfg.overlays().classifierName().startsWith("\0"))
            throw new IllegalArgumentException("Choose a saved classifier to generate an IF script");
        return "// Requires QuIET-IF. Generated with "+ScriptGenerator.versionLine()+". Run once in the project.\n"
             + "// Selected annotations use the active selection at run time. Check the output path and existing-file mode.\n"
             + "def project = getProject()\n"
             + "def recipe = "+ScriptGenerator.quote(GSON.toJson(cfg))+"\n"
             + "println qupath.ext.quiet.export.IfScript.run(project, project.getImageList(), getCurrentImageData(), recipe, "
             + ScriptGenerator.quote(prefix)+", "+ScriptGenerator.quote(suffix)+", "+strip+")\n";
    }
    static RenderedExportConfig decode(String recipe) {
        return RenderedExportConfig.Builder.from(GSON.fromJson(recipe,RenderedExportConfig.class)).build();
    }
    public static String run(Project<BufferedImage> project, List<ProjectImageEntry<BufferedImage>> entries,
                             ImageData<BufferedImage> current,String recipe,String prefix,String suffix,boolean strip)
            throws Exception {
        var cfg=decode(recipe);
        var plan=IfPlan.scan(entries,cfg,current==null?null:project.getEntry(current),
                            current==null?null:current.getHierarchy(),Thread.currentThread()::isInterrupted);
        if(plan.files==0) throw new IOException(plan.details());
        if(plan.needsConfirmation() && !qupath.fx.dialogs.Dialogs.showConfirmDialog("QuIET IF",plan.details()+"\nContinue?"))
            return "Cancelled";
        var classifier=cfg.getRenderMode()==RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY?
                project.getPixelClassifiers().get(cfg.overlays().classifierName()):null;
        var task=BatchExportTask.forRendered(entries,cfg,classifier,MapOverlaySource.forConfig(project,cfg),
                null,false,prefix,suffix,true);
        task.setStripImageExtension(strip,project.getImageList().stream().map(e->e.getImageName()).toList());
        task.setIfPlan(plan);
        task.run();
        return task.get().getSummary();
    }
}
