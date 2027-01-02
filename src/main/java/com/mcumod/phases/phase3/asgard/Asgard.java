package com.mcumod.phases.phase3.asgard;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realm;
import com.mcumod.core.portal.Realms;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.realm.RealmKeeper;
import com.mcumod.phases.phase3.realm.RealmKeeper.Post;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Asgard, first of the other worlds. One comes in at the observatory, where Heimdall opens the way out to anyone who asks.
 * Whoever falls off the edge is caught by the Bifrost and brought back there.
 */
public final class Asgard {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("asgard"));
	private static final int G = AsgardPlan.GROUND, O = AsgardPlan.OBSERVATORY_Z;
	/** Facing the bridge and the city. */
	private static final float NORTH = 180f;
	private static final BlockPos ARRIVAL = new BlockPos(0, G, O - 8);
	private static final Post HEIMDALL = new Post(Asgardian.Role.HEIMDALL, new BlockPos(0, G + 1, O), 0, NORTH);
	private static final Post SMITH = new Post(Asgardian.Role.SMITH, new BlockPos(AsgardPlan.FORGE_X - 4, G, AsgardPlan.FORGE_Z), 4, -90f);

	/** Settled once, when the city is built. */
	static final List<Post> TOWNSFOLK = Stream.of(Stream.of(HEIMDALL, SMITH),
			Stream.of(new BlockPos(4, G, O - 18), new BlockPos(4, G, 50), new BlockPos(5, G, AsgardPlan.HALL_FRONT + 6), new BlockPos(6, G, AsgardPlan.HALL_FRONT - 20))
					.flatMap(pos -> Stream.of(pos, new BlockPos(-pos.getX(), pos.getY(), pos.getZ())))
					.map(pos -> new Post(Asgardian.Role.GUARD, pos, 2, pos.getZ() > 100 ? NORTH : 0f)),
			Stream.of(new int[]{2, 42}, new int[]{-3, 34}, new int[]{3, 24}, new int[]{-2, 15}, new int[]{2, 6}, new int[]{-3, -4}, new int[]{3, -14},
							new int[]{-2, -26}, new int[]{4, -36}, new int[]{-4, -44}, new int[]{9, -70}, new int[]{-9, -66})
					.map(at -> new Post(Asgardian.Role.CITIZEN, new BlockPos(at[0], G, at[1]), 18, at[1] * 37f))).flatMap(posts -> posts).toList();

	private static final RealmKeeper KEEPER = new RealmKeeper(KEY, ARRIVAL, NORTH, () -> AsgardBlocks.GOLD.defaultBlockState(), "message.mcu.asgard_caught",
			List.of(HEIMDALL, SMITH), TOWNSFOLK.stream().filter(post -> post != HEIMDALL && post != SMITH).toList());

	private Asgard() {
	}

	public static void register() {
		AsgardBlocks.bootstrap();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("asgard"), AsgardGenerator.CODEC);
		Realms.register(new Realm(McuMod.id("asgard"), KEY, level -> new PortalMark(GlobalPos.of(KEY, ARRIVAL), NORTH)));
		KEEPER.register();
	}

	/** For the test scenes. */
	public static RealmKeeper keeper() {
		return KEEPER;
	}

	public static boolean isAsgard(Level level) {
		return Universes.is(level, KEY);
	}
}
