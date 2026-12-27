package com.mcumod.phases.outriders.entity;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types of the assault on Wakanda. Ids are frozen. None appears by itself. */
public final class OutriderEntities {

	public static final EntityType<Outrider> OUTRIDER = register("outrider",
			EntityType.Builder.<Outrider>of(Outrider::new, MobCategory.MONSTER).sized(1.2f, 1.3f).eyeHeight(1f).clientTrackingRange(10).notInPeaceful());
	public static final EntityType<CullObsidian> CULL_OBSIDIAN = register("cull_obsidian",
			EntityType.Builder.<CullObsidian>of(CullObsidian::new, MobCategory.MONSTER).sized(1.5f, 3.3f).eyeHeight(2.9f).clientTrackingRange(12).fireImmune().notInPeaceful());
	public static final EntityType<Proxima> PROXIMA = register("proxima",
			EntityType.Builder.<Proxima>of(Proxima::new, MobCategory.MONSTER).sized(0.65f, 2.05f).eyeHeight(1.82f).clientTrackingRange(12).fireImmune().notInPeaceful());
	/** Never saved: what goes on puts it back. */
	public static final EntityType<NeedleShip> SHIP = register("needle_ship",
			EntityType.Builder.<NeedleShip>of(NeedleShip::new, MobCategory.MISC).sized(4.5f, 50f).clientTrackingRange(20).updateInterval(20).fireImmune().noSave().noSummon());
	public static final EntityType<ChainHammer> HAMMER = register("chain_hammer",
			EntityType.Builder.<ChainHammer>of(ChainHammer::new, MobCategory.MISC).sized(1f, 1f).clientTrackingRange(8).updateInterval(1).fireImmune().noSave().noSummon());
	public static final EntityType<ThrownSpear> THROWN_SPEAR = register("thrown_proxima_spear",
			EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).sized(0.4f, 0.4f).clientTrackingRange(6).updateInterval(1));

	private OutriderEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(OUTRIDER, Outrider.attributes());
		FabricDefaultAttributeRegistry.register(CULL_OBSIDIAN, CullObsidian.attributes());
		FabricDefaultAttributeRegistry.register(PROXIMA, Proxima.attributes());
	}
}
