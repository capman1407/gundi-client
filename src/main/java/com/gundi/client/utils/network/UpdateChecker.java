package com.gundi.client.utils.network;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gundi.client.GundiClient;
import com.gundi.client.systems.config.Config;
import com.gundi.client.utils.PostInit;
import com.gundi.client.utils.misc.Version;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Asks GitHub once per game start, off the main thread, whether a newer Gundi Client release is out. The request is a
 * plain GET of the public releases list: no version, account or other details are sent. Offline or on any error it
 * stays silent. Turned off with Client settings → check-for-updates.
 */
public final class UpdateChecker {
    /** The GitHub repository ({@code owner/name}) releases are published to. */
    public static final String REPO = "capman1407/gundi-client";
    // For testing, -Dgundi.updateRepo=owner/name checks another repository (./gradlew runClient -PupdateRepo=owner/name).
    private static final URI RELEASES = URI.create("https://api.github.com/repos/" + System.getProperty("gundi.updateRepo", REPO) + "/releases?per_page=20");
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /** A newer release: its version and its page on GitHub. */
    public record Release(Version version, String url) {}

    private static volatile Release available;
    private static boolean started;

    private UpdateChecker() {}

    @PostInit
    public static void init() {
        check();
    }

    /** Starts the check if it's turned on and hasn't run this session. */
    public static void check() {
        if (started || !Config.get().checkForUpdates.get()) return;
        started = true;
        GundiExecutor.execute(UpdateChecker::fetch);
    }

    /** The newest release if it's newer than this one (and checking is on), otherwise null. */
    public static Release available() {
        return Config.get().checkForUpdates.get() ? available : null;
    }

    private static void fetch() {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpRequest request = HttpRequest.newBuilder(RELEASES)
                .timeout(TIMEOUT)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Gundi-Client") // GitHub refuses requests without one
                .GET()
                .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return;

            // Every published release counts, pre-releases too; drafts and tags that aren't versions don't.
            Release newest = null;
            for (JsonElement element : JsonParser.parseString(response.body()).getAsJsonArray()) {
                JsonObject release = element.getAsJsonObject();
                if (release.has("draft") && release.get("draft").getAsBoolean()) continue;

                Version version = Version.tryParse(release.get("tag_name").getAsString());
                if (version == null) continue;
                if (newest == null || version.isHigherThan(newest.version())) newest = new Release(version, release.get("html_url").getAsString());
            }

            if (newest != null && newest.version().isHigherThan(GundiClient.VERSION)) available = newest;
        } catch (Exception ignored) {
            // Offline, GitHub down or rate-limited, or an odd answer: no notice.
        }
    }
}
