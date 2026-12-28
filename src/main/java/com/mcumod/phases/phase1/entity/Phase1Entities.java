package com.mcumod.phases.phase1.entity;

import com.mcumod.McuMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Phase 1 entity types. Ids are frozen. */
public final class Phase1Entities {

	public static final EntityType<ThrownShield> THROWN_SHIELD =
			projectile("thrown_vibranium_shield", ThrownShield::new, 0.7f, 0.25f);
	public static final EntityType<ThrownMjolnir> THROWN_MJOLNIR =
			projectile("thrown_mjolnir", ThrownMjolnir::new, 0.5f, 0.5f);
	public static final EntityType<MicroMissile> MICRO_MISSILE =
			projectile("micro_missile", MicroMissile::new, 0.25f, 0.25f);

	public static final EntityType<HeavyMissile> HEAVY_MISSILE =
			projectile("heavy_missile", HeavyMissile::new, 0.35f, 0.35f);

	public static final EntityType<HulkRock> HULK_ROCK =
			projectile("hulk_rock", HulkRock::new, 1f, 1f);

	public static final EntityType<HoldTheLine> HOLD_THE_LINE = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("hold_the_line"),
			EntityType.Builder.<HoldTheLine>of(HoldTheLine::new, MobCategory.MISC).sized(1f, 3f).fireImmune().noSave()
					.clientTrackingRange(6).updateInterval(20).build(key("hold_the_line")));

	public static final EntityType<RestingMjolnir> RESTING_MJOLNIR = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("resting_mjolnir"),
			EntityType.Builder.of(RestingMjolnir::new, MobCategory.MISC).sized(0.6f, 0.95f).fireImmune()
					.clientTrackingRange(8).updateInterval(2).build(key("resting_mjolnir")));

	private static ResourceKey<EntityType<?>> key(String name) {
		return ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
	}

	private Phase1Entities() {
	}

	private static <T extends Entity> EntityType<T> projectile(String name, EntityType.EntityFactory<T> factory, float width, float height) {
		ResourceKey<EntityType<?>> key = key(name);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
				EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height)
						.clientTrackingRange(6).updateInterval(2).build(key));
	}

	public static void bootstrap() {
	}
}
