// SPDX-License-Identifier: MPL-2.0

package sac;

import java.awt.Toolkit;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.*;

import javax.imageio.ImageIO;

// Also used as a standalone helper when Minecraft runs with java.awt.headless=true.
// Keep this class independent of game classes and third-party libraries.
public final class ClipboardImage implements Transferable {
    private static final DataFlavor JPEG = new DataFlavor("image/jpeg;class=\"[B\"", "JPEG");
    private static final DataFlavor PNG = new DataFlavor("image/png;class=\"[B\"", "PNG");
    private final BufferedImage image;
    private final DataFlavor encodedFlavor;
    private final byte[] encoded;

    public ClipboardImage(BufferedImage image) {
        this(image, null, null);
    }

    private ClipboardImage(BufferedImage image, DataFlavor flavor, byte[] bytes) {
        if (image == null) throw new IllegalArgumentException("Cannot decode the clipboard image");
        this.image = image;
        encodedFlavor = flavor;
        encoded = bytes;
    }

    static ClipboardImage read(Path saved) throws IOException {
        // Snapshot the saved bytes when there is room. Oversized files still offer the
        // same decoded pixels via imageFlavor without retaining another large array.
        Runtime r = Runtime.getRuntime();
        long available = r.maxMemory() - r.totalMemory() + r.freeMemory();
        if (Files.size(saved) <= Math.min(64L * 1024 * 1024, available / 8)) {
            byte[] bytes = Files.readAllBytes(saved);
            BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(bytes));
            if (bytes.length >= 8) {
                if ((bytes[0] & 255) == 255 && (bytes[1] & 255) == 216)
                    return new ClipboardImage(decoded, JPEG, bytes);
                if ((bytes[0] & 255) == 137
                        && bytes[1] == 'P'
                        && bytes[2] == 'N'
                        && bytes[3] == 'G') return new ClipboardImage(decoded, PNG, bytes);
            }
            return new ClipboardImage(decoded);
        }
        return new ClipboardImage(ImageIO.read(saved.toFile()));
    }

    public DataFlavor[] getTransferDataFlavors() {
        return encodedFlavor == null
                ? new DataFlavor[] {DataFlavor.imageFlavor}
                : new DataFlavor[] {encodedFlavor, DataFlavor.imageFlavor};
    }

    public boolean isDataFlavorSupported(DataFlavor f) {
        return DataFlavor.imageFlavor.equals(f)
                || (encodedFlavor != null && encodedFlavor.equals(f));
    }

    public Object getTransferData(DataFlavor f) throws UnsupportedFlavorException {
        if (DataFlavor.imageFlavor.equals(f)) return image;
        if (encodedFlavor != null && encodedFlavor.equals(f)) return encoded.clone();
        throw new UnsupportedFlavorException(f);
    }

    void mapEncodedFlavor() {
        if (encodedFlavor == null) return;
        // Prefer the saved stream over a second ImageIO encode for Windows PNG/JFIF.
        // Do not replace existing image mappings or change how other apps are read.
        String name = encodedFlavor == JPEG ? "JFIF" : "PNG";
        FlavorMap map = SystemFlavorMap.getDefaultFlavorMap();
        if (map instanceof SystemFlavorMap) {
            SystemFlavorMap system = (SystemFlavorMap) map;
            if (system.getNativesForFlavor(DataFlavor.imageFlavor).contains(name))
                system.addUnencodedNativeForFlavor(encodedFlavor, name);
        }
    }

    static void copy(Path saved) throws Exception {
        ClipboardImage contents = read(saved);
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        try {
            contents.mapEncodedFlavor();
        } catch (RuntimeException ignored) {
            /* The standard image flavor remains available. */
        }
        for (int i = 0; ; i++) {
            try {
                clipboard.setContents(contents, null);
                return;
            } catch (IllegalStateException e) {
                if (i >= 4) throw e;
                Thread.sleep(80);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        copy(Paths.get(args[0]));
        System.exit(0);
    }
}
