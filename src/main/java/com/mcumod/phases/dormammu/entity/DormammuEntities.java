package com.mcumod.phases.dormammu.entity;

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

/** Entity types of the fourth act, on the side of the Sanctum. Ids are frozen. None appears by itself. */
public final class DormammuEntities {

	public static final TagKey<EntityType<?>> ZEALOTS = TagKey.create(Registries.ENTITY_TYPE, McuMod.id("zealots"));

	public static final EntityType<Zealot> ZEALOT = zealot("zealot", false);
	/** Keeps away, and throws. */
	public static final EntityType<Zealot> ADEPT = zealot("zealot_adept", true);
	public static final EntityType<Kaecilius> KAECILIUS = register("kaecilius",
			EntityType.Builder.<Kaecilius>of(Kaecilius::new, MobCategory.MONSTER).sized(0.65f, 1.98f).eyeHeight(1.74f).clientTrackingRange(12).notInPeaceful());

	/** Never saved: the breach puts them back. */
	public static final EntityType<DarkAnchor> ANCHOR = register("dark_anchor",
			EntityType.Builder.<DarkAnchor>of(DarkAnchor::new, MobCategory.MISC).sized(1.3f, 2.6f).clientTrackingRange(10).fireImmune().noSave());
	public static final EntityType<DarkRift> RIFT = register("dark_rift",
			EntityType.Builder.<DarkRift>of(DarkRift::new, MobCategory.MISC).sized(1.6f, 3f).clientTrackingRange(10).fireImmune());
	/** Those are gone before anybody could tell. */
	public static final EntityType<SpaceShard> SHARD = register("space_shard",
			EntityType.Builder.<SpaceShard>of(SpaceShard::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(8).updateInterval(1).fireImmune().noSave().noSummon());
	public static final EntityType<BladeRow> BLADES = register("space_blades",
			EntityType.Builder.<BladeRow>of(BladeRow::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(8).fireImmune().noSave().noSummon());
	public static final EntityType<GroundFold> FOLD = register("ground_fold",
			EntityType.Builder.<GroundFold>of(GroundFold::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(8).fireImmune().noSave().noSummon());

	private DormammuEntities() {
	}

	private static EntityType<Zealot> zealot(String name, boolean adept) {
		EntityType<Zealot> type = register(name, EntityType.Builder.<Zealot>of((t, level) -> new Zealot(t, level, adept), MobCategory.MONSTER)
				.sized(0.62f, 1.92f).eyeHeight(1.68f).clientTrackingRange(10).notInPeaceful());
		FabricDefaultAttributeRegistry.register(type, Zealot.attributes(adept));
		return type;
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(KAECILIUS, Kaecilius.attributes());
	}
}
