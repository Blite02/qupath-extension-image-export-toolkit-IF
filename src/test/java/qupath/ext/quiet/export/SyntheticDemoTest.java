// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServerMetadata;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObjects;
import qupath.lib.roi.ROIs;

import static java.lang.Math.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static qupath.ext.quiet.export.IfAcceptanceTest.*;

/** A procedural test pattern. No images, projects or saved settings are read from disk. */
class SyntheticDemoTest {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 360;
    private static final int PAD = 16;

    @Test
    void splitAndMergeSyntheticField(@TempDir Path temp) throws Exception {
        var field = pattern();
        var server = new WrappedBufferedImageServer("Synthetic RGB", field);
        server.setMetadata(new ImageServerMetadata.Builder(server.getMetadata())
                .pixelSizeMicrons(0.25, 0.25).build());
        try (var data = new ImageData<>(server, ImageData.ImageType.FLUORESCENCE)) {
            var roi = PathObjects.createAnnotationObject(
                    ROIs.createRectangleROI(PAD, PAD, WIDTH, HEIGHT, PLANE));
            roi.setName("ROI");
            data.getHierarchy().addObject(roi);
            var style = options(IfOptions.Style.PUBLICATION_WHITE, 20);
            var cfg = config(temp, style, true);
            assertEquals(4, run(data, cfg, "Demo").files);
        }
        int[] masks = {0xff0000, 0x00ff00, 0x0000ff, 0xffffff};
        for (int i = 0; i < RGB.length; i++) {
            Path file = temp.resolve("Demo/ROI/Demo_ROI_" + RGB[i] + ".png");
            BufferedImage img = read(file);
            assertEquals(WIDTH, img.getWidth());
            assertEquals(HEIGHT, img.getHeight());
            for (int y = 0; y < HEIGHT - 60; y++) {
                for (int x = 0; x < WIDTH; x++) {
                    assertEquals(field.getRGB(x + PAD, y + PAD) & masks[i], img.getRGB(x, y) & 0xffffff);
                }
            }
            // Auto margin is 13 px. A 20 µm horizontal bar at 0.25 µm/px spans 80 pixels.
            int barWidth = 0;
            for (int x = WIDTH - 14; x >= 0 && img.getRGB(x, HEIGHT - 14) == 0xffffffff; x--)
                barWidth++;
            assertEquals(80, barWidth);
            String dir = System.getProperty("quiet.exampleDir");
            if (dir != null) {
                var target = Files.createDirectories(Path.of(dir, "demo"));
                Files.copy(file, target.resolve(RGB[i] + ".png"), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    // A staggered lattice of red contours, green spots and blue ellipses.
    private static BufferedImage pattern() {
        int width = WIDTH + 2 * PAD, height = HEIGHT + 2 * PAD;
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var random = new Random(151);
        double[][] bands = new double[3][width * height];
        for (int row = 0; row < 9; row++) {
            for (int col = -1; col < 9; col++) {
                int cx = col * 70 + 35 * (row % 2) + random.nextInt(21) - 10;
                int cy = row * 55 + random.nextInt(17) - 8;
                double angle = random.nextDouble() * PI, a = cos(angle), b = sin(angle);
                double size = .81 + random.nextDouble() * .35;
                double strength = .5 + random.nextDouble() * .65;
                for (int y = max(0, cy - 52); y < min(height, cy + 52); y++) {
                    for (int x = max(0, cx - 52); x < min(width, cx + 52); x++) {
                        double u = ((x - cx) * a + (y - cy) * b) / size;
                        double v = ((y - cy) * a - (x - cx) * b) / size;
                        double r = hypot(u, v * 1.28) + 1.8 * sin(.21 * u + .08 * v) + cos(v * .3);
                        double edge = r - 31;
                        int p = y * width + x;
                        bands[0][p] += strength * (135 * exp(-edge * edge / 6)
                                + 55 * exp(-edge * edge / 76) + 15 * exp(-r * r / 700));
                        double core = hypot(u + 4, v * 1.56) + .85 * cos(v * .5);
                        bands[2][p] += strength * (185 + 20 * sin(u * .5) * sin(v * .7))
                                / (1 + exp((core - 16) * .92));
                    }
                }
                for (int i = 0; i < 18; i++) {
                    double t = random.nextDouble() * 2 * PI, radius = size * (13 + random.nextDouble() * 13);
                    double dx = cx + radius * cos(t), dy = cy + radius * sin(t);
                    double spread = 2 + random.nextDouble() * 10;
                    for (int y = max(0, (int)dy - 10); y < min(height, dy + 11); y++) {
                        for (int x = max(0, (int)dx - 10); x < min(width, dx + 11); x++) {
                            double d2 = (x - dx) * (x - dx) + (y - dy) * (y - dy);
                            bands[1][y * width + x] += strength * 190 * exp(-d2 / spread);
                        }
                    }
                }
            }
        }
        for (int p = 0; p < width * height; p++) {
            int color = 0;
            for (var band : bands) {
                double signal = band[p] + 4;
                int value = (int)round(signal + random.nextGaussian() * sqrt(signal) * 1.35);
                color = (color << 8) | max(0, min(255, value));
            }
            image.setRGB(p % width, p / width, color);
        }
        return image;
    }
}
