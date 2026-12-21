// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.io.*;
import java.nio.file.*;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import static qupath.ext.quiet.export.IfPlan.*;

/** Incremental, UTF-8 file audit. A repeat run has a separate pair of logs. */
final class ExportManifest implements AutoCloseable {
    private final BufferedWriter csv;
    private final BufferedWriter info;
    private final Path root;
    final List<String> errors = new ArrayList<>();
    int success, skipped, failed, slideFailures;
    boolean cancelled;

    ExportManifest(Path root, IfPlan plan, RenderedExportConfig cfg) throws IOException {
        this.root=Files.createDirectories(root);
        String suffix="";
        for(int i=2; Files.exists(root.resolve("export_manifest"+suffix+".csv")) ||
                Files.exists(root.resolve("export_info"+suffix+".txt"));i++) suffix="_"+i;
        csv=Files.newBufferedWriter(root.resolve("export_manifest"+suffix+".csv"),StandardOpenOption.CREATE_NEW);
        try {
            csv.write("Source_Image,Annotation_ID,Annotation_Name,Annotation_Class,Channel_Index,Channel_Name,Output_Type,X,Y,Width,Height,Downsample,Pixel_Size,Display_Min,Display_Max,Scale_Bar_Enabled,Scale_Bar_Style,Scale_Bar_Length_um,Scale_Bar_Length_px,Scale_Bar_Position,Scale_Bar_Thickness,Scale_Bar_Font,Scale_Bar_Font_Size,Scale_Bar_Color,Output_File,Export_Status,Error_Message,Data_Source,Pixel_Type,Channel_LUT,Z,T,Output_Width,Output_Height,Text_Color,Gamma,Inverted,Effective_um_px,Bar_X,Bar_Y,Font_Weight,Grayscale\n");
            info=Files.newBufferedWriter(root.resolve("export_info"+suffix+".txt"),StandardOpenOption.CREATE_NEW);
        } catch(IOException e) { csv.close(); throw e; }
        try {
            info.write(ScriptGenerator.versionLine()+"   "+OffsetDateTime.now()+"\n");
            info.write("Platform: "+System.getProperty("os.name")+" "+System.getProperty("os.arch")
                    +" / Java "+Runtime.version()+"\n");
            info.write("Rendered RGB (display mapped, not for raw intensity measurements). RGB Component is a composite component.\n");
            info.write("Coordinates and Pixel_Size (µm/px) refer to the source. Effective_um_px uses horizontal calibration.\n");
            info.write("Display "+cfg.getDisplaySettingsMode()+"   Format "+cfg.getFormat()+"   Overlay "+cfg.getRenderMode()+"\n");
            info.write(cfg.ifOptions()+"\n"+cfg.scaleBar()+"\n"+plan.summary()+"\n");
            for(var slide:plan.slides) info.write(slide.name()+"  "+slide.type()+"  RGB="+slide.rgb()+
                "   width="+slide.pixelWidth()+" µm/px   "+slide.channels()+"\n");
            for(var warning:plan.warnings) note(warning);
            info.flush();
        } catch (IOException e) { try { csv.close(); } finally { info.close(); } throw e; }
    }
    void note(String text) throws IOException { info.write(text+"\n"); }
    int completed() { return success+skipped+failed; }
    void slideError(String text) throws IOException {
        slideFailures++;
        errors.add(text);
        note("Slide error: "+text);
    }
    private static String join(List<Channel> channels, Function<Channel,Object> f) {
        return channels.stream().map(c->String.valueOf(f.apply(c))).collect(Collectors.joining(" | "));
    }
    private static String cell(Object obj) {
        String text=Objects.toString(obj,"");
        return "\""+text.replace("\"","\"\"")+"\"";
    }
    void record(Slide slide, Region region, Channel single, RenderedExportConfig cfg, PublicationBar bar,
                Path output, int w, int h, String status, String reason) throws IOException {
        var q=region.request();
        var cs=single!=null?List.of(single):slide.channels();
        var b=bar.enabled();
        Object[] row={slide.name(),region.id(),region.name(),region.classification(),
                join(cs,Channel::index),join(cs,Channel::name),single==null?"Merge":"Single_Channel",
                q.getX(),q.getY(),q.getWidth(),q.getHeight(),q.getDownsample(),slide.pixelWidth(),
                join(cs,Channel::min),join(cs,Channel::max),b,cfg.ifOptions().bar().style(),
                b?bar.um():"",b?bar.pixels():"",cfg.scaleBar().position(),b?bar.thickness():"",
                b?bar.font().getFamily():"",b?bar.font().getSize():"",PublicationBar.hex(bar.line()),
                root.relativize(output),status,reason,slide.rgb()?"RGB Component":"Multichannel (rendered)",
                slide.type(),join(cs,c->String.format(Locale.ROOT,"#%06X",c.color()&0xffffff)),
                q.getZ(),q.getT(),w,h,PublicationBar.hex(bar.text()),slide.gamma(),slide.invert(),
                slide.pixelWidth()*q.getDownsample(),b?bar.x():"",b?bar.y():"",
                b?(bar.font().isBold()?"Bold":"Regular"):"",single!=null && cfg.splitChannel().grayscale()};
        writeRow(row,output,status,reason);
    }
    void raw(Slide s,Region r,qupath.lib.images.servers.ImageServer<?> server,Path path,String status,String reason) throws IOException {
        var q=r.request();
        var indices=java.util.stream.IntStream.range(0,server.nChannels()).mapToObj(Integer::toString).collect(Collectors.joining(" | "));
        Object[] row={s.name(),r.id(),r.name(),r.classification(),indices,String.join(" | ",IfPlan.names(server)),
            "Raw_OME",q.getX(),q.getY(),q.getWidth(),q.getHeight(),1,s.pixelWidth(),"","",false,"","","","","","","","",
            root.relativize(path),status,reason,s.rgb()?"RGB source":"Raw multichannel",s.type(),"",q.getZ(),q.getT(),
            q.getWidth(),q.getHeight(),"","","",s.pixelWidth(),"","","",""};
        writeRow(row,path,status,reason);
    }
    private void writeRow(Object[] row,Path output,String status,String reason) throws IOException {
        csv.write(Arrays.stream(row).map(ExportManifest::cell).collect(Collectors.joining(",")));
        csv.newLine();
        csv.flush();
        switch(status) {
            case "Success" -> success++;
            case "Skipped" -> skipped++;
            default -> { failed++; if (errors.size()<50) errors.add(output.getFileName()+": "+reason); }
        }
        if(!reason.isEmpty()) note(status+" "+root.relativize(output)+" — "+reason);
    }
    String summary() {
        return String.format(Locale.ROOT,"Files: %d successful, %d failed, %d skipped. Slide errors: %d. %s",
                success,failed,skipped,slideFailures,cancelled?"Cancelled.":"");
    }
    public void close() throws IOException {
        try(csv;info) { note(summary()); }
    }
}
