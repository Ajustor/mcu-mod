package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.energy.DomeGrounds;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyFade;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.EnergyShield;
import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.energy.GroundSurvey;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.wakanda.Grudges;
import com.mcumod.phases.wakanda.Ritual;
import com.mcumod.phases.wakanda.WakandaCities;
import com.mcumod.phases.wakanda.WakandaPlan;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The dome of energy, the hidden city and those who live there. */
final class WakandaScenes extends HeroScenes {

	private static final EnergyReserve.Rules DOME = new EnergyReserve.Rules(400, 1, 100, 0.5f);

	/** A flat world is not deep enough for the mine: the city is built on a hill. */
	private static final int LIFT = 30;

	private WakandaScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "veil" -> twice(ctx, 0, WakandaScenes::veil, null);
			case "city" -> twice(ctx, LIFT, WakandaScenes::city, null);
			case "threats" -> twice(ctx, 0, WakandaScenes::threats, null);
			case "people" -> twice(ctx, LIFT, WakandaScenes::people, WakandaScenes::again);
			case "patience" -> twice(ctx, LIFT, WakandaScenes::patience, null);
			case "ritual" -> twice(ctx, LIFT, WakandaScenes::ritual, null);
			case "world" -> world(ctx);
			case "far" -> far(ctx);
			default -> twice(ctx, 0, WakandaScenes::veil, null);
		}
	}

	/** Plays one part, saves, and looks at the world again after opening it. */
	private static void twice(ClientGameTestContext ctx, int lift, Consumer<WakandaScenes> first, Consumer<WakandaScenes> again) {
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)) + lift;
			WakandaScenes scenes = new WakandaScenes(ctx, sp, ground);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule fall_damage false", "difficulty normal", "gamemode creative @a"}) scenes.command(command);
			first.accept(scenes);
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		if (again != null) try (TestSingleplayerContext sp = save.open()) {
			WakandaScenes scenes = new WakandaScenes(ctx, sp, ground);
			scenes.failures = failures;
			again.accept(scenes);
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ tools

	/** In the air, looking at that point. */
	private void fly(double x, double y, double z, Vec3 at) {
		send(x, y, z, at);
		ctx.waitTicks(20);
	}

	private void send(double x, double y, double z, Vec3 at) {
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			Vec3 to = at.subtract(x, y + 1.62, z);
			float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
			p.connection.teleport(x, y, z, yaw, pitch);
		});
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void act(Consumer<ServerLevel> what) {
		sp.getServer().runOnServer(s -> what.accept(s.overworld()));
	}

	private void film() {
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> mc.options.renderDistance().set(12));
		ctx.waitTicks(100);
	}

	/** With a wide view the game never says that all is drawn. */
	@Override
	void settle() {
		ctx.waitTicks(50);
	}

	private long frame() {
		long total = 0;
		for (int i = 0; i < 40; i++) {
			ctx.waitTick();
			total += ctx.computeOnClient(mc -> mc.getFrameTimeNs());
		}
		return total / 40 / 1000;
	}

	// ------------------------------------------------------------------------------------------------ the dome

	/** A few blocks for a city: what matters is whether one sees them. */
	private void veil() {
		film();
		command("gamemode spectator @a");
		command("tp @a 0 " + (y + 40) + " 0");
		settle();
		int[][] towers = {{0, 0, 6, 45}, {26, 14, 5, 28}, {-24, 20, 6, 32}, {-30, -16, 5, 18}, {20, -28, 6, 36}, {-6, 44, 4, 16}, {46, -4, 4, 14}};
		String[] walls = {"polished_blackstone", "smooth_sandstone", "gray_concrete", "black_concrete", "terracotta"};
		for (int i = 0; i < towers.length; i++) {
			int[] t = towers[i];
			command("fill " + (t[0] - t[2]) + " " + y + " " + (t[1] - t[2]) + " " + (t[0] + t[2]) + " " + (y + t[3]) + " " + (t[1] + t[2]) + " minecraft:" + walls[i % walls.length]);
			for (int up = 3; up < t[3]; up += 5) command("fill " + (t[0] - t[2]) + " " + (y + up) + " " + (t[1] - t[2]) + " " + (t[0] + t[2]) + " " + (y + up) + " " + (t[1] + t[2]) + " minecraft:sea_lantern");
		}
		settle();
		BlockPos source = new BlockPos(0, y + 46, 0);
		fly(120, y + 6, 60, new Vec3(0, y + 14, 0));
		settle();
		long without = frame();
		shot("a0_no_dome");
		act(l -> EnergyDomes.raise(l, EnergyDome.over(source, new Vec3(0.5, 0, 0.5), y - 1, 16, 76, 56, EnergyDome.BLUE_VIOLET, DOME)));
		ctx.waitTicks(60);
		McuMod.LOGGER.info("[check] a frame takes {} us without the dome, {} with it", without, frame());
		for (String time : new String[]{"noon", "midnight"}) {
			command("time set " + time);
			fly(120, y + 6, 60, new Vec3(0, y + 14, 0));
			shot("a1_" + time + "_far");
			fly(76, y, 24, new Vec3(0, y + 14, 0));
			shot("a2_" + time + "_near");
			fly(64, y, 20, new Vec3(0, y + 14, 0));
			shot("a3_" + time + "_inside");
			fly(30, y, -6, new Vec3(90, y + 26, -10));
			shot("a4_" + time + "_looking_out");
			fly(90, y + 70, 70, new Vec3(0, y, 0));
			shot("a5_" + time + "_above");
		}
		command("time set noon");
		fly(84, y + 1, 14, new Vec3(60, y + 8, 8));
		act(l -> {
			EnergyDome dome = EnergyDomes.all(l).getFirst();
			EnergyDomes.strike(l, dome, dome.sphere().surface(new Vec3(70, y + 5, 10), 0), 6);
			EnergyDomes.strike(l, dome, dome.sphere().surface(new Vec3(70, y + 14, -4), 0), 30);
		});
		for (int i = 0; i < 4; i++) {
			ctx.waitTicks(4);
			shot("b1_struck_" + i);
		}
		fly(110, y + 10, 50, new Vec3(0, y + 20, 0));
		act(l -> EnergyDomes.power(l, source, false));
		for (int at : new int[]{6, 16, 32, 50, 70, EnergyFade.MELTS + 4}) {
			ctx.waitTicks(Math.max(1, at - (int) (long) level(l -> l.getGameTime() - EnergyDomes.of(l, source).since())));
			shot("c1_off_" + (100 + at));
		}
		act(l -> EnergyDomes.power(l, source, true));
		for (int at : new int[]{20, 45, 70, 92, 100, 112}) {
			ctx.waitTicks(Math.max(1, at - (int) (long) level(l -> l.getGameTime() - EnergyDomes.of(l, source).since())));
			shot("c2_on_" + (100 + at));
		}
		check("the dome stands again", level(l -> EnergyDomes.of(l, source).up(l.getGameTime())));
	}

	// ------------------------------------------------------------------------------------------------ the city

	private BlockPos middle() {
		return new BlockPos(0, y - 1, 0);
	}

	/** Builds it, and waits for everybody to be at their post. */
	private void found() {
		command("gamemode spectator @a");
		command("tp @a 0 " + (y + 2) + " 20");
		settle();
		long took = level(l -> {
			long before = System.nanoTime();
			WakandaCities.build(l, middle());
			return (System.nanoTime() - before) / 1000000;
		});
		McuMod.LOGGER.info("[check] the city was built in {} ms", took);
		ctx.waitTicks(120);
	}

	private List<Wakandan> inhabitants() {
		return level(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle()).inflate(100), Wakandan::isAlive));
	}

	/** From one place of the plan, looking at another. */
	private void look(String name, double x, double up, double z, double ax, double ay, double az) {
		fly(x + 0.5, y - 1 + up, z + 0.5, new Vec3(ax + 0.5, y - 1 + ay, az + 0.5));
		ctx.waitTicks(20);
		shot(name);
	}

	private void city() {
		film();
		command("gamemode spectator @a");
		found();
		int missing = WakandaPlan.POSTS.size() - inhabitants().size() - level(l -> l.getEntitiesOfClass(Villager.class, new AABB(middle()).inflate(100), v -> true).size());
		check("everybody is at their post, " + missing + " missing", missing == 0);
		for (String time : new String[]{"noon", "midnight"}) {
			command("time set " + time);
			String t = time.equals("noon") ? "d" : "n";
			look(t + "0_outside", 100, 8, 60, 0, 14, 0);
			look(t + "1_gate", 0, 3, 64, 0, 9, 40);
			look(t + "2_avenue", 1, 2, 44, 0, 10, 0);
			look(t + "3_plaza", 12, 4, 16, -2, 7, -10);
			look(t + "4_above", 48, 44, 48, 0, 4, 0);
			look(t + "5_palace", 0, 6, -12, 0, 12, -30);
			look(t + "6_throne", 0, 6, -30, 0, 8, -42);
			look(t + "7_market", 22, 3, 3, 36, 2, -4);
			look(t + "8_laboratory", -31, 2, 4, -40, 2, -1);
			look(t + "9_garden", -21, 6, -22, -34, 2, -30);
			look(t + "a_arena", 20, 4, -14, 36, 7, -32);
			look(t + "b_mine", -31, -14, 28, -42, -16, 25);
			look(t + "c_mine_door", 3, 3, 30, -12, 3, 26);
			look(t + "d_quarters", 10, 6, 46, 20, 3, 34);
			look(t + "e_west", -52, 14, -10, -20, 4, 4);
			look(t + "f_behind", 0, 30, -58, 0, 10, 0);
		}
	}

	// ------------------------------------------------------------------------------------------------ what the dome stops

	private double left() {
		return level(l -> {
			EnergyDome dome = EnergyDomes.all(l).getFirst();
			return (double) dome.reserve().left(dome.rules(), l.getGameTime());
		});
	}

	private void threats() {
		film();
		command("tp @a 0 " + (y + 2) + " 0");
		settle();
		BlockPos source = new BlockPos(0, y + 4, 0);
		act(l -> EnergyDomes.raise(l, EnergyDome.over(source, new Vec3(0.5, 0, 0.5), y - 1, 4, 24, 0, EnergyDome.BLUE_VIOLET, DOME)));
		fly(38, y + 5, 14, new Vec3(22, y + 3, 0));
		// Arrows, from outside then from inside.
		command("summon minecraft:arrow 34 " + (y + 3) + " 0 {Motion:[-2.0,0.1,0.0]}");
		ctx.waitTicks(4);
		shot("a1_arrow_outside");
		ctx.waitTicks(20);
		check("an arrow stays outside", level(l -> l.getEntitiesOfClass(AbstractArrow.class, new AABB(0, y, 0, 1, y + 1, 1).inflate(60), a -> true).stream().allMatch(a -> Math.hypot(a.getX(), a.getZ()) > 23)));
		check("the dome feels it", left() < 1);
		command("kill @e[type=arrow]");
		command("summon minecraft:arrow 10 " + (y + 3) + " 0 {Motion:[2.0,0.15,0.0]}");
		ctx.waitTicks(20);
		check("an arrow from inside goes out", level(l -> l.getEntitiesOfClass(AbstractArrow.class, new AABB(0, y, 0, 1, y + 1, 1).inflate(90), a -> true).stream().anyMatch(a -> a.getX() > 26)));
		// Creatures: a villager to want, a zombie that cannot have them.
		command("summon minecraft:villager 14 " + y + " 0 {NoAI:1b}");
		command("summon minecraft:zombie 34 " + y + " 0 {PersistenceRequired:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		ctx.waitTicks(60);
		shot("a2_zombie_kept_out");
		ctx.waitTicks(100);
		double zombie = level(l -> l.getEntitiesOfClass(Zombie.class, new AABB(0, y, 0, 1, y + 1, 1).inflate(60), z -> !(z instanceof ZombifiedPiglin)).stream().mapToDouble(z -> Math.hypot(z.getX() - 0.5, z.getZ() - 0.5)).findFirst().orElse(-1));
		check("a zombie comes up to it and no further (" + zombie + ")", zombie > 23 && zombie < 27);
		// Explosions.
		float before = level(l -> l.getEntitiesOfClass(Villager.class, new AABB(0, y, 0, 1, y + 1, 1).inflate(60), v -> true).getFirst().getHealth());
		command("setblock 21 " + y + " 6 minecraft:glass");
		act(l -> l.explode(null, 25.5, y + 1, 6, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT));
		ctx.waitTicks(3);
		shot("a3_blast");
		ctx.waitTicks(20);
		check("a blast stops at the dome", level(l -> l.getBlockState(new BlockPos(21, y, 6)).is(net.minecraft.world.level.block.Blocks.GLASS)));
		check("nobody inside is hurt", before == level(l -> l.getEntitiesOfClass(Villager.class, new AABB(0, y, 0, 1, y + 1, 1).inflate(60), v -> true).getFirst().getHealth()));
		// What the mod itself shoots: a bolt, and the ray of a suit.
		command("tp @a 34.5 " + y + " 0.5 90 0");
		ctx.waitTicks(10);
		server(p -> com.mcumod.phases.story.entity.EnergyBolt.fire(p.level(), p, p.getEyePosition(), new Vec3(14, y + 1, 0.5), 1.5, 6, 0, 0x57B8FF));
		ctx.waitTicks(30);
		check("a bolt of energy stays outside", before == level(l -> l.getEntitiesOfClass(Villager.class, new AABB(0, y, 0, 1, y + 1, 1).inflate(60), v -> true).getFirst().getHealth()));
		double ray = level(l -> com.mcumod.core.combat.Combat.lookEnd(l.players().getFirst(), 40).x);
		check("a ray ends on the dome (" + ray + ")", ray > 22 && ray < 26);
		// Whoever walks goes through.
		command("kill @e[type=zombie]");
		command("gamemode survival @a");
		command("tp @a 30 " + y + " -10 90 0"); // away from the crater
		ctx.waitTicks(10);
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(80);
		ctx.getInput().releaseKey(Keys.FORWARD);
		check("a player walks through", test(p -> Math.hypot(p.getX(), p.getZ()) < 21));
		// Emptied, it gives way and comes back.
		act(l -> EnergyDomes.strike(l, EnergyDomes.all(l).getFirst(), new Vec3(20, y + 8, 0), 5000));
		check("too much brings it down", !level(l -> EnergyDomes.all(l).getFirst().up(l.getGameTime())));
		check("and it comes back by itself", until(600, () -> level(l -> EnergyDomes.all(l).getFirst().up(l.getGameTime()))));
		shields();
	}

	/** Shields people carry, the bubble included: for the next suit. */
	private void shields() {
		command("time set midnight");
		command("tp @a 60.5 " + y + " 0.5 180 5");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(20);
		server(p -> EnergyShields.raise(p, EnergyShield.Kind.front(70, 1.1f, 0x66C8FF, new EnergyReserve.Rules(40, 0.4f, 60, 0.5f))));
		ctx.waitTicks(12);
		shot("b1_held_shield");
		float health = ownHealth();
		command("summon minecraft:arrow 60.5 " + (y + 1.3) + " -6 {Motion:[0.0,0.1,1.6]}");
		ctx.waitTicks(6);
		shot("b2_held_shield_struck");
		ctx.waitTicks(10);
		check("a held shield stops an arrow", ownHealth() == health && test(p -> EnergyShields.left(p) < 1));
		server(p -> EnergyShields.raise(p, EnergyShield.Kind.around(1.5f, EnergyDome.BLUE_VIOLET, new EnergyReserve.Rules(30, 0.4f, 60, 0.5f))));
		ctx.waitTicks(12);
		shot("b3_bubble");
		server(p -> p.hurtServer(p.level(), p.damageSources().mobAttack(new Zombie(net.minecraft.world.entity.EntityTypes.ZOMBIE, p.level())), 50));
		ctx.waitTicks(4);
		shot("b4_bubble_broken");
		check("the blow that empties it is stopped too", ownHealth() == health && test(p -> !EnergyShields.up(p)));
		server(EnergyShields::lower);
		// The spear in the hands of a player.
		command("item replace entity @a weapon.mainhand with mcu:wakandan_spear");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		command("tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(20);
		shot("c1_spear_third");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(10);
		golem(60.5, -8);
		ctx.waitTicks(10);
		float golem = health();
		ctx.getInput().pressKey(Keys.USE);
		ctx.waitTicks(3);
		shot("c2_spear_shot");
		ctx.waitTicks(15);
		check("a spear shoots (" + (golem - health()) + ")", health() < golem);
	}

	// ------------------------------------------------------------------------------------------------ people

	private Wakandan one(EntityType<?> type) {
		return level(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle()).inflate(100), w -> w.isAlive() && w.getType() == type).stream().findFirst().orElse(null));
	}

	private void place(double x, double up, double z, float yaw, float pitch) {
		server(p -> p.connection.teleport(x + 0.5, y - 1 + up, z + 0.5, yaw, pitch));
		ctx.waitTicks(15);
	}

	private void talk(Wakandan to) {
		server(p -> to.interact(p, InteractionHand.MAIN_HAND, to.position()));
	}

	private void people() {
		film();
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		found();
		command("gamemode survival @a");
		server(this::reset);
		// The king, on his throne.
		place(0, 6, -36, 180, 5);
		talk(one(WakandaEntities.TCHALLA));
		ctx.waitTicks(15);
		shot("a1_king");
		boolean asked = test(p -> Stories.of(p.registryAccess()).asksFor("use:mcu:tchalla"));
		check("the story knows they met the king (" + (asked ? "asked for" : "no mission asks for it") + ")", test(p -> Stories.progress(p).deed("use:mcu:tchalla") == (asked ? 1 : 0)));
		place(-37, 1, 2, 90, 5);
		talk(one(WakandaEntities.SHURI));
		ctx.waitTicks(10);
		shot("a2_shuri");
		// Those who stroll, seen from close by.
		for (var type : List.of(WakandaEntities.SPEAR_GUARD, WakandaEntities.SHIELD_GUARD, WakandaEntities.CITIZEN, WakandaEntities.MBAKU)) {
			Wakandan who = one(type);
			Vec3 front = level(l -> who.position().add(Vec3.directionFromRotation(0, who.yBodyRot).scale(2.6)));
			server(p -> p.connection.teleport(front.x, front.y, front.z, who.yBodyRot + 180, 8));
			ctx.waitTicks(6);
			talk(who);
			ctx.waitTicks(4);
			shot("a3_" + EntityType.getKey(type).getPath());
		}
		// The bench.
		server(p -> {
			HeroPowers.grantPath(p, "panther");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.piece(Phase3Suits.BLACK_PANTHER, SuitPiece.CHEST)));
			p.getInventory().setItem(9, new ItemStack(Phase1Items.VIBRANIUM_INGOT, 20));
		});
		place(-39, 1, 3, 90, 40);
		for (int i = 0; i < 4; i++) {
			server(p -> p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(middle().offset(-42, 1, 3)), Direction.EAST, middle().offset(-42, 1, 3), false)));
			ctx.waitTicks(3);
		}
		shot("b1_bench");
		check("the bench weaves three times, for twelve ingots", test(p -> VibraniumWeave.of(p.getMainHandItem()) == 3 && p.getInventory().countItem(Phase1Items.VIBRANIUM_INGOT) == 8));
		// The generator: cut off, the dome melts and the guards come.
		server(this::reset);
		check("nobody holds a grudge yet", test(p -> !Grudges.against(p)));
		BlockPos generator = middle().offset(-36, 2, 0);
		place(-33, 1, 0, 90, 0);
		shot("c1_generator");
		server(p -> {
			p.setShiftKeyDown(true);
			p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(generator), Direction.EAST, generator, false));
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(10);
		shot("c2_cut_off");
		check("the dome goes out", !level(l -> EnergyDomes.of(l, generator).powered()));
		check("the guards know", test(Grudges::against));
		talk(one(WakandaEntities.TCHALLA));
		command("effect give @a minecraft:resistance infinite 4 true");
		place(0, 1, 42, 0, 5);
		ctx.waitTicks(20);
		shot("c3_guards");
		check("guards come after them", level(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle()).inflate(100), w -> w.isGuard() && w.getTarget() instanceof Player).size()) > 0);
		for (int i = 0; i < 4; i++) {
			ctx.waitTicks(16);
			shot("c4_fight_" + i);
		}
		// Forgiven: they stop at once.
		server(Grudges::forgive);
		ctx.waitTicks(30);
		check("the grudge over, they stop", level(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle()).inflate(100), w -> w.getTarget() instanceof Player).isEmpty()));
		// One blow is enough, and it passes with time.
		act(l -> {
			ServerPlayer p = l.players().getFirst();
			l.getEntitiesOfClass(Wakandan.class, new AABB(middle()).inflate(100), Wakandan::isGuard).getFirst().hurtServer(l, l.damageSources().playerAttack(p), 1);
		});
		check("whoever strikes a guard is their enemy", test(Grudges::against));
		server(Grudges::forgive);
		// Theft, seen and unseen.
		BlockPos herb = middle().offset(-32, 2, -28), ore = level(l -> BlockPos.betweenClosedStream(middle().offset(-50, -18, 15), middle().offset(-30, -14, 37))
				.filter(pos -> l.getBlockState(pos).is(Phase1Blocks.VIBRANIUM_ORE)).map(BlockPos::immutable).findFirst().orElseThrow());
		act(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(herb).inflate(24), w -> !w.isNamed()).forEach(w -> w.teleportTo(0, y, 45)));
		place(-31, 1, -26, 135, 10);
		server(p -> p.gameMode.destroyBlock(herb));
		check("nobody saw the herb go", test(p -> !Grudges.against(p)));
		place(-34, -17, 22, 0, 10);
		act(l -> {
			Wakandan guard = l.getEntitiesOfClass(Wakandan.class, new AABB(middle().offset(-33, -17, 22)).inflate(16), Wakandan::isGuard).stream().findFirst().orElseThrow();
			guard.teleportTo(-34, y - 18, 25);
		});
		ctx.waitTicks(5);
		server(p -> p.gameMode.destroyBlock(ore));
		check("somebody saw the ore go", test(Grudges::against));
		// One who dies is replaced, later.
		server(Grudges::forgive);
		int before = inhabitants().size();
		act(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle()).inflate(100), Wakandan::isGuard).getFirst().kill(l));
		ctx.waitTicks(60);
		check("a guard is missed", inhabitants().size() == before - 1 && level(l -> WakandaCities.hasten(0)) == 1);
		act(l -> WakandaCities.hasten(6000));
		ctx.waitTicks(60);
		check("and replaced", inhabitants().size() == before);
		// It starts again by itself: here, by hand.
		act(l -> com.mcumod.phases.wakanda.block.DomeGeneratorBlock.turn(l, generator, true));
		check("the dome is on", level(l -> EnergyDomes.of(l, generator).powered()));
	}

	/** Three minutes, for what passes by itself. Not worth playing often. */
	private void patience() {
		film();
		found();
		command("gamemode survival @a");
		command("effect give @a minecraft:resistance infinite 4 true");
		BlockPos generator = middle().offset(-36, 2, 0);
		place(-33, 1, 0, 90, 0);
		act(l -> com.mcumod.phases.wakanda.block.DomeGeneratorBlock.turn(l, generator, false));
		server(p -> Grudges.blame(p, "generator"));
		ctx.waitTicks(3300);
		check("still angry, and still dark", test(Grudges::against) && !level(l -> EnergyDomes.of(l, generator).powered()));
		check("three minutes later nobody minds", until(600, () -> test(p -> !Grudges.against(p))));
		check("and the generator has started again by itself", until(200, () -> level(l -> EnergyDomes.of(l, generator).powered())));
	}

	/** The world saved and opened again. */
	private void again() {
		film();
		ctx.waitTicks(100);
		int here = inhabitants().size(), wanted = (int) WakandaPlan.POSTS.stream().filter(post -> post.who() != WakandaPlan.Who.TRADER).count();
		check("nobody is missing nor twice there after a reload (" + here + "/" + wanted + ")", here == wanted);
		check("the dome stands after a reload", level(l -> EnergyDomes.all(l).size() == 1 && EnergyDomes.all(l).getFirst().up(l.getGameTime())));
		command("gamemode spectator @a");
		look("e1_reloaded", 0, 9, 40, 0, 10, 0);
	}

	// ------------------------------------------------------------------------------------------------ the challenge

	private void ritual() {
		film();
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		found();
		command("gamemode survival @a");
		server(this::reset);
		Wakandan mbaku = one(WakandaEntities.MBAKU);
		place(28, 1, -22, -145, 5);
		talk(mbaku);
		ctx.waitTicks(5);
		shot("a1_asked");
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)));
		talk(mbaku);
		check("not with armour on", test(p -> !Ritual.isFighting(p)));
		server(this::reset);
		talk(mbaku);
		check("the challenge begins", test(Ritual::isFighting));
		ctx.waitTicks(20);
		shot("a2_countdown");
		ctx.waitTicks(45);
		// Nobody else counts.
		float health = ownHealth();
		server(p -> p.hurtServer(p.level(), p.damageSources().magic(), 6));
		act(l -> mbaku.hurtServer(l, l.damageSources().magic(), 20));
		check("nothing from outside counts", ownHealth() == health && mbaku.getHealth() == mbaku.getMaxHealth());
		boolean hurt = false;
		for (int i = 0; i < 12 && !hurt; i++) {
			ctx.waitTicks(12);
			shot("a3_fight_" + (10 + i));
			hurt = ownHealth() < health;
		}
		check("M'Baku strikes", hurt);
		// The last blow is not one.
		server(p -> p.setHealth(2));
		check("beaten, not dead", until(300, () -> test(p -> !Ritual.isFighting(p))) && test(p -> p.isAlive() && p.getHealth() >= 19));
		shot("a4_beaten");
		ctx.waitTicks(80);
		// Again, and won.
		place(28, 1, -22, -145, 5);
		server(this::reset);
		talk(mbaku);
		talk(mbaku);
		ctx.waitTicks(65);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD)));
		boolean won = false;
		for (int i = 0; i < 40 && !won; i++) {
			server(p -> {
				p.setHealth(20);
				mbaku.hurtServer(p.level(), p.damageSources().playerAttack(p), 9);
			});
			ctx.waitTicks(11);
			won = test(p -> !Ritual.isFighting(p));
		}
		shot("b1_won");
		check("M'Baku yields and lives", won && mbaku.isAlive() && mbaku.getHealth() == mbaku.getMaxHealth());
		check("the herb is theirs", test(p -> p.getInventory().countItem(Phase3Blocks.HEART_SHAPED_HERB_ITEM) == 1));
		// Then the king comes in person.
		server(this::reset);
		ctx.waitTicks(20);
		place(28, 1, -22, -145, 5);
		talk(mbaku);
		talk(mbaku);
		Wakandan king = one(WakandaEntities.TCHALLA);
		check("then the king himself", Ritual.isFighting(king));
		for (int i = 0; i < 8; i++) {
			ctx.waitTicks(i == 0 ? 70 : 9);
			shot("c1_king_" + i);
		}
		// One step in the water.
		place(30, 1, -14, 0, 0);
		check("out of the circle is out of the fight", test(p -> !Ritual.isFighting(p)));
		check("the king goes back to his throne", until(300, () -> king.position().distanceTo(Vec3.atBottomCenterOf(middle().offset(0, 7, -41))) < 2));
	}

	// ------------------------------------------------------------------------------------------------ in a real world

	/** Finds cities as a world makes them, over several seeds of the noise, and goes to see one. */
	private static void world(ClientGameTestContext ctx) {
		int failures = 0;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(System.getenv().getOrDefault("MCU_SEED", "wakanda"))).create()) {
			WakandaScenes scenes = new WakandaScenes(ctx, sp, 0);
			scenes.command("gamemode spectator @a");
			scenes.command("time set noon");
			scenes.command("weather clear");
			scenes.command("gamerule advance_time false");
			failures = scenes.real();
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			WakandaScenes scenes = new WakandaScenes(ctx, sp, 0);
			ctx.waitTicks(200);
			BlockPos middle = scenes.level(l -> WakandaCities.all(l).isEmpty() ? null : WakandaCities.all(l).getFirst().middle());
			scenes.check("the city is still known after a reload", middle != null);
			if (middle != null) {
				int people = scenes.level(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle).inflate(100), w -> true).size());
				scenes.check("with everybody, once each (" + people + "), and its dome", people == 24 && scenes.level(l -> EnergyDomes.all(l).size() == 1));
			}
			failures += scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ from beyond the render distance

	/** How far one looks from. */
	private static final int AWAY = 300;

	/** The same world twice: the second time what Voxy knows of it is on the disk, the city included. */
	private static void far(ClientGameTestContext ctx) {
		int failures;
		TestWorldSave save;
		BlockPos middle;
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(System.getenv().getOrDefault("MCU_SEED", "wakanda"))).create()) {
			WakandaScenes scenes = new WakandaScenes(ctx, sp, 0);
			for (String command : new String[]{"gamemode spectator @a", "time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false"}) scenes.command(command);
			middle = scenes.explore();
			if (middle != null) {
				scenes.around(middle, "a");
				scenes.settle(middle);
				scenes.base("a");
				scenes.fly(middle.getX() + AWAY, middle.getY() + 41, middle.getZ() + 60, Vec3.atCenterOf(middle.above(9)));
			}
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		if (middle != null) try (TestSingleplayerContext sp = save.open()) {
			WakandaScenes scenes = new WakandaScenes(ctx, sp, 0);
			for (int i = 0; i < 5; i++) {
				scenes.shot("b0_as_it_opens_" + i);
				ctx.waitTicks(4);
			}
			scenes.wait(60);
			scenes.shot("b0_opened");
			scenes.around(middle, "b");
			scenes.base("b");
			failures += scenes.failures;
		}
		ctx.runOnClient(mc -> mc.options.renderDistance().set(12));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** Until what draws the far land has nothing left to do, then a little longer. */
	private void wait(int ticks) {
		if (voxy()) until(600, () -> ctx.computeOnClient(mc -> VoxySide.work()) == 0);
		ctx.waitTicks(ticks);
	}

	/** The server is told of it as well: it sends no more than one asked for. */
	private void seeing(int chunks) {
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(chunks);
			mc.options.broadcastOptions();
		});
	}

	private static boolean voxy() {
		return FabricLoader.getInstance().isModLoaded("voxy");
	}

	/** What Voxy remembers above that ground, and what it is given to draw. */
	private void remembered(String when, BlockPos middle, int up, int reach, boolean hidden) {
		if (!voxy()) return;
		// No cube of sixteen fits in a house.
		for (int level = 0; level < (reach < 16 ? 4 : 5); level++) {
			int size = level;
			int[] counts = ctx.computeOnClient(mc -> VoxySide.above(middle.above(up), reach, size));
			check(when + ", in cubes of " + (1 << level) + ": Voxy knows it, and " + (hidden ? "does not show it" : "shows it") + " (" + counts[0] + ", " + counts[1] + ")", counts[0] > 0 && counts[1] == (hidden ? 0 : counts[0]));
		}
	}

	/** Builds there, and raises a dome over it once Voxy has seen all of it: when one comes back. */
	private void settle(BlockPos middle) {
		int hx = middle.getX() + 210, hz = middle.getZ() + 210;
		fly(hx + 30, middle.getY() + 60, hz, new Vec3(hx, middle.getY(), hz));
		wait(60);
		BlockPos at = level(l -> l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(hx, 0, hz)));
		int y = at.getY();
		command("fill " + (hx - 7) + " " + y + " " + (hz - 7) + " " + (hx + 7) + " " + (y + 8) + " " + (hz + 7) + " minecraft:oak_planks");
		command("fill " + (hx - 3) + " " + (y + 9) + " " + (hz - 3) + " " + (hx + 3) + " " + (y + 18) + " " + (hz + 3) + " minecraft:red_concrete");
		Vec3 base = Vec3.atCenterOf(at);
		for (int away : new int[] {200, 30, 200}) {
			fly(hx + away, y + 40, hz + 60, base);
			wait(100);
		}
		shot("a6_base_without_a_dome");
		act(l -> {
			var rules = new EnergyReserve.Rules(200, 0.2f, 200, 0.5f);
			DomeGrounds.lay(l, at, GroundSurvey.of(l, Vec3.atCenterOf(at), 24));
			EnergyDomes.raise(l, new EnergyDome(at, Vec3.atCenterOf(at), 24, 24, DomeGrounds.of(l, at).foot(), EnergyDome.BLUE_VIOLET, rules,
					EnergyReserve.full(rules, l.getGameTime()), true, l.getGameTime()));
		});
		ctx.waitTicks(EnergyFade.MELTS);
	}

	private void base(String when) {
		BlockPos at = level(l -> EnergyDomes.all(l).stream().filter(EnergyDome::whole).findFirst().orElseThrow().source());
		int x = at.getX(), y = at.getY(), z = at.getZ();
		for (int[] from : new int[][] {{200, 40, 60}, {-20, 130, 160}, {60, 16, 10}}) {
			fly(x + from[0], y + from[1], z + from[2], Vec3.atCenterOf(at));
			wait(100);
			shot(when + "7_base_" + from[0] + "_" + from[1]);
			if (from[0] == 200) remembered("A base from far away", at, 9, 4, true);
		}
	}

	/** Finds the city, and walks through the land around it as somebody would before knowing of it. */
	private BlockPos explore() {
		film();
		var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, McuMod.id("wakanda"));
		BlockPos start = level(l -> {
			var found = l.getChunkSource().getGenerator().findNearestMapStructure(l, net.minecraft.core.HolderSet.direct(l.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(key)), new BlockPos(0, 64, 0), 48, false);
			return found == null ? null : found.getFirst();
		});
		check("there is a city", start != null);
		if (start == null) return null;
		seeing(10);
		for (int[] place : new int[][] {{0, 0}, {270, 120}, {-270, 220}}) {
			int px = start.getX() + place[0], pz = start.getZ() + place[1];
			server(p -> p.connection.teleport(px, 140, pz, 0, 40));
			until(1200, () -> ctx.computeOnClient(mc -> {
				for (int cx = -9; cx <= 9; cx++) for (int cz = -9; cz <= 9; cz++) if (!mc.level.getChunkSource().hasChunk((px >> 4) + cx, (pz >> 4) + cz)) return false;
				return true;
			}));
			wait(20);
		}
		BlockPos middle = level(l -> WakandaCities.all(l).isEmpty() ? null : WakandaCities.all(l).getFirst().middle());
		check("it is known, under its dome", middle != null);
		return middle;
	}

	private void around(BlockPos middle, String when) {
		int y = middle.getY() + 1;
		double mx = middle.getX(), mz = middle.getZ();
		if (ctx.computeOnClient(mc -> !mc.gui.hud.isHidden())) film();
		seeing(5);
		Vec3 city = new Vec3(mx, y + 8, mz);
		for (int[] from : new int[][] {{110, 12, 40}, {AWAY, 40, 60}, {-500, 90, 420}, {0, 160, 4}, {110, 90, -80}}) {
			fly(mx + from[0], y + from[1], mz + from[2], city);
			wait(100);
			shot(when + "1_outside_" + from[0] + "_" + from[1]);
			if (from[0] == AWAY) remembered("From far away", middle, 24, 40, true);
		}
		// Out through the gate, with the city behind: what is far of it goes away at the same time as the rest.
		fly(mx - 50, y + 16, mz + 10, city);
		wait(100);
		shot(when + "2_within");
		remembered("Within", middle, 24, 40, false);
		send(mx - 80, y + 16, mz + 10, city);
		ctx.waitTicks(2);
		for (int i = 0; i < 8; i++) {
			shot(when + "3_out_" + i);
			ctx.waitTicks(1);
		}
		wait(60);
		shot(when + "3_out_later");
		fly(mx + AWAY, y + 40, mz + 60, city);
		wait(60);
		BlockPos generator = level(l -> WakandaCities.all(l).getFirst().generator());
		act(l -> EnergyDomes.power(l, generator, false));
		ctx.waitTicks(EnergyFade.MELTS);
		wait(60);
		shot(when + "4_open");
		remembered("Open", middle, 24, 40, false);
		act(l -> EnergyDomes.power(l, generator, true));
		ctx.waitTicks(EnergyFade.MELTS + 10);
		wait(60);
		shot(when + "5_closed_again");
		remembered("Closed again", middle, 24, 40, true);
	}

	/** The first mission of the third act, with nothing made up: the city is found, its king opens the way to the next. */
	private void third(BlockPos middle) {
		server(p -> {
			var story = com.mcumod.phases.story.Stories.of(p.registryAccess());
			var progress = com.mcumod.phases.story.Stories.progress(p);
			for (var entry : story.entries()) if (!entry.act().equals("mcu:ultron")) progress = progress.finish(entry.id());
			p.setAttached(McuAttachments.STORY, progress);
		});
		command("gamemode survival @a");
		check("the third act asks for the city", until(40, () -> goal().equals("wakanda#0")));
		server(p -> p.connection.teleport(middle.getX() + 0.5, middle.getY() + 1, middle.getZ() + 12.5, 180, 0));
		check("found by walking in (" + goal() + ")", until(80, () -> goal().equals("wakanda#1")));
		Wakandan king = level(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle).inflate(100), w -> w.getType() == WakandaEntities.TCHALLA).stream().findFirst().orElse(null));
		check("the king is there", king != null);
		if (king != null) talk(king);
		check("his word opens the next (" + goal() + ")", until(40, () -> goal().equals("factory#0")));
		command("gamemode spectator @a");
	}

	private String goal() {
		return ctx.computeOnClient(mc -> {
			var next = com.mcumod.client.hud.StoryHud.next(mc.player);
			return next == null ? "none" : next.entry().mission().id() + "#" + next.goal();
		});
	}

	private int real() {
		var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, McuMod.id("wakanda"));
		Set<BlockPos> seen = new LinkedHashSet<>();
		for (int[] from : new int[][] {{0, 0}, {9000, 0}, {-9000, 0}, {0, 9000}, {0, -9000}, {9000, 9000}, {-9000, -9000}, {30000, 0}, {-30000, 0}, {0, 30000}, {0, -30000}, {30000, 30000}}) {
			String said = level(l -> {
				long start = System.nanoTime();
				var found = l.getChunkSource().getGenerator().findNearestMapStructure(l, net.minecraft.core.HolderSet.direct(l.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(key)),
						new BlockPos(from[0], 64, from[1]), 24, false);
				if (found != null) seen.add(found.getFirst());
				return (found == null ? "none" : (int) Math.hypot(found.getFirst().getX() - from[0], found.getFirst().getZ() - from[1]) + " blocks away") + ", " + (System.nanoTime() - start) / 1000000 + " ms";
			});
			McuMod.LOGGER.info("[check] from {} {}: {}", from[0], from[1], said);
		}
		check(seen.size() + " cities within reach of twelve places", !seen.isEmpty());
		if (seen.isEmpty()) return failures;
		BlockPos start = seen.iterator().next();
		String cost = level(l -> {
			int cx = start.getX() >> 4, cz = start.getZ() >> 4;
			// Land without a city, then the city: the same number of chunks.
			long plain = System.nanoTime();
			for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) l.getChunk(cx + 40 + x, cz + z);
			long city = System.nanoTime();
			for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) l.getChunk(cx + x, cz + z);
			return "121 chunks of land in " + (city - plain) / 1000000 + " ms, of the city in " + (System.nanoTime() - city) / 1000000 + " ms";
		});
		McuMod.LOGGER.info("[check] {}", cost);
		ctx.waitTicks(5);
		List<WakandaCities.City> cities = level(WakandaCities::all);
		check("the city is known and under its dome", cities.size() == 1 && level(l -> EnergyDomes.all(l).size() == 1));
		if (cities.isEmpty()) return failures;
		BlockPos middle = cities.getFirst().middle();
		McuMod.LOGGER.info("[check] the city stands at {}", middle.toShortString());
		int[] wrong = level(l -> {
			int[] n = new int[3];
			for (int x = -56; x <= 56; x++) for (int z = -56; z <= 56; z++) if (Math.hypot(x, z) <= 55) {
				if (l.getBlockState(middle.offset(x, -1, z)).isAir() && !WakandaPlan.at(x, -1, z).open()) n[0]++;
				if (WakandaPlan.at(x, 0, z) == WakandaPlan.Mat.PAVING && !l.getBlockState(middle.offset(x, 0, z)).is(com.mcumod.phases.wakanda.block.WakandaBlocks.PAVING)) n[1]++;
				if (WakandaPlan.at(x, 1, z) == WakandaPlan.Mat.AIR && l.getBlockState(middle.offset(x, 1, z)).isSolidRender()) n[2]++;
			}
			return n;
		});
		check("its ground is whole (" + wrong[0] + " holes, " + wrong[1] + " slabs gone, " + wrong[2] + " things in the way)", wrong[0] == 0 && wrong[1] == 0 && wrong[2] < 40);
		int hanging = level(l -> {
			int n = 0;
			for (int x = -90; x <= 90; x++) for (int z = -90; z <= 90; z++) {
				int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, middle.getX() + x, middle.getZ() + z) - 1;
				BlockPos at = new BlockPos(middle.getX() + x, top, middle.getZ() + z);
				if (l.getBlockState(at).is(net.minecraft.world.level.block.Blocks.SHORT_GRASS) && l.getBlockState(at.below()).isAir()) n++;
			}
			return n;
		});
		check("no grass hangs in the air (" + hanging + ")", hanging == 0);
		// On foot, one block up at a time, from well outside to the gate.
		int climbs = level(l -> {
			java.util.ArrayDeque<BlockPos> next = new java.util.ArrayDeque<>(List.of(middle.offset(0, 0, 57)));
			Set<Long> been = new java.util.HashSet<>();
			boolean[] out = new boolean[8];
			while (!next.isEmpty()) {
				BlockPos at = next.poll();
				int dx = at.getX() - middle.getX(), dz = at.getZ() - middle.getZ();
				if (Math.hypot(dx, dz) > 88) {
					out[(int) Math.floorMod(Math.round(Math.atan2(dz, dx) / Math.PI * 4), 8)] = true;
					continue;
				}
				int here = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
				for (Direction way : Direction.Plane.HORIZONTAL) {
					BlockPos to = at.relative(way);
					if (Math.hypot(to.getX() - middle.getX(), to.getZ() - middle.getZ()) < 56 || been.contains(to.asLong())) continue;
					int there = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.getX(), to.getZ());
					if (here - there > 1 || there - here > 3) continue; // walked the other way: from there to here
					been.add(to.asLong());
					next.add(to);
				}
			}
			int n = 0;
			for (boolean side : out) if (side) n++;
			return n;
		});
		check("one walks up to the gate from " + climbs + " sides of 8", climbs >= 4);
		film();
		int y = middle.getY() + 1;
		double mx = middle.getX(), mz = middle.getZ();
		for (int i = 0; i < 4; i++) {
			double angle = i * Math.PI / 2 + 0.4;
			fly(mx + Math.cos(angle) * 125, y + 24, mz + Math.sin(angle) * 125, new Vec3(mx, y + 4, mz));
			ctx.waitTicks(80);
			shot("a1_from_afar_" + i);
		}
		fly(mx + 66, y + 4, mz + 40, new Vec3(mx, y + 8, mz));
		ctx.waitTicks(60);
		shot("a2_inside");
		fly(mx + 50, y + 42, mz + 50, new Vec3(mx, y, mz));
		ctx.waitTicks(40);
		shot("a3_above");
		McuMod.LOGGER.info("[check] a frame over the city takes {} us", frame());
		fly(mx, y + 2, mz + 40, new Vec3(mx, y + 9, mz));
		ctx.waitTicks(120);
		shot("a4_avenue");
		int people = level(l -> l.getEntitiesOfClass(Wakandan.class, new AABB(middle).inflate(100), w -> true).size());
		check("people live there (" + people + ")", people >= 20);
		third(middle);
		act(l -> EnergyDomes.power(l, cities.getFirst().generator(), false));
		fly(mx + 95, y + 60, mz + 95, new Vec3(mx, y, mz));
		ctx.waitTicks(120);
		shot("a5_without_the_dome");
		return failures;
	}
}
