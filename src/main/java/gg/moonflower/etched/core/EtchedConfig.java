package gg.moonflower.etched.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Simple JSON backed configuration. Values are stored in <code>config/etched-&lt;type&gt;.json</code>.
 */
public class EtchedConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path path;
    private final List<Value<?>> values = new ArrayList<>();

    private EtchedConfig(String name) {
        this.path = FabricLoader.getInstance().getConfigDir().resolve(Etched.MOD_ID + "-" + name + ".json");
    }

    protected BooleanValue define(String category, String name, String comment, boolean defaultValue) {
        BooleanValue value = new BooleanValue(category, name, comment, defaultValue);
        this.values.add(value);
        return value;
    }

    protected StringValue define(String category, String name, String comment, String defaultValue) {
        StringValue value = new StringValue(category, name, comment, defaultValue);
        this.values.add(value);
        return value;
    }

    public void load() {
        if (Files.exists(this.path)) {
            try (Reader reader = Files.newBufferedReader(this.path)) {
                JsonObject root = GSON.fromJson(reader, JsonObject.class);
                if (root != null) {
                    for (Value<?> value : this.values) {
                        if (root.has(value.category) && root.get(value.category).isJsonObject()) {
                            JsonObject category = root.getAsJsonObject(value.category);
                            if (category.has(value.name) && category.get(value.name).isJsonPrimitive()) {
                                value.read(category.getAsJsonPrimitive(value.name));
                            }
                        }
                    }
                }
            } catch (Exception e) {
                Etched.LOGGER.error("Failed to load config {}", this.path, e);
            }
        }
        this.save();
    }

    public void save() {
        JsonObject root = new JsonObject();
        for (Value<?> value : this.values) {
            if (!root.has(value.category)) {
                root.add(value.category, new JsonObject());
            }
            JsonObject category = root.getAsJsonObject(value.category);
            category.addProperty("_comment_" + value.name, value.comment);
            category.add(value.name, value.write());
        }

        try {
            Files.createDirectories(this.path.getParent());
            try (Writer writer = Files.newBufferedWriter(this.path)) {
                GSON.toJson(root, writer);
            }
        } catch (Exception e) {
            Etched.LOGGER.error("Failed to save config {}", this.path, e);
        }
    }

    public abstract static class Value<T> {

        private final String category;
        private final String name;
        private final String comment;
        protected T value;

        private Value(String category, String name, String comment, T defaultValue) {
            this.category = category;
            this.name = name;
            this.comment = comment;
            this.value = defaultValue;
        }

        protected abstract void read(JsonPrimitive json);

        protected abstract JsonPrimitive write();

        public T get() {
            return this.value;
        }

        public void set(T value) {
            this.value = value;
        }
    }

    public static class BooleanValue extends Value<Boolean> {

        private BooleanValue(String category, String name, String comment, boolean defaultValue) {
            super(category, name, comment, defaultValue);
        }

        @Override
        protected void read(JsonPrimitive json) {
            this.value = json.getAsBoolean();
        }

        @Override
        protected JsonPrimitive write() {
            return new JsonPrimitive(this.value);
        }
    }

    public static class StringValue extends Value<String> {

        private StringValue(String category, String name, String comment, String defaultValue) {
            super(category, name, comment, defaultValue);
        }

        @Override
        protected void read(JsonPrimitive json) {
            this.value = json.getAsString();
        }

        @Override
        protected JsonPrimitive write() {
            return new JsonPrimitive(this.value);
        }
    }

    public static class Client extends EtchedConfig {

        public final BooleanValue forceStereo;
        public final BooleanValue smoothParrotAnimation;

        public Client() {
            super("client");
            this.forceStereo = this.define("Game Feel", "Force Stereo", "Always plays tracks in stereo even when in-world", false);
            this.smoothParrotAnimation = this.define("Game Feel", "Smooth Parrot Animation", "Makes the parrot dance animation smoother", true);
        }
    }

    public static class Server extends EtchedConfig {

        public final BooleanValue useBoomboxMenu;
        public final BooleanValue useAlbumCoverMenu;
        public final StringValue jamendoClientId;

        public Server() {
            super("server");
            this.useBoomboxMenu = this.define("Boombox", "Use boombox menu", "Disables right clicking music discs into boomboxes and allows the menu to be used by shift right-clicking", false);
            this.useAlbumCoverMenu = this.define("Album Cover", "Use album cover menu", "Disables right clicking music discs into album covers and allows the menu to be used by shift right-clicking", false);
            this.jamendoClientId = this.define("Sources", "Jamendo client ID", "Client ID from https://devportal.jamendo.com used to play Jamendo links. Leave empty to use the one built into the mod", "");
        }
    }
}
