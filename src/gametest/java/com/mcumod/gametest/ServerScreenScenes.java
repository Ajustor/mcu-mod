package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.assistant.voice.NameCheck;
import com.mcumod.client.assistant.voice.NameCheck.State;
import com.mcumod.client.assistant.voice.NameCheck.Verdict;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.jarvis.JarvisServerScreen;
import com.mcumod.client.gui.jarvis.NameField;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Act;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Entry;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.View;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import com.mcumod.phases.stark.jarvis.Right;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.jarvis.talk.Departures;
import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.Routine.Step;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The screen of a JARVIS server: first on a real one, where each control must change what it says it does; then before a server that only says what
 * the scene wants and writes down what it is asked, for all the bases one cannot build here, in both languages and at every size.
 */
final class ServerScreenScenes extends HeroScenes {

	/** One thing that was asked. */
	private record Asked(String what, BlockPos device, int value, String text, Routine routine) {
	}

	private static final String OWNER = "TonyStark";

	private final List<Asked> asked = new CopyOnWriteArrayList<>();
	private final JarvisServerScreen.Link writes = new JarvisServerScreen.Link() {
		@Override
		public void ask(BlockPos server, Act act, BlockPos device, int value, String text) {
			if (act != Act.LOOK) asked.add(new Asked(act.name(), device, value, text, null));
			else if (!mute && Minecraft.getInstance().gui.screen() instanceof JarvisServerScreen screen) screen.told(says);
		}

		@Override
		public void routine(BlockPos server, RoutinePayloads.Act act, String which, Routine routine) {
			asked.add(new Asked("ROUTINE_" + act, server, 0, which, routine));
		}
	};
	private final BlockPos server, relay, sensor;
	/** What it answers when it is looked at, and whether it still does. */
	private View says;
	private boolean mute;

	private ServerScreenScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		server = new BlockPos(60, y, 0);
		relay = new BlockPos(64, y, 1);
		sensor = new BlockPos(66, y, 1);
	}

	static void play(ClientGameTestContext ctx) {
		Function<String, Verdict> ears = NameField.judge;
		int usual = ctx.computeOnClient(mc -> mc.options.guiScale().get());
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ServerScreenScenes scenes = new ServerScreenScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamemode creative @a"}) scenes.command(command);
			ctx.runOnClient(mc -> NameField.judge = ServerScreenScenes::judge);
			scenes.size(1920, 1080, 3);
			scenes.language("en_us");
			scenes.build();
			scenes.real();
			scenes.asks();
			scenes.typing();
			scenes.routines();
			scenes.guest();
			scenes.pictures();
			scenes.close();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		} finally {
			ctx.runOnClient(mc -> {
				NameField.judge = ears;
				ModLanguage.choose("");
				mc.options.guiScale().set(usual);
				mc.resizeGui();
			});
			ctx.getInput().resizeWindow(854, 480);
		}
	}

	/** No dictionary here: what it would say of a few names. */
	private static Verdict judge(String name) {
		String said = name.toLowerCase(java.util.Locale.ROOT);
		if (said.contains("gymkhana")) return new Verdict(State.UNHEARD, List.of("gymkhana"), said.startsWith("un ") ? "le grand gymnase des demoiselles" : name.replaceAll("(?i)gymkhana", "gymnase"));
		if (said.contains("zorglub")) return new Verdict(State.UNHEARD, List.of("zorglub"), null);
		if (said.contains("casque")) return new Verdict(State.TAKEN, List.of(), null);
		if (said.contains("muet")) return new Verdict(State.NO_MODEL, List.of(), null);
		return new Verdict(NameCheck.State.HEARD, List.of(), null);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private <T> T base(Function<JarvisServerBlockEntity, T> what) {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockEntity(server) instanceof JarvisServerBlockEntity base ? what.apply(base) : null);
	}

	private RelaySignal signal() {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockEntity(relay) instanceof JarvisRelayBlockEntity one ? one.signal() : RelaySignal.NEW);
	}

	private void size(int width, int height, int scale) {
		ctx.getInput().resizeWindow(width, height);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		check(width + " x " + height + " at " + scale, until(40, () -> ctx.computeOnClient(mc -> mc.getWindow().getGuiScale() == scale)));
	}

	private void language(String code) {
		ctx.runOnClient(mc -> ModLanguage.choose(code));
	}

	private String words(String key, Object... with) {
		return ctx.computeOnClient(mc -> Component.translatable(key, with).getString());
	}

	private String ours(String key, Object... with) {
		return words("screen.mcu.jarvis_" + key, with);
	}

	private boolean isOpen() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof JarvisServerScreen);
	}

	/** What the screen has under that name and can be used now. */
	private <T> T widget(String text, int nth, Function<AbstractWidget, T> what) {
		return ctx.computeOnClient(mc -> {
			if (!(mc.gui.screen() instanceof JarvisServerScreen screen)) return null;
			int left = nth;
			for (var child : screen.children()) if (child instanceof AbstractWidget one && one.visible && one.getMessage().getString().equals(text) && left-- == 0) return what.apply(one);
			return null;
		});
	}

	private boolean isThere(String text) {
		return widget(text, 0, one -> true) != null;
	}

	/** Or will be, in a moment. */
	private boolean has(String text) {
		return until(20, () -> isThere(text));
	}

	private boolean hasNo(String text) {
		return until(20, () -> !isThere(text));
	}

	/** Lists slide: it is where it will stay. */
	private void still(String text, int nth) {
		for (int i = 0; i < 40; i++) {
			Integer before = widget(text, nth, AbstractWidget::getY);
			ctx.waitTicks(1);
			if (before == null || before.equals(widget(text, nth, AbstractWidget::getY))) return;
		}
	}

	/** The real cursor on it. @param along from 0 at its left to 1 at its right */
	private boolean point(String text, int nth, double along) {
		until(20, () -> widget(text, nth, one -> true) != null);
		still(text, nth);
		double[] spot = widget(text, nth, one -> new double[] {one.getX() + one.getWidth() * along, one.getY() + one.getHeight() / 2.0});
		if (spot == null) {
			check("there is \"" + text + "\"", false);
			return false;
		}
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(spot[0] * scale, spot[1] * scale);
		ctx.waitTicks(1);
		return true;
	}

	private void press(String text) {
		press(text, 0, 0.5);
	}

	private void press(String text, int nth, double along) {
		if (!point(text, nth, along)) return;
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
	}

	/** Instead of what is in that field. */
	private void write(String field, String text) {
		press(field, 0, 0.5);
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof JarvisServerScreen screen && screen.getFocused() instanceof EditBox box) box.setValue("");
		});
		ctx.getInput().typeChars(text);
		check("\"" + text + "\" is written in \"" + field + "\"", until(20, () -> text.equals(written(field))));
	}

	private String written(String field) {
		return widget(field, 0, one -> one instanceof EditBox box ? box.getValue() : null);
	}

	private void close() {
		for (int i = 0; i < 3 && isOpen(); i++) {
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);
		}
		check("it closes", !isOpen());
	}

	/** That this alone was asked since the last time one looked. */
	private void only(String what, Asked expected) {
		boolean right = until(40, () -> !asked.isEmpty()) && asked.equals(List.of(expected));
		check(what + ": " + asked, right);
		asked.clear();
	}

	private void only(String what, Act act, BlockPos device, int value, String text) {
		only(what, new Asked(act.name(), device, value, text, null));
	}

	private void only(String what, RoutinePayloads.Act act, String which, Routine routine) {
		only(what, new Asked("ROUTINE_" + act, server, 0, which, routine));
	}

	// ------------------------------------------------------------------------------------------------ a server that says what one wants

	private void show(View view) {
		says = quiet(view);
		ctx.setScreen(() -> new JarvisServerScreen(view, writes));
		ctx.waitTicks(3);
		asked.clear(); // what the one before had still to ask
	}

	private static View quiet(View view) {
		return new View(view.server(), view.owner(), view.right(), view.state(), view.reserve(), view.older(), view.assistant(), view.left(), view.friends(), view.devices(), false, Optional.empty());
	}

	private void tell(View view) {
		says = quiet(view);
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof JarvisServerScreen screen) screen.told(view);
		});
	}

	private void tell(List<Routine> routines, Answer answer) {
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof JarvisServerScreen screen) screen.told(new RoutinePayloads.View(server, routines, Optional.ofNullable(answer)));
		});
		ctx.waitTicks(2);
	}

	private View view(Right right, ServerState state, List<Entry> devices, Answer answer) {
		List<Friend> friends = new ArrayList<>();
		for (String name : new String[] {"Pepper", "Rhodey", "Happy", "Peter_Parker", "Harley", "MariaHill_1234567", "Nick"}) friends.add(new Friend(new UUID(7, name.hashCode()), name.length() > 16 ? name.substring(0, 16) : name));
		return new View(server, right == Right.MANAGE ? ctx.computeOnClient(mc -> mc.player.getPlainTextName()) : OWNER, right, state, 42 * 20, state == ServerState.SECOND ? Optional.of(new BlockPos(-1204, 71, 3388)) : Optional.empty(),
				"jarvis", devices.size() >= 64 ? 3 : 0, friends, devices, false, Optional.ofNullable(answer));
	}

	private View owner(List<Entry> devices) {
		return view(Right.MANAGE, ServerState.ON, devices, null);
	}

	private BlockPos at(int index) {
		return new BlockPos(100 + index, y + 2, 7);
	}

	private Entry relay(int index, String name, RelayMode mode, int strength) {
		return new Entry(new Device(DeviceKind.RELAY, at(index), name, true), Optional.of(new RelaySignal(mode, 20, strength, RelaySignal.FULL, 0)), Reading.NOTHING);
	}

	private Entry sensor(int index, String name, Reading reading) {
		return new Entry(new Device(DeviceKind.SENSOR, at(index), name, true), Optional.empty(), reading);
	}

	private List<Entry> five() {
		return List.of(relay(0, "Portail du hangar", RelayMode.LEVER, 15), relay(1, "", RelayMode.LEVEL, 7),
				sensor(2, "Générateur", Reading.of(Probes.ARC_GENERATOR, List.of(Measure.flag(Probes.RUNNING, true), Measure.amount(Probes.OUTPUT, 320, 480), Measure.amount(Probes.PALLADIUM, 4, 60)), List.of(JarvisAlert.PALLADIUM_LOW))),
				sensor(3, "Batterie principale", Reading.of(Probes.STORAGE, List.of(Measure.amount(Probes.ENERGY, 1_250_000, 4_000_000)), List.of())),
				new Entry(new Device(DeviceKind.SPEAKER, at(4), "", true), Optional.empty(), Reading.NOTHING));
	}

	private List<Entry> withPod(Departures.Chosen chosen) {
		List<Entry> all = new ArrayList<>(five());
		all.add(new Entry(new Device(DeviceKind.POD_STATION, at(65), "", true), Optional.empty(), Reading.of(Probes.POD_STATION, List.of(Measure.text(Probes.SUIT, Component.literal("Mark VII")), Measure.text(Probes.POD, Component.translatable("measure.mcu.pod.ready")),
				Measure.amount(Probes.CHARGE, 80, 100), Measure.amount(Probes.CONDITION, 100, 100)), List.of()), Optional.of(chosen)));
		return all;
	}

	private List<Entry> many() {
		List<Entry> all = new ArrayList<>(five());
		all.add(new Entry(new Device(DeviceKind.STATION, at(5), "", true), Optional.empty(), Reading.of(Probes.SUIT_STATION, List.of(Measure.text(Probes.SUIT, Component.literal("Mark 43")), Measure.amount(Probes.CHARGE, 80, 100), Measure.amount(Probes.CONDITION, 38, 100)), List.of(JarvisAlert.SUIT_DAMAGED))));
		all.add(new Entry(new Device(DeviceKind.RELAY, at(6), "Mine du nord", false), Optional.empty(), Reading.UNKNOWN));
		all.add(sensor(7, "Coffre de la grande salle nord", Reading.of(Probes.CONTAINER, List.of(Measure.amount(Probes.ITEMS, 1200, 3456)), List.of())));
		all.add(sensor(8, "Mur", Reading.NOTHING));
		all.add(sensor(64, "Arbre de la scierie", Reading.of(Probes.ARC_GENERATOR, List.of(Measure.flag(Probes.RUNNING, false), Measure.amount(Probes.OUTPUT, 12_800, 16_384)), List.of(JarvisAlert.OVERSTRESSED))));
		for (int i = 9; i < 63; i++) all.add(i % 2 == 0 ? relay(i, "Lampe " + i, RelayMode.values()[i % 3], i % 4 == 0 ? 15 : 0) : sensor(i, "Cuve " + i, Reading.of(Probes.COMPARATOR, List.of(Measure.amount(Probes.SIGNAL, i % 16, 15)), List.of())));
		return all;
	}

	private List<Routine> some(int count) {
		List<Routine> all = new ArrayList<>();
		all.add(new Routine("mode nuit", twelve()));
		for (int i = 1; i < count; i++) all.add(new Routine(i == 1 ? "tout éteindre" : "routine " + i, List.of(Step.relay(Kind.OFF, at(0)))));
		return List.copyOf(all.subList(0, count));
	}

	/** One of each, a relay that is gone among them. */
	private List<Step> twelve() {
		return List.of(Step.relay(Kind.ON, at(0)), Step.level(at(1), 9), Step.relay(Kind.TOGGLE, at(40)), Step.suit(Kind.SUIT_CALL, ""), Step.suit(Kind.SUIT_PROTECT, "mark43"), Step.suit(Kind.SUIT_HOME, "mark46"),
				Step.relay(Kind.OFF, at(0)), Step.relay(Kind.ON, at(1)), Step.level(at(40), 3), Step.relay(Kind.TOGGLE, at(0)), Step.relay(Kind.OFF, at(1)), Step.suit(Kind.SUIT_HOME, ""));
	}

	private String routinesTab(int count) {
		return ours("routines_count", count);
	}

	// ------------------------------------------------------------------------------------------------ a real one

	private void build() {
		command("fill 48 " + (y - 1) + " -8 76 " + (y - 1) + " 8 minecraft:smooth_stone");
		server(p -> {
			p.connection.teleport(60.5, y, 3.5, 180, 30);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarkBlocks.JARVIS_SERVER));
		});
		check("beside it", until(60, () -> ctx.computeOnClient(mc -> mc.player.position().distanceTo(new Vec3(60.5, y, 3.5)) < 0.2 && !mc.player.getMainHandItem().isEmpty())));
		look(Vec3.atBottomCenterOf(server));
		use();
		check("it is put down", until(40, () -> base(b -> true) != null));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		until(40, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().isEmpty()));
		for (int x = 59; x <= 68; x++) set(new BlockPos(x, y, -1), "mcu:stark_cable");
		set(new BlockPos(58, y, -1), "mcu:arc_generator[facing=south,reactor=3]");
		set(relay.north(), "minecraft:stone");
		set(relay, "mcu:jarvis_relay[facing=south]");
		set(sensor.north(), "minecraft:water_cauldron[level=2]");
		set(sensor, "mcu:jarvis_sensor[facing=south]");
		check("it has current and knows both", until(600, () -> base(b -> b.state() == ServerState.ON && b.device(relay) != null && b.device(sensor) != null)));
	}

	private void look(Vec3 to) {
		server(p -> {
			Vec3 way = to.subtract(p.getEyePosition());
			p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		});
		ctx.waitTicks(6); // what is aimed at
	}

	private void use() {
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(4);
	}

	private void real() {
		look(Vec3.atCenterOf(server));
		use();
		check("a click on the server opens its screen", until(40, this::isOpen));
		if (!isOpen()) return;
		check("both devices are counted", until(40, () -> isThere(ours("devices", 2))));
		String unnamed = words("jarvis.mcu.unnamed.relay", relay.getX(), relay.getY(), relay.getZ());
		press(ours("switch", unnamed));
		check("the switch turns the relay on", until(40, () -> signal().strength() == RelaySignal.FULL));
		press(unnamed);
		write(ours("name"), "gate");
		press(ours("rename"));
		check("the pencil names it", until(40, () -> base(b -> b.device(relay).name()).equals("gate")) && until(40, () -> isThere("gate")));
		press(ours("mode.level"));
		check("its mode is set", until(40, () -> signal().mode() == RelayMode.LEVEL) && until(40, () -> widget(ours("level"), 1, one -> true) != null));
		press(ours("level"), 1, 0.4);
		check("its level is set: " + signal().strength(), until(60, () -> signal().strength() > 0 && signal().strength() < RelaySignal.FULL));
		press(ours("mode.pulse"));
		until(40, () -> isThere(ours("longer")));
		int length = signal().length();
		press(ours("longer"));
		check("its pulse is longer", until(60, () -> signal().length() > length));
		shot("server_01_real");

		press(ours("routines"));
		check("the tab asks for the routines", until(80, () -> isThere(routinesTab(0))));
		press(ours("new_routine"));
		write(ours("name"), "night mode");
		press(ours("add"));
		press(ours("save"));
		check("a routine is saved", until(60, () -> isThere(routinesTab(1))));
		press(ours("back"));
		check("and is in the list", has("night mode"));
		press("night mode");
		press(ours("delete"));
		press(ours("sure"));
		check("then taken away", until(60, () -> isThere(routinesTab(0))));

		press(ours("access"));
		press("FRIDAY");
		check("the assistant is another one", until(40, () -> base(JarvisServerBlockEntity::assistant).equals("friday")));
		press("JARVIS");
		until(40, () -> base(JarvisServerBlockEntity::assistant).equals("jarvis"));
		write(words("screen.mcu.dome_name"), "Nobody_there");
		press(words("screen.mcu.dome_add"));
		check("a refusal is said", until(40, () -> Answer.NOBODY.words().getString().equals(ctx.computeOnClient(mc -> mc.gui.screen() instanceof JarvisServerScreen screen && screen.said() != null ? screen.said().getString() : ""))));
		check("and the name stays to be corrected", "Nobody_there".equals(written(words("screen.mcu.dome_name"))));
		check("the refusal goes away", until(100, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof JarvisServerScreen screen && screen.said() == null)));
		close();
	}

	// ------------------------------------------------------------------------------------------------ what each control asks

	private void asks() {
		show(owner(five()));
		press(ours("switch", "Portail du hangar"));
		only("the switch", Act.TOGGLE, at(0), 0, "");
		press("Portail du hangar");
		press(ours("mode.pulse"));
		only("the mode", Act.MODE, at(0), RelayMode.PULSE.ordinal(), "");
		write(ours("name"), "Portail du gymkhana");
		check("another name is offered", until(20, () -> isThere(ours("instead", "gymnase"))));
		shot("server_02_name_unheard");
		press(ours("instead", "gymnase"));
		check("and taken", "Portail du gymnase".equals(written(ours("name"))));
		press(ours("name"));
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		only("Enter in the name", Act.NAME, at(0), 0, "Portail du gymnase");
		String level = words("jarvis.mcu.unnamed.relay", at(1).getX(), at(1).getY(), at(1).getZ());
		press(level);
		check("one is open at a time", hasNo(ours("longer")) && widget(ours("name"), 1, one -> true) == null);
		press(ours("level"), 1, 0.01);
		only("the bar", Act.LEVEL, at(1), 0, "");

		press(ours("access"));
		press(ours("dismiss", "Rhodey"));
		only("a cross", Act.DISMISS, server, 0, "Rhodey");
		press("EDITH");
		only("an assistant", Act.ASSISTANT, server, 0, "edith");
		write(words("screen.mcu.dome_name"), "Natasha");
		press(words("screen.mcu.dome_add"));
		only("somebody new", Act.INVITE, server, 0, "Natasha");
		tell(view(Right.MANAGE, ServerState.ON, five(), Answer.DONE));
		check("once they are in, the field is free", "".equals(written(words("screen.mcu.dome_name"))));
	}

	/** The server goes on talking while one reads and types. */
	private void typing() {
		show(owner(many()));
		press("Lampe 10");
		press(ours("name"));
		ctx.getInput().typeChars(" bis");
		still("Lampe 10", 0);
		int[] before = widget("Lampe 10", 0, one -> new int[] {one.getX(), one.getY()});
		List<Entry> less = new ArrayList<>(many());
		less.remove(2);
		tell(owner(less));
		ctx.waitTicks(1);
		ctx.getInput().typeChars("!");
		check("what is typed stays, and goes on: " + written(ours("name")), until(20, () -> "Lampe 10 bis!".equals(written(ours("name")))));
		check("the row does not move under the mouse", java.util.Arrays.equals(before, widget("Lampe 10", 0, one -> new int[] {one.getX(), one.getY()})));
		size(854, 480, 2);
		check("nor is it lost at another size", "Lampe 10 bis!".equals(written(ours("name"))));
		size(1920, 1080, 3);
		write(ours("find"), "cuve 1");
		check("the filter leaves only those", has("Cuve 11") && hasNo("Lampe 10"));
		tell(owner(many()));
		check("and stays", "cuve 1".equals(written(ours("find"))) && hasNo("Lampe 10"));
	}

	private void routines() {
		show(owner(five()));
		press(ours("routines"));
		only("the routines, when the tab opens", RoutinePayloads.Act.LOOK, "", null);
		tell(some(3), null);
		press(ours("run"), 1, 0.5);
		only("to run one", RoutinePayloads.Act.RUN, "tout éteindre", null);
		press("tout éteindre");
		check("nothing to save yet", hasNo(ours("save")));
		press(ours("do.off"));
		press(ours("add"));
		check("a second action", widget(ours("up"), 1, one -> true) != null);
		press(ours("up"), 1, 0.5);
		press(ours("save"));
		Routine now = new Routine("tout éteindre", List.of(Step.relay(Kind.ON, at(0)), Step.relay(Kind.TOGGLE, at(0))));
		only("what is saved", RoutinePayloads.Act.SAVE, "tout éteindre", now);
		tell(List.of(some(1).getFirst(), now), Answer.DONE);
		check("saved, there is nothing to save", hasNo(ours("save")));

		press("Portail du hangar", 0, 0.5);
		shot("server_03_targets");
		press(words("jarvis.mcu.unnamed.relay", at(1).getX(), at(1).getY(), at(1).getZ()));
		check("another relay", has(ours("save")));
		press(ours("back"));
		check("what is not saved is not lost at once", has(ours("save")) && ctx.computeOnClient(mc -> ((JarvisServerScreen) mc.gui.screen()).said() != null));
		press(ours("back"));
		check("but is the second time", has("mode nuit"));
		press("mode nuit");
		check("twelve actions, and no more", hasNo(ours("add")));
		check("a relay that is gone stays, and says so", has(ours("gone")));
		press(ours("delete"));
		check("nothing is taken away without a question", asked.isEmpty());
		press(ours("sure"));
		only("then it is", RoutinePayloads.Act.REMOVE, "mode nuit", null);
		tell(some(16), null);
		press(ours("back"));
		check("sixteen, and no more", hasNo(ours("new_routine")));
	}

	/** Allowed, no more: what they may not do is not there. */
	private void guest() {
		show(view(Right.COMMAND, ServerState.ON, five(), null));
		press(ours("switch", "Portail du hangar"));
		only("a guest has the switches", Act.TOGGLE, at(0), 0, "");
		press("Générateur");
		check("but neither names nor modes", hasNo(ours("name")) && hasNo(ours("rename")) && hasNo(ours("mode.lever")));
		press(ours("access"));
		check("nor the keys of the house", hasNo(words("screen.mcu.dome_add")) && hasNo(ours("dismiss", "Rhodey")) && hasNo("EDITH"));
		press(ours("routines"));
		asked.clear();
		tell(some(3), null);
		check("they run routines", has(ours("run")) && hasNo(ours("new_routine")));
		press("mode nuit");
		check("and only read them", hasNo(ours("save")) && hasNo(ours("delete")) && hasNo(ours("up")) && has(ours("back")));
		ctx.waitTicks(80); // on purpose: longer than it waits for a server that says nothing
		check("it stays as long as the server answers", isOpen());
		mute = true;
		check("a server that says nothing any more shuts it", until(100, () -> !isOpen()));
		mute = false;
	}

	// ------------------------------------------------------------------------------------------------ pictures

	private void pictures() {
		for (int[] size : new int[][] {{640, 480, 2}, {854, 480, 2}, {1920, 1080, 3}, {1920, 1080, 4}}) {
			size(size[0], size[1], size[2]);
			for (String code : size[0] == 640 ? new String[] {"fr_fr", "en_us"} : new String[] {"fr_fr"}) {
				language(code);
				tabs("server_" + size[0] + "x" + size[2] + "_" + code.substring(0, 2) + "_", size[0] == 640);
			}
		}
	}

	/** How high everything is. */
	private List<Integer> places() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof JarvisServerScreen screen ? screen.children().stream().map(child -> child instanceof AbstractWidget one ? one.getY() : 0).toList() : List.of());
	}

	private void picture(String name) {
		ctx.getInput().setCursorPos(1, 1);
		for (List<Integer> before = null, now = places(); !now.equals(before); now = places()) { // lists slide
			before = now;
			ctx.waitTicks(1);
		}
		boolean inside = ctx.computeOnClient(mc -> mc.gui.screen() instanceof JarvisServerScreen screen && screen.width >= JarvisServerScreen.WIDTH && screen.height >= JarvisServerScreen.HEIGHT + 2);
		check(name + " fits", inside);
		shot(name);
	}

	private void tabs(String name, boolean all) {
		show(owner(many()));
		picture(name + "devices_64");
		press("Portail du hangar");
		picture(name + "relay");
		press("Portail du hangar");
		press("Générateur");
		picture(name + "sensor");
		String ramp = words("jarvis.mcu.unnamed.pod_station", at(65).getX(), at(65).getY(), at(65).getZ());
		show(owner(withPod(new Departures.Chosen("", "", false))));
		press(ramp);
		picture(name + "pod_without_routines");
		if (all) {
			asked.clear();
			press(ours("next"));
			press(ours("previous"), 1, 0.5);
			check("no routine in the base: both buttons are off", asked.isEmpty());
			show(view(Right.COMMAND, ServerState.ON, withPod(new Departures.Chosen("toit", "", true)), null));
			press(ramp);
			check("a guest does not see what it starts", hasNo(ours("next")) && hasNo(ours("previous")));
		}
		show(owner(withPod(new Departures.Chosen("ouvrir le grand toit coulissant du hangar", "", true))));
		press(ramp);
		picture(name + "pod");
		if (all) {
			asked.clear();
			press(ours("next"));
			only("the next routine of its departure", Act.LEAVES, at(65), 1, "");
			press(ours("previous"), 1, 0.5);
			only("the one before of its return", Act.RETURNS, at(65), -1, "");
		}
		press(ours("access"));
		picture(name + "access");
		press(ours("routines"));
		tell(some(3), null);
		picture(name + "routines_3");
		press("mode nuit");
		picture(name + "editor");
		if (!all) return;

		tell(some(16), null);
		press(ours("back"));
		picture(name + "routines_16");
		tell(List.of(), null);
		picture(name + "routines_0");
		for (ServerState state : ServerState.values()) {
			show(view(Right.MANAGE, state, state == ServerState.SECOND ? List.of() : five(), null));
			picture(name + "state_" + state.name().toLowerCase(java.util.Locale.ROOT));
		}
		show(owner(List.of()));
		picture(name + "devices_0");
		show(owner(five()));
		press("Batterie principale");
		picture(name + "store");
		press("Portail du hangar");
		for (String said : new String[] {"Portail du gymkhana", "zorglub", "casque", "muet", "un gymkhana pour les demoiselles"}) {
			write(ours("name"), said);
			ctx.waitTicks(2);
			picture(name + "name_" + said.substring(said.lastIndexOf(' ') + 1));
		}
		tell(view(Right.MANAGE, ServerState.ON, five(), Answer.NAME_TAKEN));
		picture(name + "refused");

		show(view(Right.COMMAND, ServerState.ON, five(), null));
		picture(name + "guest_devices");
		press(ours("access"));
		picture(name + "guest_access");
		press(ours("routines"));
		tell(List.of(), null);
		picture(name + "guest_routines_0");
		tell(some(3), null);
		press("mode nuit");
		picture(name + "guest_editor");
	}
}
