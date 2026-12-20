package com.voxelstrike.entity;

import com.voxelstrike.VSConfig;

public enum MissileType {
    //            id            kind           speed  alt   power  hp   w     h     len    range fire   apex  warheads item
    GERAN_2("geran_2",     Kind.DRONE,     1.2,  14,  4.5F,  12, 0.9F, 0.5F, 3.0F, 250, false, 0.0,  0, true),
    GERAN_3("geran_3",     Kind.DRONE,     2.2,  20,  5.0F,  14, 0.9F, 0.6F, 3.4F, 350, false, 0.0,  0, true),
    GERAN_5("geran_5",     Kind.DRONE,     2.6,  26,  7.0F,  24, 1.1F, 0.8F, 4.4F, 450, false, 0.0,  0, true),
    GERBERA("gerbera",     Kind.DRONE,     1.0,  12,  1.5F,   6, 0.8F, 0.4F, 2.0F, 250, false, 0.0,  0, true),
    FP_1("fp_1",           Kind.DRONE,     1.2,  14,  4.5F,  12, 0.9F, 0.5F, 3.0F, 250, false, 0.0,  0, true),
    FP_2("fp_2",           Kind.DRONE,     1.8,  18,  6.0F,  16, 1.0F, 0.6F, 4.2F, 350, false, 0.0,  0, true),
    FP_5("fp_5",           Kind.CRUISE,    3.2,  24, 14.0F,  60, 1.2F, 0.9F, 8.0F, 500, false, 0.0,  0, true),
    S8000("s8000",         Kind.CRUISE,    2.8,  20,  9.0F,  30, 1.0F, 0.7F, 4.5F, 450, false, 0.0,  0, true),
    X_101("x_101",         Kind.CRUISE,    3.4,  18, 15.0F,  70, 1.2F, 0.9F, 7.0F, 600, false, 0.0,  0, true),
    X_22("x_22",           Kind.CRUISE,    4.5,  30, 20.0F,  90, 1.4F, 1.1F,10.0F, 500, false, 0.0,  0, true),
    ISKANDER("iskander",   Kind.BALLISTIC, 5.5,   0, 18.0F,   0, 1.2F, 1.2F, 7.0F, 400, true,  0.14, 0, true),
    SAPSAN("sapsan",       Kind.BALLISTIC, 5.0,   0, 16.0F,   0, 1.2F, 1.2F, 6.5F, 350, true,  0.20, 0, true),
    ORESHNIK("oreshnik",   Kind.BALLISTIC, 6.5,   0,  0.0F,   0, 1.6F, 1.6F,12.0F, 600, false, 0.30, 12, true),
    WARHEAD("warhead",     Kind.WARHEAD,   6.0,   0,  7.0F,   0, 0.6F, 0.6F, 2.5F,   0, true,  0.0,  0, false),
    GRAD_ROCKET("grad_rocket", Kind.ROCKET, 3.0,  0,  3.2F,   0, 0.4F, 0.4F, 2.0F,   0, false, 0.0,  0, false);

    public enum Kind { DRONE, CRUISE, BALLISTIC, WARHEAD, ROCKET }

    public final String id;
    public final Kind kind;
    public final double speed;      // блоков за тик
    public final double alt;        // высота полёта над рельефом
    public final float power;       // радиус взрыва
    public final float hp;          // 0 = нельзя сбить
    public final float width, height, length;
    public final int range;         // дальность по умолчанию без планшета
    public final boolean fire;
    public final double apex;       // доля дальности для апогея
    public final int warheads;
    public final boolean item;

    MissileType(String id, Kind kind, double speed, double alt, float power, float hp, float w, float h, float len,
                int range, boolean fire, double apex, int warheads, boolean item) {
        this.id = id; this.kind = kind; this.speed = speed; this.alt = alt; this.power = power; this.hp = hp;
        this.width = w; this.height = h; this.length = len; this.range = range; this.fire = fire;
        this.apex = apex; this.warheads = warheads; this.item = item;
    }

    public int trackingRange() {
        return switch (kind) {
            case DRONE -> 10;
            case CRUISE -> 14;
            case BALLISTIC -> 28;
            case WARHEAD -> 20;
            case ROCKET -> 12;
        };
    }

    public int maxLife() {
        return (int) (VSConfig.MAX_RANGE.get() * 1.6 / Math.max(0.5, speed)) + 200;
    }
}
