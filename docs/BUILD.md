# Building and checking QuIET-IF

[English overview](../README.md) · [中文使用说明](../README.zh-CN.md)

## Windows build

Use a JDK 25 installation with `JAVA_HOME` set and the Windows distribution of [QuPath 0.7.0](https://github.com/qupath/qupath/releases/tag/v0.7.0) or [0.7.1](https://github.com/qupath/qupath/releases/tag/v0.7.1). Point `QUPATH_APP_DIR` at the **app** directory containing the matching `qupath-core-0.7.x.jar` and the other host libraries. This project uses the host classpath for compilation and testing. The installable JAR contains extension classes, resources and notices. QuPath supplies the runtime dependencies.

Run these commands from the repository root in PowerShell. Adjust the example installation path first.

```powershell
$env:QUPATH_APP_DIR = 'C:\QuPath-0.7.0\app'
.\gradlew.bat clean test shadowJar --console=plain --max-workers=3
if ($LASTEXITCODE -ne 0) { throw 'Build failed' }
$jar = Get-Item .\build\libs\qupath-extension-image-export-toolkit-1.5.1-IF-custom.2-all.jar
& "$env:JAVA_HOME\bin\java.exe" '-Djava.awt.headless=true' -cp "$env:QUPATH_APP_DIR\*;$($jar.FullName)" tools/VerifyJar.java $jar.FullName 1.5.1-IF-custom.2
if ($LASTEXITCODE -ne 0) { throw 'Extension check failed' }
Get-FileHash -Algorithm SHA256 $jar.FullName
```

The [Gradle Wrapper](https://docs.gradle.org/9.2.1/userguide/gradle_wrapper.html) selects Gradle 9.2.1. Compilation targets Java 21 bytecode. On first use Gradle retrieves its distribution and two test JARs from public repositories. The wrapper distribution checksum is pinned in [gradle-wrapper.properties](../gradle/wrapper/gradle-wrapper.properties). `-PqupathApp=...` overrides the environment variable.

For a disconnected build, prepare a Gradle 9.2.1 distribution cache and supply `--offline "-PtestRepo=PATH"`. The local Maven-layout folder needs these two artifacts. Their digests below identify the files used for local validation.

| Path relative to PATH | SHA-256 |
|---|---|
| `org/junit/platform/junit-platform-console-standalone/1.9.1/junit-platform-console-standalone-1.9.1.jar` | `ede4892b729ce1da656254c12c648ad530eeb073dcface00d7c2f34992a01681` |
| `org/assertj/assertj-core/3.24.2/assertj-core-3.24.2.jar` | `df3d0b348f1fe806bdddcb10fa4ae63c6679e9888d4bc7055f09848517976aa3` |

## Native macOS check for maintainers

End users only need the JAR. See [Mac installation](MAC.md). For development, use a JDK 25 with the same architecture as the host. Set the application path to the actual app name shown in Finder. Run from a disposable checkout. The script cleans the Gradle build folder and uses disposable test projects, temporary preferences and a synthetic image.

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 25)"
export QUPATH_APP_DIR="/Applications/QuPath-0.7.0-arm64.app"
bash tools/check-macos.sh
```

For an Intel installation, select its x64 bundle and matching JDK. The script accepts either a bundle or its Contents/app library folder. Set `QUIET_EXTERNAL_JAR` to the full path of a trusted custom.2 release JAR outside the build folder to check its metadata and run the GUI checks with that file. The unit tests always use the current source. Set `QUIET_GUI_CHECK=0` only for a headless build and report the GUI checks as pending. The [Mac workflow](../.github/workflows/macos.yml) runs both checks with the two CPU families and both QuPath versions. It expands checksum-pinned packages in the runner directory without installing QuPath.

## Validation of 1.5.1-IF-custom.2

The following local checks ran on **Windows 11 amd64**, JDK 25.0.2 and Gradle 9.2.1. The JAR targets Java 21. Each run used the same 350 tests, including five [portability tests](../src/test/java/qupath/ext/quiet/export/PortableExportTest.java).

| Configuration | Result |
|---|---|
| QuPath 0.7.0 Windows | Clean build, 350/350 passed, package discovery, two GUI launches |
| QuPath 0.7.1 Windows | Clean build, 350/350 passed, package discovery, two GUI launches |
| Apple silicon JavaFX 25.0.2 on Windows | Cross-compile, package discovery and 350/350 headless tests passed |
| Intel Mac JavaFX 25.0.2 on Windows | Cross-compile, package discovery and 350/350 headless tests passed |

The four local builds produced byte-identical JARs. The JavaFX cross-checks used a reconstructed Contents/app tree. The service check rejects bundled native libraries and unexpected bytecode versions.

GitHub Actions ran separate checks on commit `df4b090`. The [Windows build](https://github.com/Blite02/qupath-extension-image-export-toolkit-IF/actions/runs/50740302994) passed on QuPath 0.7.0. The [macOS workflow](https://github.com/Blite02/qupath-extension-image-export-toolkit-IF/actions/runs/50740303009) used full, checksum-verified QuPath packages and passed all four combinations of Apple silicon and Intel with QuPath 0.7.0 and 0.7.1. Each combination launched QuPath twice. The Intel runners used JavaFX software rendering, so the results do not cover hardware acceleration on Intel. Every Mac build matched the release JAR's SHA-256 digest. These tests used synthetic images and temporary projects.

The [GUI check](../tools/GuiSmoke.java) created two saved annotations and one unsaved annotation on a synthetic image. Each launch exported 12 TIFFs and replayed the generated script to get 12 more. The check covered menu discovery, live preview, display preservation and persistence across restarts. No private slides were used.

| Check | Evidence |
|---|---|
| 10 areas × 4 panels, 5 slides × 20 areas × 4 panels | 40 and 400 PNG files in separate test runs. The second run also checks the manifest row count. |
| Original bands, RGB components, grayscale and subsets | Synthetic 8-bit and 16-bit tests cover one to six bands. A separate RGB pattern checks channel values and spatial agreement. |
| Selection, hierarchy and output protection | Area filters, black masking, duplicate names, skipping, simulated failure and cancellation. |
| Optional raw export | A 16-bit OME-TIFF round trip checks original pixel values without rendered decorations. |
| Publication White | The tests compare all four panels on a black field and sum fractional white coverage along the bar. The maximum absolute error across 12 combinations was 0.00293 px. |

- [IF acceptance tests](../src/test/java/qupath/ext/quiet/export/IfAcceptanceTest.java)
- [Synthetic pattern for the automated export test](../src/test/java/qupath/ext/quiet/export/SyntheticDemoTest.java)
- [Measured bar lengths](scale_measurements.csv) for 20, 50 and 100 µm at downsample 1, 2, 4 and 8 with 0.3255 µm/px horizontal calibration.

After a clean build, open `build/reports/tests/test/index.html`, `build/examples/demo/` and `build/examples/scale_measurements.csv`. The test generates synthetic images in the build directory. The README panels in `docs/images/` are separate exports from an actual RGB fluorescence image. Installed fonts can affect label rasterization. An exact PNG hash match across operating systems is not assumed.

## Before distributing another build

1. Run the clean build and verify the packaged JAR. Check the [Windows workflow](../.github/workflows/build.yml) and [Mac workflow](../.github/workflows/macos.yml) on the intended commit.
2. Close QuPath, install one JAR and open a disposable test project. Check menu discovery, the scale bar preview and a complete export. Inspect the four aligned images, manifest and the result after restarting QuPath.
3. Review large regions, mixed channel sets and calibration warnings with representative data. Test overlays and selected Z/T planes separately. Disk exhaustion, sustained memory use and other QuPath versions require dedicated testing.
4. Update the version in the build, IF script and manifest, citation, workflow, changelog and instructions together. Generate a new checksum for the exact JAR being released.
