package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.BaseDomeScreen;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.hud.AlertBanner;
import com.mcumod.client.render.energy.DomeVeil;
import com.mcumod.core.energy.DomeGrounds;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.wakanda.Ritual;
import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.dome.BaseDomeBlock;
import com.mcumod.phases.wakanda.dome.BaseDomeBlockEntity;
import com.mcumod.phases.wakanda.dome.BaseDomePayloads;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.Dynamic;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The generator somebody owns: put down, fed, switched, shot at, taken away, given, made, and found again after a reload. */
final class BaseDomeScenes extends HeroScenes {

	private BlockPos at;

	private BaseDomeScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		at = new BlockPos(0, y, 0);
	}

	static void play(ClientGameTestContext ctx) {
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			BaseDomeScenes scenes = new BaseDomeScenes(ctx, sp, ground);
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule fall_damage false", "difficulty normal", "gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true"}) scenes.command(command);
			scenes.use();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			BaseDomeScenes scenes = new BaseDomeScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.again();
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void act(Consumer<ServerLevel> what) {
		sp.getServer().runOnServer(s -> what.accept(s.overworld()));
	}

	/** Standing there, looking at that point. */
	private void stand(double x, double up, double z, Vec3 to) {
		server(p -> {
			Vec3 way = to.subtract(x, y + up + p.getEyeHeight(), z);
			p.connection.teleport(x, y + up, z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		});
		ctx.waitTicks(8);
	}

	private void hold(Item item, int count) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count)));
		ctx.waitTicks(3);
	}

	private void click() {
		ctx.getInput().pressKey(Keys.USE);
		ctx.waitTicks(6);
	}

	/** The real cursor on a button of the screen, by what is written on it. */
	private void press(String text) {
		double[] spot = ctx.computeOnClient(mc -> {
			if (!(mc.gui.screen() instanceof BaseDomeScreen screen)) return null;
			for (var child : screen.children()) if (child instanceof Sheet.Press button && button.getMessage().getString().equals(text)) {
				double scale = mc.getWindow().getGuiScale();
				return new double[] {(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + button.getHeight() / 2.0) * scale};
			}
			return null;
		});
		check("there is a button \"" + text + "\"", spot != null);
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

	private boolean open() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof BaseDomeScreen);
	}

	private EnergyDome dome(BlockPos source) {
		return level(l -> EnergyDomes.of(l, source));
	}

	private boolean up(BlockPos source) {
		return level(l -> {
			EnergyDome dome = EnergyDomes.of(l, source);
			return dome != null && dome.up(l.getGameTime());
		});
	}

	private float left(BlockPos source) {
		return level(l -> EnergyDomes.of(l, source).reserve().left(EnergyDomes.of(l, source).rules(), l.getGameTime()));
	}

	private boolean on(BlockPos source) {
		return level(l -> {
			BlockState state = l.getBlockState(source);
			return state.is(BaseDomes.GENERATOR) && state.getValue(BaseDomeBlock.ON);
		});
	}

	/** On the player, and lying around. */
	private int count(Item item) {
		return level(l -> l.players().stream().mapToInt(p -> p.getInventory().countItem(item)).sum()
				+ l.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(80), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum());
	}

	private void clear() {
		command("clear @a");
		command("kill @e[type=item]");
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------------------------------------ in order

	private void use() {
		place();
		redstone();
		attack();
		limits();
		taken();
		given();
		// Left standing for the next opening, with its player far away.
		hold(BaseDomes.ITEM, 1);
		stand(2.5, 0, 0.5, Vec3.atBottomCenterOf(at));
		click();
		hold(Phase1Items.ARC_REACTOR_NANOTECH, 1);
		click();
		check("one more, for the next opening", until(40, () -> up(at)));
		server(p -> p.connection.teleport(1500, y, 0, 0, 0));
		ctx.waitTicks(60);
		check("its place sleeps", !level(l -> l.isLoaded(at)));
		check("the dome does not", up(at));
	}

	private void place() {
		command("fill -6 " + (y - 1) + " -6 6 " + (y - 1) + " 6 minecraft:smooth_stone");
		hold(BaseDomes.ITEM, 1);
		stand(2.5, 0, 0.5, Vec3.atBottomCenterOf(at));
		click();
		check("it is put down, and belongs to whoever did it", test(p -> p.level().getBlockEntity(at) instanceof BaseDomeBlockEntity generator && generator.owner().equals(p.getUUID())));
		stand(2.5, 0, 0.5, Vec3.atCenterOf(at));
		shot("a1_empty");
		click();
		check("it opens", open());
		shot("a2_screen_empty");
		press("Switch off");
		press("Switch on");
		shot("a3_screen_asks_for_a_reactor");
		close();
		check("no dome without a reactor", dome(at) == null);
		hold(Phase1Items.ARC_REACTOR, 1);
		click();
		check("the reactor goes in", test(p -> p.getMainHandItem().isEmpty()) && until(20, () -> on(at)));
		check("there is a dome", up(at) && dome(at).radius() == 24 && dome(at).whole());
		check("it starts low (" + left(at) + ")", left(at) < 0.3);
		ctx.waitTicks(30);
		stand(2.5, 0, 0.5, Vec3.atCenterOf(at));
		shot("a4_fed");
		click();
		check("it opens again", open());
		for (int i = 0; i < 4; i++) press("+8");
		ctx.waitTicks(15);
		shot("a5_screen_fed");
		check("as wide as it goes, not wider (" + dome(at).radius() + ")", dome(at).radius() == 48);
		check("the land follows", level(l -> DomeGrounds.of(l, at).radius()) == 48);
		press("−8");
		ctx.waitTicks(15);
		check("narrower (" + dome(at).radius() + ")", dome(at).radius() == 40);
		float before = left(at);
		press("Switch off");
		check("switched off", until(20, () -> !up(at) && !on(at)));
		press("Switch on");
		check("switched on, no fuller than it was (" + before + ", " + left(at) + ")", until(20, () -> up(at)) && left(at) - before < 0.05);
		float kept = left(at);
		press("Take out");
		check("the reactor comes out, the dome goes", until(20, () -> !up(at)) && count(Phase1Items.ARC_REACTOR) == 1);
		close();
		ctx.waitTicks(200);
		hold(Phase1Items.ARC_REACTOR, 1);
		click();
		check("put back, it has what it had (" + kept + ", " + left(at) + ")", until(20, () -> up(at)) && Math.abs(left(at) - kept) < 0.05);
		hold(Phase1Items.ARC_REACTOR_NEW_ELEMENT, 1);
		click();
		check("a better one takes its place", count(Phase1Items.ARC_REACTOR) >= 1 && count(Phase1Items.ARC_REACTOR_NEW_ELEMENT) == 0 && dome(at).rules().capacity() > 300);
		check("and wins nothing at once (" + left(at) + ")", Math.abs(left(at) - kept) < 0.08);
		clear();
		// A smaller one for what follows; and what no screen would ask.
		ask(BaseDomePayloads.Act.RADIUS, 9999, "");
		check("no wider than allowed, whoever asks", dome(at).radius() == 48);
		ask(BaseDomePayloads.Act.RADIUS, 24, "");
		check("twenty-four again", dome(at).radius() == 24);
	}

	/** A signal that comes switches it on, one that goes switches it off; in between, the screen has its say. */
	private void redstone() {
		String beside = "setblock -1 " + y + " 0 minecraft:";
		command(beside + "redstone_block");
		ctx.waitTicks(30);
		command(beside + "air");
		ctx.waitTicks(40);
		check("as long as nobody asked for it, a stranger's signal does nothing", up(at));
		stand(2.5, 0, 0.5, Vec3.atCenterOf(at));
		click();
		shot("a6_screen_no_redstone");
		press("Redstone");
		shot("a7_screen_redstone");
		ctx.getInput().setCursorPos(2, 2);
		ctx.waitTicks(3);
		shot("a8_screen_redstone_lit");
		close();
		check("asked to listen, without any signal it stays as it was", up(at));
		command(beside + "redstone_block");
		ctx.waitTicks(40);
		check("already on, a signal changes nothing", up(at));
		command(beside + "air");
		check("the signal goes, so does the dome", until(40, () -> !up(at) && !on(at)));
		command(beside + "redstone_block");
		check("the signal comes, so does the dome", until(40, () -> up(at) && on(at)));
		ctx.waitTicks(20);
		ask(BaseDomePayloads.Act.SWITCH, 0, "");
		ctx.waitTicks(60);
		check("switched off by hand under the same signal, it stays so", !up(at));
		command(beside + "air");
		ctx.waitTicks(40);
		ask(BaseDomePayloads.Act.SWITCH, 1, "");
		ctx.waitTicks(60);
		check("switched on by hand without any signal, it stays so", up(at));
		for (int i = 0; i < 6; i++) {
			command(beside + (i % 2 == 0 ? "redstone_block" : "air"));
			ctx.waitTicks(2);
		}
		check("after a signal that flickers, it is as the last one said", until(60, () -> !up(at)));
		ctx.waitTicks(40);
		check("and stays so", !up(at));
		ask(BaseDomePayloads.Act.SWITCH, 1, "");
		check("back on for what follows", until(40, () -> up(at)));
	}

	/** As the screen asks. */
	private void ask(BaseDomePayloads.Act act, int value, String name) {
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new BaseDomePayloads.Wish(at, act, value, name)));
		ctx.waitTicks(10);
	}

	private void full() {
		act(l -> {
			EnergyDome d = EnergyDomes.of(l, at);
			EnergyDomes.raise(l, new EnergyDome(d.source(), d.centre(), d.radius(), d.core(), d.ground(), d.colour(), d.rules(), EnergyReserve.full(d.rules(), l.getGameTime()), true, d.since()));
		});
	}

	private void attack() {
		close();
		full();
		stand(34.5, 0, 12.5, new Vec3(22, y + 3, 0));
		ask(BaseDomePayloads.Act.SWITCH, 0, "");
		check("nobody switches it from so far", up(at));
		// It closes from the ground up, as that of the city.
		check("the generator is hidden from outside", until(120, () -> ctx.computeOnClient(mc -> DomeVeil.hides(0.5, y + 0.5, 0.5))));
		ctx.waitTicks(30);
		shot("b0_from_outside");
		command("summon minecraft:arrow 34 " + (y + 3) + " 0 {Motion:[-2.0,0.1,0.0]}");
		ctx.waitTicks(5);
		shot("b1_arrow");
		ctx.waitTicks(20);
		check("an arrow stays outside", level(l -> l.getEntitiesOfClass(AbstractArrow.class, new AABB(at).inflate(60), a -> true).stream().allMatch(a -> Math.hypot(a.getX(), a.getZ()) > 23)));
		check("the dome feels it (" + left(at) + ")", left(at) < 1);
		command("summon minecraft:villager 14 " + y + " 0 {NoAI:1b}");
		command("summon minecraft:zombie 34 " + y + " 0 {PersistenceRequired:1b,Tags:[\"out\"],equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		command("summon minecraft:zombie 6 " + y + " 9 {PersistenceRequired:1b,Tags:[\"in\"],equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		ctx.waitTicks(120);
		check("a zombie comes up to it and no further (" + away("out") + ")", away("out") > 23);
		check("one that was inside stays inside (" + away("in") + ")", away("in") >= 0 && away("in") < 23);
		command("kill @e[type=!player]");
		command("setblock 21 " + y + " 6 minecraft:glass");
		act(l -> l.explode(null, 25.5, y + 1, 6, 4, Level.ExplosionInteraction.TNT));
		ctx.waitTicks(4);
		shot("b2_blast");
		ctx.waitTicks(20);
		check("a blast stops at the dome", level(l -> l.getBlockState(new BlockPos(21, y, 6)).is(Blocks.GLASS)));
		stand(34.5, 0, 0.5, new Vec3(0, y + 2, 0.5));
		double ray = level(l -> com.mcumod.core.combat.Combat.lookEnd(l.players().getFirst(), 40).x);
		check("a ray ends on the dome (" + ray + ")", ray > 22 && ray < 26);
		stand(30, 0, -10, new Vec3(0, y + 1.6, -10));
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(80);
		ctx.getInput().releaseKey(Keys.FORWARD);
		check("a player walks through", test(p -> Math.hypot(p.getX(), p.getZ()) < 21));
		check("and sees the generator", until(30, () -> !ctx.computeOnClient(mc -> DomeVeil.hides(0.5, y + 0.5, 0.5))));
		ctx.waitTicks(10);
		shot("b3_inside");
		// Emptied, it gives way: its owner hears of it, far away.
		stand(1.5, 0, 90.5, new Vec3(0, y, 0));
		act(l -> EnergyDomes.strike(l, EnergyDomes.of(l, at), new Vec3(20, y + 8, 0), 5000));
		check("too much brings it down", !up(at));
		check("the owner is told", until(20, () -> ctx.computeOnClient(mc -> AlertBanner.shown() != null)));
		ctx.waitTicks(12);
		shot("b4_told");
		check("the generator goes dark", until(60, () -> !on(at)));
		// A minute later.
		act(l -> {
			EnergyDome d = EnergyDomes.of(l, at);
			EnergyDomes.raise(l, new EnergyDome(d.source(), d.centre(), d.radius(), d.core(), d.ground(), d.colour(), d.rules(), new EnergyReserve(0, d.reserve().at() - d.rules().absence() + 60, true), true, d.since()));
		});
		stand(2.5, 0, 0.5, Vec3.atCenterOf(at));
		click();
		shot("b5_screen_fallen");
		close();
		check("it comes back by itself", until(100, () -> up(at)) && until(60, () -> on(at)));
	}

	private double away(String tag) {
		return level(l -> l.getEntitiesOfClass(Zombie.class, new AABB(at).inflate(60), z -> z.entityTags().contains(tag)).stream().mapToDouble(z -> Math.hypot(z.getX() - 0.5, z.getZ() - 0.5)).findFirst().orElse(-1));
	}

	private void limits() {
		// Another one, too close, then far enough.
		BlockPos near = at.offset(70, 0, 0), far = at.offset(0, 0, 100);
		hold(BaseDomes.ITEM, 1);
		stand(72.5, 0, 0.5, Vec3.atBottomCenterOf(near));
		click();
		hold(Phase1Items.ARC_REACTOR, 1);
		click();
		ctx.waitTicks(4);
		shot("c1_too_close");
		check("no dome so close to another", dome(near) == null || !dome(near).powered());
		check("the first one stands", up(at));
		stand(72.5, 0, 0.5, Vec3.atCenterOf(near));
		clear();
		click();
		press("Switch on");
		shot("c2_screen_too_close");
		press("−8");
		close();
		command("setblock 70 " + y + " 0 minecraft:air destroy");
		ctx.waitTicks(5);
		check("broken by something else, it leaves one generator and one reactor: " + count(BaseDomes.ITEM) + ", " + count(Phase1Items.ARC_REACTOR), count(BaseDomes.ITEM) == 1 && count(Phase1Items.ARC_REACTOR) == 1);
		check("nothing left of its dome", dome(near) == null);
		clear();
		hold(BaseDomes.ITEM, 1);
		stand(0.5, 0, 102.5, Vec3.atBottomCenterOf(far));
		click();
		hold(Phase1Items.ARC_REACTOR, 1);
		click();
		check("one stands farther away", until(20, () -> up(far)) && up(at));
		clear();
		click();
		for (int i = 0; i < 3; i++) press("+8");
		ctx.waitTicks(15);
		shot("c3_screen_no_wider");
		check("it cannot grow into the other (" + dome(far).radius() + ")", dome(far).radius() == 40);
		close();
		// A block that vanishes without a word: no ghost.
		command("setblock 0 " + y + " 100 minecraft:air strict");
		check("a dome does not outlive its generator", until(60, () -> dome(far) == null && level(l -> DomeGrounds.of(l, far)) == null));
		clear();
	}

	private void taken() {
		stand(2.5, 0, 0.5, Vec3.atCenterOf(at));
		act(l -> l.explode(null, 1.7, y + 0.5, 0.5, 6, Level.ExplosionInteraction.TNT));
		ctx.waitTicks(5);
		check("a blast next to it leaves it there", level(l -> l.getBlockState(at).is(BaseDomes.GENERATOR)));
		command("fill -6 " + (y - 1) + " -6 6 " + (y - 1) + " 6 minecraft:smooth_stone");
		command("setblock -1 " + y + " 0 minecraft:piston[facing=east]");
		command("setblock -2 " + y + " 0 minecraft:redstone_block");
		ctx.waitTicks(10);
		check("a piston does not move it", level(l -> l.getBlockState(at).is(BaseDomes.GENERATOR) && !l.getBlockState(at.east()).is(BaseDomes.GENERATOR)));
		command("fill -2 " + y + " 0 -1 " + y + " 0 minecraft:air");
		command("kill @e[type=item]");
		hold(net.minecraft.world.item.Items.DIAMOND_PICKAXE, 1);
		stand(2.0, 0, 0.5, Vec3.atCenterOf(at));
		ctx.getInput().holdKey(Keys.ATTACK);
		check("its owner digs it out", until(100, () -> level(l -> l.getBlockState(at).isAir())));
		ctx.getInput().releaseKey(Keys.ATTACK);
		ctx.waitTicks(10);
		check("one generator, one reactor: " + count(BaseDomes.ITEM) + ", " + count(Phase1Items.ARC_REACTOR_NEW_ELEMENT), count(BaseDomes.ITEM) == 1 && count(Phase1Items.ARC_REACTOR_NEW_ELEMENT) == 1);
		check("its dome is gone", dome(at) == null && level(l -> DomeGrounds.of(l, at)) == null);
		clear();
	}

	/** At the bench of Shuri, then from the king. */
	private void given() {
		BlockPos bench = new BlockPos(0, y, -10);
		command("fill -10 " + (y - 1) + " -20 12 " + (y - 1) + " 2 minecraft:grass_block"); // the blast left a hole
		command("setblock 0 " + y + " -10 mcu:shuri_bench");
		hold(Phase1Items.ARC_REACTOR, 1);
		server(p -> {
			p.getInventory().setItem(9, new ItemStack(Phase1Items.VIBRANIUM_INGOT, BaseDomes.INGOTS - 1));
			p.getInventory().setItem(10, new ItemStack(StarkItems.STARK_CIRCUIT, 2));
		});
		stand(0.5, 0, -7.5, Vec3.atCenterOf(bench));
		click();
		check("one ingot short, it takes nothing", count(BaseDomes.ITEM) == 0 && count(Phase1Items.ARC_REACTOR) == 1 && count(Phase1Items.VIBRANIUM_INGOT) == BaseDomes.INGOTS - 1 && count(StarkItems.STARK_CIRCUIT) == 2);
		server(p -> {
			p.getInventory().setItem(9, new ItemStack(Phase1Items.VIBRANIUM_INGOT, BaseDomes.INGOTS + 2));
			p.getInventory().setItem(10, ItemStack.EMPTY);
		});
		click();
		check("nor without a circuit", count(BaseDomes.ITEM) == 0 && count(Phase1Items.ARC_REACTOR) == 1 && count(Phase1Items.VIBRANIUM_INGOT) == BaseDomes.INGOTS + 2);
		server(p -> p.getInventory().setItem(10, new ItemStack(StarkItems.STARK_CIRCUIT, 2)));
		click();
		shot("d1_bench");
		check("with everything, one of each goes in", count(BaseDomes.ITEM) == 1 && count(Phase1Items.ARC_REACTOR) == 0 && count(Phase1Items.VIBRANIUM_INGOT) == 2 && count(StarkItems.STARK_CIRCUIT) == 1);
		check("the bench is still the bench", level(l -> l.getBlockState(bench).is(WakandaBlocks.BENCH)));
		clear();
		command("summon mcu:tchalla 6 " + y + " -10");
		ctx.waitTicks(5);
		talk();
		check("the king keeps it for whoever has won", count(BaseDomes.ITEM) == 0);
		// As a world where the challenge was won before there was anything to give.
		server(p -> {
			try {
				var record = Ritual.class.getDeclaredField("RECORD");
				record.setAccessible(true);
				@SuppressWarnings("unchecked") AttachmentType<Object> type = (AttachmentType<Object>) record.get(null);
				Object won = type.persistenceCodec().parse(new Dynamic<>(net.minecraft.nbt.NbtOps.INSTANCE, net.minecraft.nbt.TagParser.parseCompoundFully("{wins:1,next:0L}"))).getOrThrow();
				p.setAttached(type, won);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		talk();
		ctx.waitTicks(20);
		shot("d2_king");
		check("he gives it to them (" + count(BaseDomes.ITEM) + ")", count(BaseDomes.ITEM) == 1);
		talk();
		talk();
		check("once", count(BaseDomes.ITEM) == 1);
		command("kill @e[type=mcu:tchalla]");
		clear();
	}

	private void talk() {
		server(p -> p.level().getEntitiesOfClass(Wakandan.class, new AABB(at).inflate(40), w -> w.is(WakandaEntities.TCHALLA)).getFirst().interact(p, InteractionHand.MAIN_HAND, p.position()));
		ctx.waitTicks(5);
	}

	/** The world opened again, its player still far away. */
	private void again() {
		ctx.waitTicks(20);
		check("the dome is there after a reload", up(at));
		check("its land too", level(l -> DomeGrounds.of(l, at)) != null);
		server(p -> p.connection.teleport(40, y, 12, 110, 0));
		ctx.waitTicks(100);
		check("the generator is hidden", ctx.computeOnClient(mc -> DomeVeil.hides(0.5, y + 0.5, 0.5)));
		shot("e1_after_reload");
		stand(2.5, 0, 0.5, Vec3.atCenterOf(at));
		click();
		check("it knows its owner", open());
		ctx.waitTicks(3);
		shot("e2_screen_after_reload");
		press("Take out");
		close();
		check("the reactor that was in it comes back", count(Phase1Items.ARC_REACTOR_NANOTECH) == 1 && !up(at));
	}
}
