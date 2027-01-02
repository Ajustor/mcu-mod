package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.Universes;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** The other universes. */
final class MultiverseScenes extends HeroScenes {

	MultiverseScenes(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		super(ctx, sp, 100);
	}

	static void play(ClientGameTestContext ctx) {
		String part = Played.part("");
		net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed("20270102")).create()) {
			MultiverseScenes scenes = new MultiverseScenes(ctx, sp);
			if ("weigh".equals(part)) scenes.universes();
			else if ("rift".equals(part)) scenes.rift();
			else scenes.breacher();
			save = sp.getWorldSave();
			failed = scenes.failures;
		}
		if (part.isEmpty()) try (TestSingleplayerContext sp = save.open()) {
			MultiverseScenes scenes = new MultiverseScenes(ctx, sp);
			scenes.reopened();
			failed += scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failed);
	}

	private static int failed;
	private net.minecraft.core.BlockPos machine;

	private com.mcumod.phases.multiverse.BreacherBlockEntity breacher(net.minecraft.server.level.ServerPlayer p) {
		return (com.mcumod.phases.multiverse.BreacherBlockEntity) p.level().getServer().overworld().getBlockEntity(machine);
	}

	private void touch() {
		server(p -> p.level().getBlockState(machine).useWithoutItem(p.level(), p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(machine), net.minecraft.core.Direction.NORTH, machine, false)));
		check("its screen opens", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.BreacherScreen)));
	}

	/** Where that is on the screen of the machine: the line of a universe, or the key for -1. */
	private void press(int line) {
		ctx.runOnClient(mc -> {
			var screen = mc.gui.screen();
			double left = (screen.width - 240) / 2.0, top = Math.max(4, (screen.height - 176) / 2);
			double x = line < 0 ? left + 200 : left + 100, y = line < 0 ? top + 176 - 20 : top + 32 + line * 24 + 10;
			var click = new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(1, 0));
			screen.mouseClicked(click, false);
			screen.mouseReleased(click);
		});
		ctx.waitTicks(15);
	}

	private void wish(int what) {
		ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.mcumod.phases.multiverse.BreacherPayload.Wish(machine, what)));
		ctx.waitTicks(10);
	}

	private void leave() {
		ctx.runOnClient(mc -> mc.gui.screen().onClose());
		ctx.waitTicks(2);
	}

	private boolean in(int universe) {
		return test(p -> Universes.of(p.level()) == universe) && ctx.computeOnClient(mc -> mc.level != null && Universes.of(mc.level) == universe);
	}

	/** A floor high in the sky, the machine on it, a hero in front of its way. */
	private void breacher() {
		server(p -> {
			ServerLevel level = p.level();
			machine = new net.minecraft.core.BlockPos(0, 160, 0);
			for (var pos : net.minecraft.core.BlockPos.betweenClosed(-6, 159, -12, 6, 159, 4)) level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
			level.setBlockAndUpdate(machine, com.mcumod.phases.multiverse.MultiverseModule.BREACHER.defaultBlockState());
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			p.teleport(new TeleportTransition(level, new Vec3(0.5, 160, -7.5), Vec3.ZERO, 0, 12, TeleportTransition.DO_NOTHING));
		});
		ctx.waitTicks(60);
		shot("machine");
		server(p -> p.teleport(new TeleportTransition(p.level(), new Vec3(0.5, 160, -4.5), Vec3.ZERO, 0, 12, TeleportTransition.DO_NOTHING))); // within reach
		ctx.waitTicks(20);
		wish(2);
		check("a message from whoever never touched it is not heard", test(p -> breacher(p).aim() == 1));
		touch();
		press(-1);
		shot("screen_empty");
		check("without current it stays shut", !test(p -> breacher(p).isOpen()) && !on(s -> Universes.isOpen(s, 1)));
		check("current goes in", test(p -> {
			try (var t = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
				long in = team.reborn.energy.api.EnergyStorage.SIDED.find(p.level(), machine, net.minecraft.core.Direction.DOWN).insert(Long.MAX_VALUE, t);
				t.commit();
				return in == com.mcumod.phases.multiverse.BreacherRules.CAPACITY;
			}
		}));
		check("it leads to the second universe", test(p -> breacher(p).aim() == 1));
		ctx.waitTicks(15);
		press(0);
		check("never to where one is", test(p -> breacher(p).aim() == 1));
		press(2);
		check("one line, and it leads to the third", test(p -> breacher(p).aim() == 2));
		press(1);
		shot("screen_ready");
		press(-1);
		check("it opens", until(700, () -> test(p -> breacher(p).isOpen())));
		check("for a lot of current", test(p -> breacher(p).power().amount <= com.mcumod.phases.multiverse.BreacherRules.CAPACITY - com.mcumod.phases.multiverse.BreacherRules.OPENING));
		ctx.waitTicks(20);
		press(2);
		check("open, it leads nowhere else", test(p -> breacher(p).aim() == 1));
		shot("screen_open");
		leave();
		ctx.waitTicks(40);
		shot("open");
		check("a little more every tick", test(p -> breacher(p).isOpen() && breacher(p).power().amount < 100_000));
		stones(0);
		walk();
		check("one walks into the second universe", until(200, () -> in(1)));
		check("with what one carried", test(p -> p.getInventory().contains(stack -> stack.is(net.minecraft.world.item.Items.DIAMOND) && stack.getCount() == 7)));
		ctx.waitTicks(60);
		shot("beyond");
		check("its ground is another one", on(s -> ground(s.overworld()) != ground(s.getLevel(Universes.in(Level.OVERWORLD, 1)))));
		stones(1);
		nether();
		back();
		check("one walks back into ours", until(200, () -> in(0)));
		server(p -> breacher(p).power().amount = com.mcumod.phases.multiverse.BreacherRules.UPKEEP * 10);
		check("without current it closes", until(60, () -> !test(p -> breacher(p).isOpen())) && until(20, () -> test(p -> p.level().getEntitiesOfClass(com.mcumod.phases.phase2.entity.SlingPortal.class, new net.minecraft.world.phys.AABB(machine).inflate(12)).isEmpty())));
		server(p -> p.teleport(new TeleportTransition(p.level().getServer().getLevel(Universes.in(com.mcumod.phases.phase3.asgard.Asgard.KEY, 1)), Vec3.atBottomCenterOf(com.mcumod.core.portal.Realms.get(McuMod.id("asgard")).orElseThrow().arrival().apply(p.level()).place().pos()), Vec3.ZERO, 180, 0, TeleportTransition.DO_NOTHING)));
		check("the Asgard of the second", until(300, () -> in(1)) && test(p -> com.mcumod.phases.phase3.asgard.Asgard.isAsgard(p.level())));
		ctx.waitTicks(80);
		shot("asgard");
	}

	private com.mcumod.phases.phase2.entity.SlingPortal way(int universe) {
		return on(s -> StreamSupport.stream(s.getLevel(Universes.in(Level.OVERWORLD, universe)).getAllEntities().spliterator(), false)
				.filter(com.mcumod.phases.phase2.entity.SlingPortal.class::isInstance).map(com.mcumod.phases.phase2.entity.SlingPortal.class::cast).findFirst().orElse(null));
	}

	private boolean torn(int universe) {
		return on(s -> StreamSupport.stream(s.getLevel(Universes.in(Level.OVERWORLD, universe)).getAllEntities().spliterator(), false).anyMatch(com.mcumod.phases.multiverse.SkyRift.class::isInstance));
	}

	/** A floor wide enough for a rift to find room, and the hero in the middle. */
	private void floor(int universe) {
		server(p -> {
			ServerLevel level = p.level().getServer().getLevel(Universes.in(Level.OVERWORLD, universe));
			for (var pos : net.minecraft.core.BlockPos.betweenClosed(-48, 159, -48, 48, 159, 48)) level.setBlock(pos, net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState(), 2);
			p.teleport(new TeleportTransition(level, new Vec3(0.5, 160, 0.5), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
		});
		ctx.waitTicks(60);
	}

	/** In front of the way, and on through it. */
	private void through(com.mcumod.phases.phase2.entity.SlingPortal way, double from) {
		through(way, from, 0);
	}

	private void through(com.mcumod.phases.phase2.entity.SlingPortal way, double from, float pitch) {
		server(p -> {
			Vec3 out = way.frame().normal();
			p.teleport(new TeleportTransition(p.level(), way.position().add(out.scale(from)), Vec3.ZERO, (float) Math.toDegrees(Math.atan2(out.x, -out.z)), pitch, TeleportTransition.DO_NOTHING));
		});
	}

	private void rift() {
		floor(0);
		sp.getServer().runCommand("gamerule mcu:spontaneous_invasions false"); // only those called here
		server(p -> p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL));
		check("not before a snap", !test(com.mcumod.phases.multiverse.Rifts::open));
		server(p -> {
			var set = com.mcumod.phases.phase2.stone.GauntletStones.EMPTY;
			for (int i = 0; i < 6; i++) set = set.with(i);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.mcumod.phases.phase2.stone.InfinityGauntletItem.put(new net.minecraft.world.item.ItemStack(com.mcumod.phases.phase2.item.Phase2Items.INFINITY_GAUNTLET), set));
			com.mcumod.phases.phase2.stone.GauntletAbilities.pick(p, com.mcumod.core.network.StonePickPayload.SNAP);
		});
		boolean heard = until(200, () -> on(com.mcumod.phases.multiverse.Rifts::wasSnapped));
		check("the fingers snap, and the world remembers", heard);
		server(p -> {
			p.getInventory().clearContent();
			p.removeAllEffects();
			p.setHealth(p.getMaxHealth());
		});
		check("the sky tears", test(com.mcumod.phases.multiverse.Rifts::open));
		check("only once at a time", !test(com.mcumod.phases.multiverse.Rifts::open));
		check("a way opens below", until(700, () -> torn(0) && way(0) != null));
		var way = way(0);
		if (way == null) return;
		through(way, 34, -28);
		ctx.waitTicks(80);
		shot("rift_sky");
		through(way, 5);
		ctx.waitTicks(40);
		shot("rift_way");
		through(way, 2.5);
		forward();
		check("one walks into another universe", until(200, () -> test(p -> Universes.of(p.level()) != 0)));
		int there = on(s -> Universes.of(s.getPlayerList().getPlayers().getFirst().level()));
		sp.getServer().runCommand("mcu rift close");
		check("it closes behind, on both sides", until(200, () -> !torn(0) && way(0) == null && way(there) == null));
		check("and one is still over there", test(p -> Universes.of(p.level()) == there));
		floor(there);
		check("the sky tears there too", test(com.mcumod.phases.multiverse.Rifts::open) && until(700, () -> torn(there) && way(there) != null));
		var home = way(there);
		if (home == null) return;
		check("and leads home", home.exit().filter(exit -> exit.dimension().equals(Level.OVERWORLD)).isPresent());
		through(home, 2.5);
		forward();
		check("one is back in ours", until(200, () -> in(0)));
	}

	private static long ground(ServerLevel level) {
		long all = 0;
		for (int x = 0; x < 4; x++) {
			level.getChunk(x * 4, 0);
			all = all * 400 + level.getHeight(Heightmap.Types.OCEAN_FLOOR, x * 64, 0);
		}
		return all;
	}

	private void walk() {
		server(p -> {
			p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
			p.teleport(new TeleportTransition(p.level(), new Vec3(0.5, 160, -4.5), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
		});
		forward();
	}

	/** Back through the other end, from in front of it. */
	private void back() {
		server(p -> {
			ServerLevel there = p.level().getServer().getLevel(Universes.in(Level.OVERWORLD, 1));
			var end = java.util.stream.StreamSupport.stream(there.getAllEntities().spliterator(), false).filter(com.mcumod.phases.phase2.entity.SlingPortal.class::isInstance).findFirst();
			McuMod.LOGGER.info("[universe] the other end: {}", end);
			end.ifPresent(e -> {
				var out = ((com.mcumod.phases.phase2.entity.SlingPortal) e).frame().normal();
				for (int i = 0; i < 4; i++) for (int side = -1; side < 2; side++) there.setBlockAndUpdate(e.blockPosition().below().offset((int) Math.round(out.x * i + out.z * side), 0, (int) Math.round(out.z * i + out.x * side)), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
				p.teleport(new TeleportTransition(there, e.position().add(out.scale(2.5)), Vec3.ZERO, (float) Math.toDegrees(Math.atan2(out.x, -out.z)), 0, TeleportTransition.DO_NOTHING));
			});
		});
		ctx.waitTicks(60);
		forward();
	}

	private void forward() {
		ctx.waitTicks(20);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(25);
		ctx.getInput().releaseKey(options -> options.keyUp);
	}

	/** Each universe has its own six. */
	private void stones(int universe) {
		server(p -> p.getInventory().add(com.mcumod.phases.phase2.stone.InfinityStone.POWER.bare(universe)));
		check("the stone of universe " + (universe + 1) + " is known there", until(60, () -> on(s -> com.mcumod.phases.phase2.stone.UniqueStones.isFound(s.getLevel(Universes.in(Level.OVERWORLD, universe)), com.mcumod.phases.phase2.stone.InfinityStone.POWER))));
		if (universe == 0) check("and not in the other", !on(s -> com.mcumod.phases.phase2.stone.UniqueStones.isFound(s.getLevel(Universes.in(Level.OVERWORLD, 1)), com.mcumod.phases.phase2.stone.InfinityStone.POWER)));
		server(p -> p.getInventory().clearOrCountMatchingItems(stack -> stack.is(com.mcumod.phases.phase2.stone.InfinityStone.POWER.bare()), false, -1, p.inventoryMenu.getCraftSlots())); // bare, it would kill
		if (universe == 0) return;
		for (int mixed = 0; mixed < 2; mixed++) {
			int one = mixed;
			check(one == 0 ? "six of that universe snap there" : "one of ours among them, and nothing answers", test(p -> {
				var set = com.mcumod.phases.phase2.stone.GauntletStones.EMPTY;
				for (int i = 0; i < 6; i++) set = set.with(i, i == 2 ? 1 - one : 1);
				var before = p.getMainHandItem();
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.mcumod.phases.phase2.stone.InfinityGauntletItem.put(new net.minecraft.world.item.ItemStack(com.mcumod.phases.phase2.item.Phase2Items.INFINITY_GAUNTLET), set));
				boolean can = com.mcumod.phases.phase2.stone.GauntletAbilities.pick(p, com.mcumod.core.network.StonePickPayload.SNAP) == com.mcumod.core.abilities.CastResult.SUCCESS;
				com.mcumod.phases.phase2.stone.GauntletAbilities.pick(p, com.mcumod.core.network.StonePickPayload.OPEN_FINGERS);
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, before);
				return can == (one == 0);
			}));
		}
	}

	/** Its portals lead to its own Nether, and back. */
	private void nether() {
		check("its nether portals stay in it", on(s -> {
			ServerLevel there = s.getLevel(Universes.in(Level.OVERWORLD, 1)), below = s.getLevel(Universes.in(Level.NETHER, 1));
			var player = s.getPlayerList().getPlayers().getFirst();
			var portal = (net.minecraft.world.level.block.Portal) net.minecraft.world.level.block.Blocks.NETHER_PORTAL;
			var down = portal.getPortalDestination(there, player, player.blockPosition());
			var end = ((net.minecraft.world.level.block.Portal) net.minecraft.world.level.block.Blocks.END_PORTAL).getPortalDestination(there, player, player.blockPosition());
			var out = ((net.minecraft.world.level.block.Portal) net.minecraft.world.level.block.Blocks.END_PORTAL).getPortalDestination(s.getLevel(Universes.in(Level.END, 1)), player, net.minecraft.core.BlockPos.ZERO);
			return down != null && down.newLevel() == below && end != null && end.newLevel() == s.getLevel(Universes.in(Level.END, 1)) && out != null && out.newLevel() == there;
		}));
	}

	/** The game was left from the second universe. */
	private void reopened() {
		ctx.waitTicks(40);
		check("back in the game, still in the second universe", until(200, () -> in(1)) && test(p -> com.mcumod.phases.phase3.asgard.Asgard.isAsgard(p.level())));
		check("the third was never opened", !on(s -> Universes.isOpen(s, 2)));
		check("its stone is still known", on(s -> com.mcumod.phases.phase2.stone.UniqueStones.isFound(s.getLevel(Universes.in(Level.OVERWORLD, 1)), com.mcumod.phases.phase2.stone.InfinityStone.POWER)));
	}

	private <T> T on(java.util.function.Function<MinecraftServer, T> what) {
		List<T> out = new ArrayList<>();
		sp.getServer().runOnServer(s -> out.add(what.apply(s)));
		return out.getFirst();
	}

	/** What the server spends on a tick, and what it holds, once things have settled. */
	private void weigh(String when) {
		ctx.waitTicks(120);
		double ms = on(s -> s.getAverageTickTimeNanos() / 1e6);
		System.gc();
		long held = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
		McuMod.LOGGER.info("[weigh] {}: {} ms a tick, {} MB", when, String.format("%.3f", ms), held);
	}

	private void universes() {
		weigh("one universe");
		for (int n = 1; n < 3; n++) {
			int universe = n;
			long took = on(s -> {
				long from = System.nanoTime();
				Universes.open(s, universe);
				return (System.nanoTime() - from) / 1_000_000;
			});
			McuMod.LOGGER.info("[weigh] opening {} took {} ms", n, took);
			check("universe " + n + " is open", on(s -> Universes.isOpen(s, universe)));
			weigh((n + 1) + " universes");
		}
		check("each has as many worlds", on(s -> StreamSupport.stream(s.getAllLevels().spliterator(), false).filter(level -> Universes.of(level) == 1).count()
				== StreamSupport.stream(s.getAllLevels().spliterator(), false).filter(level -> Universes.of(level) == 0).count()));
		check("each its seed", on(s -> StreamSupport.stream(s.getAllLevels().spliterator(), false).map(ServerLevel::getSeed).distinct().count()) == 3);
		for (var world : List.of(Level.NETHER, com.mcumod.phases.phase3.space.Space.KEY, Level.OVERWORLD)) {
			server(p -> {
				ServerLevel there = p.level().getServer().getLevel(Universes.in(world, 1));
				there.getChunkAt(net.minecraft.core.BlockPos.ZERO);
				int top = world == Level.NETHER ? 70 : Math.max(there.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0), 100) + 1;
				p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
				p.teleport(new TeleportTransition(there, new Vec3(0.5, top, 0.5), Vec3.ZERO, 0, 20, TeleportTransition.DO_NOTHING));
			});
			check("the player is in " + world.identifier().getPath() + " of the second", until(300, () -> ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension().equals(Universes.in(world, 1)))));
			ctx.waitTicks(60);
			shot("u_" + world.identifier().getPath());
		}
		weigh("walking in the second");
	}
}
