// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;
import static qupath.ext.quiet.export.IfOptions.*;
import java.awt.image.*;
import java.awt.Color;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.*;
import qupath.lib.color.ColorModelFactory;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

class IfAcceptanceTest {
    @TempDir Path temp;
    static final ImagePlane PLANE=ImagePlane.getDefaultPlane();
    static final String[] RGB={"Red","Green","Blue","Merge"};

    static RenderedExportConfig config(Path dir,IfOptions settings,boolean scale) {
        return new RenderedExportConfig.Builder().ifOptions(settings)
                .regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS)
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED)
                .outputDirectory(dir.toFile()).format(OutputFormat.PNG).downsample(1)
                .includeAnnotations(false).includeDetections(false)
                .splitChannels(true).splitChannelsGrayscale(false).channelColorLegend(false)
                .scaleBarPosition(ScaleBarRenderer.Position.LOWER_RIGHT)
                .showScaleBar(scale).scaleBarBoldText(false).scaleBarColorHex("#ffffff").build();
    }
    static IfOptions options(Style style,double length) {
        return new IfOptions(Scope.ALL_ANNOTATIONS,"",Level.ALL,false,true,false,null,Layout.SLIDE_ANNOTATION,
                Existing.RENAME,new Bar(style,length,0,"Arial","#ffffff",-1,-1,-1,false,false));
    }
    static ImageData<BufferedImage> sample(int count) {
        var img=new BufferedImage(640,480,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<480;y++) for(int x=0;x<640;x++) img.setRGB(x,y,(x%255)<<16|(y%255)<<8|92);
        var server=new WrappedBufferedImageServer("example-"+UUID.randomUUID(),img);
        server.setMetadata(new ImageServerMetadata.Builder(server.getMetadata()).pixelSizeMicrons(.3255,.47).build());
        var data=new ImageData<>(server,ImageData.ImageType.FLUORESCENCE);
        for(int i=0;i<count;i++) {
            var a=PathObjects.createAnnotationObject(ROIs.createRectangleROI(12+i*12,25+i,100,74,PLANE));
            a.setName("A?/1");
            data.getHierarchy().addObject(a);
        }
        return data;
    }
    static IfPlan run(ImageData<BufferedImage> data,RenderedExportConfig cfg,String base) throws Exception {
        var plan=new IfPlan();
        var slide=plan.inspect(data.getServer().getMetadata().getName(),data,data.getHierarchy(),cfg);
        try(var log=new ExportManifest(cfg.getOutputDirectory().toPath(),plan,cfg)) {
            new IfExport(log,()->false,(n,s)->{}).write(data,slide,cfg,base,0,null,null);
            assertEquals(0,log.failed,log.errors.toString());
            assertEquals(plan.files,log.completed());
        }
        return plan;
    }
    static List<Path> files(Path dir,String suffix) throws Exception {
        try(var stream=Files.walk(dir)) { return stream.filter(p->p.toString().endsWith(suffix)).sorted().toList(); }
    }
    static BufferedImage read(Path file) throws Exception { return ImageIO.read(file.toFile()); }
    @Test void actualFortyAndFourHundred() throws Exception {
        var one=temp.resolve("one");
        try(var data=sample(10)) {
            var plan=run(data,config(one,defaults(),true),"S");
            assertEquals(40,plan.files);
            assertEquals(40,files(one,"png").size());
            assertEquals(100,plan.maxWidth);assertEquals(74,plan.maxHeight);
            var merge=read(one.resolve("S/A__1/S_A__1_Merge.png"));
            assertEquals(0x0c195c,merge.getRGB(0,0)&0xffffff);
            assertEquals(0x0c0000,read(one.resolve("S/A__1/S_A__1_Red.png")).getRGB(0,0)&0xffffff);
            run(data,config(one,defaults(),false),"S");
            assertEquals(80,files(one,"png").size());
        }
        Path five=temp.resolve("five");
        var cfg=config(five,defaults(),true);
        var plan=new IfPlan();
        var slides=new ArrayList<ImageData<BufferedImage>>();
        try {
            for(int i=0;i<5;i++) {
                var data=sample(20); slides.add(data);
                plan.inspect("S"+i,data,data.getHierarchy(),cfg);
            }
            assertEquals(400,plan.files);
            try(var log=new ExportManifest(five,plan,cfg)) {
                var worker=new IfExport(log,()->false,(n,s)->{});
                for(int i=0;i<5;i++) worker.write(slides.get(i),plan.slides.get(i),cfg,"S"+i,i,null,null);
                assertEquals(400,log.success,log.errors.toString());
            }
            assertEquals(400,files(five,"png").size());
            assertEquals(401,Files.readAllLines(five.resolve("export_manifest.csv")).size());
        } finally { for(var data:slides) data.close(); }
    }
    @Test void areaFiltersSelectionAndMasks() throws Exception {
        try(var data=sample(0)) {
            var h=data.getHierarchy();
            var p=PathObjects.createAnnotationObject(ROIs.createRectangleROI(1,2,250,190,PLANE),PathClass.fromString("Tumor"));
            var c=PathObjects.createAnnotationObject(ROIs.createEllipseROI(30,25,50,50,PLANE));
            c.setName("child");
            p.addChildObject(c); h.addObject(p);
            h.addObject(PathObjects.createAnnotationObject(ROIs.createLineROI(0,0,3,4,PLANE)));
            h.getSelectionModel().setSelectedObject(c);
            var settings=new IfOptions(Scope.SELECTED_ANNOTATIONS,"CHILD",Level.NESTED,true,true,false,
                List.of("Red","Blue"),Layout.SLIDE,Existing.SKIP,Bar.defaults());
            var cfg=RenderedExportConfig.Builder.from(config(temp,settings,false))
                .selectedClassifications(List.of(ClassNames.UNCLASSIFIED)).splitChannelsGrayscale(true).build();
            assertEquals(3,run(data,cfg,"S").files);
            var gray=read(temp.resolve("S/S_child_Red.png"));
            assertEquals(0,gray.getRGB(0,0)&0xffffff);
            assertEquals(0x373737,gray.getRGB(25,25)&0xffffff);
            assertEquals(0x37005c,read(temp.resolve("S/S_child_Merge.png")).getRGB(25,25)&0xffffff);
            run(data,cfg,"S");
            assertTrue(Files.readString(temp.resolve("export_info_2.txt")).contains("3 skipped"));
            assertEquals(2,IfPlan.regions(data.getServer(),h,config(temp,defaults(),false)).size());
            var parent=new IfOptions(Scope.BY_CLASSIFICATION,"",Level.PARENTS,false,true,false,null,
                    Layout.CHANNEL,Existing.RENAME,Bar.defaults());
            var parents=RenderedExportConfig.Builder.from(config(temp,parent,false))
                    .selectedClassifications(List.of("Tumor","Other")).splitChannels(false).build();
            assertEquals(1,run(data,parents,"S").files);
            assertSame(c,h.getSelectionModel().getSelectedObject());
        }
    }

    @Test void calibratedRasterMeasurements() throws Exception {
        var results=new StringBuilder("length_um,downsample,theory_px,measured_px,error_px\n");
        var source=new WrappedBufferedImageServer("black",new BufferedImage(640,480,BufferedImage.TYPE_INT_RGB));
        source.setMetadata(new ImageServerMetadata.Builder(source.getMetadata()).pixelSizeMicrons(.3255,.47).build());
        try(var data=new ImageData<>(source,ImageData.ImageType.FLUORESCENCE)) {
        data.getHierarchy().addObject(PathObjects.createAnnotationObject(ROIs.createRectangleROI(0,0,640,480,PLANE)));
        for(int ds:List.of(1,2,4,8)) for(int um:List.of(20,50,100)) {
            Path outputDir=temp.resolve("bar-"+um+"-"+ds);
            var cfg=RenderedExportConfig.Builder.from(config(outputDir,options(Style.PUBLICATION_WHITE,um),true))
                    .downsample(ds).displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW).build();
            double expected=um/(.3255*ds);
            var plan=run(data,cfg,"Black");
            assertEquals(4,plan.files);
            var bar=PublicationBar.layout(cfg,640/ds,480/ds,.3255*ds);
            assertTrue(bar.enabled(),bar.warning());
            var images=files(outputDir,".png");
            assertEquals(4,images.size());
            var output=read(images.get(0));
            assertEquals(640/ds,output.getWidth());
            assertEquals(480/ds,output.getHeight());
            for(var file:images) assertArrayEquals(output.getRGB(0,0,640/ds,480/ds,null,0,640/ds),
                    read(file).getRGB(0,0,640/ds,480/ds,null,0,640/ds));
            double measured=0;
            for(int x=0;x<output.getWidth();x++) measured+=(output.getRGB(x,bar.y())&255)/255.;
            assertEquals(expected,measured,.05);
            results.append(String.format(Locale.ROOT,"%d,%d,%.5f,%.5f,%.5f%n",um,ds,expected,measured,measured-expected));
        }
        }
        var cfg=config(temp,options(Style.PUBLICATION_WHITE,50),true);
        assertFalse(PublicationBar.layout(cfg,85,220,.3255).enabled());
        assertFalse(PublicationBar.layout(cfg,600,500,Double.NaN).enabled());
        assertEquals(PublicationBar.layout(cfg,600,500,.3255).pixels(),PublicationBar.layout(cfg,900,800,.3255).pixels());
        if(System.getProperty("quiet.exampleDir")!=null)
            Files.writeString(Path.of(System.getProperty("quiet.exampleDir"),"scale_measurements.csv"),results);
    }

    @Test void multibandEightAndSixteen() throws Exception {
        for(var type:List.of(PixelType.UINT8,PixelType.UINT16)) for(int n=1;n<=6;n++) {
            var channels=new ArrayList<ImageChannel>();
            for(int i=0;i<n;i++) channels.add(ImageChannel.getInstance("Band"+i,(i%2==0?Color.GREEN:Color.RED).getRGB()));
            var model=ColorModelFactory.createColorModel(type,channels);
            var raster=Raster.createBandedRaster(type==PixelType.UINT8?DataBuffer.TYPE_BYTE:DataBuffer.TYPE_USHORT,128,96,n,null);
            for(int y=0;y<96;y++) for(int x=0;x<128;x++) for(int b=0;b<n;b++)
                raster.setSample(x,y,b,(x+y+b)*(type==PixelType.UINT8?1:257));
            var img=new BufferedImage(model,raster,false,null);
            var server=new WrappedBufferedImageServer("multi-"+n+"-"+type,img,channels);
            try(var data=new ImageData<>(server,ImageData.ImageType.FLUORESCENCE)) {
                assertFalse(server.isRGB());
                data.getHierarchy().addObject(PathObjects.createAnnotationObject(ROIs.createRectangleROI(10,20,70,55,PLANE)));
                var path=temp.resolve(type.name()+n);
                var cfg=RenderedExportConfig.Builder.from(config(path,defaults(),false))
                    .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW).build();
                var plan=run(data,cfg,"M");
                assertEquals(n+1,plan.files);
                var green=read(path.resolve("M/Annotation_001/M_Annotation_001_Band0.png"));
                assertEquals(0x001e00,green.getRGB(0,0)&0xffffff);
                assertEquals(n+1,files(path,"png").size());
            }
        }
    }

    @Test void rawOmePreserves16BitBandsAndIgnoresDecorations() throws Exception {
        var channels=List.of(ImageChannel.getInstance("DAPI",Color.BLUE.getRGB()),
                ImageChannel.getInstance("FITC",Color.GREEN.getRGB()));
        var model=ColorModelFactory.createColorModel(PixelType.UINT16,channels);
        var raster=Raster.createBandedRaster(DataBuffer.TYPE_USHORT,256,192,2,null);
        for(int y=0;y<192;y++) for(int x=0;x<256;x++) {
            raster.setSample(x,y,0,x*200+y); raster.setSample(x,y,1,61111-x-y);
        }
        var server=new WrappedBufferedImageServer("dual",new BufferedImage(model,raster,false,null),channels);
        server.setMetadata(new ImageServerMetadata.Builder(server.getMetadata()).pixelSizeMicrons(.3255,.3255).build());
        try(var data=new ImageData<>(server,ImageData.ImageType.FLUORESCENCE)) {
            data.getHierarchy().addObject(PathObjects.createAnnotationObject(ROIs.createEllipseROI(8,12,240,160,PLANE)));
            var options=new IfOptions(Scope.ALL_ANNOTATIONS,"",Level.ALL,true,true,false,null,Layout.SLIDE,
                    Existing.RENAME,Bar.defaults(),true);
            var cfg=RenderedExportConfig.Builder.from(config(temp,options,true)).downsample(2).build();
            var plan=run(data,cfg,"F");
            assertEquals(4,plan.files);
            var file=files(temp,".ome.tif").get(0);
            try(var raw=new qupath.lib.images.servers.bioformats.BioFormatsServerBuilder().buildServer(file.toUri())) {
                assertEquals(2,raw.nChannels());assertEquals(PixelType.UINT16,raw.getPixelType());
                assertEquals("DAPI",raw.getChannel(0).getName());assertEquals("FITC",raw.getChannel(1).getName());
                assertEquals(240,raw.getWidth());assertEquals(160,raw.getHeight());
                var req=qupath.lib.regions.RegionRequest.createInstance(raw.getPath(),1,0,0,240,160);
                var restored=raw.readRegion(req).getRaster();
                for(int y=0;y<160;y++) for(int x=0;x<240;x++) for(int b=0;b<2;b++)
                    assertEquals(raster.getSample(x+8,y+12,b),restored.getSample(x,y,b));
            }
        }
    }
    @Test void errorAndCancellationDoNotTruncateSilently() throws Exception {
        try(var data=sample(4)) {
            var cfg=config(temp,defaults(),false);
            var plan=new IfPlan();
            var slide=plan.inspect("S",data,data.getHierarchy(),cfg);
            Files.createDirectories(temp.resolve("S"));
            Files.writeString(temp.resolve("S/A__1"),"intentional conflict");
            try(var log=new ExportManifest(temp,plan,cfg)) {
                new IfExport(log,()->log.completed()>=8,(n,s)->{}).write(data,slide,cfg,"S",0,null,null);
                assertEquals(4,log.failed);
                assertEquals(4,log.success);
                log.cancelled=true;
            }
            assertEquals(4,files(temp,"png").size());
            assertTrue(Files.readString(temp.resolve("export_info.txt")).contains("Cancelled"));
            assertEquals("_CON",IfPlan.safe("CON"));
        }
    }

    @Test void omeAndJpeg() throws Exception {
        try(var data=sample(0)) {
            data.getHierarchy().addObject(PathObjects.createAnnotationObject(
                    ROIs.createRectangleROI(4,12,600,400,PLANE)));
            for (var fmt:List.of(OutputFormat.OME_TIFF,OutputFormat.OME_TIFF_PYRAMID,OutputFormat.JPEG)) {
                var dir=temp.resolve(fmt.name());
                var o=new IfOptions(Scope.ALL_ANNOTATIONS,"",Level.ALL,false,true,false,List.of("Green"),
                        Layout.SLIDE,Existing.OVERWRITE,Bar.defaults(),true);
                var cfg=RenderedExportConfig.Builder.from(config(dir,o,true)).format(fmt).splitChannels(false).build();
                var plan=run(data,cfg,"S");
                assertEquals(2,plan.files);
                var raw=dir.resolve("S/S_Annotation_001_Raw.ome.tif");
                var builder=new qupath.lib.images.servers.bioformats.BioFormatsServerBuilder();
                try(var server=builder.buildServer(raw.toUri())) {
                    assertNotNull(server);assertEquals(600,server.getWidth());assertEquals(400,server.getHeight());
                    var q=qupath.lib.regions.RegionRequest.createInstance(server.getPath(),1,0,0,600,400);
                    var image=server.readRegion(q);
                    for(int y=0;y<400;y++) for(int x=0;x<600;x++)
                        assertEquals(((x+4)%255)<<16|((y+12)%255)<<8|92,image.getRGB(x,y)&0xffffff);
                }
                var rendered=dir.resolve("S/S_Annotation_001_Merge."+fmt.getExtension());
                if(fmt==OutputFormat.JPEG) {assertEquals(600,read(rendered).getWidth());continue;}
                try(var server=builder.buildServer(rendered.toUri())) {
                    assertNotNull(server);
                    assertEquals(.3255,server.getPixelCalibration().getPixelWidthMicrons(),.0001);
                    if(fmt==OutputFormat.OME_TIFF_PYRAMID) assertTrue(server.nResolutions()>1);
                }
                var lines=Files.readAllLines(dir.resolve("export_manifest.csv"));
                assertEquals(lines.get(1).split("\",\"",-1).length,lines.get(2).split("\",\"",-1).length);
            }
        }
    }

    @Test void savedDisplayAndScriptRoundTrip() throws Exception {
        try(var data=sample(2)) {
            var display=qupath.lib.display.ImageDisplay.create(data);
            var red=display.availableChannels().get(0);
            display.setMinMaxDisplay(red,0,100);
            display.setChannelSelected(display.availableChannels().get(1),false);
            var snapshot=qupath.lib.display.settings.DisplaySettingUtils.displayToSettings(display,"Custom");
            var options=new IfOptions(Scope.ALL_ANNOTATIONS,"",Level.ALL,false,true,true,null,
                Layout.SLIDE,Existing.RENAME,Bar.defaults());
            var cfg=RenderedExportConfig.Builder.from(config(temp,options,false))
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER)
                .capturedDisplaySettings(snapshot).build();
            var plan=run(data,cfg,"S");
            assertEquals(6,plan.files);
            assertEquals(100,plan.slides.get(0).channels().get(0).max());
            assertFalse(Files.exists(temp.resolve("S/S_A__1_Green.png")));
            var merge=read(temp.resolve("S/S_A__1_Merge.png"));
            assertEquals(31,(merge.getRGB(0,0)>>16)&255,1);
            assertEquals(0,merge.getRGB(0,0)&0xff00);
            var script=IfScript.generate(cfg,"中文","",true);
            assertTrue(script.contains("IfScript.run"));
            String recipe=script.lines().filter(s->s.startsWith("def recipe =")).findFirst().orElseThrow();
            var json=(String)new groovy.lang.GroovyShell().evaluate(recipe+"\nreturn recipe");
            var restored=IfScript.decode(json);
            assertEquals(options,restored.ifOptions());
            assertEquals(cfg.getOutputDirectory().getAbsolutePath(),restored.getOutputDirectory().getAbsolutePath());
            assertEquals(100,restored.getCapturedDisplaySettings().getChannels().get(0).getMaxDisplay());
        }
    }

}
