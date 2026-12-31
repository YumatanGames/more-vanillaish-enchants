package com.morevanillaish.enchants.fabric;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;

/**
 * config/more_vanillaish_enchants.json: the same settings as the NeoForge config file. Read once at startup; missing
 * entries are added with their defaults.
 */
public final class FabricConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("more_vanillaish_enchants.json");
    private static final JsonObject ROOT = read();

    /** A setting's value. */
    public record Value<T>(T value) implements Supplier<T> {
        @Override
        public T get() {
            return value;
        }
    }

    private FabricConfig() {
    }

    private static JsonObject read() {
        if (Files.exists(FILE)) {
            try {
                return JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            } catch (IOException | RuntimeException error) {
                LogUtils.getLogger().error("More Vanilla(ish) Enchants: can't read {}, using the defaults", FILE, error);
            }
        }
        return new JsonObject();
    }

    public static <T> Value<T> value(String section, String name, T fallback) {
        if (!ROOT.has(section) || !ROOT.get(section).isJsonObject()) {
            ROOT.add(section, new JsonObject());
        }
        JsonObject group = ROOT.getAsJsonObject(section);
        JsonElement element = group.get(name);
        if (element != null) {
            Type type = fallback instanceof Boolean ? Boolean.class : fallback instanceof Integer ? Integer.class
                    : fallback instanceof Double ? Double.class : new TypeToken<List<String>>() { }.getType();
            try {
                T read = GSON.fromJson(element, type);
                if (read != null) {
                    return new Value<>(read);
                }
            } catch (RuntimeException error) {
                LogUtils.getLogger().error("More Vanilla(ish) Enchants: bad value for {}.{}, using the default", section, name, error);
            }
            return new Value<>(fallback); // leave the file as the player wrote it
        }
        group.add(name, GSON.toJsonTree(fallback));
        return new Value<>(fallback);
    }

    /** Writes the file if it doesn't exist yet or is missing settings. Call after every setting has been read. */
    public static void save() {
        try {
            String text = GSON.toJson(ROOT);
            if (!Files.exists(FILE) || !Files.readString(FILE).equals(text)) {
                Files.createDirectories(FILE.getParent());
                Files.writeString(FILE, text);
            }
        } catch (IOException error) {
            LogUtils.getLogger().error("More Vanilla(ish) Enchants: can't write {}", FILE, error);
        }
    }
}
