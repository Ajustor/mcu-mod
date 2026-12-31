package com.mcumod.gametest;

import com.mcumod.client.gui.StartScreen;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.loki.LokiModule;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.LokiPathRules;
import com.mcumod.phases.loki.Vanish;
import com.mcumod.phases.loki.WalkingDouble;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.Loki;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.item.Illusion;
import com.mcumod.phases.story.item.StoryItems;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The hero path of Loki: how it is got, then its trunk. Its two ways are in {@link BranchScenes}. */
final class LokiPathScenes extends HydraFights {

	private LokiPathScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, LokiPathScenes::new, LokiPathScenes::path, LokiPathScenes::again);
	}

	private void path() {
		beginning();
		grimoire();
		bolt();
		walkingDouble();
		learnTheTrunk();
		two();
		vanish();
		daggers();
		nothingLeft();
	}

	// ------------------------------------------------------------------------------------------------ how it is got

	private void beginning() {
		check("horns and two daggers to begin with", StartingPower.kit(LokiPath.PATH).stream().anyMatch(s -> s.is(Illusion.helmet()))
				&& StartingPower.kit(LokiPath.PATH).stream().filter(s -> s.is(StoryItems.LOKI_DAGGER)).mapToInt(ItemStack::getCount).sum() == 2);
		ctx.setScreen(() -> new StartScreen(HeroPath.all().stream().map(HeroPath::id).toList())); // as where every choice is open
		ctx.waitTicks(4);
		int[] row = ctx.computeOnClient(mc -> {
			int[] at = ((StartScreen) mc.gui.screen()).centre(LokiPath.PATH);
			return new int[]{at[0] - mc.getWindow().getGuiScaledWidth() / 2, at[1] - mc.getWindow().getGuiScaledHeight() / 2};
		});
		click(row[0], row[1]);
		shot("p01_beginning");
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
	}

	private void grimoire() {
		clear();
		command("gamemode survival @a");
		view(CameraType.FIRST_PERSON, 180, 0);
		server(p -> {
			Loki loki = new Loki(StoryEntities.LOKI, p.level());
			loki.snapTo(60.5, y, -4.5, 0, 0);
			p.level().addFreshEntity(loki);
			loki.die(p.damageSources().playerAttack(p));
			loki.discard();
		});
		ctx.waitTicks(4);
		check("beaten, he leaves his grimoire", soon(40, () -> carried(LokiModule.GRIMOIRE) == 1));
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(LokiModule.GRIMOIRE));
		});
		ctx.waitTicks(4);
		shot("p02_grimoire");
		use();
		ctx.waitTicks(4);
		check("read, it opens his path", soon(40, () -> test(p -> HeroPowers.has(p, LokiPath.PATH))));
		check("and burns", carried(LokiModule.GRIMOIRE) == 0);
		command("kill @e[type=minecraft:item]"); // what else he leaves
	}

	// ------------------------------------------------------------------------------------------------ what one has at once

	/** Hostile, in no hurry, looking that way: 180 has its back to the player. */
	private void dummy(double z, int yaw) {
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(22);
		command("summon minecraft:husk 60.5 " + y + " " + z + " {NoAI:1b,PersistenceRequired:1b,Rotation:[" + yaw + "f,0f],Health:200f,attributes:[{id:\"minecraft:max_health\",base:200},{id:\"minecraft:armor\",base:0}]}");
		ctx.waitTicks(3);
	}

	private void hunter(double x, double z) {
		command("summon minecraft:husk " + x + " " + y + " " + z);
		within(60, p -> husks(p).stream().anyMatch(h -> h.getTarget() == p));
	}

	private List<? extends Mob> husks(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
	}

	private float life() {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().mapToDouble(LivingEntity::getHealth).sum());
	}

	private void ready() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
	}

	private void bolt() {
		view(CameraType.FIRST_PERSON, 180, 3);
		dummy(-8.5, 0);
		FixedCamera.place(ctx, new Vec3(65.5, y + 2.4, 1.2), new Vec3(60.5, y + 1.1, -4.5), 70);
		Film film = Film.start(ctx, "bolt").roll(2);
		ctx.getInput().holdKey(Keys.PRIMARY);
		film.roll(1);
		ctx.getInput().releaseKey(Keys.PRIMARY);
		film.roll(2);
		shot("p03_bolt");
		film.roll(10).stop();
		FixedCamera.leave(ctx);
		check("a green bolt (" + (200 - life()) + ")", Math.abs(200 - life() - LokiPathRules.BOLT) < 0.6);
		command("kill @e[type=minecraft:husk]");
	}

	private int out() {
		return sp.getServer().computeOnServer(s -> WalkingDouble.of(s.getPlayerList().getPlayers().getFirst()).size());
	}

	private int mannequins() {
		return count(EntityTypes.MANNEQUIN);
	}

	private void walkingDouble() {
		ready();
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Illusion.helmet()));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.LOKI_DAGGER));
			p.getInventory().setItem(8, new ItemStack(StoryItems.LOKI_DAGGER));
		});
		command("time set 12500");
		view(CameraType.FIRST_PERSON, 180, 0);
		FixedCamera.place(ctx, new Vec3(66.5, y + 2.4, 1.5), new Vec3(60.5, y + 1, -2.5), 60);
		Film film = Film.start(ctx, "double").roll(8);
		ctx.getInput().holdKey(Keys.SECONDARY);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		film.roll(3);
		shot("p04_double_comes");
		Vec3 last = null;
		int still = 0;
		for (int i = 0; i < 45; i++) {
			film.roll(1);
			Vec3 now = ctx.computeOnClient(mc -> mc.level.getEntitiesOfClass(Mannequin.class, mc.player.getBoundingBox().inflate(20)).stream().findFirst().map(Entity::position).orElse(null));
			Vec3 is = sp.getServer().computeOnServer(s -> WalkingDouble.of(s.getPlayerList().getPlayers().getFirst()).stream().findFirst().map(Entity::position).orElse(null));
			com.mcumod.McuMod.LOGGER.info("[walk] {} seen {} is {}", i, now, is);
			if (i > 8 && now != null && last != null && now.distanceTo(last) < 0.02) still++;
			last = now;
		}
		film.stop();
		check("evenly for who watches (" + still + " still)", still < 4);
		shot("p05_double_walks");
		FixedCamera.leave(ctx);
		check("a double", out() == 1);
		check("it walks ahead", test(p -> WalkingDouble.of(p).getFirst().getZ() < p.getZ() - 4));
		check("wearing and holding the same", test(p -> {
			WalkingDouble one = WalkingDouble.of(p).getFirst();
			return one.getItemBySlot(EquipmentSlot.HEAD).is(Illusion.helmet()) && one.getMainHandItem().is(StoryItems.LOKI_DAGGER) && one.getName().getString().equals(p.getName().getString());
		}));
		// It is sent before anybody comes: whoever then looks for a prey has two of them.
		hunter(66.5, -8.5);
		check("a husk goes for the double", within(60, p -> husks(p).stream().allMatch(h -> h.getTarget() instanceof WalkingDouble)));
		check("which goes at the first blow", within(160, p -> WalkingDouble.of(p).isEmpty()));
		ctx.waitTicks(12);
		check("and leaves nothing", soon(40, () -> mannequins() == 0 && carried(StoryItems.LOKI_DAGGER) == 2 && count(EntityTypes.ITEM) == 0));
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(22);
		ready();
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.SECONDARY, 190);
		check("nobody touches it: ten seconds", out() == 1);
		ctx.waitTicks(25);
		check("and no more", soon(40, () -> mannequins() == 0));
	}

	// ------------------------------------------------------------------------------------------------ what is learnt

	/** All of it, neither of the two ways. */
	private void learnTheTrunk() {
		server(p -> {
			HeroPowers.addXp(p, LokiPath.PATH, 1_000_000);
			HeroProgress progress = HeroPowers.progress(p);
			for (int pass = 0; pass < 4; pass++) for (SkillNode node : SkillTree.ofPath(LokiPath.PATH)) if (node.branch() == null) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(20);
	}

	private void two() {
		view(CameraType.FIRST_PERSON, 180, 0);
		for (int i = 0; i < 3; i++) {
			ready();
			view(CameraType.FIRST_PERSON, 150 + i * 30, 0);
			tap(Keys.SECONDARY, 14);
			check((i + 1) + " sent, " + Math.min(i + 1, 2) + " out", out() == Math.min(i + 1, 2));
		}
		check("the first has gone", mannequins() == 2);
		server(p -> WalkingDouble.of(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().magic(), 1)));
		ctx.waitTicks(14);
		check("any blow undoes them", soon(40, () -> mannequins() == 0));
	}

	private boolean hidden() {
		return test(p -> Vanish.is(p) && p.getAttachedOrElse(McuAttachments.STEALTH, false));
	}

	private void vanish() {
		ready();
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		hunter(60.5, -9.5);
		tap(Keys.UTILITY, 6);
		check("vanished", hidden());
		shot("p06_vanish");
		ctx.waitTicks(4);
		check("whoever was after one is after nobody", soon(40, () -> test(p -> husks(p).stream().allMatch(h -> h.getTarget() == null))));
		ctx.waitTicks(70); // on purpose: they must not find one
		check("nor finds one again", hidden() && test(p -> husks(p).stream().allMatch(h -> h.getTarget() == null)));
		ctx.waitTicks(28);
		check("seen again after a while", soon(40, () -> test(p -> !Vanish.is(p) && !p.getAttachedOrElse(McuAttachments.STEALTH, false))));
		dummy(-3.5, 0);
		view(CameraType.FIRST_PERSON, 180, 3);
		ready();
		tap(Keys.UTILITY, 5);
		check("vanished again", hidden());
		tap(Keys.PRIMARY, 3);
		check("a bolt shows one", !hidden() && test(p -> !p.getAttachedOrElse(McuAttachments.STEALTH, false)));
	}

	// ------------------------------------------------------------------------------------------------ the daggers

	private float thrown(int yaw, String shot) {
		dummy(-6.5, yaw);
		view(CameraType.FIRST_PERSON, 180, 0);
		float before = life();
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		for (int i = 0; i < 20 && life() == before; i++) ctx.waitTick();
		ctx.waitTicks(2);
		if (shot != null) shot(shot);
		ctx.waitTicks(20);
		return before - life();
	}

	private void daggers() {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.LOKI_DAGGER)));
		float front = thrown(0, null), back = thrown(180, "p07_dagger_returns");
		check("half as much again in the back (" + front + ", " + back + ")", front > 0 && Math.abs(back / front - LokiPathRules.BACK) < 0.03);
		check("no wear", test(p -> p.getMainHandItem().is(StoryItems.LOKI_DAGGER) && p.getMainHandItem().getDamageValue() == 0));
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE));
		ctx.waitTicks(4);
		float plain = thrown(180, null);
		check("without the path, a dagger as before (" + plain + ")", Math.abs(plain - front) < 0.1 && test(p -> p.getMainHandItem().getDamageValue() == 1));
		server(p -> HeroPowers.grantPath(p, LokiPath.PATH));
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------------------------------------ nothing stays

	private void nothingLeft() {
		learnTheTrunk();
		view(CameraType.FIRST_PERSON, 180, 0);
		ready();
		tap(Keys.SECONDARY, 5);
		tap(Keys.UTILITY, 5);
		check("one double, and one hidden", out() == 1 && hidden());
		command("execute in minecraft:the_nether run tp @a 0.5 200 0.5");
		ctx.waitTicks(20);
		check("in another world, neither", soon(40, () -> mannequins() == 0 && !hidden() && test(p -> !p.getAttachedOrElse(McuAttachments.STEALTH, false))));
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(20);
		ready();
		tap(Keys.SECONDARY, 5);
		tap(Keys.UTILITY, 5);
		check("again", out() == 1 && hidden());
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1_000_000));
		ctx.waitTicks(6);
		check("dead, neither", soon(40, () -> mannequins() == 0));
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(20);
		check("nor hidden once back", soon(40, () -> !hidden() && test(p -> !p.getAttachedOrElse(McuAttachments.STEALTH, false))));
		learnTheTrunk();
		view(CameraType.FIRST_PERSON, 180, 0);
		ready();
		tap(Keys.SECONDARY, 5);
		tap(Keys.UTILITY, 5);
		check("and once more before leaving", out() == 1 && hidden());
		// Somebody who beat him before there was anything to read.
		server(p -> {
			p.getInventory().clearContent();
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
			p.setAttached(McuAttachments.STORY, new StoryProgress(Map.of("defeat:mcu:loki", 1), Set.of(), Map.of(), false));
		});
	}

	private void again() {
		ctx.waitTicks(20);
		check("no save keeps a double", soon(40, () -> mannequins() == 0));
		check("nor hides anybody", test(p -> !Vanish.is(p)) && within(40, p -> !p.getAttachedOrElse(McuAttachments.STEALTH, false)));
		check("whoever had beaten him finds the grimoire", carried(LokiModule.GRIMOIRE) == 1);
		check("once", test(p -> com.mcumod.phases.story.Stories.progress(p).deed("given:mcu:loki_grimoire") == 1));
	}
}
