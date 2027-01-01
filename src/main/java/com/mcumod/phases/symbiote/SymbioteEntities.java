package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class SymbioteEntities {

	public static final EntityType<SymbioteMass> MASS = register("symbiote_mass", EntityType.Builder.of(SymbioteMass::new, MobCategory.MISC).sized(0.7f, 0.5f).eyeHeight(0.3f).clientTrackingRange(8).noLootTable());
	/** Never saved: he comes out of somebody, and goes when nobody is left. */
	public static final EntityType<Carnage> CARNAGE = register("carnage", EntityType.Builder.of(Carnage::new, MobCategory.MONSTER).sized(0.65f, 2).eyeHeight(1.78f).clientTrackingRange(10).noLootTable().notInPeaceful().noSave());

	private SymbioteEntities() {
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> what) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, what.build(key));
	}

	static void register() {
		FabricDefaultAttributeRegistry.register(MASS, SymbioteMass.attributes());
		FabricDefaultAttributeRegistry.register(CARNAGE, Carnage.attributes());
	}
}
