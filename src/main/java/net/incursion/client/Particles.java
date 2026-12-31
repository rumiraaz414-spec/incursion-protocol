package net.incursion.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Glowing animated motes; each kind has its own weight, size and lifetime. */
final class Particles extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float baseSize;
    private final float spin;

    Particles(String kind, SpriteSet sprites, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        this.sprites = sprites;
        xd = dx + (random.nextDouble() - 0.5) * 0.02;
        yd = dy + (random.nextDouble() - 0.5) * 0.02;
        zd = dz + (random.nextDouble() - 0.5) * 0.02;
        hasPhysics = false;
        friction = 0.92f;
        float size = 0.12f;
        int life = 24;
        switch (kind) {
            case "void_smoke" -> {
                size = 0.4f;
                life = 45;
                gravity = -0.01f;
            }
            case "prune_ember" -> {
                size = 0.1f;
                life = 34;
                gravity = -0.06f;
            }
            case "rift_shard" -> {
                size = 0.18f;
                gravity = 0.04f;
            }
            case "heart_glow" -> {
                size = 0.16f;
                life = 40;
                gravity = -0.02f;
            }
            case "timeline_thread" -> {
                size = 0.14f;
                life = 36;
            }
            case "antimatter_mote" -> size = 0.09f;
            default -> {
            }
        }
        baseSize = size * (0.7f + random.nextFloat() * 0.6f);
        quadSize = baseSize;
        lifetime = life / 2 + random.nextInt(life);
        spin = (random.nextFloat() - 0.5f) * 0.25f;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        oRoll = roll;
        roll += spin;
        if (!removed) {
            setSpriteFromAge(sprites);
            float left = 1f - (float) age / lifetime;
            alpha = Math.min(1f, left * 2);
            quadSize = baseSize * (0.5f + 0.5f * left);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partial) {
        return 0xF000F0;
    }
}
