package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.Leaving;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.McuCodecs;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Whoever leaves in the middle of their powers: a gunner whose weapons all fire, a king with his guards. The end of a connection
 * is told by the thread of the network, whatever the server is doing then: that thread may touch nothing of the world.
 */
final class LeavingScenes extends HeroScenes {

	private static final String GUNNER = "Gunner", KING = "King";

	private record Gone(String name, boolean onServer, boolean still) {
	}

	/** Who was said to leave, by which thread, and whether they were still in the world. */
	private static final ConcurrentLinkedQueue<Gone> GONE = new ConcurrentLinkedQueue<>();
	private static boolean registered;

	private LeavingScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if (!registered) Leaving.listen(player -> GONE.add(new Gone(player.getPlainTextName(), player.level().getServer().isSameThread(), !player.isRemoved())));
		registered = true;
		int failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			LeavingScenes scenes = in(ctx, sp);
			scenes.leaves("cut off", false, false);
			scenes.leaves("cut off while dead", true, false);
			scenes.leaves("cut off on their way to another world", false, true);
			scenes.thrownOut();
			scenes.join();
			sp.getServer().runOnServer(s -> Doll.slow(player(s, GUNNER)));
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			LeavingScenes scenes = in(ctx, sp);
			scenes.failures = failures;
			scenes.told("the game is closed");
			scenes.stored("the game is closed", true);
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private static LeavingScenes in(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getConnection().waitForChunksRender();
		LeavingScenes scenes = new LeavingScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
		scenes.command("gamerule spawn_mobs false");
		return scenes;
	}

	// ------------------------------------------------------------------------------------------------ how they leave

	private void leaves(String how, boolean dead, boolean away) {
		join();
		String[] seen = sp.getServer().computeOnServer(s -> {
			ServerPlayer gunner = player(s, GUNNER), king = player(s, KING);
			for (ServerPlayer one : List.of(gunner, king)) {
				if (dead) one.kill(one.level());
				if (away) one.teleportTo(s.getLevel(Level.NETHER), 200, 100, 40, Set.of(), 0, 0, false);
			}
			// The server is held here, as it may be anywhere, while the network says that they are gone.
			String before = world(s);
			Thread network = new Thread(() -> {
				Doll.cut(gunner);
				Doll.cut(king);
			}, "the network of " + how);
			network.start();
			try {
				network.join(20_000);
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
			return new String[] {before, world(s), network.isAlive() + ""};
		});
		check(how + ", nothing moves while the server is busy: " + (seen[0].equals(seen[1]) ? "the same" : seen[0] + " became " + seen[1]), seen[0].equals(seen[1]) && seen[2].equals("false"));
		gone(how, !dead);
	}

	private void thrownOut() {
		String how = "thrown out";
		join();
		sp.getServer().runOnServer(s -> {
			for (String name : List.of(GUNNER, KING)) player(s, name).connection.disconnect(Component.literal("out"));
		});
		gone(how, true);
	}

	private void gone(String how, boolean hot) {
		check(how + ", they leave the game", until(200, () -> sp.getServer().computeOnServer(s -> player(s, GUNNER) == null && player(s, KING) == null)));
		ctx.waitTicks(10); // time enough to be told a second time
		told(how);
		check(how + ", no guard stays behind", sp.getServer().computeOnServer(LeavingScenes::guards) == 0);
		stored(how, hot);
	}

	private void told(String how) {
		List<Gone> gone = GONE.stream().filter(one -> one.name.equals(GUNNER) || one.name.equals(KING)).toList();
		check(how + ", it is said once of each, by the server, while they are there: " + gone, gone.size() == 2 && !gone.get(0).name.equals(gone.get(1).name) && gone.stream().allMatch(one -> one.onServer && one.still));
	}

	/** What the weapons cost, whichever way they stop, is in what is kept of the player. */
	private void stored(String how, boolean hot) {
		float heat = sp.getServer().computeOnServer(s -> s.getPlayerList().loadPlayerData(Doll.id(GUNNER))
				.flatMap(tag -> tag.getCompound("fabric:attachments")).flatMap(all -> all.getCompound(McuAttachments.RESOURCES.identifier().toString()))
				.flatMap(tag -> McuCodecs.RESOURCE_POOL.parse(NbtOps.INSTANCE, tag).result()).map(pool -> pool.get(ResourceType.OVERHEAT)).orElse(-1f));
		check(how + ", what they did is kept: " + heat + " heat", hot ? heat >= ResourceType.OVERHEAT.max() : heat >= 0);
	}

	// ------------------------------------------------------------------------------------------------ who they are

	/** Two more players, in the middle of what they do. */
	private void join() {
		sp.getServer().runOnServer(s -> {
			for (String name : List.of(GUNNER, KING)) {
				ServerPlayer one = Doll.connect(s, name);
				one.snapTo(name.equals(KING) ? 40.5 : 20.5, y, 0.5, 180, 0);
				one.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
				String path = name.equals(KING) ? "panther" : "iron_man";
				HeroPowers.grantPath(one, path);
				HeroPowers.addXp(one, path, 1_000_000);
				one.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(one).buy(SkillTree.get(name.equals(KING) ? PantherTactics.ROYAL_GUARD.path() : Artillery.GUNNER)));
				maxOut(one, path);
				if (name.equals(GUNNER)) dress(one, Phase1Suits.MARK_VII);
				one.removeAttached(McuAttachments.COOLDOWNS);
				fill(one);
			}
		});
		ctx.waitTicks(5);
		String cast = sp.getServer().computeOnServer(s -> {
			GONE.clear();
			ServerPlayer gunner = player(s, GUNNER), king = player(s, KING);
			fill(gunner);
			Object said = McuCore.PIPELINE.cast(Artillery.SALVO, new AbilityContext(new ServerPlayerCaster(gunner), ActionSlot.ULTIMATE, AbilitySource.INNATE, 1));
			Wakandan.called(king.level(), king, PantherTactics.GUARD_TICKS);
			return said.toString();
		});
		ctx.waitTicks(5);
		String now = sp.getServer().computeOnServer(LeavingScenes::world);
		check("one fires and one is guarded (" + cast + "): " + now, sp.getServer().computeOnServer(s -> Artillery.isFiring(player(s, GUNNER)) && player(s, GUNNER).getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.OVERHEAT) < ResourceType.OVERHEAT.max() && guards(s) == 2));
	}

	private static ServerPlayer player(MinecraftServer server, String name) {
		return server.getPlayerList().getPlayerByName(name);
	}

	private static int guards(MinecraftServer server) {
		int guards = 0;
		for (ServerLevel level : server.getAllLevels()) for (EntityType<Wakandan> type : List.of(WakandaEntities.SPEAR_GUARD, WakandaEntities.SHIELD_GUARD)) guards += level.getEntities(type, guard -> true).size();
		return guards;
	}

	/** All there is in it, and what these two are up to. */
	private static String world(MinecraftServer server) {
		Set<String> all = new TreeSet<>();
		for (ServerLevel level : server.getAllLevels()) for (Entity entity : level.getAllEntities()) all.add(entity.getType().toShortString() + " " + entity.getId());
		for (ServerPlayer one : server.getPlayerList().getPlayers()) all.add(one.getPlainTextName() + " firing " + Artillery.isFiring(one) + " heat " + one.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.OVERHEAT));
		return all.toString();
	}
}
