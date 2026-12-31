package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.JarvisBase;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Act;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.View;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A base and its server: what is on the cables, what it reads, what it commands, without current, with another server, half of it out of sight,
 * and after a reload. The player owns it here; the others are in the story of the same name for two.
 */
final class JarvisBaseScenes extends HeroScenes {

	/** Told since the last time somebody looked. */
	private static final List<JarvisAlert> ALERTS = new CopyOnWriteArrayList<>();
	private static boolean listening;

	/** All along a cable, north of them: the server, then what it reads and commands, and far to the east the last ones. */
	private final BlockPos server, generator, compressor, wall, chest, cauldron, station, far;

	private JarvisBaseScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		server = new BlockPos(60, y, 0);
		generator = new BlockPos(58, y, -1);
		compressor = new BlockPos(62, y, 0);
		wall = new BlockPos(64, y, 0);
		chest = new BlockPos(66, y, 0);
		cauldron = new BlockPos(68, y, 0);
		station = new BlockPos(70, y, 0);
		far = new BlockPos(114, y, 0);
	}

	static void play(ClientGameTestContext ctx) {
		int ground, failures;
		TestWorldSave save;
		if (!listening) JarvisBases.ALERT.register((base, alert) -> ALERTS.add(alert));
		listening = true;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			JarvisBaseScenes scenes = new JarvisBaseScenes(ctx, sp, ground);
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamemode creative @a"}) scenes.command(command);
			scenes.build();
			scenes.reads();
			scenes.commands();
			scenes.hears();
			scenes.alerts();
			scenes.joins();
			scenes.cut();
			scenes.current();
			scenes.two();
			scenes.outOfSight();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			JarvisBaseScenes scenes = new JarvisBaseScenes(ctx, sp, ground);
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

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private void cables(int from, int to) {
		for (int x = from; x <= to; x++) set(new BlockPos(x, y, -1), "mcu:stark_cable");
	}

	/** On the south of it. */
	private static BlockPos on(BlockPos support) {
		return support.south();
	}

	/** Of the server that is there; null if there is none. */
	private <T> T base(Function<JarvisServerBlockEntity, T> what) {
		return level(l -> l.getBlockEntity(server) instanceof JarvisServerBlockEntity base ? what.apply(base) : null);
	}

	private Device device(BlockPos at) {
		return base(base -> base.device(at));
	}

	private boolean has(BlockPos at) {
		return device(at) instanceof Device device && device.here();
	}

	private Reading read(BlockPos at) {
		return base(base -> base.read(at));
	}

	private boolean reads(BlockPos at, Identifier what, java.util.function.Predicate<Measure> is) {
		return read(at).measure(what) instanceof Measure measure && is.test(measure);
	}

	private boolean is(ServerState state) {
		return base(JarvisServerBlockEntity::state) == state;
	}

	private int strength(BlockPos relay) {
		return level(l -> l.getBlockEntity(relay) instanceof JarvisRelayBlockEntity one ? one.signal().strength() : -1);
	}

	private boolean lit(BlockPos lamp) {
		return level(l -> l.getBlockState(lamp).getValueOrElse(BlockStateProperties.LIT, false));
	}

	private String state(BlockPos at) {
		return level(l -> {
			BlockState state = l.getBlockState(at);
			return state.getProperties().stream().filter(one -> one.getName().equals("state")).findFirst().map(one -> state.getValue(one).toString().toLowerCase(java.util.Locale.ROOT)).orElse("");
		});
	}

	/** Standing there, looking at that point. */
	private void stand(double x, double z, Vec3 to) {
		server(p -> {
			Vec3 way = to.subtract(x, y + p.getEyeHeight(), z);
			p.connection.teleport(x, y, z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		});
		until(60, () -> ctx.computeOnClient(mc -> mc.player.position().distanceTo(new Vec3(x, y, z)) < 0.2));
		ctx.waitTicks(4); // what is aimed at
	}

	private void beside() {
		stand(60.5, 3.5, Vec3.atCenterOf(server));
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

	/** As the screen will ask, and what was answered. */
	private Answer ask(Act act, BlockPos device, int value, String text) {
		View before = ctx.computeOnClient(mc -> JarvisBase.last());
		ctx.runOnClient(mc -> JarvisBase.ask(server, act, device, value, text));
		until(40, () -> ctx.computeOnClient(mc -> JarvisBase.last()) != before);
		return ctx.computeOnClient(mc -> JarvisBase.last() == before || JarvisBase.last() == null ? null : JarvisBase.last().answer().orElse(null));
	}

	private boolean available() {
		return ctx.computeOnClient(mc -> Assistants.available(mc.player));
	}

	private long told(Identifier what) {
		return ALERTS.stream().filter(alert -> alert.what().equals(what)).count();
	}

	/** Two rounds of everything there is to read, at least. */
	private void rounds() {
		long from = level(ServerLevel::getGameTime);
		until(100, () -> level(ServerLevel::getGameTime) - from >= 45);
	}

	private void items(BlockPos at, int stacks) {
		level(l -> {
			Container container = (Container) l.getBlockEntity(at);
			for (int i = 0; i < container.getContainerSize(); i++) container.setItem(i, i < stacks ? new ItemStack(Items.COBBLESTONE, 64) : ItemStack.EMPTY);
			return 0;
		});
	}

	/** A whole suit into the station, with that much left of each piece. */
	private void park(int percent) {
		server(p -> {
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack stack = StationScenes.marked(p.level(), Phase2Suits.MARK_43, piece, 100_000);
				stack.setDamageValue(stack.getMaxDamage() * (100 - percent) / 100);
				pieces.add(stack);
			}
			SuitStationBlockEntity there = (SuitStationBlockEntity) p.level().getBlockEntity(station);
			if (!there.accept(p.getUUID(), pieces)) McuMod.LOGGER.error("[check] the station took no suit");
		});
	}

	// ------------------------------------------------------------------------------------------------ in order

	private void build() {
		stand(84.5, 3.5, Vec3.atBottomCenterOf(server));
		check("all of the land is there", until(600, () -> level(l -> l.isLoaded(server.west(12)) && l.isLoaded(far.east(4)))));
		command("fill 48 " + (y - 1) + " -8 118 " + (y - 1) + " 8 minecraft:smooth_stone");
		hold(new ItemStack(StarkBlocks.JARVIS_SERVER));
		stand(60.5, 3.5, Vec3.atBottomCenterOf(server));
		use();
		check("the server is put down, two blocks high, and belongs to whoever did it", until(40, () -> test(p -> p.level().getBlockEntity(server) instanceof JarvisServerBlockEntity base && base.owner().equals(p.getUUID())))
				&& level(l -> l.getBlockState(server.above()).is(StarkBlocks.JARVIS_SERVER)));
		check("without current, it is off", is(ServerState.OFF) && state(server).equals("off"));
		hold(ItemStack.EMPTY);

		cables(59, 114);
		set(generator, "mcu:arc_generator[facing=south,reactor=3]"); // the new element: no palladium
		set(compressor, "mcu:oxygen_compressor");
		set(wall, "minecraft:stone");
		set(chest, "minecraft:chest[facing=north]");
		set(cauldron, "minecraft:water_cauldron[level=2]");
		hold(new ItemStack(StarkBlocks.STATION));
		stand(70.5, 3.5, Vec3.atBottomCenterOf(station));
		use();
		hold(ItemStack.EMPTY);
		set(far, "minecraft:stone");
		set(on(far), "mcu:jarvis_speaker[facing=south]");
		set(far.below().south(), "minecraft:smooth_stone");
		set(far.west(2), "minecraft:stone");
		set(on(far.west(2)), "mcu:jarvis_relay[facing=south]");
		set(on(wall), "mcu:jarvis_relay[facing=south]");
		set(on(wall).east(), "minecraft:redstone_lamp");
		set(on(wall).south(), "minecraft:redstone_wire");
		set(on(chest), "mcu:jarvis_sensor[facing=south]");
		set(on(cauldron), "mcu:jarvis_sensor[facing=south]");
		set(on(compressor), "mcu:jarvis_sensor[facing=south]");
		set(generator.west(), "mcu:jarvis_sensor[facing=west]");

		check("with current, it starts by itself", until(600, () -> is(ServerState.ON)));
		check("its lamps say so", until(40, () -> state(server).equals("on")));
		for (BlockPos at : List.of(on(wall), on(chest), on(cauldron), on(compressor), generator.west(), station)) check("known: " + level(l -> l.getBlockState(at).getBlock().getName().getString()) + " at " + at.toShortString(), until(80, () -> has(at)));
		check("nothing else: " + base(b -> b.devices().size()), base(b -> b.devices().size()) == 8 && has(on(far)) && has(on(far.west(2))));
		check("a relay draws no cable towards it", level(l -> !l.getBlockState(new BlockPos(64, y, -1)).getValue(BlockStateProperties.SOUTH)));
		check("the speaker is on", until(60, () -> state(on(far)).equals("on")));
		closeUp("a_base", 66, 5, 11, 65, 0.5, 0, 60);
	}

	private void reads() {
		items(chest, 9);
		park(80);
		check("the generator: " + read(generator.west()), until(80, () -> reads(generator.west(), Probes.RUNNING, Measure::isOn)) && reads(generator.west(), Probes.OUTPUT, m -> m.most() == 480));
		check("it burns nothing", read(generator.west()).measure(Probes.PALLADIUM) == null);
		check("the chest, a third full: " + read(on(chest)), reads(on(chest), Probes.ITEMS, m -> m.value() == 9 * 64 && m.percent() == 33));
		check("the cauldron by its comparator: " + read(on(cauldron)), read(on(cauldron)).kind().equals(Probes.COMPARATOR) && reads(on(cauldron), Probes.SIGNAL, m -> m.value() == 2));
		check("the compressor by its current: " + read(on(compressor)), until(200, () -> reads(on(compressor), Probes.ENERGY, m -> m.value() > 0 && m.most() == 4000)));
		check("the station without a sensor: " + read(station), reads(station, Probes.CHARGE, m -> m.value() >= 100_000) && reads(station, Probes.CONDITION, m -> Math.abs(m.value() - 80) <= 1));
		check("a sensor says that all is well", until(60, () -> state(on(chest)).equals("ok")));
		set(generator, "mcu:arc_generator[facing=south,reactor=1]");
		check("another reactor is another reading at once: " + read(generator.west()), read(generator.west()).measure(Probes.PALLADIUM) != null && !reads(generator.west(), Probes.RUNNING, Measure::isOn));
		set(generator, "mcu:arc_generator[facing=south,reactor=3]");
		set(chest, "minecraft:chest[facing=north]{LootTable:\"minecraft:chests/simple_dungeon\"}");
		check("a treasure is not looked at, nor made", read(on(chest)).state() == Reading.State.UNKNOWN && level(l -> l.getBlockEntity(chest).saveCustomOnly(l.registryAccess()).toString().contains("simple_dungeon")));
		command("data remove block " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " LootTable");
		items(chest, 9);
		check("once open, it is", read(on(chest)).isKnown());
	}

	private void commands() {
		BlockPos relay = on(wall), lamp = relay.east();
		beside();
		check("a name is cleaned: " + ask(Act.NAME, relay, 0, " §cPorte  du hangar "), "Porte du hangar".equals(device(relay).name()));
		check("nobody else has it", ask(Act.NAME, on(chest), 0, "porte du HANGAR") == Answer.NAME_TAKEN);
		check("a name nobody can say", ask(Act.NAME, on(chest), 0, "!!") == Answer.NAME_BAD);
		check("found by its name, however it is written", relay.equals(base(b -> b.named("PORTE du hangar")).pos()));
		check("on", ask(Act.ON, relay, 0, "") == Answer.DONE && until(20, () -> lit(lamp)) && strength(relay) == 15);
		check("on already", ask(Act.ON, relay, 0, "") == Answer.ALREADY);
		check("off", ask(Act.OFF, relay, 0, "") == Answer.DONE && until(20, () -> !lit(lamp)));
		check("a pulse", ask(Act.MODE, relay, RelayMode.PULSE.ordinal(), "") == Answer.DONE && ask(Act.PULSE, relay, 60, "") == Answer.DONE && ask(Act.ON, relay, 0, "") == Answer.DONE && until(20, () -> lit(lamp)));
		check("which ends by itself", until(100, () -> strength(relay) == 0 && !lit(lamp)));
		ask(Act.MODE, relay, RelayMode.LEVEL.ordinal(), "");
		check("a level", ask(Act.LEVEL, relay, 7, "") == Answer.DONE && until(20, () -> level(l -> l.getBlockState(relay.south()).getValue(BlockStateProperties.POWER)) == 7));
		check("nothing there", ask(Act.ON, relay.above(3), 0, "") == Answer.GONE);
		stand(90.5, 3.5, Vec3.atCenterOf(server));
		check("nobody answers a screen from so far", ask(Act.OFF, relay, 0, "") == null && strength(relay) == 7);
	}

	private void hears() {
		stand(90.5, 3.5, Vec3.atCenterOf(server));
		check("in between, nobody listens", until(60, () -> !available()));
		stand(114.5, 6.5, Vec3.atCenterOf(on(far)));
		check("near the speaker, without a helmet or glasses", until(60, this::available) && test(p -> !Assistants.shows(p)));
		check("its game knows what can be named", ctx.computeOnClient(mc -> JarvisBase.hearing() != null && JarvisBase.hearing().names().contains("Porte du hangar") && JarvisBase.hearing().suits()));
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis status report");
		});
		check("it answers", until(200, () -> ctx.computeOnClient(mc -> AssistantHud.last()) != null));
		beside();
		check("and near the server itself", until(60, this::available));
	}

	private void alerts() {
		rounds();
		ALERTS.clear();
		items(chest, 0);
		check("an empty chest is told", until(100, () -> told(JarvisAlert.STORAGE_EMPTY) == 1));
		check("its sensor warns", until(40, () -> state(on(chest)).equals("warning")));
		rounds();
		items(chest, 9);
		rounds();
		items(chest, 0);
		rounds();
		check("once: " + ALERTS.size(), told(JarvisAlert.STORAGE_EMPTY) == 1);
		items(chest, 9);
		level(l -> {
			for (SuitPart part : SuitPart.values()) ((SuitStationBlockEntity) l.getBlockEntity(station)).release(part);
			return 0;
		});
		rounds();
		check("no suit any more: " + read(station), read(station).measure(Probes.CHARGE) == null);
		park(20);
		check("a suit that comes back damaged is told", until(100, () -> told(JarvisAlert.SUIT_DAMAGED) == 1));
		rounds();
		check("once too", told(JarvisAlert.SUIT_DAMAGED) == 1);
	}

	/** By what it is fixed to, and by nothing else. */
	private void joins() {
		BlockPos stone = new BlockPos(74, y, 1), relay = stone.south();
		set(stone, "minecraft:stone");
		set(relay, "mcu:jarvis_relay[facing=south]");
		ctx.waitTicks(20); // on purpose: long enough for a network to find it, if it was next to one
		check("not next to a cable: not on the network", device(relay) == null);
		set(new BlockPos(74, y, 0), "mcu:stark_cable");
		check("a cable behind the wall is enough", until(60, () -> has(relay)));
		set(new BlockPos(74, y, 0), "minecraft:air");
		check("without it, no more", until(60, () -> device(relay) == null));
		set(stone.above(), "mcu:stark_cable");
		set(stone.above().north(), "mcu:stark_cable");
		set(new BlockPos(74, y + 1, -1), "mcu:stark_cable");
		check("one that touches the top of it as well", until(60, () -> has(relay)));
		beside();
		check("it has a name", ask(Act.NAME, relay, 0, "Grille") == Answer.DONE);
		command("kill @e[type=item]");
		set(stone, "minecraft:air");
		check("without a wall it falls", until(60, () -> level(l -> l.getBlockState(relay).isAir())));
		ItemStack fallen = level(l -> l.getEntitiesOfClass(ItemEntity.class, new AABB(relay).inflate(4)).stream().map(ItemEntity::getItem).filter(stack -> stack.is(StarkBlocks.JARVIS_RELAY.asItem())).findFirst().map(ItemStack::copy).orElse(ItemStack.EMPTY));
		check("with its name", !fallen.isEmpty() && fallen.get(DataComponents.CUSTOM_NAME) != null && fallen.get(DataComponents.CUSTOM_NAME).getString().equals("Grille"));
		check("and is forgotten", until(60, () -> device(relay) == null));
		set(stone, "minecraft:stone");
		hold(fallen);
		stand(74.5, 4.5, Vec3.atCenterOf(stone));
		use();
		check("put back, it has its name again", until(60, () -> has(relay) && device(relay).name().equals("Grille")));
		set(relay, "minecraft:air");
		hold(ItemStack.EMPTY);
		command("kill @e[type=item]");
	}

	private void cut() {
		set(new BlockPos(67, y, -1), "minecraft:air");
		check("beyond the cut, nothing is left", until(60, () -> device(on(cauldron)) == null && device(station) == null && device(on(far)) == null));
		check("before it, everything", has(on(wall)) && has(on(chest)));
		check("what is cut off goes out", until(60, () -> state(on(cauldron)).equals("off") && state(on(far)).equals("off")));
		stand(114.5, 6.5, Vec3.atCenterOf(on(far)));
		check("its speaker hears nobody", until(60, () -> !available()));
		set(new BlockPos(67, y, -1), "mcu:stark_cable");
		check("joined again, all of it is back", until(60, () -> has(on(cauldron)) && has(station) && has(on(far))));
		check("and listens", until(60, this::available));
	}

	private void current() {
		beside();
		check("its reserve is full (" + base(JarvisServerBlockEntity::reserve) + ")", until(1200, () -> base(JarvisServerBlockEntity::reserve) == 1200));
		ALERTS.clear();
		set(generator.above(), "minecraft:redstone_block");
		check("the generator is held", until(60, () -> reads(generator.west(), Probes.RUNNING, m -> !m.isOn())));
		check("without current, it goes on alone", until(400, () -> is(ServerState.RESERVE)) && state(server).equals("reserve"));
		check("it says so", told(JarvisAlert.ON_RESERVE) == 1);
		check("it still listens and obeys", available() && ask(Act.LEVEL, on(wall), 9, "") == Answer.DONE);
		check("then goes out", until(1600, () -> is(ServerState.OFF)));
		check("having said so once", told(JarvisAlert.ON_RESERVE) == 1);
		check("speakers and sensors with it", until(60, () -> state(on(far)).equals("off") && state(on(chest)).equals("off") && !available()));
		check("a sensor says nothing", read(on(chest)).state() == Reading.State.OFF);
		check("a relay does not move", ask(Act.OFF, on(wall), 0, "") == Answer.NO_CURRENT && strength(on(wall)) == 9);
		set(generator.above(), "minecraft:air");
		check("with current, it comes back by itself", until(600, () -> is(ServerState.ON)));
		check("and everything with it", until(60, () -> state(on(far)).equals("on") && state(on(chest)).equals("ok") && available()) && strength(on(wall)) == 9);
	}

	private void two() {
		BlockPos other = new BlockPos(72, y, 0);
		hold(new ItemStack(StarkBlocks.JARVIS_SERVER));
		stand(72.5, 3.5, Vec3.atBottomCenterOf(other));
		use();
		hold(ItemStack.EMPTY);
		check("a second server says that there is one", until(100, () -> level(l -> l.getBlockEntity(other) instanceof JarvisServerBlockEntity base && base.state() == ServerState.SECOND && server.equals(base.older()) && base.devices().isEmpty())));
		check("the first one does not care", is(ServerState.ON) && has(on(wall)));
		set(server, "minecraft:air");
		check("without the first, it takes its place", until(1200, () -> level(l -> l.getBlockEntity(other) instanceof JarvisServerBlockEntity base && base.state() == ServerState.ON && base.device(on(wall)) != null && base.device(on(wall)).name().equals("Porte du hangar"))));
		set(other, "minecraft:air");
		hold(new ItemStack(StarkBlocks.JARVIS_SERVER));
		stand(60.5, 3.5, Vec3.atBottomCenterOf(server));
		use();
		hold(ItemStack.EMPTY);
		check("a new one finds them all", until(1200, () -> is(ServerState.ON) && has(on(wall)) && has(on(far.west(2)))));
	}

	private void outOfSight() {
		BlockPos away = on(far.west(2));
		beside();
		check("the far relay has a name", ask(Act.NAME, away, 0, "Loin") == Answer.DONE);
		ask(Act.NAME, on(chest), 0, "Coffre");
		command("forceload add " + server.getX() + " " + server.getZ());
		server(p -> p.connection.teleport(2000, y, 0, 0, 0));
		check("its land sleeps, that of the server does not", until(1200, () -> level(l -> l.getChunkSource().getChunkNow(away.getX() >> 4, away.getZ() >> 4) == null && l.getChunkSource().getChunkNow(server.getX() >> 4, 0) != null)));
		check("the server goes on", is(ServerState.ON) && base(JarvisServerBlockEntity::works));
		check("the relay is out of sight, and still has its name", until(60, () -> device(away) instanceof Device device && !device.here() && device.name().equals("Loin") && device.kind() == DeviceKind.RELAY));
		check("nothing is made up of what is there", level(l -> l.getChunkSource().getChunkNow(away.getX() >> 4, away.getZ() >> 4) == null));
		check("what is near is still read: " + read(on(chest)), reads(on(chest), Probes.ITEMS, m -> m.value() == 9 * 64));
		command("forceload remove all");
		beside();
		check("back in sight", until(1200, () -> has(away)));
	}

	/** Another day. */
	private void again() {
		beside();
		check("it is still there and works", until(400, () -> base(JarvisServerBlockEntity::state) == ServerState.ON));
		check("it is still theirs", test(p -> p.level().getBlockEntity(server) instanceof JarvisServerBlockEntity base && base.owner().equals(p.getUUID())));
		check("everything is back", until(600, () -> has(on(wall)) && has(on(chest)) && has(station) && has(on(far)) && has(on(far.west(2)))));
		check("with its names", device(on(wall)).name().equals("Porte du hangar") && device(on(chest)).name().equals("Coffre") && device(on(far.west(2))).name().equals("Loin"));
		check("the relay is as it was left: " + strength(on(wall)), strength(on(wall)) == 9);
		check("the chest says the truth", reads(on(chest), Probes.ITEMS, m -> m.value() == 9 * 64));
		check("and it listens", until(100, this::available));
	}
}
