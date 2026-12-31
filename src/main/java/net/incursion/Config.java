package net.incursion;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Settings in config/incursion.properties. */
public final class Config {
    public static int countdownMinutes = 30;
    public static int cannonReadyAfterMinutes = 25;
    public static int autoStartMinutes = 90;
    public static int divergeMinutes = 10;
    public static int branchesForIncursion = 3;

    private Config() {}

    public static void load() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("incursion.properties");
        Properties p = new Properties();
        try {
            if (Files.exists(file)) {
                try (Reader in = Files.newBufferedReader(file)) {
                    p.load(in);
                }
            }
            countdownMinutes = Math.max(1, number(p, "countdownMinutes", countdownMinutes));
            cannonReadyAfterMinutes = Math.min(countdownMinutes - 1, Math.max(0, number(p, "cannonReadyAfterMinutes", cannonReadyAfterMinutes)));
            autoStartMinutes = Math.max(0, number(p, "autoStartMinutes", autoStartMinutes));
            divergeMinutes = Math.max(1, number(p, "divergeMinutes", divergeMinutes));
            branchesForIncursion = Math.max(1, number(p, "branchesForIncursion", branchesForIncursion));
            p.setProperty("divergeMinutes", "" + divergeMinutes);
            p.setProperty("branchesForIncursion", "" + branchesForIncursion);
            p.setProperty("countdownMinutes", "" + countdownMinutes);
            p.setProperty("cannonReadyAfterMinutes", "" + cannonReadyAfterMinutes);
            p.setProperty("autoStartMinutes", "" + autoStartMinutes);
            try (Writer out = Files.newBufferedWriter(file)) {
                p.store(out, "Incursion Protocol");
            }
        } catch (IOException ignored) {
            // defaults stay in effect
        }
    }

    private static int number(Properties p, String key, int fallback) {
        try {
            return Integer.parseInt(p.getProperty(key, "" + fallback).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
