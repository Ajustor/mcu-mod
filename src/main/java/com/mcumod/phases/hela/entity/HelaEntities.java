package com.mcumod.phases.hela.entity;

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

/** Entity types of the fourth act in Asgard. Ids are frozen. None appears by itself. */
public final class HelaEntities {

	/** All who march for her but Fenris. */
	public static final TagKey<EntityType<?>> DEAD = TagKey.create(Registries.ENTITY_TYPE, McuMod.id("hela_dead"));

	public static final EntityType<DeadOne> DEAD_WARRIOR = dead("dead_warrior", DeadOne.Kind.WARRIOR);
	public static final EntityType<DeadOne> DEAD_ARCHER = dead("dead_archer", DeadOne.Kind.ARCHER);
	public static final EntityType<Fenris> FENRIS = register("fenris",
			EntityType.Builder.<Fenris>of(Fenris::new, MobCategory.MONSTER).sized(1.7f, 2.5f).eyeHeight(2.1f).clientTrackingRange(12).fireImmune().notInPeaceful());
	public static final EntityType<Hela> HELA = register("hela",
			EntityType.Builder.<Hela>of(Hela::new, MobCategory.MONSTER).sized(0.65f, 2.05f).eyeHeight(1.82f).clientTrackingRange(12).fireImmune().notInPeaceful());
	/** Never saved: gone before anybody could tell. */
	public static final EntityType<HelaBlade> GROUND_BLADE = register("ground_blade",
			EntityType.Builder.<HelaBlade>of(HelaBlade::new, MobCategory.MISC).sized(0.8f, 2f).clientTrackingRange(8).updateInterval(20).fireImmune().noSave().noSummon());
	public static final EntityType<FlyingBlade> THROWN_BLADE = flying("thrown_blade");
	public static final EntityType<FlyingBlade> DEAD_ARROW = flying("dead_arrow");

	private HelaEntities() {
	}

	private static EntityType<DeadOne> dead(String name, DeadOne.Kind kind) {
		EntityType<DeadOne> type = register(name, EntityType.Builder.<DeadOne>of((t, level) -> new DeadOne(t, level, kind), MobCategory.MONSTER)
				.sized(0.65f, 2f).eyeHeight(1.74f).clientTrackingRange(10).fireImmune().notInPeaceful());
		FabricDefaultAttributeRegistry.register(type, kind.attributes());
		return type;
	}

	private static EntityType<FlyingBlade> flying(String name) {
		return register(name, EntityType.Builder.<FlyingBlade>of(FlyingBlade::new, MobCategory.MISC).sized(0.35f, 0.35f).clientTrackingRange(6).updateInterval(1).fireImmune().noSave().noSummon());
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(FENRIS, Fenris.attributes());
		FabricDefaultAttributeRegistry.register(HELA, Hela.attributes());
	}
}
