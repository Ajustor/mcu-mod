package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.phases.dormammu.BookPowers;
import com.mcumod.phases.dormammu.BookRules;
import com.mcumod.phases.dormammu.BreachRules;
import com.mcumod.phases.dormammu.BreachState;
import com.mcumod.phases.dormammu.Breaches;
import com.mcumod.phases.dormammu.DormammuItems;
import com.mcumod.phases.dormammu.DormammuModule;
import com.mcumod.phases.dormammu.LoopRules;
import com.mcumod.phases.dormammu.LoopRules.Kind;
import com.mcumod.phases.dormammu.LoopRules.Phase;
import com.mcumod.phases.dormammu.LoopState;
import com.mcumod.phases.dormammu.TimeLoop;
import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.dormammu.dark.DarkPlan;
import com.mcumod.phases.dormammu.entity.DarkAnchor;
import com.mcumod.phases.dormammu.entity.DarkRift;
import com.mcumod.phases.dormammu.entity.DormammuEntities;
import com.mcumod.phases.dormammu.entity.Kaecilius;
import com.mcumod.phases.dormammu.entity.Zealot;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.synth.OwnBody;
import com.mcumod.phases.phase2.synth.SynthMind;
import com.mcumod.phases.phase2.synth.Synthezoid;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.story.Stories;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** The fourth act on the side of the Sanctum: the zealots, a breach, Kaecilius, the loop, the book. Short parts, one MCU_PART each. */
final class DormammuFights extends HydraFights {

	private DormammuFights(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "breach" -> twice(ctx, DormammuFights::new, DormammuFights::breach, null);
			case "kaecilius" -> twice(ctx, DormammuFights::new, DormammuFights::kaecilius, null);
			case "above" -> twice(ctx, DormammuFights::new, DormammuFights::above, null);
			case "loop" -> twice(ctx, DormammuFights::new, DormammuFights::loop, null);
			case "rewards" -> twice(ctx, DormammuFights::new, DormammuFights::rewards, DormammuFights::rewardsAgain);
			case "reload" -> twice(ctx, DormammuFights::new, DormammuFights::leaving, DormammuFights::leavingAgain);
			case "bodies" -> hard(ctx);
			case "story" -> twice(ctx, DormammuFights::new, DormammuFights::chapter, null);
			case "rifts" -> twice(ctx, DormammuFights::new, DormammuFights::rifts, null);
			case "strays" -> twice(ctx, DormammuFights::new, DormammuFights::strays, null);
			case "spirit" -> twice(ctx, DormammuFights::new, DormammuFights::spirit, null);
			case "face" -> twice(ctx, DormammuFights::new, DormammuFights::himself, null);
			default -> twice(ctx, DormammuFights::new, DormammuFights::look, null);
		}
	}

	/** In a world where one dies once. */
	private static void hard(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().adjustSettings(w -> w.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.HARDCORE)).create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0));
			DormammuFights scenes = new DormammuFights(ctx, sp, ground);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamemode survival @a"}) scenes.command(command);
			scenes.bodies();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private LoopState state() {
		return sp.getServer().computeOnServer(s -> TimeLoop.state(s.getLevel(DarkDimension.KEY)));
	}

	private boolean phase(Phase phase, int ticks) {
		return within(ticks, p -> {
			LoopState now = TimeLoop.state(p.level().getServer().getLevel(DarkDimension.KEY));
			return now != null && now.phase() == phase;
		});
	}

	private boolean isDark() {
		return test(p -> DarkDimension.isDark(p.level()));
	}

	/** Everything a death could cost, on one line. */
	private String belongings() {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			StringBuilder out = new StringBuilder("xp ").append(p.experienceLevel).append('+').append(Math.round(p.experienceProgress * 100));
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty()) out.append(' ').append(i).append(':').append(p.getInventory().getItem(i)).append('/').append(p.getInventory().getItem(i).getDamageValue());
			p.getActiveEffects().stream().map(e -> e.getEffect().getRegisteredName()).sorted().forEach(e -> out.append(' ').append(e));
			return out.toString();
		});
	}

	private void burden() {
		command("clear @a");
		command("give @a minecraft:diamond 17");
		command("give @a minecraft:golden_apple 3");
		for (String piece : new String[]{"head", "chest", "legs", "feet"}) command("item replace entity @a armor." + piece + " with minecraft:diamond_" + switch (piece) {
			case "head" -> "helmet";
			case "chest" -> "chestplate";
			case "legs" -> "leggings";
			default -> "boots";
		});
		command("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
		command("experience set @a 12 levels");
		command("effect give @a minecraft:speed infinite 0 true");
		ctx.waitTicks(4);
	}

	private void enter() {
		server(DarkDimension::enter);
		ctx.waitTicks(60);
	}

	private void at(double x, double up, double z) {
		server(p -> p.teleportTo(x + 0.5, DarkPlan.FLOOR + up, z + 0.5));
		ctx.waitTicks(2);
	}

	/** Straight to that tick of the loop. */
	private void hasten(int clock, int weary, int loops) {
		sp.getServer().runOnServer(s -> TimeLoop.hasten(clock, weary, loops));
	}

	private <T extends Mob> void bring(EntityType<T> type, double x, double z, float turn) {
		server(p -> {
			T one = type.create(p.level(), EntitySpawnReason.COMMAND);
			one.setNoAi(true);
			one.snapTo(x, high, z, 180 + turn, 0);
			one.setYBodyRot(180 + turn);
			one.setYHeadRot(180 + turn);
			p.level().addFreshEntity(one);
		});
	}

	// ------------------------------------------------------------------------------------------------ look

	private void look() {
		ground(0, 0, 40);
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		for (float turn : new float[]{0, 45, 90, 180}) {
			server(p -> p.level().getEntitiesOfClass(Zealot.class, p.getBoundingBox().inflate(60)).forEach(Entity::discard));
			bring(DormammuEntities.ZEALOT, -1.1, 4.4, turn);
			bring(DormammuEntities.ADEPT, 1.1, 4.4, turn);
			put(0, high + 0.1, 0.6);
			face(new Vec3(0, high + 1.1, 4.4));
			settle();
			shot("p_" + (int) turn);
		}
		server(p -> p.level().getEntitiesOfClass(Zealot.class, p.getBoundingBox().inflate(60)).forEach(Entity::discard));
		server(p -> {
			for (DarkRift.Kind kind : DarkRift.Kind.values()) DarkRift.open(p.level(), new Vec3((kind.ordinal() - 1) * 3.2, high, 7), kind, DarkRift.LONG).setYRot(0);
		});
		ctx.waitTicks(30);
		face(new Vec3(0, high + 1.4, 7));
		settle();
		shot("q_rifts");
	}

	/** Kaecilius from close, then what Dormammu shows of what he is about to do, and what drawing him costs. */
	private void himself() {
		ground(0, 0, 40);
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		for (float turn : new float[]{20, 90, 200}) {
			server(p -> p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(60)).forEach(Entity::discard));
			bring(DormammuEntities.ADEPT, -1.2, 3.6, turn);
			bring(DormammuEntities.KAECILIUS, 0.6, 3.2, turn);
			put(-0.2, high + 0.1, 1.2);
			face(new Vec3(0, high + 1.15, 3.6));
			settle();
			shot("k_" + (int) turn);
		}
		command("gamemode creative @a"); // he does not wake for a mere spectator
		enter();
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		at(0, 1, DarkPlan.ARRIVAL_Z + 4);
		face(new Vec3(0.5, DarkPlan.FACE_Y - 4, DarkPlan.FACE_Z));
		shot("f00_wakes");
		check("the loop begins", phase(Phase.LOOP, 260));
		LoopState now = state();
		hasten(0, 0, 0);
		ctx.waitTicks(12);
		shot("f01_quiet");
		for (Kind kind : Kind.values()) {
			LoopRules.Beat beat = LoopRules.script(now.seed()).stream().filter(b -> b.kind() == kind).findFirst().orElseThrow();
			hasten(beat.at(), 0, 0);
			ctx.waitTicks(kind.sign - 6);
			shot("f02_" + kind.name().toLowerCase(java.util.Locale.ROOT) + "_sign");
			ctx.waitTicks(12);
			shot("f03_" + kind.name().toLowerCase(java.util.Locale.ROOT));
		}
		double cost = ctx.computeOnClient(mc -> com.mcumod.client.render.dormammu.DormammuView.cost());
		check("his face is cheap to draw (" + Math.round(cost * 100) / 100.0 + " ms a frame)", cost < 4);
		at(-15, 1, 2);
		face(new Vec3(0.5, DarkPlan.FACE_Y, DarkPlan.FACE_Z));
		ctx.waitTicks(10);
		shot("f04_aside");
		hasten(200, LoopRules.WEARY - 6, 7);
		command("gamemode survival @a");
		command("damage @p 1000 minecraft:magic");
		ctx.waitTicks(12);
		face(new Vec3(0.5, DarkPlan.FACE_Y - 4, DarkPlan.FACE_Z));
		shot("f05_rewind");
		check("he has had enough", phase(Phase.BARGAIN, 60));
		at(0, 0, 9);
		face(new Vec3(0.5, DarkPlan.FACE_Y - 8, DarkPlan.FACE_Z));
		ctx.waitTicks(30);
		shot("f06_bargain");
		at(0, 0, 0);
		phase(Phase.GONE, 120);
		face(new Vec3(0.5, DarkPlan.FACE_Y - 4, DarkPlan.FACE_Z));
		ctx.waitTicks(12);
		shot("f07_goes");
	}

	// ------------------------------------------------------------------------------------------------ a breach

	private BreachState breachNow() {
		return sp.getServer().computeOnServer(s -> s.overworld().getAttached(DormammuModule.BREACH));
	}

	private boolean stage(BreachRules.Stage stage, int ticks) {
		return within(ticks, p -> {
			BreachState now = p.level().getServer().overworld().getAttached(DormammuModule.BREACH);
			return now != null && now.stage() == stage;
		});
	}

	/** Every block around: a breach must not change one of them. */
	private java.util.Map<BlockPos, String> blocks() {
		return sp.getServer().computeOnServer(s -> {
			java.util.Map<BlockPos, String> all = new java.util.HashMap<>();
			for (BlockPos at : BlockPos.betweenClosed(-26, high - 3, -26, 26, high + 8, 26)) all.put(at.immutable(), s.overworld().getBlockState(at).toString());
			return all;
		});
	}

	private void breakSeal(boolean sneaking) {
		command("item replace entity @a weapon.mainhand with mcu:sanctum_seal");
		ctx.waitTicks(3);
		if (sneaking) ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		use();
		if (sneaking) ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(3);
	}

	private void breach() {
		ground(0, 0, 40);
		command("gamerule random_tick_speed 0");
		command("fill -4 " + high + " 9 4 " + (high + 5) + " 9 minecraft:stone_bricks");
		command("fill -4 " + high + " 9 -4 " + (high + 5) + " 14 minecraft:stone_bricks");
		put(0.5, high, 0.5);
		command("difficulty peaceful");
		breakSeal(true);
		check("no breach in a peaceful world, and the seal is kept", breachNow() == null && has(DormammuItems.SEAL));
		command("difficulty normal");
		breakSeal(false);
		check("not by mistake", breachNow() == null && has(DormammuItems.SEAL));
		java.util.Map<BlockPos, String> before = blocks();
		breakSeal(true);
		check("a broken seal opens one, and is gone", breachNow() != null && !has(DormammuItems.SEAL));
		command("effect give @a minecraft:resistance infinite 4 true");
		ctx.waitTicks(120);
		face(new Vec3(0.5, high + 30, 14));
		settle();
		shot("b01_sky");
		check("three anchors", stage(BreachRules.Stage.OPEN, 200) && within(60, p -> p.level().getEntities(DormammuEntities.ANCHOR, Entity::isAlive).size() == 3));
		check("each with its guards", within(200, p -> p.level().getEntities(DormammuEntities.ZEALOT, Entity::isAlive).size() + p.level().getEntities(DormammuEntities.ADEPT, Entity::isAlive).size() == 9));
		Vec3 anchor = sp.getServer().computeOnServer(s -> s.overworld().getEntities(DormammuEntities.ANCHOR, Entity::isAlive).getFirst().position());
		put(anchor.x * 0.6, high, anchor.z * 0.6);
		face(anchor.add(0, 1.4, 0));
		settle();
		shot("b02_anchor");
		server(p -> p.level().getEntities(DormammuEntities.ANCHOR, Entity::isAlive).getFirst().hurtServer(p.level(), p.damageSources().playerAttack(p), 100));
		check("out of reach while it is guarded", breachNow().anchors().stream().allMatch(a -> a.left() == BreachRules.ANCHOR));
		ctx.waitTicks(400);
		put(0.5, high + 9, -16);
		face(new Vec3(0, high, 4));
		settle();
		shot("b03_veins");
		put(0.5, high, 3.5);
		face(new Vec3(0, high + 2, 9));
		settle();
		shot("b04_wall");
		slayGuards();
		check("nobody left to guard them", within(60, p -> p.level().getEntities(DormammuEntities.ANCHOR, Entity::isAlive).stream().noneMatch(DarkAnchor::isGuarded)));
		// Bare hands are enough.
		command("clear @a");
		check("bare hands break them", breakAnchors());
		check("it closes", stage(BreachRules.Stage.CLOSING, 40));
		var after = blocks();
		List<String> changed = before.keySet().stream().filter(at -> !before.get(at).equals(after.get(at))).map(at -> at.toShortString() + " " + before.get(at) + " -> " + after.get(at)).toList();
		check("not one block has changed " + changed.stream().limit(4).toList() + " of " + changed.size(), changed.isEmpty());
		check("and leaves a way into the mirror", within(60, p -> p.level().getEntities(DormammuEntities.RIFT, Entity::isAlive).stream().anyMatch(r -> r.kind() == DarkRift.Kind.MIRROR)));
		ctx.waitTicks(20);
		face(sp.getServer().computeOnServer(s -> s.overworld().getEntities(DormammuEntities.RIFT, Entity::isAlive).getFirst().getBoundingBox().getCenter()));
		settle();
		shot("b05_rift");
		check("nothing of it stays", within(200, p -> !p.level().hasAttached(DormammuModule.BREACH)));
	}

	private void slayGuards() {
		server(p -> {
			for (EntityType<Zealot> type : List.of(DormammuEntities.ZEALOT, DormammuEntities.ADEPT)) for (Zealot one : List.copyOf(p.level().getEntities(type, Entity::isAlive))) {
				one.damageCooldownTime = 0;
				one.hurtServer(p.level(), p.damageSources().playerAttack(p), 5000);
			}
		});
		ctx.waitTicks(10);
	}

	private boolean breakAnchors() {
		for (int i = 0; i < 60; i++) {
			Vec3 at = sp.getServer().computeOnServer(s -> {
				var all = s.overworld().getEntities(DormammuEntities.ANCHOR, Entity::isAlive);
				return all.isEmpty() ? null : all.getFirst().position();
			});
			if (at == null) return true;
			put(at.x, at.y, at.z + 2);
			face(at.add(0, 1.3, 0));
			hit();
			ctx.waitTicks(10);
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------------ through the mirror

	private static Object get(Object of, String field) {
		for (Class<?> c = of.getClass(); c != null; c = c.getSuperclass()) try {
			var f = c.getDeclaredField(field);
			f.setAccessible(true);
			return f.get(of);
		} catch (ReflectiveOperationException e) {
			// higher up
		}
		return "no " + field;
	}

	/** What the game does with the chunks around him, for whoever reads why nothing moves there any more. */
	private static String state(ServerPlayer p) {
		var level = p.level();
		StringBuilder out = new StringBuilder(level.dimension().identifier() + " " + p.position() + " at " + p.chunkPosition());
		for (var l : List.of(level.getServer().overworld(), level.getServer().getLevel(MirrorDimension.KEY))) {
			Object map = get(l.getChunkSource(), "chunkMap"), dist = get(map, "distanceManager");
			Object throttle = get(dist, "ticketDispatcher");
			out.append("\n  ").append(l.dimension().identifier()).append(" throttle ").append(get(throttle, "chunkPositionsInExecution")).append(" sleeping ").append(get(throttle, "sleeping")).append(" toRelease ").append(get(dist, "ticketsToRelease"))
					.append(" toUpdate ").append(((java.util.Set<?>) get(dist, "chunksToUpdateFutures")).size()).append(" players ").append(((java.util.Map<?, ?>) get(dist, "playersPerChunk")).keySet())
					.append(" pendingMain ").append(l.getChunkSource().getPendingTasksCount()).append(" pendingGen ").append(((java.util.Collection<?>) get(map, "pendingGenerationTasks")).size());
			for (String d : new String[]{"worldgenTaskDispatcher", "lightTaskDispatcher"}) out.append(" ").append(d).append(" sleeping ").append(get(get(map, d), "sleeping")).append(" work ").append(((net.minecraft.server.level.ChunkTaskDispatcher) get(map, d)).hasWork());
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
				long at = net.minecraft.world.level.ChunkPos.pack(p.chunkPosition().x() + x, p.chunkPosition().z() + z);
				Object holder = ((java.util.Map<?, ?>) get(map, "updatingChunkMap")).get(at);
				out.append("\n    ").append(x).append(",").append(z).append(": ").append(holder == null ? "none" : "level " + get(holder, "ticketLevel") + " old " + get(holder, "oldTicketLevel") + " full " + get(holder, "fullChunkFuture") + " ticking " + get(holder, "tickingChunkFuture") + " entity " + get(holder, "entityTickingChunkFuture") + " latest " + ((net.minecraft.server.level.ChunkHolder) holder).getLatestStatus())
						.append(" tickets ").append(((net.minecraft.world.level.TicketStorage) get(dist, "ticketStorage")).getTickets(at));
			}
		}
		return out.toString();
	}

	private void told(boolean fine) {
		if (!fine) server(p -> McuMod.LOGGER.info("[check] note: ticking {}, age {}, cooldown {}, {}; rifts {}", p.level().isPositionEntityTicking(p.blockPosition()), p.tickCount, p.getPortalCooldown(), state(p),
				p.level().getEntities(DormammuEntities.RIFT, r -> true).stream().map(r -> r.kind() + " " + r.position() + " age " + r.tickCount).toList()));
	}

	private boolean seen(java.util.function.Predicate<Kaecilius> how, int ticks) {
		return within(ticks, p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).stream().anyMatch(how));
	}

	private void kaecilius() {
		ground(0, 0, 40);
		put(0.5, high, 0.5);
		arm();
		command("effect give @a minecraft:resistance infinite 3 true");
		server(p -> DarkRift.open(p.level(), new Vec3(0.5, high, 6.5), DarkRift.Kind.MIRROR, DarkRift.LONG));
		ctx.waitTicks(40);
		put(0.5, high, 6.5);
		check("anybody can walk into the mirror", within(100, p -> MirrorDimension.isMirror(p.level())));
		check("a rift leads back out", within(100, p -> p.level().getEntities(DormammuEntities.RIFT, Entity::isAlive).stream().anyMatch(r -> r.kind() == DarkRift.Kind.BACK)));
		check("he waits beside it", seen(k -> true, 300));
		// Who fights beside the way out is thrown into it sooner or later, and all the rest would happen without him: it lets him by meanwhile.
		server(p -> p.setPortalCooldown(20000));
		boolean[] did = new boolean[3];
		int[] actions = {Kaecilius.BLADES, Kaecilius.FOLD, Kaecilius.WIND_UP};
		String[] names = {"blades", "fold", "rush"};
		int[] waits = {36, 34, 14};
		for (int round = 0; round < 14 && !(did[0] && did[1] && did[2]); round++) for (int i = 0; i < 3; i++) {
			int action = actions[i];
			server(p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == DarkRift.Kind.BACK && r.distanceTo(p) > 14).stream().findFirst()
					.ifPresent(r -> p.teleportTo(r.getX() + 5, r.getY(), r.getZ())));
			if (did[i] || !seen(k -> k.action() == action, 60)) continue;
			did[i] = true;
			face(sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).getFirst().getEyePosition()));
			// From the side: a row that runs straight at one's eyes hides behind its first blade.
			if (action == Kaecilius.BLADES) {
				ctx.waitTicks(4);
				Vec3[] row = sp.getServer().computeOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					var one = p.level().getEntities(DormammuEntities.BLADES, Entity::isAlive);
					return one.isEmpty() ? null : new Vec3[]{one.getFirst().position(), one.getFirst().way()};
				});
				check("the cracks are drawn before anything comes out of them", row != null);
				if (row == null) continue;
				Vec3 middle = row[0].add(row[1].scale(7)), beside = middle.add(new Vec3(-row[1].z, 0, row[1].x).scale(9));
				server(p -> p.teleportTo(beside.x, beside.y, beside.z));
				face(middle.add(0, 1, 0));
				shot("k_blades_sign");
				ctx.waitTicks(16);
				shot("k_blades_out");
				ctx.waitTicks(5);
				shot("k_blades_far");
				continue;
			}
			ctx.waitTicks(waits[i]);
			shot("k_" + names[i]);
		}
		for (int i = 0; i < 3; i++) check("he uses his " + names[i], did[i]);
		told(did[0] || did[1] || did[2]);
		// See where one stands, and go on beside the rift. How far he follows: strays.
		double strayed = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var back = p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == DarkRift.Kind.BACK);
			if (back.isEmpty()) return -1.0;
			double far = p.distanceTo(back.getFirst());
			p.teleportTo(back.getFirst().getX() + 5, back.getFirst().getY(), back.getFirst().getZ());
			return far;
		});
		McuMod.LOGGER.info("[check] pushed {} blocks from the rift", Math.round(strayed));
		check("he is still there, or comes back for whoever returns", seen(k -> k.action() != Kaecilius.AWAKEN, 300));
		server(p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).forEach(k -> k.setHealth(k.getMaxHealth() * 0.52f)));
		server(p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).forEach(k -> k.hurtServer(p.level(), p.damageSources().playerAttack(p), 20)));
		check("a blow brings him down to half", within(40, p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).stream().anyMatch(k -> k.getHealth() <= k.getMaxHealth() / 2)));
		// He draws what he does, and at least one time in three it is this: his draws are what is counted, thirty of them never go by without it.
		// One who no longer strikes at all is another matter, and ends it at once.
		int[] was = {Kaecilius.AWAKEN}, draws = {0}, quiet = {0}, took = {0};
		within(4000, p -> {
			// Blow after blow, whoever stands still ends up out of his arena, and he goes.
			p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == DarkRift.Kind.BACK && r.distanceTo(p) > 14).stream().findFirst()
					.ifPresent(r -> p.teleportTo(r.getX() + 5, r.getY(), r.getZ()));
			int now = p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).stream().findFirst().map(Kaecilius::action).orElse(Kaecilius.NONE);
			boolean draw = now != was[0] && now != Kaecilius.NONE && now != Kaecilius.AWAKEN && now != Kaecilius.LUNGE;
			was[0] = now;
			took[0]++;
			quiet[0] = draw ? 0 : quiet[0] + 1;
			if (draw) draws[0]++;
			return draws[0] > 30 || quiet[0] > 600 || !p.level().getEntities(DormammuEntities.ZEALOT, Entity::isAlive).isEmpty();
		});
		boolean calls = test(p -> !p.level().getEntities(DormammuEntities.ZEALOT, Entity::isAlive).isEmpty());
		McuMod.LOGGER.info("[check] {} draws in {} ticks, the last {} ticks ago", draws[0], took[0], quiet[0]);
		if (!calls) server(p -> p.level().getEntities(DormammuEntities.KAECILIUS, e -> true).forEach(k -> McuMod.LOGGER.info("[check] note: {} of {}, does {} for {}, at {}, home {}, looks for {}, he sees them {}; one is at {}, room {}",
				k.getHealth(), k.getMaxHealth(), k.action(), k.actionTime(), k.position(), k.getHomePosition(), k.getTarget(), k.getTarget() != null && k.hasLineOfSight(k.getTarget()), p.position(),
				com.mcumod.phases.story.world.Garrison.spot(p.level(), k.position(), 3, 8, 30))));
		check("half beaten, he calls his own", calls);
		shot("k_second");
		server(p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).forEach(k -> {
			k.setHealth(1);
			k.damageCooldownTime = 0;
			k.hurtServer(p.level(), p.damageSources().playerAttack(p), 50);
		}));
		check("he falls, and leaves the pages", within(100, p -> p.getInventory().countItem(DormammuItems.PAGES) == 1));
		check("the zealots he called go with him", within(100, p -> p.level().getEntities(DormammuEntities.ZEALOT, Entity::isAlive).isEmpty()));
		check("the dark is open where he stood", within(60, p -> p.level().getEntities(DormammuEntities.RIFT, Entity::isAlive).stream().anyMatch(r -> r.kind() == DarkRift.Kind.DARK)));
		check("he does not come back", !seen(k -> true, 160));
		server(p -> p.setPortalCooldown(0));
		server(p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == DarkRift.Kind.DARK).stream().findFirst().ifPresent(r -> p.teleportTo(r.getX(), r.getY(), r.getZ())));
		check("and leads to the Dark Dimension", within(100, p -> DarkDimension.isDark(p.level())));
		check("the way home is the world, not the mirror", test(DarkDimension::leave) && within(40, p -> p.level() == p.level().getServer().overworld()));
		check("the pages open it again", pages());
	}

	private void above() {
		ground(0, 0, 40);
		arm();
		for (double height : new double[]{20, 30}) hovers(DormammuEntities.KAECILIUS, "Kaecilius", height, true);
	}

	private boolean pages() {
		command("item replace entity @a weapon.mainhand with mcu:stolen_pages");
		put(0.5, high, -10.5);
		// The screen one waits behind between two worlds takes no key.
		for (int i = 0; i < 200 && ctx.computeOnClient(mc -> mc.gui.screen() != null); i++) ctx.waitTick();
		check("the world is there again", ctx.computeOnClient(mc -> mc.gui.screen() == null));
		ctx.waitTicks(10);
		use();
		return within(40, p -> p.level().getEntities(DormammuEntities.RIFT, Entity::isAlive).stream().anyMatch(r -> r.kind() == DarkRift.Kind.DARK));
	}

	// ------------------------------------------------------------------------------------------------ the loop

	private boolean back(int loops, int ticks) {
		return within(ticks, p -> {
			LoopState now = TimeLoop.state(p.level().getServer().getLevel(DarkDimension.KEY));
			return now != null && now.loops() == loops && p.isAlive() && p.getHealth() == p.getMaxHealth() && p.position().distanceTo(new Vec3(0.5, DarkPlan.FLOOR, DarkPlan.ARRIVAL_Z + 0.5)) < 4;
		});
	}

	private void loop() {
		ground(0, 0, 40);
		put(8.5, high, 3.5);
		burden();
		enter();
		check("there", isDark());
		shot("l01_arrival");
		check("somebody without the Eye is lent a spark", within(40, p -> p.hasAttached(DormammuModule.SHARD)));
		check("the loop begins", phase(Phase.LOOP, 260));
		String had = belongings();
		McuMod.LOGGER.info("[check] carries {}", had);

		// Each blow, as it is announced and as it falls.
		LoopState now = state();
		for (Kind kind : Kind.values()) {
			LoopRules.Beat beat = LoopRules.script(now.seed()).stream().filter(b -> b.kind() == kind).findFirst().orElseThrow();
			command("gamemode creative @a");
			hasten(beat.at() + beat.kind().sign - 8, 0, 0);
			at(0, 6, DarkPlan.ARRIVAL_Z + 5);
			server(p -> {
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
			});
			face(new Vec3(0.5, DarkPlan.FLOOR, -3));
			shot("l02_" + kind.name().toLowerCase(java.util.Locale.ROOT) + "_sign");
			ctx.waitTicks(kind == Kind.GAZE ? 18 : 5);
			shot("l03_" + kind.name().toLowerCase(java.util.Locale.ROOT));
		}
		command("gamemode survival @a");

		// One that really falls on somebody who stands in it.
		LoopRules.Beat grip = LoopRules.script(now.seed()).stream().filter(b -> b.kind() == Kind.GRIP).findFirst().orElseThrow();
		hasten(grip.at(), 0, 0);
		at(grip.isTight() ? 11 : 0, 0, 0);
		check("a blow hurts whoever stays there", within(80, p -> p.getHealth() < p.getMaxHealth()));
		check("and wears nothing of what they wear", belongings().equals(had));

		hasten(200, 0, 0);
		at(0, 0, 0);
		command("damage @p 1000 minecraft:magic");
		check("death brings one back to the start", back(1, 40));
		shot("l04_rewind");
		check("with everything, the totem too", belongings().equals(had));
		check("it starts again", phase(Phase.LOOP, 80));

		hasten(200, 6, 1);
		server(p -> p.teleportTo(30.5, DarkPlan.LOST - 4, 0.5));
		check("so does the fall", back(2, 40) && belongings().equals(had));
		phase(Phase.LOOP, 80);

		hasten(200, 12, 2);
		command("kill @p");
		check("and /kill", back(3, 60) && belongings().equals(had) && isDark());
		phase(Phase.LOOP, 80);

		// Whoever holds to the end is taken back as well.
		hasten(LoopRules.LENGTH - 50, 18, 3);
		at(0, 0, 0);
		ctx.waitTicks(20);
		shot("l05_closing");
		check("nobody holds longer than the loop", back(4, 120));
		phase(Phase.LOOP, 80);

		hasten(LoopRules.shows(0) + 14, 30, 4);
		double[] knot = LoopRules.node(now.seed(), 0);
		at(knot[0] * 0.5, 0, knot[1] * 0.5);
		face(new Vec3(knot[0] + 0.5, DarkPlan.FLOOR + 1.2, knot[1] + 0.5));
		shot("l06_knot");
		at(knot[0], 0, knot[1]);
		check("a knot gives way to whoever walks through it", within(20, p -> Integer.bitCount(TimeLoop.state(p.level()).touched()) == 1));
		check("and he is wearier for it", state().weary() == 30 + LoopRules.nodeTires());

		// The end of it.
		hasten(200, LoopRules.WEARY - 6, 7);
		command("damage @p 1000 minecraft:magic");
		check("he has had enough", phase(Phase.BARGAIN, 60));
		ctx.waitTicks(30);
		at(0, 0, 7);
		face(new Vec3(0.5, DarkPlan.FLOOR + 1, 0.5));
		shot("l07_circle");
		float health = ownHealth();
		command("damage @p 5 minecraft:magic");
		check("nothing hurts any more", ownHealth() == health);
		at(0, 0, 0);
		check("the terms are heard", phase(Phase.GONE, 120));
		check("the book, once", test(p -> p.getInventory().countItem(DormammuItems.BOOK) == 1));
		check("the spark is given back", test(p -> !p.hasAttached(DormammuModule.SHARD)));
		at(0, 0, 21);
		face(new Vec3(0.5, DarkPlan.FLOOR + 1.6, DarkPlan.EXIT_Z + 0.5));
		settle();
		shot("l08_exit");
		at(0, 0, DarkPlan.EXIT_Z);
		check("the rift takes one home, where one was", within(80, p -> !DarkDimension.isDark(p.level()) && p.position().distanceTo(new Vec3(8.5, high, 3.5)) < 2));
		check("the weight is back", test(p -> p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) > 0.07));

		// Again: he wakes again, but the book is not doubled. Two seconds with nobody there, and the last time is forgotten.
		ctx.waitTicks(60);
		enter();
		check("another visit wakes him again", phase(Phase.LOOP, 400));
		hasten(200, LoopRules.WEARY - 6, 7);
		command("damage @p 1000 minecraft:magic");
		phase(Phase.BARGAIN, 60);
		at(0, 0, 0);
		phase(Phase.GONE, 120);
		check("one book is all there is", test(p -> p.getInventory().countItem(DormammuItems.BOOK) == 1));
		check("/mcu return works there too", returns());
	}

	private boolean returns() {
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("mcu return"));
		return within(60, p -> !DarkDimension.isDark(p.level()));
	}

	// ------------------------------------------------------------------------------------------------ the book

	private void mystic(int level) {
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("mystic"));
			// What was learnt stays: it is part of what one has become.
			p.setAttached(McuAttachments.HERO_PROGRESS, new HeroProgress(java.util.Map.of(), java.util.Map.of(), java.util.List.of(), HeroPowers.progress(p).known()));
			HeroPowers.addXp(p, "mystic", HeroProgress.xpForLevel(level));
		});
		rested();
	}

	/** Nothing to wait for, and all the mana one can have. */
	private void rested() {
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.MYSTIC_MANA, 1000));
		});
		ctx.waitTicks(3);
	}

	private boolean offered(AbilityId id) {
		return test(p -> McuCore.INPUT_ROUTER.offers(new ServerPlayerCaster(p)).contains(id));
	}

	private boolean cast(ActionSlot slot) {
		boolean[] done = {false};
		server(p -> done[0] = McuCore.PIPELINE.castSlot(new ServerPlayerCaster(p), slot).succeeded());
		return done[0];
	}

	/** Right click held on the book for that long. */
	private void read(int ticks) {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(ticks);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(4);
	}

	/** On both sides. */
	private boolean learnt() {
		return test(BookPowers::hasLearnt) && ctx.computeOnClient(mc -> BookPowers.hasLearnt(mc.player));
	}

	/** On two keys of their own, as from the screen of skills. */
	private void keys() {
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.SLOT_5, BookPowers.REWIND.toString()).assign(ActionSlot.UTILITY, BookPowers.LOOP.toString())));
		rested();
	}

	/** The skills as the player sees them, down to those of the book. */
	private void map(String name) {
		ctx.setScreen(com.mcumod.client.gui.SkillScreen::new);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			var screen = (com.mcumod.client.gui.SkillScreen) mc.gui.screen();
			screen.select("mystic");
			screen.centre(BookPowers.LOOP.path());
		});
		ctx.waitTicks(4);
		shot(name);
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	private void rewards() {
		ground(0, 0, 40);
		put(0.5, high, 0.5);
		mystic(12);
		command("item replace entity @a weapon.mainhand with mcu:cagliostro_book");
		ctx.waitTicks(4);
		map("r01_locked");
		check("carrying it teaches nothing", !learnt() && !offered(BookPowers.REWIND) && !offered(BookPowers.LOOP));
		read(BookRules.READS / 2);
		check("nor does half of it", !learnt());
		mystic(2);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(BookRules.READS / 2);
		shot("r00_reading");
		ctx.waitTicks(BookRules.READS / 2 + 6);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(4);
		check("read to the end, whatever one's level", soon(40, this::learnt));
		shot("r00_learnt");
		check("the book can be lent", test(p -> p.getMainHandItem().is(DormammuItems.BOOK)));
		check("the powers wait", !offered(BookPowers.REWIND) && !offered(BookPowers.LOOP));
		check("it does not repeat itself while the key is held", test(p -> p.getCooldowns().isOnCooldown(p.getMainHandItem())));
		ctx.waitTicks(BookRules.SAID);
		read(10);
		check("read again, it has nothing more to teach", learnt() && test(p -> !p.isUsingItem() && p.getMainHandItem().is(DormammuItems.BOOK)));
		shot("r00_known");
		command("clear @a mcu:cagliostro_book");
		mystic(9);
		check("not before level ten", !offered(BookPowers.REWIND) && !offered(BookPowers.LOOP));
		mystic(10);
		check("then the first one", offered(BookPowers.REWIND) && !offered(BookPowers.LOOP));
		mystic(12);
		check("then both, without the book", offered(BookPowers.REWIND) && offered(BookPowers.LOOP));
		check("and no point was spent on them", test(p -> HeroPowers.progress(p).points("mystic") == 12));
		map("r02_learnt");
		keys();

		command("give @a minecraft:diamond 9");
		ctx.waitTicks(110);
		String had = belongings();
		put(20.5, high, 0.5);
		server(p -> p.setHealth(6));
		ctx.waitTicks(30); // on purpose: how far back one goes is counted in ticks, there has to be something to go back over
		check("a few seconds back", cast(ActionSlot.SLOT_5));
		ctx.waitTicks(4);
		check("to the place and the health one had", soon(20, () -> test(p -> p.position().distanceTo(new Vec3(0.5, high, 0.5)) < 1 && p.getHealth() == p.getMaxHealth())));
		check("and to nothing else", belongings().equals(had));

		// What was thrown away in between stays thrown away: nothing is doubled.
		ctx.waitTicks(60);
		rested();
		command("clear @a minecraft:diamond 4");
		ctx.waitTicks(10);
		cast(ActionSlot.SLOT_5);
		check("what was spent stays spent", test(p -> p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 5));

		// Something was built there meanwhile.
		put(0.5, high, 0.5);
		ctx.waitTicks(110);
		put(12.5, high, 0.5);
		command("fill -1 " + high + " -1 2 " + (high + 3) + " 2 minecraft:stone");
		ctx.waitTicks(30);
		rested();
		cast(ActionSlot.SLOT_5);
		ctx.waitTicks(3); // on purpose: one is taken back at once, and must not be in the wall then
		check("never into a wall", test(p -> p.level().noCollision(p)));
		command("fill -1 " + high + " -1 2 " + (high + 3) + " 2 minecraft:air");

		put(0.5, high, 8.5);
		rested();
		check("the short loop closes", cast(ActionSlot.UTILITY) && within(5, p -> p.hasAttached(DormammuModule.SHORT_LOOP)));
		int turns = 0;
		for (int i = 0; i < 3; i++) {
			put(9.5, high, 8.5);
			if (i == 0) {
				face(new Vec3(0.5, high, 8.5));
				shot("r01_loop");
			}
			if (within(120, p -> p.position().distanceTo(new Vec3(0.5, high, 8.5)) < 1)) turns++;
		}
		check("three times back to its start (" + turns + ")", turns == 3);
		check("then it lets go", within(20, p -> !p.hasAttached(DormammuModule.SHORT_LOOP)));

		rested();
		cast(ActionSlot.UTILITY);
		put(9.5, high, 8.5);
		command("damage @p 1000 minecraft:magic");
		ctx.waitTicks(4);
		check("a deadly blow ends it, and nobody dies", soon(20, () -> test(p -> p.isAlive() && !p.hasAttached(DormammuModule.SHORT_LOOP) && p.position().distanceTo(new Vec3(0.5, high, 8.5)) < 1)));
		check("still the same things", test(p -> p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 5));

		// Through a door between two worlds there is no way back.
		ctx.waitTicks(110);
		rested();
		enter();
		cast(ActionSlot.SLOT_5);
		ctx.waitTicks(5); // on purpose: one is taken back at once, where it works
		check("not out of another world", isDark());
		check("still learnt in another world", learnt());

		// Dead for good this time, and born again.
		returns();
		command("gamerule immediate_respawn true");
		ctx.waitTicks(20);
		command("kill @p");
		check("dead, and back", within(100, p -> p.isAlive() && p.getInventory().isEmpty()));
		for (int k = 0; k < 100 && !learnt(); k++) ctx.waitTick();
		check("what is learnt outlives death", learnt() && offered(BookPowers.REWIND) && offered(BookPowers.LOOP));
	}

	private void rewardsAgain() {
		check("and the world being closed", learnt() && offered(BookPowers.REWIND) && offered(BookPowers.LOOP));
		check("without any book", test(p -> p.getInventory().countItem(DormammuItems.BOOK) == 0));
		put(0.5, high, 0.5);
		rested();
		ctx.waitTicks(110);
		put(20.5, high, 0.5);
		ctx.waitTicks(30);
		check("the key still answers", cast(ActionSlot.SLOT_5) && within(5, p -> p.position().distanceTo(new Vec3(0.5, high, 0.5)) < 1));
	}

	// ------------------------------------------------------------------------------------------------ closing the world in the middle of it

	private static String kept;
	private static int counted;

	/** A suit and its energy, a body of metal, a spirit: whatever one is when it happens, one dies there of nothing. */
	private void bodies() {
		ground(0, 0, 40);
		put(8.5, high, 3.5);
		check("a world where one dies once", test(p -> p.level().getLevelData().isHardcore()));

		// The suit, with what it had when the loop began.
		server(p -> {
			HeroScenes.dress(p, com.mcumod.phases.phase1.item.Phase1Suits.MARK_III);
			energy(p, 640);
			p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
		});
		ctx.waitTicks(10);
		enter();
		phase(Phase.LOOP, 260);
		String suited = belongings();
		float had = energy();
		hasten(200, 0, 0);
		server(p -> energy(p, 90));
		command("damage @p 1000 minecraft:magic");
		check("in a suit: back to the start", back(1, 60));
		check("with the energy it had (" + had + " -> " + energy() + ")", Math.abs(energy() - had) < 25);
		check("the same suit, not one scratch more", belongings().equals(suited));
		phase(Phase.LOOP, 80);
		hasten(200, 0, 1);
		command("kill @p");
		check("dying once is not dying there", back(2, 60) && test(p -> p.gameMode() == net.minecraft.world.level.GameType.SURVIVAL) && belongings().equals(suited));
		check("home in it", returns() && belongings().equals(suited));
		check("no spark follows one out", within(20, p -> !p.hasAttached(DormammuModule.SHARD) && !p.hasAttached(DormammuModule.GUEST)));

		// In a body of metal, their own asleep in the world above.
		ctx.waitTicks(60);
		server(p -> {
			p.removeAttached(McuAttachments.SUIT_LOCK);
			p.setAttached(McuAttachments.UNDER_SUIT, com.mcumod.core.attachment.GearContents.EMPTY);
		});
		burden();
		put(8.5, high, 3.5);
		ctx.waitTicks(10);
		server(p -> SynthMind.enter(p, Synthezoid.create(p.level(), SyntheticBody.VISION, p.position().add(1.5, 0, 0), 180f, p)));
		ctx.waitTicks(10);
		check("in a body of metal", soon(60, this::metal));
		String carried = belongings();
		enter();
		phase(Phase.LOOP, 260);
		hasten(200, 0, 0);
		command("damage @p 1000 minecraft:magic");
		check("the machine comes back too", back(1, 60) && metal());
		check("its owner still sleeps, and nothing is lost", asleep() && belongings().equals(carried));
		phase(Phase.LOOP, 80);
		hasten(200, 0, 1);
		command("kill @p");
		check("and from /kill", back(2, 60) && metal() && asleep());
		phase(Phase.LOOP, 80);
		check("a mind can be called home from there", test(SynthMind::recall) && within(500, p -> !SyntheticBody.is(p) && p.level() == p.level().getServer().overworld()));
		ctx.waitTicks(20);
		check("in their own armour, alive", soon(60, () -> test(p -> p.isAlive() && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE) && p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 17)));
		check("nor does the spark follow a mind", test(p -> !p.hasAttached(DormammuModule.SHARD)));
		check("their weight is their own again", test(p -> p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) > 0.07));
	}

	/** As somebody lives it who follows the missions, those of Asgard done already: no seal, no pages, the Sanctum opens what is needed. */
	private void chapter() {
		ground(0, 0, 40);
		put(0.5, high, 0.5);
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		command("gamerule mcu:spontaneous_invasions false");
		ctx.waitTicks(60); // on purpose: the Sanctum is looked at every two seconds
		check("nothing opens before its time", breachNow() == null);
		server(p -> p.setAttached(McuAttachments.STORY, Stories.progress(p).finish("mcu:ultron/sokovia").finish("mcu:darkness/heimdall").finish("mcu:darkness/bridge").finish("mcu:darkness/hela")));
		server(p -> Stories.reached(p, "mcu:sanctum", new BlockPos(0, high, 0)));
		check("the Sanctum is attacked", within(120, p -> breachNow(p) != null));
		shot("s01_sanctum");
		check("it opens", stage(BreachRules.Stage.OPEN, 400));
		check("its guards come", within(300, p -> p.level().getEntities(DormammuEntities.ZEALOT, Entity::isAlive).size() + p.level().getEntities(DormammuEntities.ADEPT, Entity::isAlive).size() == 9));
		// Untouchable for as long as they step out of it.
		check("all of them on their feet", within(100, p -> List.of(DormammuEntities.ZEALOT, DormammuEntities.ADEPT).stream().allMatch(type -> p.level().getEntities(type, Entity::isAlive).stream().allMatch(one -> one.action() != Zealot.AWAKEN))));
		slayGuards();
		check("nobody guards it any more", within(100, p -> p.level().getEntities(DormammuEntities.ANCHOR, Entity::isAlive).stream().noneMatch(DarkAnchor::isGuarded)));
		check("it closes", breakAnchors() && stage(BreachRules.Stage.CLOSING, 60));
		check("the Sanctum is safe: mission done", within(200, p -> Stories.progress(p).isDone("mcu:darkness/sanctum")));

		check("a rift into the mirror", rift(DarkRift.Kind.MIRROR, 300));
		// Back to the Sanctum: the last anchor may stand further from it than where the way opens again.
		put(0.5, high, 0.5);
		check("gone, it opens again", again(DarkRift.Kind.MIRROR));
		through(DarkRift.Kind.MIRROR);
		check("in the mirror", within(120, p -> MirrorDimension.isMirror(p.level())));
		check("Kaecilius waits", seen(k -> k.action() != Kaecilius.AWAKEN, 500));
		server(p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).forEach(k -> {
			k.setHealth(1);
			k.damageCooldownTime = 0;
			k.hurtServer(p.level(), p.damageSources().playerAttack(p), 50);
		}));
		check("beaten: mission done", within(100, p -> Stories.progress(p).isDone("mcu:darkness/kaecilius")));
		// Out again without taking the way he leaves open, and without his pages.
		check("out of the mirror", returns());
		command("clear @a mcu:stolen_pages");
		put(0.5, high, 0.5);
		check("a rift into the dark", rift(DarkRift.Kind.DARK, 300));
		check("gone, it opens again too", again(DarkRift.Kind.DARK));
		through(DarkRift.Kind.DARK);
		check("in the Dark Dimension", within(120, p -> DarkDimension.isDark(p.level())));
		told(test(p -> DarkDimension.isDark(p.level())));
		check("the loop begins", phase(Phase.LOOP, 300));
		// He has to be able to die of it.
		command("effect clear @a minecraft:resistance");
		hasten(200, LoopRules.WEARY - 6, 7);
		command("damage @p 1000 minecraft:magic");
		phase(Phase.BARGAIN, 80);
		at(0, 0, 0);
		check("his word is kept", phase(Phase.GONE, 160) && test(p -> !Stories.needs(p, "use:" + TimeLoop.BARGAIN)));
		returns();
		put(0.5, high, 0.5);
		ctx.waitTicks(120); // on purpose: any rift that was there before is older by now than those that are looked for
		check("no rift for whoever has settled it", test(p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.isAlive() && !r.isClosing() && r.kind() == DarkRift.Kind.DARK && r.tickCount < 100).isEmpty()));
		server(p -> Stories.talk(p, "nick_fury", net.minecraft.network.chat.Component.literal("Nick Fury")));
		check("Fury hears of it: the act is over", within(40, p -> Breaches.hasFinished(p)));

		// The one nobody called: never against the rule, nor near where the world begins.
		// As far as a game simulates by default: the scenes keep to much less, and that one comes down a hundred blocks away.
		int[] kept = ctx.computeOnClient(mc -> new int[]{mc.options.renderDistance().get(), mc.options.simulationDistance().get()});
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(10);
			mc.options.simulationDistance().set(10);
		});
		server(p -> p.level().removeAttached(DormammuModule.LAST_BREACH));
		put(900.5, high, 900.5);
		ground(900, 900, 40);
		check("the ground out there is alive", alive());
		check("none against the game rule", !draws(6000));
		command("gamerule mcu:spontaneous_invasions true");
		put(0.5, high, 0.5);
		check("none where the world begins", !draws(6000));
		put(900.5, high, 900.5);
		check("alive again", alive());
		check("one of its own accord, far from there", draws(6000));
		check("not on top of anybody", test(p -> breachNow(p) != null && p.level().getAttached(DormammuModule.BREACH).at().distToCenterSqr(p.position()) > 90 * 90));
		check("none while one is open", !draws(6000));
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(kept[0]);
			mc.options.simulationDistance().set(kept[1]);
		});
	}

	private static BreachState breachNow(ServerPlayer p) {
		return p.level().getServer().overworld().getAttached(DormammuModule.BREACH);
	}

	private boolean rift(DarkRift.Kind kind, int ticks) {
		return within(ticks, p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.isAlive() && !r.isClosing() && r.kind() == kind).size() == 1);
	}

	/** Whether that one is replaced when something takes it away. */
	private boolean again(DarkRift.Kind kind) {
		server(p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == kind).forEach(Entity::discard));
		return rift(kind, 200);
	}

	private void through(DarkRift.Kind kind) {
		ctx.waitTicks(80);
		server(p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.isAlive() && r.kind() == kind).stream().findFirst().ifPresent(r -> p.teleportTo(r.getX(), r.getY(), r.getZ())));
	}

	/** Whether the ground is simulated all around, as far as one that nobody called may come down. */
	private boolean alive() {
		return within(1200, p -> {
			for (int turn = 0; turn < 32; turn++) {
				double angle = turn * Math.PI / 16;
				if (!p.level().isPositionEntityTicking(BlockPos.containing(p.getX() + Math.cos(angle) * 130, p.getY(), p.getZ() + Math.sin(angle) * 130))) return false;
			}
			return true;
		});
	}

	/** What is asked once a minute, that many times over. @return whether a breach opened that was not there */
	private boolean draws(int times) {
		boolean[] opened = {false};
		server(p -> {
			BreachState before = breachNow(p);
			try {
				var ask = Breaches.class.getDeclaredMethod("unbidden", net.minecraft.server.level.ServerLevel.class);
				ask.setAccessible(true);
				for (int i = 0; i < times && java.util.Objects.equals(breachNow(p), before); i++) ask.invoke(null, p.level());
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			opened[0] = !java.util.Objects.equals(breachNow(p), before);
		});
		return opened[0];
	}

	/** Pushed or walked away from the rift: he follows up to where his fight ends, leaves after a while, and waits for whoever returns. */
	/** Whoever stands in one goes where it leads, and nobody goes back by himself into the one he came by. */
	private void rifts() {
		ground(0, 0, 40);
		put(0.5, high, 0.5);
		arm();
		server(p -> {
			DarkRift.open(p.level(), new Vec3(8.5, high, 0.5), DarkRift.Kind.MIRROR, DarkRift.LONG);
			DarkRift.open(p.level(), new Vec3(8.5, high, 0.5), DarkRift.Kind.DARK, DarkRift.LONG);
		});
		ctx.waitTicks(40);
		check("two of them are never on the same spot", soon(60, () -> test(p -> {
			var all = p.level().getEntities(DormammuEntities.RIFT, Entity::isAlive);
			return all.size() == 2 && all.get(0).position().subtract(all.get(1).position()).horizontalDistance() >= 2.5;
		})));
		into(DarkRift.Kind.DARK);
		check("the dark one leads to the dark", within(60, p -> DarkDimension.isDark(p.level())));
		ctx.waitTicks(80);
		returns();
		ctx.waitTicks(60); // on purpose: whoever has just come in would be taken by then, as further down
		check("back in it, he stays in the world", test(p -> p.level() == p.level().getServer().overworld() && inside(p, DarkRift.Kind.DARK)));
		put(0.5, high, 0.5);
		ctx.waitTicks(5);
		into(DarkRift.Kind.DARK);
		check("out and in again, it takes him", within(60, p -> DarkDimension.isDark(p.level())));
		ctx.waitTicks(80);
		returns();
		// As soon as the land has it again, before it has lived a single tick there.
		within(100, p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == DarkRift.Kind.MIRROR).stream().findAny().isPresent());
		into(DarkRift.Kind.MIRROR);
		check("the other one leads to the mirror", within(60, p -> MirrorDimension.isMirror(p.level())));
		ctx.waitTicks(80);
		returns();
		ctx.waitTicks(60); // on purpose: whoever has just come in would be taken by then
		check("back in that one too, he stays", test(p -> !MirrorDimension.isMirror(p.level()) && inside(p, DarkRift.Kind.MIRROR)));
		put(0.5, high, 0.5);
		ctx.waitTicks(5);
		server(p -> p.setPortalCooldown(40));
		into(DarkRift.Kind.MIRROR);
		ctx.waitTicks(20); // on purpose: shorter than the rest after a passage
		check("not so soon after another passage", test(p -> !MirrorDimension.isMirror(p.level())));
		check("but then, without moving", within(60, p -> MirrorDimension.isMirror(p.level())));
	}

	private void into(DarkRift.Kind kind) {
		server(p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.isAlive() && r.kind() == kind).stream().findFirst().ifPresent(r -> p.teleportTo(r.getX(), r.getY(), r.getZ())));
	}

	private static boolean inside(ServerPlayer p, DarkRift.Kind kind) {
		return p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == kind).stream().anyMatch(r -> r.position().distanceTo(p.position()) < 0.6);
	}

	private void strays() {
		ground(0, 0, 60);
		put(0.5, high, 0.5);
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		command("attribute @p minecraft:knockback_resistance base set 1");
		server(p -> DarkRift.open(p.level(), new Vec3(0.5, high, 6.5), DarkRift.Kind.MIRROR, DarkRift.LONG));
		ctx.waitTicks(40);
		put(0.5, high, 6.5);
		check("in the mirror", within(100, p -> MirrorDimension.isMirror(p.level())));
		check("he is there", seen(k -> k.action() != Kaecilius.AWAKEN, 400));
		away(24);
		ctx.waitTicks(320); // on purpose: longer than he stays without anybody
		check("at 24 blocks he goes on (" + where() + ")", seen(k -> true, 1));
		away(40);
		ctx.waitTicks(260);
		soon(200, () -> !seen(k -> true, 0));
		check("at 40 blocks he has gone (" + where() + ")", !seen(k -> true, 1));
		away(24);
		ctx.waitTicks(160); // on purpose: he would be there by then, if that was near enough
		check("back at 24, not yet (" + where() + ")", !seen(k -> true, 1));
		away(5);
		check("near the rift he comes again (" + where() + ")", seen(k -> true, 160));
		check("only one of him", test(p -> p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive).size() == 1));
	}

	/** That far from the rift that leads out, on the ground. */
	private void away(double blocks) {
		server(p -> p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == DarkRift.Kind.BACK).stream().findFirst().ifPresent(r -> p.teleportTo(r.getX() + blocks, r.getY(), r.getZ())));
	}

	private String where() {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var back = p.level().getEntities(DormammuEntities.RIFT, r -> r.kind() == DarkRift.Kind.BACK);
			var him = p.level().getEntities(DormammuEntities.KAECILIUS, Entity::isAlive);
			return "rift " + (back.isEmpty() ? "none" : Math.round(p.distanceTo(back.getFirst()))) + ", he " + (him.isEmpty() ? "none" : Math.round(p.distanceTo(him.getFirst()))) + ", y " + Math.round(p.getY());
		});
	}

	/** Out of one's body: no rift takes a spirit, and nobody becomes one there. */
	private void spirit() {
		ground(0, 0, 40);
		put(8.5, high, 3.5);
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("mystic"));
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroScenes.maxOut(p, "mystic");
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.ULTIMATE, Astral.ID.toString()));
		});
		rested();
		ctx.waitTicks(10);
		cast(ActionSlot.ULTIMATE);
		ctx.waitTicks(10);
		check("out of one's body", soon(40, () -> test(Astral::is)));
		server(p -> DarkRift.open(p.level(), new Vec3(3.5, high, 3.5), DarkRift.Kind.DARK, DarkRift.SHORT));
		ctx.waitTicks(30);
		server(p -> p.teleportTo(3.5, high, 3.5));
		ctx.waitTicks(60); // on purpose: whoever has a body would be taken by then
		check("a rift lets a spirit by", test(p -> Astral.is(p) && !DarkDimension.isDark(p.level())));
		// The key that let one out has to be let go before it calls one back.
		server(p -> {
			Astral.released(p);
			Astral.key(p, Astral.ID);
		});
		check("it goes back to its body", within(60, p -> !Astral.is(p) && p.gameMode() == net.minecraft.world.level.GameType.SURVIVAL));
		enter();
		phase(Phase.LOOP, 260);
		rested();
		ctx.waitTicks(5);
		cast(ActionSlot.ULTIMATE);
		ctx.waitTicks(10); // on purpose: the key lets one out at once, where it may
		check("nobody leaves their body there", test(p -> !Astral.is(p) && DarkDimension.isDark(p.level())));
		check("and out", returns());
	}

	private static void energy(ServerPlayer p, float much) {
		p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, much));
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
	}

	private boolean metal() {
		return test(p -> SyntheticBody.of(p) == SyntheticBody.VISION);
	}

	private boolean asleep() {
		return test(p -> p.getAttached(McuAttachments.OWN_BODY) instanceof OwnBody own && own.state() == OwnBody.ASLEEP);
	}

	private void leaving() {
		ground(0, 0, 40);
		put(8.5, high, 3.5);
		burden();
		enter();
		phase(Phase.LOOP, 260);
		hasten(200, 0, 0);
		command("damage @p 1000 minecraft:magic");
		check("one loop behind", back(1, 40));
		phase(Phase.LOOP, 80);
		hasten(400, 6, 1);
		at(6, 0, -4);
		server(p -> p.setHealth(5));
		ctx.waitTicks(25);
		kept = belongings();
		counted = state().loops();
	}

	private void leavingAgain() {
		check("still there, and alive", isDark() && test(ServerPlayer::isAlive));
		check("nothing lost, nothing doubled", belongings().equals(kept));
		check("the loop starts again", phase(Phase.REWIND, 60) || phase(Phase.LOOP, 80));
		check("and counts for nothing", state().loops() == counted);
		check("whole again", within(60, p -> p.getHealth() == p.getMaxHealth()));
		check("it can go on", phase(Phase.LOOP, 100));
		check("and one can leave", returns() && within(20, p -> p.position().distanceTo(new Vec3(8.5, high, 3.5)) < 2));
		check("still with everything", belongings().equals(kept));
	}
}
