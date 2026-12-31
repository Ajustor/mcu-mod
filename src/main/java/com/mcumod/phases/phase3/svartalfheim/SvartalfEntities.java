package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The Dark Elves. Ids are frozen. None appears by itself. */
public final class SvartalfEntities {

	public static final EntityType<Malekith> MALEKITH = register("malekith",
			EntityType.Builder.<Malekith>of(Malekith::new, MobCategory.MONSTER).sized(0.7f, 2.2f).eyeHeight(1.92f).clientTrackingRange(12).fireImmune().notInPeaceful());
	public static final EntityType<DarkElf> DARK_ELF = register("dark_elf",
			EntityType.Builder.<DarkElf>of(DarkElf::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(10).notInPeaceful());

	private SvartalfEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void bootstrap() {
		FabricDefaultAttributeRegistry.register(MALEKITH, Malekith.attributes());
		FabricDefaultAttributeRegistry.register(DARK_ELF, DarkElf.attributes());
	}
}
