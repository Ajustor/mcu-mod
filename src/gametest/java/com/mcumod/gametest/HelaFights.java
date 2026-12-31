package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.DestinationScreen;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.hela.Embers;
import com.mcumod.phases.hela.HelaItems;
import com.mcumod.phases.hela.HelaModule;
import com.mcumod.phases.hela.InnerStorm;
import com.mcumod.phases.hela.KeptWeapons;
import com.mcumod.phases.hela.RagnarokRules;
import com.mcumod.phases.hela.RagnarokState;
import com.mcumod.phases.hela.Ragnaroks;
import com.mcumod.phases.hela.entity.DeadOne;
import com.mcumod.phases.hela.entity.Fenris;
import com.mcumod.phases.hela.entity.Hela;
import com.mcumod.phases.hela.entity.HelaBlade;
import com.mcumod.phases.hela.entity.HelaEntities;
import com.mcumod.phases.hela.entity.HelaRules;
import com.mcumod.phases.phase1.entity.RestingMjolnir;
import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.asgard.AsgardPlan;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.ultron.entity.UltronEntities;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Ragnarok: the dead, Fenris, Hela, what she catches and what she leaves. Parts: look, event, boss, rewards, keep. */
final class HelaFights extends HydraFights {

	private HelaFights(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "look" -> twice(ctx, HelaFights::new, HelaFights::portraits, null);
			case "sky" -> twice(ctx, HelaFights::new, HelaFights::skies, null);
			case "event" -> asked(ctx, HelaFights::event, HelaFights::eventAgain);
			case "boss" -> asked(ctx, HelaFights::boss);
			case "rewards" -> twice(ctx, HelaFights::new, HelaFights::rewards, null);
			default -> twice(ctx, HelaFights::new, HelaFights::keep, HelaFights::keepAgain);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private static ServerPlayer one(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** One of them for its portrait, turned by {@code turn} from the one who looks, doing that. */
	private <T extends Trooper> void stand(EntityType<T> type, double x, double z, float turn, int action, Consumer<T> also) {
		server(p -> {
			T one = type.create(p.level(), EntitySpawnReason.COMMAND);
			one.snapTo(x, high, z, 180 + turn, 0);
			one.setNoAi(true);
			one.setYBodyRot(180 + turn);
			one.setYHeadRot(180 + turn);
			also.accept(one);
			p.level().addFreshEntity(one);
			if (action != 0) one.act(action);
		});
	}

	private void crowned(double x, double z, float turn, int action) {
		command("summon mcu:hela " + x + " " + high + " " + z + " {NoAI:1b,crowned:1b,Rotation:[" + (180 + turn) + "f,0f]}");
		if (action != 0) server(p -> all(p.level(), HelaEntities.HELA).stream().filter(Hela::isCrowned).forEach(h -> h.act(action)));
	}

	private void gone() {
		server(p -> {
			p.level().getEntities(EntityTypeTest.forClass(Entity.class), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
		});
	}

	private void fov(int degrees) {
		ctx.runOnClient(mc -> mc.options.fov().set(degrees));
	}

	private void eye(double x, double up, double z, double tx, double tup, double tz) {
		put(x, high + up, z);
		face(new Vec3(tx, high + tup, tz));
	}

	// ------------------------------------------------------------------------------------------------ how they look

	private void portraits() {
		ground(0, 0, 40);
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		fov(40);
		for (float turn : new float[]{25, 90, 160}) {
			gone();
			stand(HelaEntities.HELA, -2, 5, turn, 0, o -> { });
			crowned(0, 5, turn, 0);
			stand(UltronEntities.ULTRON, 2, 5, turn, 0, o -> { });
			eye(0, 0, 0.2, 0, 1.35, 5);
			settle();
			shot("p_hela_" + (int) turn);
			gone();
			stand(HelaEntities.DEAD_WARRIOR, -2, 5, turn, 0, o -> { });
			stand(HelaEntities.DEAD_ARCHER, 0, 5, turn, 0, o -> { });
			stand(UltronEntities.ULTRON, 2, 5, turn, 0, o -> { });
			ctx.waitTicks(20);
			shot("p_dead_" + (int) turn);
		}
		gone();
		stand(HelaEntities.HELA, -0.8, 5, 20, 0, o -> { });
		crowned(0.9, 5, -15, 0);
		eye(0, 0.3, 2, 0, 1.75, 5);
		settle();
		shot("q_hela");
		// What each of them does, half way through.
		int[][] poses = {{Hela.SPIKES, 14}, {Hela.SPIKES, 26}, {Hela.FAN, 16}, {Hela.SLASH, 11}, {Hela.WIND_UP, 12}, {Hela.WALLS, 26}, {Hela.WALLS, 42}, {Trooper.AWAKEN, 9}, {Trooper.AWAKEN, 22}, {Trooper.AWAKEN, 34}, {Trooper.AWAKEN, 48}};
		for (int i = 0; i < poses.length; i++) {
			gone();
			int action = poses[i][0];
			stand(HelaEntities.HELA, -1.5, 5, 40, action, o -> { });
			crowned(1.5, 5, -40, action);
			if (i == 0) eye(0, 0.4, 0.4, 0, 1.4, 5);
			ctx.waitTicks(poses[i][1]);
			shot("r" + i + "_hela_" + action);
		}
		int[][] dead = {{DeadOne.RISE, 12}, {DeadOne.RISE, 24}, {DeadOne.GUARD, 12}, {DeadOne.CUT, 11}, {DeadOne.CUT, 17}, {DeadOne.DRAW, 24}, {DeadOne.BREAK, 6}};
		for (int i = 0; i < dead.length; i++) {
			gone();
			int action = dead[i][0];
			stand(HelaEntities.DEAD_WARRIOR, -1.4, 4.6, 40, action, o -> { });
			stand(HelaEntities.DEAD_ARCHER, 1.4, 4.6, -40, action, o -> { });
			ctx.waitTicks(dead[i][1]);
			shot("s" + i + "_dead_" + action);
		}
		for (float turn : new float[]{25, 90, 160}) {
			gone();
			stand(HelaEntities.FENRIS, 0, 8, turn, 0, o -> { });
			stand(HelaEntities.DEAD_WARRIOR, 3.6, 7, turn, 0, o -> { });
			eye(0, 0.6, 0.4, 0, 1.4, 8);
			settle();
			shot("t_fenris_" + (int) turn);
		}
		int[][] wolf = {{Fenris.BITE, 10}, {Fenris.POUNCE, 16}, {Fenris.LEAP, 5}, {Fenris.RUN, 18}, {Fenris.RUN, 34}, {Fenris.HOWL, 22}, {Fenris.SPENT, 14}};
		for (int i = 0; i < wolf.length; i++) {
			gone();
			int action = wolf[i][0];
			stand(HelaEntities.FENRIS, 0, 8, 60, action, o -> { });
			ctx.waitTicks(wolf[i][1]);
			shot("u" + i + "_fenris_" + action);
		}
		fov(60);
		// Her blades: the sign, the blow, a wall of them, one in the air.
		gone();
		stand(HelaEntities.HELA, -5, 9, -30, 0, o -> { });
		server(p -> {
			Hela she = all(p.level(), HelaEntities.HELA).getFirst();
			for (int i = 0; i < 4; i++) HelaBlade.raise(p.level(), she, new Vec3(-3 + i * 2.1, high, 5 + i % 2), 24, 60, i == 1 ? 1.25f : 0.9f, 1, null);
			for (double side : HelaRules.wall(1)) HelaBlade.raise(p.level(), she, new Vec3(side, high, 10), 24, 80, 1.05f, 1, new Vec3(0, 0, -1));
		});
		eye(0.5, 1, 0, 0.5, 1, 8);
		ctx.waitTicks(10);
		shot("v0_cracks");
		ctx.waitTicks(20);
		shot("v1_blades");

		// Worn and held.
		gone();
		command("gamemode survival @a");
		server(this::reset);
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(HelaItems.headdress()));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HelaItems.NECROSWORD));
		});
		command("tp @a 0.5 " + high + " 0.5 180 5");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.runOnClient(mc -> mc.options.fov().set(40));
		ctx.waitTicks(20);
		shot("w0_worn");
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			Gear.set(p, GearSlot.FACE, new ItemStack(HelaItems.headdress()));
		});
		ctx.waitTicks(15);
		check("worn in the hero equipment, it shows", soon(60, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(HelaModule.ANTLERED, false))));
		shot("w1_in_the_equipment");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(5);
		shot("w2_from_behind");
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(70);
			mc.gui.hud.toggle();
		});
		server(p -> {
			p.getInventory().setItem(1, new ItemStack(HelaItems.headdress()));
			p.getInventory().setItem(2, new ItemStack(Items.NETHERITE_SWORD));
			p.getInventory().setItem(3, new ItemStack(Phase1Items.VIBRANIUM_SHIELD));
		});
		ctx.waitTicks(220); // until the advancements have been announced
		shot("w3_first_person");
		ctx.getInput().pressKey(options -> options.keyInventory);
		ctx.waitTicks(8);
		shot("w4_inventory");
		ctx.setScreen(() -> null);
	}

	// ------------------------------------------------------------------------------------------------ Asgard

	private ServerLevel asgard(net.minecraft.server.MinecraftServer server) {
		return server.getLevel(Asgard.KEY);
	}

	private void there(double x, double up, double z, float yaw, float pitch) {
		command("execute in mcu:asgard run tp @a " + x + " " + up + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(4);
	}

	private RagnarokState state() {
		return sp.getServer().computeOnServer(s -> asgard(s) == null ? null : asgard(s).getAttached(HelaModule.RAGNAROK));
	}

	private boolean stage(int ticks, RagnarokRules.Stage stage) {
		return until(ticks, () -> state() != null && state().stage() == stage);
	}

	private static List<? extends DeadOne> dead(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(DeadOne.class), Entity::isAlive);
	}

	private int dead() {
		return sp.getServer().computeOnServer(s -> dead(asgard(s)).size());
	}

	private static Hela hela(ServerLevel level) {
		return level.getEntities(HelaEntities.HELA, Entity::isAlive).stream().findFirst().orElse(null);
	}

	private static Fenris fenris(ServerLevel level) {
		return level.getEntities(HelaEntities.FENRIS, Entity::isAlive).stream().findFirst().orElse(null);
	}

	private void skies() {
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		there(9, 82, 150, 176, -6);
		settle();
		ctx.waitTicks(60);
		shot("a0_before");
		for (Embers.Phase phase : new Embers.Phase[]{Embers.Phase.GREEN, Embers.Phase.RED}) {
			sp.getServer().runOnServer(s -> asgard(s).setAttached(HelaModule.EMBERS, new Embers(phase, asgard(s).getGameTime() - 1000)));
			there(9, 82, 150, 176, -6);
			ctx.waitTicks(30);
			shot("a1_bridge_" + phase.name().toLowerCase(java.util.Locale.ROOT));
			there(9, 82, 150, 176, -55);
			ctx.waitTicks(10);
			shot("a2_up_" + phase.name().toLowerCase(java.util.Locale.ROOT));
			there(-95, 118, 80, 218, 18);
			ctx.waitTicks(30);
			shot("a3_town_" + phase.name().toLowerCase(java.util.Locale.ROOT));
			there(0.5, 74, -60, 180, -2);
			ctx.waitTicks(20);
			shot("a4_hall_" + phase.name().toLowerCase(java.util.Locale.ROOT));
		}
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
	}

	/** Blocks of the bridge, of the door of the observatory and of the hall that are not air. */
	private long blocks() {
		return sp.getServer().computeOnServer(s -> {
			ServerLevel level = asgard(s);
			long sum = 7;
			for (BlockPos pos : BlockPos.betweenClosed(-6, 66, 120, 6, 80, 204)) sum = sum * 31 + net.minecraft.world.level.block.Block.getId(level.getBlockState(pos));
			return sum;
		});
	}

	private void strikeDead() {
		sp.getServer().runOnServer(s -> dead(asgard(s)).forEach(o -> {
			o.damageCooldownTime = 0;
			for (int i = 0; i < 4 && o.isAlive(); i++) o.hurtServer(asgard(s), s.overworld().damageSources().playerAttack(one(s)), 5000);
		}));
	}

	private void look(Predicate<Entity> which) {
		Vec3 at = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = one(s);
			return p.level().getEntities(EntityTypeTest.forClass(Entity.class), e -> e.isAlive() && which.test(e)).stream()
					.min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).map(e -> e.getBoundingBox().getCenter()).orElse(null);
		});
		if (at != null) face(at);
	}

	private void speak(boolean crouched) {
		sp.getServer().runOnServer(s -> {
			ServerPlayer p = one(s);
			p.setShiftKeyDown(crouched);
			p.level().getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.HEIMDALL).getFirst().interact(p, InteractionHand.MAIN_HAND, Vec3.ZERO);
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(3);
	}

	/** An act that asks for what this half of the fourth provides, for this world alone. Acts are read when a world is opened. */
	private static void act(Path world) {
		try {
			Path pack = world.resolve("datapacks/test"), acts = pack.resolve("data/test/mcu/act");
			Files.createDirectories(acts);
			Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"test\",\"min_format\":121,\"max_format\":9999}}");
			Files.writeString(acts.resolve("ragnarok.json"), """
					{"order":99,"missions":[
					{"id":"heimdall","needs":["mcu:ultron/sokovia"],"goals":[{"kind":"use","target":"mcu:heimdall"}],"rewards":[],"experience":0},
					{"id":"bridge","needs":["heimdall"],"goals":[{"kind":"use","target":"mcu:ragnarok"},{"kind":"defeat","target":"#mcu:fenris"}],"rewards":[],"experience":0},
					{"id":"hela","needs":["bridge"],"goals":[{"kind":"defeat","target":"#mcu:hela"}],"rewards":[],"experience":0}]}""");
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	/** Each part in turn, in a world that asks for all this, closed and opened again between them. */
	@SafeVarargs
	private static void asked(ClientGameTestContext ctx, Consumer<HelaFights>... parts) {
		int ground, failures = 0;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			HelaFights scenes = new HelaFights(ctx, sp, ground);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule fall_damage false", "difficulty normal", "gamemode survival @a"}) scenes.command(command);
			save = sp.getWorldSave();
		}
		act(save.getSaveDirectory());
		for (Consumer<HelaFights> part : parts) try (TestSingleplayerContext sp = save.open()) {
			sp.getConnection().waitForChunksRender();
			HelaFights scenes = new HelaFights(ctx, sp, ground);
			scenes.failures = failures;
			part.accept(scenes);
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private boolean told(String mission) {
		return test(p -> Stories.progress(p).isDone("test:ragnarok/" + mission));
	}

	private void event() {
		check("the missions of the test are there", test(p -> Stories.needs(p, "use:mcu:heimdall")));
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		command("gamemode survival @a");
		ctx.waitTicks(30); // on purpose: long enough for the mission to be open, if it was too soon
		check("nobody is called for what comes later", !test(Ragnaroks::isAwaited));
		server(p -> p.setAttached(McuAttachments.STORY, Stories.progress(p).finish("mcu:ultron/sokovia")));
		check("then Heimdall calls", within(60, Ragnaroks::isAwaited));
		ctx.waitTicks(15);
		shot("e00_called");
		// Crouched under the open sky, looking up.
		put(0.5, high, 0.5);
		ground(0, 0, 6);
		put(0.5, high, 0.5);
		command("tp @a 0.5 " + high + " 0.5 180 -88");
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(30);
		shot("e01_looking_up");
		boolean carried = within(260, p -> Asgard.isAsgard(p.level()));
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("and fetches whoever looks up, without any power of Thor", carried);
		if (!carried) there(0.5, 71, 210, 0, 0);
		check("Heimdall is at his post", within(200, p -> !p.level().getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.HEIMDALL).isEmpty()));
		command("gamemode survival @a");
		speak(false);
		ctx.waitTicks(20);
		shot("e02_he_speaks");
		check("he has been heard", within(40, p -> told("heimdall")));
		ctx.waitTicks(30);
		speak(false);
		check("otherwise he asks where to go, as before", ctx.computeOnClient(mc -> mc.gui.screen() instanceof DestinationScreen));
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
		speak(true);
		check("crouched, he asks whether one is sure", state() == null);
		speak(true);
		check("then sounds the horn", state() != null && state().stage() == RagnarokRules.Stage.NOTICE);
		long before = blocks();
		ctx.waitTicks(25);
		shot("e03_alert");
		there(0.5, 71, 192, 180, 0);
		ctx.waitTicks(100);
		shot("e04_green_rises");
		check("the first wave", stage(300, RagnarokRules.Stage.WAVES));
		check("the dead rise on the bridge", until(400, () -> dead() > 0));
		there(0.5, 71, 168, 180, 3);
		look(e -> e instanceof DeadOne);
		ctx.waitTicks(12);
		shot("e05_out_of_the_ground");
		ctx.waitTicks(80);
		look(e -> e instanceof DeadOne);
		shot("e06_the_dead");
		command("gamemode spectator @a");
		there(7, 78, 190, 165, 22);
		check("some reach the observatory", until(900, () -> state() != null && state().gate() < RagnarokRules.GATE));
		shot("e07_at_the_door");
		check("never a crowd (" + dead() + ")", dead() <= RagnarokRules.cap(1, 0));
		command("gamemode survival @a");
		// Lost on purpose.
		sp.getServer().runOnServer(s -> {
			for (int i = 0; i < RagnarokRules.GATE; i++) Ragnaroks.strike(asgard(s));
		});
		check("an observatory that falls ends it", stage(10, RagnarokRules.Stage.SETTLING));
		ctx.waitTicks(20);
		shot("e08_lost");
		check("none of them stays", dead() == 0);
		check("nothing is left of it", until(300, () -> state() == null && sp.getServer().computeOnServer(s -> !asgard(s).hasAttached(HelaModule.EMBERS))));
		check("not a block has moved", blocks() == before);
		check("the mission still waits", !told("bridge"));

		there(0.5, 71, 205, 0, 0);
		speak(true);
		speak(true);
		check("the horn sounds again", state() != null);
		there(0.5, 71, 168, 180, 3);
		for (int i = 0; i < 300 && !(state().stage() == RagnarokRules.Stage.WAVES && state().wave() == RagnarokRules.LAST); i++) {
			strikeDead();
			ctx.waitTicks(10);
		}
		check("up to the last wave", state().wave() == RagnarokRules.LAST);
		check("Fenris comes", until(400, () -> sp.getServer().computeOnServer(s -> fenris(asgard(s)) != null)));
		look(e -> e instanceof Fenris);
		ctx.waitTicks(25);
		shot("e09_fenris");
		int[] actions = {Fenris.BITE, Fenris.POUNCE, Fenris.RUN, Fenris.HOWL};
		String[] names = {"bite", "pounce", "run", "howl"};
		boolean[] seen = new boolean[4];
		for (int i = 0; i < 2400 && !(seen[0] && seen[1] && seen[2] && seen[3]); i++) {
			int now = sp.getServer().computeOnServer(s -> fenris(asgard(s)) == null ? -1 : fenris(asgard(s)).action());
			for (int k = 0; k < 4; k++) if (now == actions[k] && !seen[k]) {
				seen[k] = true;
				look(e -> e instanceof Fenris);
				ctx.waitTicks(k == 2 ? 22 : 9);
				shot("e1" + k + "_" + names[k]);
			}
			// Now near him, now far away: he has something for each. He chooses by chance: where he can still show what is missing.
			if (i % 60 == 0) {
				if (!seen[3]) strikeDead(); // he only calls others when he is alone
				boolean far = seen[0] || i % 120 == 0 && !(seen[1] && seen[2]);
				double z = sp.getServer().computeOnServer(s -> fenris(asgard(s)) == null ? 160 : fenris(asgard(s)).getZ()) + (far ? 11 : 3);
				there(0.5, 71, Math.min(z, 190), 180, 3);
			}
			ctx.waitTick();
		}
		check("he bites, pounces, runs and howls (" + java.util.Arrays.toString(seen) + ")", seen[0] && seen[1] && seen[2] && seen[3]);
		check("saved in the middle of it (" + state() + ")", state().beast() && state().master().isPresent());
	}

	private void eventAgain() {
		check("still in Asgard", test(p -> Asgard.isAsgard(p.level())));
		check("it goes on where it was (" + state() + ")", state() != null && state().stage() == RagnarokRules.Stage.WAVES && state().wave() == RagnarokRules.LAST);
		check("with Fenris", until(200, () -> sp.getServer().computeOnServer(s -> fenris(asgard(s)) != null)));
		ctx.waitTicks(60); // on purpose: a second one would be there by then
		check("one of him, not two", sp.getServer().computeOnServer(s -> asgard(s).getEntities(HelaEntities.FENRIS, Entity::isAlive).size()) == 1);
		there(0.5, 71, 170, 180, 3);
		// However hard one hits, he takes only so much at a time.
		for (int i = 0; i < 80 && sp.getServer().computeOnServer(s -> fenris(asgard(s)) != null); i++) {
			sp.getServer().runOnServer(s -> {
				Fenris wolf = fenris(asgard(s));
				if (wolf.distanceTo(one(s)) > 25) one(s).teleportTo(0.5, 71, Math.min(wolf.getZ() + 5, 200));
				wolf.damageCooldownTime = 0;
				wolf.hurtServer(asgard(s), one(s).damageSources().playerAttack(one(s)), 60);
			});
			if (i == 40) shot("f00_furious");
			ctx.waitTicks(6);
		}
		check("he falls", sp.getServer().computeOnServer(s -> fenris(asgard(s)) == null));
		for (int i = 0; i < 200 && state() != null && state().stage() == RagnarokRules.Stage.WAVES; i++) {
			strikeDead();
			ctx.waitTicks(10);
		}
		check("the bridge has held", state() != null && state().stage() == RagnarokRules.Stage.THRONE);
		ctx.waitTicks(30);
		shot("f01_held");
		check("and the story knows", within(40, p -> told("bridge")));
		check("so does the event", test(p -> p.getAttachedOrElse(HelaModule.BRIDGE_HELD, false)));
		check("nobody waits in the palace yet", sp.getServer().computeOnServer(s -> hela(asgard(s)) == null));
		// A peaceful world has none of this.
		command("difficulty peaceful");
		check("peaceful, it ends by itself", stage(20, RagnarokRules.Stage.SETTLING));
		check("altogether", until(300, () -> state() == null));
		there(0.5, 71, 205, 0, 0);
		speak(true);
		speak(true);
		check("and does not begin", state() == null);
		command("difficulty normal");
		speak(true);
		speak(true);
		check("whoever held the bridge goes straight to the palace", state() != null && state().stage() == RagnarokRules.Stage.THRONE);
		command("mcu ragnarok stop");
		check("an operator can end it", state() != null && state().stage() == RagnarokRules.Stage.SETTLING);
	}

	// ------------------------------------------------------------------------------------------------ Hela

	private int action() {
		return sp.getServer().computeOnServer(s -> hela(asgard(s)) == null ? -1 : hela(asgard(s)).action());
	}

	private boolean attack(int action, String name, int after) {
		boolean seen = begins(action);
		look(e -> e instanceof Hela);
		ctx.waitTicks(after);
		shot(name);
		return seen;
	}

	/** Waits until she does that. Her blows throw one out of the hall: back in, or she would find nobody left. */
	private boolean begins(int action) {
		Draws draws = new Draws(40, Trooper.NONE, Trooper.NONE, Trooper.AWAKEN, Hela.LUNGE);
		for (int i = 0; ; i++) {
			int now = action();
			if (now == action) return true;
			if (!draws.goOn(now)) return false;
			if (i % 20 == 0) sp.getServer().runOnServer(s -> {
				if (!Ragnaroks.isInHall(one(s))) one(s).teleportTo(0.5, 71, -61);
			});
			ctx.waitTick();
		}
	}

	private void hall() {
		server(p -> p.setAttached(McuAttachments.STORY, Stories.progress(p).finish("mcu:ultron/sokovia").finish("test:ragnarok/heimdall").finish("test:ragnarok/bridge").finish("mcu:darkness/heimdall").finish("mcu:darkness/bridge")));
		there(0.5, 71, -60, 180, 0);
		settle();
		command("gamemode survival @a");
		command("mcu ragnarok hela");
		check("it begins at the throne", state() != null && state().stage() == RagnarokRules.Stage.THRONE);
	}

	private void hurtHela(float amount) {
		sp.getServer().runOnServer(s -> {
			Hela she = hela(asgard(s));
			if (she == null) return;
			she.damageCooldownTime = 0;
			she.hurtServer(asgard(s), one(s).damageSources().playerAttack(one(s)), amount);
		});
	}

	private void boss() {
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		hall();
		check("two guards watch over it", until(200, () -> sp.getServer().computeOnServer(s -> !asgard(s).getEntities(Phase3Entities.ASGARDIAN, a -> a.isAlive() && a.role() == Asgardian.Role.GUARD && Ragnaroks.isInHall(a)).isEmpty())));
		check("Hela comes for whoever enters the hall", until(200, () -> action() >= 0));
		look(e -> e instanceof Hela);
		ctx.waitTicks(25);
		shot("b01_she_rises");
		check("and fights", until(200, () -> action() != Trooper.AWAKEN));
		check("the guards of the palace fall first", until(200, () -> sp.getServer().computeOnServer(s -> asgard(s).getEntities(Phase3Entities.ASGARDIAN, a -> a.isAlive() && a.role() == Asgardian.Role.GUARD && Ragnaroks.isInHall(a)).isEmpty())));
		check("blades under one's feet", attack(Hela.SPIKES, "b02_cracks", 14));
		ctx.waitTicks(12);
		shot("b03_spikes");
		there(0.5, 71, -62, 180, 0);
		check("a fan of them", attack(Hela.FAN, "b04_fan_sign", 14));
		ctx.waitTicks(9);
		shot("b05_fan");
		// Close to her, her sword.
		for (int i = 0; i < 260 && action() != Hela.SLASH; i++) {
			sp.getServer().runOnServer(s -> {
				Hela she = hela(asgard(s));
				if (she.distanceTo(one(s)) > 3.5) one(s).teleportTo(she.getX(), she.getY(), Math.min(she.getZ() + 2.6, -58));
			});
			ctx.waitTicks(5);
		}
		check("her sword, all around", attack(Hela.SLASH, "b06_slash", 8));
		aside();
		check("out of reach from outside the hall", sp.getServer().computeOnServer(s -> {
			Hela she = hela(asgard(s));
			ServerPlayer p = one(s);
			Vec3 at = p.position();
			p.setPos(0.5, 71, -50);
			she.damageCooldownTime = 0;
			boolean hurt = she.hurtServer(asgard(s), p.damageSources().playerAttack(p), 20);
			p.setPos(at);
			return !hurt;
		}));
		// Half way.
		there(0.5, 71, -64, 180, 0);
		for (int i = 0; i < 300 && !sp.getServer().computeOnServer(s -> hela(asgard(s)).isCrowned()); i++) {
			hurtHela(30);
			ctx.waitTicks(2);
		}
		sp.getServer().runOnServer(s -> {
			Hela she = hela(asgard(s));
			one(s).teleportTo(she.getX(), 71, she.getZ() + 4.2);
			for (Asgardian other : asgard(s).getEntities(Phase3Entities.ASGARDIAN, a -> a.distanceTo(she) < 9)) other.discard();
		});
		for (int i = 0; i < 4; i++) {
			look(e -> e instanceof Hela);
			shot("b07_antlers_" + i);
			ctx.waitTicks(11);
		}
		check("half way, her antlers come out", sp.getServer().computeOnServer(s -> hela(asgard(s)).isCrowned()));
		there(0.5, 71, -60, 180, 0);
		check("her blades form walls", attack(Hela.WALLS, "b09_wall_signs", 22));
		check("which stand", until(60, () -> sp.getServer().computeOnServer(s -> asgard(s).getEntities(HelaEntities.GROUND_BLADE, b -> b.tickCount > b.comes()).size() >= 12)));
		ctx.waitTicks(10);
		command("gamemode spectator @a");
		there(8, 80, -58, 150, 30);
		shot("b10_walls_above");
		there(0.5, 71, -58, 180, 0);
		shot("b11_walls");
		command("gamemode survival @a");
		through();
		storm();
		// The end of her.
		int had = experience();
		for (int i = 0; i < 80 && action() >= 0; i++) {
			hurtHela(40);
			ctx.waitTicks(5);
		}
		ctx.waitTicks(12);
		shot("b12_beaten");
		check("she falls", action() < 0);
		// It lies where she fell: one goes and takes it.
		server(p -> p.level().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, p.getBoundingBox().inflate(40)).stream().findFirst().ifPresent(orb -> p.teleportTo(orb.getX(), orb.getY(), orb.getZ())));
		check("experience", within(100, p -> p.totalExperience > had));
		check("the sword and the headdress are theirs", within(40, p -> p.getInventory().countItem(HelaItems.NECROSWORD) == 1 && p.getInventory().countItem(HelaItems.headdress()) == 1));
		check("the story knows", within(40, p -> told("hela")));
		check("the sky clears", state() == null || state().stage() == RagnarokRules.Stage.SETTLING);
		check("nothing is left of it", until(400, () -> state() == null));
		check("not even her blades", sp.getServer().computeOnServer(s -> asgard(s).getEntities(HelaEntities.GROUND_BLADE, Entity::isAlive).isEmpty()));
		// Beaten once, she can be beaten again, from the first wave, and gives nothing twice.
		there(0.5, 71, 205, 0, 0);
		check("Heimdall is there", within(200, p -> !p.level().getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.HEIMDALL).isEmpty()));
		speak(true);
		speak(true);
		check("the whole of it can be done again", state() != null && state().stage() == RagnarokRules.Stage.NOTICE && state().wave() == 1);
		command("mcu ragnarok stop");
		check("ended", until(300, () -> state() == null));
		command("mcu ragnarok hela");
		there(0.5, 71, -64, 180, 0);
		check("she comes back", until(200, () -> action() >= 0));
		until(200, () -> action() != Trooper.AWAKEN);
		for (int i = 0; i < 120 && action() >= 0; i++) {
			hurtHela(60);
			ctx.waitTicks(5);
		}
		ctx.waitTicks(30); // on purpose: what is given comes at the next tick, and one more must not
		check("one sword is enough", test(p -> p.getInventory().countItem(HelaItems.NECROSWORD) == 1 && p.getInventory().countItem(HelaItems.headdress()) == 1));
	}

	/** Whoever leaves the crack under them is not hurt by it. */
	private void aside() {
		command("effect clear @a minecraft:resistance");
		boolean missed = false;
		for (int tries = 0; tries < 6 && !missed; tries++) {
			there(0.5, 71, -62, 180, 0);
			sp.getServer().runOnServer(s -> one(s).setHealth(one(s).getMaxHealth()));
			if (!begins(Hela.SPIKES)) break;
			ctx.waitTicks(8);
			sp.getServer().runOnServer(s -> {
				ServerPlayer p = one(s);
				Vec3 free = null;
				var blades = asgard(s).getEntities(HelaEntities.GROUND_BLADE, Entity::isAlive);
				for (int i = 0; i < 16 && free == null; i++) {
					Vec3 at = new Vec3(p.getX() + Math.cos(i * Math.PI / 8) * 4.5, 71, p.getZ() + Math.sin(i * Math.PI / 8) * 4.5);
					if (Math.abs(at.x) < 10 && at.z < -59 && blades.stream().allMatch(b -> b.position().subtract(at).horizontalDistance() > 2.2)) free = at;
				}
				if (free != null) p.teleportTo(free.x, free.y, free.z);
			});
			float had = ownHealth();
			ctx.waitTicks(20);
			missed = ownHealth() >= had - 0.1f;
		}
		check("a few steps aside are enough", missed);
		command("effect give @a minecraft:resistance infinite 4 true");
	}

	/** Through the three walls, by the way each leaves. */
	private void through() {
		boolean passed = false;
		for (int tries = 0; tries < 5 && !passed; tries++) {
			there(0.5, 71, -61, 180, 0);
			sp.getServer().runOnServer(s -> one(s).setHealth(one(s).getMaxHealth()));
			command("effect give @a minecraft:resistance infinite 4 true");
			// Her blows throw one out of the hall: back in at once, or she would find nobody left.
			for (int i = 0; i < 400 && action() != Hela.WALLS; i++) {
				if (i % 5 == 0) sp.getServer().runOnServer(s -> {
					ServerPlayer p = one(s);
					if (Math.abs(p.getX()) > 8 || p.getZ() > -59 || p.getZ() < -64) p.teleportTo(0.5, 71, -61);
				});
				ctx.waitTicks(4);
			}
			if (action() != Hela.WALLS) break;
			ctx.waitTicks(HelaRules.WALL_SIGN + 4);
			command("effect clear @a minecraft:resistance");
			// She is not looked after any more: only the walls count.
			double[] row = sp.getServer().computeOnServer(s -> asgard(s).getEntities(HelaEntities.GROUND_BLADE, Entity::isAlive).stream().mapToDouble(b -> Math.round(b.getZ() * 2) / 2.0).distinct().sorted().toArray());
			sp.getServer().runOnServer(s -> {
				hela(asgard(s)).setNoAi(true);
				one(s).setHealth(one(s).getMaxHealth());
				one(s).teleportTo(0.5, 71, Math.max(row.length == 0 ? 0 : row[row.length - 1] + 3, one(s).getZ()));
			});
			ctx.waitTicks(3);
			float had = ownHealth();
			passed = row.length > 0;
			for (int i = row.length - 1; i >= 0; i--) {
				double z = row[i];
				double way = sp.getServer().computeOnServer(s -> {
					double[] xs = asgard(s).getEntities(HelaEntities.GROUND_BLADE, b -> Math.abs(b.getZ() - z) < 0.6).stream().mapToDouble(Entity::getX).sorted().toArray();
					double best = 0, wide = 0;
					for (int k = 0; k + 1 < xs.length; k++) if (xs[k + 1] - xs[k] > wide) {
						wide = xs[k + 1] - xs[k];
						best = (xs[k + 1] + xs[k]) / 2;
					}
					return best;
				});
				passed &= walk(way, z + 1.6) && walk(way, z - 1.6);
			}
			passed &= ownHealth() >= had - 0.1f;
			McuMod.LOGGER.info("[walls] try {}: rows {}, health {} of {}, {}", tries, java.util.Arrays.toString(row), ownHealth(), had, passed);
			sp.getServer().runOnServer(s -> hela(asgard(s)).setNoAi(false));
		}
		check("there is a way through all of her walls", passed);
		command("effect give @a minecraft:resistance infinite 4 true");
	}

	private void storm() {
		check("nothing wakes in those who are not Thor", !test(InnerStorm::isAwake));
		server(p -> HeroPowers.grantPath(p, "thor"));
		sp.getServer().runOnServer(s -> {
			Hela she = hela(asgard(s));
			one(s).teleportTo(she.getX(), she.getY(), Math.min(she.getZ() + 5, -58));
		});
		check("beside her, the lightning of Thor wakes", within(60, InnerStorm::isAwake));
		look(e -> e instanceof Hela);
		ctx.waitTicks(4);
		shot("b13_inner_storm");
		float before = sp.getServer().computeOnServer(s -> hela(asgard(s)).getHealth());
		hurtHela(1);
		float after = sp.getServer().computeOnServer(s -> hela(asgard(s)).getHealth());
		check("and strikes with every blow (" + (before - after) + ")", before - after > 4);
	}

	// ------------------------------------------------------------------------------------------------ what she leaves

	private void rewards() {
		ground(0, 0, 40);
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HelaItems.NECROSWORD));
		});
		put(0.5, high, 0.5);
		for (int i = -1; i <= 1; i++) command("summon minecraft:husk " + (0.5 + i * 2.2) + " " + high + " -8.5 {NoAI:1b,Tags:[t],Health:200f,attributes:[{id:\"minecraft:max_health\",base:200.0}]}");
		command("tp @a 0.5 " + high + " 0.5 180 4");
		ctx.waitTicks(20);
		check("no blade before", soon(60, () -> count(HelaEntities.THROWN_BLADE) == 0));
		use();
		check("three blades fly", count(HelaEntities.THROWN_BLADE) == 3);
		shot("g01_thrown");
		ctx.waitTicks(15);
		check("and strike", soon(40, () -> bruised() >= 1));
		check("then nothing is left of them", within(60, p -> count(HelaEntities.THROWN_BLADE) == 0));
		check("the sword only wears", test(p -> p.getMainHandItem().is(HelaItems.NECROSWORD) && p.getMainHandItem().getDamageValue() == 1));
		float before = wounds();
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		use();
		ctx.waitTicks(8);
		shot("g02_raised");
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(20);
		soon(40, () -> wounds() - before > 5);
		check("crouched, a line of them comes out of the ground (" + (wounds() - before) + ")", wounds() - before > 5);
		int few = 5;
		// Under her antlers.
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(HelaItems.headdress())));
		ctx.waitTicks(60);
		use();
		check("under her antlers, five fly", count(HelaEntities.THROWN_BLADE) == 5);
		shot("g03_crowned");
		ctx.waitTicks(70);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		use();
		int row = count(HelaEntities.GROUND_BLADE);
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("and more come out of the ground (" + row + ")", row > few);
		ctx.waitTicks(60);
		// The dead do not touch those who wear them.
		command("kill @e[type=!player]");
		command("effect give @a minecraft:resistance infinite 4 true");
		command("summon mcu:dead_warrior 4.5 " + high + " -4.5");
		check("the dead leave one alone", !within(100, p -> all(p.level(), HelaEntities.DEAD_WARRIOR).stream().anyMatch(o -> o.getTarget() == p)));
		server(p -> Gear.set(p, GearSlot.FACE, ItemStack.EMPTY));
		check("only as long as one wears them", within(100, p -> all(p.level(), HelaEntities.DEAD_WARRIOR).stream().anyMatch(o -> o.getTarget() == p)));
		// His shield.
		shield();
		command("kill @e[type=!player]");
		command("summon mcu:dead_archer 0.5 " + high + " -13.5");
		check("an archer draws", within(300, p -> all(p.level(), HelaEntities.DEAD_ARCHER).stream().anyMatch(o -> o.action() == DeadOne.DRAW)));
		ctx.waitTicks(20);
		face(sp.getServer().computeOnServer(s -> s.overworld().getEntities(HelaEntities.DEAD_ARCHER, Entity::isAlive).getFirst().getBoundingBox().getCenter()));
		shot("g05_archer");
		check("and shoots", within(60, p -> count(HelaEntities.DEAD_ARROW) > 0));
	}

	private void shield() {
		// He raises it on his way to somebody; from close by he only strikes, and he may have come close before he was allowed to.
		server(p -> all(p.level(), HelaEntities.DEAD_WARRIOR).forEach(o -> o.teleportTo(p.getX() + 4, p.getY(), p.getZ() - 5)));
		boolean guards = within(300, p -> all(p.level(), HelaEntities.DEAD_WARRIOR).stream().anyMatch(o -> o.action() == DeadOne.GUARD));
		check("a warrior raises his shield", guards);
		face(sp.getServer().computeOnServer(s -> s.overworld().getEntities(HelaEntities.DEAD_WARRIOR, Entity::isAlive).getFirst().getBoundingBox().getCenter()));
		shot("g04_guard");
		check("it stops a blow, and gives at the third", test(p -> {
			DeadOne he = all(p.level(), HelaEntities.DEAD_WARRIOR).getFirst();
			he.act(DeadOne.GUARD);
			Vec3 to = p.position().subtract(he.position());
			he.setYHeadRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
			float had = he.getHealth();
			for (int i = 0; i < 2; i++) he.hurtServer(p.level(), p.damageSources().playerAttack(p), 4);
			boolean stopped = he.getHealth() == had && he.action() == DeadOne.GUARD;
			he.hurtServer(p.level(), p.damageSources().playerAttack(p), 4);
			return stopped && he.action() == DeadOne.BREAK;
		}));
	}

	private float wounds() {
		return sp.getServer().computeOnServer(s -> (float) s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.HUSK, Entity::isAlive).stream().mapToDouble(h -> h.getMaxHealth() - h.getHealth()).sum());
	}

	private int bruised() {
		return sp.getServer().computeOnServer(s -> (int) s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.HUSK, Entity::isAlive).stream().filter(h -> h.getHealth() < h.getMaxHealth()).count());
	}

	// ------------------------------------------------------------------------------------------------ what she catches

	/** How many of it there are, wherever: carried, kept for its owner, lying, standing in the ground, in the air. */
	private int copies(Item item) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = one(s);
			int count = p.getInventory().countItem(item);
			for (ItemStack kept : KeptWeapons.of(p)) if (kept.is(item)) count += kept.getCount();
			for (ServerLevel level : s.getAllLevels()) for (Entity e : level.getAllEntities()) {
				if (e.isRemoved()) continue;
				if (e instanceof ItemEntity lying && lying.getItem().is(item)) count++;
				else if (e instanceof ThrowableItemProjectile flying && flying.getItem().is(item)) count++;
				else if (e instanceof RestingMjolnir standing && standing.getItem().is(item)) count++;
			}
			return count;
		});
	}

	private int kept() {
		return sp.getServer().computeOnServer(s -> KeptWeapons.of(one(s)).size());
	}

	/** Beside a Hela who stands still, in the open. */
	private void facing(Item weapon) {
		command("kill @e[type=!player]");
		ctx.waitTicks(4);
		server(p -> {
			p.getInventory().clearContent();
			p.setHealth(p.getMaxHealth());
			fill(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
		});
		put(0.5, high, 6.5);
		command("summon mcu:hela 0.5 " + high + " -3.5 {Rotation:[0f,0f],Tags:[still]}");
		check("she looks", within(20, p -> !all(p.level(), HelaEntities.HELA).isEmpty()));
		server(p -> all(p.level(), HelaEntities.HELA).forEach(h -> h.setNoAi(true)));
		command("tp @a 0.5 " + high + " 6.5 180 2");
		ctx.waitTicks(12);
	}

	/** Thrown the way players do. */
	private boolean caught() {
		refill();
		throwHeld(2);
		return within(40, p -> !KeptWeapons.of(p).isEmpty());
	}

	/** What she holds, seen from up close; then back where one was. */
	private void closer(String name) {
		put(0.5, high, 0.2);
		face(new Vec3(0.5, high + 1.45, -3.5));
		fov(40);
		ctx.waitTicks(4);
		shot(name);
		fov(70);
		put(0.5, high, 6.5);
	}

	private void keep() {
		ground(0, 0, 40);
		command("gamemode survival @a");
		command("effect give @a minecraft:resistance infinite 4 true");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "thor");
			maxOut(p, "thor");
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
		});
		Item hammer = Phase1Items.MJOLNIR;
		facing(hammer);
		check("she catches the hammer", caught());
		ctx.waitTicks(6);
		closer("k01_caught");
		check("one hammer in all (" + copies(hammer) + ")", copies(hammer) == 1);
		check("which she shows", test(p -> all(p.level(), HelaEntities.HELA).getFirst().caught().is(hammer)));
		check("and gives back by herself", within(HelaRules.HOLDS + 20, p -> p.getInventory().countItem(hammer) == 1));
		check("still one", copies(hammer) == 1 && kept() == 0);
		check("her hand is empty", test(p -> all(p.level(), HelaEntities.HELA).getFirst().caught().isEmpty()));
		refill();
		throwHeld(3);
		check("not another right after", !within(40, p -> !KeptWeapons.of(p).isEmpty()));
		check("it hits her instead, and comes back", within(60, p -> p.getInventory().countItem(hammer) == 1 && all(p.level(), HelaEntities.HELA).getFirst().getHealth() < HelaRules.HEALTH) && copies(hammer) == 1);

		// From behind.
		facing(hammer);
		server(p -> all(p.level(), HelaEntities.HELA).forEach(h -> {
			h.setYRot(180);
			h.setYBodyRot(180);
			h.setYHeadRot(180);
		}));
		check("nothing thrown at her back is caught", !caught());
		check("the hammer is back", within(80, p -> p.getInventory().countItem(hammer) == 1) && copies(hammer) == 1);

		// She falls while she holds it.
		facing(hammer);
		check("caught again", caught());
		server(p -> all(p.level(), HelaEntities.HELA).forEach(h -> h.hurtServer(p.level(), p.damageSources().genericKill(), 1e6f)));
		check("beaten, she lets go", within(5, p -> p.getInventory().countItem(hammer) == 1) && copies(hammer) == 1);
		facing(hammer);
		check("caught", caught());
		command("kill @e[type=!player]");
		server(p -> all(p.level(), HelaEntities.HELA).forEach(Entity::discard));
		check("gone, she lets go too", within(5, p -> p.getInventory().countItem(hammer) == 1) && copies(hammer) == 1);
		facing(hammer);
		check("caught", caught());
		command("difficulty peaceful");
		check("a world made peaceful gives it back", within(10, p -> p.getInventory().countItem(hammer) == 1) && copies(hammer) == 1);
		command("difficulty normal");

		// Death.
		facing(hammer);
		check("caught", caught());
		command("effect clear @a minecraft:resistance");
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1e6f));
		ctx.waitTicks(15); // on purpose: long enough for the dead to have dropped what they had
		check("dead, it is still theirs", copies(hammer) == 1);
		ctx.runOnClient(mc -> mc.player.respawn());
		check("and waits for them", within(100, p -> p.isAlive() && p.getInventory().countItem(hammer) == 1) && copies(hammer) == 1);
		ctx.setScreen(() -> null);
		command("effect give @a minecraft:resistance infinite 4 true");

		// Another world.
		facing(hammer);
		check("caught", caught());
		there(0.5, 71, 205, 0, 0);
		check("in another world, it is there", within(20, p -> p.getInventory().countItem(hammer) == 1) && copies(hammer) == 1);
		command("execute in minecraft:overworld run tp @a 0.5 " + high + " 6.5");
		ctx.waitTicks(20);

		// No room.
		facing(hammer);
		check("caught", caught());
		server(p -> {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).isEmpty() && i < 36) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
		});
		ctx.waitTicks(HelaRules.HOLDS + 80);
		shot("k02_no_room");
		check("with full pockets it waits, and does not fall", kept() == 1 && copies(hammer) == 1);
		command("gamemode creative @a");
		ctx.waitTicks(5); // on purpose: what is kept looks for a place at every tick
		check("even for whoever builds", copies(hammer) == 1);
		command("gamemode survival @a");
		server(p -> p.getInventory().setItem(20, ItemStack.EMPTY));
		check("until there is a place", within(5, p -> p.getInventory().countItem(hammer) == 1) && copies(hammer) == 1);

		// The other weapons that come back.
		facing(Phase3Items.STORMBREAKER);
		check("she catches Stormbreaker as well", caught());
		check("and gives it back", within(HelaRules.HOLDS + 20, p -> p.getInventory().countItem(Phase3Items.STORMBREAKER) == 1) && copies(Phase3Items.STORMBREAKER) == 1);
		Item shield = Phase1Items.VIBRANIUM_SHIELD;
		facing(shield);
		server(p -> {
			HeroPowers.grantPath(p, "soldier");
			maxOut(p, "soldier");
		});
		server(p -> {
			// The same throw as the ability, whatever key it has.
			var thrown = new ThrownShield(p.level(), p, p.getMainHandItem().copy());
			thrown.configure(5, 2);
			thrown.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, 1.6f, 0);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.level().addFreshEntity(thrown);
		});
		check("the shield too", within(40, p -> !KeptWeapons.of(p).isEmpty()));
		ctx.waitTicks(6);
		closer("k03_shield");
		check("which comes back", within(HelaRules.HOLDS + 20, p -> p.getInventory().countItem(shield) == 1) && copies(shield) == 1);

		// Closed while she holds it.
		facing(hammer);
		check("caught one last time", caught());
	}

	private void keepAgain() {
		check("found again after the world was closed", within(60, p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1));
		check("one of it, not two", copies(Phase1Items.MJOLNIR) == 1 && kept() == 0);
		check("nobody holds anything", test(p -> all(p.level(), HelaEntities.HELA).stream().allMatch(h -> h.caught().isEmpty())));
	}
}
