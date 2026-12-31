package com.mcumod.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Alone, one opens a world after another in the same game: what a class keeps about somebody or some place has to go with the world. */
class OldWorldTest {

	private static final Pattern KEPT = Pattern.compile("static final (\\w+<[^=;]*>) (\\w+) = (?!new WeakHashMap|new java\\.util\\.WeakHashMap|Collections\\.newSetFromMap\\(new WeakHashMap|List\\.of|Map\\.of|Set\\.of)");
	private static final Pattern ALIVE = Pattern.compile("\\b(UUID|ServerPlayer|Player|Entity|LivingEntity|ItemEntity|SuitSentry|ServerLevel|Level|BlockPos|GlobalPos|MinecraftServer)\\b");
	/** Emptied in another way than all at once by their own class, and how. */
	private static final Map<String, String> OTHERWISE = Map.of(
			"JarvisBases.ALL", "each world when it is unloaded",
			"CableNetworks.ALL", "each world when it is unloaded",
			"Snap.DOOMED", "each server when it stops",
			"Aether.LIGHTS", "where they are, the same in every world");

	/** Of the game of the player: what is about no world at all, by what it is made of. */
	private static final Pattern ANYWHERE = Pattern.compile("Consumer<|Function<|ExtraModelKey|KeyMapping|Gauge|Gesture|Effect|Row>|Text>|<ModelPart|Plate>|<SuitPiece, |<String, (String|double\\[\\]|SuitArmorRenderer)>");
	/** Of the game of the player: what cannot go by in another world though it is not told of the change, and why. */
	private static final Map<String, String> SAFE = Map.ofEntries(
			Map.entry("OldWorld.FORGET", "what forgets"),
			Map.entry("ViewGrass.MAPS", "each closed with its view, and LivePortals closes them all"),
			Map.entry("AssistantHud.WAITING", "by AssistantClient.leave"),
			Map.entry("Mind.SAID", "by AssistantClient.leave"),
			Map.entry("Spots.SOURCES", "the maps there are, the same in every world"),
			Map.entry("Speaker.READY", "by AssistantClient.leave"),
			Map.entry("AlertBanner.WAITING", "by its own tick, without a world"),
			Map.entry("ArtilleryFx.MARKED", "each tick, what one does not aim at"),
			Map.entry("ArtilleryFx.STEAMING", "each tick, whoever is not of this world"),
			Map.entry("BeamRenderer.BEAMS", "each frame, by the clock, whichever way it went"),
			Map.entry("BeamRenderer.GLOWS", "each frame, by the clock, whichever way it went"),
			Map.entry("MysticFx.WAVES", "each frame, by the clock, whichever way it went"),
			Map.entry("DynamicLights.FLASHES", "each tick, by the clock, whichever way it went"),
			Map.entry("HarnessFit.SUITS", "measured on the suits themselves, the same in every world"),
			Map.entry("HelmetHud.THREATS", "made again each tick"),
			Map.entry("HelmetHud.SEEN", "made again each tick"),
			Map.entry("AsteroidSky.seen", "made again each frame"),
			Map.entry("BreachFx.VEINS", "with the world of each frame"),
			Map.entry("DomeView.SHOWN", "with the world of each frame"),
			Map.entry("DomeView.WAVING", "with the world of each frame"),
			Map.entry("DomeView.TO_DRAW", "made again each frame"),
			Map.entry("LivePortals.VIEWS", "each frame, portals that are not there"),
			Map.entry("PortalOpening.ALL", "each frame, portals that are not there"),
			Map.entry("PortalView.VIEWS", "each frame, portals that are not there"),
			Map.entry("SuitStep.current", "looked for again each tick"),
			Map.entry("HelmetHud.target", "looked for again each tick"),
			Map.entry("SpiderMotion.body", "compared with the player each tick"),
			Map.entry("PortalCrossing.lastPlayer", "compared with the player each frame"),
			Map.entry("BreachFx.of", "compared with the world each frame"),
			Map.entry("DomeView.of", "compared with the world each frame"),
			Map.entry("DomeVeil.level", "compared with the world each frame"),
			Map.entry("ForeignWorlds.leftLevel", "between two packets"),
			Map.entry("ForeignWorlds.leftPlayer", "between two packets"),
			Map.entry("McuKeyMappings.HELD", "by its own tick, without a player"),
			Map.entry("PortalOpening.lastTick", "only whether it is another one"));
	/** A number that is an hour of the clock of a world, by what the class puts in it. Other numbers, and what is only true or false, do not say what they are about. */
	private static final Pattern NUMBER = Pattern.compile("static (?:final )?(?:volatile )?(?:long|double|float|int)(?:\\[\\])? ([^;]*);");
	private static final Pattern MANY = Pattern.compile("static final ((?:List|Set|Map|Deque|Queue|Collection)<[^=;]*>) (\\w+) = (?!new WeakHashMap|new java\\.util\\.WeakHashMap|Collections\\.newSetFromMap\\(new WeakHashMap|List\\.of|Map\\.of|Set\\.of)");
	private static final Pattern ONE = Pattern.compile("static (?:volatile )?(\\w*Player|\\w*Level|\\w*Entity|Entity|Object|View|SuitSentry|SuitCarrier|Benatar|BlockPos|GlobalPos|UUID) (\\w+)(?: = \\w+)?;");

	/** The same on the side of the player, where everything is asked about, for what is kept there is mostly in things of its own. */
	@Test
	void norInTheGameOfThePlayer() throws IOException {
		Map<String, String> left = new TreeMap<>();
		List<String> deaf = new ArrayList<>();
		int seen = 0;
		List<Path> classes;
		try (Stream<Path> files = Files.walk(Path.of("src/client/java/com/mcumod"))) {
			classes = files.filter(f -> f.toString().endsWith(".java") && !f.toString().contains("datagen")).toList();
		}
		for (Path file : classes) {
			String source = Files.readString(file), of = file.getFileName().toString().replace(".java", "");
			// Said by the thread of the network, and what it asks the game to run then is dropped.
			if (source.contains("ClientPlayConnectionEvents.DISCONNECT")) deaf.add(of);
			for (Matcher numbers = NUMBER.matcher(source); numbers.find();) for (Matcher name = Pattern.compile("(\\w+)(?: = |,|$)").matcher(numbers.group(1)); name.find();) {
				String field = name.group(1);
				// "long left = ..." is another one, of a method.
				if (!Pattern.compile("(?<!\\w )\\b" + field + "(?:\\[[^=;]*])? = [^;]*getGameTime\\(\\)").matcher(source).find()) continue;
				seen++;
				boolean told = source.contains("OldWorld.forget(") && (source.contains("OldWorld.forget(() -> " + field + " = ") || source.contains("Arrays.fill(" + field + ", NEVER)"));
				if (!told && !SAFE.containsKey(of + "." + field)) left.put(of + "." + field, "an hour");
			}
			for (Pattern kind : List.of(MANY, ONE)) for (Matcher kept = kind.matcher(source); kept.find();) {
				String type = kept.group(1), field = kept.group(2), name = of + "." + field;
				if (kind == MANY && ANYWHERE.matcher(type).find()) continue;
				seen++;
				boolean told = source.contains("OldWorld.forget(") && Pattern.compile("\\b" + field + "(::clear|\\.clear\\(\\)| = null)").matcher(source).find();
				if (!told && !SAFE.containsKey(name)) left.put(name, type);
			}
		}
		assertTrue(seen > 35, "it looks at them (" + seen + ")");
		assertEquals(List.of(), deaf, "OldWorld.forget is the way to be told");
		assertEquals(Map.of(), left, "never forgotten: OldWorld.forget is the way");
	}

	@Test
	void nothingOutlivesItsWorld() throws IOException {
		Map<String, String> left = new TreeMap<>();
		int seen = 0;
		List<Path> classes;
		try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/mcumod"))) {
			classes = files.filter(f -> f.toString().endsWith(".java")).toList();
		}
		for (Path file : classes) {
			String source = Files.readString(file);
			for (Matcher kept = KEPT.matcher(source); kept.find();) {
				String type = kept.group(1), field = kept.group(2);
				// What is asked about somebody is not somebody.
				if (type.matches(".*(Predicate|Function|Consumer|Supplier|EntityType|EntityDataAccessor|DataComponentType|AttachmentType|ResourceKey|TagKey)<.*") || !ALIVE.matcher(type).find()) continue;
				seen++;
				String name = file.getFileName().toString().replace(".java", "") + "." + field;
				if (!OTHERWISE.containsKey(name) && !source.contains(field + ".clear()")) left.put(name, type);
			}
		}
		assertTrue(seen > 40, "it looks at them (" + seen + ")");
		assertEquals(Map.of(), left, "never emptied: ServerLifecycleEvents.SERVER_STOPPED is the time for it");
	}
}
