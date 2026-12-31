package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.contract.entity.FieldBeacon;
import com.mcumod.phases.side.Side;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** What contracts are about. Ids are frozen. None is ever found but for one. */
public final class ContractEntities {

	public static final EntityType<Crate> CRATE = register("contract_crate",
			EntityType.Builder.<Crate>of(Crate::new, MobCategory.MISC).sized(0.8f, 0.6f).clientTrackingRange(10).updateInterval(2).fireImmune().noLootTable());
	public static final EntityType<FieldBeacon> BEACON = register("field_beacon",
			EntityType.Builder.<FieldBeacon>of(FieldBeacon::new, MobCategory.MISC).sized(0.8f, 1.9f).eyeHeight(1.3f).clientTrackingRange(10).fireImmune().noLootTable());
	public static final EntityType<Captive> CAPTIVE_AGENT = captive("captive_agent", Side.SHIELD), CAPTIVE_OFFICER = captive("captive_officer", Side.HYDRA);

	private ContractEntities() {
	}

	/** Of one's own side. */
	static EntityType<Captive> captive(Side side) {
		return side == Side.HYDRA ? CAPTIVE_OFFICER : CAPTIVE_AGENT;
	}

	private static EntityType<Captive> captive(String name, Side side) {
		return register(name, EntityType.Builder.<Captive>of((type, level) -> new Captive(type, level, side), MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).noLootTable());
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	static void bootstrap() {
		Crate.bootstrap();
		FabricDefaultAttributeRegistry.register(BEACON, FieldBeacon.attributes());
		FabricDefaultAttributeRegistry.register(CAPTIVE_AGENT, Captive.attributes());
		FabricDefaultAttributeRegistry.register(CAPTIVE_OFFICER, Captive.attributes());
	}
}
