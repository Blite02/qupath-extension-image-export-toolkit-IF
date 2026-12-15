# Changelog

## 1.5.1-IF-custom.1

First independent IF release candidate. Based on [UW-LOCI QuIET v1.5.1](https://github.com/uw-loci/qupath-extension-image-export-toolkit/commit/d11167d859952e51150784dd28c078be4795a932).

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
