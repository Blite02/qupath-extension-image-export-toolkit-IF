// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import qupath.lib.display.*;
import qupath.lib.display.settings.*;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.hierarchy.PathObjectHierarchy;
import qupath.lib.projects.ProjectImageEntry;
import qupath.lib.regions.RegionRequest;
import qupath.lib.roi.interfaces.ROI;

/** Read-only preflight shared by the wizard and worker. Holds no image buffers or open servers. */
public final class IfPlan {
    public record Region(String id, String name, String classification, String folder,
                         ROI roi, RegionRequest request) {
        int width() { return Math.max(1,(int)Math.round(request.getWidth()/request.getDownsample())); }
        int height() { return Math.max(1,(int)Math.round(request.getHeight()/request.getDownsample())); }
    }
    record Channel(int index, String name, int color, float min, float max, boolean visible) {
        DirectServerChannelInfo transform(ImageData<BufferedImage> data) {
            var info = new DirectServerChannelInfo(data,index);
            info.setLUTColor((color>>16)&255,(color>>8)&255,color&255);
            info.setMinDisplay(min);
            info.setMaxDisplay(max);
            return info;
        }
    }
    record Slide(String name, int total, List<Region> regions, List<Channel> channels,
                 int bytesPerPixel, boolean rgb, double pixelWidth, String type, double gamma,
                 boolean invert, String error) {}
    final List<Slide> slides = new ArrayList<>();
    final Set<String> warnings = new LinkedHashSet<>();
    public long files, matched, annotations, peakBytes, bytes;
    public int maxWidth, maxHeight;
    private final Set<String> signatures = new LinkedHashSet<>();
    private final Set<Integer> counts = new TreeSet<>();
    private boolean large;
    private boolean disk;

    public static List<String> names(ImageServer<?> s) {
        return names(s.getMetadata().getChannels().stream().map(c->c.getName()).toList(),s.isRGB());
    }
    public static List<String> names(List<String> names, boolean rgb) {
        var result = new ArrayList<String>();
        var used = new HashSet<String>();
        for (int i=0; i<names.size(); i++) {
            String n = rgb && names.size()==3 ? List.of("Red","Green","Blue").get(i) : names.get(i);
            if (n==null || n.isBlank()) n="Channel_"+(i+1);
            n=PortableNames.nfc(n);
            String key=n;
            for(int k=2; !used.add(PortableNames.key(key)); k++) key=n+" ["+k+"]";
            result.add(key);
        }
        return result;
    }

    static List<Channel> channels(ImageData<BufferedImage> data, RenderedExportConfig cfg) throws java.io.IOException {
        var opt = cfg.ifOptions();
        var s = data.getServer();
        var labels = names(s);
        boolean raw = cfg.getDisplaySettingsMode()==RenderedExportConfig.DisplaySettingsMode.RAW;
        var captured = cfg.getCapturedDisplaySettings();
        var display = raw && !opt.visibleOnly() ? null : ImageDisplay.create(data);
        if (captured!=null && !raw) {
            // Applying settings through QuPath's helper can also write LUT colors to the server.
            // Validate compatibility, then copy the numbers without mutating any server or viewer.
            if (!DisplaySettingUtils.settingsCompatibleWithDisplay(display,captured))
                throw new IllegalArgumentException("Incompatible display settings for "+labels+". Use per-image settings.");
        } else if (!raw && (cfg.getDisplaySettingsMode()==RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER
                || cfg.getDisplaySettingsMode()==RenderedExportConfig.DisplaySettingsMode.SAVED_PRESET))
            throw new IllegalArgumentException("Viewer or saved display preset unavailable");
        var all = new ArrayList<Channel>();
        for (int i=0; i<s.nChannels(); i++) {
            int index=i;
            String name = labels.get(i);
            if (opt.channels()!=null && !opt.channels().contains(name)) continue;
            ChannelDisplayInfo info = display==null ? null : display.availableChannels().stream()
                    .filter(c->c instanceof DirectServerChannelInfo d && d.getChannel()==index)
                    .findFirst().orElse(null);
            boolean visible = info==null || display.selectedChannels().contains(info);
            int color = s.getChannel(i).getColor();
            if (s.isRGB() && info==null) {
                color = new int[]{0xff0000,0x00ff00,0x0000ff}[i];
                if (display!=null) {
                    info = display.availableChannels().stream().filter(c->c.getName().equalsIgnoreCase(name))
                            .findFirst().orElse(null);
                    var composite = display.selectedChannels().stream()
                            .filter(c->!c.isAdditive() && c.getName().toLowerCase(Locale.ROOT).startsWith("rgb"))
                            .findFirst().orElse(null);
                    visible = composite!=null || (info!=null && display.selectedChannels().contains(info));
                    if(composite!=null) info=composite;
                }
            } else if (info!=null && info.getColor()!=null) color=info.getColor();
            if(raw) info=null;
            float min=info==null ? s.getPixelType().getLowerBound().floatValue() : info.getMinDisplay();
            float max=info==null ? s.getPixelType().getUpperBound().floatValue() : info.getMaxDisplay();
            if(captured!=null && !raw && info!=null) {
                String key=info.getName();
                var match=captured.getChannels().stream().filter(c->c.getName().equals(key)).findFirst()
                        .orElseThrow(()->new IllegalArgumentException("Missing display setting for "+key));
                visible=match.isShowing();
                min=match.getMinDisplay();
                max=match.getMaxDisplay();
                var lut=match.getColor();
                if(lut!=null && info instanceof DirectServerChannelInfo)
                    color=(lut.getRed()<<16)|(lut.getGreen()<<8)|lut.getBlue();
            }
            if (opt.visibleOnly() && !visible) continue;
            if (!Float.isFinite(min) || !Float.isFinite(max) || min==max)
                throw new IllegalArgumentException("Invalid display range for "+name);
            all.add(new Channel(i,name,color,min,max,visible));
        }
        return List.copyOf(all);
    }

    static List<Region> regions(ImageServer<BufferedImage> s, PathObjectHierarchy hierarchy, RenderedExportConfig cfg) {
        var o=cfg.ifOptions();
        double ds=RenderedImageExporter.resolveEffectiveDownsample(cfg,s);
        if(o.scope()==IfOptions.Scope.WHOLE_IMAGE)
            return List.of(new Region("","","","Whole",null,RegionRequest.createInstance(
                    s.getPath(),ds,0,0,s.getWidth(),s.getHeight(),0,0)));
        var selected = new HashSet<>(hierarchy.getSelectionModel().getSelectedObjects());
        var all = hierarchy.getAnnotationObjects().stream()
                .filter(a->a.hasROI() && a.getROI().isArea() && !a.getROI().isEmpty())
                .sorted(Comparator.comparingDouble((PathObject a)->a.getROI().getBoundsY())
                    .thenComparingDouble(a->a.getROI().getBoundsX()).thenComparing(a->a.getID().toString()))
                .toList();
        List<Region> result=new ArrayList<>();
        Set<String> used=new HashSet<>();
        int sequence=0;
        for (var a:all) {
            String n=Objects.toString(a.getName(),"");
            String folder=unique(safe(n.isBlank()? String.format(Locale.ROOT,"Annotation_%03d",++sequence):n),used);
            if (o.scope()==IfOptions.Scope.SELECTED_ANNOTATIONS && !selected.contains(a)) continue;
            if (cfg.getSelectedClassifications()!=null && !cfg.getSelectedClassifications().contains(ClassNames.displayName(a))) continue;
            if (!PortableNames.key(n).contains(PortableNames.key(o.nameContains()))) continue;
            boolean nested=a.getParent()!=null && a.getParent().isAnnotation();
            boolean parent=a.getChildObjects().stream().anyMatch(PathObject::isAnnotation);
            if (!switch(o.level()) {
                case ALL -> true;
                case TOP_LEVEL -> !nested;
                case LEAVES -> !parent;
                case PARENTS -> parent;
                case NESTED -> nested;
            }) continue;
            var roi=a.getROI();
            int pad=cfg.getPaddingPixels();
            int x=Math.max(0,(int)Math.floor(roi.getBoundsX())-pad);
            int y=Math.max(0,(int)Math.floor(roi.getBoundsY())-pad);
            int x2=Math.min(s.getWidth(), (int)Math.ceil(roi.getBoundsX()+roi.getBoundsWidth())+pad);
            int y2=Math.min(s.getHeight(), (int)Math.ceil(roi.getBoundsY()+roi.getBoundsHeight())+pad);
            var request=RegionRequest.createInstance(s.getPath(),ds,x,y,Math.max(0,x2-x),Math.max(0,y2-y),roi.getZ(),roi.getT());
            result.add(new Region(a.getID().toString(),n,ClassNames.displayName(a),folder,roi,request));
        }
        return List.copyOf(result);
    }

    static String safe(String name) {
        String n=name.replaceAll("[\\p{Cntrl}<>:\"/\\\\|?*]","_").strip();
        n=PortableNames.nfc(n);
        n=n.replaceAll("[. ]+$","");
        if(n.isBlank()) n="Unnamed";
        if(n.startsWith(".")) n="_"+n; // Avoid creating hidden Finder items.
        n=PortableNames.shorten(n,60,48);
        if(n.matches("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?")) n="_"+n;
        return n;
    }
    static String unique(String base,Set<String> used) {
        return PortableNames.unique(base,used);
    }

    Slide inspect(String name, ImageData<BufferedImage> data, PathObjectHierarchy hierarchy, RenderedExportConfig c) throws java.io.IOException {
        var s=data.getServer();
        var regions=regions(s,hierarchy,c);
        var ch=channels(data,c);
        var o=c.ifOptions();
        var labels=ch.stream().map(Channel::name).toList();
        var signature=s.getPixelType()+" "+(s.isRGB()?"RGB components ":"Channels ")+names(s)+" → "+labels;
        signatures.add(signature);
        counts.add(ch.size());
        if(o.channels()!=null && !names(s).containsAll(o.channels()))
            warnings.add(name+" available "+names(s)+", requested "+o.channels()+", matched "+labels);
        if (regions.isEmpty()) warnings.add(name+" — no matching area annotations");
        if (ch.isEmpty()) warnings.add(name+" — no matching channels");
        var settings=c.getCapturedDisplaySettings();
        double gamma=settings!=null && settings.getGamma()>0 ? settings.getGamma() : 1;
        var slide=new Slide(name,hierarchy.getAnnotationObjects().size(),regions,ch,
                s.nChannels()*s.getPixelType().getBytesPerPixel(),s.isRGB(),s.getPixelCalibration().getPixelWidthMicrons(),
                s.getPixelType().name(),gamma,settings!=null && settings.invertBackground(),"");
        slides.add(slide);
        int per=ch.isEmpty()?0:(c.splitChannel().enabled()?ch.size():0)+(o.merge()?1:0);
        annotations+=slide.total();
        if(o.scope()!=IfOptions.Scope.WHOLE_IMAGE) matched+=regions.size();
        files+=(long)(per+(o.rawOme() && per>0?1:0))*regions.size();
        for (var region:regions) {
            int w=region.width(), h=region.height();
            long area=(long)w*h;
            if(area>(long)maxWidth*maxHeight) { maxWidth=w; maxHeight=h; }
            // Single worker. Raw + transform scratch + composite/reference + writer + optional overlays.
            long memory=area*(slide.bytesPerPixel()+24L+(c.getRenderMode()==RenderedExportConfig.RenderMode.NONE?0:12));
            peakBytes=Math.max(peakBytes,memory);
            bytes+=3L*area*per;
            if (o.rawOme() && per>0) bytes+=(long)region.request().getWidth()*region.request().getHeight()*slide.bytesPerPixel();
            if (c.getFormat()==OutputFormat.OME_TIFF_PYRAMID) bytes+=area*per;
            if (area>100_000_000L || memory>Runtime.getRuntime().maxMemory()*.55) large=true;
            var bar=PublicationBar.layout(c,w,h,slide.pixelWidth()*region.request().getDownsample());
            if(!bar.warning().isEmpty()) warnings.add(name+" / "+region.folder()+": "+bar.warning());
        }
        return slide;
    }
    public static IfPlan scan(List<ProjectImageEntry<BufferedImage>> entries, RenderedExportConfig c,
                             ProjectImageEntry<BufferedImage> active, PathObjectHierarchy live,
                             BooleanSupplier cancel) {
        IfPlan p=new IfPlan();
        for(var entry:entries) {
            if(cancel.getAsBoolean()) throw new java.util.concurrent.CancellationException();
            try(var data=entry.readImageData()) {
                p.inspect(entry.getImageName(),data,entry.equals(active) && live!=null?live:data.getHierarchy(),c);
            } catch(Exception e) {
                String error=entry.getImageName()+": "+e;
                p.slides.add(new Slide(entry.getImageName(),0,List.of(),List.of(),0,false,0,"",1,false,error));
                p.warnings.add(error);
            }
        }
        if(p.signatures.size()>1) p.warnings.add("Different channel sets: review the matched channels above.");
        if(p.large) p.warnings.add("Large rendered image. Increase downsample if memory is limited.");
        if(c.ifOptions().existing()==IfOptions.Existing.OVERWRITE)
            p.warnings.add("Overwrite is selected. Existing output images with matching names will be replaced.");
        long usable=c.getOutputDirectory().getUsableSpace();
        if(usable>0 && p.bytes>usable) {
            p.disk=true;
            p.warnings.add("Uncompressed data exceed available disk space.");
        }
        return p;
    }

    public boolean needsConfirmation() { return large || disk || !warnings.isEmpty(); }
    public String summary() {
        return String.format(Locale.ROOT,
            "Slides %d   •   Annotations %d / %d matched   •   Channels %s   •   Files %d%nLargest %d × %d px   •   Peak ~%.1f MiB (1 worker)   •   Uncompressed ~%.1f MiB",
            slides.size(),matched,annotations,counts,files,maxWidth,maxHeight,peakBytes/1048576.,bytes/1048576.);
    }
    public String details() {
        return summary()+"\n"+String.join(" / ",signatures)+"\n"+warnings.stream().limit(8).collect(Collectors.joining("\n"))
                +(warnings.size()>8?"\n… "+(warnings.size()-8)+" more warnings":"");
    }
}
