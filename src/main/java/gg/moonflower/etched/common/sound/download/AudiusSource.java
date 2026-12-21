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
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Plays tracks, playlists and albums from <a href="https://audius.co">Audius</a> through its public API.
 */
public class AudiusSource implements SoundDownloadSource {

    private static final String API = "https://api.audius.co/v1";
    private static final String APP_NAME = "etched";
    private static final Component BRAND = Component.translatable("sound_source." + Etched.MOD_ID + ".audius").withStyle(style -> style.withColor(TextColor.fromRgb(0xCC0FE0)));

    private final Map<String, Boolean> validCache = new WeakHashMap<>();

    private JsonObject get(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException {
        if (progressListener != null) {
            progressListener.progressStartRequest(Component.translatable("sound_source." + Etched.MOD_ID + ".requesting", this.getApiName()));
        }

        HttpURLConnection connection;
        try {
            connection = (HttpURLConnection) new URI(url).toURL().openConnection(proxy);
        } catch (URISyntaxException e) {
            throw new IOException(e);
        }
        connection.setInstanceFollowRedirects(true);
        SoundDownloadSource.getDownloadHeaders().forEach(connection::setRequestProperty);
        connection.setRequestProperty("Accept", "application/json");

        int response = connection.getResponseCode();
        if (response == 404) {
            throw new IOException("Could not find this on Audius");
        }
        if (response != 200) {
            throw new IOException(response + " " + connection.getResponseMessage());
        }

        try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    /**
     * Resolves an audius.co link to the track or playlist it points to.
     */
    private <T> T resolve(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy, SourceRequest<T> function) throws IOException, URISyntaxException, JsonParseException {
        JsonObject response = this.get(API + "/resolve?url=" + URLEncoder.encode(url, StandardCharsets.UTF_8) + "&app_name=" + APP_NAME, progressListener, proxy);
        JsonElement data = response.get("data");
        if (data != null && data.isJsonArray()) { // Playlists and albums are returned as an array
            JsonArray array = data.getAsJsonArray();
            if (array.isEmpty()) {
                throw new IOException("Could not find this on Audius");
            }
            data = array.get(0);
        }
        if (data == null || !data.isJsonObject()) {
            throw new IOException("Unexpected response from Audius");
        }

        JsonObject json = data.getAsJsonObject();
        if (!json.has("playlist_name") && !json.has("title")) {
            throw new IOException("URL is not a track, playlist or album");
        }
        return function.process(json);
    }

    private static boolean isPlaylist(JsonObject json) {
        return json.has("playlist_name");
    }

    private static boolean isStreamable(JsonObject track) {
        if (!GsonHelper.getAsBoolean(track, "is_streamable", true) || GsonHelper.getAsBoolean(track, "is_delete", false)) {
            return false;
        }
        JsonObject access = GsonHelper.getAsJsonObject(track, "access", null);
        return access == null || GsonHelper.getAsBoolean(access, "stream", true);
    }

    private static URL getStreamUrl(JsonObject track) throws IOException, URISyntaxException {
        String id = GsonHelper.getAsString(track, "id");
        return new URI(API + "/tracks/" + URLEncoder.encode(id, StandardCharsets.UTF_8) + "/stream?app_name=" + APP_NAME).toURL();
    }

    private static String getArtist(JsonObject json) {
        JsonObject user = GsonHelper.getAsJsonObject(json, "user", null);
        if (user == null) {
            return "Unknown";
        }
        return GsonHelper.getAsString(user, "name", GsonHelper.getAsString(user, "handle", "Unknown"));
    }

    private static String getPermalink(JsonObject json, String fallback) {
        String permalink = GsonHelper.getAsString(json, "permalink", null);
        return permalink != null ? "https://audius.co" + permalink : fallback;
    }

    private static List<JsonObject> getTracks(JsonObject playlist) {
        JsonArray tracksJson = GsonHelper.getAsJsonArray(playlist, "tracks", new JsonArray());
        List<JsonObject> tracks = new ArrayList<>(tracksJson.size());
        for (JsonElement element : tracksJson) {
            if (element.isJsonObject() && isStreamable(element.getAsJsonObject())) {
                tracks.add(element.getAsJsonObject());
            }
        }
        return tracks;
    }

    @Override
    public Collection<URL> resolveUrl(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException, URISyntaxException, JsonParseException {
        return this.resolve(url, progressListener, proxy, json -> {
            if (progressListener != null) {
                progressListener.progressStartRequest(RESOLVING_TRACKS);
            }

            if (isPlaylist(json)) {
                List<URL> urls = new ArrayList<>();
                for (JsonObject track : getTracks(json)) {
                    urls.add(getStreamUrl(track));
                }
                return urls;
            }

            if (!isStreamable(json)) {
                throw new IOException("This Audius track can not be streamed");
            }
            return Collections.singletonList(getStreamUrl(json));
        });
    }

    @Override
    public Collection<TrackData> resolveTracks(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException, URISyntaxException, JsonParseException {
        return this.resolve(url, progressListener, proxy, json -> {
            String artist = getArtist(json);
            if (isPlaylist(json)) {
                List<JsonObject> tracksJson = getTracks(json);
                if (tracksJson.isEmpty()) {
                    throw new IOException("This Audius playlist has no tracks that can be streamed");
                }

                List<TrackData> tracks = new ArrayList<>(tracksJson.size() + 1);
                tracks.add(new TrackData(url, artist, Component.literal(GsonHelper.getAsString(json, "playlist_name"))));
                for (JsonObject track : tracksJson) {
                    tracks.add(new TrackData(getPermalink(track, url), getArtist(track), Component.literal(GsonHelper.getAsString(track, "title"))));
                }
                return tracks;
            }

            if (!isStreamable(json)) {
                throw new IOException("This Audius track can not be streamed");
            }
            return Collections.singletonList(new TrackData(url, artist, Component.literal(GsonHelper.getAsString(json, "title"))));
        });
    }

    @Override
    public Optional<String> resolveAlbumCover(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy, ResourceManager resourceManager) throws IOException, URISyntaxException, JsonParseException {
        return this.resolve(url, progressListener, proxy, json -> {
            JsonObject artwork = GsonHelper.getAsJsonObject(json, "artwork", null);
            if (artwork == null) {
                return Optional.empty();
            }
            for (String size : new String[]{"480x480", "1000x1000", "150x150"}) {
                String cover = GsonHelper.getAsString(artwork, size, null);
                if (cover != null) {
                    return Optional.of(cover);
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
                return host != null && (host.equals("audius.co") || host.endsWith(".audius.co"));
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
        return "Audius";
    }

    @Override
    public Optional<Component> getBrandText(String url) {
        return Optional.of(BRAND);
    }
}
