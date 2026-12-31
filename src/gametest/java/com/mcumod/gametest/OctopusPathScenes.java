package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.StartScreen;
import com.mcumod.client.render.octopus.ArmsView;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmMode;
import com.mcumod.phases.octopus.ArmsLift;
import com.mcumod.phases.octopus.ArmsState;
import com.mcumod.phases.octopus.OctopusArms;
import com.mcumod.phases.octopus.OctopusCharge;
import com.mcumod.phases.octopus.OctopusItems;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The powers of Doctor Octopus as they are played: by somebody who can be hurt, with their keys, one arm after the other. */
class OctopusPathScenes extends HeroScenes {

	static final String PATH = "octopus";
	private static final double X = 60.5, Z = 0.5;
	/** Somebody who can be seized: not too strong, and who does not walk away. */
	private static final String STAYS = "PersistenceRequired:1b,Silent:1b,IsBaby:0b,Health:100f,attributes:[{id:\"minecraft:max_health\",base:100},{id:\"minecraft:armor\",base:0},{id:\"minecraft:movement_speed\",base:0}]";

	OctopusPathScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void path() {
		begin();
		granted();
		strikes();
		grab();
		ward();
		guard();
		dig();
		lift();
		climb();
		stow();
		ends();
		screens();
	}

	private void begin() {
		for (String rule : new String[]{"spawn_mobs", "advance_time", "advance_weather", "natural_health_regeneration"}) command("gamerule " + rule + " false");
		command("difficulty normal");
		command("time set noon");
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			Gear.set(p, GearSlot.BACK, ItemStack.EMPTY);
		});
		view(CameraType.FIRST_PERSON, 180, 5);
	}

	// ------------------------------------------------------------------------------------------------ whose they are

	private void granted() {
		check("no path to begin with", test(p -> HeroPowers.paths(p).isEmpty()));
		wear();
		check("wearing the arms opens the path", test(p -> HeroPowers.has(p, PATH)));
		check("which begins with a claw that strikes, and with a key to fold them away", does(ActionSlot.PRIMARY, "claw_strike") && does(ActionSlot.UTILITY, "arms_stow") && does(ActionSlot.SECONDARY, "") && does(ActionSlot.SLOT_6, ""));
		check("the hud has their energy", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrCreate(McuAttachments.RESOURCES).isEnabled(com.mcumod.phases.octopus.Octopus.CHARGE))));
		husk(X, -3, "NoAI:1b");
		server(p -> Gear.set(p, GearSlot.BACK, ItemStack.EMPTY));
		ctx.waitTicks(4);
		tap(Keys.PRIMARY, 3);
		check("off, they say so: " + said(), said("off"));
		shot("aa_not_worn");
		ctx.waitTicks(12); // on purpose: nothing must happen
		check("and nothing happens", hurt() == 0);
		wear();
		charge(0);
		ctx.waitTicks(4);
		jumps(3);
		check("without energy, they say so: " + said(), said("empty") && !lifted());
		shot("ab_no_energy");
		charge(OctopusCharge.CAPACITY);
		learn(node -> node.branch() == null && !node.id().equals("long_arms"));
		check("every key has something to do", does(ActionSlot.SECONDARY, "claw_grab") && does(ActionSlot.SLOT_6, "arms_guard") && does(ActionSlot.ULTIMATE, ""));
	}

	private void strikes() {
		husk(X, -3, "NoAI:1b");
		view(CameraType.FIRST_PERSON, 180, 8);
		tap(Keys.PRIMARY, 4);
		shot("b_strike_first_person");
		ctx.waitTicks(10);
		float once = hurt();
		check("a claw hurts as a good sword does (" + once + ")", once > 8 && once < 16);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		server(p -> toughen(first(p)));
		Blows blows = new Blows();
		long slowest = 0; // between two times the key is pressed
		for (long now = 0, pressed = -3; now < 60 || blows.arms.size() < 5 && now < 120; now = blows.time()) { // as fast as one can
			if (now - pressed >= 3) {
				slowest = Math.max(slowest, now - pressed);
				pressed = now;
				tap(Keys.PRIMARY, 0);
			} else ctx.waitTicks(1);
			look(60, 12, 6, 1.2, -1.2);
		}
		String sent = blows.sent.toString();
		boolean steady = blows.isSteady(11, 11 + slowest + 5); // and what a key takes to be heard
		tap(Keys.PRIMARY, 2);
		shot("ba_strikes"); // not among those that are timed: the game waits for it
		check("the last claw goes back", soon(40, this::idle));
		blows.stop();
		check("pressed again and again, each in its turn: " + blows.arms, blows.arms.size() >= 5 && blows.inTurn());
		check("the next one as soon as it may, pressed every " + slowest + " ticks at worst: " + sent, steady);
		check("and each of them hurts: " + blows.lost + ", " + once + " for one", blows.lost.size() == blows.arms.size() && blows.lost.stream().allMatch(one -> Math.abs(one - once) < 0.1));
		husk(X, -8, "NoAI:1b");
		tap(Keys.PRIMARY, 14);
		check("eight blocks are too far", hurt() == 0);
		FixedCamera.leave(ctx);
	}

	// ------------------------------------------------------------------------------------------------ whom they hold

	private void grab() {
		husk(X, -5, "");
		view(CameraType.FIRST_PERSON, 180, 5);
		tap(Keys.SECONDARY, 26);
		Vec3 at = husk();
		check("held in the air in front, at " + at, at.y > y + 0.4 && at.z > -4 && at.z < -1.5);
		shot("c_held_first_person");
		look(62, 10, 6, 1.3, -1);
		ctx.waitTicks(2);
		shot("ca_held");
		ctx.runOnClient(mc -> {
			mc.player.setYRot(90f);
			mc.player.setXRot(0f);
		});
		ctx.waitTicks(25);
		at = husk();
		check("they go where one looks, at " + at, at.x < X - 2 && Math.abs(at.z - Z) < 1);
		float lost = blow(5, p -> p.damageSources().mobAttack(first(p)));
		check("they hit back weakly (" + lost + " of 5)", lost > 0 && lost < 2.05);
		command("summon minecraft:husk " + (X - 8) + " " + y + " " + Z + " {NoAI:1b," + STAYS + "}");
		look(20, 10, 9, 1.3, 0);
		ctx.waitTicks(5);
		float before = hurt();
		tap(Keys.SECONDARY, 3);
		shot("cb_thrown");
		ctx.waitTicks(20);
		List<Float> each = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).stream().map(LivingEntity::getHealth).toList());
		check("thrown at another, both are hurt: " + each, hurt() > before && each.size() == 2 && each.stream().allMatch(health -> health < 100));
		husk(X, -5, "");
		FixedCamera.leave(ctx);
		view(CameraType.FIRST_PERSON, 180, -5);
		aimAtHusk();
		tap(Keys.SECONDARY, 20);
		ctx.runOnClient(mc -> mc.player.setXRot(-12f));
		ctx.waitTicks(8);
		tap(Keys.SECONDARY, 50);
		at = husk();
		check("or far away, at " + at, at.z < -10);
		check("and it hurts (" + hurt() + ")", hurt() > 5);

		clearHusks();
		command("summon minecraft:warden " + X + " " + y + " -3.5 {NoAI:1b,PersistenceRequired:1b}");
		view(CameraType.FIRST_PERSON, 180, 0);
		float full = warden();
		tap(Keys.SECONDARY, 20);
		check("one too strong is struck instead, and stays there", warden() < full && arms(ArmMode.REACH).isEmpty());
		command("kill @e[type=minecraft:warden]");
		ctx.waitTicks(22);
		command("kill @e[type=minecraft:item]");
		command("summon minecraft:item " + X + " " + y + " -4.5 {Item:{id:\"minecraft:diamond\",count:3},PickupDelay:0}");
		view(CameraType.FIRST_PERSON, 180, 16);
		crouch(Keys.SECONDARY);
		stand(Keys.SECONDARY);
		check("brings back what lies there", until(40, () -> count(Items.DIAMOND) == 3));
		ctx.waitTicks(4);
		check("then the arm is free", soon(40, () -> idle()));
	}

	// ------------------------------------------------------------------------------------------------ what they stop

	private void ward() {
		clearHusks();
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		heal();
		long had = left();
		arrow();
		look(75, 8, 5, 1.2, -0.6);
		int parrying = 0;
		for (int t = 0; t < 9; t++) {
			ctx.waitTicks(1);
			if (arms(ArmMode.REACH).size() == 1 && parrying++ == 1) shot("d_parry");
		}
		ctx.waitTicks(10); // on purpose: the arrow would have hit by then
		check("an arrow is stopped, by a claw that was seen going there for " + parrying + " ticks", ownHealth() == 20 && parrying >= 2);
		check("and falls", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.ARROW, e -> true).stream().allMatch(e -> ((Entity) e).getDeltaMovement().horizontalDistance() < 0.2)));
		check("for some energy (" + (had - left()) + ")", had - left() > 80 && had - left() < 250);
		ctx.waitTicks(45);
		for (int i = 0; i < 6; i++) {
			arrow();
			ctx.waitTicks(2);
		}
		ctx.waitTicks(20); // on purpose: the six have flown by then
		check("four claws stop four arrows, not six (" + (20 - ownHealth()) + ")", ownHealth() < 20 && ownHealth() > 8);
		command("kill @e[type=minecraft:arrow]");
		husk(X, -1.5, "NoAI:1b");
		ctx.waitTicks(45);
		List<Float> lost = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			lost.add(blow(9, p -> p.damageSources().mobAttack(first(p))));
			if (i == 0) {
				ctx.waitTicks(3);
				shot("da_softened");
			}
		}
		check("a third off four blows, then they rest: " + lost, lost.stream().limit(4).allMatch(one -> Math.abs(one - 6) < 0.05) && Math.abs(lost.get(4) - 9) < 0.05);
		ctx.waitTicks(45);
		float boom = blow(9, p -> p.damageSources().sonicBoom(first(p)));
		check("nothing off what no shield stops (" + boom + ")", Math.abs(boom - 9) < 0.05);
	}

	private void guard() {
		husk(X, -1.5, "NoAI:1b");
		command("summon minecraft:husk " + X + " " + y + " 2.5 {NoAI:1b," + STAYS + "}");
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		double pace = pace();
		ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_6));
		ctx.waitTicks(14);
		check("two arms cross", soon(40, () -> arms(ArmMode.CROSS).size() == 2));
		look(28, 8, 4.4, 1.3, 0);
		ctx.waitTicks(2);
		shot("e_guard");
		look(200, 14, 5, 1.3, 0);
		ctx.waitTicks(2);
		shot("ea_guard_back");
		check("slowly", pace() < pace * 0.6);
		float front = blow(9, p -> p.damageSources().mobAttack(husk(p, -1.5))), back = blow(9, p -> p.damageSources().mobAttack(husk(p, 2.5)));
		check("nothing gets through in front (" + front + "), a third less behind (" + back + ")", front == 0 && Math.abs(back - 6) < 0.05);
		ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_6));
		ctx.waitTicks(6);
		check("let go, all is as before", soon(40, () -> arms(ArmMode.CROSS).isEmpty() && Math.abs(pace() - pace) < 1.0E-6 && !channelling()));
		clearHusks();
		FixedCamera.leave(ctx);
	}

	// ------------------------------------------------------------------------------------------------ what they dig

	private void dig() {
		ctx.waitTicks(40);
		clearHusks();
		server(p -> p.getInventory().clearContent());
		BlockPos at = new BlockPos(60, y + 1, -2);
		put(at, "stone");
		view(CameraType.FIRST_PERSON, 180, 0);
		int took = digs(at, 60);
		check("bare hands and four claws go through stone in " + took + " ticks", took <= 12);
		check("and get something out of it", test(p -> p.level().getEntities(EntityTypes.ITEM, item -> item.getItem().is(Items.COBBLESTONE)).size() == 1));
		command("kill @e[type=minecraft:item]");
		float claws = speed(ItemStack.EMPTY, true), pick = speed(new ItemStack(Items.DIAMOND_PICKAXE), true);
		check("as iron for bare hands (" + claws + "), 80 % more for a pickaxe (" + pick + ")", claws == 6 && Math.abs(pick - 8 * 1.8f) < 0.01);
		check("the game of the player counts the same (" + speed(ItemStack.EMPTY, false) + ")", speed(ItemStack.EMPTY, false) == 6);
		check("obsidian asks for better", test(p -> !p.hasCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()) && p.hasCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState())));
		put(at, "obsidian");
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		look(58, 14, 5.4, 1.3, -0.8);
		ctx.getInput().holdKey(Keys.ATTACK);
		ctx.waitTicks(16);
		shot("f_digging");
		List<Integer> digging = arms(ArmMode.STRIKE);
		ctx.waitTicks(5);
		shot("fa_digging");
		check("claws are seen at it: " + digging, digging.size() >= 2);
		ctx.getInput().releaseKey(Keys.ATTACK);
		ctx.waitTicks(16);
		check("until one stops", soon(40, () -> idle()));
		put(at, "stone");
		command("gamemode adventure @a");
		FixedCamera.leave(ctx);
		check("what the player may not break stays", digs(at, 40) == 40);
		command("gamemode survival @a");
		put(at, "air");
	}

	/** Ticks until that block is gone. */
	int digs(BlockPos at, int limit) {
		ctx.waitTicks(4);
		ctx.getInput().holdKey(Keys.ATTACK);
		int t = 0;
		for (; t < limit && !test(p -> p.level().getBlockState(at).isAir()); t++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(Keys.ATTACK);
		ctx.waitTicks(3);
		return t;
	}

	private float speed(ItemStack tool, boolean server) {
		this.server(p -> {
			p.getInventory().clearContent();
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), tool.copy());
		});
		ctx.waitTicks(4);
		return server ? sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getDestroySpeed(Blocks.STONE.defaultBlockState()))
				: ctx.computeOnClient(mc -> mc.player.getDestroySpeed(Blocks.STONE.defaultBlockState()));
	}

	void put(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " minecraft:" + block);
	}

	// ------------------------------------------------------------------------------------------------ where they carry

	private void lift() {
		charge(OctopusCharge.CAPACITY);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		int[] heights = {4, 8, 12, 16};
		for (int rank = 0; rank < heights.length; rank++) {
			if (rank > 0) learn(node -> node.id().equals("long_arms"), 1);
			if (rank == 0) {
				jumps(40);
				check("they stand up, " + up() + " blocks high", lifted() && Math.abs(up() - 2) < 0.15);
			}
			Ride ride = ride(75, Keys.JUMP);
			check("up to " + heights[rank] + " (" + up() + "), smoothly (" + ride.jolt + ")", Math.abs(up() - heights[rank]) < 0.15 && ride.jolt < 0.07);
			ctx.waitTicks(12);
			check("the four claws hold the ground", soon(40, () -> planted() == 4));
			around("g_carried_" + heights[rank], 38, 6, 7 + heights[rank] * 0.95, 0.9 - heights[rank] * 0.5);
			if (rank == 1) walk();
			if (rank == 3) {
				long had = left();
				ctx.waitTicks(100);
				double each = (had - left()) / 100.0;
				check("sixteen blocks up cost " + each + " a tick", each > 13 && each < 19);
			}
		}
		FixedCamera.leave(ctx);
		view3(180, 55);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(10);
		shot("h_sixteen_first_person");
		heal();
		jumps(100);
		check("they put one down unhurt (" + ownHealth() + ")", !lifted() && ownHealth() == 20 && up() < 0.1);
		lone();
	}

	/** Eight blocks high, over a wall, a hole and water: what the player sees of it, and what the server says. */
	private void walk() {
		command("fill 50 " + y + " -9 70 " + (y + 2) + " -8 minecraft:stone_bricks");
		command("fill 50 " + (y - 3) + " -17 70 " + (y - 1) + " -14 minecraft:air");
		command("fill 50 " + (y - 1) + " -25 70 " + (y - 1) + " -21 minecraft:water");
		ctx.waitTicks(5);
		look(62, 6, 15, -3, 0);
		Film film = Film.start(ctx, "octopus_walk_8");
		double from = playerZ();
		boolean carried = true, wall = false, hole = false;
		ctx.getInput().holdKey(Keys.FORWARD);
		Ride ride = new Ride(ctx);
		for (int t = 0; t < 130; t = ride.ticks()) {
			look(62, 6, 15, -3, 0);
			film.roll(1);
			carried &= lifted();
			if (!wall && t >= 45) {
				wall = true;
				shot("ga_over_a_wall");
			}
			if (!hole && t >= 80) {
				hole = true;
				shot("gb_over_a_hole");
			}
		}
		ride.stop();
		ctx.getInput().releaseKey(Keys.FORWARD);
		film.roll(15).stop();
		double lowest = ride.lowest - y, highest = ride.highest - y;
		check("walked " + (from - playerZ()) + " blocks, between " + lowest + " and " + highest, carried && from - playerZ() > 22 && lowest > 6.5 && highest < 11.5);
		check("without a jolt (" + ride.jolt + "), " + ride.fewest + " claws at least on the ground", ride.jolt < 0.08 && ride.fewest >= 1);
		double stopped = playerZ();
		ctx.waitTicks(20); // on purpose: they must not go on
		check("and stopped where they stopped", Math.abs(playerZ() - stopped) < 0.1);
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(60);
		soon(40, () -> Math.abs(up() - 0.6) < 0.3 && ctx.computeOnClient(mc -> !mc.player.isCrouching()) && test(p -> !p.isCrouching()));
		check("crouching only lowers them, to " + up(), Math.abs(up() - 0.6) < 0.3 && ctx.computeOnClient(mc -> !mc.player.isCrouching()) && test(p -> !p.isCrouching()));
		ctx.getInput().releaseKey(Keys.SNEAK);
		command("fill 50 " + y + " -9 70 " + (y + 2) + " -8 minecraft:air");
		command("fill 50 " + (y - 3) + " -17 70 " + (y - 2) + " -14 minecraft:dirt");
		command("fill 50 " + (y - 1) + " -25 70 " + (y - 1) + " -14 minecraft:grass_block");
		view3(180, 0);
	}

	/** What two arms do while two carry; no ground to stand on; and no energy left. */
	private void lone() {
		learn(node -> node.branch() == null && !node.id().equals("long_arms"));
		husk(X, -2.5, "NoAI:1b");
		view(CameraType.THIRD_PERSON_BACK, 180, 25);
		jumps(40);
		int fewest = 4;
		for (int t = 0; t < 40; t++) {
			if (t % 6 == 0) tap(Keys.PRIMARY, 0);
			else ctx.waitTicks(1);
			if (t == 20) {
				look(62, 10, 7, 0.2, -1);
				ctx.waitTicks(1);
				shot("i_strikes_from_above");
			}
			fewest = Math.min(fewest, arms(ArmMode.CARRY).size());
		}
		ctx.waitTicks(12);
		soon(40, () -> hurt() > 20);
		check("some strike (" + hurt() + ") while " + fewest + " at least carry", hurt() > 20 && lifted() && up() > 1.5 && fewest >= 2);
		clearHusks();
		FixedCamera.leave(ctx);

		charge(OctopusCharge.CAPACITY);
		command("fill 55 " + (y + 39) + " -3 66 " + (y + 39) + " 5 minecraft:stone_bricks");
		command("tp @a " + X + " " + (y + 40) + " 0.5 180 10");
		ctx.waitTicks(20);
		if (!lifted()) jumps(30);
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(60);
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.getInput().holdKey(Keys.JUMP);
		ctx.waitTicks(20);
		double from = y();
		ctx.waitTicks(40);
		double sinks = (from - y()) / 40;
		ctx.getInput().releaseKey(Keys.JUMP);
		look(62, 6, 8, 0.4, 0);
		ctx.waitTicks(2);
		shot("ia_nothing_to_hold");
		FixedCamera.leave(ctx);
		check("over the edge, " + (from - y) + " up, they sink gently whatever one presses (" + sinks + " a tick)", lifted() && sinks > 0.1 && sinks < 0.2 && from - y < 42);
		heal();
		check("down to where claws hold again", until(320, () -> up() < 4.3));
		ctx.waitTicks(30);
		soon(40, () -> ownHealth() == 20 && up() > 0.5 && lifted());
		check("unhurt (" + ownHealth() + "), " + up() + " high", ownHealth() == 20 && up() > 0.5 && lifted());
		command("fill 55 " + (y + 39) + " -3 66 " + (y + 39) + " 5 minecraft:air");

		learn(node -> node.id().equals("long_arms"), 1);
		view3(180, 0);
		ride(50, Keys.JUMP);
		heal();
		charge(40);
		check("without energy they give way", until(60, () -> !lifted()));
		ctx.waitTicks(3);
		soon(40, () -> said("empty"));
		check("and say so: " + said(), said("empty"));
		ctx.waitTicks(40);
		soon(40, () -> 20 - ownHealth() >= 3 && ownHealth() > 0 && up() < 0.1);
		check("eight blocks lower, it hurts (" + (20 - ownHealth()) + ")", 20 - ownHealth() >= 3 && ownHealth() > 0 && up() < 0.1);
		charge(OctopusCharge.CAPACITY);
		heal();
	}

	private void climb() {
		learn(node -> node.branch() == null && !node.id().equals("long_arms"));
		command("fill 52 " + y + " -12 69 " + (y + 24) + " -4 minecraft:stone_bricks");
		command("tp @a " + X + " " + y + " -1 180 0");
		ctx.waitTicks(20);
		jumps(30);
		Ride ride = ride(60, Keys.JUMP);
		check("along a wall they climb, to " + up() + " (" + ride.jolt + ")", up() > 10 && ride.jolt < 0.09);
		check("holding it", until(50, () -> planted() == 4 && arms(ArmMode.HOLD).size() == 4)); // two at most step at once
		double at = up();
		ctx.waitTicks(30); // on purpose: they must not move
		check("and stay there", Math.abs(up() - at) < 0.7);
		around("j_climbing", 235, 8, 7.5, 1.0);
		around("ja_climbing_far", 215, 2, 17, -3);
		ctx.getInput().holdKey(Keys.SNEAK);
		check("then down again", until(120, () -> up() < 2));
		ctx.getInput().releaseKey(Keys.SNEAK);
		ctx.getInput().holdKey(Keys.JUMP);
		ctx.getInput().holdKey(Keys.FORWARD);
		boolean over = until(190, () -> playerZ() < -6);
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.getInput().releaseKey(Keys.JUMP);
		ctx.waitTicks(30);
		look(250, 10, 11, 0, 0);
		ctx.waitTicks(2);
		shot("jb_on_top");
		check("and over its top, " + up() + " high on " + planted() + " claws", over && lifted() && up() > 26 && planted() == 4);
		heal();
		jumps(60);
		check("put down up there, unhurt", !lifted() && Math.abs(up() - 25) < 0.1 && ownHealth() == 20);
		command("tp @a " + X + " " + y + " " + Z + " 180 0");
		command("fill 52 " + y + " -12 69 " + (y + 24) + " -4 minecraft:air");
		FixedCamera.leave(ctx);
	}

	// ------------------------------------------------------------------------------------------------ in the harness

	private void stow() {
		learn(node -> node.branch() == null && !node.id().equals("long_arms"));
		charge(OctopusCharge.CAPACITY);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.getInput().holdKey(Keys.JUMP);
		ctx.waitTicks(45);
		ctx.getInput().releaseKey(Keys.JUMP);
		ctx.waitTicks(15);
		for (int i = 0; i < 3; i++) tap(Keys.JUMP, 13); // each time back on the ground
		check("hopping on the spot is nothing of the kind", !lifted() && up() < 1.3);
		command("gamemode creative @a");
		ctx.waitTicks(5);
		jumpTwice();
		check("whoever may fly flies, without the arms", until(20, () -> test(p -> p.getAbilities().flying)) && !lifted());
		command("gamemode survival @a");
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.waitTicks(20);

		look(206, 14, 4.8, 1.35, 0);
		ctx.waitTicks(3);
		tap(Keys.UTILITY, 7);
		shot("m_going_in");
		ctx.waitTicks(5);
		shot("ma_going_in");
		check("a second later nothing of them shows", until(40, () -> out() == 0f) && test(OctopusArms::isStowed) && test(OctopusArms::wears));
		ctx.waitTicks(3);
		shot("mb_stowed");
		look(20, 8, 4.8, 1.35, 0);
		ctx.waitTicks(3);
		shot("mc_stowed_front");
		FixedCamera.leave(ctx);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(3);
		shot("md_stowed_first_person");
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		ctx.waitTicks(5);
		shot("me_stowed_inventory");
		ctx.setScreen(() -> null);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);

		long had = left();
		husk(X, -1.5, "NoAI:1b");
		float blow = blow(9, p -> p.damageSources().mobAttack(first(p)));
		check("nothing off a blow (" + blow + ")", Math.abs(blow - 9) < 0.05);
		clearHusks();
		heal();
		arrow();
		check("nor in the way of an arrow", until(40, () -> ownHealth() < 20) && arms(ArmMode.REACH).isEmpty());
		command("kill @e[type=minecraft:arrow]");
		check("nor any help to dig (" + speed(ItemStack.EMPTY, true) + ", " + speed(ItemStack.EMPTY, false) + ")", speed(ItemStack.EMPTY, true) == 1 && speed(ItemStack.EMPTY, false) == 1);
		check("and nothing is spent", left() == had);
		heal();
		McuMod.LOGGER.info("[note] the arrow pushed him to {}", (Object) sp.getServer().computeOnServer(g -> g.getPlayerList().getPlayers().getFirst().position().toString()));
		view(CameraType.THIRD_PERSON_BACK, 180, 0); // back where the next ones are within reach

		husk(X, -3, "NoAI:1b");
		tap(Keys.PRIMARY, 0);
		check("a blow brings them out, and is given (" + hurt() + ")", until(30, () -> hurt() > 5) && out() == 1f);
		ctx.waitTicks(20); // on purpose: they must not go in by themselves
		check("and they stay out", out() == 1f && test(p -> !OctopusArms.isStowed(p)));
		tap(Keys.UTILITY, 0);
		until(60, () -> out() == 0f);
		husk(X, -5, "");
		aimAtHusk();
		tap(Keys.SECONDARY, 32);
		check("so does seizing somebody, at " + husk(), until(40, () -> husk().y > y + 0.4 && husk().z > -4));
		tap(Keys.UTILITY, 0);
		check("who is let go of when they go in", until(60, () -> out() == 0f && husk().y < y + 0.1));
		clearHusks();
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_6));
		check("the guard is held until they are there, and crossed", until(30, () -> arms(ArmMode.CROSS).size() == 2) && channelling());
		ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_6));
		until(40, () -> !channelling());
		ctx.waitTicks(10);
		tap(Keys.UTILITY, 0);
		until(60, () -> out() == 0f);
		heal();
		jumps(50);
		check("jumping twice brings them out and lifts, to " + up(), until(40, () -> lifted() && Math.abs(up() - 2) < 0.3));
		tap(Keys.UTILITY, 3);
		check("from up there they put one down first", lifted() && up() > 1 && out() == 1f);
		check("unhurt, then go in", until(100, () -> !lifted() && out() == 0f) && ownHealth() == 20 && up() < 0.1);
		charge(0);
		ctx.waitTicks(12);
		tap(Keys.UTILITY, 0);
		check("without energy they still come out, to hang", until(60, () -> out() == 1f) && test(p -> !OctopusArms.isPowered(p)));
		tap(Keys.UTILITY, 0);
		check("and go in", until(60, () -> out() == 0f));
		charge(OctopusCharge.CAPACITY);
		tap(Keys.UTILITY, 0);
		until(60, () -> out() == 1f);

		server(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.SLOT_5, "mcu:arms_lift"));
			com.mcumod.phases.FiveKeys.joined(p);
		});
		check("the key somebody had put lifting on folds them away", does(ActionSlot.SLOT_5, "arms_stow"));
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.SLOT_5, "")));
		ctx.waitTicks(5);
	}

	/** How much of them is out of the harness, as it is drawn. */
	private float out() {
		return ctx.computeOnClient(mc -> ArmsView.out(mc.player));
	}

	// ------------------------------------------------------------------------------------------------ how it ends

	private void ends() {
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		jumps(30);
		server(p -> Gear.set(p, GearSlot.BACK, ItemStack.EMPTY));
		ctx.waitTicks(3);
		check("off in the air: nothing carries them", soon(40, () -> !lifted()));
		ctx.waitTicks(20);
		check("and they fall", soon(40, () -> up() < 0.1));

		wear();
		husk(X, -4, "");
		aimAtHusk();
		jumps(20);
		aimAtHusk();
		tap(Keys.SECONDARY, 24);
		check("carried, somebody in a claw", lifted() && husk().y > y + 1);
		command("gamemode spectator @a");
		ctx.waitTicks(4);
		check("a ghost carries and holds nothing", soon(40, () -> !lifted()));
		ctx.waitTicks(20);
		check("who was held is down", soon(40, () -> husk().y < y + 0.1));
		command("gamemode survival @a");
		command("tp @a " + X + " " + y + " " + Z + " 180 5");
		ctx.waitTicks(15);

		aimAtHusk();
		tap(Keys.SECONDARY, 24);
		boolean held = husk().y > y + 0.4;
		jumps(20);
		server(p -> p.kill(p.level()));
		ctx.waitTicks(5);
		check("dead, they let go", held && until(30, () -> husk().y < y + 0.1));
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(15);
		check("and nothing of it is left", soon(40, () -> !lifted() && !channelling() && test(p -> !p.hasAttached(OctopusArms.STATE)) && test(p -> HeroPowers.has(p, PATH))));
		clearHusks();
		command("kill @e[type=minecraft:item]");

		// Another world, on the way up.
		wear();
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		jumps(30);
		command("execute in minecraft:the_end run forceload add 100 0");
		ctx.waitTicks(40);
		command("execute in minecraft:the_end run fill 97 48 -3 103 48 3 minecraft:obsidian");
		command("execute in minecraft:the_end run fill 97 49 -3 103 60 3 minecraft:air");
		command("execute in minecraft:the_end run tp @a 100.5 49 0.5 180 0");
		ctx.waitTicks(40);
		ctx.waitFor(mc -> mc.gui.screen() == null, 400);
		check("in another world they are folded again", !lifted() && test(OctopusArms::isPowered) && idle());
		jumps(40);
		double stands = ctx.computeOnClient(mc -> mc.player.getY());
		check("and stand up there too, at " + stands + (lifted() ? "" : ", not carried"), lifted() && stands > 50.5);
		command("execute in minecraft:overworld run tp @a " + X + " " + y + " " + Z + " 180 0");
		ctx.waitTicks(40);
		ctx.waitFor(mc -> mc.gui.screen() == null, 400);
		check("back home", !lifted());

		// Without them the keys are for whatever else one knows.
		server(p -> {
			Gear.set(p, GearSlot.BACK, ItemStack.EMPTY);
			HeroPowers.grantPath(p, "mystic");
		});
		ctx.waitTicks(3);
		check("a sorcerer who has put them away casts as before", does(ActionSlot.PRIMARY, com.mcumod.phases.phase2.ability.MysticAbilities.BOLT.path()));
		wear();
		check("and strikes with them on", does(ActionSlot.PRIMARY, "claw_strike"));

		// Not everybody may have them.
		server(p -> {
			Gear.set(p, GearSlot.BACK, ItemStack.EMPTY);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
			HeroPowers.grantPath(p, "hulk");
		});
		ctx.waitTicks(3);
		wear();
		check("not for a Hulk", test(p -> !HeroPowers.has(p, PATH) && HeroPowers.has(p, "hulk")));
		jumps(20);
		check("on whom they hang", !lifted());
		shot("k_not_for_a_hulk");
		server(p -> {
			Gear.set(p, GearSlot.BACK, ItemStack.EMPTY);
			reset(p);
		});
	}

	private void screens() {
		server(p -> com.mcumod.phases.StartingPower.give(p, PATH));
		ctx.waitTicks(20);
		check("whoever begins with that power has the arms, full", soon(40, () -> test(p -> HeroPowers.has(p, PATH)
				&& (Gear.get(p, GearSlot.BACK).is(OctopusItems.ARMS) && OctopusCharge.get(Gear.get(p, GearSlot.BACK)) == OctopusCharge.CAPACITY || p.getInventory().contains(s -> s.is(OctopusItems.ARMS) && OctopusCharge.get(s) == OctopusCharge.CAPACITY)))));
		ctx.setScreen(() -> new StartScreen(com.mcumod.core.progression.HeroPath.all().stream().map(com.mcumod.core.progression.HeroPath::id).toList()));
		ctx.waitTicks(5);
		shot("l_start");
		ctx.getInput().resizeWindow(1920, 1080);
		ctx.waitTicks(5);
		ctx.setScreen(() -> new StartScreen(com.mcumod.core.progression.HeroPath.all().stream().map(com.mcumod.core.progression.HeroPath::id).toList()));
		ctx.waitTicks(5);
		shot("la_start_large");
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(854, 480);
	}

	// ------------------------------------------------------------------------------------------------ the two ways

	/** What each of them adds. How many checks failed. */
	int branches() {
		begin();
		wear();
		engineer();
		steel();
		return failures;
	}

	private void way(String branch) {
		learn(node -> node.branch() == null || node.branch().equals(branch));
		charge(OctopusCharge.CAPACITY);
		heal();
	}

	private boolean knows(String skill) {
		return test(p -> HeroPowers.rank(p, skill) > 0);
	}

	private float strikes;

	private void engineer() {
		way("octopus_engineer");
		check("the engineer has nothing of the other way", knows("mending_arms") && !knows("steel_grip") && does(ActionSlot.ULTIMATE, "free_arms"));
		husk(X, -3, "NoAI:1b");
		tap(Keys.PRIMARY, 14);
		strikes = hurt();
		clearHusks();

		// Three by three, but neither what no pickaxe breaks nor what holds something.
		BlockPos at = new BlockPos(60, y + 1, -2);
		wall();
		put(at.offset(1, 1, 0), "bedrock");
		put(at.offset(-1, 1, 0), "chest");
		view(CameraType.FIRST_PERSON, 180, 0);
		check("a block is dug", digs(at, 40) < 40);
		look(48, 24, 6, 1.0, -0.8);
		ctx.waitTicks(2);
		shot("91_three_by_three");
		check("and those around it, but two: " + gone(at), gone(at) == 7);
		check("whose drops are brought back", until(100, () -> count(Items.COBBLESTONE) == 7));
		ctx.waitTicks(30);
		check("then the claws are free", soon(40, () -> idle()));
		FixedCamera.leave(ctx);
		wall();
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.getInput().holdKey(Keys.SNEAK);
		until(20, () -> test(ServerPlayer::isShiftKeyDown));
		digs(at, 40);
		check("crouching, only one", gone(at) == 1);
		ctx.getInput().releaseKey(Keys.SNEAK);
		command("fill 57 " + y + " -2 63 " + (y + 4) + " -2 minecraft:air");
		command("kill @e[type=minecraft:item]");
		for (int i = 0; i < 4; i++) command("summon minecraft:item " + (X - 3 + 2 * i) + " " + y + " -4.5 {Item:{id:\"minecraft:gold_ingot\",count:1},PickupDelay:0}");
		look(40, 22, 7, 0.8, -1.5);
		ctx.waitTicks(9);
		shot("91_brings_back");
		check("what lies around comes too", until(160, () -> count(Items.GOLD_INGOT) == 4));
		FixedCamera.leave(ctx);

		husk(X - 1.2, -2.2, "");
		command("summon minecraft:husk " + (X + 1.2) + " " + y + " -2.2 {" + STAYS + "}");
		ctx.waitTicks(3);
		server(p -> p.level().getEntities(EntityTypes.HUSK, e -> true).forEach(husk -> husk.setTarget(p)));
		view(CameraType.THIRD_PERSON_BACK, 0, 0); // with their back to them
		ctx.waitTicks(20); // on purpose: no claw must strike
		check("nobody fights yet", hurt() == 0);
		tap(Keys.ULTIMATE, 0);
		look(205, 14, 6, 1.2, -1);
		int most = 0;
		for (int t = 0; t < 70; t++) {
			ctx.waitTicks(1);
			most = Math.max(most, arms(ArmMode.STRIKE).size());
			if (t == 14) shot("91_free_arms");
		}
		check("two arms fight behind their back (" + hurt() + ", " + most + " at once)", hurt() > 15 && most <= 2);
		clearHusks();
		FixedCamera.leave(ctx);

		server(p -> {
			dress(p, com.mcumod.phases.phase1.item.Phase1Suits.MARK_III);
			p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).setDamageValue(60);
		});
		ctx.waitTicks(40); // a suit gives more health, a little later
		server(p -> p.setHealth(8));
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.waitTicks(200);
		int worn = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getDamageValue());
		check("they mend their wearer (" + ownHealth() + ") and the suit (60 to " + worn + ")", ownHealth() >= 12 && ownHealth() < 16 && worn < 54 && worn > 40);
		server(this::reset);
		ctx.waitTicks(5);
	}

	/** Seven wide and five high, in front of them. */
	private void wall() {
		command("fill 57 " + y + " -2 63 " + (y + 4) + " -2 minecraft:stone");
	}

	private int gone(BlockPos at) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, 0), at.offset(1, 1, 0))) if (s.overworld().getBlockState(pos).isAir()) n++;
			return n;
		});
	}

	private void steel() {
		wear(); // what was taken from them took the path along
		way("steel_grip");
		check("the grip of steel has nothing of the engineer", knows("living_mace") && !knows("octopus_engineer") && does(ActionSlot.ULTIMATE, "steel_embrace"));
		husk(X, -3, "NoAI:1b");
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		long had = left();
		tap(Keys.PRIMARY, 0);
		look(60, 12, 6, 1.2, -1.2);
		ctx.waitTicks(9);
		shot("92_row_of_four");
		ctx.waitTicks(20);
		soon(40, () -> hurt() > 2.5 * strikes);
		check("four claws in a row (" + hurt() + " against " + strikes + ")", hurt() > 2.5 * strikes);
		long spent = had - left();
		check("dearer (" + spent + ")", spent > 125 && spent < 150);
		FixedCamera.leave(ctx);

		tap(Keys.ULTIMATE, 3);
		check("nobody to squeeze: " + said(), said("nobody"));
		husk(X, -5, "");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		tap(Keys.SECONDARY, 26);
		tap(Keys.ULTIMATE, 24);
		look(58, 10, 5.4, 1.3, -1.2);
		ctx.waitTicks(2);
		shot("92_embrace");
		check("squeezed, they do nothing", blow(5, p -> p.damageSources().mobAttack(first(p))) == 0);
		ctx.waitTicks(45);
		float squeezed = hurt();
		check("and it hurts (" + squeezed + ")", squeezed > 12 && husk().y > y + 0.4);
		ctx.waitTicks(20); // on purpose: it must not hurt any more
		check("for three seconds", hurt() == squeezed);

		for (double side : new double[]{-1.3, 1.3}) command("summon minecraft:husk " + (X + side) + " " + y + " -3.2 {NoAI:1b," + STAYS + "}");
		look(30, 26, 8, 1, -1.5);
		ctx.waitTicks(5);
		tap(Keys.PRIMARY, 3);
		shot("92_mace");
		ctx.waitTicks(12);
		List<Float> each = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).stream().map(LivingEntity::getHealth).toList());
		check("swung at the others, all three are hurt: " + each, each.size() == 3 && each.stream().allMatch(health -> health < 95) && hurt() > squeezed + 20);
		clearHusks();
		FixedCamera.leave(ctx);
	}

	// ------------------------------------------------------------------------------------------------ helpers

	/**
	 * How it felt, at every tick of the game of the player: several may go by between two looks of a scene, and their steps together would pass
	 * for a jolt.
	 */
	private static final class Ride {

		private static volatile Ride now;
		private static boolean registered;

		private final ClientGameTestContext ctx;
		private int ticks, fewest = ArmChain.ARMS;
		/** The last height and pace, the greatest change of pace from one tick to the next, and between which heights it was. */
		private double last, pace, jolt, lowest, highest;

		Ride(ClientGameTestContext ctx) {
			this.ctx = ctx;
			ctx.runOnClient(mc -> {
				if (!registered) ClientTickEvents.END_CLIENT_TICK.register(Ride::tick);
				registered = true;
				last = lowest = highest = mc.player.getY();
				now = this;
			});
		}

		private static void tick(Minecraft mc) {
			Ride ride = now;
			if (ride == null || mc.player == null || mc.isPaused()) return;
			ride.ticks++;
			double y = mc.player.getY();
			ride.jolt = Math.max(ride.jolt, Math.abs(y - ride.last - ride.pace));
			ride.pace = y - ride.last;
			ride.last = y;
			ride.lowest = Math.min(ride.lowest, y);
			ride.highest = Math.max(ride.highest, y);
			ride.fewest = Math.min(ride.fewest, planted(mc));
		}

		int ticks() {
			return ctx.computeOnClient(mc -> ticks);
		}

		void stop() {
			ctx.runOnClient(mc -> now = null);
		}
	}

	private Ride ride(int ticks, net.minecraft.client.KeyMapping key) {
		ctx.getInput().holdKey(key);
		Ride ride = new Ride(ctx);
		while (ride.ticks() < ticks) ctx.waitTicks(1);
		ride.stop();
		ctx.getInput().releaseKey(key);
		return ride;
	}

	/** Every claw that is sent, and everything the husks lose, at the tick of the server it happens. */
	private final class Blows {

		private static volatile OctopusPathScenes.Blows now;
		private static boolean registered;

		private final List<Integer> arms = new CopyOnWriteArrayList<>();
		private final List<Float> lost = new CopyOnWriteArrayList<>();
		private final List<Long> sent = new CopyOnWriteArrayList<>();
		private final long[] since = new long[ArmChain.ARMS];
		private long from;
		private float had;

		Blows() {
			sp.getServer().runOnServer(s -> {
				if (!registered) ServerTickEvents.END_SERVER_TICK.register(Blows::tick);
				registered = true;
				from = s.overworld().getGameTime();
				had = lost(s);
				now = this;
			});
		}

		private static void tick(MinecraftServer server) {
			Blows all = now;
			if (all == null || server.getPlayerList().getPlayers().isEmpty()) return;
			ArmsState state = server.getPlayerList().getPlayers().getFirst().getAttached(OctopusArms.STATE);
			for (int i = 0; state != null && i < ArmChain.ARMS; i++) {
				var order = state.arm(i);
				if (order.mode() != ArmMode.STRIKE || order.since() == all.since[i]) continue;
				all.since[i] = order.since();
				all.arms.add(i);
				all.sent.add(order.since() - all.from);
			}
			float lost = lost(server);
			if (lost != all.had) all.lost.add(lost - all.had);
			all.had = lost;
		}

		/** Ticks since it began. */
		long time() {
			return sp.getServer().computeOnServer(s -> s.overworld().getGameTime() - from);
		}

		/** No arm again before the three others. */
		boolean inTurn() {
			for (int i = 0; i + ArmChain.ARMS <= arms.size(); i++) if (arms.subList(i, i + ArmChain.ARMS).stream().distinct().count() < ArmChain.ARMS) return false;
			return true;
		}

		/** From one to the next, never sooner nor later than that. */
		boolean isSteady(long soonest, long latest) {
			for (int i = 1; i < sent.size(); i++) if (sent.get(i) - sent.get(i - 1) < soonest || sent.get(i) - sent.get(i - 1) > latest) return false;
			return true;
		}

		void stop() {
			sp.getServer().runOnServer(s -> now = null);
		}
	}

	/** To be carried by them, or put down. */
	private void jumps(int waitAfter) {
		jumpTwice();
		ctx.waitTicks(waitAfter);
	}

	private double y() {
		return ctx.computeOnClient(mc -> mc.player.getY());
	}

	double up() {
		return y() - y;
	}

	boolean lifted() {
		return test(ArmsLift::isLifted);
	}

	/** New ones, full, and time for them to be there. */
	void wear() {
		server(p -> Gear.set(p, GearSlot.BACK, new ItemStack(OctopusItems.ARMS)));
		ctx.waitTicks(12);
	}

	void charge(long left) {
		server(p -> {
			ItemStack arms = Gear.get(p, GearSlot.BACK);
			OctopusCharge.set(arms, left);
			Gear.set(p, GearSlot.BACK, arms);
		});
	}

	long left() {
		ctx.waitTicks(10); // the bills come every ten ticks
		return sp.getServer().computeOnServer(s -> OctopusCharge.get(Gear.get(s.getPlayerList().getPlayers().getFirst(), GearSlot.BACK)));
	}

	private void heal() {
		server(p -> p.setHealth(p.getMaxHealth()));
		ctx.waitTicks(1);
	}

	/** Everything of these, and nothing else. */
	private void learn(Predicate<SkillNode> which) {
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.addXp(p, PATH, 1_000_000);
			var progress = HeroPowers.progress(p);
			for (int pass = 0; pass < 4; pass++) for (SkillNode node : SkillTree.ofPath(PATH)) if (which.test(node)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(2);
	}

	/** So many ranks more. */
	private void learn(Predicate<SkillNode> which, int ranks) {
		server(p -> {
			var progress = HeroPowers.progress(p);
			for (int i = 0; i < ranks; i++) for (SkillNode node : SkillTree.ofPath(PATH)) if (which.test(node)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(2);
	}

	private boolean does(ActionSlot slot, String ability) {
		return test(p -> Reserve.now(p, slot).equals(ability));
	}

	/** Those that do that now. */
	List<Integer> arms(ArmMode mode) {
		return sp.getServer().computeOnServer(s -> {
			ArmsState state = s.getPlayerList().getPlayers().getFirst().getAttached(OctopusArms.STATE);
			List<Integer> arms = new ArrayList<>();
			for (int i = 0; state != null && i < ArmChain.ARMS; i++) if (state.arm(i).mode() == mode) arms.add(i);
			return arms;
		});
	}

	boolean idle() {
		return arms(ArmMode.REST).size() == ArmChain.ARMS;
	}

	private int planted() {
		return ctx.computeOnClient(OctopusPathScenes::planted);
	}

	private static int planted(Minecraft mc) {
		int n = 0;
		for (int i = 0; i < ArmChain.ARMS; i++) if (ArmsView.isPlanted(mc.player, i)) n++;
		return n;
	}

	void husk(double x, double z, String more) {
		clearHusks();
		command("summon minecraft:husk " + x + " " + y + " " + z + " {" + more + (more.isEmpty() ? "" : ",") + STAYS + "}");
		ctx.waitTicks(4);
	}

	void clearHusks() {
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).forEach(Entity::discard));
	}

	/** What all of them have lost. */
	float hurt() {
		return sp.getServer().computeOnServer(OctopusPathScenes::lost);
	}

	private static float lost(MinecraftServer server) {
		return (float) server.overworld().getEntities(EntityTypes.HUSK, e -> true).stream().mapToDouble(e -> e.getMaxHealth() - e.getHealth()).sum();
	}

	/** Bears more claws than any computer has the time to send. */
	private static void toughen(LivingEntity one) {
		one.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		one.setHealth(1000);
	}

	private float warden() {
		return sp.getServer().computeOnServer(s -> (float) s.overworld().getEntities(EntityTypes.WARDEN, e -> true).stream().mapToDouble(LivingEntity::getHealth).sum());
	}

	private static LivingEntity first(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, e -> true).getFirst();
	}

	private static LivingEntity husk(ServerPlayer p, double z) {
		return p.level().getEntities(EntityTypes.HUSK, e -> Math.abs(e.getZ() - z) < 1).getFirst();
	}

	Vec3 husk() {
		return sp.getServer().computeOnServer(s -> first(s.getPlayerList().getPlayers().getFirst()).position());
	}

	private void aimAtHusk() {
		Vec3 at = husk().add(0, 1.2, 0);
		ctx.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at));
		ctx.waitTicks(2);
	}

	/** What a blow of that strength takes from them, whatever they were given just before. */
	float blow(float strength, java.util.function.Function<ServerPlayer, DamageSource> source) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			p.setHealth(p.getMaxHealth());
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), source.apply(p), strength);
			float lost = p.getMaxHealth() - p.getHealth();
			p.setHealth(p.getMaxHealth());
			return lost;
		});
	}

	private void arrow() {
		server(p -> p.damageCooldownTime = 0); // after a harder blow, nothing would be felt of it for half a second
		command("summon minecraft:arrow " + X + " " + (y + 1.2) + " -12 {Motion:[0.0d,0.1d,1.8d]}");
	}

	private double pace() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED));
	}

	int count(Item item) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(item));
	}

	/** The line over the hotbar. */
	private String said() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component line ? line.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private boolean said(String what) {
		return said().equals(ctx.computeOnClient(mc -> Component.translatable("message.mcu.octopus." + what).getString()));
	}

	/** Back to the middle, from behind. */
	private void view3(float yaw, float pitch) {
		view(CameraType.THIRD_PERSON_BACK, yaw, pitch);
	}

	/** From around the player who looks to the north. @param yaw 0 from the front, to their left @param ahead how far before them it looks */
	void look(double yaw, double pitch, double far, double up, double ahead) {
		Vec3 at = ctx.computeOnClient(mc -> mc.player.position()).add(0, up, ahead);
		double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
		FixedCamera.follow(ctx, at.add(-Math.sin(a) * Math.cos(b) * far, Math.sin(b) * far, -Math.cos(a) * Math.cos(b) * far), at, 60);
	}

	private void around(String name, double yaw, double pitch, double far, double up) {
		look(yaw, pitch, far, up, 0);
		ctx.waitTicks(3);
		shot(name);
	}
}
