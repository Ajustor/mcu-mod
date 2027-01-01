package com.mcumod.gametest;

import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.side.Vows;
import com.mcumod.phases.skull.FlawedSerum;
import com.mcumod.phases.skull.SkullModule;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Baron;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlock;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Those who give HYDRA's orders, each at his place, and the four missions one has from them. */
final class HostScenes extends HydraFights {

	private static final int BASE = 200, LABORATORY = 300, FORTRESS = 400, OUTPOST = 500, PEGASUS = 600;
	private static UUID strucker;
	private Bunker base;

	private HostScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx, String part) {
		if (part.equals("givers")) twice(ctx, HostScenes::new, HostScenes::givers, HostScenes::giversAgain);
		else twice(ctx, HostScenes::new, HostScenes::orders, HostScenes::ordersAgain);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void side(String side) {
		command("execute as @a run mcu side " + side);
	}

	/** As if that many ticks had gone by. */
	private void later(int ticks) {
		sp.getServer().runOnServer(s -> ((ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + ticks));
	}

	private <T extends Entity> T one(ServerPlayer p, EntityType<T> type) {
		return all(p.level(), type).stream().findFirst().orElse(null);
	}

	private boolean never(int ticks, Predicate<ServerPlayer> what) {
		return !within(ticks, what);
	}

	private static List<HydraAgent> agents(ServerPlayer p) {
		return p.level().getEntitiesOfClass(HydraAgent.class, new AABB(p.blockPosition()).inflate(80), LivingEntity::isAlive);
	}

	/** That base of HYDRA, looked at from its gate. */
	private void bunker() {
		build("hydra_base", BASE);
		base = bunker(BASE);
		into(0, 0, 20);
	}

	private void into(double x, double up, double z) {
		Vec3 at = base.at(x, up, z);
		put(at.x, at.y, at.z);
	}

	/** Beside the way in, where he sees whoever comes. */
	private void downstairs() {
		into(4, -10, -7);
	}

	private void hand(ItemStack stack) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, stack));
		ctx.waitTicks(3);
	}

	private void strike(EntityType<? extends LivingEntity> type, float amount) {
		server(p -> {
			LivingEntity victim = one(p, type);
			if (victim != null) victim.hurtServer(p.level(), p.damageSources().playerAttack(p), amount);
		});
	}

	/** In front of somebody, close enough for a word. */
	private void before(EntityType<?> type, double away) {
		server(p -> {
			Entity he = one(p, type);
			if (he == null) return;
			Vec3 at = he.position().add(Vec3.directionFromRotation(0, he.getYRot()).scale(away));
			p.teleportTo(at.x, he instanceof RedSkull ? he.getY() : at.y, at.z);
		});
		ctx.waitTicks(4);
		Vec3 eyes = sp.getServer().computeOnServer(s -> {
			Entity he = one(s.getPlayerList().getPlayers().getFirst(), type);
			return he == null ? Vec3.ZERO : he instanceof RedSkull ? he.position().add(0, 1.2, 0) : he.getEyePosition();
		});
		face(eyes);
	}

	private void word(EntityType<?> type) {
		before(type, 2.2);
		use();
		ctx.waitTicks(4);
	}

	private boolean done(String mission) {
		return test(p -> Stories.progress(p).isDone("mcu:hydra_orders/" + mission));
	}

	private boolean at(String goal) {
		for (int i = 0; i < 60 && !goal().equals(goal); i++) ctx.waitTick();
		return goal().equals(goal);
	}

	private boolean alone(EntityType<?> type) {
		return within(300, p -> all(p.level(), type).size() == 1);
	}

	// ------------------------------------------------------------------------------------------------ the three of them

	private void givers() {
		command("gamerule send_command_feedback false");
		command("effect give @a minecraft:night_vision infinite 0 true");
		ground(0, 0, 20);
		put(0.5, high, 0.5);
		command("summon mcu:hydra_officer 3.5 " + high + " 0.5 {NoAI:1b}");
		ctx.waitTicks(3);
		strike(StoryEntities.HYDRA_OFFICER, 500);
		check("the first officer leaves his insignia", within(30, p -> has(p) || !p.level().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(12), i -> i.getItem().is(StoryItems.HYDRA_INSIGNIA)).isEmpty()));
		command("kill @e[type=item]");

		bunker();
		server(p -> p.getInventory().clearContent());
		hand(new ItemStack(StoryItems.HYDRA_INSIGNIA));
		check("Strucker is in his base, once", alone(StoryEntities.STRUCKER));
		check("with his men", within(60, p -> agents(p).size() == 6));
		downstairs();
		command("gamemode survival @a");
		check("the insignia in hand, nobody shoots", never(120, p -> agents(p).stream().anyMatch(a -> a.getTarget() == p) || p.getHealth() < p.getMaxHealth()));
		before(StoryEntities.STRUCKER, 2.6);
		ctx.waitTicks(20);
		check("he stands at his spot, room around him", until(100, () -> test(p -> one(p, StoryEntities.STRUCKER).position().distanceTo(Vec3.atBottomCenterOf(((TransmitterBlockEntity) p.level().getBlockEntity(base.radio())).rooms().host())) < 1.5 && p.level().noCollision(one(p, StoryEntities.STRUCKER)))));
		shot("g01_strucker");
		word(StoryEntities.STRUCKER);
		check("he asks before anything", test(p -> Sides.side(p) == Side.FREE));
		ctx.waitTicks(10);
		shot("g02_he_proposes");
		use();
		check("the second word joins", within(10, p -> Sides.side(p) == Side.HYDRA));
		check("and the first mission is his (" + goal() + ")", at("insignia#1"));
		ctx.waitTicks(10);
		shot("g03_joined");

		command("kill @e[type=mcu:strucker]");
		check("killed by an order, he is replaced", within(10, p -> all(p.level(), StoryEntities.STRUCKER).isEmpty()) && alone(StoryEntities.STRUCKER));
		server(p -> {
			Baron known = one(p, StoryEntities.STRUCKER), copy = StoryEntities.STRUCKER.create(p.level(), EntitySpawnReason.COMMAND);
			strucker = known.getUUID();
			Vec3 beside = known.position().add(Vec3.directionFromRotation(0, known.getYRot()).scale(2));
			copy.snapTo(beside.x, known.getY(), beside.z, 0, 0);
			copy.station(known.base(), known.blockPosition(), 3);
			p.level().addFreshEntity(copy);
		});
		check("a second one goes away by himself", within(60, p -> all(p.level(), StoryEntities.STRUCKER).size() == 1 && one(p, StoryEntities.STRUCKER).getUUID().equals(strucker)));

		side("free");
		command("effect give @a minecraft:resistance infinite 4 true");
		hand(ItemStack.EMPTY);
		check("without it, he shoots", within(200, p -> one(p, StoryEntities.STRUCKER) != null && one(p, StoryEntities.STRUCKER).getTarget() == p));
		before(StoryEntities.STRUCKER, 3);
		ctx.waitTicks(10);
		shot("g04_enemy");
		command("kill @e[type=item]");
		server(p -> one(p, StoryEntities.STRUCKER).setHealth(1));
		strike(StoryEntities.STRUCKER, 20);
		check("beaten, he falls back alive", test(p -> one(p, StoryEntities.STRUCKER) != null && one(p, StoryEntities.STRUCKER).action() == Trooper.STAGGER));
		ctx.waitTicks(5);
		shot("g05_falls_back");
		check("and is gone", within(40, p -> all(p.level(), StoryEntities.STRUCKER).isEmpty()));
		later(400);
		check("not to come back for them", never(80, p -> !all(p.level(), StoryEntities.STRUCKER).isEmpty()));
		side("hydra");
		check("but for one of his own", alone(StoryEntities.STRUCKER));
		server(p -> strucker = one(p, StoryEntities.STRUCKER).getUUID());

		hand(new ItemStack(StoryItems.HYDRA_INSIGNIA));
		side("free");
		put(BASE + 0.5, high + 30, 120.5);
		ctx.waitTicks(30);
		downstairs();
		check("a guest again", never(60, p -> agents(p).stream().anyMatch(a -> a.getTarget() == p)));
		strike(StoryEntities.HYDRA_HEAVY, 1);
		check("until the first blow", within(80, p -> agents(p).stream().anyMatch(a -> a.getTarget() == p)));
		side("hydra");

		laboratory();
		fortress();
		downstairs();
		ctx.waitTicks(40);
	}

	private boolean has(ServerPlayer p) {
		return p.getInventory().countItem(StoryItems.HYDRA_INSIGNIA) > 0;
	}

	private void laboratory() {
		build("hydra_laboratory", LABORATORY);
		put(LABORATORY + 0.5, high, 5.5);
		check("Zemo is in the laboratory, once", alone(StoryEntities.ZEMO));
		command("gamemode survival @a");
		before(StoryEntities.ZEMO, 2.6);
		ctx.waitTicks(20);
		shot("g06_zemo");
		word(StoryEntities.ZEMO);
		ctx.waitTicks(4);
		shot("g07_zemo_speaks");
	}

	private boolean master(int ticks, int action) {
		return within(ticks, p -> one(p, StoryEntities.RED_SKULL) != null && one(p, StoryEntities.RED_SKULL).action() == action);
	}

	private void fortress() {
		double floor = high + Post.HALL_FLOOR + 1;
		build("hydra_fortress", FORTRESS);
		put(FORTRESS + 0.5, high, 5.5);
		check("the Red Skull sits for one of his own", master(300, Trooper.SIT));
		put(FORTRESS + 0.5, floor + 1, -7.4);
		command("gamemode survival @a");
		face(new Vec3(FORTRESS + 0.5, floor + 2.1, -10.3));
		ctx.waitTicks(30);
		shot("g08_red_skull_sits");
		put(FORTRESS + 3.4, floor + 1, -9.6);
		face(new Vec3(FORTRESS + 0.5, floor + 1.9, -10));
		ctx.waitTicks(20);
		shot("g09_red_skull_side");
		check("no life bar", test(p -> !one(p, StoryEntities.RED_SKULL).hasFightBar()));
		word(StoryEntities.RED_SKULL);
		ctx.waitTicks(6);
		shot("g10_red_skull_speaks");
		check("he does not move for a word", never(60, p -> one(p, StoryEntities.RED_SKULL).action() != Trooper.SIT));
		command("execute as @a run mcu side trust 7");
		word(StoryEntities.RED_SKULL);
		check("nothing but words for whoever is not trusted with everything", never(20, p -> serums(p) > 0));
		ctx.waitTicks(60); // on purpose: his words come one after the other
		command("execute as @a run mcu side trust 8");
		word(StoryEntities.RED_SKULL);
		check("his serum for whoever is", within(40, p -> serums(p) == 1));
		ctx.waitTicks(4);
		shot("g10b_red_skull_gives");
		word(StoryEntities.RED_SKULL);
		check("once, and from nobody else after him", never(20, p -> serums(p) != 1) && test(p -> !FlawedSerum.give(p) && serums(p) == 1));
		server(p -> p.getInventory().clearContent());

		put(FORTRESS + 2.5, floor, -4.5);
		face(new Vec3(FORTRESS + 0.5, floor + 2, -9.6));
		side("free");
		check("he gets up for whoever is not", master(20, Trooper.RISE));
		ctx.waitTicks(8);
		shot("g11_red_skull_rises");
		check("and the fight begins as ever", master(40, Trooper.AWAKEN) && test(p -> one(p, StoryEntities.RED_SKULL).hasFightBar() && one(p, StoryEntities.RED_SKULL).getMainHandItem().is(StoryItems.SKULL_PISTOL)));
		check("in front of his throne", test(p -> one(p, StoryEntities.RED_SKULL).position().distanceTo(new Vec3(FORTRESS + 0.5, floor + 1, -8.5)) < 0.3));
		ctx.waitTicks(70);
		side("hydra");
		check("one of his again: he is back on it", master(700, Trooper.SIT));
		strike(StoryEntities.RED_SKULL, 5);
		check("struck, he gets up unhurt", master(5, Trooper.RISE) && test(p -> one(p, StoryEntities.RED_SKULL).getHealth() == one(p, StoryEntities.RED_SKULL).getMaxHealth()));
		check("and has nobody to fight", never(90, p -> one(p, StoryEntities.RED_SKULL) == null || one(p, StoryEntities.RED_SKULL).getTarget() == p));
		// By nobody: whoever kills their own is no longer of theirs. At once: he would change in between, and nothing touches him then.
		server(p -> {
			RedSkull he = one(p, StoryEntities.RED_SKULL);
			he.setHealth(1);
			he.hurtServer(p.level(), p.damageSources().generic(), 20);
		});
		check("beaten", within(60, p -> p.level().getEntitiesOfClass(StoryBoss.class, new AABB(p.blockPosition()).inflate(60)).isEmpty()));
		later(1000);
		check("he is away for a while", never(100, p -> one(p, StoryEntities.RED_SKULL) != null));
		later(72000);
		side("hydra");
		check("and back three days later", master(400, Trooper.SIT));
	}

	private static int serums(ServerPlayer p) {
		return p.getInventory().countItem(SkullModule.FLAWED_SERUM);
	}

	private void giversAgain() {
		ctx.waitTicks(60);
		check("read again: the same Strucker, once", until(100, () -> test(p -> all(p.level(), StoryEntities.STRUCKER).size() == 1 && one(p, StoryEntities.STRUCKER).getUUID().equals(strucker))));
		put(FORTRESS + 0.5, high + Post.HALL_FLOOR + 1, 2.5);
		check("and the Red Skull sits, once", master(300, Trooper.SIT) && never(60, p -> all(p.level(), StoryEntities.RED_SKULL).size() != 1));
	}

	// ------------------------------------------------------------------------------------------------ the four missions

	private void orders() {
		command("gamerule send_command_feedback false");
		ground(0, 0, 20);
		put(0.5, high, 0.5);
		command("execute as @a run mcu story skip mcu:hydra/contact");
		check("Fury's missions first (" + goal() + ")", at("signal#0"));
		side("hydra");
		check("HYDRA's for its own (" + goal() + ")", at("insignia#0"));

		bunker();
		server(p -> p.getInventory().clearContent());
		downstairs();
		command("gamemode survival @a");
		alone(StoryEntities.STRUCKER);
		word(StoryEntities.STRUCKER);
		check("Strucker asks for cells (" + goal() + ")", at("insignia#1"));
		hand(new ItemStack(StoryItems.TESSERACT_CELL, 3));
		word(StoryEntities.STRUCKER);
		check("three are not enough, and he leaves them", carriedCells() == 3 && !done("insignia"));
		hand(new ItemStack(StoryItems.TESSERACT_CELL, 6));
		word(StoryEntities.STRUCKER);
		check("he takes four of six (" + carriedCells() + ")", carriedCells() == 2 && done("insignia"));
		check("next: the outposts (" + goal() + ")", at("heads#0"));
		tap(Keys.JOURNAL, 8);
		shot("o01_journal");
		tap(Keys.JOURNAL, 6);

		build("shield_outpost", OUTPOST);
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		put(OUTPOST + 0.5, high, 23.5);
		command("gamemode survival @a");
		check("the outpost is found (" + goal() + ")", at("heads#1"));
		check("and guarded", within(100, p -> all(p.level(), StoryEntities.SHIELD_AGENT).size() == 3));
		check("its agents fall", slay(StoryEntities.SHIELD_AGENT, 90));
		put(OUTPOST + 0.5, high, 30.5);
		later(1300);
		check("others come (" + goal() + ")", within(200, p -> all(p.level(), StoryEntities.SHIELD_AGENT).size() == 3));
		check("and fall too", slay(StoryEntities.SHIELD_AGENT, 90));
		check("six: done where one stands", within(40, p -> Stories.progress(p).isDone("mcu:hydra_orders/heads")));
		check("next: PEGASUS (" + goal() + ")", at("pegasus#0"));

		build("pegasus", PEGASUS);
		server(p -> {
			// Somebody who read it for Fury, long ago, in a place cleared since.
			Stories.used(p, "mcu:pegasus");
			BlockPos log = new BlockPos(PEGASUS, high, 0).offset(Post.PEGASUS.at);
			p.level().setBlock(log, StoryBlocks.TRANSMITTER.defaultBlockState().setValue(TransmitterBlock.POST, Post.PEGASUS).setValue(TransmitterBlock.SILENT, true), 3);
		});
		put(PEGASUS + 0.5, high - 13, -9.5);
		command("gamemode survival @a");
		check("PEGASUS is found (" + goal() + ")", at("pegasus#1"));
		command("kill @e[type=mcu:enthralled_agent]");
		face(Vec3.atCenterOf(new BlockPos(PEGASUS, high, 0).offset(Post.PEGASUS.at)));
		use();
		ctx.waitTicks(10);
		shot("o02_log");
		ctx.runOnClient(mc -> mc.gui.setScreen(null));
		check("its log can be read again, for Zemo (" + goal() + ")", at("pegasus#2"));

		build("hydra_laboratory", LABORATORY);
		put(LABORATORY + 0.5, high - 12, 6.5);
		command("gamemode survival @a");
		alone(StoryEntities.ZEMO);
		word(StoryEntities.ZEMO);
		check("Zemo has it", done("pegasus"));
		check("next: the fortress (" + goal() + ")", at("skull#0"));

		build("hydra_fortress", FORTRESS);
		put(FORTRESS + 0.5, high, 5.5);
		check("the fortress is found (" + goal() + ")", at("skull#1"));
		check("he waits on his throne", master(300, Trooper.SIT));
		put(FORTRESS + 0.5, high + Post.HALL_FLOOR + 1, -4.5);
		command("gamemode survival @a");
		int ingots = test(p -> true) ? ingots() : 0;
		word(StoryEntities.RED_SKULL);
		check("received by the Red Skull", done("skull"));
		check("three ingots of vibranium (" + ingots() + ")", ingots() == ingots + 3);
		check("next: the plans of the wings, for Zemo (" + goal() + ")", at("plans#0"));
		tap(Keys.JOURNAL, 8);
		shot("o03_journal_done");
		tap(Keys.JOURNAL, 6);

		put(0.5, high, 0.5);
		hand(new ItemStack(StoryItems.HYDRA_INSIGNIA));
		later(24100);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		use();
		check("the insignia asks first", test(p -> Sides.side(p) == Side.HYDRA));
		ctx.waitTicks(6);
		shot("o04_leaving");
		use();
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("then they are free", within(10, p -> Sides.side(p) == Side.FREE));
		check("and Fury's missions go on where they were (" + goal() + ")", at("signal#0"));
		check("he has a word to say about it, once", test(p -> Vows.isBack(p) && !Vows.isBack(p)));
	}

	private int carriedCells() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(StoryItems.TESSERACT_CELL));
	}

	private int ingots() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(Phase1Items.VIBRANIUM_INGOT));
	}

	private void ordersAgain() {
		ctx.waitTicks(20);
		check("read again: all four done, and the side", until(100, () -> List.of("insignia", "heads", "pegasus", "skull").stream().allMatch(this::done) && test(p -> Sides.side(p) == Side.FREE)));
		check("Fury's still open (" + goal() + ")", at("signal#0"));
	}
}
