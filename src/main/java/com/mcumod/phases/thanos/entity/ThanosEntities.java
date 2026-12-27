package com.mcumod.phases.thanos.entity;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types of the fight on Titan. Ids are frozen. None appears by itself. */
public final class ThanosEntities {

	public static final EntityType<Thanos> THANOS = register("thanos",
			EntityType.Builder.<Thanos>of(Thanos::new, MobCategory.MONSTER).sized(1.15f, 2.7f).eyeHeight(2.35f).clientTrackingRange(12).fireImmune().notInPeaceful());
	public static final EntityType<SoulDouble> DOUBLE = register("soul_double",
			EntityType.Builder.<SoulDouble>of(SoulDouble::new, MobCategory.MONSTER).sized(1f, 2.6f).eyeHeight(2.3f).clientTrackingRange(10).fireImmune().noSave().noSummon().notInPeaceful());
	/** Never saved: down before anybody could tell. */
	public static final EntityType<FallingMoon> FALLING_MOON = register("falling_moon",
			EntityType.Builder.<FallingMoon>of(FallingMoon::new, MobCategory.MISC).sized(2f, 2f).clientTrackingRange(10).updateInterval(1).fireImmune().noSave().noSummon());
	public static final EntityType<HurledBlade> HURLED_BLADE = register("hurled_blade",
			EntityType.Builder.<HurledBlade>of(HurledBlade::new, MobCategory.MISC).sized(1.6f, 0.4f).clientTrackingRange(8).updateInterval(1).fireImmune().noSave().noSummon());
	public static final EntityType<ThrownBlade> THROWN_BLADE = register("thrown_thanos_blade",
			EntityType.Builder.<ThrownBlade>of(ThrownBlade::new, MobCategory.MISC).sized(0.9f, 0.4f).clientTrackingRange(8).updateInterval(1).fireImmune());

	private ThanosEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(THANOS, Thanos.attributes());
		FabricDefaultAttributeRegistry.register(DOUBLE, SoulDouble.attributes());
	}
}
