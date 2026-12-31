package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.jarvis.RelayCommand;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.ServerState;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * What a base gains with Create (MODS=folder with its jar): a shaft and its load by a sensor, a relay heard by redstone links. Also plays
 * without it, where nothing of that is there and what a relay had been set to is kept.
 */
final class BaseCreateScenes extends HeroScenes {

	private static final boolean CREATE = FabricLoader.getInstance().isModLoaded("create");
	private static final Identifier LINK = McuMod.id("redstone_link"), SHAFT = McuMod.id("shaft"), SPEED = McuMod.id("speed"), STRESS = McuMod.id("stress");
	/** The blocks of the shaft that are presses while it is overstressed, and its last one, whose land sleeps when only that of the base is kept. */
	private static final int PRESSES = 76, LAST_PRESS = 99, END = 125;

	private static final List<JarvisAlert> ALERTS = new CopyOnWriteArrayList<>();
	private static boolean listening;

	/** Along a cable, north of them; the links are beyond, out of the way of the shaft. */
	private final BlockPos server, generator, relay, motor, shaft, onMotor, onShaft, heard, swapped, blank;

	private BaseCreateScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		server = new BlockPos(60, y, 0);
		generator = new BlockPos(58, y, -1);
		relay = new BlockPos(64, y, 1);
		motor = new BlockPos(70, y, 0);
		shaft = new BlockPos(72, y, 0);
		onMotor = motor.south();
		onShaft = shaft.south();
		heard = new BlockPos(100, y, 6);
		swapped = heard.south(2);
		blank = heard.south(4);
	}

	static void play(ClientGameTestContext ctx) {
		int ground, failures;
		TestWorldSave save;
		if (!listening) JarvisBases.ALERT.register((base, alert) -> ALERTS.add(alert));
		listening = true;
		McuMod.LOGGER.info("[check] note: {} Create", CREATE ? "with" : "without");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			BaseCreateScenes scenes = new BaseCreateScenes(ctx, sp, ground);
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamemode survival @a"}) scenes.command(command);
			scenes.base();
			if (CREATE) {
				scenes.speed();
				scenes.overstress();
				scenes.asleep();
				scenes.link();
				scenes.dozes();
				scenes.leavesNothing();
			} else scenes.without();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			BaseCreateScenes scenes = new BaseCreateScenes(ctx, sp, ground);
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

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private void row(int from, int to, int z, String block) {
		command("fill " + from + " " + y + " " + z + " " + to + " " + y + " " + z + " " + block);
	}

	private void stand(double x, double z, Vec3 to) {
		server(p -> {
			Vec3 way = to.subtract(x, y + p.getEyeHeight(), z);
			p.connection.teleport(x, y, z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		});
		until(60, () -> ctx.computeOnClient(mc -> mc.player.position().distanceTo(new Vec3(x, y, z)) < 0.2));
		ctx.waitTicks(4); // what is aimed at
	}

	private void hold(ItemStack stack) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, stack));
		Item item = stack.getItem();
		until(40, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(item) || stack.isEmpty() && mc.player.getMainHandItem().isEmpty()));
	}

	private void use() {
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(4);
	}

	/** The real click, on that half of the relay, with that in the hand. */
	private void click(boolean upper, ItemStack with) {
		hold(with);
		stand(64.5, 3.5, new Vec3(64.5, y + (upper ? 0.62 : 0.38), 1.25));
		use();
	}

	private <T> T base(Function<JarvisServerBlockEntity, T> what) {
		return level(l -> l.getBlockEntity(server) instanceof JarvisServerBlockEntity base ? what.apply(base) : null);
	}

	private boolean on() {
		return base(JarvisServerBlockEntity::state) == ServerState.ON;
	}

	private boolean has(BlockPos at) {
		return base(base -> base.device(at)) instanceof com.mcumod.phases.stark.jarvis.Device device && device.here();
	}

	private Reading read(BlockPos at) {
		return base(base -> base.read(at));
	}

	private long value(BlockPos at, Identifier what) {
		return read(at).measure(what) instanceof Measure measure ? measure.value() : Long.MIN_VALUE;
	}

	private boolean runs(BlockPos at) {
		return value(at, Probes.RUNNING) == 1;
	}

	private boolean tooMuch(BlockPos at) {
		return read(at).troubles().contains(JarvisAlert.OVERSTRESSED);
	}

	private long told() {
		return ALERTS.stream().filter(alert -> alert.what().equals(JarvisAlert.OVERSTRESSED)).count();
	}

	private Answer give(int strength) {
		return sp.getServer().computeOnServer(s -> ((JarvisServerBlockEntity) s.overworld().getBlockEntity(server)).command(s.getPlayerList().getPlayers().getFirst(), relay, RelayCommand.level(strength)));
	}

	private int strength() {
		return level(l -> l.getBlockEntity(relay) instanceof JarvisRelayBlockEntity one ? one.signal().strength() : -1);
	}

	private String saved() {
		return level(l -> l.getBlockEntity(relay) instanceof JarvisRelayBlockEntity one ? one.saveCustomOnly(l.registryAccess()).toString() : "");
	}

	private boolean isAsleep(BlockPos at) {
		return level(l -> l.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null);
	}

	private int received(BlockPos link) {
		return level(l -> CreateSide.received(l, link));
	}

	private long links() {
		return level(l -> CreateSide.links(l, relay));
	}

	/** All of it stays loaded, or only the base. */
	private void keep(boolean everything) {
		command("forceload remove all");
		command("forceload add 48 -16 " + (everything ? END : 79) + " 15");
	}

	// ------------------------------------------------------------------------------------------------ in order

	private void base() {
		keep(true);
		check("all of the land is there", until(600, () -> level(l -> l.isLoaded(server) && l.isLoaded(new BlockPos(END, y, 0)))));
		stand(60.5, 3.5, Vec3.atBottomCenterOf(server));
		hold(new ItemStack(StarkBlocks.JARVIS_SERVER));
		use();
		hold(ItemStack.EMPTY);
		row(59, 72, -1, "mcu:stark_cable");
		set(generator, "mcu:arc_generator[facing=south,reactor=3]");
		set(relay.north(), "minecraft:stone");
		set(relay, "mcu:jarvis_relay[facing=south]");
		check("the base works and has its relay", until(600, () -> on() && has(relay)));
		check("its relay may give any level", sp.getServer().computeOnServer(s -> ((JarvisServerBlockEntity) s.overworld().getBlockEntity(server)).setMode(s.getPlayerList().getPlayers().getFirst(), relay, RelayMode.LEVEL)) == Answer.DONE);
	}

	private void speed() {
		row(motor.getX() + 1, END, 0, "create:shaft[axis=x]");
		set(motor, "mcu:arc_motor[facing=east,reactor=1]");
		set(onMotor, "mcu:jarvis_sensor[facing=south]");
		set(onShaft, "mcu:jarvis_sensor[facing=south]");
		check("both sensors are of the base", until(100, () -> has(onMotor) && has(onShaft)));
		check("without palladium, the shaft is known and stopped: " + read(onShaft), read(onShaft).kind().equals(SHAFT) && value(onShaft, Probes.RUNNING) == 0 && value(onShaft, SPEED) == 0 && !tooMuch(onShaft));
		act(l -> ((Container) l.getBlockEntity(motor)).setItem(0, new ItemStack(Phase1Items.PALLADIUM_INGOT, 16)));
		check("it turns as the motor does", until(100, () -> runs(onShaft) && Math.abs(value(onShaft, SPEED)) == 32));
		check("as Create says: " + read(onShaft), value(onShaft, SPEED) == Math.round(level(l -> CreateSide.speed(l, shaft))));
		long before = value(onShaft, SPEED);
		act(l -> CreateSide.turn(l, motor, -32));
		check("the other way round, the other sign", until(100, () -> value(onShaft, SPEED) == -before));
		act(l -> CreateSide.turn(l, motor, 32));
		check("and back", until(100, () -> value(onShaft, SPEED) == before));
		set(new BlockPos(PRESSES, y, 0), "create:mechanical_press[facing=east]");
		check("a press asks for something", until(100, () -> value(onShaft, STRESS) > 0));
		float[] real = level(l -> CreateSide.stress(l, shaft));
		Measure stress = read(onShaft).measure(STRESS);
		check("stress and capacity are those of the network: " + stress + ", " + real[0] + "/" + real[1], stress.value() == Math.round(real[0]) && stress.most() == Math.round(real[1]) && stress.most() == 128 * 32);
		check("the motor says so too: " + read(onMotor), read(onMotor).kind().equals(McuMod.id("arc_motor")) && value(onMotor, STRESS) == stress.value());
		closeUp("a_shaft", 72, 2.4, 6, 71.5, 0.4, 0.5, 50);
	}

	private void overstress() {
		stand(60.5, 3.5, Vec3.atCenterOf(server));
		long from = level(ServerLevel::getGameTime);
		until(100, () -> level(ServerLevel::getGameTime) - from >= 45); // seen while it was well
		ALERTS.clear();
		row(PRESSES, LAST_PRESS, 0, "create:mechanical_press[facing=east]");
		check("too many presses: it says so", until(200, () -> tooMuch(onShaft)));
		check("all of it has stopped: " + read(onShaft), value(onShaft, Probes.RUNNING) == 0 && value(onShaft, SPEED) == 0);
		Measure stress = read(onShaft).measure(STRESS);
		check("more than there is: " + stress, stress.value() > stress.most());
		check("it is told", until(100, () -> told() > 0));
		row(PRESSES, LAST_PRESS, 0, "create:shaft[axis=x]");
		check("without them, it turns again", until(200, () -> runs(onShaft) && Math.abs(value(onShaft, SPEED)) == 32 && !tooMuch(onShaft)));
	}

	/** A shaft that goes on where nothing is loaded. */
	private void asleep() {
		BlockPos end = new BlockPos(END, y, 0);
		keep(false);
		command("tp @a 2000 " + y + " 0");
		check("the end of the shaft sleeps, the base does not", until(1200, () -> isAsleep(end) && !isAsleep(shaft)));
		check("reading it wakes nothing up", level(l -> {
			if (l.getChunkSource().getChunkNow(end.getX() >> 4, 0) != null) return false;
			Reading reading = Probes.read(l, shaft, net.minecraft.core.Direction.SOUTH);
			return reading.isKnown() && reading.measure(STRESS) != null && l.getChunkSource().getChunkNow(end.getX() >> 4, 0) == null;
		}));
		keep(true);
		check("awake again, it still turns", until(1200, () -> !isAsleep(end)) && until(200, () -> runs(onShaft)));
	}

	private void link() {
		// With what it saves: Create only makes a link of it once it has read that.
		for (BlockPos at : List.of(heard, swapped, blank)) set(at, "create:redstone_link[facing=up,receiver=true,powered=false]{Transmitter:0b}");
		ItemStack first = new ItemStack(Items.DIAMOND), last = new ItemStack(Items.BONE);
		act(l -> {
			CreateSide.frequency(l, heard, first, last);
			CreateSide.frequency(l, swapped, last, first);
		});
		stand(64.5, 3.5, Vec3.atCenterOf(relay));
		check("a level", give(7) == Answer.DONE);
		ctx.waitTicks(10); // on purpose: a relay is heard within a tick or two
		check("a relay nobody has set transmits nothing, even to links nobody has set", links() == 0 && received(blank) == 0);
		click(true, new ItemStack(Items.DIAMOND, 5));
		shot("b_half_set");
		check("one half: it is on the air, once", until(40, () -> links() == 1) && received(heard) == 0);
		check("the item stays in the hand, for both", test(p -> p.getMainHandItem().getCount() == 5) && ctx.computeOnClient(mc -> mc.player.getMainHandItem().getCount()) == 5);
		click(false, new ItemStack(Items.STONE, 5));
		check("a block is not put down against it", test(p -> p.getMainHandItem().getCount() == 5) && level(l -> l.getBlockState(relay.south()).isAir()));
		click(false, new ItemStack(Items.BONE, 5));
		shot("c_set");
		check("both halves: heard " + (heard.getX() - relay.getX()) + " blocks away", until(40, () -> received(heard) == 7) && links() == 1);
		check("not on the same two the other way round, nor without any", received(swapped) == 0 && received(blank) == 0);
		check("another level", give(12) == Answer.DONE && until(40, () -> received(heard) == 12));
		check("off", give(0) == Answer.DONE && until(40, () -> received(heard) == 0) && links() == 1);
		check("on again", give(7) == Answer.DONE && until(40, () -> received(heard) == 7));
		click(false, ItemStack.EMPTY);
		check("an empty hand clears a half", until(40, () -> received(heard) == 0) && links() == 1);
		click(true, ItemStack.EMPTY);
		check("both cleared: nothing of it on the air", until(40, () -> links() == 0));
		shot("d_cleared");
		click(true, new ItemStack(Items.DIAMOND));
		click(false, new ItemStack(Items.BONE));
		check("set again", until(40, () -> received(heard) == 7) && links() == 1);
	}

	/** Its land sleeps for a moment while another link changes, and comes back before the game has let go of it: it is the same relay, that was never removed. */
	private void dozes() {
		BlockPos far = new BlockPos(120, y, 8); // the nearest land that stays loaded without holding that of the relay
		set(far, "create:redstone_link[facing=up,receiver=true,powered=false]{Transmitter:0b}");
		ItemStack first = new ItemStack(Items.DIAMOND), last = new ItemStack(Items.BONE);
		act(l -> CreateSide.frequency(l, far, first, last));
		check("two links hear it", until(40, () -> received(far) == 7 && received(heard) == 7) && links() == 1);
		Object before = level(l -> l.getBlockEntity(relay));
		command("gamemode creative @a");
		command("execute in minecraft:the_nether run tp @a 0 100 0");
		check("nobody is there", until(200, () -> sp.getServer().computeOnServer(s -> s.overworld().players().isEmpty())));
		sp.getServer().runOnServer(s -> s.tickRateManager().requestGameToSprint(1000000)); // no time to spare: it lets go of no land
		command("forceload remove 48 -16 111 15");
		check("its land sleeps", until(1200, () -> isAsleep(relay)));
		act(l -> {
			CreateSide.frequency(l, far, last, first);
			CreateSide.frequency(l, far, first, last);
		});
		check("Create has dropped it", links() == 0);
		keep(true);
		check("it is the same relay again", until(1200, () -> !isAsleep(relay)) && level(l -> l.getBlockEntity(relay)) == before);
		sp.getServer().runOnServer(s -> s.tickRateManager().stopSprinting());
		boolean again = until(100, () -> received(heard) == 7 && received(far) == 7 && links() == 1);
		check("it is heard again, once: " + onTheAir() + ", far " + received(far), again);
		set(far, "minecraft:air");
		command("execute in minecraft:overworld run tp @a 64.5 " + y + " 3.5");
		command("gamemode survival @a");
	}

	private String onTheAir() {
		return "relay " + strength() + " on the air " + links() + " time(s), heard " + received(heard);
	}

	private void leavesNothing() {
		act(l -> l.destroyBlock(relay, false));
		check("broken, it is silent and forgotten", until(40, () -> received(heard) == 0) && links() == 0);
		set(relay, "mcu:jarvis_relay[facing=south]");
		check("another one is not set", until(60, () -> has(relay)) && links() == 0);
		check("it may give any level", sp.getServer().computeOnServer(s -> ((JarvisServerBlockEntity) s.overworld().getBlockEntity(server)).setMode(s.getPlayerList().getPlayers().getFirst(), relay, RelayMode.LEVEL)) == Answer.DONE && give(7) == Answer.DONE);
		click(true, new ItemStack(Items.DIAMOND));
		click(false, new ItemStack(Items.BONE));
		hold(ItemStack.EMPTY);
		check("until it is", until(40, () -> received(heard) == 7) && links() == 1);
		command("forceload remove all");
		command("gamemode creative @a"); // wherever that is over there
		command("execute in minecraft:the_nether run tp @a 0 100 0");
		check("from another world, its land sleeps", until(1200, () -> isAsleep(relay)));
		check("and nothing of it is left on the air", until(1200, () -> {
			if (links() > 0) sp.getServer().runOnServer(s -> s.saveEverything(true, true, true)); // the game only lets go of land when it has time to spare
			return links() == 0;
		}));
		keep(true);
		command("execute in minecraft:overworld run tp @a 64.5 " + y + " 3.5");
		command("gamemode survival @a");
		boolean again = until(1200, () -> received(heard) == 7 && links() == 1);
		check("awake again, it is heard again, once: " + onTheAir(), again);
	}

	private void without() {
		check("a relay has nothing more", level(l -> l.getBlockEntity(relay) instanceof JarvisRelayBlockEntity one && one.output(LINK) == null));
		stand(64.5, 3.5, Vec3.atCenterOf(relay));
		check("it obeys", give(7) == Answer.DONE && strength() == 7);
		set(relay.north().above(), "minecraft:chest");
		check("a sensor reads what there is", level(l -> Probes.read(l, relay.north().above(), null)).kind().equals(Probes.CONTAINER));
		command("data merge block " + relay.getX() + " " + relay.getY() + " " + relay.getZ() + " {outputs:{\"" + LINK + "\":{first:{id:\"minecraft:diamond\",count:1}}}}");
		check("what was set with Create is kept: " + saved(), saved().contains(LINK.toString()) && saved().contains("minecraft:diamond"));
	}

	/** Another day. */
	private void again() {
		command("tp @a 64.5 " + y + " 3.5");
		check("the base works again", until(1200, () -> on() && has(relay)));
		check("the relay gives what it gave", strength() == 7);
		if (!CREATE) {
			check("what was set with Create is still kept", saved().contains(LINK.toString()) && saved().contains("minecraft:diamond"));
			return;
		}
		check("it is heard, once", until(1200, () -> received(heard) == 7 && links() == 1));
		check("the shaft turns, and says so: " + read(onShaft), until(400, () -> runs(onShaft) && Math.abs(value(onShaft, SPEED)) == 32 && value(onShaft, STRESS) != Long.MIN_VALUE));
		check("an order is heard too", give(3) == Answer.DONE && until(40, () -> received(heard) == 3));
	}
}
