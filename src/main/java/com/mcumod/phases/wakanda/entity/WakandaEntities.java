package com.mcumod.phases.wakanda.entity;

import com.mcumod.McuMod;
import com.mcumod.phases.wakanda.WakandaPlan.Who;
import java.util.List;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The people of Wakanda. Ids are frozen. None appears by itself: they come with the city. */
public final class WakandaEntities {

	public static final EntityType<Wakandan> TCHALLA = register("tchalla", true, 60, 5);
	public static final EntityType<Wakandan> SHURI = register("shuri", true, 40, 3);
	public static final EntityType<Wakandan> MBAKU = register("mbaku", true, 70, 6);
	public static final EntityType<Wakandan> SPEAR_GUARD = register("wakandan_spear_guard", false, 40, 5);
	public static final EntityType<Wakandan> SHIELD_GUARD = register("wakandan_shield_guard", false, 44, 6);
	public static final EntityType<Wakandan> CITIZEN = register("wakandan_citizen", true, 24, 2);

	private WakandaEntities() {
	}

	public static List<EntityType<Wakandan>> all() {
		return List.of(TCHALLA, SHURI, MBAKU, SPEAR_GUARD, SHIELD_GUARD, CITIZEN);
	}

	static EntityType<Wakandan> of(Who who) {
		return switch (who) {
			case TCHALLA -> TCHALLA;
			case SHURI -> SHURI;
			case MBAKU -> MBAKU;
			case SPEAR -> SPEAR_GUARD;
			case SHIELD -> SHIELD_GUARD;
			case CITIZEN, TRADER -> CITIZEN;
		};
	}

	private static EntityType<Wakandan> register(String name, boolean empty, double health, double strength) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		EntityType.Builder<Wakandan> builder = EntityType.Builder.<Wakandan>of(Wakandan::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10);
		if (empty) builder.noLootTable();
		EntityType<Wakandan> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
		FabricDefaultAttributeRegistry.register(type, Wakandan.attributes(health, strength));
		return type;
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}
}
