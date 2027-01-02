package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realm;
import com.mcumod.core.portal.Realms;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.realm.RealmKeeper;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Svartalfheim, the dark world: ash, wrecks, and the stone under which the Aether waits. Only the Bifrost leads there. */
public final class Svartalfheim {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("svartalfheim"));
	/** Facing the stone. */
	private static final float NORTH = 180f;
	public static final BlockPos ARRIVAL = new BlockPos(SvartalfPlan.ARRIVAL_X, SvartalfPlan.GROUND, SvartalfPlan.ARRIVAL_Z);
	/** The middle of the place where one can fight, {@link SvartalfPlan#FIELD} blocks around it are flat and empty. */
	public static final BlockPos FIELD = new BlockPos(SvartalfPlan.FIELD_X, SvartalfPlan.GROUND, SvartalfPlan.FIELD_Z);
	/** One of the guards of Asgard, on watch since Bor: he sends back whoever leaves. */
	static final RealmKeeper.Post SENTINEL_POST = new RealmKeeper.Post(Asgardian.Role.SENTINEL, new BlockPos(5, SvartalfPlan.GROUND, SvartalfPlan.ARRIVAL_Z - 5), 0, 45f);
	private static final RealmKeeper KEEPER = new RealmKeeper(KEY, ARRIVAL, NORTH, () -> Blocks.DEEPSLATE_TILES.defaultBlockState(),
			"message.mcu.svartalfheim_caught", List.of(SENTINEL_POST), List.of());

	public static final Block ALTAR = altar();

	private Svartalfheim() {
	}

	private static Block altar() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id("aether_altar"));
		return Registry.register(BuiltInRegistries.BLOCK, key, new AetherAltarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1f, 3600000f).noLootTable()
				.sound(SoundType.POLISHED_DEEPSLATE).noOcclusion().lightLevel(state -> state.getValue(AetherAltarBlock.FULL) ? 13 : 2).setId(key)));
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("svartalfheim"), SvartalfGenerator.CODEC);
		Realms.register(new Realm(McuMod.id("svartalfheim"), KEY, level -> new PortalMark(GlobalPos.of(KEY, ARRIVAL), NORTH)));
		KEEPER.register();
		Aether.register();
		AetherWatch.register();
	}

	/** Those of the ships, the last one at the top of the one that stands, then those beside the hall. */
	public static List<BlockPos> chests() {
		return Stream.concat(DarkShip.chests().stream(), AetherMonolith.chests().stream()).map(at -> new BlockPos(at[0], at[1], at[2])).toList();
	}

	public static boolean isSvartalfheim(Level level) {
		return Universes.is(level, KEY);
	}
}
