package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.anim.CaseStep;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ServerLevelData;

/** A world is left for a younger one without closing the game: nothing of the first may follow, least of all what waits for an hour of its clock. */
final class OldWorldScenes extends HeroScenes {

	private static final long OLD = 1_000_000;
	/** A set made of a map does not tell which: OldWorldTest reads in the code those that are not made of a weak one. */
	private static final Class<?> WEAK = Collections.newSetFromMap(new WeakHashMap<>()).getClass();

	/** What is looked at with the world, or the player, it was made for: it is made again for another. */
	private static final List<String> COMPARED = List.of("BreachFx.of", "DomeVeil.KNOWN", "DomeVeil.last", "DomeVeil.level", "DomeView.of", "DomeView.SHOWN", "PortalCrossing.lastPlayer");

	/** Places, not things of a world: where they are in every one of them. */
	private static final List<String> SAME = List.of("Aether.LIGHTS");

	private OldWorldScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		int failures;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			OldWorldScenes scenes = in(ctx, sp);
			scenes.old();
			failures = scenes.failures;
		}
		List<String> kept = remembered(), seen = ctx.computeOnClient(mc -> seen());
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			OldWorldScenes scenes = in(ctx, sp);
			scenes.failures = failures;
			scenes.check("once it is closed, nobody and nothing of it is remembered: " + kept, kept.isEmpty());
			scenes.check("nor by the game of the player: " + seen, seen.isEmpty());
			scenes.young();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private static OldWorldScenes in(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getConnection().waitForChunksRender();
		OldWorldScenes scenes = new OldWorldScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
		scenes.command("gamerule spawn_mobs false");
		scenes.command("gamerule natural_health_regeneration false");
		scenes.command("difficulty normal");
		scenes.command("time set midnight");
		scenes.command("gamemode survival @a");
		return scenes;
	}

	private long clock() {
		return sp.getServer().computeOnServer(s -> s.overworld().getGameTime());
	}

	/** Left in the middle of everything. */
	private void old() {
		sp.getServer().runOnServer(s -> ((ServerLevelData) s.overworld().getLevelData()).setGameTime(OLD));
		check("a world that was played for hours", soon(20, () -> clock() >= OLD));
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			dress(p, Phase1Suits.MARK_III);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.UTILITY, SuitWeapons.FLARES.toString()));
		});
		// A suit that has just come takes a moment to listen.
		boolean covered = soon(200, () -> {
			if (test(SuitWeapons::isCovered)) return true;
			refill();
			ctx.getInput().pressKey(Keys.UTILITY);
			return false;
		});
		check("its flares hide the wearer", covered);
		server(p -> FallGuard.protect(p, 100));
		check("and a landing would cost nothing", test(FallGuard::isProtected));
		server(p -> SuitCarrier.deliver(p.level(), p, Phase1Suits.MARK_V, new ArrayList<>(List.of(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_V, SuitPiece.HELMET))))));
		check("a suitcase is at work on them, " + ctx.computeOnClient(mc -> seen()), soon(20, () -> ctx.computeOnClient(mc -> CaseStep.isPlaying(mc.player) && seen().contains("CaseStep.ALL"))));
	}

	private void young() {
		check("the clock starts again (" + clock() + ")", clock() < OLD / 2);
		check("no more flares", !test(SuitWeapons::isCovered));
		check("no more leap", !test(FallGuard::isProtected));
		view(net.minecraft.client.CameraType.FIRST_PERSON, 180, 0);
		float before = ownHealth();
		command("tp @a 60.5 " + (y + 10) + " 0.5");
		soon(20, () -> !test(Entity::onGround));
		check("down from 10", soon(100, () -> test(p -> p.onGround() && p.getY() < y + 1)));
		check("and it hurts (" + before + " to " + ownHealth() + ")", soon(5, () -> ownHealth() < before));
		command("summon minecraft:zombie 60.5 " + y + " -5.5 {Silent:1b}");
		check("a monster sees who is there", soon(200, () -> test(p -> p.level().getEntities(EntityTypes.ZOMBIE, z -> z.getTarget() == p).size() == 1)));
	}

	// ------------------------------------------------------------------------------------------------ what is left

	/** Whatever a class of the mod keeps for itself about a player, a creature, a place or a world. What the game lets go of by itself does not count. */
	private static List<String> remembered() {
		List<String> found = remembered("core", "phases");
		lookIn(McuCore.COMBOS, "ComboTracker", found);
		lookIn(McuCore.PIPELINE.channels(), "ChannelTracker", found);
		found.removeAll(SAME);
		return found;
	}

	/** The same of what the game of the player keeps, and would still go by in another world. */
	static List<String> seen() {
		List<String> found = remembered("client");
		found.removeAll(COMPARED);
		return found;
	}

	private static List<String> remembered(String... folders) {
		List<String> found = new ArrayList<>();
		for (Path root : FabricLoader.getInstance().getModContainer(McuMod.MOD_ID).orElseThrow().getRootPaths()) {
			for (String folder : folders) {
				Path classes = root.resolve("com/mcumod").resolve(folder);
				if (!Files.isDirectory(classes)) continue;
				try (Stream<Path> files = Files.walk(classes)) {
					for (Path file : files.filter(f -> f.toString().endsWith(".class") && !f.toString().contains("mixin")).toList()) {
						String name = root.relativize(file).toString().replace('\\', '/').replace('/', '.');
						look(name.substring(0, name.length() - ".class".length()), found);
					}
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			}
		}
		return found;
	}

	private static void look(String name, List<String> found) {
		try {
			for (Field field : Class.forName(name).getDeclaredFields()) if (Modifier.isStatic(field.getModifiers())) look(field, null, name.substring(name.lastIndexOf('.') + 1), found);
		} catch (ReflectiveOperationException | LinkageError e) {
			McuMod.LOGGER.info("[check] note: {} cannot be looked into, {}", name, e.toString());
		}
	}

	private static void lookIn(Object keeper, String name, List<String> found) {
		try {
			for (Field field : keeper.getClass().getDeclaredFields()) if (!Modifier.isStatic(field.getModifiers())) look(field, keeper, name, found);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void look(Field field, Object keeper, String name, List<String> found) throws ReflectiveOperationException {
		if (field.getType().isPrimitive()) return;
		field.setAccessible(true);
		Object kept = field.get(keeper);
		if (kept instanceof WeakHashMap || WEAK.isInstance(kept)) return;
		Stream<?> things = kept instanceof Map<?, ?> map ? Stream.concat(map.keySet().stream(), map.values().stream()) : kept instanceof Collection<?> all ? all.stream() : Stream.of();
		// A place that is written in the mod is not one that was kept.
		boolean constant = Modifier.isFinal(field.getModifiers());
		if (!constant && isAlive(kept) || things.anyMatch(field.getDeclaringClass().getName().startsWith("com.mcumod.client.") ? OldWorldScenes::holds : OldWorldScenes::isAlive)) found.add(name + "." + field.getName());
	}

	/** It, or what the mod made to keep it in. */
	private static boolean holds(Object thing) {
		if (thing == null || isAlive(thing)) return thing != null;
		if (!thing.getClass().getName().startsWith("com.mcumod.")) return false;
		for (Field field : thing.getClass().getDeclaredFields()) {
			if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
			try {
				field.setAccessible(true);
				if (isAlive(field.get(thing))) return true;
			} catch (ReflectiveOperationException | RuntimeException e) {
				return false;
			}
		}
		return false;
	}

	private static boolean isAlive(Object thing) {
		return thing instanceof UUID || thing instanceof Entity || thing instanceof Level || thing instanceof BlockPos || thing instanceof MinecraftServer;
	}
}
