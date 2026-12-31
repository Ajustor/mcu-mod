package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.contract.entity.FieldBeacon;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlock;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Contracts on real land, always the same: how long a base is looked for, what the places are like, then a crate, a transmitter and a radio from acceptance to the end. */
final class WorldScenes extends ErrandScenes {

	/** Hills, woods, shores: far from where the world begins, and from each other. */
	private static final int[][] SPOTS = {{1500, 0}, {4000, 4000}, {-3000, 500}, {4320, 540}, {6500, -500}, {-8890, -9530}, {-800, 6500}, {20200, -140}};
	/** In the middle of an ocean: there may be an island near enough, or not. */
	private static final int[] SEA = {0, 2500};

	private WorldScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		super(ctx, sp, 100);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(McuShowcaseClientGameTest.seed(null))).create()) {
			sp.getConnection().waitForChunksRender();
			WorldScenes scenes = new WorldScenes(ctx, sp);
			scenes.times();
			scenes.command("gamerule immediate_respawn true");
			scenes.command("gamerule fall_damage false");
			scenes.command("time set noon");
			scenes.command("gamerule advance_time false");
			scenes.i("side shield");
			scenes.many();


			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ how long it is looked for

	private void times() {
		int slow = 0, none = 0, all = 0;
		for (int[] from : List.of(new int[]{0, 0}, new int[]{4000, 0}, new int[]{0, 4000}, new int[]{-4000, 0}, new int[]{0, -4000}, new int[]{9000, 9000}, new int[]{-9000, 9000}, new int[]{9000, -9000}, new int[]{-9000, -9000}, new int[]{20000, 0}, new int[]{0, 20000})) {
			for (String name : List.of("hydra_outpost", "hydra_laboratory", "shield_outpost", "hydra_base")) {
				long[] took = {0};
				String said = sp.getServer().computeOnServer(s -> {
					ServerLevel level = s.overworld();
					var one = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, McuMod.id(name)));
					long start = System.nanoTime();
					// As far as contracts look; and as far as the story does, for the base of Strucker.
					var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(one), new BlockPos(from[0], 64, from[1]), name.equals("hydra_base") ? 24 : 6, false);
					took[0] = (System.nanoTime() - start) / 1000;
					return found == null ? "none" : found.getFirst().toShortString();
				});
				McuMod.LOGGER.info("[note] {} from {} {}: {} us, {}", name, from[0], from[1], took[0], said);
				all++;
				if (took[0] > 50_000) slow++;
				if (said.equals("none")) none++;
			}
		}
		check("the game is not held up by looking for a base: more than 50 ms " + slow + " times out of " + all, slow * 2 < all);
		check("there and not there (" + none + " in vain)", none > 0 && none < all / 2);
	}

	// ------------------------------------------------------------------------------------------------ tools

	/** On the ground there, which is made if need be. */
	private Vec3 on(double x, double z) {
		return ask(p -> {
			ServerLevel level = p.level().getServer().overworld();
			BlockPos column = BlockPos.containing(x, 0, z);
			level.getChunk(column.getX() >> 4, column.getZ() >> 4);
			return Vec3.atBottomCenterOf(new BlockPos(column.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()), column.getZ()));
		});
	}

	private Vec3 outside(double x, double z) {
		Vec3 at = place(x, z);
		return on(at.x, at.z);
	}

	/** @return why not, or null */
	private String accept(String contract, double x, double z) {
		safe();
		hush();
		command("gamemode survival @a");
		go(on(x, z));
		String no = ask(p -> Contracts.start(p, contract, 128, 256));
		ctx.waitTicks(3);
		return no;
	}

	/** What is wrong with somewhere somebody or something was put, or null. */
	private static String wrong(ServerLevel level, BlockPos at) {
		BlockPos under = at.below();
		if (!level.getFluidState(at).isEmpty()) return "under water";
		if (!level.getFluidState(under).isEmpty()) return "on the water";
		if (level.getBlockState(under).is(BlockTags.LEAVES) || level.getBlockState(under).is(BlockTags.LOGS)) return "in a tree";
		if (level.getBlockState(at).isSuffocating(level, at)) return "in the ground";
		return at.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 3 ? "under the ground" : null;
	}

	private String land(BlockPos at) {
		return ask(p -> {
			ServerLevel level = p.level().getServer().overworld();
			return at.toShortString() + ", " + level.getBiome(at).getRegisteredName() + ", on " + level.getBlockState(at.below()).getBlock().getName().getString() + ", sky " + level.canSeeSky(at);
		});
	}

	/** Those who came for it, all of them where a man may stand. */
	private String people() {
		return ask(p -> {
			for (Entity one : crew(p)) {
				BlockPos feet = one.blockPosition();
				if (one instanceof Crate box && box.isCarried()) continue; // wherever whoever has it goes
				if (one.isInWater()) return one + " in the water";
				if (one.onGround() && p.level().getBlockState(feet.below()).is(BlockTags.LEAVES)) return one + " in a tree";
				if (one.isInWall()) return one + " in a wall";
			}
			return null;
		});
	}

	private List<UUID> all() {
		return ask(p -> crew(p).stream().map(Entity::getUUID).toList());
	}

	/** The bases of this world have people of their own: only those of the contract are asked for. */
	private void gone(String when, List<UUID> them) {
		check("nothing is left " + when, soon(900, p -> them.stream().allMatch(id -> p.level().getServer().overworld().getEntity(id) == null) && one(p, Crate.class) == null && one(p, FieldBeacon.class) == null));
	}

	// ------------------------------------------------------------------------------------------------ the places

	private void places() {
		int found = 0;
		for (int[] spot : SPOTS) {
			String no = accept(SAMPLES, spot[0], spot[1]);
			if (no != null) {
				McuMod.LOGGER.info("[note] from {} {}: {}, {}", spot[0], spot[1], no, land(ask(ServerPlayer::blockPosition)));
				check("refused for want of land only, from " + spot[0] + " " + spot[1] + " (" + no + ")", no.endsWith("nowhere"));
				continue;
			}
			found++;
			Vec3 from = outside(70, 0);
			go(from);
			boolean there = soon(1200, p -> one(p, Crate.class) != null && foes(p).size() >= 3);
			check("a crate and its guards, from " + spot[0] + " " + spot[1], there);
			if (there) {
				ctx.waitTicks(20);
				BlockPos at = ask(p -> one(p, Crate.class).blockPosition());
				String wrong = ask(p -> wrong(p.level().getServer().overworld(), at)), them = people();
				check("on sensible ground (" + land(at) + ")" + (wrong == null ? "" : ": " + wrong), wrong == null);
				check("and so are they" + (them == null ? "" : ": " + them), them == null);
			}
			List<UUID> crew = all();
			i("contract stop");
			gone("of it", crew);
		}
		String sea = accept(SAMPLES, SEA[0], SEA[1]);
		BlockPos isle = sea == null ? ask(p -> Contracts.of(p).place()) : null;
		String wet = isle == null ? null : ask(p -> {
			ServerLevel level = p.level().getServer().overworld();
			level.getChunk(isle);
			return wrong(level, new BlockPos(isle.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, isle.getX(), isle.getZ()), isle.getZ()));
		});
		check("in the middle of an ocean, an island or nothing (" + (isle == null ? sea : land(isle)) + ")" + (wet == null ? "" : ": " + wet), isle == null ? sea.endsWith("nowhere") : wet == null);
		if (isle != null) i("contract stop");
		check("somewhere to go nearly everywhere (" + found + " out of " + SPOTS.length + ")", found >= SPOTS.length - 1);
	}

	// ------------------------------------------------------------------------------------------------ from acceptance to the end

	/** Some way off, where one of them sees whoever stands there: not in a tree, nor behind a hill. */
	private Vec3 inSight() {
		return ask(p -> {
			ServerLevel level = p.level().getServer().overworld();
			for (int i = 0; i < 96; i++) for (Trooper foe : foes(p)) {
				double angle = i * Math.PI / 8, away = 14 - i / 16 * 2;
				BlockPos column = BlockPos.containing(foe.getX() + Math.cos(angle) * away, 0, foe.getZ() + Math.sin(angle) * away);
				Vec3 feet = Vec3.atBottomCenterOf(column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ())));
				if (!level.noCollision(new net.minecraft.world.phys.AABB(feet.x - 0.3, feet.y, feet.z - 0.3, feet.x + 0.3, feet.y + 1.8, feet.z + 0.3))) continue;
				if (level.clip(new net.minecraft.world.level.ClipContext(feet.add(0, 1.62, 0), foe.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType()
						== net.minecraft.world.phys.HitResult.Type.MISS) return feet;
			}
			throw new AssertionError("Nobody could see any of them: " + foes(p));
		});
	}

	/** From wherever one can stand and see it: there are trees and steps around it. */
	private void takeThere() {
		ctx.waitTicks(25); // those who fell on it are gone by then
		// The grass and the flowers go at one blow of the hand.
		tell(p -> {
			ServerLevel level = p.level().getServer().overworld();
			BlockPos lies = one(p, Crate.class).blockPosition();
			for (BlockPos pos : BlockPos.betweenClosed(lies.offset(-3, -2, -3), lies.offset(3, 3, 3))) {
				BlockState there = level.getBlockState(pos);
				if (!there.isAir() && there.getFluidState().isEmpty() && there.getCollisionShape(level, pos).isEmpty() && there.getDestroySpeed(level, pos) == 0) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
			}
		});
		Vec3 crate = ask(p -> one(p, Crate.class).position()), from = ask(p -> {
			ServerLevel level = p.level().getServer().overworld();
			for (int i = 0; i < 96; i++) {
				double angle = i * Math.PI / 8, away = 1.6 + i / 32 * 0.4;
				for (int step : new int[]{0, 1, -1}) {
					Vec3 feet = new Vec3(crate.x + Math.cos(angle) * away, Math.floor(crate.y) + step, crate.z + Math.sin(angle) * away);
					BlockPos under = BlockPos.containing(feet).below();
					if (!level.getBlockState(under).isFaceSturdy(level, under, net.minecraft.core.Direction.UP) || !level.noCollision(new net.minecraft.world.phys.AABB(feet.x - 0.3, feet.y, feet.z - 0.3, feet.x + 0.3, feet.y + 1.8, feet.z + 0.3))) continue;
					if (level.clip(new net.minecraft.world.level.ClipContext(feet.add(0, 1.62, 0), crate.add(0, 0.3, 0), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType()
							== net.minecraft.world.phys.HitResult.Type.MISS) return feet;
				}
			}
			return null;
		});
		check("somewhere to stand to take it", from != null);
		if (from == null) return;
		go(from);
		face(crate.add(0, 0.3, 0));
		use();
	}

	private void crate() {
		check("a crate", accept(SAMPLES, SPOTS[0][0], SPOTS[0][1]) == null && isOn(SAMPLES));
		int seen = unveil(outside(70, 0), 1200, p -> one(p, Crate.class) != null && foes(p).size() >= 3);
		check("nobody sees it come (" + seen + ")", seen == 0);
		go(inSight());
		check("they fight", soon(400, p -> foes(p).stream().anyMatch(t -> t.getTarget() == p)));
		face(ask(p -> one(p, Crate.class).position()));
		shot("w1_crate");
		strike(9);
		Vec3 lies = ask(p -> one(p, Crate.class).position());
		picture("w2_crate_close", lies.add(0, 0.3, 0), 3.5, 60, 1.6);
		takeThere();
		check("taken (" + task() + ")", isWorn() && task().equals("retrieve.bring"));
		BlockPos site = ask(p -> Contracts.of(p).place()), end = settled();
		Vec3 half = on(site.getX() + (end.getX() - site.getX()) * 0.55, site.getZ() + (end.getZ() - site.getZ()) * 0.55);
		check("others on the way", unveil(half, 900, p -> foes(p).size() >= 2) >= 0);
		String them = people();
		check("on foot" + (them == null ? "" : ": " + them), them == null);
		strike(9);
		check("two of their own wait", unveil(on(end.getX() - (end.getX() - site.getX()) * 0.2, end.getZ() - (end.getZ() - site.getZ()) * 0.2), 900, p -> mates(p).size() == 2) >= 0);
		BlockPos last = settled();
		String wrong = ask(p -> wrong(p.level().getServer().overworld(), last));
		check("on sensible ground too (" + land(last) + ")" + (wrong == null ? "" : ": " + wrong), wrong == null);
		List<UUID> crew = all();
		int trust = ask(p -> Sides.of(p).trust());
		go(last.getX() + 2.5, last.getY() + 1, last.getZ() + 0.5);
		check("brought: over, and paid", soon(400, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		shot("w3_brought");
		gone("once it was brought", crew);
	}

	private String foesNow(BlockPos at) {
		return ask(p -> beacon(p) == null ? "no beacon" : foes(p).stream().map(f -> f.getType().toShortString() + " " + f.position() + " " + Math.round(f.distanceTo(beacon(p))) + " away, after " + (f.getTarget() == null ? null : f.getTarget().getType().toShortString() + ", sees " + f.hasLineOfSight(f.getTarget()) + ", way " + f.getNavigation().getPath()) + ", does " + f.action() + ", ground " + f.onGround()).toList().toString());
	}

	private void many() {
		int n = 0;
		for (int i = 0; i < 9; i++) {
			int[] spot = SPOTS[(i * 3 + 1) % SPOTS.length];
			if (accept(RELAY, spot[0], spot[1]) != null) continue;
			if (unveil(outside(70, 0), 1200, p -> beacon(p) != null) < 0) {
				i("contract stop");
				continue;
			}
			BlockPos at = ask(p -> beacon(p).blockPosition());
			go(outside(3, 3));
			if (!waveIs(1, "wave", 900) || unveil(null, 900, p -> foes(p).size() >= 3) < 0) {
				i("contract stop");
				continue;
			}
			String from = foesNow(at);
			int took = 0;
			for (; took < 1700 && !ask(p -> beacon(p) == null || beacon(p).getHealth() < beacon(p).getMaxHealth()); took += 10) {
				ctx.waitTicks(10);
				if (took >= 600 && took % 200 == 0) McuMod.LOGGER.info("[wave] {} at {} after {}: {}", i, at, took, foesNow(at));
			}
			McuMod.LOGGER.info("[wave] {} at {} ({}): {} ticks; at the start {}", i, at, land(at), took, from);
			if (took >= 600) {
				face(ask(p -> foes(p).isEmpty() ? beacon(p).position() : foes(p).getFirst().getEyePosition()));
				shot("wave" + i);
				picture("wave_far" + i, Vec3.atCenterOf(at), 14, 60, 12);
			}
			n++;
			i("contract stop");
		}
		check("places: " + n, n > 0);
	}

	private void transmitter() {
		check("a transmitter", accept(RELAY, SPOTS[1][0], SPOTS[1][1]) == null && isOn(RELAY));
		int seen = unveil(outside(70, 0), 1200, p -> beacon(p) != null);
		check("nobody sees it come (" + seen + ")", seen == 0);
		BlockPos at = ask(p -> beacon(p).blockPosition());
		String wrong = ask(p -> wrong(p.level().getServer().overworld(), at));
		check("on sensible ground (" + land(at) + ")" + (wrong == null ? "" : ": " + wrong), wrong == null);
		int trust = ask(p -> Sides.of(p).trust());
		List<UUID> crew = List.of();
		for (int wave = 1; wave <= 3; wave++) {
			go(outside(3, 3));
			int many = wave == 1 ? 3 : 4;
			check("wave " + wave, waveIs(wave, "wave", 900) && unveil(null, 900, p -> foes(p).size() >= many) >= 0);
			String them = people();
			check("on foot" + (them == null ? "" : ": " + them), them == null);
			// They have to find their way to it over that land.
			boolean reached = soon(900, p -> beacon(p).getHealth() < beacon(p).getMaxHealth());
			if (!reached) McuMod.LOGGER.info("[check] note: nobody hurts it: {} at {}, {}", ask(p -> p.position().toString()), at, ask(p -> foes(p).stream().map(f -> f + " " + f.distanceTo(beacon(p)) + ", after " + (f.getTarget() == null ? null : f.getTarget().getType().toShortString() + ", sees it " + f.hasLineOfSight(f.getTarget()) + ", way " + f.getNavigation().getPath())
					+ ", does " + f.action() + (f.onGround() ? "" : ", in the air")).toList().toString()));
			check("they get within reach of it", reached);
			if (wave == 1) {
				face(ask(p -> foes(p).isEmpty() ? beacon(p).position() : foes(p).getFirst().getEyePosition()));
				shot("w4_wave");
				picture("w5_transmitter", ask(p -> beacon(p).position()).add(0, 1, 0), 6, 60, 2.5);
			}
			crew = all();
			strike(9);
		}
		check("held: over, and paid", soon(200, p -> Contracts.of(p) == null) && ask(p -> Sides.of(p).trust()) == trust + 1);
		gone("once it was held", crew);
	}

	private void radio() {
		check("a radio to turn off", accept(RADIO, 0, 300) == null && isOn(RADIO));
		BlockPos place = ask(p -> Contracts.of(p).place());
		double away = ask(p -> Math.hypot(p.getX() - place.getX(), p.getZ() - place.getZ()));
		check("in a base of this world (" + Math.round(away) + " blocks away)", away < 2000);
		int seen = unveil(on(place.getX() + 0.5, place.getZ() + 40.5), 1200, p -> foes(p).size() >= 2);
		check("two more than usual, unseen (" + seen + ")", seen == 0);
		BlockPos radio = ask(p -> {
			for (BlockPos pos : BlockPos.betweenClosed(place.offset(-20, -40, -20), place.offset(20, 80, 20))) {
				if (p.level().getBlockEntity(pos) instanceof TransmitterBlockEntity one && one.post() == Post.HYDRA_OUTPOST) return pos.immutable();
			}
			return null;
		});
		check("its radio is there: " + radio, radio != null);
		if (radio == null) return;
		go(on(radio.getX() + 0.5, radio.getZ() + 24.5));
		face(Vec3.atCenterOf(radio));
		shot("w6_outpost");
		check("there", soon(60, p -> Contracts.of(p).isThere()));
		int trust = ask(p -> Sides.of(p).trust());
		List<UUID> crew = all();
		check("turned off: over", turnOff(radio));
		check("and paid", ask(p -> Sides.of(p).trust()) == trust + 1 && ask(p -> p.level().getBlockState(radio).getValue(TransmitterBlock.SILENT)));
		gone("once it was off", crew);
	}
}
