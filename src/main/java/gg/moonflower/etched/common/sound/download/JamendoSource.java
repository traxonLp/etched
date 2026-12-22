package gg.moonflower.etched.common.sound.download;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import gg.moonflower.etched.api.record.TrackData;
import gg.moonflower.etched.api.sound.download.SoundDownloadSource;
import gg.moonflower.etched.api.util.DownloadProgressListener;
import gg.moonflower.etched.core.Etched;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plays Creative Commons music from <a href="https://www.jamendo.com">Jamendo</a> through its public API.
 * <p>
 * Supports links to tracks, albums and playlists, e.g. <code>https://www.jamendo.com/track/1886257/...</code>.
 */
public class JamendoSource implements SoundDownloadSource {

    /**
     * Client ID used when none is set in the config. Register an application at https://devportal.jamendo.com to get
     * one.
     */
    private static final String BUILT_IN_CLIENT_ID = "";

    private static final String API = "https://api.jamendo.com/v3.0";
    private static final Pattern PATH_PATTERN = Pattern.compile("/(track|album|playlist)/(\\d+)");
    private static final Component BRAND = Component.translatable("sound_source." + Etched.MOD_ID + ".jamendo").withStyle(style -> style.withColor(TextColor.fromRgb(0xF42B5A)));

    private final Map<String, Boolean> validCache = new WeakHashMap<>();

    private static String getClientId() throws IOException {
        String configured = Etched.SERVER_CONFIG.jamendoClientId.get().trim();
        String clientId = configured.isEmpty() ? BUILT_IN_CLIENT_ID : configured;
        if (clientId.isEmpty()) {
            throw new IOException("Jamendo is not set up: add a client ID from devportal.jamendo.com to config/etched-server.json");
        }
        return clientId;
    }

    private record Link(String type, String id) {
    }

    private static Link parseLink(String url) throws IOException {
        try {
            String path = new URI(url).getPath();
            if (path != null) {
                Matcher matcher = PATH_PATTERN.matcher(path.toLowerCase(Locale.ROOT));
                if (matcher.find()) {
                    return new Link(matcher.group(1), matcher.group(2));
                }
            }
        } catch (URISyntaxException ignored) {
        }
        throw new IOException("URL is not a Jamendo track, album or playlist");
    }

    private JsonObject get(String endpoint, String id, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException {
        if (progressListener != null) {
            progressListener.progressStartRequest(Component.translatable("sound_source." + Etched.MOD_ID + ".requesting", this.getApiName()));
        }

        String url = API + endpoint + "?format=json&imagesize=600&audioformat=mp32&client_id=" + URLEncoder.encode(getClientId(), StandardCharsets.UTF_8) + "&id=" + id;
        HttpURLConnection connection;
        try {
            connection = (HttpURLConnection) new URI(url).toURL().openConnection(proxy);
        } catch (URISyntaxException e) {
            throw new IOException(e);
        }
        connection.setInstanceFollowRedirects(true);
        SoundDownloadSource.getDownloadHeaders().forEach(connection::setRequestProperty);

        int response = connection.getResponseCode();
        if (response != 200) {
            throw new IOException(response + " " + connection.getResponseMessage());
        }

        JsonObject json;
        try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        }

        JsonObject headers = GsonHelper.getAsJsonObject(json, "headers", new JsonObject());
        if (!"success".equals(GsonHelper.getAsString(headers, "status", "success"))) {
            throw new IOException("Jamendo API error: " + GsonHelper.getAsString(headers, "error_message", "unknown error"));
        }

        JsonArray results = GsonHelper.getAsJsonArray(json, "results", new JsonArray());
        if (results.isEmpty() || !results.get(0).isJsonObject()) {
            throw new IOException("Could not find this on Jamendo");
        }
        return results.get(0).getAsJsonObject();
    }

    /**
     * Requests the track, album or playlist a link points to. Albums and playlists include their tracks.
     */
    private <T> T resolve(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy, SourceRequest<T> function) throws IOException, URISyntaxException, JsonParseException {
        Link link = parseLink(url);
        String endpoint = switch (link.type()) {
            case "album" -> "/albums/tracks/";
            case "playlist" -> "/playlists/tracks/";
            default -> "/tracks/";
        };
        JsonObject json = this.get(endpoint, link.id(), progressListener, proxy);
        json.addProperty("etched_type", link.type());
        return function.process(json);
    }

    private static boolean isCollection(JsonObject json) {
        return !"track".equals(GsonHelper.getAsString(json, "etched_type", "track"));
    }

    private static List<JsonObject> getTracks(JsonObject collection) {
        JsonArray tracksJson = GsonHelper.getAsJsonArray(collection, "tracks", new JsonArray());
        List<JsonObject> tracks = new ArrayList<>(tracksJson.size());
        for (JsonElement element : tracksJson) {
            if (element.isJsonObject() && getAudio(element.getAsJsonObject()) != null) {
                tracks.add(element.getAsJsonObject());
            }
        }
        return tracks;
    }

    private static @Nullable String getAudio(JsonObject track) {
        String audio = GsonHelper.getAsString(track, "audio", "");
        return audio.isEmpty() ? null : audio;
    }

    private static String getArtist(JsonObject json, String fallback) {
        for (String key : new String[]{"artist_name", "user_name"}) {
            String name = GsonHelper.getAsString(json, key, "");
            if (!name.isEmpty()) {
                return name;
            }
        }
        return fallback;
    }

    @Override
    public Collection<URL> resolveUrl(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException, URISyntaxException, JsonParseException {
        return this.resolve(url, progressListener, proxy, json -> {
            if (progressListener != null) {
                progressListener.progressStartRequest(RESOLVING_TRACKS);
            }

            if (isCollection(json)) {
                List<URL> urls = new ArrayList<>();
                for (JsonObject track : getTracks(json)) {
                    urls.add(new URI(getAudio(track)).toURL());
                }
                return urls;
            }

            String audio = getAudio(json);
            if (audio == null) {
                throw new IOException("This Jamendo track can not be streamed");
            }
            return Collections.singletonList(new URI(audio).toURL());
        });
    }

    @Override
    public Collection<TrackData> resolveTracks(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException, URISyntaxException, JsonParseException {
        return this.resolve(url, progressListener, proxy, json -> {
            String artist = getArtist(json, "Unknown");
            String name = GsonHelper.getAsString(json, "name", "Unknown");
            if (isCollection(json)) {
                List<JsonObject> tracksJson = getTracks(json);
                if (tracksJson.isEmpty()) {
                    throw new IOException("This Jamendo " + GsonHelper.getAsString(json, "etched_type") + " has no tracks that can be streamed");
                }

                List<TrackData> tracks = new ArrayList<>(tracksJson.size() + 1);
                tracks.add(new TrackData(url, artist, Component.literal(name)));
                for (JsonObject track : tracksJson) {
                    String trackUrl = "https://www.jamendo.com/track/" + GsonHelper.getAsString(track, "id");
                    tracks.add(new TrackData(trackUrl, getArtist(track, artist), Component.literal(GsonHelper.getAsString(track, "name", "Unknown"))));
                }
                return tracks;
            }

            if (getAudio(json) == null) {
                throw new IOException("This Jamendo track can not be streamed");
            }
            return Collections.singletonList(new TrackData(url, artist, Component.literal(name)));
        });
    }

    @Override
    public Optional<String> resolveAlbumCover(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy, ResourceManager resourceManager) throws IOException, URISyntaxException, JsonParseException {
        return this.resolve(url, progressListener, proxy, json -> {
            for (String key : new String[]{"album_image", "image"}) {
                String image = GsonHelper.getAsString(json, key, "");
                if (!image.isEmpty()) {
                    return Optional.of(image);
                }
            }
            return Optional.empty();
        });
    }

    @Override
    public boolean isValidUrl(String url) {
        return this.validCache.computeIfAbsent(url, key -> {
            try {
                String host = new URI(key).getHost();
                return host != null && (host.equals("jamendo.com") || host.endsWith(".jamendo.com")) && PATH_PATTERN.matcher(key.toLowerCase(Locale.ROOT)).find();
            } catch (URISyntaxException e) {
                return false;
            }
        });
    }

    @Override
    public boolean isTemporary(String url) {
        return false;
    }

    @Override
    public String getApiName() {
        return "Jamendo";
    }

    @Override
    public Optional<Component> getBrandText(String url) {
        return Optional.of(BRAND);
    }
}
