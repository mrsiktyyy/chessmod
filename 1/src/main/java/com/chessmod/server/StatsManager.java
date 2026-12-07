package com.chessmod.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Loads/saves player profiles to config/chessmod/players.json and applies ELO.
 * Keyed by player UUID string.
 */
public final class StatsManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TYPE = new TypeToken<Map<String, PlayerProfile>>() { }.getType();
    private static final Map<String, PlayerProfile> MAP = new HashMap<>();
    private static boolean loaded = false;
    private static int kFactor = 32;

    private StatsManager() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("chessmod").resolve("players.json");
    }

    public static void load() {
        MAP.clear();
        Path p = file();
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                Map<String, PlayerProfile> data = GSON.fromJson(r, TYPE);
                if (data != null) MAP.putAll(data);
            } catch (Exception e) {
                System.err.println("[chessmod] Failed to load stats: " + e.getMessage());
            }
        }
        loaded = true;
    }

    public static void save() {
        try {
            Path p = file();
            Files.createDirectories(p.getParent());
            try (Writer w = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
                GSON.toJson(MAP, TYPE, w);
            }
        } catch (Exception e) {
            System.err.println("[chessmod] Failed to save stats: " + e.getMessage());
        }
    }

    private static void ensureLoaded() {
        if (!loaded) load();
    }

    public static PlayerProfile getOrCreate(UUID uuid, String name) {
        ensureLoaded();
        PlayerProfile prof = MAP.computeIfAbsent(uuid.toString(), k -> new PlayerProfile());
        if (name != null && !name.isEmpty() && !name.equals(prof.name)) {
            prof.name = name;
        }
        return prof;
    }

    public static PlayerProfile get(UUID uuid) {
        ensureLoaded();
        return MAP.get(uuid.toString());
    }

    /** Applies ELO + win/loss accounting for a finished game. result = white_win|black_win|draw. */
    public static void applyResult(UUID white, String whiteName, UUID black, String blackName, String result) {
        PlayerProfile w = getOrCreate(white, whiteName);
        PlayerProfile b = getOrCreate(black, blackName);

        double expectedWhite = 1.0 / (1.0 + Math.pow(10.0, (b.rating - w.rating) / 400.0));
        double scoreWhite;
        if ("white_win".equals(result)) scoreWhite = 1.0;
        else if ("black_win".equals(result)) scoreWhite = 0.0;
        else scoreWhite = 0.5;

        int newWhite = (int) Math.round(w.rating + kFactor * (scoreWhite - expectedWhite));
        int newBlack = (int) Math.round(b.rating + kFactor * ((1.0 - scoreWhite) - (1.0 - expectedWhite)));
        w.rating = Math.max(100, newWhite);
        b.rating = Math.max(100, newBlack);

        if (scoreWhite == 1.0) { w.recordWin(); b.recordLoss(); }
        else if (scoreWhite == 0.0) { w.recordLoss(); b.recordWin(); }
        else { w.recordDraw(); b.recordDraw(); }

        save();
    }
}
