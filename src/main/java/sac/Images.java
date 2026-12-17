// SPDX-License-Identifier: MPL-2.0

package sac;

import org.w3c.dom.NodeList;

import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.concurrent.*;

import javax.imageio.*;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;

final class Images {
    private static final BigDecimal FULL_CHROMA_MIN = new BigDecimal("0.90");
    private static final String JPEG_TREE = "javax_imageio_jpeg_image_1.0";
    private static final ExecutorService work =
            new ThreadPoolExecutor(
                    1,
                    1,
                    15,
                    TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(3),
                    r -> {
                        Thread t = new Thread(r, "SAC images");
                        t.setDaemon(true);
                        return t;
                    });

    static boolean needsExport(Path path, Settings s) {
        if ("default".equals(s.format)) return false;
        String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        if ("jpg".equals(s.format)) return !name.endsWith(".jpg") && !name.endsWith(".jpeg");
        return !name.endsWith(".png");
    }

    private static void checkSize(Path path) throws IOException {
        try (javax.imageio.stream.ImageInputStream input =
                ImageIO.createImageInputStream(path.toFile())) {
            if (input == null) throw new IOException(Lang.tr("image.read"));
            java.util.Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException(Lang.tr("image.unsupported"));
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                Settings.Size size = new Settings.Size(reader.getWidth(0), reader.getHeight(0));
                Runtime r = Runtime.getRuntime();
                if (16L * size.width() * size.height()
                        > r.maxMemory() - r.totalMemory() + r.freeMemory())
                    throw new IOException(Lang.tr("image.memory"));
            } finally {
                reader.dispose();
            }
        }
    }

    // Return the actual file, including any suffix chosen to avoid a name collision.
    // Release the source and the temporary RGB raster before decoding the result for pasting.
    static Path savedFile(Path source, Settings s) throws Exception {
        checkSize(source);
        if (!needsExport(source, s)) return source;
        BufferedImage image = ImageIO.read(source.toFile());
        if (image == null) throw new IOException(Lang.tr("image.read"));
        return export(image, source, s);
    }

    static void submit(Path path, Settings s) {
        if (!s.enabled || (!s.copy && !needsExport(path, s))) return;
        try {
            work.execute(
                    () -> {
                        if (!Client.config.enabled) return;
                        try {
                            Path saved;
                            try {
                                saved = savedFile(path, s);
                            } catch (Exception e) {
                                Client.say(
                                        Lang.tr(
                                                needsExport(path, s)
                                                        ? "image.export"
                                                        : "image.failed",
                                                e.getMessage()));
                                return;
                            }
                            if (!s.copy || !Client.config.copy || !Client.config.enabled) return;
                            if (!GraphicsEnvironment.isHeadless()) ClipboardImage.copy(saved);
                            else {
                                Path jar = Client.jar;
                                String java =
                                        Paths.get(
                                                        System.getProperty("java.home"),
                                                        "bin",
                                                        System.getProperty("os.name")
                                                                        .startsWith("Windows")
                                                                ? "javaw.exe"
                                                                : "java")
                                                .toString();
                                Process p =
                                        new ProcessBuilder(
                                                        java,
                                                        "-Djava.awt.headless=false",
                                                        "-cp",
                                                        jar.toString(),
                                                        "sac.ClipboardImage",
                                                        saved.toAbsolutePath().toString())
                                                .redirectErrorStream(true)
                                                .start();
                                if (!p.waitFor(15, TimeUnit.SECONDS)) {
                                    p.destroyForcibly();
                                    throw new IllegalStateException(Lang.tr("image.timeout"));
                                }
                                if (p.exitValue() != 0)
                                    throw new IllegalStateException(Lang.tr("image.clipboard"));
                            }
                        } catch (Exception | LinkageError | java.awt.AWTError e) {
                            Client.say(Lang.tr("image.failed", e.getMessage()));
                        }
                    });
        } catch (RejectedExecutionException e) {
            Client.say(Lang.tr("image.full"));
        }
    }

    // Use the writer's normal JFIF metadata and quantization tables. Only change sampling.
    private static IIOMetadata fullChroma(
            ImageWriter writer, BufferedImage rgb, ImageWriteParam param) throws IOException {
        IIOMetadata metadata =
                writer.getDefaultImageMetadata(
                        ImageTypeSpecifier.createFromRenderedImage(rgb), param);
        if (metadata == null
                || metadata.isReadOnly()
                || !JPEG_TREE.equals(metadata.getNativeMetadataFormatName())) return null;
        IIOMetadataNode tree = (IIOMetadataNode) metadata.getAsTree(JPEG_TREE);
        NodeList components = tree.getElementsByTagName("componentSpec");
        if (components.getLength() != 3) return null;
        for (int i = 0; i < 3; i++) {
            IIOMetadataNode component = (IIOMetadataNode) components.item(i);
            component.setAttribute("HsamplingFactor", "1");
            component.setAttribute("VsamplingFactor", "1");
        }
        metadata.setFromTree(JPEG_TREE, tree);
        return metadata;
    }

    private static void writeJpeg(BufferedImage rgb, Path tmp, float quality, boolean full)
            throws IOException {
        java.util.Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) throw new IOException(Lang.tr("image.jpg"));
        ImageWriter writer = writers.next();
        try (javax.imageio.stream.ImageOutputStream out =
                ImageIO.createImageOutputStream(tmp.toFile())) {
            if (out == null) throw new IOException(Lang.tr("image.jpg"));
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            IIOMetadata metadata = full ? fullChroma(writer, rgb, param) : null;
            writer.write(null, new IIOImage(rgb, null, metadata), param);
        } finally {
            writer.dispose();
        }
    }

    private static void exportJpeg(BufferedImage rgb, Path tmp, BigDecimal quality)
            throws IOException {
        // Compare before converting to float, e.g. 0.89999999 rounds to 0.9f.
        if (quality.compareTo(FULL_CHROMA_MIN) >= 0) {
            try {
                writeJpeg(rgb, tmp, quality.floatValue(), true);
                return;
            } catch (IOException | RuntimeException rejected) {
                // Some providers reject custom metadata after writing part of the file.
                // Retry once with a fresh writer, the same quality and default sampling.
                Files.newOutputStream(tmp, StandardOpenOption.TRUNCATE_EXISTING).close();
            }
        }
        writeJpeg(rgb, tmp, quality.floatValue(), false);
    }

    static Path export(BufferedImage img, Path src, Settings s) throws Exception {
        boolean jpg = s.format.equals("jpg");
        Path tmp = Files.createTempFile(src.toAbsolutePath().getParent(), "sac", ".tmp");
        try {
            if (jpg) {
                BufferedImage rgb =
                        new BufferedImage(
                                img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
                java.awt.Graphics2D g = rgb.createGraphics();
                try {
                    g.drawImage(img, 0, 0, null);
                } finally {
                    g.dispose();
                }
                exportJpeg(rgb, tmp, s.jpegQuality());
            } else if (!ImageIO.write(img, "png", tmp.toFile()))
                throw new java.io.IOException(Lang.tr("image.png"));
            String base = src.getFileName().toString().replaceFirst("\\.[^.]+$", "");
            for (int i = 0; ; i++)
                try {
                    return Files.move(
                            tmp,
                            src.resolveSibling(base + (i == 0 ? "" : "_" + i) + "." + s.format));
                } catch (FileAlreadyExistsException ignored) {
                }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
