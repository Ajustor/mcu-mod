package com.mcumod.phases.phase3.vormir;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realm;
import com.mcumod.core.portal.Realms;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.realm.RealmKeeper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Vormir, where the Soul Stone waits for a price: a soul for a soul. */
public final class Vormir {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("vormir"));
	/** Facing the mountain. */
	private static final float NORTH = 180f;
	public static final BlockPos ARRIVAL = new BlockPos(0, VormirPlan.FOOT, VormirPlan.ARRIVAL_Z);
	public static final BlockPos ALTAR = new BlockPos(0, VormirPlan.SUMMIT, VormirPlan.ALTAR_Z);
	/** At the foot of the path: he warns whoever comes, and sends back whoever leaves. */
	static final RealmKeeper.Post KEEPER_POST = new RealmKeeper.Post(Asgardian.Role.KEEPER, new BlockPos(5, VormirPlan.FOOT, VormirPlan.ARRIVAL_Z - 4), 0, 45f);
	private static final RealmKeeper KEEPER = new RealmKeeper(KEY, ARRIVAL, NORTH, () -> VormirBlocks.SAND.defaultBlockState(),
			"message.mcu.vormir_caught", List.of(KEEPER_POST), List.of());

	private Vormir() {
	}

	public static void register() {
		VormirBlocks.bootstrap();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("vormir"), VormirGenerator.CODEC);
		Realms.register(new Realm(McuMod.id("vormir"), KEY, level -> new PortalMark(GlobalPos.of(KEY, ARRIVAL), NORTH)));
		KEEPER.register();
		SoulSacrifice.register();
	}

	public static boolean isVormir(Level level) {
		return Universes.is(level, KEY);
	}
}
