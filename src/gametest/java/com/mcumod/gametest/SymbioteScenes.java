package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.symbiote.Carnage;
import com.mcumod.phases.symbiote.Symbiote;
import com.mcumod.phases.symbiote.SymbioteEntities;
import com.mcumod.phases.symbiote.SymbioteMass;
import com.mcumod.phases.symbiote.SymbioteRules;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The symbiotes: the rock they come in, how one lives with them, and what becomes of one that eats too much. */
final class SymbioteScenes extends HydraFights {

	private SymbioteScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, SymbioteScenes::new, SymbioteScenes::all, SymbioteScenes::again);
	}

	private boolean lives() {
		return test(Symbiote::lives);
	}

	private boolean covers() {
		return test(p -> Symbiote.form(p).isSeen());
	}

	private boolean out() {
		return test(Symbiote::isOut);
	}

	/** With the key, as a player does; then waits for it. */
	private void call(boolean out) {
		if (out() == out) return;
		tap(Keys.HELMET, 2);
		soon(20, () -> out() == out);
	}

	/** What each of the five keys does, for the server. */
	private String keys() {
		return sp.getServer().computeOnServer(s -> {
			StringBuilder all = new StringBuilder();
			for (ActionSlot slot : ActionSlot.keys()) all.append(Reserve.now(s.getPlayerList().getPlayers().getFirst(), slot)).append(' ');
			return all.toString();
		});
	}

	private <T extends Entity> List<T> near(ServerPlayer p, Class<T> type) {
		return p.level().getEntitiesOfClass(type, new AABB(p.blockPosition()).inflate(50), Entity::isAlive);
	}

	private void ring() {
		server(p -> {
			BlockPos at = p.blockPosition().offset(3, 0, 0);
			p.level().setBlockAndUpdate(at, Blocks.BELL.defaultBlockState());
			((BellBlock) Blocks.BELL).attemptToRing(p, p.level(), at, Direction.NORTH);
		});
	}

	private void all() {
		rock();
		fights();
		over();
		eats();
		weak();
		carnage();
		leaves();
	}

	private void rock() {
		command("gamemode creative @a");
		command("tp @a 200.5 " + (y + 12) + " 14.5 180 35");
		ctx.waitTicks(60); // on purpose: the land there has to be loaded
		command("place feature mcu:black_meteorite 200 " + y + " 0");
		command("tp @a 200.5 " + (y + 9) + " 17.5 180 40");
		check("something waits in the black rock", soon(60, () -> test(p -> near(p, SymbioteMass.class).size() == 1)));
		shot("s01_rock");
		check("it leaves alone who cannot be hurt", !lives());
		double[] at = new double[5];
		server(p -> {
			SymbioteMass mass = near(p, SymbioteMass.class).getFirst();
			at[0] = mass.getX();
			at[1] = mass.getY();
			at[2] = mass.getZ();
			// The rock lies any way round: where it is open.
			for (Direction side : Direction.Plane.HORIZONTAL) {
				boolean open = true;
				for (int i = 1; i <= 5; i++) open &= p.level().getBlockState(mass.blockPosition().relative(side, i).above()).isAir();
				if (!open) continue;
				at[3] = side.getStepX();
				at[4] = side.getStepZ();
			}
		});
		check("one may walk into it", at[3] != 0 || at[4] != 0);
		double yaw = Math.toDegrees(Math.atan2(at[3], -at[4]));
		command("tp @a 200.5 " + (y + 7) + " 15.5 180 35");
		shot("s01b_from_the_edge");
		command("tp @a " + (at[0] + 6 * at[3]) + " " + at[1] + " " + (at[2] + 6 * at[4]) + " " + yaw + " 5");
		shot("s02_egg");
		command("gamemode survival @a");
		FixedCamera.place(ctx, new Vec3(at[0] + 8 * at[3] + 2.5 * at[4], at[1] + 2.6, at[2] + 8 * at[4] - 2.5 * at[3]), new Vec3(at[0] + 2 * at[3], at[1] + 0.8, at[2] + 2 * at[4]), 75);
		Film film = Film.start(ctx, "joins");
		command("tp @a " + (at[0] + 4 * at[3]) + " " + at[1] + " " + (at[2] + 4 * at[4]) + " " + yaw + " 10");
		film.roll(60).stop();
		FixedCamera.leave(ctx);
		check("it jumps on who comes near", soon(100, this::lives));
		check("and is nowhere else any more", test(p -> near(p, SymbioteMass.class).isEmpty()));
		check("it covers them at once", covers());
		check("without taking their keys", !out() && !keys().contains("symbiote"));
		if (!lives()) server(Symbiote::join); // the rest has something to say all the same
	}

	private void fights() {
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		server(p -> p.setHealth(p.getMaxHealth()));
		check("then it goes under their skin", soon(SymbioteRules.SHOWS + 60, () -> !covers()));
		shot("s03_rest");
		view(CameraType.THIRD_PERSON_FRONT, 180, 8);
		command("summon minecraft:husk 60.5 " + y + " -2.5 {NoAI:1b,Tags:[\"mark\"]}");
		float[] bare = new float[1];
		server(p -> {
			p.hurtServer(p.level(), p.damageSources().mobAttack(near(p, net.minecraft.world.entity.monster.zombie.Husk.class).getFirst()), 1);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			bare[0] = strike(p);
		});
		ctx.waitTicks(10); // on purpose: it has the time to come out, and does not
		check("a fight alone does not bring it out", !covers());
		calls();
		Film film = Film.start(ctx, "covers").roll(4);
		call(true);
		film.roll(40).stop();
		check("its key does", out() && covers());
		shot("s04_covered");
		ctx.waitTicks(10);
		float[] clawed = new float[1];
		server(p -> clawed[0] = strike(p));
		check("its claws strike harder (" + bare[0] + ", " + clawed[0] + ")", clawed[0] > bare[0] + 2);
		view(CameraType.FIRST_PERSON, 180, 0);
		shot("s05_own_hand");
		float[] taken = new float[2];
		server(p -> taken[0] = hurt(p));
		ctx.waitTicks(25); // on purpose: a blow right after another counts for less
		server(p -> {
			Symbiote.setFood(p, 5, 0);
			taken[1] = hurt(p);
			Symbiote.setFood(p, 60, 0);
		});
		check("it takes a part of the blows, not when it starves (" + taken[0] + ", " + taken[1] + ")", taken[0] < taken[1] - 0.5f);
		command("kill @e[tag=mark]");
	}

	/** Out and in with one key, whatever they chose for the others. */
	private void calls() {
		server(p -> {
			com.mcumod.core.progression.HeroPowers.grantPath(p, "chaos");
			p.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroPowers.progress(p).assign(ActionSlot.PRIMARY, "mcu:chaos_grasp"));
			dress(p, com.mcumod.phases.phase3.item.Phase3Suits.SPIDER_MAN);
		});
		ctx.waitTicks(5); // on purpose: the game of the player has to know
		String before = keys();
		check("they have powers of their own (" + before + ")", before.contains("chaos_grasp"));
		call(true);
		check("out, it has all the keys, and nothing else has one (" + keys() + ")", out() && keys().strip().equals("symbiote_claws symbiote_lash symbiote_shield symbiote_spikes symbiote_devour"));
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3); // on purpose: they would have changed by then
		check("crouching as well", !keys().contains("chaos") && keys().contains("symbiote_claws"));
		tap(Keys.HELMET, 3);
		check("crouching, that key opens the helmet", soon(20, () -> test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false))));
		check("and leaves it out", out());
		tap(Keys.HELMET, 3);
		ctx.getInput().releaseKey(Keys.SNEAK);
		ctx.waitTicks(3);
		ring();
		check("a bell sends it in, and the keys are theirs again (" + keys() + ")", soon(10, () -> !out()) && keys().equals(before));
		tap(Keys.HELMET, 2);
		ctx.waitTicks(5); // on purpose: nothing is to happen
		check("it does not come out while it hurts", !out());
		ctx.waitTicks(SymbioteRules.STUNNED + 5); // on purpose: until it may
		server(p -> Symbiote.setFood(p, 0, 0));
		tap(Keys.HELMET, 2);
		ctx.waitTicks(5); // on purpose: nothing is to happen
		check("nor with nothing in its belly", !out());
		server(p -> Symbiote.setFood(p, 60, 0));
		server(p -> {
			bare(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroPowers.progress(p).assign(ActionSlot.PRIMARY, "mcu:chaos_shield"));
			maxOut(p, "chaos");
			fill(p);
		});
		ctx.waitTicks(5); // on purpose: the game of the player has to know
		ctx.getInput().holdKey(Keys.PRIMARY);
		check("they hold a power of theirs", soon(20, this::channelling));
		tap(Keys.HELMET, 2);
		ctx.waitTicks(5); // on purpose: nothing is to happen
		check("it does not come out over it", !out() && channelling());
		ctx.getInput().releaseKey(Keys.PRIMARY);
		soon(20, () -> !channelling());
		command("mcu renounce chaos");
	}

	private static void bare(ServerPlayer p) {
		for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) if (slot.isArmor()) p.setItemSlot(slot, ItemStack.EMPTY);
	}

	/** Over the costumes they wear. */
	private void over() {
		view(CameraType.THIRD_PERSON_FRONT, 180, 8);
		for (com.mcumod.core.suit.SuitDefinition suit : List.of(com.mcumod.phases.phase1.item.Costumes.SCARLET_WITCH, com.mcumod.phases.phase3.item.Phase3Suits.SPIDER_MAN)) {
			server(p -> dress(p, suit));
			call(true);
			check("it covers " + suit.id() + " too", covers());
			ctx.waitTicks(40); // on purpose: until it has run all over
			shot("s04_over_" + suit.id());
		}
		server(SymbioteScenes::bare);
		view(CameraType.FIRST_PERSON, 180, 0);
	}

	private static float strike(ServerPlayer p) {
		LivingEntity one = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(8), e -> e.isAlive() && e.entityTags().contains("mark")).getFirst();
		one.setHealth(one.getMaxHealth());
		one.setInvulnerableTime(0);
		one.hurtServer(p.level(), p.damageSources().playerAttack(p), 2);
		return one.getMaxHealth() - one.getHealth();
	}

	private static float hurt(ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.setInvulnerableTime(0);
		p.hurtServer(p.level(), p.damageSources().mobAttack(p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(8), e -> e != p).getFirst()), 6);
		float lost = p.getMaxHealth() - p.getHealth();
		p.setHealth(p.getMaxHealth());
		return lost;
	}

	private float own() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	private float food() {
		float[] food = new float[1];
		server(p -> food[0] = Symbiote.food(p));
		return food[0];
	}

	private void eats() {
		command("tp @a 60.5 " + y + " 0.5 180 0"); // the blows of before pushed them out of its reach
		float before = food();
		command("summon minecraft:husk 60.5 " + y + " -2.5 {NoAI:1b,Tags:[\"mark\"]}");
		server(p -> {
			LivingEntity one = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(8), e -> e.isAlive() && e.entityTags().contains("mark")).getFirst();
			one.setInvulnerableTime(0);
			one.hurtServer(p.level(), p.damageSources().playerAttack(p), 500);
		});
		check("what they kill feeds it (" + before + ", " + food() + ")", food() > before + 5);
		server(p -> {
			Symbiote.setFood(p, 40, 0);
			ItemStack meat = new ItemStack(Items.COOKED_BEEF);
			meat.finishUsingItem(p.level(), p);
		});
		check("so does meat (" + food() + ")", food() > 48);
		server(p -> Symbiote.setFood(p, 5, 0));
		command("summon minecraft:cow 62.5 " + y + " -2.5 {NoAI:1b,Tags:[\"mark\"]}");
		command("summon minecraft:villager 58.5 " + y + " -2.5 {NoAI:1b}");
		check("it helps itself when it starves", soon(SymbioteRules.DECIDES * 20 + 100, () -> test(p -> p.level().getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(12), e -> e.entityTags().contains("mark") && e.getHealth() >= e.getMaxHealth()).isEmpty())));
		check("never to a villager", test(p -> p.level().getEntities(EntityTypes.VILLAGER, e -> e.getHealth() >= e.getMaxHealth()).size() == 1));
		shot("s06_hungry");
		command("kill @e[type=!player]");
	}

	private void weak() {
		server(p -> Symbiote.setFood(p, 80, 0));
		call(true);
		server(p -> {
			p.setHealth(p.getMaxHealth());
			p.setInvulnerableTime(0);
			p.hurtServer(p.level(), p.damageSources().inFire(), 4);
		});
		check("fire hurts both of them (" + own() + ")", own() < 20 - 4.5f);
		check("and drives it back", soon(5, () -> !covers()));
		server(p -> {
			p.clearFire();
			p.setHealth(p.getMaxHealth());
		});
		ctx.waitTicks(SymbioteRules.BURNT + 10); // on purpose: until it may come out again
		call(true);
		check("then it comes back", out());
		ring();
		check("one toll only silences it", soon(5, () -> !covers()) && lives());
	}

	private void carnage() {
		command("difficulty normal");
		server(p -> {
			p.setHealth(p.getMaxHealth());
			Symbiote.setFood(p, SymbioteRules.FULL, SymbioteRules.GREEDY - 1);
			new ItemStack(Items.COOKED_BEEF).finishUsingItem(p.level(), p);
		});
		check("one meal too many, and Carnage is born", soon(20, () -> test(p -> near(p, Carnage.class).size() == 1)));
		server(p -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 4000, 3)));
		look();
		ctx.waitTicks(30);
		shot("s07_carnage");
		check("he fights", soon(200, () -> own() < 20));
		look();
		Film.start(ctx, "carnage").roll(60).stop();
		shot("s08_carnage_fights");
		server(p -> p.setHealth(p.getMaxHealth()));
		server(p -> {
			Vec3 by = near(p, Carnage.class).getFirst().position();
			p.level().setBlockAndUpdate(BlockPos.containing(by).offset(2, 0, 0), Blocks.BELL.defaultBlockState());
			((BellBlock) Blocks.BELL).attemptToRing(null, p.level(), BlockPos.containing(by).offset(2, 0, 0), Direction.NORTH);
		});
		check("a bell stops him", soon(10, () -> test(p -> near(p, Carnage.class).getFirst().action() == com.mcumod.phases.story.entity.Trooper.DAZED)));
		look();
		shot("s09_dazed");
		server(p -> near(p, Carnage.class).getFirst().hurtServer(p.level(), p.damageSources().genericKill(), 1_000_000));
		check("he can be beaten", soon(60, () -> test(p -> near(p, Carnage.class).isEmpty())));
		check("and it is remembered", test(p -> p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(McuMod.id("carnage"))).isDone()));
	}

	/** Towards Carnage. */
	private void look() {
		double[] at = new double[3];
		server(p -> near(p, Carnage.class).stream().findFirst().ifPresent(one -> {
			at[0] = one.getX();
			at[1] = one.getY() + 1.4;
			at[2] = one.getZ();
		}));
		face(new Vec3(at[0], at[1], at[2]));
	}

	private void leaves() {
		ctx.waitTicks(SymbioteRules.TOLLING + 10); // on purpose: the tolls of before are forgotten
		for (int i = 0; i < SymbioteRules.TOLLS; i++) {
			check("it holds on until the last toll", lives());
			ring();
			ctx.waitTicks(15); // on purpose: one toll after the other
		}
		check("three tolls tear it off", soon(10, () -> !lives()));
		check("nothing of it stays", !covers());
		shot("s10_alone");
		server(p -> Symbiote.join(p));
	}

	/** In a world that was left and entered again. */
	private void again() {
		check("it is still there in a world one comes back to", soon(40, this::lives));
		server(p -> Symbiote.leave(p));
		check("and may be let go", !lives());
	}
}
