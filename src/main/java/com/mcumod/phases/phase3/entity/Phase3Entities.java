package com.mcumod.phases.phase3.entity;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.bifrost.BifrostColumn;
import com.mcumod.phases.phase3.space.Benatar;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Phase 3 entity types. Ids are frozen. */
public final class Phase3Entities {

	public static final EntityType<PymDisc> PYM_DISC = register("pym_disc",
			EntityType.Builder.<PymDisc>of(PymDisc::new, MobCategory.MISC).sized(0.25f, 0.25f).clientTrackingRange(6).updateInterval(2));
	/** Never saved: they go home with whoever called them. */
	public static final EntityType<PymAnt> PYM_ANT = register("pym_ant",
			EntityType.Builder.<PymAnt>of(PymAnt::new, MobCategory.MISC).sized(0.6f, 0.4f).eyeHeight(0.25f).clientTrackingRange(8).noSave());

	/** Never saved: a trace of light. */
	public static final EntityType<BifrostColumn> BIFROST = register("bifrost",
			EntityType.Builder.<BifrostColumn>of(BifrostColumn::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(16).noSave().fireImmune());

	public static final EntityType<Asgardian> ASGARDIAN = register("asgardian",
			EntityType.Builder.<Asgardian>of(Asgardian::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10));

	/** Its box is that of the cabin: the wings and the bow go further, and through walls. */
	public static final EntityType<Benatar> BENATAR = register("benatar",
			EntityType.Builder.<Benatar>of(Benatar::new, MobCategory.MISC).sized(4f, 2.9f).clientTrackingRange(16).updateInterval(1).fireImmune());

	/** Never saved, like all that flies for a second or for as long as its owner is there. */
	public static final EntityType<SwarmDart> SWARM_DART = register("swarm_dart",
			EntityType.Builder.<SwarmDart>of(SwarmDart::new, MobCategory.MISC).sized(0.2f, 0.2f).clientTrackingRange(6).updateInterval(2).noSave());
	public static final EntityType<WebGrenade> WEB_GRENADE = register("web_grenade",
			EntityType.Builder.<WebGrenade>of(WebGrenade::new, MobCategory.MISC).sized(0.25f, 0.25f).clientTrackingRange(6).updateInterval(2).noSave());
	public static final EntityType<GrownPebble> GROWN_PEBBLE = register("grown_pebble",
			EntityType.Builder.<GrownPebble>of(GrownPebble::new, MobCategory.MISC).sized(1f, 1f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune());
	public static final EntityType<WebTrap> WEB_TRAP = register("web_trap",
			EntityType.Builder.<WebTrap>of(WebTrap::new, MobCategory.MISC).sized(0.5f, 2.6f).clientTrackingRange(8).updateInterval(20).noSave().noSummon().fireImmune());
	public static final EntityType<ScoutDrone> SCOUT_DRONE = register("scout_drone",
			EntityType.Builder.<ScoutDrone>of(ScoutDrone::new, MobCategory.MISC).sized(0.5f, 0.25f).clientTrackingRange(8).updateInterval(2).noSave().fireImmune());

	private Phase3Entities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(PYM_ANT, PymAnt.attributes());
		FabricDefaultAttributeRegistry.register(ASGARDIAN, Asgardian.attributes());
	}
}
