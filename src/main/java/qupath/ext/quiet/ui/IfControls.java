// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.ui;

import java.util.*;
import java.util.prefs.Preferences;
import java.util.function.Consumer;
import com.google.gson.Gson;
import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;
import org.controlsfx.control.CheckComboBox;
import qupath.ext.quiet.export.IfOptions;
import static qupath.ext.quiet.export.IfOptions.*;

/** Extra controls used only in the Rendered Image wizard, never in a montage recipe. */
final class IfControls {
    private static final Preferences prefs=Preferences.userNodeForPackage(IfControls.class).node("IF-custom-1");
    private static final Gson json=new Gson();
    final CheckBox enable=new CheckBox("Annotation & Channel Export  ·  IF");
    final ComboBox<Scope> scope=choices(Scope.values());
    final ComboBox<Level> level=choices(Level.values());
    final TextField name=new TextField();
    final CheckBox mask=new CheckBox("Mask outside ROI in black");
    final CheckBox all=new CheckBox("Select all channels (each slide)");
    final CheckComboBox<String> channels=new CheckComboBox<>();
    final CheckBox visible=new CheckBox("Export visible channels only");
    final CheckBox merge=new CheckBox("Export merged image");
    final CheckBox raw=new CheckBox("Also save raw OME-TIFF (1×, all bands, no graphics)");
    final ComboBox<Layout> layout=choices(Layout.values());
    final ComboBox<Existing> existing=choices(Existing.values());
    final ComboBox<Style> style=new ComboBox<>(FXCollections.observableArrayList(Style.values()));
    final TextField length=new TextField();
    final ComboBox<String> font=new ComboBox<>(FXCollections.observableArrayList(javafx.scene.text.Font.getFamilies()));
    final ColorPicker textColor=new ColorPicker(Color.WHITE);
    final TextField thickness=new TextField(),gap=new TextField(),mx=new TextField(),my=new TextField();
    final CheckBox contrast=new CheckBox("Auto contrast from Merge");
    final CheckBox outline=new CheckBox("Text outline");
    final Button preview=new Button("Live preview on current image");
    final Button save=new Button("Save defaults");
    final GridPane channelGrid=grid(),barGrid=grid();
    final Label hint=new Label("Rendered RGB uses display ranges. Do not use it for raw intensity measurements. RGB components cannot recover original fluorophore signals.");
    final boolean first=prefs.get("options",null)==null;
    private final List<String> rememberedClasses;
    private static GridPane grid() {
        var grid=new GridPane();
        grid.setHgap(10); grid.setVgap(7);
        return grid;
    }
    private static <T extends Enum<T>> ComboBox<T> choices(T[] list) {
        var box=new ComboBox<>(FXCollections.observableArrayList(list));
        box.setConverter(new StringConverter<T>() {
            public String toString(T item) {
                if(item==null) return "";
                if(item==Scope.BY_CLASSIFICATION) return "Annotations by Classification";
                return Arrays.stream(item.name().split("_")).map(s->s.charAt(0)+s.substring(1).toLowerCase(Locale.ROOT))
                        .collect(java.util.stream.Collectors.joining(" "));
            }
            public T fromString(String s) { return box.getValue(); }
        });
        return box;
    }
    private static void row(GridPane grid,String title,Control field) {
        int n=grid.getRowCount();
        grid.add(new Label(title),0,n); grid.add(field,1,n);
        field.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(field,Priority.ALWAYS);
        if(field instanceof TextField t) { t.setPrefColumnCount(10); t.setPromptText("Auto"); }
    }
    private static void wide(GridPane grid,Control field) { grid.add(field,0,grid.getRowCount(),2,1); }
    IfControls(boolean fluorescence, List<String> labels) {
        IfOptions p=IfOptions.defaults();
        try { p=json.fromJson(prefs.get("options",json.toJson(p)),IfOptions.class); }
        catch(RuntimeException ignored) { /* restore defaults if the schema changed */ }
        rememberedClasses=Arrays.asList(json.fromJson(prefs.get("classes","[]"),String[].class));
        enable.setSelected(prefs.getBoolean("enabled",fluorescence));
        scope.setValue(p.scope());
        scope.setMaxWidth(Double.MAX_VALUE);
        level.setValue(p.level());
        name.setText(p.nameContains());
        mask.setSelected(p.mask());
        merge.setSelected(p.merge());
        raw.setSelected(p.rawOme());
        visible.setSelected(p.visibleOnly());
        all.setSelected(p.channels()==null);
        var options=new LinkedHashSet<>(labels);
        if(p.channels()!=null) options.addAll(p.channels());
        channels.getItems().addAll(options);
        if(p.channels()!=null) p.channels().forEach(channels.getCheckModel()::check);
        else channels.getCheckModel().checkAll();
        channels.disableProperty().bind(all.selectedProperty());
        all.setOnAction(e->{if(all.isSelected()) channels.getCheckModel().checkAll();});
        layout.setValue(p.layout()); existing.setValue(p.existing());
        row(channelGrid,"Name contains",name); name.setPromptText("Any annotation name");
        row(channelGrid,"Hierarchy",level);
        wide(channelGrid,mask); wide(channelGrid,merge); wide(channelGrid,all);
        row(channelGrid,"Channels",channels); wide(channelGrid,visible);
        row(channelGrid,"Folders",layout); row(channelGrid,"Existing files",existing);
        hint.setWrapText(true); hint.setMaxWidth(425); wide(channelGrid,hint);
        wide(channelGrid,raw);
        wide(channelGrid,save);
        var b=p.bar();
        style.setValue(b.style());
        if(b.microns()>0) length.setText(String.valueOf(b.microns()));
        if(b.thickness()>0) thickness.setText(String.valueOf(b.thickness()));
        if(b.gap()>=0) gap.setText(String.valueOf(b.gap()));
        if(b.marginX()>=0) mx.setText(String.valueOf(b.marginX()));
        if(b.marginY()>=0) my.setText(String.valueOf(b.marginY()));
        font.setValue(b.font()); font.setPrefWidth(168);
        textColor.setValue(Color.web(b.textColor()));
        outline.setSelected(b.outline()); contrast.setSelected(b.contrast());
        row(barGrid,"Scale bar style",style);
        row(barGrid,"Length (µm)",length);
        length.setPromptText("Auto / 50 / 1 mm");
        row(barGrid,"Thickness (px)",thickness);
        row(barGrid,"Font",font);
        row(barGrid,"Text color",textColor);
        row(barGrid,"Text gap (px)",gap);
        row(barGrid,"Horizontal margin (px)",mx);
        row(barGrid,"Vertical margin (px)",my);
        wide(barGrid,outline); wide(barGrid,contrast); wide(barGrid,preview);
        scope.valueProperty().addListener((o,a,z)->refresh());
        style.valueProperty().addListener((o,a,z)->refresh());
        refresh();
    }
    private void refresh() {
        for(var n:List.of(name,level,mask)) n.setDisable(scope.getValue()==Scope.WHOLE_IMAGE);
        boolean custom=style.getValue()==Style.CUSTOM;
        for(var n:List.of(outline,textColor,contrast)) n.setDisable(!custom);
        for(var n:List.of(thickness,font,gap,mx,my)) n.setDisable(style.getValue()==Style.ORIGINAL);
    }
    void restoreClasses(CheckComboBox<String> combo) {
        if(!rememberedClasses.isEmpty()) {
            combo.getCheckModel().clearChecks();
            rememberedClasses.forEach(s->{if(combo.getItems().contains(s)) combo.getCheckModel().check(s);});
        }
    }
    private static int pixels(TextField field,int fallback) {
        String text=field.getText().strip();
        if(text.isEmpty() || text.equalsIgnoreCase("Auto")) return fallback;
        int value=Integer.parseInt(text);
        if(value<0 || value>100000) throw new IllegalArgumentException("Pixel settings must be 0–100000 or Auto");
        return value;
    }
    IfOptions options() {
        String s=length.getText().strip().toLowerCase(Locale.ROOT).replace(" ","");
        double um=s.isBlank() || s.equals("auto") ? 0 :
                Double.parseDouble(s.replaceFirst("(mm|[µμu]m)$",""))*(s.endsWith("mm")?1000:1);
        if(um==0 && !s.isBlank() && !s.equals("auto")) throw new IllegalArgumentException("Length must be positive or Auto");
        var bar=new Bar(style.getValue(),um,pixels(thickness,0),font.getValue(),
                "#"+textColor.getValue().toString().substring(2,8),pixels(gap,-1),
                pixels(mx,-1),pixels(my,-1),outline.isSelected(),contrast.isSelected());
        return new IfOptions(scope.getValue(),name.getText(),level.getValue(),mask.isSelected(),
                merge.isSelected(),visible.isSelected(),all.isSelected()?null:
                List.copyOf(channels.getCheckModel().getCheckedItems()),layout.getValue(),existing.getValue(),bar,raw.isSelected());
    }
    void persist(List<String> classes) {
        prefs.putBoolean("enabled",enable.isSelected());
        if(!enable.isSelected()) return;
        prefs.put("options",json.toJson(options()));
        prefs.put("classes",json.toJson(classes));
    }
}
