// SPDX-License-Identifier: MPL-2.0

package sac;

import com.google.gson.*;

import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;

public class Settings {
    // Run validation in the constructor, without reflectively mutating final fields on newer JDKs.
    private static final JsonDeserializer<Size> READ_SIZE =
            (json, type, context) -> {
                if (!json.isJsonObject()) throw new JsonParseException("Expected a size object");
                JsonObject size = json.getAsJsonObject();
                return new Size(dimension(size, "width"), dimension(size, "height"));
            };
    private static final Gson JSON =
            new GsonBuilder()
                    .registerTypeAdapter(Size.class, READ_SIZE)
                    .setPrettyPrinting()
                    .disableHtmlEscaping()
                    .create();

    private static int dimension(JsonObject size, String key) {
        JsonElement field = size.get(key);
        if (field == null || !field.isJsonPrimitive())
            throw new JsonParseException("Missing " + key);
        try {
            return field.getAsBigDecimal().intValueExact();
        } catch (NumberFormatException | ArithmeticException invalid) {
            throw new JsonParseException("Invalid " + key, invalid);
        }
    }

    static final List<String> FACTORS = Arrays.asList("1/4", "1/3", "1/2", "1", "2", "3", "4");
    static final List<String> QUALITY = Arrays.asList("lossless", "high", "standard", "low");
    static final String DEFAULT_JPG_QUALITY = "high";
    // Match only finite, plain decimals in [0,1]. Do not round before range checking.
    private static final java.util.regex.Pattern DECIMAL_QUALITY =
            java.util.regex.Pattern.compile("[01]|0?\\.[0-9]+|1\\.0+");

    static boolean validQuality(String value) {
        return value != null
                && (QUALITY.contains(value) || DECIMAL_QUALITY.matcher(value).matches());
    }

    // Keep the original encoder settings for retired presets when reading old configs.
    private static String migrateQuality(String value) {
        if (value == null) return null;
        switch (value) {
            case "ultra":
                return "0.98";
            case "balanced":
                return "0.82";
            case "small":
                return "0.65";
            case "smallest":
                return "0.45";
            default:
                return value;
        }
    }

    BigDecimal jpegQuality() {
        switch (quality) {
            case "high":
                return new BigDecimal("0.92");
            case "standard":
                return new BigDecimal("0.75");
            case "low":
                return new BigDecimal("0.50");
            default:
                return new BigDecimal(quality);
        }
    }

    String qualityLabel() {
        return QUALITY.contains(quality) && !"lossless".equals(quality)
                ? quality + " (" + jpegQuality() + ")"
                : quality;
    }

    static final List<String> WINDOW = Arrays.asList("current", "center", "maximize", "restore");

    static final class Size {
        final int width, height;

        int width() {
            return width;
        }

        int height() {
            return height;
        }

        public boolean equals(Object o) {
            return o instanceof Size && ((Size) o).width == width && ((Size) o).height == height;
        }

        public int hashCode() {
            return 31 * width + height;
        }

        Size(int width, int height) {
            this.width = width;
            this.height = height;
            if (width < 1
                    || height < 1
                    || Math.max(width, height) > 15360
                    || Math.min(width, height) > 8640)
                throw new IllegalArgumentException(Lang.tr("error.size"));
        }

        public String toString() {
            return width + "×" + height;
        }

        Size scale(String factor, java.util.function.Consumer<String> warn) {
            if (!FACTORS.contains(factor))
                throw new IllegalArgumentException(Lang.tr("error.factor"));
            int d = factor.contains("/") ? Integer.parseInt(factor.substring(2)) : 1;
            int n = d == 1 ? Integer.parseInt(factor) : 1;
            Size result = new Size(width * n / d, height * n / d);
            if (width % d != 0 || height % d != 0) warn.accept(Lang.tr("error.rounded", result));
            return result;
        }
    }

    boolean enabled = true, copy = true, notification = true;
    // The quality field stores the JPG setting, even when saving PNG.
    String factor = "2", format = "default", quality = DEFAULT_JPG_QUALITY;
    int delay = 3;
    Size resolution;
    Map<String, Size> presets = new LinkedHashMap<>();

    Settings() {
        presets.put("720P", new Size(1280, 720));
        presets.put("1080P", new Size(1920, 1080));
        presets.put("2K", new Size(2560, 1440));
        presets.put("4K", new Size(3840, 2160));
        presets.put("8K", new Size(7680, 4320));
    }

    Settings reset() {
        Settings s = new Settings();
        s.presets = presets;
        return s;
    }

    static Settings read(Path file) throws IOException {
        if (Files.notExists(file)) {
            Settings s = new Settings();
            s.write(file);
            return s;
        }
        Settings s;
        try (Reader reader =
                Files.newBufferedReader(file, java.nio.charset.StandardCharsets.UTF_8)) {
            s = JSON.fromJson(reader, Settings.class);
        } catch (JsonParseException | IllegalArgumentException invalid) {
            throw new IOException(Lang.tr("error.config"), invalid);
        }
        if (s == null || s.presets == null) throw new IOException(Lang.tr("error.config"));
        s.quality = migrateQuality(s.quality);
        // Older configs wrote "lossless" whenever the output was PNG or default.
        if ("lossless".equals(s.quality)) s.quality = DEFAULT_JPG_QUALITY;
        if (!FACTORS.contains(s.factor)
                || !validQuality(s.quality)
                || !Arrays.asList("default", "png", "jpg").contains(s.format)
                || s.delay < 1
                || s.delay > 60) throw new IOException(Lang.tr("error.config"));
        Set<String> used = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        used.addAll(WINDOW);
        used.add("default");
        for (Map.Entry<String, Size> e : s.presets.entrySet()) {
            String key = e.getKey();
            if (!used.add(key)
                    || key.trim().isEmpty()
                    || key.matches(".*\\s.*")
                    || e.getValue() == null) throw new IOException(Lang.tr("error.alias", key));
        }
        return s;
    }

    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "sac", ".tmp");
        try {
            Files.write(tmp, JSON.toJson(this).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            try {
                Files.move(
                        tmp,
                        file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    Size parse(String arg) {
        if (arg.equalsIgnoreCase("default")) return null;
        for (Map.Entry<String, Size> e : presets.entrySet())
            if (e.getKey().equalsIgnoreCase(arg)) return e.getValue();
        String[] parts = arg.split(" +");
        if (parts.length != 2) throw new IllegalArgumentException(Lang.tr("error.resolution"));
        return new Size(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }

    List<String> options(String cmd) {
        switch (cmd) {
            case "window":
            case "resolution":
                {
                    List<String> names = new ArrayList<>(Arrays.asList("default"));
                    names.addAll(presets.keySet());
                    if (cmd.equals("window")) names.addAll(WINDOW);
                    return names;
                }
            case "help":
                return new ArrayList<>(Help.topics.keySet());
            case "factor":
                return FACTORS;
            case "copy":
            case "notification":
                return Arrays.asList("on", "off");
            case "format":
                return Arrays.asList("default", "png", "jpg");
            case "quality":
                return QUALITY;
            case "delay":
                return Arrays.asList("1", "2", "3", "5", "10");
            default:
                return Arrays.asList();
        }
    }
}
