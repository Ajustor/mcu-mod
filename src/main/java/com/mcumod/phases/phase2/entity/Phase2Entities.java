package com.mcumod.phases.phase2.entity;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.synth.Synthezoid;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Phase 2 entity types. Ids are frozen. */
public final class Phase2Entities {

	public static final EntityType<SlingPortal> SLING_PORTAL = register("sling_portal",
			EntityType.Builder.of(SlingPortal::new, MobCategory.MISC).sized(2.7f, 2.7f).clientTrackingRange(8).updateInterval(20).fireImmune());
	public static final EntityType<FlyingSuitPiece> FLYING_SUIT_PIECE = register("flying_suit_piece",
			EntityType.Builder.of(FlyingSuitPiece::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(6).updateInterval(1).fireImmune());
	public static final EntityType<SuitCarrier> SUIT_CARRIER = register("suit_carrier",
			EntityType.Builder.of(SuitCarrier::new, MobCategory.MISC).sized(1f, 1f).clientTrackingRange(8).updateInterval(1).fireImmune());
	public static final EntityType<SuitSentry> SUIT_SENTRY = register("suit_sentry",
			EntityType.Builder.of(SuitSentry::new, MobCategory.MISC).sized(0.7f, (float) SuitSentry.TALL).eyeHeight(1.7f).clientTrackingRange(8).fireImmune());

	public static final EntityType<Synthezoid> SYNTHEZOID = register("synthezoid",
			EntityType.Builder.of(Synthezoid::new, MobCategory.MISC).sized(0.6f, 1.9f).eyeHeight(1.65f).clientTrackingRange(8).updateInterval(2).fireImmune());

	public static final EntityType<Restraint> RESTRAINT = register("restraint",
			EntityType.Builder.<Restraint>of(Restraint::new, MobCategory.MISC).sized(1f, 1f).clientTrackingRange(8).updateInterval(1).fireImmune().noSave());
	public static final EntityType<SuitFlight> SUIT_FLIGHT = register("suit_flight",
			EntityType.Builder.<SuitFlight>of(SuitFlight::new, MobCategory.MISC).sized(0.7f, (float) SuitSentry.TALL).clientTrackingRange(8).updateInterval(1).fireImmune().noSave());

	static {
		SuitAloft.register();
	}

	public static final EntityType<ShieldTurret> SHIELD_TURRET = register("shield_turret",
			EntityType.Builder.<ShieldTurret>of(ShieldTurret::new, MobCategory.MISC).sized(0.6f, 0.9f).clientTrackingRange(8).updateInterval(2).fireImmune().noSave());

	public static final EntityType<ReturnPortal> RETURN_PORTAL = register("return_portal",
			EntityType.Builder.<ReturnPortal>of(ReturnPortal::new, MobCategory.MISC).sized(1f, 2.6f).clientTrackingRange(8).updateInterval(20).fireImmune().noSave());

	public static final EntityType<Apprentice> APPRENTICE = register("apprentice",
			EntityType.Builder.<Apprentice>of(Apprentice::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.7f).clientTrackingRange(10).noLootTable());

	public static final EntityType<Orloni> ORLONI = register("orloni",
			EntityType.Builder.<Orloni>of(Orloni::new, MobCategory.MISC).sized(0.5f, 0.45f).eyeHeight(0.3f).clientTrackingRange(8).noLootTable());

	private Phase2Entities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(SUIT_SENTRY, SuitSentry.attributes());
		FabricDefaultAttributeRegistry.register(SYNTHEZOID, Synthezoid.attributes());
		FabricDefaultAttributeRegistry.register(APPRENTICE, Apprentice.attributes());
		FabricDefaultAttributeRegistry.register(ORLONI, Orloni.attributes());
	}
}
