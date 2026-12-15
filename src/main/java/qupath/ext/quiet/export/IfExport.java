// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.BooleanSupplier;
import qupath.lib.classifiers.pixel.*;
import qupath.lib.display.*;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.*;
import qupath.lib.images.writers.ome.OMEPyramidWriter;
import qupath.lib.regions.RegionRequest;
import static qupath.ext.quiet.export.IfPlan.*;
import static qupath.ext.quiet.export.IfOptions.*;

/** Raster export within QuIET. One read per ROI, one output buffer at a time. */
final class IfExport {
    interface Progress { void update(int done,String message); }
    private final ExportManifest log;
    private final BooleanSupplier cancelled;
    private final Progress progress;
    private final Set<String> reserved = new HashSet<>();
    IfExport(ExportManifest log,BooleanSupplier cancelled,Progress progress) {
        this.log=log; this.cancelled=cancelled; this.progress=progress;
    }

    void write(ImageData<BufferedImage> data, Slide slide, RenderedExportConfig cfg,
               String base, int imageIndex, PixelClassifier classifier, MapOverlaySource mapSource) throws Exception {
        if (slide.channels().isEmpty() || slide.regions().isEmpty()) return;
        var transforms=slide.channels().stream().map(c->c.transform(data)).toList();
        if(classifier!=null && !classifier.supportsImage(data)) throw new IOException("Classifier incompatible");
        try(var classServer=classifier==null?null:new PixelClassificationImageServer(data,classifier);
            var map=mapSource==null?null:mapSource.open(data)) {
            int index=0;
            for(var region:slide.regions()) {
                if(cancelled.getAsBoolean()) break;
                index++;
                var q=region.request();
                BufferedImage raw=null;
                BufferedImage reference=null;
                var bar=PublicationBar.omitted("");
                String error="";
                int w=region.width(),h=region.height();
                try {
                    long pixels=(long)w*h;
                    if (q.getWidth()<1 || q.getHeight()<1) throw new IOException("ROI outside image");
                    if (pixels>Integer.MAX_VALUE-8 || pixels*(slide.bytesPerPixel()+24L)>Runtime.getRuntime().maxMemory()*.8)
                        throw new IOException("Region exceeds raster/heap limit. Increase downsample or use Tiled Export.");
                    raw=data.getServer().readRegion(q.updatePath(data.getServer().getPath()));
                    if (raw==null || raw.getRaster().getNumBands()<data.getServer().nChannels())
                        throw new IOException("Missing image data or channel bands");
                    w=raw.getWidth(); h=raw.getHeight();
                    bar=PublicationBar.layout(cfg,w,h,slide.pixelWidth()*q.getDownsample());
                    var style=cfg.ifOptions().bar();
                    if(bar.enabled() && (style.style()==Style.ORIGINAL || style.style()==Style.CUSTOM && style.contrast())) {
                        reference=render(raw,transforms,-1,false,slide);
                        if(style.style()==Style.CUSTOM) bar=bar.contrast(reference);
                    }
                } catch(Exception e) { error=e.toString(); }
                Set<String> names=new HashSet<>();
                names.add("merge");
                names.add("raw");
                int start=cfg.splitChannel().enabled()?0:transforms.size();
                int end=transforms.size()+(cfg.ifOptions().merge()?1:0);
                for (int i=start;i<end && !cancelled.getAsBoolean();i++) {
                    int band=i==transforms.size()?-1:i;
                    Channel channel=band<0?null:slide.channels().get(band);
                    String ch=channel==null?"Merge":unique(safe(channel.name()),names);
                    Path path=output(cfg,base,region.folder(),ch,cfg.getFormat().getExtension());
                    String status="Success",reason=bar.warning();
                    progress.update(log.completed(),"ROI "+index+"/"+slide.regions().size()+" • "+ch+
                            " • Failed "+log.failed);
                    try {
                        if(!error.isEmpty()) throw new IOException(error);
                        if(Files.exists(path) && cfg.ifOptions().existing()==Existing.SKIP) {
                            status="Skipped"; reason="File exists";
                        } else {
                            var rgb=render(raw,transforms,band,cfg.splitChannel().grayscale(),slide);
                            rgb=RenderedImageExporter.decorateChannels(rgb,data,cfg,q,channel,slide.name(),
                                    imageIndex+index-1,classServer,map);
                            finish(rgb,cfg,region,bar,reference,1);
                            if(cancelled.getAsBoolean()) break;
                            save(rgb,path,cfg,slide.pixelWidth()*q.getDownsample(),
                                    data.getServer().getPixelCalibration().getPixelHeightMicrons()*q.getDownsample());
                        }
                    } catch(Exception ex) {
                        if(cancelled.getAsBoolean()) break;
                        status="Failed"; reason=ex.toString();
                    }
                    log.record(slide,region,channel,cfg,bar,path,w,h,status,reason);
                }
                if(cfg.ifOptions().rawOme() && !cancelled.getAsBoolean()) {
                    Path path=output(cfg,base,region.folder(),"Raw","ome.tif");
                    String status="Success",reason="";
                    progress.update(log.completed(),"ROI "+index+" • Raw OME-TIFF");
                    try {
                        if(Files.exists(path) && cfg.ifOptions().existing()==Existing.SKIP) {
                            status="Skipped"; reason="File exists";
                        } else {
                            Files.createDirectories(path.getParent());
                            Path tmp=path.resolveSibling(".quiet-"+UUID.randomUUID()+".ome.tif");
                            try {
                                new OMEPyramidWriter.Builder(data.getServer()).region(q.getX(),q.getY(),q.getWidth(),q.getHeight())
                                        .zSlice(q.getZ()).timePoint(q.getT()).downsamples(1).losslessCompression()
                                        .parallelize(false).build().writePyramid(tmp.toString());
                                if(cancelled.getAsBoolean()) break;
                                publish(tmp,path,cfg);
                            } finally { Files.deleteIfExists(tmp); }
                        }
                    } catch(Exception | LinkageError ex) {
                        status="Failed"; reason=ex.toString();
                    }
                    log.raw(slide,region,data.getServer(),path,status,reason);
                }
            }
        }
    }

    static BufferedImage render(BufferedImage raw, List<DirectServerChannelInfo> transforms,
                                int index, boolean gray, Slide slide) {
        BufferedImage result=index>=0? RenderedImageExporter.renderSingleChannel(raw,transforms.get(index),gray)
                :ImageDisplay.applyTransforms(raw,null,transforms,ChannelDisplayMode.COLOR);
        // A few single-channel transforms can return their input. Never draw on a server tile.
        if(result==raw || result.getType()!=BufferedImage.TYPE_INT_RGB) {
            var copy=new BufferedImage(raw.getWidth(),raw.getHeight(),BufferedImage.TYPE_INT_RGB);
            var g=copy.createGraphics();
            try { g.drawImage(result,0,0,null); } finally { g.dispose(); }
            result=copy;
        }
        if (slide.gamma()!=1 || slide.invert()) {
            int[] lut=new int[256];
            for(int j=0;j<256;j++) {
                int value=(int)Math.round(255*Math.pow(j/255.,slide.gamma()));
                lut[j]=slide.invert()?255-value:value;
            }
            for(int y=0;y<result.getHeight();y++) for(int x=0;x<result.getWidth();x++) {
                int pixel=result.getRGB(x,y);
                result.setRGB(x,y,lut[(pixel>>16)&255]<<16|lut[(pixel>>8)&255]<<8|lut[pixel&255]);
            }
        }
        return result;
    }
    private static void finish(BufferedImage img, RenderedExportConfig cfg, Region region,
                               PublicationBar bar, BufferedImage backdrop, double zoom) {
        var g=img.createGraphics();
        try {
            var q=region.request();
            int w=img.getWidth(),h=img.getHeight();
            if (cfg.ifOptions().mask() && region.roi()!=null) {
                var transform=AffineTransform.getScaleInstance(zoom/q.getDownsample(),zoom/q.getDownsample());
                transform.translate(-q.getX(),-q.getY());
                var exterior=new Area(new Rectangle(0,0,w,h));
                exterior.subtract(new Area(transform.createTransformedShape(region.roi().getShape())));
                g.setColor(Color.BLACK);
                g.fill(exterior);
            }
            g.scale(zoom,zoom);
            bar.paint(g,(int)Math.round(w/zoom),(int)Math.round(h/zoom),cfg,backdrop!=null?backdrop:img);
        } finally { g.dispose(); }
    }
    static BufferedImage preview(ImageData<BufferedImage> data, RenderedExportConfig cfg,
                                 PixelClassifier classifier, MapOverlaySource mapSource, int limit) throws Exception {
        var server=data.getServer();
        var regions=regions(server,data.getHierarchy(),cfg);
        if(regions.isEmpty()) throw new IOException("No matching area on the current image");
        var region=regions.get(0);
        // Resolve display in a detached ImageData; never apply a preset to the open viewer.
        var detached=new ImageData<>(server,data.getImageType());
        data.getProperties().forEach(detached::setProperty);
        var ch=channels(detached,cfg);
        if(ch.isEmpty()) throw new IOException("No matching channels");
        var settings=cfg.getCapturedDisplaySettings();
        var slide=new Slide("",0,List.of(region),ch,0,server.isRGB(),server.getPixelCalibration().getPixelWidthMicrons(),
                "",settings==null?1:settings.getGamma(),settings!=null && settings.invertBackground(),"");
        var q=region.request();
        double zoom=Math.min(1,limit/(double)Math.max(region.width(),region.height()));
        var read=q.updateDownsample(q.getDownsample()/zoom);
        var raw=server.readRegion(read);
        int band=cfg.ifOptions().merge()?-1:0;
        var rgb=render(raw,ch.stream().map(c->c.transform(detached)).toList(),band,cfg.splitChannel().grayscale(),slide);
        var bar=PublicationBar.layout(cfg,region.width(),region.height(),slide.pixelWidth()*q.getDownsample());
        if(!bar.warning().isEmpty()) throw new IOException(bar.warning());
        if(cfg.ifOptions().bar().style()==Style.CUSTOM && cfg.ifOptions().bar().contrast()) bar=bar.contrast(rgb,zoom);
        try(var classServer=classifier==null?null:new PixelClassificationImageServer(data,classifier);
            var map=mapSource==null?null:mapSource.open(data)) {
            rgb=RenderedImageExporter.decorateChannels(rgb,data,cfg,read,band<0?null:ch.get(0),
                    server.getMetadata().getName(),0,classServer,map);
        }
        finish(rgb,cfg,region,bar,null,zoom);
        return rgb;
    }

    private Path output(RenderedExportConfig cfg,String slide,String roi,String ch,String extension) {
        Path root=cfg.getOutputDirectory().toPath();
        var opt=cfg.ifOptions();
        var folder=switch(opt.layout()) {
            case SLIDE_ANNOTATION -> root.resolve(slide).resolve(roi);
            case SLIDE -> root.resolve(slide);
            case ANNOTATION -> root.resolve(roi);
            case CHANNEL -> root.resolve(ch);
        };
        String stem=slide+"_"+roi+"_"+ch;
        if(stem.length()>135) stem=stem.substring(0,110)+"_"+Integer.toHexString(stem.hashCode());
        String ext="."+extension;
        Path p=folder.resolve(stem+ext);
        for (int k=2; (opt.existing()==Existing.RENAME && Files.exists(p)) ||
                !reserved.add(p.toString().toLowerCase(Locale.ROOT)); k++)
            p=folder.resolve(stem+"_"+k+ext);
        return p;
    }
    private static void save(BufferedImage image,Path path,RenderedExportConfig cfg,double sx,double sy) throws Exception {
        Files.createDirectories(path.getParent());
        Path tmp=path.resolveSibling(".quiet-"+UUID.randomUUID()+"."+cfg.getFormat().getExtension());
        try {
            if(cfg.getFormat()==OutputFormat.OME_TIFF || cfg.getFormat()==OutputFormat.OME_TIFF_PYRAMID) {
                try(var server=new WrappedBufferedImageServer(path.getFileName().toString(),image)) {
                    if(Double.isFinite(sx) && sx>0 && Double.isFinite(sy) && sy>0)
                        server.setMetadata(new ImageServerMetadata.Builder(server.getMetadata())
                                .pixelSizeMicrons(sx,sy).build());
                    var writer=new OMEPyramidWriter.Builder(server).losslessCompression().tileSize(256).parallelize(false);
                    if(cfg.getFormat()==OutputFormat.OME_TIFF_PYRAMID) {
                        int shortSide=Math.min(image.getWidth(),image.getHeight());
                        if(shortSide<2) throw new IOException("Image is too small for a pyramid");
                        int levels=2;
                        while(shortSide/Math.pow(2,levels)>128) levels++;
                        writer.downsamples(java.util.stream.IntStream.range(0,levels)
                                .mapToDouble(i->Math.pow(2,i)).toArray());
                    }
                    else writer.downsamples(1);
                    writer.build().writePyramid(tmp.toString());
                }
            } else RenderedImageExporter.writePanelImage(image,tmp.toFile(),cfg);
            publish(tmp,path,cfg);
        } catch(LinkageError e) {
            throw new IOException("OME-TIFF requires QuPath Bio-Formats",e);
        } finally { Files.deleteIfExists(tmp); }
    }
    private static void publish(Path tmp,Path path,RenderedExportConfig cfg) throws IOException {
        if(!Files.isRegularFile(tmp) || Files.size(tmp)<1) throw new IOException("Writer produced no output");
        if(cfg.ifOptions().existing()==Existing.OVERWRITE) Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);
        else Files.move(tmp,path);
    }
}
