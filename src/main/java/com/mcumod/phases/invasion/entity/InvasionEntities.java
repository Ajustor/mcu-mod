package com.mcumod.phases.invasion.entity;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;

/** Entity types of the invasion. Ids are frozen. None appears by itself: a hole in the sky lets them in. */
public final class InvasionEntities {

	public static final TagKey<EntityType<?>> CHITAURI = TagKey.create(Registries.ENTITY_TYPE, McuMod.id("chitauri"));

	public static final EntityType<Chitauri> CHITAURI_SOLDIER = chitauri("chitauri_soldier", false);
	public static final EntityType<Chitauri> CHITAURI_LANCER = chitauri("chitauri_lancer", true);
	public static final EntityType<Chariot> CHITAURI_CHARIOT = register("chitauri_chariot",
			EntityType.Builder.<Chariot>of(Chariot::new, MobCategory.MONSTER).sized(2.8f, 1.8f).eyeHeight(1.3f).clientTrackingRange(16).updateInterval(1).fireImmune().notInPeaceful());
	public static final EntityType<Leviathan> LEVIATHAN = register("leviathan",
			EntityType.Builder.<Leviathan>of(Leviathan::new, MobCategory.MONSTER).sized(5f, 4f).eyeHeight(2f).clientTrackingRange(20).updateInterval(1).fireImmune().notInPeaceful());
	public static final EntityType<LeviathanPart> LEVIATHAN_PART = register("leviathan_part",
			EntityType.Builder.<LeviathanPart>of(LeviathanPart::new, MobCategory.MISC).sized(5f, 4f).eyeHeight(2f).clientTrackingRange(10).updateInterval(1).fireImmune().noSave().noSummon().noLootTable());

	private InvasionEntities() {
	}

	private static EntityType<Chitauri> chitauri(String name, boolean lancer) {
		EntityType<Chitauri> type = register(name, EntityType.Builder.<Chitauri>of((t, level) -> new Chitauri(t, level, lancer), MobCategory.MONSTER)
				.sized(0.65f, 2f).eyeHeight(1.78f).clientTrackingRange(12).notInPeaceful());
		FabricDefaultAttributeRegistry.register(type, Chitauri.attributes(lancer));
		return type;
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(CHITAURI_CHARIOT, Chariot.attributes());
		FabricDefaultAttributeRegistry.register(LEVIATHAN, Leviathan.attributes());
		FabricDefaultAttributeRegistry.register(LEVIATHAN_PART, LivingEntity.createLivingAttributes());
	}
}
