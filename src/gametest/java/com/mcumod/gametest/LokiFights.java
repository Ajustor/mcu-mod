package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.LogScreen;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.invasion.InvasionBlocks;
import com.mcumod.phases.invasion.InvasionModule;
import com.mcumod.phases.invasion.InvasionState;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.invasion.entity.Invader;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.Loki;
import com.mcumod.phases.story.entity.LokiDouble;
import com.mcumod.phases.story.entity.LokiRules;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.Illusion;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The second act: its missions from end to end, Loki and his doubles, his places on foot, what one takes from him, and saving. */
final class LokiFights extends HydraFights {

	private static final int PEGASUS = 200, TOWER = 300;
	/** Where one stands on the terrace. */
	private final int top = high + Post.TERRACE;

	private LokiFights(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void loki(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "boss" -> twice(ctx, LokiFights::new, LokiFights::fight, LokiFights::fightAgain);
			case "walk" -> twice(ctx, LokiFights::new, LokiFights::ways, null);
			case "gear" -> twice(ctx, LokiFights::new, LokiFights::gear, LokiFights::gearAgain);
			case "world" -> landscape(ctx);
			case "path" -> LokiPathScenes.play(ctx);
			default -> twice(ctx, LokiFights::new, LokiFights::act, LokiFights::actAgain);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private Loki loki(ServerPlayer p) {
		return all(p.level(), StoryEntities.LOKI).stream().findFirst().orElse(null);
	}

	private int doubles() {
		return count(StoryEntities.LOKI_DOUBLE);
	}

	/** As a save of 1.5 has it after the first act: nothing of the second is known to it. */
	private void actOneDone() {
		server(p -> p.setAttached(McuAttachments.STORY, new StoryProgress(Map.of("reach:mcu:shield_outpost", 1, "defeat:#mcu:hydra", 19, "defeat:mcu:red_skull", 1, "obtain:#mcu:loki_scepters", 1),
				Set.of("mcu:hydra/contact", "mcu:hydra/signal", "mcu:hydra/scepter", "mcu:hydra/laboratory", "mcu:hydra/fortress"), Map.of(), false)));
		ctx.waitTicks(25);
	}

	private boolean over(String mission) {
		return test(p -> Stories.progress(p).isDone("mcu:loki/" + mission));
	}

	private int deed(String deed) {
		return sp.getServer().computeOnServer(s -> Stories.progress(s.getPlayerList().getPlayers().getFirst()).deed(deed));
	}

	private boolean invaded() {
		return sp.getServer().computeOnServer(s -> Invasions.isActive(s.overworld()));
	}

	private BlockPos tower(BlockPos at) {
		return new BlockPos(TOWER, high, 0).offset(at);
	}

	/** Runs in front of a machine and uses it. */
	private void operate(BlockPos at, double dx, double dy, double dz) {
		put(at.getX() + 0.5 + dx, at.getY() + dy, at.getZ() + 0.5 + dz);
		face(Vec3.atCenterOf(at));
		use();
	}

	// ------------------------------------------------------------------------------------------------ the act

	private void act() {
		ground(0, 0, 60);
		put(0.5, high, 40.5);
		actOneDone();
		check("whoever finished the first act has the second (" + goal() + ")", goal().equals("pegasus#0"));
		tap(Keys.JOURNAL, 8);
		shot("a01_journal");
		tap(Keys.JOURNAL, 6);
		pegasus();
		theTower();
		invasion();
	}

	private void pegasus() {
		build("pegasus", PEGASUS);
		arm();
		put(PEGASUS + 0.5, high, 24.5);
		face(new Vec3(PEGASUS + 0.5, high + 3, 0));
		settle();
		shot("a02_pegasus");
		command("gamemode survival @a");
		check("five agents under his spell (" + count(StoryEntities.ENTHRALLED_AGENT) + ")", within(100, p -> all(p.level(), StoryEntities.ENTHRALLED_AGENT).size() == 5));
		check("each has room to stand", test(p -> all(p.level(), StoryEntities.ENTHRALLED_AGENT).stream().allMatch(e -> p.level().noCollision(e, e.getBoundingBox().deflate(0.05)))));
		check("Pegasus is found (" + goal() + ")", within(60, p -> Stories.progress(p).deed("reach:mcu:pegasus") == 1));
		ctx.waitTicks(5);
		// One of them, closely.
		server(p -> all(p.level(), StoryEntities.ENTHRALLED_AGENT).stream().filter(e -> e.getY() > high - 2).skip(1).forEach(Entity::discard));
		check("he comes round in one blow too many", within(200, p -> {
			var one = all(p.level(), StoryEntities.ENTHRALLED_AGENT).stream().filter(e -> e.getY() > high - 2).findFirst().orElse(null);
			if (one != null && one.action() != Trooper.DAZED) one.hurtServer(p.level(), p.damageSources().playerAttack(p), 40);
			return one != null && one.action() == Trooper.DAZED;
		}));
		check("which counts (" + deed("use:mcu:freed_agent") + ")", deed("use:mcu:freed_agent") == 1);
		Vec3 his = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var one = all(s.overworld(), StoryEntities.ENTHRALLED_AGENT).stream().filter(e -> e.getY() > high - 2).findFirst().orElseThrow();
			Vec3 beside = com.mcumod.phases.story.world.Garrison.spot(s.overworld(), one.position(), 2, 3, 40);
			if (beside != null) p.teleportTo(beside.x, beside.y, beside.z);
			return one.getEyePosition();
		});
		face(his);
		shot("a03_dazed");
		check("then he is one of ours again", within(80, p -> all(p.level(), StoryEntities.SHIELD_AGENT).size() == 1));
		ctx.waitTicks(6);
		shot("a04_freed");
		check("nobody died of it", test(p -> Stories.progress(p).deed("defeat:mcu:enthralled_agent") == 0));
		check("those below too", slay(StoryEntities.ENTHRALLED_AGENT, 200));
		check("four at least were asked for (" + deed("use:mcu:freed_agent") + ", " + goal() + ")", deed("use:mcu:freed_agent") >= 4 && goal().equals("pegasus#2"));

		BlockPos log = new BlockPos(PEGASUS, high, 0).offset(Post.PEGASUS.at);
		put(PEGASUS + 0.5, high - 13, 3.5);
		face(Vec3.atCenterOf(log).add(0, 1, 0));
		settle();
		shot("a05_laboratory");
		// Those who were freed walk about, and one of them may stand between the player and the log.
		server(p -> all(p.level(), StoryEntities.SHIELD_AGENT).forEach(Entity::discard));
		operate(log, 0, 0, 2);
		ctx.waitTicks(10);
		check("the log opens", soon(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof LogScreen)));
		shot("a06_log");
		tap(InputConstants.KEY_ESCAPE, 6);
		check("and was asked for (" + goal() + ")", goal().equals("pegasus#3"));
		check("somebody was waiting for its reader", doubles() == 1);
		face(sp.getServer().computeOnServer(s -> all(s.overworld(), StoryEntities.LOKI_DOUBLE).stream().findFirst().map(Entity::getEyePosition).orElse(Vec3.ZERO)));
		ctx.waitTicks(150);
		shot("a07_vision");
		check("and leaves when he has spoken", within(300, p -> all(p.level(), StoryEntities.LOKI_DOUBLE).isEmpty()));
		check("a vision is no victory", deed("defeat:mcu:loki") == 0);
		int cells = carried(StoryItems.TESSERACT_CELL), ingots = carried(Phase1Items.VIBRANIUM_INGOT);
		handIn(PEGASUS, "a08_report");
		check("the first mission ends", over("pegasus"));
		check("with its rewards", carried(StoryItems.TESSERACT_CELL) == cells + 6 && carried(Phase1Items.VIBRANIUM_INGOT) == ingots + 2);
		check("next: the tower (" + goal() + ")", goal().equals("tower#0"));
	}

	private void theTower() {
		build("glass_tower", TOWER);
		arm();
		put(TOWER + 3.5, high, 24.5);
		command("gamemode survival @a");
		check("six agents hold the tower (" + count(StoryEntities.ENTHRALLED_AGENT) + ")", within(100, p -> all(p.level(), StoryEntities.ENTHRALLED_AGENT).size() == 6));
		check("each has room to stand", test(p -> all(p.level(), StoryEntities.ENTHRALLED_AGENT).stream().allMatch(e -> p.level().noCollision(e, e.getBoundingBox().deflate(0.05)))));
		check("the tower is found (" + goal() + ")", within(60, p -> Stories.progress(p).deed("reach:mcu:glass_tower") == 1));
		check("no Loki while one is at its foot", test(p -> loki(p) == null));
		operate(tower(Post.GLASS_TOWER.at), 0, 0, 2);
		ctx.waitTicks(4); // on purpose: a console answers at once
		check("his console opens nothing before he is beaten", !invaded());
		put(TOWER + 0.5, top, 4.5);
		check("he comes when one is on the terrace", within(60, p -> loki(p) != null));
		check("and falls", slay(StoryEntities.LOKI, 260));
		ctx.waitTicks(10);
		check("the second mission ends there and then", soon(60, () -> over("tower")));
		check("his helmet and two daggers", within(40, p -> p.getInventory().countItem(Illusion.helmet()) == 1 && p.getInventory().countItem(StoryItems.LOKI_DAGGER) == 2));
		check("no double outlives him", doubles() == 0);
		check("the machine starts", within(120, p -> Invasions.isActive(p.level())));
		check("next: the invasion (" + goal() + ")", goal().equals("invasion#0"));
		shot("a10_after_the_fight");
	}

	private InvasionState state() {
		return sp.getServer().computeOnServer(s -> s.overworld().getAttached(InvasionModule.INVASION));
	}

	/** Strikes down whoever comes, up to that wave; the last one until nobody more is to come. */
	private boolean holdOut(int wave) {
		for (int i = 0; i < 500; i++) {
			InvasionState now = state();
			if (now == null) return false;
			if (now.wave() >= wave && (wave < 4 || now.toCome().size() == 0)) return true;
			if (now.toCome().size() == 0) strikeAll();
			ctx.waitTicks(10);
		}
		return false;
	}

	private void strikeAll() {
		server(p -> {
			for (Mob one : p.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class), Invader::isOne)) {
				one.damageCooldownTime = 0;
				one.hurtServer(p.level(), p.damageSources().playerAttack(p), 5000);
			}
		});
	}

	private void giveUp() {
		sp.getServer().runOnServer(s -> Invasions.stop(s.overworld()));
		check("the hole shuts", within(400, p -> !Invasions.isActive(p.level())));
	}

	private void invasion() {
		check("nobody calls an army of their own before the end of the act", test(p -> !Invasions.mayCall(p) && !Invasions.hasFinished(p)));
		put(TOWER + 0.5, top, 4.5);
		command("effect give @a minecraft:resistance infinite 4 true");
		check("the second wave", holdOut(2));
		ctx.waitTicks(80);
		// To die in the middle of it, far from where one wakes up.
		int fallen = deed("defeat:#mcu:chitauri"), wave = state().wave();
		command("gamerule immediate_respawn true");
		command("gamerule keep_inventory true");
		command("effect clear @a");
		command("kill @a");
		check("one wakes up elsewhere", within(200, p -> p.isAlive() && p.getX() < TOWER - 160));
		ctx.waitTicks(60); // on purpose: long enough for it to go on without anybody
		check("the invasion waits (" + state() + ")", invaded() && state().wave() == wave);
		check("what was done stays done", deed("defeat:#mcu:chitauri") >= fallen && fallen > 0 && over("tower"));
		check("the machine still burns", test(p -> !p.level().isLoaded(tower(Post.DEVICE)) || p.level().getBlockState(tower(Post.DEVICE)).getValue(com.mcumod.phases.invasion.PortalDeviceBlock.ACTIVE)));
		put(TOWER + 0.5, top, 4.5);
		settle();
		command("effect give @a minecraft:resistance infinite 4 true");
		check("it goes on for whoever comes back", holdOut(3));
		check("to the last wave", holdOut(4));
		command("gamemode spectator @a");
		put(TOWER + 28.5, high + 30, 40.5);
		face(new Vec3(TOWER, high + 78, 0));
		ctx.waitTicks(30);
		shot("a10b_the_tower_and_the_hole");
		put(TOWER + 0.5, top, 4.5);
		command("gamemode survival @a");
		check("the big one falls", within(400, p -> {
			if (p.tickCount % 10 == 0) for (Mob one : p.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class), Invader::isOne)) one.hurtServer(p.level(), p.damageSources().playerAttack(p), 5000);
			return Stories.progress(p).deed("defeat:mcu:leviathan") > 0;
		}));
		ctx.waitTicks(25);
		soon(60, () -> goal().equals("invasion#2"));
		check("fifteen fallen, and a big one (" + goal() + ")", goal().equals("invasion#2"));

		// Everything goes wrong: the scepter is lost, the invasion given up, the machine gone.
		server(p -> {
			p.getInventory().clearContent();
			p.getInventory().setItem(8, new ItemStack(StoryItems.FURY_PAGER));
		});
		command("kill @e[type=item]");
		giveUp();
		server(p -> p.level().setBlockAndUpdate(tower(Post.DEVICE), Blocks.AIR.defaultBlockState()));
		handIn(TOWER, "a11_lost_scepter");
		check("Fury finds the scepter again", carried(Phase2Items.LOKI_SCEPTER) + carried(Phase2Items.SCEPTER_EMPTY) == 1);
		server(p -> p.getInventory().clearContent());
		server(p -> p.getInventory().setItem(8, new ItemStack(StoryItems.FURY_PAGER)));
		server(p -> Stories.lend(p, net.minecraft.network.chat.Component.literal("Fury")));
		check("but not twice in a day", carried(Phase2Items.LOKI_SCEPTER) + carried(Phase2Items.SCEPTER_EMPTY) == 0);
		operate(tower(Post.GLASS_TOWER.at), 0, 0, 2);
		ctx.waitTicks(4);
		check("the console starts it again", soon(20, this::invaded));
		check("with a machine in its place", test(p -> p.level().getBlockState(tower(Post.DEVICE)).is(InvasionBlocks.PORTAL_DEVICE)));
		ctx.waitTicks(40); // on purpose: he comes sooner than that to whoever he waits for
		check("Loki stays down", test(p -> loki(p) == null));
		put(TOWER + 0.5, top, 4.5);
		check("all of it again", holdOut(4));
		command("effect clear @a");
		server(p -> {
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.SCEPTER_EMPTY));
		});
		operate(tower(Post.DEVICE), 0, -1, 2.6);
		ctx.waitTicks(6);
		soon(60, () -> goal().equals("invasion#3"));
		check("the scepter closes it (" + goal() + ")", goal().equals("invasion#3"));
		check("and the hole is gone", within(400, p -> !Invasions.isActive(p.level())));
		check("nobody of them is left", within(300, p -> p.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class), Invader::isOne).isEmpty()));
		handIn(TOWER, "a12_the_end_of_act_two");
		check("the third mission ends", over("invasion"));
		check("now one may call an army, and meet one", test(p -> Invasions.mayCall(p) && Invasions.hasFinished(p)));
		check("with its rewards", carried(Phase1Items.VIBRANIUM_INGOT) >= 8 && carried(Items.ENCHANTED_GOLDEN_APPLE) == 1);
		check("the next act begins (" + goal() + ")", goal().equals("wakanda#0"));
		operate(tower(Post.GLASS_TOWER.at), 0, 0, 2);
		ctx.waitTicks(4); // on purpose: a console answers at once
		check("and the console stays cold", !invaded());
		// Somebody took the machine for themselves.
		for (boolean first : new boolean[]{true, false}) {
			server(p -> p.level().setBlockAndUpdate(tower(Post.DEVICE), Blocks.AIR.defaultBlockState()));
			operate(tower(Post.GLASS_TOWER.at), 0, 0, 2);
			ctx.waitTicks(4); // on purpose: a console answers at once: with a machine once, with nothing afterwards
			check(first ? "it has one spare machine" : "and no more than one", test(p -> p.level().getBlockState(tower(Post.DEVICE)).is(InvasionBlocks.PORTAL_DEVICE)) == first && !invaded());
		}
		tap(Keys.JOURNAL, 8);
		shot("a13_journal_all_done");
		tap(Keys.JOURNAL, 6);
	}

	private void actAgain() {
		ctx.waitTicks(30);
		soon(100, () -> goal().equals("wakanda#0"));
		check("read again: the act is over (" + goal() + ")", over("pegasus") && over("tower") && over("invasion") && goal().equals("wakanda#0"));
		put(TOWER + 0.5, top, 4.5);
		check("Loki does not come back for his victor", !within(80, p -> loki(p) != null));
		// Pegasus, for somebody who was there and freed too few.
		server(p -> p.setAttached(McuAttachments.STORY, new StoryProgress(Map.of("reach:mcu:pegasus", 1, "use:mcu:freed_agent", 1),
				Set.of("mcu:hydra/contact", "mcu:hydra/signal", "mcu:hydra/scepter", "mcu:hydra/laboratory", "mcu:hydra/fortress"), Map.of(), false)));
		boolean near = test(p -> p.level().areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(new BlockPos(PEGASUS, high, 0))));
		int before = atPegasus();
		check("none is left at Pegasus, seen from the tower (loaded " + near + ")", near && before == 0);
		put(PEGASUS + 0.5, high, 24.5);
		boolean back = within(1500, p -> pegasus(p) == 5);
		check("agents still to be freed are there again (" + before + ", then " + atPegasus() + ")", before == 0 && back);
	}

	/** Not those of the tower. */
	private long pegasus(ServerPlayer p) {
		return all(p.level(), StoryEntities.ENTHRALLED_AGENT).stream().filter(e -> Math.abs(e.getX() - PEGASUS) < 40).count();
	}

	private int atPegasus() {
		return sp.getServer().computeOnServer(s -> (int) pegasus(s.getPlayerList().getPlayers().getFirst()));
	}

	// ------------------------------------------------------------------------------------------------ Loki

	private void sword() {
		server(p -> {
			reset(p);
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
		});
	}

	private void fight() {
		build("glass_tower", TOWER);
		command("kill @e[type=!player]");
		sword();
		put(TOWER + 0.5, high, 30.5);
		face(new Vec3(TOWER + 0.5, high + 24, 0));
		settle();
		shot("b01_tower");
		check("the machine has open sky above it", test(p -> p.level().canSeeSky(tower(Post.DEVICE).above())));
		put(TOWER + 10.5, top + 9, 12.5);
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		face(new Vec3(TOWER - 1, top, -4));
		settle();
		shot("b02_terrace");
		command("gamemode survival @a");
		put(TOWER + 0.5, top, 5.5);
		face(new Vec3(TOWER + 0.5, top + 1.6, -5));
		check("he rises", within(60, p -> loki(p) != null));
		ctx.waitTicks(12);
		shot("b03_he_rises");
		check("nothing touches him meanwhile", test(p -> loki(p).action() != Trooper.AWAKEN || !loki(p).hurtServer(p.level(), p.damageSources().playerAttack(p), 30)));

		boolean[] seen = new boolean[15];
		float worst = suffer(seen, 1400, false);
		check("first phase: daggers " + seen[Trooper.THROW] + ", charge " + seen[Trooper.LUNGE] + ", doubles " + seen[Trooper.SPLIT], seen[Trooper.THROW] && seen[Trooper.LUNGE] && seen[Trooper.SPLIT]);
		check("no reaching for minds yet", !seen[Trooper.SWAY]);
		check("no blow takes more than half a life (" + worst + ")", worst > 1 && worst <= 11);
		tellApart();

		// Thrown down the stairs: time to come up again.
		float left = sp.getServer().computeOnServer(s -> loki(s.getPlayerList().getPlayers().getFirst()).getHealth());
		put(TOWER - 5.5, top - 6, 7.5);
		ctx.waitTicks(280); // on purpose: longer than he waits once everybody has left
		check("a while down the last stairs does not end it", test(p -> loki(p) != null && loki(p).getHealth() == left));
		put(TOWER + 0.5, top, 5.5);
		check("and it goes on", within(200, p -> loki(p).getTarget() == p));

		server(p -> {
			Loki boss = loki(p);
			boss.setHealth(boss.getMaxHealth() / 2 - 1);
		});
		check("half way, he changes", within(200, p -> loki(p) != null && loki(p).action() == Trooper.AWAKEN));
		seen = new boolean[15];
		worst = suffer(seen, 7000, true);
		check("second phase: he reaches for minds", seen[Trooper.SWAY]);
		check("still nothing deadly at once (" + worst + ")", worst <= 11);
		cover();
	}

	/** Has him among his doubles, however long that takes. */
	private boolean split() {
		return within(1200, p -> {
			p.setHealth(p.getMaxHealth());
			if (p.getY() < top - 0.5) p.teleportTo(TOWER + 0.5, top, 5.5);
			return loki(p) != null && loki(p).isSplit() && loki(p).action() == Trooper.NONE;
		});
	}

	/** Three blocks from somebody, wherever nothing is in between. */
	private void closeTo(Vec3 at) {
		Vec3 from = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			for (int i = 0; i < 16; i++) {
				Vec3 eye = at.add(Math.cos(i * Math.PI / 8) * 3.2, 1.6, Math.sin(i * Math.PI / 8) * 3.2);
				var hit = s.overworld().clip(new net.minecraft.world.level.ClipContext(at.add(0, 1.6, 0), eye, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
				if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return eye;
			}
			return at.add(0, 5, 0.1);
		});
		command("tp @a " + from.x + " " + (from.y - 1.6) + " " + from.z);
		face(at.add(0, 1.1, 0));
	}

	private void tellApart() {
		check("he hides among doubles", split());
		int many = doubles();
		check("two of them for one player (" + many + ")", many == 2);
		check("they hold the scepter in the other hand", test(p -> all(p.level(), StoryEntities.LOKI_DOUBLE).stream().allMatch(Mob::isLeftHanded) && !loki(p).isLeftHanded()));
		// From above, where shadows show.
		Vec3 middle = sp.getServer().computeOnServer(s -> loki(s.getPlayerList().getPlayers().getFirst()).position());
		command("tick freeze");
		command("gamemode spectator @a");
		command("tp @a " + (TOWER + 0.5) + " " + (top + 9) + " " + 9.5);
		face(new Vec3(TOWER + 0.5, top, 0));
		settle();
		shot("b06_who_is_who");
		closeTo(middle);
		settle();
		shot("b07_the_true_one");
		Vec3 other = sp.getServer().computeOnServer(s -> all(s.overworld(), StoryEntities.LOKI_DOUBLE).getFirst().position());
		closeTo(other);
		settle();
		shot("b08_a_double");
		put(TOWER + 0.5, top, 5.5);
		command("gamemode survival @a");
		command("tick unfreeze");
		check("still split", split());

		float before = sp.getServer().computeOnServer(s -> loki(s.getPlayerList().getPlayers().getFirst()).getHealth());
		int left = doubles();
		boolean struck = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			LokiDouble one = all(s.overworld(), StoryEntities.LOKI_DOUBLE).getFirst();
			return one.hurtServer(s.overworld(), p.damageSources().playerAttack(p), 8) && one.isRemoved();
		});
		check("a double goes at the first blow", struck && doubles() == left - 1);
		check("and he answers, with the usual warning", test(p -> loki(p).action() == Trooper.THROW && loki(p).getHealth() == before));
		ctx.waitTicks(40);
		check("among them again", soon(40, this::split));
		check("the true one feels it: they all go, and he with his breath cut", sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			Loki boss = loki(p);
			float whole = boss.getHealth();
			boolean hurt = boss.hurtServer(s.overworld(), p.damageSources().playerAttack(p), 8);
			return hurt && boss.getHealth() < whole && boss.action() == Trooper.STAGGER && !boss.isSplit();
		}));
		face(sp.getServer().computeOnServer(s -> loki(s.getPlayerList().getPlayers().getFirst()).getEyePosition()));
		ctx.waitTicks(4);
		shot("b09_staggered");
		check("no double is left", doubles() == 0);
	}

	/** Behind a pillar when the scepter rises. */
	private void cover() {
		boolean raised = within(3000, p -> {
			p.setHealth(p.getMaxHealth());
			p.removeAllEffects();
			if (p.getY() < top - 0.5) p.teleportTo(TOWER + 0.5, top, 5.5);
			return loki(p) != null && loki(p).action() == Trooper.SWAY && loki(p).actionTime() < 10;
		});
		check("he raises the scepter again", raised);
		server(p -> {
			// The far side of whichever pillar hides one from him.
			Loki boss = loki(p);
			for (int[] at : new int[][]{{-7, -5}, {6, -5}, {6, 5}}) {
				Vec3 pillar = new Vec3(TOWER + at[0] + 1, top, at[1] + 1);
				Vec3 behind = pillar.add(pillar.subtract(boss.position()).multiply(1, 0, 1).normalize().scale(1.9));
				if (!LokiRules.holds(behind.x - TOWER - 0.5, behind.z - 0.5)) continue;
				p.teleportTo(behind.x, behind.y, behind.z);
				if (!boss.hasLineOfSight(p)) return;
			}
		});
		ctx.waitTicks(3);
		check("a pillar hides one from him", soon(20, () -> test(p -> !loki(p).hasLineOfSight(p))));
		within(80, p -> loki(p).action() != Trooper.SWAY);
		check("and that is enough", test(p -> !p.hasEffect(MobEffects.WEAKNESS)));
		check("the world is closed while he hides among doubles", split() && doubles() > 0);
	}

	/** Whoever is thrown down the stairs comes up again. */
	private void stayUp() {
		server(p -> {
			if (p.getY() > top - 0.5 && !Post.isOverStairs(p.getX() - TOWER - 0.5, p.getZ() - 0.5)) return;
			McuMod.LOGGER.info("[loki] thrown to {} (alive {})", p.position(), p.isAlive());
			p.teleportTo(TOWER + 0.5, top, 5.5);
		});
	}

	/** Stands there and takes it, healed all along, until every attack was seen. Returns the worst single blow. */
	private float suffer(boolean[] seen, int ticks, boolean second) {
		float worst = 0, before = ownHealth();
		for (int i = 0; i < ticks; i++) {
			if (i % 40 == 0) {
				Vec3 at = sp.getServer().computeOnServer(s -> {
					Loki boss = loki(s.getPlayerList().getPlayers().getFirst());
					return boss == null ? null : boss.getEyePosition();
				});
				if (at == null) {
					McuMod.LOGGER.info("[loki] gone after {} ticks", i);
					return worst;
				}
				face(at);
			}
			stayUp();
			int[] now = sp.getServer().computeOnServer(s -> {
				Loki boss = loki(s.getPlayerList().getPlayers().getFirst());
				return boss == null ? new int[]{0, 0} : new int[]{boss.action(), boss.actionTime()};
			});
			if (!seen[now[0]] && now[1] > (now[0] == Trooper.SWAY ? 30 : now[0] == Trooper.LUNGE ? 1 : 12)) {
				seen[now[0]] = true;
				if (now[0] != Trooper.NONE && now[0] != Trooper.AWAKEN) shot("b" + (second ? "1" : "0") + "4_action_" + now[0]);
			}
			ctx.waitTick();
			float health = ownHealth();
			worst = Math.max(worst, before - health);
			if (health < 12) server(p -> p.setHealth(p.getMaxHealth()));
			before = ownHealth();
			if (seen[Trooper.THROW] && seen[Trooper.LUNGE] && seen[Trooper.SPLIT] && (!second || seen[Trooper.SWAY])) break;
		}
		return worst;
	}

	private void fightAgain() {
		ctx.waitTicks(20);
		check("read again: he is there, in his second phase", soon(60, () -> test(p -> loki(p) != null && loki(p).getHealth() <= loki(p).getMaxHealth() / 2)));
		check("only one of him, and no double was saved (" + doubles() + ")", count(StoryEntities.LOKI) == 1 && doubles() == 0);
		command("effect give @a minecraft:strength infinite 3 true");
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD)));
		check("he can be brought down by the sword", slay(StoryEntities.LOKI, 260));
		ctx.waitTicks(12);
		shot("b20_the_end");
		check("the story knows, before it was even asked", deed("defeat:mcu:loki") == 1);
		check("he leaves the scepter", within(60, p -> p.getInventory().countItem(Phase2Items.LOKI_SCEPTER) > 0
				|| p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p.blockPosition()).inflate(40)).stream().anyMatch(e -> e.getItem().is(Phase2Items.LOKI_SCEPTER))));
		check("the invasion starts", within(120, p -> Invasions.isActive(p.level())));
		ctx.waitTicks(60); // on purpose: he comes sooner than that to whoever he waits for
		check("he does not come back for his victor", count(StoryEntities.LOKI) == 0);
		// The one who comes after.
		giveUp();
		server(p -> {
			BlockPos console = tower(Post.GLASS_TOWER.at);
			p.level().setBlockAndUpdate(console, Blocks.AIR.defaultBlockState());
			p.level().setBlockAndUpdate(console, StoryBlocks.TRANSMITTER.defaultBlockState().setValue(com.mcumod.phases.story.world.TransmitterBlock.POST, Post.GLASS_TOWER));
		});
		put(TOWER + 0.5, top, 5.5);
		check("he does for somebody new", within(80, p -> loki(p) != null));
		put(TOWER + 0.5, high, 90.5);
		check("left alone, he goes", within(320, p -> loki(p) == null));
	}

	// ------------------------------------------------------------------------------------------------ on foot

	/** From the landing of one floor to the next, up or down: three steps, a landing, three steps. */
	private boolean flight(boolean up) {
		double first = TOWER + (up ? -6 : -3), then = TOWER + (up ? -3 : -6);
		return walk(first, 7) && walk(first, 2) && walk(then, 2) && walk(then, 7);
	}

	private boolean climbTower(boolean up) {
		for (int floor = 0; floor < 8; floor++) {
			if (!flight(up)) return false;
			// In and out of each floor on the way up.
			if (up && floor < 7 && !(walk(TOWER - 3, 7) && walk(TOWER - 0.2, 7) && walk(TOWER + 0.5, 2) && walk(TOWER - 0.2, 7) && walk(TOWER - 3, 7))) return false;
			int feet = high + (up ? floor + 1 : 7 - floor) * 6;
			if (!test(p -> Math.abs(p.getY() - feet) < 0.1)) {
				McuMod.LOGGER.info("[walk] not on the floor at {}", feet);
				return false;
			}
		}
		return true;
	}

	private void ways() {
		command("gamerule fall_damage true");
		command("difficulty peaceful"); // nobody at home: only the way counts
		int g = PEGASUS;
		passage("pegasus", g, () -> walk(g + 0.5, 9.5) && walk(g + 1.5, 0.5) && walk(g + 0.5, 9.5) && walk(g - 4.5, 10.5) && walk(g - 6.5, 10.5) && spiral(g, false)
				&& walk(g - 3.5, 7.5) && walk(g + 0.5, 6.5) && walk(g + 5.5, 0.5) && walk(g + 5.5, -9.5) && walk(g + 0.5, -10.5) && walk(g - 5.5, -9.5) && walk(g - 5.5, 0.5) && walk(g - 3.5, 7.5)
				&& spiral(g, true) && walk(g - 4.5, 10.5) && walk(g + 0.5, 9.5) && walk(g + 0.5, 20.5));
		int t = TOWER;
		passage("glass_tower", t, () -> walk(t + 3.5, 14.5) && walk(t + 3.5, 7) && walk(t - 0.2, 7) && walk(t - 3, 7) && climbTower(true)
				// The terrace, all around, and up to the machine.
				&& walk(t + 0.5, 7) && walk(t + 0.5, 2) && walk(t + 0.5, -6.5) && walk(t + 0.5, -8.6) && test(p -> p.getY() > top + 0.9) && walk(t + 0.5, -6.5) && walk(t + 4.5, -9.3) && walk(t + 0.5, 2)
				&& walk(t + 0.5, 7) && walk(t - 3, 7) && climbTower(false) && walk(t - 0.2, 7) && walk(t + 3.5, 7) && walk(t + 3.5, 20.5));
		// Nobody falls off by running into the edge.
		put(t + 0.5, top, 2.5);
		command("gamemode survival @a");
		for (double[] to : new double[][]{{14, 2.5}, {11, -11}, {0.5, 14}, {-14, -3}}) {
			put(t + 0.5, top, -2.5);
			face(new Vec3(t + to[0], top + 1.6, to[1]));
			ctx.getInput().holdKey(options -> options.keyUp);
			ctx.getInput().holdKey(options -> options.keyJump);
			ctx.waitTicks(90);
			ctx.getInput().releaseKey(options -> options.keyJump);
			ctx.getInput().releaseKey(options -> options.keyUp);
			ctx.waitTicks(15); // on purpose: whoever went over the edge would be lower by then
			check("the edge holds towards " + to[0] + " " + to[1], test(p -> p.getY() >= top - 0.1));
		}
	}

	/** In a real landscape: each is found, reached, and stands under an open sky. */
	private static void landscape(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed("story")).create()) {
			sp.getConnection().waitForChunksRender();
			LokiFights scenes = new LokiFights(ctx, sp, 100);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule advance_time false", "difficulty peaceful", "gamemode creative @a"}) scenes.command(command);
			scenes.actOneDone();
			for (Post post : new Post[]{Post.PEGASUS, Post.GLASS_TOWER}) {
				String id = post.structure();
				boolean found = scenes.within(200, p -> Stories.progress(p).places().containsKey(id));
				scenes.check(id + " is located", found);
				if (!found) break;
				int[] at = sp.getServer().computeOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					var where = Stories.progress(p).places().get(id);
					s.overworld().getChunk(where.x() >> 4, where.z() >> 4);
					int top = s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, where.x(), where.z());
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					p.teleportTo(where.x() + 0.5, top + 14, where.z() + (post == Post.PEGASUS ? 32.5 : 52.5));
					return new int[]{where.x(), top, where.z()};
				});
				ctx.waitTicks(20);
				scenes.face(new Vec3(at[0], at[1] - (post == Post.PEGASUS ? 0 : 24), at[2]));
				scenes.settle();
				ctx.waitTicks(20);
				scenes.shot("w_" + post.getSerializedName());
				BlockPos console = sp.getServer().computeOnServer(s -> BlockPos.betweenClosedStream(at[0] - 24, at[1] - 40, at[2] - 24, at[0] + 24, at[1] + 10, at[2] + 24)
						.filter(pos -> s.overworld().getBlockState(pos).is(StoryBlocks.TRANSMITTER)).map(BlockPos::immutable).findFirst().orElse(null));
				scenes.check(id + " stands where it was announced", console != null);
				if (console == null) break;
				BlockPos origin = console.subtract(post.at);
				if (post == Post.GLASS_TOWER) {
					scenes.check("the machine has open sky above it", scenes.test(p -> p.level().getBlockState(origin.offset(Post.DEVICE)).is(InvasionBlocks.PORTAL_DEVICE) && p.level().canSeeSky(origin.offset(Post.DEVICE).above())));
					scenes.check("and room above (" + (320 - origin.getY() - Post.TERRACE) + ")", 320 - origin.getY() - Post.TERRACE > 50);
				}
				scenes.command("tp @a " + origin.getX() + " " + (origin.getY() + 2) + " " + (origin.getZ() + 18));
				scenes.check(id + " is reached", scenes.within(80, p -> Stories.progress(p).deed("reach:" + id) > 0));
				ctx.waitTicks(20);
				scenes.face(new Vec3(origin.getX() + 0.5, origin.getY() + 4, origin.getZ()));
				scenes.settle();
				scenes.shot("w_" + post.getSerializedName() + "_near");
				scenes.command("execute as @a run mcu story skip mcu:loki/" + (post == Post.PEGASUS ? "pegasus" : "tower"));
			}
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ what one takes from him

	private List<? extends Mannequin> shadows(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.MANNEQUIN, Entity::isAlive);
	}

	private void gear() {
		clear();
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Illusion.helmet())));
		ctx.runOnClient(mc -> mc.options.fov().set(40));
		ctx.waitTicks(15);
		shot("g01_helmet");
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			Gear.set(p, GearSlot.FACE, new ItemStack(Illusion.helmet()));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.LOKI_DAGGER));
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(StoryItems.LOKI_DAGGER));
		});
		ctx.waitTicks(15);
		check("worn in the hero equipment, it shows", soon(60, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.HORNED, false))));
		shot("g02_in_the_equipment");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(5);
		shot("g03_from_behind");
		ctx.runOnClient(mc -> mc.options.fov().set(70));

		// The double, and somebody to fool.
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		command("summon minecraft:husk 60.5 " + y + " -7.5");
		check("a husk is after the player", within(60, p -> p.level().getEntities(EntityTypes.HUSK, e -> true).stream().anyMatch(h -> h.getTarget() == p)));
		int daggers = carried(StoryItems.LOKI_DAGGER);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		check("a double stands there", test(p -> shadows(p).size() == 1));
		check("and one is hidden", test(p -> p.getAttachedOrElse(McuAttachments.STEALTH, false)));
		check("the husk goes for the double", within(30, p -> p.level().getEntities(EntityTypes.HUSK, e -> true).stream().allMatch(h -> h.getTarget() instanceof Mannequin)));
		put(63.5, y, 4.5);
		face(new Vec3(60.5, y + 1, 0));
		shot("g04_the_double");
		check("which goes at the first blow", within(120, p -> shadows(p).isEmpty()));
		check("and leaves nothing behind", carried(StoryItems.LOKI_DAGGER) == daggers && test(p -> p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p.blockPosition()).inflate(20)).isEmpty()));
		check("one is seen again after a while", within(140, p -> !p.getAttachedOrElse(McuAttachments.STEALTH, false)));
		check("not at once a second time", test(p -> shadows(p).isEmpty()));

		// The dagger.
		clear();
		server(p -> Gear.set(p, GearSlot.FACE, ItemStack.EMPTY));
		view(CameraType.FIRST_PERSON, 180, 0);
		target(-6.5);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.LOKI_DAGGER)));
		ctx.waitTicks(8);
		shot("g05_in_hand");
		float whole = health();
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		shot("g06_thrown");
		ctx.waitTicks(12);
		soon(40, () -> health() < whole);
		check("its image flies and hits (" + (whole - health()) + ")", health() < whole);
		check("the dagger never left the hand, only worn", test(p -> p.getMainHandItem().is(StoryItems.LOKI_DAGGER) && p.getMainHandItem().getDamageValue() == 1));

		// Him, and his agents, side by side.
		clear();
		clearTargets();
		command("gamemode creative @a");
		server(p -> {
			Trooper[] all = {new Loki(StoryEntities.LOKI, p.level()), new LokiDouble(StoryEntities.LOKI_DOUBLE, p.level()), StoryEntities.ENTHRALLED_AGENT.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND)};
			int i = 0;
			for (Trooper one : all) {
				one.snapTo(59 + i++ * 1.8, y, -3.5, 0, 0);
				one.setNoAi(true);
				p.level().addFreshEntity(one);
			}
		});
		command("tp @a 60.8 " + (y + 0.4) + " -0.2 180 8");
		ctx.waitTicks(20);
		shot("g07_him_his_double_an_agent");
		command("tp @a 58.4 " + y + " -6.4 -30 5");
		ctx.waitTicks(10);
		shot("g08_from_behind");
		command("kill @e[type=!player]");

		// One more double, left standing when the world is closed.
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Illusion.helmet()));
			fill(p);
		});
		ctx.waitTicks(410); // its rest
		server(this::fill);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 3);
		check("a last double", test(p -> shadows(p).size() == 1));
	}

	private void gearAgain() {
		ctx.waitTicks(20); // on purpose: what was saved would be there by then
		check("no save keeps a double (" + test(p -> shadows(p).isEmpty()) + ")", test(p -> shadows(p).isEmpty()));
		check("nor stays anybody hidden", within(40, p -> !p.getAttachedOrElse(McuAttachments.STEALTH, false)));
		check("the helmet is still there", test(p -> p.getItemBySlot(EquipmentSlot.HEAD).is(Illusion.helmet())));
	}
}
