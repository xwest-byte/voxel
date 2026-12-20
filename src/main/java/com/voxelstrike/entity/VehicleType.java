package com.voxelstrike.entity;

import net.minecraft.world.phys.Vec3;

public enum VehicleType {
    GRAD("grad_truck", 2.2F, 2.2F, 150F, 0.55, 0.012, 2.6F, 0.8F, 1, 5F, 60F,
            new Vec3(0, 18, -22), new Vec3(0, 34, -22),
            new Vec3[]{new Vec3(0.40, 0.72, 1.00), new Vec3(-0.40, 0.72, 1.00)}),
    MOG("mog_pickup", 2.0F, 1.9F, 100F, 0.95, 0.030, 3.4F, 1.0F, 2, -10F, 70F,
            new Vec3(0, 14, -20), new Vec3(0, 24, -20),
            new Vec3[]{new Vec3(0.45, 0.55, 0.35), new Vec3(-0.45, 0.55, 0.35), new Vec3(0, 0.78, -1.95)});

    public final String id;
    public final float width, height, hp;
    public final double maxSpeed, accel;
    public final float turn, scale;
    public final int gunnerSeat;
    public final float minElev, maxElev;
    public final Vec3 turretPivot, barrelPivot;   // в единицах модели (1/16 блока)
    public final Vec3[] seats;                    // в блоках, x = влево от курса

    VehicleType(String id, float w, float h, float hp, double maxSpeed, double accel, float turn, float scale,
                int gunnerSeat, float minElev, float maxElev, Vec3 tp, Vec3 bp, Vec3[] seats) {
        this.id = id; this.width = w; this.height = h; this.hp = hp; this.maxSpeed = maxSpeed; this.accel = accel;
        this.turn = turn; this.scale = scale; this.gunnerSeat = gunnerSeat; this.minElev = minElev;
        this.maxElev = maxElev; this.turretPivot = tp; this.barrelPivot = bp; this.seats = seats;
    }
}
