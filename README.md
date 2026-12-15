# QuIET-IF

**QuPath Image Export Toolkit – Immunofluorescence Edition**

[简体中文](README.zh-CN.md) · [Installation](#installation) · [Build and tests](docs/BUILD.md) · [Changes](CHANGELOG.md)

Export the individual fluorescence channels and a merged image for every selected area in a QuPath project. **20 annotations × (3 channels + 1 merge) = 80 images** in one export. Each set shares its crop and calibrated scale bar.

**QuIET-IF** builds on [QuPath Image Export Toolkit (QuIET) v1.5.1](https://github.com/uw-loci/qupath-extension-image-export-toolkit/tree/v1.5.1), originally developed by **[Michael Nelson](https://github.com/uw-loci/qupath-extension-image-export-toolkit/blob/v1.5.1/src/main/java/qupath/ext/quiet/QuietExtension.java#L29)** and published by **UW-LOCI**. Thank you to Michael Nelson and the upstream contributors for sharing QuIET under the Apache 2.0 license.

**[Blite02](https://github.com/Blite02)** is the primary maintainer of QuIET-IF for **QuPath 0.7.0 on Windows**. It extends the original export wizard to batch export aligned channel panels and merged images, preview calibrated scale bars and estimate output sizes from the selected regions.

| Red | Green | Blue | Merge |
|:---:|:---:|:---:|:---:|
| ![Red component](docs/images/Red.png) | ![Green component](docs/images/Green.png) | ![Blue component](docs/images/Blue.png) | ![Merged RGB](docs/images/Merge.png) |

**Immunofluorescence example.** QuIET-IF exported the red, green and blue components and the merge from the same annotation on an RGB fluorescence image. Each panel is 616 × 407 pixels at downsample 1, with a 20 µm scale bar. The TIFF exports were converted to PNG without changing pixel values. Click a panel to view it at full size.

## Installation

The extension is listed as **QuIET-IF**. Its commands remain under **Extensions → QuIET**.

1. Download `qupath-extension-image-export-toolkit-1.5.1-IF-custom.1-all.jar` and `SHA256SUMS.txt` from [Releases](https://github.com/Blite02/qupath-extension-image-export-toolkit-IF/releases). A pre-release may appear below another release. Compare the SHA-256 digest before installing.
2. Save your work and close **all** QuPath windows. Move any existing QuIET JAR to a backup folder outside the extensions directory. Both editions register the same extension.
3. Copy only the custom JAR to your QuPath 0.7 extensions directory. Restart QuPath, open a project with at least one image and open the target image.
4. Select **Extensions → QuIET → Image Export… → Rendered Image**. Look for **Annotation & Channel Export · IF**. Switch to Advanced mode if needed.

To roll back, close QuPath, move the custom JAR out and put the original JAR back. Installation requires no separate Gradle or JDK.

## First export

| Setting | Start with | What to check |
|---|---|---|
| Annotation & Channel Export · IF | Enabled | Disabling this option selects the legacy export path. |
| Export Region | All Annotations | Only area objects count. Use Selected Annotations on the current open slide or filter by class, name and hierarchy. |
| Render Mode | None | Keep outlines off unless needed. Crop selection is independent of overlay visibility. |
| Display Settings | Per-Image Saved Settings | For a common range across slides, use a compatible viewer setting or preset and verify the actual ranges. |
| Channels | Export individual channels + Export merged image + Select all channels (each slide) | Turn off visible-only filtering to include hidden channels. Grayscale affects individual panels only. |
| Resolution / Output Format | Downsample 1 / TIFF | Increase downsample or use Tiled Export for oversized areas. |
| Scale Bar | Publication White, Lower Right | Choose Auto or enter a fixed length such as `50` in µm. Use **Live preview on current image**. |
| Existing files | Rename | Skip and Overwrite are also available. |

Use **Save defaults** to keep these settings. Choose an empty output folder, check the image list, estimated count, channel matches and largest crop, then click **Export**. The default layout groups files by slide and annotation. Review `export_info.txt` and `export_manifest.csv` for individual results, display ranges, scale bars and warnings.

## Interpreting an export

- **Rendered RGB** uses display mapping. Measure fluorescence on the original data. Splitting an RGB composite gives its red, green and blue components. Original fluorophore intensities cannot be recovered from the composite.
- **Also save raw OME-TIFF** exports the original bands at 1× for the region's bounding rectangle on its plane. It excludes decorations and the optional black mask. An RGB source remains RGB.
- **Scale bars** use horizontal pixel calibration and the effective downsample. A missing calibration or a length that cannot be drawn produces a warning and an omitted bar. A fixed length is never shortened to fit.
- **Batch checks** use the selected regions. Review mismatches when slides have different channel names or saved display settings. Memory and storage figures are estimates. On cancellation, completed files remain on disk.
- Save project changes before using overlays or GeoJSON export. Some overlays use the first plane. Inspect the plane and appearance before using a multi-Z/T result. Scripts generated for IF mode require the custom extension.

For repeatable tests and current limits, see [build and validation](docs/BUILD.md). Please use [synthetic data for issue reports](CONTRIBUTING.md).

## Contributors and contributions

| Contributor or tool | Role | Contribution |
| --- | --- | --- |
| [Michael Nelson](https://github.com/uw-loci/qupath-extension-image-export-toolkit/blob/v1.5.1/src/main/java/qupath/ext/quiet/QuietExtension.java#L29) | Original QuIET author | Developed the original QuIET extension and its export framework. |
| [Blite02](https://github.com/Blite02) | Primary maintainer | Maintains QuIET-IF and leads the design and development of its fluorescence export features. |
| [ttzccccc](https://github.com/ttzccccc) | Testing and feedback | Tested the plugin, verified export features and shared feedback on the workflow. |
| ChatGPT & Codex (OpenAI) | AI development tools | Assisted with code changes, debugging, automated tests and documentation. |

## Attribution and citation

This variant retains the QuIET wizard and other export modes. See [NOTICE](NOTICE) and the [Apache 2.0 license](LICENSE). It is independent of UW-LOCI and the QuPath team. The upstream project documents AI-assisted development.

When publishing, report the exact custom version, [upstream QuIET](https://github.com/uw-loci/qupath-extension-image-export-toolkit/tree/v1.5.1) and [QuPath, Bankhead et al., Scientific Reports 7, 16878 (2017)](https://doi.org/10.1038/s41598-017-17204-5). Record any display adjustments used for your figures.
