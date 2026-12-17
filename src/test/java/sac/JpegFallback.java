// SPDX-License-Identifier: MPL-2.0

package sac;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import javax.imageio.*;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.spi.*;
import javax.imageio.stream.ImageOutputStream;

/** Exercise a third-party plugin that fails after writing a partial JPEG header. */
public class JpegFallback extends ImageWriterSpi {
    private final ImageWriterSpi original;
    private int attempts;

    JpegFallback(ImageWriterSpi original) {
        this.original = original;
    }

    public String[] getFormatNames() {
        return new String[] {"jpg"};
    }

    public String getDescription(Locale locale) {
        return "Test writer";
    }

    public boolean canEncodeImage(ImageTypeSpecifier type) {
        return original.canEncodeImage(type);
    }

    public ImageWriter createWriterInstance(Object extension) throws IOException {
        final ImageWriter delegate = original.createWriterInstance();
        if (++attempts > 1) return delegate;
        return new ImageWriter(null) {
            public ImageWriteParam getDefaultWriteParam() {
                return delegate.getDefaultWriteParam();
            }

            public IIOMetadata getDefaultImageMetadata(ImageTypeSpecifier t, ImageWriteParam p) {
                return delegate.getDefaultImageMetadata(t, p);
            }

            public IIOMetadata getDefaultStreamMetadata(ImageWriteParam p) {
                return null;
            }

            public IIOMetadata convertStreamMetadata(IIOMetadata in, ImageWriteParam p) {
                return null;
            }

            public IIOMetadata convertImageMetadata(
                    IIOMetadata in, ImageTypeSpecifier t, ImageWriteParam p) {
                return null;
            }

            public void write(IIOMetadata stream, IIOImage image, ImageWriteParam p)
                    throws IOException {
                assert image.getMetadata() != null && p.getCompressionQuality() == .92f;
                ((ImageOutputStream) getOutput()).write(new byte[32768]);
                throw new IOException("Simulated metadata rejection");
            }

            public void dispose() {
                delegate.dispose();
                super.dispose();
            }
        };
    }

    public static void main(String[] args) throws Exception {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        byte[] expected = Quality.reference(image, .92f);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriterSpi original = writer.getOriginatingProvider();
        writer.dispose();
        JpegFallback plugin = new JpegFallback(original);
        IIORegistry registry = IIORegistry.getDefaultInstance();
        Path dir = Files.createTempDirectory("sac-fallback");
        Path src = dir.resolve("source.png");
        try {
            registry.registerServiceProvider(plugin, ImageWriterSpi.class);
            registry.setOrdering(ImageWriterSpi.class, plugin, original);
            Settings s = new Settings();
            s.format = "jpg";
            s.quality = "high";
            Path saved = Images.export(image, src, s);
            try {
                assert plugin.attempts == 2;
                assert Arrays.equals(expected, Files.readAllBytes(saved));
                System.out.println("JPEG default-sampling retry OK");
            } finally {
                Files.delete(saved);
            }
        } finally {
            registry.deregisterServiceProvider(plugin, ImageWriterSpi.class);
            Files.delete(dir);
        }
    }
}
