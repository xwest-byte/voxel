package com.voxelstrike;

import com.voxelstrike.entity.MissileEntity;
import com.voxelstrike.entity.MissileType;
import com.voxelstrike.entity.VehicleEntity;
import com.voxelstrike.entity.VehicleType;
import com.voxelstrike.item.TabletItem;
import com.voxelstrike.item.VehicleItem;
import com.voxelstrike.item.WeaponItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

public final class ModRegistry {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VoxelStrike.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, VoxelStrike.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VoxelStrike.MODID);

    public static final Map<MissileType, RegistryObject<EntityType<MissileEntity>>> MISSILES = new EnumMap<>(MissileType.class);
    public static final Map<MissileType, RegistryObject<Item>> MISSILE_ITEMS = new EnumMap<>(MissileType.class);
    public static final Map<VehicleType, RegistryObject<EntityType<VehicleEntity>>> VEHICLES = new EnumMap<>(VehicleType.class);
    public static final Map<VehicleType, RegistryObject<Item>> VEHICLE_ITEMS = new EnumMap<>(VehicleType.class);

    public static final RegistryObject<Item> TABLET = ITEMS.register("tablet", TabletItem::new);

    static {
        for (MissileType t : MissileType.values()) {
            MISSILES.put(t, ENTITIES.<EntityType<MissileEntity>>register(t.id, () ->
                    EntityType.Builder.<MissileEntity>of((et, lv) -> new MissileEntity(et, lv, t), MobCategory.MISC)
                            .sized(t.width, t.height)
                            .clientTrackingRange(t.trackingRange())
                            .updateInterval(1)
                            .fireImmune()
                            .noSave()
                            .build(VoxelStrike.MODID + ":" + t.id)));
            if (t.item) {
                MISSILE_ITEMS.put(t, ITEMS.<Item>register(t.id, () -> new WeaponItem(t)));
            }
        }
        for (VehicleType v : VehicleType.values()) {
            VEHICLES.put(v, ENTITIES.<EntityType<VehicleEntity>>register(v.id, () ->
                    EntityType.Builder.<VehicleEntity>of((et, lv) -> new VehicleEntity(et, lv, v), MobCategory.MISC)
                            .sized(v.width, v.height)
                            .clientTrackingRange(10)
                            .updateInterval(1)
                            .build(VoxelStrike.MODID + ":" + v.id)));
            VEHICLE_ITEMS.put(v, ITEMS.<Item>register(v.id, () -> new VehicleItem(v)));
        }
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.voxelstrike"))
            .icon(() -> new ItemStack(MISSILE_ITEMS.get(MissileType.GERAN_2).get()))
            .displayItems((params, out) -> {
                MISSILE_ITEMS.values().forEach(o -> out.accept(o.get()));
                VEHICLE_ITEMS.values().forEach(o -> out.accept(o.get()));
                out.accept(TABLET.get());
            })
            .build());

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
    }

    private ModRegistry() {}
}
