package net.incursion;

/** Every creature that shares the Beast class: stats, body plan and behaviour flags. */
public enum BeastKind {
    //    hp  speed dmg armor width height body               scale passive flies ranged blinks boss variant eggColors
    HUNTER(40, .33, 5, 8, .6f, 1.95f, Body.HUMANOID, 1.0f, false, false, true, false, false, false, 0x2E3A42, 0xD8A34A),
    ENFORCER(60, .27, 8, 14, .7f, 2.15f, Body.HUMANOID, 1.12f, false, false, false, false, false, false, 0x1F2B33, 0x3FE0C5),
    JUDGE(220, .28, 9, 12, .8f, 2.5f, Body.HUMANOID, 1.3f, false, false, true, true, true, false, 0x3B1F5E, 0xF0C75E),
    CLERK(20, .25, 1, 0, .6f, 1.95f, Body.HUMANOID, 1.0f, true, false, false, false, false, false, 0x8A6A48, 0xE8DCC0),
    SCAVENGER(26, .3, 4, 2, .6f, 1.95f, Body.HUMANOID, 0.95f, false, false, false, false, false, false, 0x6E5A3C, 0x2B2B2B),
    REVENANT(70, .34, 7, 6, .6f, 1.95f, Body.HUMANOID, 1.05f, false, false, false, true, false, true, 0x14101C, 0x9B4DFF),
    RIFT_STALKER(45, .36, 7, 2, .7f, 2.2f, Body.HUMANOID, 1.15f, false, false, false, true, false, false, 0x10061C, 0xFF2448),
    VOID_WRAITH(30, .28, 5, 0, .8f, 1.6f, Body.FLOATER, 1.0f, false, true, false, false, false, false, 0x2A1248, 0xB76CFF),
    SURVEILLANCE_DRONE(18, .35, 3, 4, .7f, .7f, Body.FLOATER, 0.6f, false, true, true, false, false, false, 0x9AA3AD, 0x3FE0C5),
    ANOMALY(50, .22, 6, 0, 1.2f, 1.6f, Body.FLOATER, 1.4f, false, true, true, true, false, false, 0xFF2448, 0x45F0FF),
    PRIMAL_RAPTOR(32, .38, 6, 2, .9f, 1.4f, Body.QUADRUPED, 1.0f, false, false, false, false, false, false, 0x4E6B2A, 0xD8C35A),
    TEMPORAL_HOUND(28, .4, 5, 2, .8f, 1.0f, Body.QUADRUPED, 0.75f, false, false, false, true, false, false, 0x1F5B63, 0xFFB040),
    BRONTOTH(120, .2, 10, 6, 2.2f, 2.6f, Body.QUADRUPED, 2.0f, true, false, false, false, false, false, 0x6B5B73, 0xC9B8A0),
    CHRONO_GOLEM(160, .22, 14, 16, 1.6f, 2.8f, Body.GOLEM, 1.0f, false, false, false, false, false, false, 0x5A4A30, 0x45F0FF),
    CITADEL_WARDEN(400, .26, 16, 18, 1.8f, 3.3f, Body.GOLEM, 1.2f, false, false, true, false, true, false, 0x20162E, 0xF0C75E);

    public enum Body { HUMANOID, QUADRUPED, FLOATER, GOLEM }

    public final double health, speed, damage, armor;
    public final float width, height, scale;
    public final Body body;
    public final boolean passive, flies, ranged, blinks, boss, variant;
    public final int primary, secondary;

    BeastKind(double health, double speed, double damage, double armor, float width, float height, Body body, float scale,
              boolean passive, boolean flies, boolean ranged, boolean blinks, boolean boss, boolean variant, int primary, int secondary) {
        this.health = health;
        this.speed = speed;
        this.damage = damage;
        this.armor = armor;
        this.width = width;
        this.height = height;
        this.body = body;
        this.scale = scale;
        this.passive = passive;
        this.flies = flies;
        this.ranged = ranged;
        this.blinks = blinks;
        this.boss = boss;
        this.variant = variant;
        this.primary = primary;
        this.secondary = secondary;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
