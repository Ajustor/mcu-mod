package com.mcumod.phases.story.entity;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Entity types of the story. Ids are frozen. None appears by itself: bases do. */
public final class StoryEntities {

	public static final EntityType<HydraAgent> HYDRA_RIFLEMAN = hydra("hydra_rifleman", HydraAgent.Rank.RIFLEMAN, 0.6f, 1.95f);
	public static final EntityType<HydraAgent> HYDRA_HEAVY = hydra("hydra_heavy", HydraAgent.Rank.HEAVY, 0.7f, 2.05f);
	public static final EntityType<HydraAgent> HYDRA_OFFICER = hydra("hydra_officer", HydraAgent.Rank.OFFICER, 0.6f, 1.95f);
	/** Those who give its orders. They are there in a peaceful world too: one may talk to them. */
	public static final EntityType<Baron> STRUCKER = register("strucker",
			EntityType.Builder.<Baron>of(Baron::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10));
	public static final EntityType<Baron> ZEMO = register("zemo",
			EntityType.Builder.<Baron>of(Baron::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10));
	public static final EntityType<RedSkull> RED_SKULL = register("red_skull",
			EntityType.Builder.<RedSkull>of(RedSkull::new, MobCategory.MONSTER).sized(0.65f, 2f).eyeHeight(1.78f).clientTrackingRange(10).fireImmune().notInPeaceful());
	public static final EntityType<ShieldAgent> SHIELD_AGENT = register("shield_agent",
			EntityType.Builder.<ShieldAgent>of(ShieldAgent::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable());
	/** The one who leads them. An agent like the others, but for the look, the name, and how much of a fight it takes: contracts say. */
	public static final EntityType<ShieldAgent> SHIELD_SENIOR_AGENT = register("shield_senior_agent",
			EntityType.Builder.<ShieldAgent>of(ShieldAgent::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable());
	public static final EntityType<NickFury> NICK_FURY = register("nick_fury",
			EntityType.Builder.<NickFury>of(NickFury::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable());
	public static final EntityType<CaptainRogers> CAPTAIN_ROGERS = register("captain_rogers",
			EntityType.Builder.<CaptainRogers>of(CaptainRogers::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable());
	public static final EntityType<Barton> BARTON = register("clint_barton",
			EntityType.Builder.<Barton>of(Barton::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable());
	public static final EntityType<Barnes> BARNES = register("bucky_barnes",
			EntityType.Builder.<Barnes>of(Barnes::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable());
	/** Never saved: he comes when it pleases him, and is gone as well. */
	public static final EntityType<WinterSoldier> WINTER_SOLDIER = register("winter_soldier",
			EntityType.Builder.<WinterSoldier>of(WinterSoldier::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable().notInPeaceful().noSave());
	public static final EntityType<Keeper> KEEPER = register("tonsberg_keeper",
			EntityType.Builder.<Keeper>of(Keeper::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.7f).clientTrackingRange(10).noLootTable());
	public static final EntityType<Prisoner> PRISONER = register("hydra_prisoner",
			EntityType.Builder.<Prisoner>of(Prisoner::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.7f).clientTrackingRange(10).noLootTable());
	public static final EntityType<Loki> LOKI = register("loki",
			EntityType.Builder.<Loki>of(Loki::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).fireImmune().notInPeaceful());
	/** Never saved either: he makes others. */
	public static final EntityType<LokiDouble> LOKI_DOUBLE = register("loki_double",
			EntityType.Builder.<LokiDouble>of(LokiDouble::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).fireImmune().noLootTable().noSave());
	public static final EntityType<Thrall> ENTHRALLED_AGENT = register("enthralled_agent",
			EntityType.Builder.<Thrall>of(Thrall::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable().notInPeaceful());
	public static final EntityType<LokiDagger> LOKI_DAGGER = register("loki_dagger",
			EntityType.Builder.<LokiDagger>of(LokiDagger::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(2).noSave());
	/** Never saved: gone before anybody could tell. */
	public static final EntityType<EnergyBolt> ENERGY_BOLT = register("energy_bolt",
			EntityType.Builder.<EnergyBolt>of(EnergyBolt::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(2).noSave());

	private StoryEntities() {
	}

	private static EntityType<HydraAgent> hydra(String name, HydraAgent.Rank rank, float width, float height) {
		EntityType<HydraAgent> type = register(name, EntityType.Builder.<HydraAgent>of((t, level) -> new HydraAgent(t, level, rank), MobCategory.MONSTER)
				.sized(width, height).eyeHeight(height * 0.89f).clientTrackingRange(10).notInPeaceful());
		FabricDefaultAttributeRegistry.register(type, rank.attributes());
		return type;
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(STRUCKER, Baron.attributes());
		FabricDefaultAttributeRegistry.register(ZEMO, Baron.attributes());
		FabricDefaultAttributeRegistry.register(RED_SKULL, RedSkull.attributes());
		FabricDefaultAttributeRegistry.register(LOKI, Loki.attributes());
		FabricDefaultAttributeRegistry.register(LOKI_DOUBLE, LokiDouble.attributes());
		FabricDefaultAttributeRegistry.register(ENTHRALLED_AGENT, Thrall.attributes());
		FabricDefaultAttributeRegistry.register(SHIELD_AGENT, ShieldAgent.attributes());
		FabricDefaultAttributeRegistry.register(SHIELD_SENIOR_AGENT, ShieldAgent.attributes());
		FabricDefaultAttributeRegistry.register(NICK_FURY, NickFury.attributes());
		FabricDefaultAttributeRegistry.register(CAPTAIN_ROGERS, CaptainRogers.attributes());
		FabricDefaultAttributeRegistry.register(BARTON, Barton.attributes());
		FabricDefaultAttributeRegistry.register(BARNES, Barnes.attributes());
		FabricDefaultAttributeRegistry.register(WINTER_SOLDIER, WinterSoldier.attributes());
		FabricDefaultAttributeRegistry.register(KEEPER, Keeper.attributes());
		FabricDefaultAttributeRegistry.register(PRISONER, Prisoner.attributes());
	}
}
