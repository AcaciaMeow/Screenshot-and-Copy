// SPDX-License-Identifier: MPL-2.0

package sac;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Resolve the current resource pack for each message. Don't cache translated chat text. */
final class Lang {
    interface Translator {
        String get(String key, Object... args) throws ReflectiveOperationException;
    }

    static volatile Translator translator;

    static String tr(String id, Object... args) {
        String key = "sac." + id;
        Translator active = translator;
        if (active != null)
            try {
                String text = active.get(key, args);
                if (text != null && !key.equals(text)) return text;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            }
        return String.format(Locale.ROOT, English.strings.getOrDefault(key, key), args);
    }

    // The loader may still be initializing resources during the first client frame.
    private static final class English {
        static final Map<String, String> strings = read("en_us");
    }

    static Map<String, String> read(String locale) {
        Map<String, String> entries = new HashMap<>();
        try (InputStream in =
                Lang.class.getResourceAsStream("/assets/sac/lang/" + locale + ".json")) {
            if (in == null) throw new FileNotFoundException(locale);
            JsonObject strings =
                    new Gson()
                            .fromJson(
                                    new InputStreamReader(in, StandardCharsets.UTF_8),
                                    JsonObject.class);
            for (Map.Entry<String, JsonElement> e : strings.entrySet())
                entries.put(e.getKey(), e.getValue().getAsString());
        } catch (IOException | RuntimeException e) {
            System.err.println("[SAC] " + e);
        }
        return entries;
    }

    static Translator bundled(String locale) {
        Map<String, String> entries = read(locale);
        return (key, args) -> String.format(Locale.ROOT, entries.getOrDefault(key, key), args);
    }
}
