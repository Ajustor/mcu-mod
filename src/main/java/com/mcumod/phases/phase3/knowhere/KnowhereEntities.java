package com.mcumod.phases.phase3.knowhere;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.crew.CrewMate;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Those one meets because of Knowhere. Ids are frozen. None appears by itself. */
public final class KnowhereEntities {

	public static final EntityType<KnowhereFolk> FOLK = register("knowhere_folk",
			EntityType.Builder.<KnowhereFolk>of(KnowhereFolk::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10));

	public static final EntityType<Outlaw> OUTLAW = register("outlaw", EntityType.Builder.<Outlaw>of(Outlaw::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10));

	public static final EntityType<CrewMate> CREW = register("crew", EntityType.Builder.<CrewMate>of(CrewMate::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10));

	private KnowhereEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	static void bootstrap() {
		FabricDefaultAttributeRegistry.register(OUTLAW, Outlaw.attributes());
		FabricDefaultAttributeRegistry.register(CREW, CrewMate.attributes());
		FabricDefaultAttributeRegistry.register(FOLK, KnowhereFolk.attributes());
	}
}
