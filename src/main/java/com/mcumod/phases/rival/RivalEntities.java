package com.mcumod.phases.rival;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Never saved: they come when it pleases them, and what is between them and a player is remembered by the player. */
public final class RivalEntities {

	public static final EntityType<Crossbones> CROSSBONES = register("crossbones", Crossbones::new, 0.65f, 2f);
	public static final EntityType<Whiplash> WHIPLASH = register("whiplash", Whiplash::new, 0.65f, 2f);
	public static final EntityType<Mordo> MORDO = register("mordo", Mordo::new, 0.6f, 1.95f);
	public static final EntityType<Abomination> ABOMINATION = register("abomination", Abomination::new, 0.75f, 2f);
	public static final EntityType<Killmonger> KILLMONGER = register("killmonger", Killmonger::new, 0.6f, 1.95f);

	private RivalEntities() {
	}

	private static <T extends Rival> EntityType<T> register(String name, EntityType.EntityFactory<T> make, float wide, float tall) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(make, MobCategory.MONSTER).sized(wide, tall).eyeHeight(tall * 0.89f).clientTrackingRange(10).noLootTable().notInPeaceful().noSave().build(key));
	}

	static void register() {
		FabricDefaultAttributeRegistry.register(CROSSBONES, Rival.attributes(240, 8, 0.34));
		FabricDefaultAttributeRegistry.register(WHIPLASH, Rival.attributes(230, 8, 0.32));
		FabricDefaultAttributeRegistry.register(MORDO, Rival.attributes(210, 4, 0.36));
		FabricDefaultAttributeRegistry.register(ABOMINATION, Rival.attributes(340, 6, 0.28).add(net.minecraft.world.entity.ai.attributes.Attributes.SCALE, 1.6));
		FabricDefaultAttributeRegistry.register(KILLMONGER, Rival.attributes(230, 10, 0.4));
	}
}
