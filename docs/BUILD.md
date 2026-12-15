# Building and checking QuIET-IF

[English overview](../README.md) · [中文使用说明](../README.zh-CN.md)

## Windows build

Use a JDK 25 installation with `JAVA_HOME` set and the Windows distribution of [QuPath 0.7.0](https://github.com/qupath/qupath/releases/tag/v0.7.0). Point `QUPATH_APP_DIR` at the **app** directory containing `qupath-core-0.7.0.jar` and the other host libraries. This project uses the host classpath for compilation and testing. The installable JAR contains extension classes, resources and notices. QuPath supplies the runtime dependencies.

Run these commands from the repository root in PowerShell. Adjust the example installation path first.

```powershell
$env:QUPATH_APP_DIR = 'C:\QuPath-0.7.0\app'
.\gradlew.bat clean test shadowJar --console=plain --max-workers=3
if ($LASTEXITCODE -ne 0) { throw 'Build failed' }
$jar = Get-Item .\build\libs\qupath-extension-image-export-toolkit-1.5.1-IF-custom.1-all.jar
& "$env:JAVA_HOME\bin\java.exe" '-Djava.awt.headless=true' -cp "$env:QUPATH_APP_DIR\*;$($jar.FullName)" tools/VerifyJar.java $jar.FullName 1.5.1-IF-custom.1
if ($LASTEXITCODE -ne 0) { throw 'Extension check failed' }
Get-FileHash -Algorithm SHA256 $jar.FullName
```

The [Gradle Wrapper](https://docs.gradle.org/9.2.1/userguide/gradle_wrapper.html) selects Gradle 9.2.1. Compilation targets Java 21 bytecode. On first use Gradle retrieves its distribution and two test JARs from public repositories. The wrapper distribution checksum is pinned in [gradle-wrapper.properties](../gradle/wrapper/gradle-wrapper.properties). `-PqupathApp=...` overrides the environment variable.

For a disconnected build, prepare a Gradle 9.2.1 distribution cache and supply `--offline "-PtestRepo=PATH"`. The local Maven-layout folder needs these two artifacts. Their digests below identify the files used for local validation.

| Path relative to PATH | SHA-256 |
|---|---|
| `org/junit/platform/junit-platform-console-standalone/1.9.1/junit-platform-console-standalone-1.9.1.jar` | `ede4892b729ce1da656254c12c648ad530eeb073dcface00d7c2f34992a01681` |
| `org/assertj/assertj-core/3.24.2/assertj-core-3.24.2.jar` | `df3d0b348f1fe806bdddcb10fa4ae63c6679e9888d4bc7055f09848517976aa3` |

## Validation of 1.5.1-IF-custom.1

Local run on Windows with QuPath 0.7.0 libraries, JDK 25.0.2 and Gradle 9.2.1. All **345 tests across 38 suites** passed, with zero failures, errors or skips. Tests run headlessly and store preferences in memory. The headless JAR check exercises Java ServiceLoader, resource metadata, package version, class origin and bundled notices. It does not start the graphical wizard. Hosted CI and real slides are outside the scope of this result.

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

1. Run the clean build and verify the packaged JAR. Check the [Windows workflow](../.github/workflows/build.yml) on the intended commit.
2. Close QuPath, install one JAR and open a disposable test project. Check menu discovery, the scale bar preview and a complete export. Inspect the four aligned images, manifest and the result after restarting QuPath.
3. Review large regions, mixed channel sets and calibration warnings with representative data. Test overlays and selected Z/T planes separately. Disk exhaustion, sustained memory use and other QuPath versions require dedicated testing.
4. Update the version in the build, IF script and manifest, citation, workflow, changelog and instructions together. Generate a new checksum for the exact JAR being released.
