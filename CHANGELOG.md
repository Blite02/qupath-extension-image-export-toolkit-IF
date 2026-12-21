# Changelog

## 1.5.1-IF-custom.2

One extension JAR targets Windows and macOS, retaining the QuIET 1.5.1 upstream base and all IF modes from custom.1.

- Allow Gradle to find QuPath 0.7.0 or 0.7.1 in a macOS application bundle or a host library folder. Verify the package contains only portable extension code and resources.
- Limit wizard size to the available screen area. Allow horizontal scrolling on smaller displays.
- Normalize equivalent Unicode names for collision handling, channel labels and name filters. Keep Finder exports visible and avoid cutting through non-BMP characters or exceeding the filename byte budget.
- Fall back to a font that contains the µ sign if the selected font is missing. Keep the physical length unchanged.
- Record host and plugin versions and platform in IF export details. Preserve saved preferences and the existing QuIET menu.
- Add [Mac setup](docs/MAC.md), portability tests and a native Apple silicon/Intel workflow with a synthetic GUI test. See [validation status](docs/BUILD.md).

## 1.5.1-IF-custom.1

First IF release. Based on [UW-LOCI QuIET v1.5.1](https://github.com/uw-loci/qupath-extension-image-export-toolkit/commit/d11167d859952e51150784dd28c078be4795a932).

### Export behavior

- Process each matching area once and render individual channels and the merge on the same crop. Distinguish RGB component splits from original channel data.
- Estimate the largest selected crop and expected file count before rendering. Report missing channels and per-image problems. Preserve completed outputs on cancellation.
- Support current selection, class and name filters, hierarchy, masks, per-channel selection and an optional undecorated 1× raw OME-TIFF.
- Add Publication White, Publication Black, Custom and Original scale bar styles with a live preview. Reuse horizontal calibration and a shared layout across panels.
- Add output layouts, collision handling and per-file provenance in `export_manifest.csv`. Keep the existing QuIET extension entry point and legacy export path.

### Distribution

- Identify this independent variant in extension metadata. Configure the Windows build for the QuPath 0.7.0 host libraries and package the license and notice.
- Include synthetic examples, automated regression tests and a headless JAR discovery check.
- See [validation and limitations](docs/BUILD.md) and [installation and rollback](README.md#installation).
