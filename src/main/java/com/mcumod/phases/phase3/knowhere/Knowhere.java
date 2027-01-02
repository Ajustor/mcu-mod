package com.mcumod.phases.phase3.knowhere;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase3.knowhere.KnowhereFolk.Post;
import com.mcumod.phases.phase3.knowhere.KnowhereFolk.Role;
import com.mcumod.phases.phase3.realm.RealmKeeper;
import com.mcumod.phases.phase3.crew.Crews;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The free port in the head of a dead god, where everything is for sale. One gets there by ship, or by flying through space. */
public final class Knowhere {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("knowhere"));
	public static final BlockPos ARRIVAL = new BlockPos(0, KnowherePlan.GROUND, KnowherePlan.LAND_Z);
	/** Facing the street. */
	static final float NORTH = 180f;

	private static final RealmKeeper KEEPER = new RealmKeeper(KEY, ARRIVAL, NORTH, () -> KnowhereBlocks.DECK.defaultBlockState(), "message.mcu.knowhere_caught",
			posts(),
			KnowherePlan.passers().stream().map(at -> new Post(Role.DRIFTER, new BlockPos(at[0], KnowherePlan.GROUND, at[1]), 10, at[0] * 53f)).toList(),
			(level, at) -> level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 30, 0.4, 0.8, 0.4, 0.05));

	private Knowhere() {
	}

	private static List<Post> posts() {
		List<Post> posts = new ArrayList<>();
		for (KnowherePlan.Place one : KnowherePlan.Place.values()) posts.add(new Post(Role.valueOf(one.name()), new BlockPos(one.x, KnowherePlan.GROUND, one.z), 0, one.yaw));
		for (Role role : Role.values()) {
			if (role.member() == null) continue;
			int[] at = KnowherePlan.crew().get(role.member().ordinal());
			posts.add(new Post(role, new BlockPos(at[0], KnowherePlan.GROUND, at[1]), 0, at[0] > 0 ? 90 : -90));
		}
		return posts;
	}

	public static void register() {
		KnowhereBlocks.bootstrap();
		KnowhereItems.bootstrap();
		KnowhereEntities.bootstrap();
		KEEPER.register();
		Mixtape.register();
		Bounties.register();
		Crews.register();
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("knowhere"), KnowhereGenerator.CODEC);
	}

	public static boolean isKnowhere(Level level) {
		return Universes.is(level, KEY);
	}
}
