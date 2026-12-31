package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.BaseDomeScreen;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.energy.DomeGaps;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.phases.hela.KeptWeapons;
import com.mcumod.phases.hela.entity.HelaEntities;
import com.mcumod.phases.outriders.AssaultState;
import com.mcumod.phases.outriders.Assaults;
import com.mcumod.phases.outriders.OutriderItems;
import com.mcumod.phases.outriders.OutriderModule;
import com.mcumod.phases.outriders.OutriderRules;
import com.mcumod.phases.outriders.OutriderRules.Stage;
import com.mcumod.phases.outriders.entity.CullObsidian;
import com.mcumod.phases.outriders.entity.Lieutenant;
import com.mcumod.phases.outriders.entity.NeedleShip;
import com.mcumod.phases.outriders.entity.Outrider;
import com.mcumod.phases.outriders.entity.OutriderEntities;
import com.mcumod.phases.outriders.entity.Proxima;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.ultron.entity.UltronEntities;
import com.mcumod.phases.wakanda.WakandaCities;
import com.mcumod.phases.wakanda.block.DomeGeneratorBlock;
import com.mcumod.phases.wakanda.dome.BaseDomeBlockEntity;
import com.mcumod.phases.wakanda.dome.BaseDomePayloads;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The assault on Wakanda. Parts: look, event, lieutenants, rewards, amplifier, keep. */
final class OutriderScenes extends HydraFights {

	private OutriderScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y + 10); // the city goes deep: thirty blocks above the shallow flat world
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "look" -> twice(ctx, OutriderScenes::new, OutriderScenes::portraits, null);
			case "event" -> asked(ctx, OutriderScenes::event);
			case "lieutenants" -> asked(ctx, OutriderScenes::lieutenants);
			case "above" -> twice(ctx, OutriderScenes::new, OutriderScenes::above, null);
			case "rewards" -> twice(ctx, OutriderScenes::new, OutriderScenes::rewards, null);
			case "amplifier" -> twice(ctx, OutriderScenes::new, OutriderScenes::amplifier, OutriderScenes::amplifierAgain);
			case "guards" -> twice(ctx, OutriderScenes::new, OutriderScenes::guards, null);
			case "films" -> twice(ctx, OutriderScenes::new, OutriderScenes::films, null);
			case "crowd" -> twice(ctx, OutriderScenes::new, OutriderScenes::crowd, null);
			default -> twice(ctx, OutriderScenes::new, OutriderScenes::keep, OutriderScenes::keepAgain);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void act(Consumer<ServerLevel> what) {
		sp.getServer().runOnServer(s -> what.accept(s.overworld()));
	}

	/** One of them for its portrait, turned by {@code turn} from the one who looks, doing that. */
	private <T extends Trooper> void stand(EntityType<T> type, double x, double z, float turn, int action) {
		server(p -> {
			T one = type.create(p.level(), EntitySpawnReason.COMMAND);
			one.snapTo(x, high, z, 180 + turn, 0);
			one.setNoAi(true);
			one.setYBodyRot(180 + turn);
			one.setYHeadRot(180 + turn);
			p.level().addFreshEntity(one);
			if (action != 0) one.act(action);
		});
	}

	private void gone() {
		act(l -> l.getEntities(EntityTypeTest.forClass(Entity.class), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard));
	}

	private void hud(boolean shown) {
		ctx.runOnClient(mc -> {
			if (mc.gui.hud.isHidden() == shown) mc.gui.hud.toggle();
		});
	}

	private void fov(int degrees) {
		ctx.runOnClient(mc -> mc.options.fov().set(degrees));
	}

	private void eye(double x, double up, double z, double tx, double tup, double tz) {
		put(x, high + up, z);
		face(new Vec3(tx, high + tup, tz));
	}

	/** In the air, looking at that point; heights are counted from the streets of the city. */
	private void fly(double x, double up, double z, double tx, double tup, double tz) {
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			Vec3 to = new Vec3(tx - x, tup - up - 1.62, tz - z);
			p.connection.teleport(x, high + up, z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
		});
		ctx.waitTicks(6);
	}

	// ------------------------------------------------------------------------------------------------ how they look

	private void portraits() {
		ground(0, 0, 40);
		command("gamemode spectator @a");
		hud(false);
		fov(40);
		for (float turn : new float[]{25, 90, 160}) {
			gone();
			stand(OutriderEntities.OUTRIDER, -1.6, 6, turn, 0);
			stand(UltronEntities.ULTRON, 1.6, 6, turn, 0);
			eye(0, 0.2, 0.4, 0, 1.1, 6);
			settle();
			shot("a_outrider_" + (int) turn);
			gone();
			stand(OutriderEntities.CULL_OBSIDIAN, -2.6, 7, turn, 0);
			stand(OutriderEntities.PROXIMA, 0.4, 7, turn, 0);
			stand(HelaEntities.HELA, 2.6, 7, turn, 0);
			eye(0, 0.3, 0, 0, 1.7, 7);
			ctx.waitTicks(20);
			shot("b_lieutenants_" + (int) turn);
		}
		gone();
		stand(OutriderEntities.PROXIMA, 0, 5, 20, 0);
		eye(0.3, 0.3, 2.2, 0, 1.6, 5);
		ctx.waitTicks(20);
		shot("c_proxima");
		gone();
		stand(OutriderEntities.CULL_OBSIDIAN, 0, 5, 20, 0);
		eye(0.3, 1.3, 1.6, 0, 2.5, 5);
		ctx.waitTicks(20);
		shot("c_cull");
		gone();
		stand(OutriderEntities.OUTRIDER, 0, 5, 30, 0);
		eye(0.3, -0.3, 2.2, 0, 1, 5);
		ctx.waitTicks(20);
		shot("c_outrider");
		int[][] beast = {{Outrider.SPRING, 13}, {Outrider.LEAP, 3}, {Outrider.LEAP, 11}, {Outrider.CLAW, 6}, {Outrider.CLAW, 11}, {Outrider.CLING, 12}, {Outrider.CLING, 18}};
		eye(0, 0.4, 0.4, 0, 1.0, 6);
		for (int i = 0; i < beast.length; i++) {
			gone();
			stand(OutriderEntities.OUTRIDER, -1.8, 6, 90, beast[i][0]);
			stand(OutriderEntities.OUTRIDER, 1.8, 6, 30, beast[i][0]);
			ctx.waitTicks(beast[i][1]);
			shot("d" + i + "_outrider_" + beast[i][0]);
		}
		int[][] giant = {{CullObsidian.SLAM, 20}, {CullObsidian.SLAM, 32}, {CullObsidian.SWEEP, 12}, {CullObsidian.SWEEP, 20}, {CullObsidian.HURL, 14}, {CullObsidian.HURL, 32}, {Trooper.AWAKEN, 12}, {Trooper.AWAKEN, 44}, {Lieutenant.JUMP, 7}, {Trooper.DAZED, 14}};
		eye(0, 0.6, -1.4, 0, 1.9, 7);
		for (int i = 0; i < giant.length; i++) {
			gone();
			stand(OutriderEntities.CULL_OBSIDIAN, -2.4, 7, 70, giant[i][0]);
			stand(OutriderEntities.CULL_OBSIDIAN, 2.4, 7, 15, giant[i][0]);
			ctx.waitTicks(giant[i][1]);
			shot("e" + i + "_cull_" + giant[i][0]);
		}
		int[][] lance = {{Proxima.BOLTS, 16}, {Proxima.BOLTS, 24}, {Trooper.WIND_UP, 14}, {Trooper.LUNGE, 3}, {Proxima.DIVE, 15}, {Proxima.FALL, 6}, {Proxima.FALL, 15}, {Trooper.AWAKEN, 44}, {Trooper.DAZED, 14}};
		eye(0, 0.4, 0.8, 0, 1.3, 6);
		for (int i = 0; i < lance.length; i++) {
			gone();
			stand(OutriderEntities.PROXIMA, -1.6, 6, 70, lance[i][0]);
			stand(OutriderEntities.PROXIMA, 1.6, 6, 15, lance[i][0]);
			ctx.waitTicks(lance[i][1]);
			shot("f" + i + "_proxima_" + lance[i][0]);
		}
		// They run, and climb a wall that is in their way.
		gone();
		fov(60);
		command("gamemode creative @a");
		eye(-1, 0.2, 4.5, -5, 0.6, 9);
		act(l -> {
			for (int i = 0; i < 3; i++) {
				Outrider one = OutriderEntities.OUTRIDER.create(l, EntitySpawnReason.COMMAND);
				one.snapTo(-14, high, 8 + i * 2.2, -90, 0);
				l.addFreshEntity(one);
			}
		});
		command("fill 8 " + high + " 2 8 " + (high + 7) + " 18 minecraft:stone_bricks");
		command("summon mcu:wakandan_shield_guard 14 " + high + " 9 {NoAI:1b}");
		command("effect give @e[type=mcu:wakandan_shield_guard] minecraft:resistance infinite 4 true");
		for (int i = 0; i < 10; i++) {
			ctx.waitTicks(3);
			shot("g" + i + "_running");
		}
		boolean climbed = false;
		eye(3.5, 2, 5, 8, 3, 9.5);
		for (int i = 0; i < 60 && !climbed; i++) {
			ctx.waitTicks(2);
			climbed = level(l -> l.getEntities(OutriderEntities.OUTRIDER, o -> o.isClimbing() && o.getY() > high + 2).size() > 0);
		}
		shot("h0_climbing");
		check("they climb what is in their way", climbed);
		ctx.waitTicks(6);
		shot("h1_climbing");
		check("and get over it", until(200, () -> level(l -> l.getEntities(OutriderEntities.OUTRIDER, o -> o.getX() > 9).size() > 0)));
		// The hammer at the end of its chain, and a ship.
		gone();
		command("fill 8 " + high + " 2 8 " + (high + 7) + " 18 minecraft:air");
		ground(0, 0, 40);
		command("gamemode survival @a");
		command("effect give @a minecraft:resistance infinite 4 true");
		command("summon mcu:cull_obsidian -10 " + high + " 8");
		put(3, high, 8);
		boolean thrown = false;
		for (int i = 0; i < 900 && !thrown; i++) {
			ctx.waitTick();
			if (i % 40 == 0) put(3, high, 8);
			thrown = count(OutriderEntities.HAMMER) > 0;
		}
		check("he hurls his hammer", thrown);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 35, 12));
		ctx.waitTicks(1);
		shot("i0_hammer");
		ctx.waitTicks(5);
		shot("i1_hammer");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		gone();
		// Held and worn: the spear.
		server(this::reset);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(OutriderItems.SPEAR));
			p.getInventory().setItem(1, new ItemStack(OutriderItems.AMPLIFIER));
			p.getInventory().setItem(2, new ItemStack(Items.TRIDENT));
			p.getInventory().setItem(3, new ItemStack(Phase1Items.ARC_REACTOR));
		});
		command("tp @a 0.5 " + high + " 0.5 180 5");
		fov(40);
		for (CameraType type : new CameraType[]{CameraType.THIRD_PERSON_FRONT, CameraType.THIRD_PERSON_BACK}) {
			ctx.runOnClient(mc -> mc.options.setCameraType(type));
			ctx.waitTicks(15);
			shot("j_spear_" + type.name().toLowerCase(java.util.Locale.ROOT));
		}
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		fov(70);
		hud(true);
		ctx.waitTicks(220);
		shot("k0_first_person");
		ctx.getInput().pressKey(options -> options.keyInventory);
		ctx.waitTicks(8);
		shot("k1_inventory");
		ctx.setScreen(() -> null);
	}

	// ------------------------------------------------------------------------------------------------ the city

	private BlockPos middle() {
		return new BlockPos(0, high - 1, 0);
	}

	/** Builds it, with a plain around it as far as the ships fall, and waits for everybody to be at their post. */
	private void found() {
		hud(false);
		ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> mc.options.renderDistance().set(12));
		command("gamerule random_tick_speed 0");
		command("gamemode spectator @a");
		put(0, high + 1, 60);
		ctx.waitTicks(160);
		act(l -> {
			WakandaCities.build(l, middle());
			BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
			for (int x = -130; x <= 130; x++) for (int z = -130; z <= 140; z++) {
				if (Math.hypot(x, z) < 50 || !l.isLoaded(at.set(x, high - 1, z)) || !l.getBlockState(at).isAir() || !l.getBlockState(at.above()).isAir()) continue;
				l.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			}
		});
		ctx.waitTicks(160);
		// Nothing goes on for spectators alone: who looks on flies, and nobody is after them.
		command("gamemode creative @a");
		fly(0, 1, 60, 0, 1, 80);
	}

	private AssaultState state() {
		return level(l -> l.getAttached(OutriderModule.ASSAULT));
	}

	private boolean stage(int ticks, Stage stage) {
		return until(ticks, () -> state() != null && state().stage() == stage);
	}

	/** All of the city that must be the same afterwards: every block, its dome with what it has left, its generator, who holds which post. */
	private record City(long blocks, EnergyDome dome, float left, boolean fed, long posts, int guards) {
	}

	private City city() {
		return level(l -> {
			long sum = 7;
			for (BlockPos pos : BlockPos.betweenClosed(-62, high - 22, -62, 62, high + 40, 120)) sum = sum * 31 + Block.getId(l.getBlockState(pos));
			EnergyDome dome = EnergyDomes.all(l).getFirst();
			WakandaCities.City city = WakandaCities.all(l).getFirst();
			var state = l.getBlockState(city.generator());
			return new City(sum, dome, dome.reserve().left(dome.rules(), l.getGameTime()), state.getValue(DomeGeneratorBlock.ON), WakandaCities.posts(l, city), people(l).size());
		});
	}

	private List<Wakandan> people(ServerLevel l) {
		return l.getEntitiesOfClass(Wakandan.class, new AABB(middle()).inflate(130), Wakandan::isAlive);
	}

	/** Compared with how it was. */
	private void same(String when, City before) {
		City now = city();
		check(when + ": not a block has moved", now.blocks == before.blocks);
		check(when + ": the dome is the same, and as full (" + before.left + ", " + now.left + ")", now.dome.up(level(ServerLevel::getGameTime)) && now.dome.radius() == before.dome.radius() && now.dome.rules().equals(before.dome.rules())
				&& now.dome.powered() && now.left >= before.left - 0.01f && now.left <= Math.min(1, before.left + 0.2f));
		check(when + ": its generator is on", now.fed == before.fed);
		check(when + ": everybody is at a post (" + now.guards + "/" + before.guards + ")", now.posts == before.posts && now.guards == before.guards);
		String wounded = level(l -> people(l).stream().filter(w -> w.getHealth() != w.getMaxHealth()).map(w -> w + " " + w.getHealth() + "/" + w.getMaxHealth() + " at " + w.position() + ", " + w.getLastDamageSource()).toList()).toString();
		check(when + ": nobody is wounded" + (wounded.equals("[]") ? "" : " " + wounded), wounded.equals("[]"));
		check(when + ": no section is open", level(l -> !l.hasAttached(DomeGaps.GAP)));
		check(when + ": nothing of them is left", count(OutriderEntities.OUTRIDER) + count(OutriderEntities.CULL_OBSIDIAN) + count(OutriderEntities.PROXIMA) + count(OutriderEntities.SHIP) + count(OutriderEntities.HAMMER) == 0);
		check(when + ": the sky is clear", level(l -> !l.hasAttached(OutriderModule.DUSK)));
	}

	private void speak(boolean crouched) {
		server(p -> {
			Wakandan king = people(p.level()).stream().filter(w -> w.getType() == WakandaEntities.TCHALLA).findFirst().orElseThrow();
			p.setShiftKeyDown(crouched);
			king.interact(p, InteractionHand.MAIN_HAND, king.position());
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(3);
	}

	/** Nobody wounds them for a while: what they do is looked at, not who wins against the guards. */
	private void steel(EntityType<?> type) {
		act(l -> l.getEntities(type, Entity::isAlive).forEach(e -> ((net.minecraft.world.entity.LivingEntity) e).addEffect(
				new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 4, false, false))));
	}

	/** Four blocks from one of them, on the side away from the dome. */
	private void near() {
		Vec3 at = level(l -> l.getEntities(OutriderEntities.OUTRIDER, Entity::isAlive).stream().map(Entity::position).findFirst().orElse(null));
		if (at == null) return;
		double far = Math.hypot(at.x, at.z);
		put(at.x * (far + 4) / far, high, at.z * (far + 4) / far);
	}

	private boolean cling() {
		steel(OutriderEntities.OUTRIDER);
		return clinging() >= 3;
	}

	private void slay(int most) {
		server(p -> p.level().getEntities(OutriderEntities.OUTRIDER, Entity::isAlive).stream().limit(most).toList().forEach(o -> {
			o.removeAllEffects();
			o.damageCooldownTime = 0;
			o.hurtServer(p.level(), p.damageSources().playerAttack(p), 500);
		}));
	}

	private void toward(Predicate<Entity> which) {
		Vec3 at = level(l -> {
			ServerPlayer p = l.players().getFirst();
			return l.getEntities(EntityTypeTest.forClass(Entity.class), e -> e.isAlive() && which.test(e)).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).map(e -> e.getBoundingBox().getCenter()).orElse(null);
		});
		if (at != null) face(at);
	}

	/** Beside one that hangs on the dome, looking at it from outside; {@code which} of them from the gate on. */
	private void beside(int which, double away, double aside) {
		Vec3 at = level(l -> {
			List<Vec3> all = l.getEntities(OutriderEntities.OUTRIDER, o -> o.isAlive() && o.action() == Outrider.CLING).stream().map(o -> o.getBoundingBox().getCenter())
					.sorted(Comparator.comparingDouble(o -> Math.abs(o.x))).toList();
			return all.isEmpty() ? null : all.get(which % all.size());
		});
		if (at == null) return;
		Vec3 out = new Vec3(at.x, 0, at.z).normalize(), eye = at.add(out.scale(away)).add(-out.z * aside, 0, out.x * aside);
		fly(eye.x, Math.max(1, at.y - high + 0.5), eye.z, at.x, at.y - high, at.z);
	}

	private int clinging() {
		return level(l -> l.getEntities(OutriderEntities.OUTRIDER, o -> o.isAlive() && o.action() == Outrider.CLING).size());
	}

	/** Microseconds for a picture, and milliseconds for a tick of the server. */
	private String cost() {
		long total = 0;
		for (int i = 0; i < 60; i++) {
			ctx.waitTick();
			total += ctx.computeOnClient(mc -> mc.getFrameTimeNs());
		}
		long tick = sp.getServer().computeOnServer(s -> s.getAverageTickTimeNanos());
		return total / 60 / 1000 + " us a frame, " + tick / 1000 + " us a tick";
	}

	// ------------------------------------------------------------------------------------------------ an act for this world alone

	private static void act(Path world) {
		try {
			Path pack = world.resolve("datapacks/test"), acts = pack.resolve("data/test/mcu/act");
			Files.createDirectories(acts);
			Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"test\",\"min_format\":121,\"max_format\":9999}}");
			Files.writeString(acts.resolve("siege.json"), """
					{"order":99,"missions":[
					{"id":"wakanda","needs":["mcu:darkness/dormammu"],"goals":[{"kind":"use","target":"mcu:tchalla_calls"}],"rewards":[],"experience":0},
					{"id":"dome","needs":["wakanda"],"goals":[{"kind":"defeat","target":"#mcu:cull_obsidian"},{"kind":"defeat","target":"#mcu:proxima"},{"kind":"use","target":"mcu:dome_held"}],"rewards":[],"experience":0}]}""");
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static void asked(ClientGameTestContext ctx, Consumer<OutriderScenes> part) {
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			OutriderScenes scenes = new OutriderScenes(ctx, sp, ground);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule fall_damage false", "difficulty normal", "gamemode survival @a"}) scenes.command(command);
			save = sp.getWorldSave();
		}
		act(save.getSaveDirectory());
		try (TestSingleplayerContext sp = save.open()) {
			sp.getConnection().waitForChunksRender();
			OutriderScenes scenes = new OutriderScenes(ctx, sp, ground);
			part.accept(scenes);
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private boolean told(String mission) {
		return test(p -> Stories.progress(p).isDone("test:siege/" + mission));
	}

	// ------------------------------------------------------------------------------------------------ the event

	private void event() {
		found();
		hud(true);
		check("the missions of the test are there", test(p -> Stories.of(p.registryAccess()).asksFor("use:mcu:tchalla_calls")));
		command("gamemode survival @a");
		server(this::reset);
		command("effect give @a minecraft:resistance infinite 4 true");
		// Before it is time, the king has nothing of the kind to say.
		put(0.5, high + 5, -35.5);
		speak(false);
		check("nobody is called before it is time", !test(Assaults::isAwaited) && !told("wakanda"));
		server(p -> p.setAttached(McuAttachments.STORY, Stories.progress(p).finish("mcu:darkness/dormammu")));
		check("then the king asks for them", within(100, Assaults::isAwaited));
		ctx.waitTicks(15);
		shot("a0_called");
		speak(false);
		ctx.waitTicks(20);
		shot("a1_he_speaks");
		check("he has been heard", within(40, p -> told("wakanda")) && !told("dome"));
		City before = city();
		speak(true);
		check("crouched, he asks whether one is sure", state() == null);
		shot("a2_sure");
		// Its dome cut off: nothing to hold.
		act(l -> DomeGeneratorBlock.turn(l, WakandaCities.all(l).getFirst().generator(), false));
		ctx.waitTicks(5);
		speak(true);
		check("not while the dome is out", state() == null);
		act(l -> DomeGeneratorBlock.turn(l, WakandaCities.all(l).getFirst().generator(), true));
		ctx.waitTicks(130);
		act(l -> EnergyDomes.refill(l, before.dome.source(), new EnergyReserve(before.dome.rules().capacity(), l.getGameTime(), false)));
		command("difficulty peaceful");
		speak(true);
		check("nor in a peaceful world", state() == null);
		command("difficulty normal");
		ctx.waitTicks(210);
		speak(true);
		check("he asks again, later", state() == null);
		speak(true);
		check("then sounds the alarm", state() != null && state().stage() == Stage.NOTICE);
		ctx.waitTicks(20);
		shot("a3_alert");
		command("gamemode creative @a");
		fly(24, 3, 62, 0, 40, 108);
		for (int i = 0; i < 9; i++) {
			ctx.waitTicks(14);
			shot("b" + i + "_ships_fall");
		}
		check("three ships", until(200, () -> state().ships().size() == OutriderRules.SHIPS) && count(OutriderEntities.SHIP) == 3);
		fly(0, 8, 70, 0, 26, 108);
		ctx.waitTicks(100);
		hud(false);
		shot("c0_ships");
		fly(100, 40, 20, 0, 12, 90);
		ctx.waitTicks(20);
		shot("c1_ships_aside");
		hud(true);
		// Guards who come out to fight draw them away from the dome: how it is besieged is looked at while they stay in.
		check("the first wave", stage(200, Stage.WAVES));
		act(l -> people(l).stream().filter(Wakandan::isGuard).forEach(w -> w.setNoAi(true)));
		check("they jump down", until(300, () -> count(OutriderEntities.OUTRIDER) > 0));
		boolean thrown = until(1000, this::cling);
		if (!thrown) McuMod.LOGGER.info("[check] note: {} to come, the dome {}; {}", state().toCome(), level(l -> String.valueOf(com.mcumod.phases.outriders.Assaults.now(l).sphere())), level(l -> l.getEntities(OutriderEntities.OUTRIDER, e -> true).stream()
				.map(o -> o.getId() + " does " + o.action() + " at " + o.position() + " after " + o.getTarget() + (o.isAlive() ? "" : " dead") + ", seen for " + o.tickCount).toList()));
		check("and throw themselves at the dome", thrown);
		float shield = state().shield();
		check("which feels it (" + shield + ")", until(100, () -> state().shield() < OutriderRules.SHIELD));
		act(l -> people(l).stream().filter(Wakandan::isGuard).forEach(w -> w.setNoAi(false)));
		for (int i = 0; i < 3; i++) {
			hud(false);
			beside(i, 5, 4 - i * 3);
			shot("d" + i + "_at_the_dome");
		}
		hud(false);
		fly(6, 3, 66, 0, 5, 78);
		ctx.waitTicks(6);
		shot("d3_from_inside");
		fly(26, 16, 112, 0, 2, 66);
		ctx.waitTicks(20);
		shot("d4_from_above");
		hud(true);
		check("the guards come to the gate", until(300, () -> level(l -> people(l).stream().filter(w -> w.isGuard() && w.getZ() > 50).count() >= 3)));
		fly(8, 3, 48, 0, 1, 62);
		shot("d5_guards");
		check("the bars are there", level(l -> state().size() > 0));
		// In their midst, on foot.
		command("gamemode survival @a");
		put(0.5, high, 84.5);
		ctx.waitTicks(20);
		toward(e -> e instanceof Outrider);
		shot("e0_in_their_midst");
		command("effect clear @a minecraft:resistance");
		server(p -> p.setHealth(p.getMaxHealth()));
		check("some of them are left, guards or not (" + count(OutriderEntities.OUTRIDER) + ")", count(OutriderEntities.OUTRIDER) >= 5);
		int[] polls = {0};
		check("they come for whoever is outside", until(600, () -> {
			if (polls[0]++ % 20 == 0) near(); // they only see twelve blocks far, and hang all around the dome
			steel(OutriderEntities.OUTRIDER);
			return test(p -> p.getHealth() < p.getMaxHealth());
		}));
		toward(e -> e instanceof Outrider);
		shot("e1_struck");
		command("effect give @a minecraft:resistance infinite 4 true");
		check("never a crowd (" + count(OutriderEntities.OUTRIDER) + ")", count(OutriderEntities.OUTRIDER) <= OutriderRules.cap(1, 0));
		McuMod.LOGGER.info("[check] with {} of them: {}", count(OutriderEntities.OUTRIDER), cost());
		// Left alone they never stay in the way of the next wave.
		command("gamemode creative @a");
		fly(0, 12, 120, 0, 2, 76);
		int wave = state().wave();
		float had = state().shield();
		check("killed, the next one comes", until(2600, () -> {
			slay(3);
			return state().wave() > wave;
		}));
		check("and the dome has breathed (" + had + ", " + state().shield() + ")", state().shield() > Math.min(had, OutriderRules.SHIELD - 5) - 60);
		ctx.waitTicks(60);
		// Stopped by an operator: as if nothing had been.
		command("mcu outriders stop");
		check("an operator can end it", state() != null && state().stage() == Stage.SETTLING);
		fly(0, 8, 70, 0, 26, 108);
		ctx.waitTicks(50);
		shot("f0_they_leave");
		check("altogether", until(300, () -> state() == null));
		ctx.waitTicks(260);
		same("stopped", before);
		check("the mission still waits", !told("dome"));
		// Again, all its waves, up to the section that opens.
		command("mcu outriders start 3");
		check("it starts again, at the last wave", stage(400, Stage.WAVES) && state().wave() == 3);
		check("the third wave too", until(900, () -> state().toCome() == 0 || count(OutriderEntities.OUTRIDER) >= 12));
		hud(false);
		fly(-20, 5, 92, 4, 5, 70);
		ctx.waitTicks(100);
		shot("g0_third_wave");
		McuMod.LOGGER.info("[check] with {} of them: {}", count(OutriderEntities.OUTRIDER), cost());
		fly(-17, 6, 94, 0, 6, 72);
		ctx.waitTicks(10);
		shot("g1_before");
		check("a section opens", until(3000, () -> {
			slay(2);
			return state().open();
		}));
		for (int i = 0; i < 5; i++) {
			ctx.waitTicks(10);
			shot("g2_opening_" + i);
		}
		check("one sees that it is open", ctx.computeOnClient(mc -> mc.level.getAttached(DomeGaps.GAP) != null));
		check("and the last of them come", stage(20, Stage.LAST));
		check("they go in", until(2400, () -> {
			steel(OutriderEntities.OUTRIDER);
			return level(l -> l.getEntities(OutriderEntities.OUTRIDER, o -> Math.hypot(o.getX(), o.getZ()) < 66).size() > 0);
		}));
		shot("g3_the_city_seen");
		fly(4, 3, 52, 0, 4, 76);
		shot("g3_from_inside");
		check("one gets to the generator", until(1800, () -> {
			steel(OutriderEntities.OUTRIDER); // left to the guards, some nights there would be none to get there
			if (level(ServerLevel::getGameTime) % 100 == 0) {
				String where = level(l -> l.getEntities(OutriderEntities.OUTRIDER, Entity::isAlive).stream().map(o -> (int) o.getX() + "," + (int) (o.getY() - high) + "," + (int) o.getZ() + ":" + o.action())
						.collect(java.util.stream.Collectors.joining(" ")));
				McuMod.LOGGER.info("[check] {}", where);
			}
			return state() == null || state().stage() == Stage.SETTLING || state().generator() < OutriderRules.GENERATOR;
		}));
		fly(-29.5, 3.2, 4.5, -36, 1, 0);
		ctx.waitTicks(4);
		toward(e -> e instanceof Outrider);
		shot("g4_at_the_generator");
		// Let it be lost.
		check("left alone, they win", until(4000, () -> {
			steel(OutriderEntities.OUTRIDER);
			return state() == null || state().stage() == Stage.SETTLING;
		}));
		hud(true);
		ctx.waitTicks(10);
		shot("g5_lost");
		check("nothing is won", !told("dome") && test(p -> KeptWeapons.of(p).isEmpty() && p.getInventory().countItem(OutriderItems.SPEAR) == 0));
		check("it is over", until(400, () -> state() == null));
		ctx.waitTicks(300);
		same("lost", before);
	}

	// ------------------------------------------------------------------------------------------------ those who hold the city

	/** One who stands before the gate, and who has to go back there. */
	private static final int GATE = 4;

	private Wakandan guard(ServerLevel l) {
		return people(l).stream().filter(w -> w.post() == GATE).findFirst().orElseThrow();
	}

	private EnergyDome dome(ServerLevel l) {
		return EnergyDomes.all(l).getFirst();
	}

	private boolean isOut(ServerLevel l, Entity one) {
		return dome(l).sphere().beyond(one.position()) > 0;
	}

	/** What the dome has left, from 0 to 1: with no assault, everything that strikes it is counted. */
	private float left() {
		return level(l -> dome(l).reserve().left(dome(l).rules(), l.getGameTime()));
	}

	/** Somebody to fight, who stays there and does not die of it. */
	private void husk(double x, double z) {
		command("summon minecraft:husk " + x + " " + high + " " + z + " {NoAI:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:1000d}],Health:1000f}");
	}

	private boolean isHurt() {
		return level(l -> l.getEntities(EntityTypes.HUSK, e -> e.getHealth() < e.getMaxHealth()).size() > 0);
	}

	private void noHusk() {
		act(l -> l.getEntities(EntityTypes.HUSK, e -> true).forEach(Entity::discard));
	}

	private boolean isAtPost(ServerLevel l, Wakandan one) {
		return one.position().distanceTo(Vec3.atBottomCenterOf(one.getHomePosition())) < one.getHomeRadius() + 1.5;
	}

	/** Those of them who are not at their post get there on foot: whoever is lost is brought there, which is another matter. */
	private boolean walkHome(Predicate<Wakandan> who) {
		java.util.Map<Integer, Vec3> last = new java.util.HashMap<>();
		boolean[] leapt = new boolean[1];
		return until(580, () -> level(l -> {
			boolean all = true;
			for (Wakandan one : people(l)) if (one.isGuard() && who.test(one)) {
				Vec3 was = last.put(one.getId(), one.position());
				if (was != null && was.distanceTo(one.position()) > 5) {
					McuMod.LOGGER.info("[check] note: {} is brought from {} to {}", one.post(), was, one.position());
					leapt[0] = true;
				}
				all &= isAtPost(l, one);
			}
			return all;
		})) && !leapt[0];
	}

	private String where() {
		return level(l -> guard(l).position() + " after " + guard(l).getTarget());
	}

	/** Somebody shoots at the dome from outside. @return whether that came in */
	private boolean shoots(Function<ServerLevel, net.minecraft.world.entity.LivingEntity> who) {
		int shot = level(l -> EnergyShot.fire(l, who.apply(l), new Vec3(-14.5, high + 4, 92.5), new Vec3(-14.5, high + 4, 40.5), new EnergyShot.Charge(1.7, 5, 0, EnergyDome.BLUE_VIOLET)).getId());
		return soon(40, () -> level(l -> l.getEntity(shot) != null && dome(l).sphere().beyond(l.getEntity(shot).position()) < -1));
	}

	/** The guards go out to fight through their own dome, for nothing, and come home; nobody leads them far. */
	private void guards() {
		found();
		act(l -> EnergyDomes.refill(l, dome(l).source(), new EnergyReserve(dome(l).rules().capacity(), l.getGameTime(), false)));
		check("everybody is at the gate, and the dome is whole", until(200, () -> level(l -> isAtPost(l, guard(l)))) && left() == 1);
		husk(3.5, 79.5);
		check("a guard goes out to whoever comes near, and fights", until(400, () -> isHurt() && level(l -> isOut(l, guard(l)))));
		hud(false);
		fly(14, 3, 86, 3, 1, 76);
		shot("a0_out");
		check("which costs the dome nothing (" + left() + ")", left() == 1);
		check("what they shoot comes in through it", shoots(l -> people(l).stream().filter(w -> w.getType() == WakandaEntities.SPEAR_GUARD && w.post() >= 0).findFirst().orElseThrow()));
		check("and costs it nothing (" + left() + ")", left() == 1);
		check("what the others shoot does not", !shoots(l -> l.getEntities(EntityTypes.HUSK, e -> true).getFirst()));
		check("and is counted (" + left() + ")", left() < 1);
		// It falls, and closes again while the guard is still outside.
		act(l -> EnergyDomes.strike(l, dome(l), dome(l).sphere().surface(new Vec3(0, high, 80), 0), 100000));
		check("the dome is down", level(l -> !dome(l).up(l.getGameTime())));
		check("and closes again behind the guard", until(900, () -> level(l -> dome(l).up(l.getGameTime()))) && level(l -> isOut(l, guard(l))));
		float had = left();
		noHusk();
		check("who walks back in, to the same post", walkHome(w -> w.post() == GATE));
		McuMod.LOGGER.info("[check] {}", where());
		check("and the dome lost nothing by it (" + had + ", " + left() + ")", left() >= had);
		shot("a1_back");
		// Led on from one to the next, there would be no end to it.
		act(l -> guard(l).teleportTo(3.5, high, 97.5));
		husk(3.5, 118.5);
		check("nobody leads a guard far from the city", walkHome(w -> w.post() == GATE));
		McuMod.LOGGER.info("[check] {}", where());
		noHusk();
		// The same while the city is attacked: then it is behind the gate that they come back to.
		command("mcu outriders start");
		check("the assault begins", stage(500, Stage.WAVES));
		check("they go out after the Outriders", until(1200, () -> {
			steel(WakandaEntities.SHIELD_GUARD);
			steel(WakandaEntities.SPEAR_GUARD);
			return level(l -> people(l).stream().anyMatch(w -> w.isGuard() && isOut(l, w) && w.getTarget() instanceof Outrider));
		}));
		shot("b0_out");
		check("and come back behind the gate when nobody is left there", until(900, () -> {
			slay(40);
			return level(l -> people(l).stream().filter(w -> Assaults.rally(l, w.base(), w.post()) != null && w.isGuard()).allMatch(w -> w.position().distanceTo(Assaults.rally(l, w.base(), w.post())) < 5));
		}));
		shot("b1_back");
		McuMod.LOGGER.info("[check] behind the gate: {}", (String) level(l -> people(l).stream().filter(Wakandan::isGuard).map(w -> w.post() + " at " + w.position()).toList().toString()));
		command("mcu outriders stop");
		check("it is over", until(400, () -> state() == null));
		check("everybody is at a post again", walkHome(w -> true));
		McuMod.LOGGER.info("[check] not at theirs: {}", (String) level(l -> people(l).stream().filter(w -> w.isGuard() && !isAtPost(l, w)).map(w -> w.post() + " at " + w.position()).toList().toString()));
	}

	/** A guard goes out through the dome, fights, and comes back in: for a GIF. */
	private void films() {
		found();
		hud(false);
		fly(17, 5, 66, 3, 1, 72);
		husk(3.5, 80.5);
		Film film = Film.start(ctx, "garde").until(200, () -> level(l -> isOut(l, guard(l)))).until(120, () -> level(l -> l.getEntities(EntityTypes.HUSK, e -> e.getHealth() < 990).size() > 0)).roll(20);
		noHusk();
		film.until(300, () -> level(l -> isAtPost(l, guard(l)))).roll(10).stop();
	}

	/** Forty of them at once, more than any player alone would see. */
	private void crowd() {
		found();
		fly(22, 10, 100, 0, 6, 70);
		ctx.waitTicks(60);
		McuMod.LOGGER.info("[check] the city alone: {}", cost());
		command("mcu outriders start");
		stage(400, Stage.WAVES);
		until(700, () -> state().toCome() == 0);
		McuMod.LOGGER.info("[check] with {} of them: {}", count(OutriderEntities.OUTRIDER), cost());
		// Others that belong to nothing would not stay: these are written down with the rest.
		act(l -> {
			AssaultState was = l.getAttached(OutriderModule.ASSAULT);
			for (int i = 0; i < 40; i++) {
				Outrider one = OutriderEntities.OUTRIDER.create(l, EntitySpawnReason.COMMAND);
				one.snapTo(i % 10 * 3 - 14, high, 88 + i / 10 * 3, 180, 0);
				one.enlist(false);
				Assaults.now(l).join(one);
				l.addFreshEntity(one);
			}
		});
		check("forty and more", until(60, () -> count(OutriderEntities.OUTRIDER) >= 40));
		ctx.waitTicks(200);
		String cost = cost();
		McuMod.LOGGER.info("[check] with {} of them, {} at the dome: {}", count(OutriderEntities.OUTRIDER), clinging(), cost);
		shot("a0_forty");
		fly(18, 4, 92, -6, 6, 74);
		McuMod.LOGGER.info("[check] seen from near by: {}", cost());
		shot("a1_forty_near");
		// Nobody kills them, nobody comes: none of it may last for ever.
		check("they open the dome by themselves", until(4000, () -> state() == null || state().open()));
		shot("a2_open");
	}

	// ------------------------------------------------------------------------------------------------ the two who lead them

	private <T extends Lieutenant> T chief(ServerLevel l, EntityType<T> type) {
		return l.getEntities(type, Entity::isAlive).stream().findFirst().orElse(null);
	}

	private int action(EntityType<? extends Lieutenant> type) {
		return level(l -> chief(l, type) == null ? -1 : chief(l, type).action());
	}

	/** Every attack of that one, each from as far as it is made from. */
	private void attacks(EntityType<? extends Lieutenant> type, String who, int[] actions, String[] names, int[] after, double[] from) {
		boolean[] seen = new boolean[actions.length];
		int left = actions.length;
		String gone = "";
		for (int i = 0; i < 2400 && left > 0; i++) {
			if (i % 10 == 0) steel(type);
			int now = action(type);
			if (now < 0) {
				gone = ", gone after " + i;
				break;
			}
			for (int k = 0; k < actions.length; k++) if (now == actions[k] && !seen[k]) {
				seen[k] = true;
				left--;
				toward(e -> e.getType() == type);
				ctx.waitTicks(after[k]);
				shot(who + "_" + names[k] + "_0");
				ctx.waitTicks(8);
				shot(who + "_" + names[k] + "_1");
			}
			if (i % 25 == 0 && left > 0) {
				int wanted = 0;
				while (seen[wanted]) wanted++;
				double far = from[wanted];
				act(l -> {
					Lieutenant one = chief(l, type);
					if (one == null) return;
					// Towards the open land in front of the gate: led out of their grounds step by step, they lose sight of everybody and go.
					Vec3 way = new Vec3(0.5 - one.getX(), 0, 100 - one.getZ());
					Vec3 at = one.position().add((way.length() < 1 ? new Vec3(0.6, 0, 0.8) : way.normalize()).scale(far));
					l.players().getFirst().teleportTo(at.x, high, at.z);
				});
			}
			ctx.waitTick();
		}
		check(who + " does all of it: " + String.join(", ", names) + " " + java.util.Arrays.toString(seen) + gone, left == 0);
		act(l -> l.getEntities(type, Entity::isAlive).forEach(e -> e.removeAllEffects()));
	}

	private void wound(EntityType<? extends Lieutenant> type, float amount) {
		act(l -> {
			Lieutenant one = chief(l, type);
			ServerPlayer p = l.players().getFirst();
			if (one == null) return;
			if (one.distanceTo(p) > 20) p.teleportTo(one.getX() + 3, high, one.getZ() + 3);
			one.damageCooldownTime = 0;
			one.hurtServer(l, p.damageSources().playerAttack(p), amount);
		});
	}

	private void fell(EntityType<? extends Lieutenant> type, String who) {
		for (int i = 0; i < 160 && action(type) >= 0; i++) {
			wound(type, 40);
			ctx.waitTicks(5);
			if (i == 12) {
				toward(e -> e.getType() == type);
				shot(who + "_furious");
			}
		}
		ctx.waitTicks(10);
		check(who + " falls", soon(100, () -> action(type) < 0));
	}

	private static boolean writing;

	/** Written down for whoever reads why one of the city is hurt, or where a lieutenant went. */
	private static void diary() {
		if (writing) return;
		writing = true;
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((who, source, before, taken, blocked) -> {
			if (!(who instanceof Wakandan) || !(who.level() instanceof ServerLevel l)) return;
			AssaultState now = l.getAttached(OutriderModule.ASSAULT);
			if (now == null || now.stage() == Stage.SETTLING) McuMod.LOGGER.info("Hurt after the battle: {} at {} by {}, {} from {}", who, who.position(), source, taken, source.getEntity());
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((who, l) -> {
			if (who instanceof Lieutenant one) McuMod.LOGGER.info("Gone: {} at {}, {}, {} left, last hurt by {}", one, one.position(), one.getRemovalReason(), one.getHealth(), one.getLastDamageSource());
			if (who instanceof Wakandan one && one.getRemovalReason() != null) McuMod.LOGGER.info("Gone: {} of post {} at {}, {}, {} left, last hurt by {}", one, one.post(), one.position(), one.getRemovalReason(), one.getHealth(), one.getLastDamageSource());
		});
	}

	private void lieutenants() {
		diary();
		found();
		hud(true);
		command("gamemode survival @a");
		server(this::reset);
		command("effect give @a minecraft:resistance infinite 4 true");
		command("effect give @a minecraft:saturation infinite 1 true");
		server(p -> p.setAttached(McuAttachments.STORY, Stories.progress(p).finish("mcu:darkness/dormammu").finish("test:siege/wakanda")));
		put(0.5, high, 86.5);
		City before = city();
		command("mcu outriders last");
		check("the section is open at once", state() != null && state().open() && state().stage() == Stage.LAST);
		check("both come, one beside the other", until(500, () -> action(OutriderEntities.CULL_OBSIDIAN) >= 0 && action(OutriderEntities.PROXIMA) >= 0));
		put(0.5, high + 0.5, 95.5);
		face(new Vec3(0.5, high + 1.5, 85));
		for (int i = 0; i < 4; i++) {
			shot("a" + i + "_they_come");
			ctx.waitTicks(14);
		}
		slay(100);
		attacks(OutriderEntities.CULL_OBSIDIAN, "cull", new int[]{CullObsidian.SLAM, CullObsidian.SWEEP, CullObsidian.HURL}, new String[]{"slam", "sweep", "hurl"}, new int[]{24, 12, 26}, new double[]{6, 3, 12});
		attacks(OutriderEntities.PROXIMA, "proxima", new int[]{Proxima.BOLTS, Proxima.THRUST, Proxima.DIVE}, new String[]{"bolts", "thrust", "dive"}, new int[]{17, 12, 16}, new double[]{16, 4, 10});
		fell(OutriderEntities.CULL_OBSIDIAN, "cull");
		shot("p0_one_left");
		check("one alone does not end it", state() != null && state().stage() == Stage.LAST && test(p -> p.getInventory().countItem(OutriderItems.SPEAR) == 0));
		check("he does not come back", !until(200, () -> action(OutriderEntities.CULL_OBSIDIAN) >= 0));
		fell(OutriderEntities.PROXIMA, "proxima");
		shot("p1_won");
		check("then it is won", state() != null && state().stage() == Stage.SETTLING);
		check("the spear and the amplifier are theirs", within(60, p -> p.getInventory().countItem(OutriderItems.SPEAR) == 1 && p.getInventory().countItem(OutriderItems.AMPLIFIER) == 1));
		check("the story knows", within(40, p -> told("dome")));
		check("the others have fallen too", count(OutriderEntities.OUTRIDER) == 0);
		ctx.waitTicks(60);
		shot("p2_the_dome_closes");
		check("it is over", until(300, () -> state() == null));
		put(0.5, high, 86.5); // nobody takes a post that is too far from everybody for its land to live
		ctx.waitTicks(300);
		same("won", before);
		// Won twice: nothing more.
		put(0.5, high, 86.5);
		command("mcu outriders last");
		check("it can be done again", until(500, () -> action(OutriderEntities.CULL_OBSIDIAN) >= 0 && action(OutriderEntities.PROXIMA) >= 0));
		fell(OutriderEntities.PROXIMA, "again_proxima");
		fell(OutriderEntities.CULL_OBSIDIAN, "again_cull");
		ctx.waitTicks(60); // on purpose: what is given comes at the next tick, and one more must not
		check("one spear is enough", test(p -> p.getInventory().countItem(OutriderItems.SPEAR) == 1 && p.getInventory().countItem(OutriderItems.AMPLIFIER) == 1));
	}

	/** Those two and the wolf of Hela, against somebody who flies. */
	private void above() {
		ground(0, 0, 40);
		arm();
		for (double height : new double[]{10, 20, 30}) {
			hovers(OutriderEntities.PROXIMA, "Proxima", height, true);
			hovers(OutriderEntities.CULL_OBSIDIAN, "Cull Obsidian", height, true);
			hovers(com.mcumod.phases.hela.entity.HelaEntities.FENRIS, "Fenris", height, true);
		}
	}

	// ------------------------------------------------------------------------------------------------ what they leave, and what comes afterwards

	private void rewards() {
		ground(0, 0, 60);
		put(0.5, high, 0.5);
		// Without a free place, it waits.
		server(this::reset);
		server(p -> {
			for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
			com.mcumod.phases.outriders.OutriderRewards.give(p);
			com.mcumod.phases.outriders.OutriderRewards.give(p);
		});
		ctx.waitTicks(80); // on purpose: what is kept looks for a place at every tick
		check("a full bag loses nothing", test(p -> KeptWeapons.of(p).size() == 2 && p.getInventory().countItem(OutriderItems.SPEAR) == 0) && count(EntityTypes.ITEM) == 0);
		shot("a0_no_room");
		command("clear @a minecraft:cobblestone 64");
		check("one place, one of them", within(40, p -> p.getInventory().countItem(OutriderItems.SPEAR) == 1 && KeptWeapons.of(p).size() == 1));
		command("clear @a minecraft:cobblestone");
		check("then the other", within(40, p -> p.getInventory().countItem(OutriderItems.AMPLIFIER) == 1 && KeptWeapons.of(p).isEmpty()));
		server(com.mcumod.phases.outriders.OutriderRewards::give);
		ctx.waitTicks(30); // on purpose: what is given comes at the next tick, and one more must not
		check("once", test(p -> p.getInventory().countItem(OutriderItems.SPEAR) == 1 && p.getInventory().countItem(OutriderItems.AMPLIFIER) == 1));
		// Through all who stand in line, and back.
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			p.getInventory().setSelectedSlot(0);
			p.getInventory().setItem(0, new ItemStack(OutriderItems.SPEAR));
		});
		command("effect give @a minecraft:resistance infinite 4 true");
		for (int i = 0; i < 3; i++) command("summon minecraft:iron_golem 0.5 " + high + " " + (7 + i * 4) + " {NoAI:1b,Tags:[\"line\"]}");
		put(0.5, high, 0.5);
		face(new Vec3(0.5, high + 1.5, 8));
		ctx.waitTicks(5);
		use();
		shot("b0_thrown");
		check("the hand is empty", test(p -> p.getMainHandItem().isEmpty()));
		check("all three are struck", until(40, () -> level(l -> l.getEntities(EntityTypes.IRON_GOLEM, g -> g.getHealth() < g.getMaxHealth()).size()) == 3));
		check("and it comes back", within(80, p -> p.getMainHandItem().is(OutriderItems.SPEAR)));
		ctx.waitTicks(30);
		command("kill @e[type=minecraft:iron_golem]");
		// One that nobody asked for.
		ctx.waitTicks(30); // on purpose: what was struck is gone by then, and what is asked is answered at once
		check("never where the world begins", !test(p -> Assaults.unbidden(p.level(), p)));
		command("forceload add 480 -32 560 32");
		command("spawnpoint @a 0 " + high + " 0");
		put(520.5, high, 0.5);
		settle();
		int top = level(l -> l.getHeight(Heightmap.Types.MOTION_BLOCKING, 520, 0));
		put(520.5, top, 0.5);
		ctx.waitTicks(40);
		check("far from everything, a ship falls", soon(100, () -> test(p -> Assaults.unbidden(p.level(), p)) && count(OutriderEntities.SHIP) == 1));
		check("one at a time", !test(p -> Assaults.unbidden(p.level(), p)));
		ctx.waitTicks(20);
		toward(e -> e instanceof NeedleShip);
		view20(-18);
		shot("c0_a_ship");
		check("some of them come out", until(500, () -> count(OutriderEntities.OUTRIDER) >= 2));
		ctx.waitTicks(60);
		toward(e -> e instanceof Outrider);
		shot("c1_after_you");
		check("no more than planned", until(400, () -> level(l -> l.getAttached(OutriderModule.RAID).toCome()) == 0) && count(OutriderEntities.OUTRIDER) <= OutriderRules.raid(1));
		check("no city has to hold for it", state() == null);
		check("once they are dead, it leaves", until(600, () -> {
			slay(9);
			return !level(l -> l.hasAttached(OutriderModule.RAID));
		}));
		ctx.waitTicks(200);
		check("altogether", soon(200, () -> count(OutriderEntities.SHIP) == 0 && level(l -> !Assaults.isActive(l))));
	}

	private void view20(float pitch) {
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), pitch));
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------------------------------------ the amplifier

	private BlockPos generator() {
		return new BlockPos(0, high, 0);
	}

	private void hold(Item item) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
		ctx.waitTicks(3);
	}

	private void press(String text, int which) {
		double[] spot = ctx.computeOnClient(mc -> {
			if (!(mc.gui.screen() instanceof BaseDomeScreen screen)) return null;
			int seen = 0;
			for (var child : screen.children()) if (child instanceof Sheet.Press button && button.getMessage().getString().equals(text) && seen++ == which) {
				double scale = mc.getWindow().getGuiScale();
				return new double[]{(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + button.getHeight() / 2.0) * scale};
			}
			return null;
		});
		check("there is a button \"" + text + "\" " + (which + 1), spot != null);
		if (spot == null) return;
		ctx.getInput().setCursorPos(spot[0], spot[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(6);
	}

	private void close() {
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() != null) mc.gui.screen().onClose();
		});
		ctx.waitTicks(4);
	}

	private void atGenerator() {
		put(2.5, high, 0.5);
		face(Vec3.atCenterOf(generator()));
	}

	private float capacity() {
		return level(l -> EnergyDomes.of(l, generator()) == null ? 0 : EnergyDomes.of(l, generator()).rules().capacity());
	}

	private float charge() {
		return level(l -> EnergyDomes.of(l, generator()).reserve().chargeAt(EnergyDomes.of(l, generator()).rules(), l.getGameTime()));
	}

	private int around(Item item) {
		return level(l -> l.players().stream().mapToInt(p -> p.getInventory().countItem(item)).sum()
				+ l.getEntitiesOfClass(ItemEntity.class, new AABB(generator()).inflate(20), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum());
	}

	private void amplifier() {
		ground(0, 0, 40);
		server(this::reset);
		hold(BaseDomes.ITEM);
		put(2.5, high, 0.5);
		face(Vec3.atBottomCenterOf(generator()));
		use();
		atGenerator();
		hold(OutriderItems.AMPLIFIER);
		use();
		check("it goes in without a reactor", around(OutriderItems.AMPLIFIER) == 0 && test(p -> p.level().getBlockEntity(generator()) instanceof BaseDomeBlockEntity));
		server(p -> p.getInventory().clearContent());
		use();
		ctx.waitTicks(4);
		shot("a0_screen_without_reactor");
		close();
		hold(Phase1Items.ARC_REACTOR_NEW_ELEMENT);
		use();
		check("there is a dome", until(40, () -> capacity() > 0));
		float amplified = capacity();
		use();
		ctx.waitTicks(4);
		shot("a1_screen_with_both");
		press("Take out", 1);
		check("taken out, there is one of it", around(OutriderItems.AMPLIFIER) == 1);
		float plain = capacity(), had = charge();
		check("it was half as much again (" + plain + ", " + amplified + ")", Math.abs(amplified - plain * 1.5f) < 0.01f);
		shot("a2_screen_reactor_only");
		close();
		server(p -> p.getInventory().clearContent());
		hold(OutriderItems.AMPLIFIER);
		use();
		check("put back, it wins nothing at once (" + had + ", " + charge() + ")", charge() - had < 12 && Math.abs(capacity() - amplified) < 0.01f);
		// Another one is of no use: it stays in the hand.
		hold(OutriderItems.AMPLIFIER);
		use();
		close();
		check("only one goes in", test(p -> p.getInventory().countItem(OutriderItems.AMPLIFIER) == 1));
		server(p -> p.getInventory().clearContent());
		// The reactor alone, then both once broken.
		use();
		press("Take out", 0);
		close();
		check("the reactor comes out, the amplifier stays", around(Phase1Items.ARC_REACTOR_NEW_ELEMENT) == 1 && around(OutriderItems.AMPLIFIER) == 0 && level(l -> !EnergyDomes.of(l, generator()).powered()));
		server(p -> p.getInventory().clearContent());
		hold(Phase1Items.ARC_REACTOR_NEW_ELEMENT);
		use();
		check("both again", until(40, () -> capacity() > plain));
		// In a small window all of it is still there.
		ctx.getInput().resizeWindow(854, 480);
		use();
		ctx.waitTicks(4);
		shot("a3_small_window");
		close();
	}

	private void amplifierAgain() {
		ctx.waitTicks(20);
		float capacity = capacity();
		atGenerator();
		use();
		ctx.waitTicks(4);
		shot("b0_after_reload");
		press("Take out", 1);
		check("still in it after a reload (" + capacity + ")", around(OutriderItems.AMPLIFIER) == 1 && capacity() < capacity);
		// Asked again by a message that no screen would send.
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new BaseDomePayloads.Wish(generator(), BaseDomePayloads.Act.EJECT, 1, "")));
		ctx.waitTicks(10); // on purpose: what is taken out comes at the next tick
		check("never twice", around(OutriderItems.AMPLIFIER) == 1);
		close();
		server(p -> p.getInventory().clearContent());
		hold(OutriderItems.AMPLIFIER);
		use();
		server(p -> p.getInventory().clearContent());
		command("setblock 0 " + high + " 0 minecraft:air destroy");
		ctx.waitTicks(10);
		soon(40, () -> around(OutriderItems.AMPLIFIER) == 1 && around(Phase1Items.ARC_REACTOR_NEW_ELEMENT) == 1 && around(BaseDomes.ITEM) == 1);
		check("broken, it leaves both", around(OutriderItems.AMPLIFIER) == 1 && around(Phase1Items.ARC_REACTOR_NEW_ELEMENT) == 1 && around(BaseDomes.ITEM) == 1);
	}

	// ------------------------------------------------------------------------------------------------ closed in the middle of it

	private static City kept;
	private static AssaultState left;

	private void keep() {
		found();
		kept = city();
		hud(true);
		command("mcu outriders start 2");
		stage(400, Stage.WAVES);
		fly(20, 7, 100, 0, 5, 74);
		check("in the middle of the second wave", until(900, () -> clinging() >= 3) && state().wave() == 2);
		shot("a0_before");
		ctx.waitTicks(100);
		quiet("while they are at it");
		// As far as the tests see by default: a world that is opened again waits for all of it.
		ctx.runOnClient(mc -> mc.options.renderDistance().set(5));
		ctx.waitTicks(21);
		left = state();
	}

	/** The land is not drawn again and again because of what goes on. */
	private void quiet(String when) {
		int busy = 0;
		for (int i = 0; i < 100; i++) {
			ctx.waitTick();
			if (!ctx.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections())) busy++;
		}
		check("the land stays as it is drawn " + when + " (" + busy + " ticks out of 100)", busy < 30);
	}

	private void keepAgain() {
		ctx.runOnClient(mc -> mc.options.renderDistance().set(12));
		int drawn = 0;
		for (int same = 0; same < 20 && drawn < 1200; drawn++) {
			ctx.waitTick();
			same = ctx.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections()) ? same + 1 : 0;
		}
		check("all of the land is drawn again, far as well (" + drawn + " ticks)", drawn < 1200);
		AssaultState now = state();
		check("it goes on where it was (" + left.wave() + ", " + left.shield() + " / " + (now == null ? "nothing" : now.wave() + ", " + now.shield()) + ")", now != null && now.stage() == Stage.WAVES && now.wave() == 2 && now.shield() <= left.shield() && now.shield() > left.shield() - 60);
		check("dark again, with its ships", level(l -> l.hasAttached(OutriderModule.DUSK)) && until(100, () -> count(OutriderEntities.SHIP) == 3));
		int them = count(OutriderEntities.OUTRIDER);
		check("with those who were there (" + left.alive().size() + ", " + them + ")", them > 0 && them <= left.size());
		fly(20, 7, 100, 0, 5, 74);
		// Whoever is busy with a guard is not at the dome: how the fight goes is not what is asked here.
		for (String guard : new String[]{"spear", "shield"}) command("kill @e[type=mcu:wakandan_" + guard + "_guard]");
		check("they go back to the dome", until(700, () -> clinging() >= 2));
		shot("b0_after");
		command("mcu outriders stop");
		check("over", until(400, () -> state() == null));
		ctx.waitTicks(300);
		same("closed in the middle", kept);
		// With its section open, and the generator cut by somebody.
		command("mcu outriders last");
		ctx.waitTicks(60);
		check("open", soon(100, () -> level(l -> l.hasAttached(DomeGaps.GAP))));
		act(l -> DomeGeneratorBlock.turn(l, WakandaCities.all(l).getFirst().generator(), false));
		check("without its generator the city is lost", stage(60, Stage.SETTLING));
		act(l -> DomeGeneratorBlock.turn(l, WakandaCities.all(l).getFirst().generator(), true));
		check("over again", until(400, () -> state() == null));
		ctx.waitTicks(320);
		same("cut off", kept);
		// The world becomes peaceful in the middle of it.
		command("mcu outriders start 1");
		stage(400, Stage.WAVES);
		check("some are there", until(300, () -> count(OutriderEntities.OUTRIDER) > 3));
		command("difficulty peaceful");
		check("a peaceful world ends it", stage(60, Stage.SETTLING));
		check("over once more", until(400, () -> state() == null));
		ctx.waitTicks(320);
		same("become peaceful", kept);
		command("difficulty normal");
		// Nobody there: it ends by itself, and no Outrider waits for anybody.
		command("mcu outriders start 1");
		stage(400, Stage.WAVES);
		until(300, () -> count(OutriderEntities.OUTRIDER) > 3);
		put(3000, high + 40, 0);
		AssaultState before = state();
		ctx.waitTicks(200); // on purpose: how far its clock goes in two hundred ticks
		check("with nobody near, it waits (" + before.clock() + ", " + state().clock() + ")", state() != null && state().clock() - before.clock() < 25);
		check("then ends by itself", until(OutriderRules.DESERTED + 200, () -> state() == null || state().stage() == Stage.SETTLING));
		check("altogether", until(300, () -> state() == null));
		put(0, high + 30, 60);
		ctx.waitTicks(400);
		same("left alone", kept);
	}
}
