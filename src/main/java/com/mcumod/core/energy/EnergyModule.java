package com.mcumod.core.energy;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** What energy needs the game to know. */
public final class EnergyModule {

	/** Never saved: gone before anybody could tell. */
	public static final EntityType<EnergyShot> SHOT = Registry.register(BuiltInRegistries.ENTITY_TYPE, key(),
			EntityType.Builder.<EnergyShot>of(EnergyShot::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(2).noSave().build(key()));

	private EnergyModule() {
	}

	private static ResourceKey<EntityType<?>> key() {
		return ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id("energy_shot"));
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(EnergyRipplePayload.TYPE, EnergyRipplePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DomeGroundPayload.TYPE, DomeGroundPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DomeGroundPayload.Far.TYPE, DomeGroundPayload.Far.CODEC);
		EnergyShields.register();
		EnergyDomes.register();
		DomeGrounds.register();
	}
}
