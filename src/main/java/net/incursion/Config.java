package net.incursion;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Settings stored in config/incursion.properties. */
public final class Config {
    public static int countdownMinutes = 30;
    public static int cannonReadyAfterMinutes = 25;
    /** Minutes of play between natural incursions. 0 turns them off. */
    public static int autoStartMinutes = 90;
    public static boolean particles = true;

    private Config() {}

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("incursion.properties");
        Properties p = new Properties();
        try {
            if (Files.exists(file)) {
                try (Reader in = Files.newBufferedReader(file)) {
                    p.load(in);
                }
            }
            countdownMinutes = Math.max(1, number(p, "countdownMinutes", countdownMinutes));
            cannonReadyAfterMinutes = Math.min(countdownMinutes - 1,
                    Math.max(0, number(p, "cannonReadyAfterMinutes", cannonReadyAfterMinutes)));
            autoStartMinutes = Math.max(0, number(p, "autoStartMinutes", autoStartMinutes));
            particles = Boolean.parseBoolean(p.getProperty("particles", "true"));
            p.setProperty("countdownMinutes", Integer.toString(countdownMinutes));
            p.setProperty("cannonReadyAfterMinutes", Integer.toString(cannonReadyAfterMinutes));
            p.setProperty("autoStartMinutes", Integer.toString(autoStartMinutes));
            p.setProperty("particles", Boolean.toString(particles));
            try (Writer out = Files.newBufferedWriter(file)) {
                p.store(out, "Incursion Protocol");
            }
        } catch (IOException e) {
            IncursionMod.LOGGER.warn("Could not read or write {}", file, e);
        }
    }

    private static int number(Properties p, String key, int fallback) {
        try {
            return Integer.parseInt(p.getProperty(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
