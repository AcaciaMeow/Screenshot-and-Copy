// SPDX-License-Identifier: MPL-2.0

package sac;

import java.lang.reflect.*;
import java.util.*;

public final class Binding {
    // Called before the options file is read. The game then persists the binding normally.
    public static void install(Object options, String fieldName, int ctrl) {
        if (Capture.binding != null) return;
        try {
            Field field = options.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            Object[] keys = (Object[]) field.get(options);
            Class<?> keyClass = keys.getClass().getComponentType();
            Object category = "key.categories.misc";
            if (keyClass.getName().equals("net.minecraft.class_304")) {
                try {
                    category =
                            Class.forName("net.minecraft.class_304$class_11900")
                                    .getField("field_62555")
                                    .get(null);
                } catch (ClassNotFoundException ignored) {
                }
            }
            Object key =
                    keyClass.getConstructor(String.class, int.class, category.getClass())
                            .newInstance("key.sac.scale", ctrl, category);
            Object[] extended = Arrays.copyOf(keys, keys.length + 1);
            extended[keys.length] = key;
            field.set(options, extended);
            Capture.binding = key;
        } catch (Exception | LinkageError e) {
            System.err.println("[SAC] Falling back to left Ctrl: " + e);
        }
    }
}
