package com.mcumod.phases.hawkeye;

import com.mcumod.McuMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The bow of Hawkeye and its arrows, see {@link Hawkeye}; the man himself is {@link com.mcumod.phases.story.entity.Barton}. */
public final class HawkeyeModule {

	/** Neither is ever saved: gone in a moment. */
	public static final EntityType<HawkArrow> ARROW = register("hawk_arrow",
			EntityType.Builder.<HawkArrow>of(HawkArrow::new, MobCategory.MISC).sized(0.4f, 0.4f).eyeHeight(0.13f).clientTrackingRange(8).updateInterval(1).noSave());
	public static final EntityType<Clay> CLAY = register("clay_target",
			EntityType.Builder.<Clay>of(Clay::new, MobCategory.MISC).sized(0.9f, 0.9f).clientTrackingRange(8).updateInterval(1).noSave());

	private HawkeyeModule() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void register() {
		HawkeyeItems.bootstrap();
		Hawkeye.register();
	}
}
