package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.BaseRoutines;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisSpeakerBlock;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.Routine.Step;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads.View;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** A base that is talked to with {@code /jarvis}, by its owner: relays, questions, routines, and what it says by itself. Whoever else may be heard is in the story of the same name for two. */
final class BaseVoiceScenes extends HeroScenes {

	private final BlockPos server, generator, hangar, cell, fan, chest, station, far;
	/** When the last answer came, in the time of the server. */
	private long answered;

	private BaseVoiceScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		server = new BlockPos(60, y, 0);
		generator = new BlockPos(58, y, -1);
		hangar = new BlockPos(64, y, 1);
		cell = new BlockPos(67, y, 1);
		fan = new BlockPos(70, y, 1);
		chest = new BlockPos(73, y, 1);
		station = new BlockPos(78, y, 0);
		far = new BlockPos(96, y, 1);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			BaseVoiceScenes scenes = new BaseVoiceScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamemode creative @a"}) scenes.command(command);
			scenes.build();
			scenes.relays();
			scenes.which();
			scenes.fast();
			scenes.much();
			scenes.nothing();
			scenes.questions();
			scenes.routines();
			scenes.speaker();
			scenes.glasses();
			scenes.plugged();
			scenes.french();
			scenes.alerts();
			scenes.suits();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	/** Of the server that is there, for the player; null if there is none. */
	private <T> T base(BiFunction<JarvisServerBlockEntity, ServerPlayer, T> what) {
		return level(l -> l.getBlockEntity(server) instanceof JarvisServerBlockEntity base ? what.apply(base, l.players().getFirst()) : null);
	}

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private int strength(BlockPos relay) {
		return level(l -> l.getBlockEntity(relay) instanceof JarvisRelayBlockEntity one ? one.signal().strength() : -1);
	}

	private void stand(double x, double z) {
		server(p -> p.connection.teleport(x, y, z, 180, 10));
		until(60, () -> ctx.computeOnClient(mc -> mc.player.position().distanceTo(new Vec3(x, y, z)) < 0.2));
	}

	/** Heard by the server itself. */
	private void beside() {
		stand(62.5, 4.5);
		check("the base listens", until(100, this::heard));
	}

	private boolean heard() {
		return ctx.computeOnClient(mc -> com.mcumod.client.assistant.JarvisBase.hearing() != null);
	}

	private void forget() {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
		});
	}

	/** Waits until something with that in it is said, whatever else is. @return the last thing said; null for nothing */
	private String hear(String part) {
		String said = null;
		for (int i = 0; i < 600; i++) {
			String now = ctx.computeOnClient(mc -> AssistantHud.last());
			if (now != null) {
				said = now;
				if (now.contains(part)) break;
			}
			ctx.waitTicks(1);
		}
		McuMod.LOGGER.info("[jarvis] <- {}", said);
		answered = level(ServerLevel::getGameTime);
		return said;
	}

	/** Not faster than a mouth would: the base makes whoever is faster wait, see {@link #fast}. */
	private void say(String sentence) {
		breathe();
		ctx.runOnClient(mc -> mc.player.connection.sendCommand(sentence.isEmpty() ? "jarvis" : "jarvis " + sentence));
	}

	private void breathe() {
		until(60, () -> level(ServerLevel::getGameTime) - answered >= 10);
		forget();
	}

	private void expect(String sentence, String part) {
		say(sentence);
		String said = hear(part);
		check("\"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	private void are(String what, int hangarDoor, int cellDoor, int fanLevel) {
		check(what + ": " + strength(hangar) + " " + strength(cell) + " " + strength(fan), until(40, () -> strength(hangar) == hangarDoor && strength(cell) == cellDoor && strength(fan) == fanLevel));
	}

	/** So many ticks of the server without a word: whoever repeats themselves would have by then. */
	private void silent(String what, int ticks) {
		long from = level(ServerLevel::getGameTime);
		until(20 * ticks, () -> level(ServerLevel::getGameTime) - from >= ticks);
		String said = ctx.computeOnClient(mc -> AssistantHud.last());
		check(what + ": " + said, said == null);
	}

	private void items(int stacks) {
		level(l -> {
			Container container = (Container) l.getBlockEntity(chest.north());
			for (int i = 0; i < container.getContainerSize(); i++) container.setItem(i, i < stacks ? new ItemStack(Items.COBBLESTONE, 64) : ItemStack.EMPTY);
			return 0;
		});
	}

	/** A whole Mark 43 into the station, with that much left of each piece. */
	private void park(int percent) {
		check("a suit goes into the station", test(p -> {
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack stack = StationScenes.marked(p.level(), Phase2Suits.MARK_43, piece, StarkPower.SUIT_CAPACITY);
				stack.setDamageValue(stack.getMaxDamage() * (100 - percent) / 100);
				pieces.add(stack);
			}
			return p.level().getBlockEntity(station) instanceof SuitStationBlockEntity there && there.accept(p.getUUID(), pieces);
		}));
	}

	private boolean saved(String part) {
		return base((b, p) -> b.saveWithFullMetadata(p.registryAccess()).toString().contains(part));
	}

	/** Whether what is saved of the alerts has that in it: "told" is only written of those that are. */
	private boolean alerts(String part) {
		return base((b, p) -> String.valueOf(b.saveWithFullMetadata(p.registryAccess()).get("alerts")).contains(part));
	}

	private void unpark() {
		level(l -> {
			for (SuitPart part : SuitPart.values()) ((SuitStationBlockEntity) l.getBlockEntity(station)).release(part);
			return 0;
		});
		check("and out of it", until(100, () -> base((b, p) -> b.read(station).measure(Probes.CONDITION) == null)));
	}

	// ------------------------------------------------------------------------------------------------ in order

	private void build() {
		stand(78.5, 4.5);
		check("all of the land is there", until(600, () -> level(l -> l.isLoaded(server.west(8)) && l.isLoaded(far.east(4)))));
		command("fill 52 " + (y - 1) + " -8 104 " + (y - 1) + " 12 minecraft:smooth_stone");
		stand(62.5, 4.5);
		command("fill 59 " + y + " -1 96 " + y + " -1 mcu:stark_cable");
		server(p -> {
			BlockState state = StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(JarvisServerBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(server, state);
			state.getBlock().setPlacedBy(p.level(), server, state, p, ItemStack.EMPTY);
			BlockState home = StarkBlocks.STATION.defaultBlockState().setValue(SuitStationBlock.FACING, Direction.SOUTH); // no socket at its front
			p.level().setBlockAndUpdate(station, home);
			home.getBlock().setPlacedBy(p.level(), station, home, p, ItemStack.EMPTY);
		});
		set(generator, "mcu:arc_generator[facing=south,reactor=3]"); // the new element: no palladium
		set(generator.west(), "mcu:jarvis_sensor[facing=west]");
		for (BlockPos relay : List.of(hangar, cell, fan)) {
			set(relay.north(), "minecraft:stone");
			set(relay, "mcu:jarvis_relay[facing=south]");
			set(relay.east(), "minecraft:redstone_lamp");
		}
		set(chest.north(), "minecraft:chest[facing=north]");
		set(chest, "mcu:jarvis_sensor[facing=south]");
		set(far.north(), "minecraft:stone");
		set(far, "mcu:jarvis_speaker[facing=south]");
		items(9);
		check("it starts", until(600, () -> base((b, p) -> b.state()) == ServerState.ON));
		check("everything is known", until(100, () -> base((b, p) -> b.devices().stream().filter(one -> one.here()).count()) == 7));
		beside();
		check("things have names", base((b, p) -> b.rename(p, hangar, "Hangar door") == Answer.DONE && b.rename(p, cell, "Cell door") == Answer.DONE && b.rename(p, fan, "Fan") == Answer.DONE
				&& b.rename(p, chest, "Chest") == Answer.DONE && b.rename(p, generator.west(), "Main reactor") == Answer.DONE && b.setMode(p, fan, RelayMode.LEVEL) == Answer.DONE));
		check("its game knows them", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.JarvisBase.hearing().names().containsAll(List.of("Hangar door", "Cell door", "Fan", "Chest", "Main reactor")))));
		check("without a helmet or glasses", test(p -> !Assistants.shows(p)));
	}

	private void relays() {
		expect("", "sir");
		expect("Jarvis, could you open the hangar door, please?", "Hangar door");
		are("only that one", 15, 0, 0);
		shot("base_voice");
		expect("open the hangar door", "already");
		expect("close the hangar", "Hangar door");
		are("closed", 0, 0, 0);
		expect("toggle the cell door", "Cell door: on");
		are("the other one", 0, 15, 0);
		expect("toggle the cell door", "Cell door: off");
		are("back", 0, 0, 0);
	}

	private void which() {
		expect("open the door", "Hangar door, Cell door");
		are("nothing moved while it asks", 0, 0, 0);
		expect("the cell one", "Cell door");
		are("the one that was meant", 0, 15, 0);
		expect("open the doors", "Hangar door");
		are("both", 15, 15, 0);
		expect("close the door", "Hangar door, Cell door");
		expect("state of the base", "Relays on: 2 of 3");
		say("the cell one");
		String said = hear("");
		check("it does not know which one that is any more: " + said, said != null && !said.contains("Done"));
		are("what was asked before is forgotten", 15, 15, 0);
		expect("close both doors", "Done");
		are("closed", 0, 0, 0);
	}

	/** Two sentences in the same tick: the second one waits for its turn. */
	private void fast() {
		breathe();
		ctx.runOnClient(mc -> {
			mc.player.connection.sendCommand("jarvis open the hangar door");
			mc.player.connection.sendCommand("jarvis open the cell door");
		});
		String said = hear("Cell door");
		check("the second of two at once is answered: " + said, said != null && said.contains("Cell door"));
		are("and both are done", 15, 15, 0);
		expect("close both doors", "Done");
		are("closed again", 0, 0, 0);
	}

	private void much() {
		expect("set the fan to 10", "level 10 out of 15");
		are("a level", 0, 0, 10);
		expect("set the fan", "how far");
		are("nothing moved while it asks", 0, 0, 10);
		expect("fifty percent", "level 8 out of 15");
		are("half of it", 0, 0, 8);
		expect("set the fan to 40", "how far");
		are("too much is nothing", 0, 0, 8);
		expect("turn the fan off", "Fan");
		are("off", 0, 0, 0);
	}

	private void nothing() {
		expect("open the garage door", "“garage door”");
		expect("do not open the hangar door", "escapes me");
		expect("open the chest", "It takes a relay");
		are("nothing moved", 0, 0, 0);
	}

	private void questions() {
		expect("state of the base", "All is well at the base, sir.");
		expect("status of the chest", "576 items");
		expect("is the hangar door open?", "Hangar door: off");
		expect("reactor status", "Main reactor: Running");
		expect("state of the suits", "No suit is at home");
		items(0);
		check("the chest is empty", until(100, () -> base((b, p) -> !b.read(chest).troubles().isEmpty())));
		expect("state of the base", "Chest: empty.");
		items(9);
		park(80);
		expect("state of the suits", "Mark 43: ");
		expect("where is the mark 43", "State: ");
		expect("what can you do", "For instance");
	}

	private View routine(Runnable what) {
		View before = ctx.computeOnClient(mc -> BaseRoutines.last());
		ctx.runOnClient(mc -> what.run());
		until(60, () -> ctx.computeOnClient(mc -> BaseRoutines.last()) != before);
		View now = ctx.computeOnClient(mc -> BaseRoutines.last());
		return now == before ? null : now;
	}

	/** The names of routines get to the game a little after they are saved. */
	private boolean named(String routine) {
		return until(60, () -> ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(com.mcumod.phases.stark.jarvis.talk.BaseTalk.ROUTINES, List.of()).contains(routine)));
	}

	private void routines() {
		List<Step> steps = List.of(Step.relay(Kind.ON, hangar), Step.relay(Kind.TOGGLE, cell), Step.level(fan, 3));
		View made = routine(() -> BaseRoutines.save(server, "", new Routine("Night mode", steps)));
		check("a routine is kept", made != null && made.answer().orElse(null) == Answer.DONE && made.routines().size() == 1 && made.routines().getFirst().steps().equals(steps));
		View taken = routine(() -> BaseRoutines.save(server, "", new Routine("fan", steps)));
		check("not under the name of a relay", taken != null && taken.answer().orElse(null) == Answer.NAME_TAKEN && taken.routines().size() == 1);
		check("nor a relay under its name", base((b, p) -> b.rename(p, fan, "night mode")) == Answer.NAME_TAKEN);
		check("its game knows it", named("Night mode"));
		expect("night mode", "Night mode: all is done, sir.");
		are("all of it", 15, 15, 3);
		BlockPos gone = new BlockPos(90, y, 1);
		routine(() -> BaseRoutines.save(server, "Night mode", new Routine("Red alert", List.of(Step.relay(Kind.OFF, gone), Step.relay(Kind.OFF, hangar), Step.relay(Kind.OFF, cell), Step.level(fan, 0)))));
		check("its game knows the new name", named("Red alert"));
		expect("start the red alert", "Red alert: done in part only, sir, 3 of 4.");
		are("the rest of it", 0, 0, 0);
		check("it is saved with the server", saved("Red alert") && !saved("Night mode"));
		check("and removed", routine(() -> BaseRoutines.remove(server, "red alert")) instanceof View now && now.routines().isEmpty());
	}

	private void speaker() {
		stand(80.5, 4.5);
		check("in between, nobody listens", until(100, () -> !heard()));
		say("open the hangar door");
		silent("and nobody answers", 60);
		are("nothing moved", 0, 0, 0);
		stand(96.5, 5.5);
		check("the speaker listens", until(100, this::heard));
		say("open the hangar door");
		check("it is the one that speaks", until(100, () -> level(l -> l.getBlockState(far).getValue(JarvisSpeakerBlock.STATE)) == JarvisSpeakerBlock.Voice.SPEAKING));
		hear("Hangar door");
		are("from there too", 15, 0, 0);
		shot("base_speaker");
		check("then it is quiet", until(400, () -> level(l -> l.getBlockState(far).getValue(JarvisSpeakerBlock.STATE)) == JarvisSpeakerBlock.Voice.ON));
		expect("where am i", "We are at 96, ");
		check("that is only for them: the speaker says nothing", level(l -> l.getBlockState(far).getValue(JarvisSpeakerBlock.STATE)) == JarvisSpeakerBlock.Voice.ON);
		beside();
		expect("close the hangar door", "Hangar door");
	}

	/** Both hear the same thing: one of them answers, once. */
	private void glasses() {
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		check("glasses on", until(60, () -> ctx.computeOnClient(mc -> Assistants.shows(mc.player))));
		expect("open the hangar door", "Hangar door");
		silent("said once", 60);
		are("done once", 15, 0, 0);
		expect("toggle the hangar door", "Hangar door: off");
		are("turned once", 0, 0, 0);
		expect("status report", "As for yourself");
		silent("the base has nothing to add", 60);
		expect("state of the base", "All is well at the base");
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
		check("glasses off", until(60, () -> ctx.computeOnClient(mc -> !Assistants.shows(mc.player))));
	}

	/** Nothing on the face, no speaker around: a synthetic body is plugged into its own server. */
	private void plugged() {
		stand(80.5, 4.5);
		check("nobody listens to a body of flesh there", until(100, () -> !heard()));
		server(p -> com.mcumod.phases.phase2.synth.SynthMind.enter(p, com.mcumod.phases.phase2.synth.Synthezoid.create(p.level(), com.mcumod.core.progression.SyntheticBody.VISION, p.position(), 180, p)));
		check("in a synthetic one, its server does", until(100, () -> heard() && ctx.computeOnClient(mc -> Assistants.shows(mc.player))));
		expect("open the hangar door", "Hangar door");
		are("from in between the speakers", 15, 0, 0);
		expect("state of the base", "All is well at the base");
		expect("toggle the hangar door", "Hangar door: off");
		are("turned once", 0, 0, 0);
		server(p -> p.teleportTo(p.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), 0.5, 200, 0.5, java.util.Set.of(), 180f, 0f, false));
		ctx.waitTicks(40);
		command("forceload add 56 -4 100 8");
		check("from another world, as long as the base is loaded", until(200, this::heard));
		expect("open the hangar door", "Hangar door");
		are("from there too", 15, 0, 0);
		server(p -> p.teleportTo(p.level().getServer().overworld(), 62.5, y, 4.5, java.util.Set.of(), 180f, 0f, false));
		command("forceload remove all");
		beside();
		expect("close the hangar door", "Hangar door");
		server(p -> SynthScenes.own(p, com.mcumod.phases.phase2.synth.OwnBody.WAKING));
		check("back in the flesh", until(200, () -> !test(p -> com.mcumod.core.progression.SyntheticBody.is(p))));
		server(p -> p.level().getEntities(Phase2Entities.SYNTHEZOID, one -> true).forEach(net.minecraft.world.entity.Entity::discard));
		beside();
	}

	private void french() {
		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		check("names in French", base((b, p) -> b.rename(p, hangar, "Porte du hangar") == Answer.DONE && b.rename(p, cell, "Porte de la prison") == Answer.DONE));
		check("its game knows them", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.JarvisBase.hearing().names().contains("Porte du hangar"))));
		expect("Jarvis, ouvre la porte du hangar s'il te plaît", "C'est fait, monsieur : Porte du hangar.");
		are("open", 15, 0, 0);
		expect("ferme la porte", "Lequel de ceux-ci");
		expect("celle du hangar", "Porte du hangar");
		are("closed", 0, 0, 0);
		expect("état de la base", "Tout va bien à la base, monsieur.");
		shot("base_voice_french");
		ctx.runOnClient(mc -> ModLanguage.choose("en_us"));
		check("and in English again", base((b, p) -> b.rename(p, hangar, "Hangar door") == Answer.DONE && b.rename(p, cell, "Cell door") == Answer.DONE)
				&& until(60, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.JarvisBase.hearing().names().contains("Hangar door"))));
	}

	private void alerts() {
		unpark();
		forget();
		park(20);
		String said = hear("Mark 43");
		check("a suit that comes home damaged is told: " + said, said != null && said.contains("Mark 43 has come home rather battered, sir: "));
		silent("once", 100);
		expect("state of the base", "Mark 43: damaged.");

		unpark();
		check("that is over for good", until(1200, () -> !saved("suit_damaged")));
		stand(80.5, 4.5);
		check("they are away", until(100, () -> !heard()));
		forget();
		park(20);
		check("the base has seen it", until(100, () -> alerts("suit_damaged")));
		silent("nobody is told", 60);
		check("it is saved as something still to be told", alerts("suit_damaged") && !alerts("told"));
		JarvisServerBlockEntity before = base((b, p) -> b);
		stand(2000.5, 4.5);
		check("its land is not loaded any more", until(1200, () -> level(l -> {
			if (l.isLoaded(server)) return false;
			if (!before.isRemoved()) l.getServer().saveEverything(true, true, true); // the game only lets go of it when it has time to spare
			return before.isRemoved();
		})));
		stand(96.5, 5.5);
		check("and is again", until(1200, () -> base((b, p) -> b != before && b.state() == ServerState.ON) == Boolean.TRUE));
		said = hear("Mark 43");
		check("until they are back: " + said, said != null && said.contains("rather battered"));
		check("it is saved as told", alerts("suit_damaged") && alerts("told"));
		silent("once", 60);

		beside();
		check("its reserve is full", until(1600, () -> base((b, p) -> b.reserve()) == 1200));
		forget();
		set(generator.above(), "minecraft:redstone_block");
		said = hear("The current has gone");
		check("without current, it says so: " + said, said != null && said.contains("The current has gone, sir."));
		expect("open the hangar door", "Hangar door");
		are("it still obeys", 15, 0, 0);
		check("then goes out", until(2000, () -> base((b, p) -> b.state()) == ServerState.OFF));
		check("and does not listen", until(100, () -> !heard()));
		set(generator.above(), "minecraft:air");
		check("with current, it is back", until(1200, () -> base((b, p) -> b.state()) == ServerState.ON) && until(100, this::heard));

		check("with a full reserve again: without one, it would go out before it says anything", until(1600, () -> base((b, p) -> b.reserve()) == 1200));
		forget();
		set(generator, "mcu:arc_generator[facing=south,reactor=1]");
		said = hear("a reactor is running dry");
		check("no palladium: " + said, said != null && said.contains("Main reactor, palladium for 0 min."));
		set(generator, "mcu:arc_generator[facing=south,reactor=3]");
		check("it works again", until(600, () -> base((b, p) -> b.state()) == ServerState.ON));
	}

	/** Its owner calls them from there, by name or by a routine. */
	private void suits() {
		unpark();
		park(90);
		server(p -> {
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			fill(p);
		});
		command("gamemode survival @a");
		beside();
		routine(() -> BaseRoutines.save(server, "", new Routine("Battle", List.of(Step.relay(Kind.OFF, hangar), Step.suit(Kind.SUIT_CALL, "mark43")))));
		check("its game knows it", named("Battle"));
		expect("battle", "Battle: all is done, sir.");
		are("the door too", 0, 0, 0);
		check("the suit leaves its station", until(200, () -> level(l -> l.getBlockEntity(station) instanceof SuitStationBlockEntity there && there.isEmpty())));
		check("and stands before its owner", until(1200, () -> level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, one -> one.distanceTo(l.players().getFirst()) < 7).size()) == 1));
		expect("send the mark 43 back to its station", "Mark 43");
		check("and goes home", until(1200, () -> level(l -> l.getBlockEntity(station) instanceof SuitStationBlockEntity there && there.isWhole())));
	}
}
