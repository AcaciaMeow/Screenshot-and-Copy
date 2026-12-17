// SPDX-License-Identifier: MPL-2.0

package sac;

import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;

import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** Run against the actual packaged encoder on Java 8 or later. */
public class Quality {
    // Compare written quantization tables to a stock ImageIO writer at the requested quality.
    static byte[] reference(BufferedImage image, float q) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (MemoryCacheImageOutputStream out = new MemoryCacheImageOutputStream(buffer)) {
            writer.setOutput(out);
            ImageWriteParam p = writer.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(q);
            writer.write(null, new IIOImage(image, null, null), p);
        } finally {
            writer.dispose();
        }
        return buffer.toByteArray();
    }

    static byte[] tables(byte[] jpeg, int ySampling) {
        assert (jpeg[0] & 255) == 255 && (jpeg[1] & 255) == 0xd8;
        ByteArrayOutputStream dqt = new ByteArrayOutputStream();
        boolean baseline = false;
        for (int i = 2; i + 4 < jpeg.length; ) {
            int code = jpeg[i + 1] & 255, len = (jpeg[i + 2] & 255) * 256 + (jpeg[i + 3] & 255);
            assert (jpeg[i] & 255) == 255 && len >= 2;
            if (code == 0xda) break;
            if (code == 0xdb) dqt.write(jpeg, i + 4, len - 2);
            if (code == 0xc0) {
                assert jpeg[i + 4] == 8 && jpeg[i + 9] == 3;
                assert (jpeg[i + 11] & 255) == ySampling
                        && jpeg[i + 14] == 0x11
                        && jpeg[i + 17] == 0x11;
                baseline = true;
            }
            i += len + 2;
        }
        assert baseline && dqt.size() > 0;
        return dqt.toByteArray();
    }

    static void checkJpeg(BufferedImage image, Path src, String value, float expected, boolean full)
            throws Exception {
        assert Settings.validQuality(value);
        Settings s = new Settings();
        s.format = "jpg";
        s.quality = value;
        Path jpg = Images.export(image, src, s);
        try {
            byte[] actual = Files.readAllBytes(jpg);
            byte[] ref = reference(image, expected);
            assert Arrays.equals(tables(actual, full ? 0x11 : 0x22), tables(ref, 0x22)) : value;
            if (!full) assert Arrays.equals(actual, ref) : value;
            BufferedImage decoded = ImageIO.read(jpg.toFile());
            assert decoded.getWidth() == image.getWidth()
                    && decoded.getHeight() == image.getHeight();
        } finally {
            Files.delete(jpg);
        }
    }

    // A private clipboard exercises both normal image pastes and raw MIME consumers.
    static BufferedImage verifyClipboard(Path file, String mime) throws Exception {
        Clipboard privateClipboard = new Clipboard("SAC test");
        ClipboardImage item = ClipboardImage.read(file);
        privateClipboard.setContents(item, null);
        DataFlavor binary = item.getTransferDataFlavors()[0];
        assert binary.isMimeTypeEqual(mime) && binary.getRepresentationClass() == byte[].class;
        byte[] bytes = (byte[]) privateClipboard.getData(binary);
        assert Arrays.equals(bytes, Files.readAllBytes(file));
        bytes[0] ^= 1;
        assert Arrays.equals((byte[]) privateClipboard.getData(binary), Files.readAllBytes(file));
        BufferedImage pasted = (BufferedImage) privateClipboard.getData(DataFlavor.imageFlavor);
        BufferedImage expected = ImageIO.read(file.toFile());
        int w = expected.getWidth(), h = expected.getHeight();
        assert w == pasted.getWidth() && h == pasted.getHeight();
        for (int y = 0; y < h; y++)
            assert Arrays.equals(
                    pasted.getRGB(0, y, w, 1, null, 0, w), expected.getRGB(0, y, w, 1, null, 0, w));
        return pasted;
    }

    static void verifySavedFile(Path png) throws Exception {
        Settings s = new Settings();
        assert s.quality.equals("high") && s.format.equals("default");
        assert Images.savedFile(png, s).equals(png);
        s.format = "png";
        java.nio.file.attribute.FileTime modified = Files.getLastModifiedTime(png);
        for (String q : Arrays.asList("high", "standard", "low", "0.37")) {
            s.quality = q;
            assert Images.savedFile(png, s).equals(png);
            assert Files.getLastModifiedTime(png).equals(modified);
        }
        BufferedImage original = verifyClipboard(png, "image/png");
        Path jpg = png.resolveSibling("test.jpg"), second = png.resolveSibling("test_1.jpg");
        s.format = "jpg";
        assert !Images.needsExport(png.resolveSibling("third-party.JPEG"), s);
        try {
            s.quality = "high";
            assert Images.savedFile(png, s).equals(jpg);
            assert Images.savedFile(jpg, s).equals(jpg);
            verifyClipboard(jpg, "image/jpeg");
            byte[] previous = Files.readAllBytes(jpg);
            s.quality = "low";
            Path saved = Images.savedFile(png, s);
            assert saved.equals(second);
            BufferedImage pasted = verifyClipboard(saved, "image/jpeg");
            assert !Arrays.equals(previous, Files.readAllBytes(saved));
            assert Arrays.equals(previous, Files.readAllBytes(jpg));
            assert !Arrays.equals(
                    pasted.getRGB(0, 0, 57, 31, null, 0, 57),
                    original.getRGB(0, 0, 57, 31, null, 0, 57));
        } finally {
            Files.deleteIfExists(second);
            Files.deleteIfExists(jpg);
        }
    }

    static void verifySizes(Path file) throws IOException {
        Settings original = new Settings();
        original.resolution = new Settings.Size(3440, 1440);
        original.presets.put("超宽", original.resolution);
        original.write(file);
        Settings loaded = Settings.read(file);
        assert original.resolution.equals(loaded.resolution);
        assert original.presets.equals(loaded.presets);
        assert loaded.parse("超宽").equals(loaded.resolution);
        for (String broken :
                Arrays.asList(
                        "{\"presets\":null}",
                        "{\"presets\":{\"4K\":{\"width\":3840}}}",
                        "{\"resolution\":{\"width\":2.5,\"height\":1}}",
                        "{\"resolution\":{\"width\":4294967297,\"height\":1}}",
                        "{\"resolution\":{\"width\":1,\"height\":0}}",
                        "{\"resolution\":{\"width\":15360,\"height\":8641}}")) {
            byte[] bytes = broken.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            Files.write(file, bytes);
            try {
                Settings.read(file);
                throw new AssertionError(broken);
            } catch (IOException expected) {
                assert Arrays.equals(bytes, Files.readAllBytes(file));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        assert Settings.QUALITY.equals(Arrays.asList("lossless", "high", "standard", "low"));
        for (String invalid :
                Arrays.asList(
                        null,
                        "",
                        "ultra",
                        "balanced",
                        "small",
                        "smallest",
                        "-0.01",
                        "92",
                        "1.000000001",
                        "0.9f",
                        "1e-1",
                        "0.9%",
                        "NaN",
                        "Infinity",
                        "0,8",
                        ".",
                        "1..0")) assert !Settings.validQuality(invalid) : invalid;
        Path dir = Files.createTempDirectory("sac-quality");
        Path cfg = dir.resolve("quality.json"), png = dir.resolve("test.png");
        try {
            verifySizes(cfg);
            Settings s = new Settings();
            for (String mode : Arrays.asList("default", "png", "jpg")) {
                s.format = mode;
                s.quality = "lossless";
                s.write(cfg);
                Settings migrated = Settings.read(cfg);
                assert migrated.format.equals(mode) && migrated.quality.equals("high");
            }
            s.format = "jpg";
            for (String[] pair :
                    new String[][] {
                        {"ultra", "0.98"},
                        {"balanced", "0.82"},
                        {"small", "0.65"},
                        {"smallest", "0.45"},
                        {"high", "high"},
                        {"0.905", "0.905"}
                    }) {
                s.quality = pair[0];
                s.write(cfg);
                Settings read = Settings.read(cfg);
                assert read.quality.equals(pair[1]) && read.format.equals("jpg");
                read.write(cfg);
                assert Settings.read(cfg).quality.equals(pair[1]);
            }
            s.quality = "1.00001";
            s.write(cfg);
            try {
                Settings.read(cfg);
                throw new AssertionError("Invalid quality in config");
            } catch (IOException expected) {
            }
            BufferedImage image = new BufferedImage(57, 31, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < 31; y++)
                for (int x = 0; x < 57; x++) image.setRGB(x, y, x * 0x68111 + y * 0x134a3);
            s.format = "png";
            s.quality = "lossless";
            assert Images.export(image, dir.resolve("test.bmp"), s).equals(png);
            BufferedImage decoded = ImageIO.read(png.toFile());
            for (int y = 0; y < 31; y++)
                for (int x = 0; x < 57; x++) assert decoded.getRGB(x, y) == image.getRGB(x, y);
            byte[] original = Files.readAllBytes(png);
            verifySavedFile(png);
            checkJpeg(image, png, "low", .50f, false);
            checkJpeg(image, png, "standard", .75f, false);
            checkJpeg(image, png, "high", .92f, true);
            checkJpeg(image, png, "0", 0f, false);
            checkJpeg(image, png, "0.875", .875f, false);
            checkJpeg(image, png, "0.89999999", .90f, false);
            checkJpeg(image, png, ".9", .90f, true);
            checkJpeg(image, png, "0.90", .90f, true);
            checkJpeg(image, png, "0.92", .92f, true);
            checkJpeg(image, png, "1.0", 1f, true);
            assert Arrays.equals(original, Files.readAllBytes(png));
            System.out.println(
                    "Clipboard pixels + bytes, PNG, JPEG sampling, quality and migration OK");
        } finally {
            Files.deleteIfExists(png);
            Files.deleteIfExists(cfg);
            Files.delete(dir);
        }
    }
}
