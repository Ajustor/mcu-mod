package com.mcumod.gametest;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.falcon.FalconFlight;
import com.mcumod.phases.falcon.FalconItems;
import com.mcumod.phases.falcon.FalconPlans;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.CaptainRogers;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.StoryEntities;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Captain America in an outpost, and the wings he asks for, from the first word to the last. */
final class RogersScenes extends HydraFights {

	private static final int BASE = 200, DAYS = 72100;

	private RogersScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, RogersScenes::new, RogersScenes::wings, RogersScenes::again);
	}

	private void wings() {
		command("gamerule send_command_feedback false");
		command("gamemode survival @a");
		server(p -> p.getInventory().clearContent());
		ground(0, 0, 40);
		put(0.5, high, 16.5);
		command("place feature mcu:shield_outpost 0 " + high + " 0");
		check("Fury is there", within(120, p -> all(p.level(), StoryEntities.NICK_FURY).size() == 1));
		away();
		ctx.waitTicks(80); // on purpose: nobody may come
		check("nobody else, for whoever has yet to beat the Red Skull", count(StoryEntities.CAPTAIN_ROGERS) == 0);
		for (String mission : new String[]{"contact", "signal", "scepter", "laboratory", "fortress"}) finish("mcu:hydra/" + mission);
		check("then Captain America comes, out of sight", within(200, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1));
		check("he has a place of his own", test(p -> p.level().noCollision(cap(p)) && cap(p).getMainHandItem().is(Phase1Items.VIBRANIUM_SHIELD)));
		check("his mission is in the journal", open("wings/plans"));
		beside();
		settle();
		shot("a_captain_america");
		word();
		check("he asks for the plans", goalOf("wings/plans") == 1);
		ctx.waitTicks(20);
		shot("aa_what_he_says");
		check("nobody he fights for can hurt him", test(p -> !cap(p).hurtServer(p.level(), p.damageSources().playerAttack(p), 50) && cap(p).getHealth() == cap(p).getMaxHealth()));
		tap(Keys.JOURNAL, 8);
		shot("ab_journal");
		tap(Keys.JOURNAL, 6);

		base();
		flight();
		defends();
	}

	/** One they have been to, and emptied. */
	private void base() {
		command("gamemode creative @a");
		build("hydra_base", BASE);
		Bunker base = bunker(BASE);
		// As they left it: its chest open, with what they did not want.
		server(p -> {
			RandomizableContainerBlockEntity chest = chest(p, base);
			chest.unpackLootTable(p);
			chest.clearContent();
			chest.setItem(0, new ItemStack(Items.STICK));
		});
		Vec3 gate = base.at(0, 0, 20);
		put(gate.x, gate.y, gate.z);
		check("the plans are in the chest, emptied as it was", within(100, p -> chest(p, base).hasAnyMatching(one -> one.is(FalconItems.PLANS)) && chest(p, base).getItem(0).is(Items.STICK)));
		check("and its men are there", within(100, p -> !p.level().getEntitiesOfClass(HydraAgent.class, new AABB(p.blockPosition()).inflate(60)).isEmpty()));
		server(p -> chest(p, base).clearContent());
		ctx.waitTicks(60); // on purpose: nothing more may come
		check("once only", test(p -> chest(p, base).isEmpty()));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FalconItems.PLANS)));
		check("with the plans, back to him", until(60, () -> goalOf("wings/plans") == 2));
		command("kill @e[type=!player,x=" + BASE + ",y=" + high + ",z=0,distance=..80]");
	}

	private static RandomizableContainerBlockEntity chest(ServerPlayer p, Bunker base) {
		return (RandomizableContainerBlockEntity) p.level().getBlockEntity(base.chest());
	}

	private void flight() {
		command("gamemode survival @a");
		put(0.5, high, 16.5);
		check("he waited", within(100, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1));
		word();
		check("the first is done", test(p -> Stories.progress(p).isDone("mcu:wings/plans")));
		check("the next one waits", goalOf("wings/flight") == 0);
		tap(Keys.USE, 6);
		server(p -> {
			p.getInventory().clearContent();
			p.setAttached(FalconPlans.KNOWN, true);
			Gear.set(p, GearSlot.BACK, new ItemStack(FalconItems.WINGS));
		});
		check("worn, the wings count as made", until(60, () -> goalOf("wings/flight") == 1));
		put(0.5, high, 16.5);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(-30);
		});
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		ctx.waitTicks(4); // on purpose: between two jumps
		ctx.getInput().holdKeyFor(o -> o.keyJump, 2);
		ctx.getInput().holdKey(o -> o.keySprint);
		check("in the air", until(20, () -> test(FalconFlight::glides)));
		until(80, () -> test(p -> p.getY() > high + 40));
		ctx.runOnClient(mc -> mc.player.setXRot(0));
		check("a thousand blocks, and he wants to hear of it", until(900, () -> goalOf("wings/flight") == 2));
		ctx.getInput().releaseKey(o -> o.keySprint);
		put(0.5, high, 16.5);
		check("he is still there", within(100, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1));
		word();
		check("the second is done", test(p -> Stories.progress(p).isDone("mcu:wings/flight")));
		check("and paid for", has(Phase1Items.VIBRANIUM_INGOT));
		server(p -> Gear.set(p, GearSlot.BACK, ItemStack.EMPTY));
	}

	private void defends() {
		put(6.5, high, 14.5);
		command("effect give @a minecraft:resistance infinite 4 true");
		command("kill @e[type=mcu:shield_agent]");
		command("summon mcu:hydra_heavy 0.5 " + high + " 13.5 {NoAI:1b}");
		check("an enemy comes: his shield flies", within(200, p -> cap(p).getMainHandItem().isEmpty()));
		ctx.waitTick();
		shot("b_he_throws_it");
		check("and is back in his hand", within(100, p -> cap(p).getMainHandItem().is(Phase1Items.VIBRANIUM_SHIELD)));
		check("whoever attacks the place falls", within(900, p -> all(p.level(), StoryEntities.HYDRA_HEAVY).isEmpty()));
		check("and he goes back where he stood", within(300, p -> cap(p).position().distanceTo(Vec3.atBottomCenterOf(cap(p).getHomePosition())) < 2));

		command("execute as @a run mcu side hydra");
		word();
		check("those of HYDRA are told to go", within(20, p -> cap(p) != null) && test(p -> !Stories.progress(p).isDone("mcu:wings_orders/plans")));
		shot("c_not_for_hydra");
		command("kill @e[type=item]");
		server(p -> {
			CaptainRogers cap = cap(p);
			cap.setHealth(1);
			cap.hurtServer(p.level(), p.damageSources().playerAttack(p), 50);
		});
		check("beaten, he falls back", within(20, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).isEmpty()));
		check("and leaves nothing", test(p -> p.level().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(40)).isEmpty()));
		command("execute as @a run mcu side free");
		away();
		ctx.waitTicks(80); // on purpose: nobody may come
		check("not back at once", count(StoryEntities.CAPTAIN_ROGERS) == 0);
		sp.getServer().runOnServer(s -> ((ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + DAYS));
		check("but a few days later", within(200, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1));
	}

	/** The world loaded again. */
	private void again() {
		check("he is still there, alone of his kind, with his shield", within(200, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1 && cap(p).getMainHandItem().is(Phase1Items.VIBRANIUM_SHIELD)));
	}

	// ------------------------------------------------------------------------------------------------ tools

	private CaptainRogers cap(ServerPlayer p) {
		return all(p.level(), StoryEntities.CAPTAIN_ROGERS).stream().findFirst().orElse(null);
	}

	private void finish(String mission) {
		server(p -> p.setAttached(McuAttachments.STORY, p.getAttachedOrElse(McuAttachments.STORY, com.mcumod.phases.story.StoryProgress.NEW).finish(mission)));
	}

	private boolean open(String mission) {
		return test(p -> Stories.of(p.registryAccess()).open(Stories.progress(p)).stream().anyMatch(one -> one.id().equals("mcu:" + mission)));
	}

	/** Which goal of it is next; -1 when none is, or nobody asks for it. */
	private int goalOf(String mission) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var story = Stories.of(p.registryAccess());
			var progress = Stories.progress(p);
			return story.open(progress).stream().filter(one -> one.id().equals("mcu:" + mission)).findFirst().map(one -> story.current(progress, one)).orElse(-1);
		});
	}

	/** In front of the outpost, looking at something else. */
	private void away() {
		put(0.5, high, 16.5);
		face(new Vec3(0.5, high + 1.6, 60));
	}

	private void beside() {
		server(p -> {
			CaptainRogers cap = cap(p);
			p.teleportTo(cap.getX(), cap.getY(), cap.getZ() + 2.3);
		});
		ctx.waitTicks(4);
		face(sp.getServer().computeOnServer(s -> cap(s.getPlayerList().getPlayers().getFirst()).getEyePosition()));
	}

	private void word() {
		beside();
		use();
		ctx.waitTicks(6);
	}
}
