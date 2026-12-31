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
			EntityType.Builder.<Malekith>of(Malekith::new, MobCategory.MONSTER).sized(0.7f, 2.2f).eyeHeight(1.95f).clientTrackingRange(12).fireImmune().notInPeaceful());
	public static final EntityType<DarkElf> DARK_ELF = register("dark_elf",
			EntityType.Builder.<DarkElf>of(DarkElf::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.78f).clientTrackingRange(10).notInPeaceful());

	/** Never saved: gone before anybody could tell. */
	public static final EntityType<DarkLance> DARK_LANCE = register("dark_lance",
			EntityType.Builder.<DarkLance>of(DarkLance::new, MobCategory.MISC).sized(1f, 2f).clientTrackingRange(8).updateInterval(20).fireImmune().noSave().noSummon());
	public static final EntityType<DarkSphere> DARK_SPHERE = register("dark_sphere",
			EntityType.Builder.<DarkSphere>of(DarkSphere::new, MobCategory.MISC).sized(0.8f, 0.8f).clientTrackingRange(8).updateInterval(20).fireImmune().noSave().noSummon());
	public static final EntityType<RedWave> RED_WAVE = register("red_wave",
			EntityType.Builder.<RedWave>of(RedWave::new, MobCategory.MISC).sized(1f, 1f).clientTrackingRange(8).updateInterval(20).fireImmune().noSave().noSummon());
	/** Seen from as far as one sees: its picture comes from much further than where it is. */
	public static final EntityType<DarkCruiser> DARK_CRUISER = register("dark_cruiser",
			EntityType.Builder.<DarkCruiser>of(DarkCruiser::new, MobCategory.MISC).sized(4f, 4f).clientTrackingRange(20).updateInterval(20).fireImmune().noSave().noSummon());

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
