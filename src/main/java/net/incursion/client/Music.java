package net.incursion.client;

import net.incursion.Content;
import net.incursion.IncursionMod;
import net.incursion.Realms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** Loops the original score for whichever world you are in. */
final class Music {
    private static SoundInstance playing;
    private static String current;
    private static int wait;

    private Music() {}

    static String wanted() {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        var dim = level.dimension();
        if (ClientState.severity() > 0.5f) return "incursion";
        if (dim.equals(Realms.VERDANT)) return "earth_verdant";
        if (dim.equals(Realms.ASHEN)) return "earth_ashen";
        if (dim.equals(Realms.FROST)) return "earth_frost";
        if (dim.location().getNamespace().equals(IncursionMod.ID)) return dim.location().getPath();
        return null;
    }

    static void tick() {
        String next = wanted();
        var sounds = Minecraft.getInstance().getSoundManager();
        if (next == null || !next.equals(current)) {
            if (playing != null) sounds.stop(playing);
            playing = null;
            current = next;
            wait = 0;
        }
        if (current == null || !Content.MUSIC.containsKey(current)) return;
        if (playing != null && (sounds.isActive(playing) || --wait > 0)) return;
        playing = new SimpleSoundInstance(Content.MUSIC.get(current).get().getLocation(), SoundSource.MUSIC, 0.8f, 1f,
                SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        sounds.play(playing);
        wait = 100;
    }
}
