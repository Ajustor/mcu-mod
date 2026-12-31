package com.mcumod.phases.phase3.morag;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Those one meets on Morag. Ids are frozen. None appears by itself. */
public final class MoragEntities {

	public static final EntityType<Korath> KORATH = register("korath",
			EntityType.Builder.<Korath>of(Korath::new, MobCategory.MONSTER).sized(0.65f, 2.05f).eyeHeight(1.78f).clientTrackingRange(12).fireImmune().notInPeaceful());
	public static final EntityType<Sakaaran> SAKAARAN = register("sakaaran",
			EntityType.Builder.<Sakaaran>of(Sakaaran::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).notInPeaceful());

	private MoragEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(KORATH, Korath.attributes());
		FabricDefaultAttributeRegistry.register(SAKAARAN, Sakaaran.attributes());
	}
}
