package com.mcumod.phases.ultron.entity;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types of the third act. Ids are frozen. None appears by itself. */
public final class UltronEntities {

	public static final TagKey<EntityType<?>> DRONES = TagKey.create(Registries.ENTITY_TYPE, McuMod.id("ultron_drones"));

	public static final EntityType<UltronDrone> ULTRON_SENTINEL = drone("ultron_sentinel", UltronDrone.Kind.SENTINEL, 0.65f, 2f);
	public static final EntityType<UltronDrone> ULTRON_STRIKER = drone("ultron_striker", UltronDrone.Kind.STRIKER, 0.65f, 1.8f);
	public static final EntityType<UltronDrone> ULTRON_CARRIER = drone("ultron_carrier", UltronDrone.Kind.CARRIER, 2.2f, 1.4f);
	public static final EntityType<Ultron> ULTRON = register("ultron",
			EntityType.Builder.<Ultron>of(Ultron::new, MobCategory.MONSTER).sized(0.8f, 2.35f).eyeHeight(2.05f).clientTrackingRange(12).fireImmune().notInPeaceful());
	/** Never saved: gone before anybody could tell. */
	public static final EntityType<Debris> ULTRON_DEBRIS = register("ultron_debris",
			EntityType.Builder.<Debris>of(Debris::new, MobCategory.MISC).sized(0.9f, 0.9f).clientTrackingRange(8).updateInterval(1).fireImmune().noSave().noSummon());

	private UltronEntities() {
	}

	private static EntityType<UltronDrone> drone(String name, UltronDrone.Kind kind, float width, float height) {
		EntityType<UltronDrone> type = register(name, EntityType.Builder.<UltronDrone>of((t, level) -> new UltronDrone(t, level, kind), MobCategory.MONSTER)
				.sized(width, height).eyeHeight(height * 0.88f).clientTrackingRange(12).fireImmune().notInPeaceful());
		FabricDefaultAttributeRegistry.register(type, kind.attributes());
		return type;
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(ULTRON, Ultron.attributes());
	}
}
