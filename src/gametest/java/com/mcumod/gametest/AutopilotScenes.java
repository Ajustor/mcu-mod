package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.assistant.travel.Spot;
import com.mcumod.client.assistant.AssistantClient;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.travel.Autopilot;
import com.mcumod.client.assistant.travel.Spots;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** The assistant flies the player there: over a wall, out of a hall, down a mine, under the roof of the Nether; and gives back the hand to whoever wants it. */
final class AutopilotScenes extends HeroScenes {

	private static final List<Spot> MAP = new ArrayList<>();

	private AutopilotScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			AutopilotScenes scenes = new AutopilotScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			ctx.runOnClient(mc -> {
				ModLanguage.choose("fr_fr");
				Spots.add("a scene", () -> List.copyOf(MAP));
			});
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false"}) scenes.command(command);
			if ("maps".equals(Played.part())) {
				scenes.maps();
				McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
				return;
			}
			scenes.words();
			scenes.wall();
			scenes.hall();
			scenes.mine();
			scenes.hand();
			scenes.energy();
			scenes.far();
			scenes.nether();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		} finally {
			MAP.clear();
			ctx.runOnClient(mc -> ModLanguage.choose(""));
		}
	}

	private String type(String sentence) {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
		return said(sentence);
	}

	private String said(String to) {
		String[] said = {null};
		until(300, () -> (said[0] = ctx.computeOnClient(mc -> AssistantHud.last())) != null);
		McuMod.LOGGER.info("[jarvis] \"{}\" -> {}", to, said[0]);
		return said[0];
	}

	private void says(String sentence, String part) {
		String said = type(sentence);
		check("\"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	private boolean on() {
		return ctx.computeOnClient(mc -> Autopilot.isOn());
	}

	private boolean flying() {
		return ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
	}

	private double away(double x, double z) {
		return ctx.computeOnClient(mc -> Math.hypot(mc.player.getX() - x - 0.5, mc.player.getZ() - z - 0.5));
	}

	private void suit(SuitDefinition suit, double x, double up, double z) {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			dress(p, suit);
			fill(p);
		});
		view(CameraType.THIRD_PERSON_BACK, 0, 5); // moves them
		command("gamemode survival @a");
		command("tp @a " + (x + 0.5) + " " + up + " " + (z + 0.5) + " 0 0");
		check("it begins where it has to", until(60, () -> away(x, z) < 1));
		ctx.waitTicks(20);
		full();
	}

	/** Neither wound nor empty reactor from what was before. */
	private void full() {
		server(p -> {
			p.setHealth(p.getMaxHealth());
			fill(p);
		});
	}

	private void box(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
		server(p -> {
			for (BlockPos at : BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2)) p.level().setBlock(at, block.defaultBlockState(), 2);
		});
	}

	/** Flown there, on its feet, unhurt. */
	private void arrives(String what, double x, double z, int limit) {
		int[] took = {0};
		double[] top = {0};
		boolean over = until(limit, () -> {
			took[0] += 5;
			top[0] = Math.max(top[0], playerY());
			return !on();
		});
		McuMod.LOGGER.info("[autopilot] {}: {} ticks, {} blocks from it, up to {}", what, took[0], away(x, z), top[0] - y);
		check(what + ": it is there (" + away(x, z) + " blocks away after " + took[0] + " ticks)", over && away(x, z) < 3);
		check(what + ": on its feet", until(40, () -> !flying() && ctx.computeOnClient(mc -> mc.player.onGround())));
		check(what + ": unhurt", test(p -> p.getHealth() >= p.getMaxHealth()));
	}

	// ------------------------------------------------------------------------------------------------

	/** What is on the maps of others, whichever are there. */
	private void maps() {
		suit(Phase1Suits.MARK_III, 0, y, 0);
		map("diorama", "Vieux moulin", 0, 90, MapSide.Diorama::add);
		map("xaerominimap", "Tour carrée", 90, 90, MapSide.Xaero::add);
		map("journeymap", "Port de pêche", 90, 0, MapSide.Journey::add);
	}

	private interface Pins {
		boolean add(String name, int x, int y, int z);
	}

	private void map(String mod, String name, int x, int z, Pins pins) {
		check("there is " + mod, FabricLoader.getInstance().isModLoaded(mod));
		check(mod + ": a point is put", until(200, () -> ctx.computeOnClient(mc -> pins.add(name, x, y, z))));
		check(mod + ": it is known", until(200, () -> ctx.computeOnClient(mc -> Spots.all(mc.player).stream().anyMatch(spot -> spot.name().equals(name) && spot.world().equals("minecraft:overworld") && spot.x() == x && spot.z() == z))));
		says("emmène moi à " + name.toLowerCase(java.util.Locale.ROOT), "Cap sur " + name);
		arrives(name, x, z, 900);
	}

	private void words() {
		suit(Phase1Suits.MARK_III, 0, y, 0);
		says("emmène moi à la mairie", "rien de tel sur la carte");
		says("arrête le pilote automatique", "nulle part");
		MAP.add(new Spot("Là-bas", "minecraft:the_end", 10, 60, 10, true));
		says("emmène moi à là-bas", "autre monde");
		check("it does not move", !on() && !flying());
		server(p -> reset(p));
		until(40, () -> !ctx.computeOnClient(mc -> mc.player.getAbilities().mayfly));
	}

	/** By its name on a map, over a wall that is higher than it flies. */
	private void wall() {
		box(-60, y, 70, 60, y + 38, 72, Blocks.STONE_BRICKS);
		MAP.add(new Spot("Base du lac", "minecraft:overworld", 6, y, 160, true));
		suit(Phase1Suits.MARK_III, 0, y, 0);
		Film film = Film.start(ctx, "wall");
		says("emmène moi à la base du lac", "Cap sur Base du lac");
		check("it flies by itself", film.until(60, () -> on() && flying()) != null && on() && flying());
		film.until(60, () -> ctx.computeOnClient(mc -> mc.player.getZ()) > 30);
		shot("a_cruise");
		check("as fast as a sprint", ctx.computeOnClient(mc -> mc.player.getDeltaMovement().length()) > 0.5);
		film.until(300, () -> !on());
		film.stop();
		arrives("over the wall", 6, 160, 900);
		says("jarvis atterris", "");
	}

	/** Shut in but for a hole in the far corner of the roof; and the way into another, by its door. */
	private void hall() {
		box(190, y, -10, 214, y + 9, 14, Blocks.STONE_BRICKS);
		box(191, y, -9, 213, y + 8, 13, Blocks.AIR);
		box(202, y, -9, 202, y + 5, 13, Blocks.STONE_BRICKS);
		box(210, y + 9, 9, 211, y + 9, 10, Blocks.AIR);
		box(270, y, -6, 284, y + 8, 8, Blocks.STONE_BRICKS);
		box(271, y, -5, 283, y + 7, 7, Blocks.AIR);
		box(284, y, 2, 284, y + 2, 3, Blocks.AIR); // on the side away from here
		suit(Phase1Suits.MARK_III, 194, y, -6);
		says("cap sur 274 " + y + " 0", "Cap sur");
		arrives("out of a hall and into another", 274, 0, 1200);
		shot("b_hall");
	}

	/** Into a gallery with a bend at the foot of a shaft, all in one hill; then out of it again. */
	private void mine() {
		box(326, y, -4, 356, y + 24, 28, Blocks.STONE);
		box(330, y, 0, 331, y + 24, 1, Blocks.AIR);
		box(330, y, 0, 332, y + 2, 24, Blocks.AIR);
		box(330, y, 22, 350, y + 2, 24, Blocks.AIR);
		suit(Phase1Suits.MARK_III, 300, y, 60);
		says("cap sur 349 " + y + " 23", "Cap sur");
		arrives("down into the mine", 349, 23, 1200);
		check("at the bottom of it", playerY() < y + 1);
		says("va à 300 0", "Cap sur");
		arrives("out of the mine", 300, 0, 1200);
	}

	private void hand() {
		suit(Phase1Suits.MARK_III, 0, y, -40);
		says("emmène moi à 0 -400", "Cap sur");
		until(100, () -> flying() && away(0, -40) > 25);
		ctx.getInput().holdKeyFor(o -> o.keyLeft, 3);
		check("a key gives back the hand", until(20, () -> !on()));
		check("up in the air still", flying());
		says("emmène moi à 0 -400", "Cap sur");
		check("on again, from up there", on());
		says("arrête", "commandes");
		check("a word stops it too", !on() && flying());
		// Ordinary orders go on meanwhile.
		says("emmène moi à 0 -400", "Cap sur");
		says("énergie", "%");
		check("it goes on whatever else one asks", on());
		arrives("over open land", 0, -400, 1200);
	}

	private void energy() {
		suit(Phase1Suits.MARK_III, 0, y, -400);
		says("emmène moi à 0 -1400", "Cap sur");
		until(100, () -> flying() && away(0, -400) > 40);
		server(p -> {
			var pool = p.getAttachedOrCreate(McuAttachments.RESOURCES);
			p.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.ARC_ENERGY, 60 - pool.get(ResourceType.ARC_ENERGY)));
		});
		check("nearly empty, it lands", until(300, () -> !on() && ctx.computeOnClient(mc -> mc.player.onGround())));
		check("unhurt, before it falls", test(p -> p.getHealth() >= p.getMaxHealth()));
	}

	/** Land that is not loaded yet, by the quickest. */
	private void far() {
		suit(Phase3Suits.MARK_39, 0, y, 0);
		says("cap sur -900 -900", "Cap sur");
		ctx.getInput().holdKey(o -> o.keySprint);
		boolean fast = until(200, () -> ctx.computeOnClient(mc -> mc.player.getDeltaMovement().length()) > 2);
		ctx.waitTicks(20); // on purpose: a second of it
		ctx.getInput().releaseKey(o -> o.keySprint);
		check("the sprint key pushes it too", fast);
		arrives("far away", -900, -900, 2400);
	}

	/** Rock, lava and a roof; the place is in a hollow of its own, and so is the player. */
	private void nether() {
		sp.getServer().runOnServer(s -> {
			ServerLevel nether = s.getLevel(Level.NETHER);
			for (BlockPos at : BlockPos.betweenClosed(-6, 59, -6, 86, 80, 36)) {
				boolean edge = at.getX() == -6 || at.getX() == 86 || at.getZ() == -6 || at.getZ() == 36 || at.getY() == 80;
				boolean walls = at.getX() % 20 == 0 && at.getX() > 0 && at.getX() < 80 && (at.getX() % 40 == 0 ? at.getZ() < 30 : at.getZ() > 0);
				nether.setBlock(at, (at.getY() == 59 ? at.getX() > 4 && at.getX() < 74 ? Blocks.LAVA : Blocks.NETHERRACK : edge || walls ? Blocks.NETHERRACK : Blocks.AIR).defaultBlockState(), 2);
			}
		});
		command("execute in minecraft:the_nether run tp @a 0.5 60 15.5 0 0");
		until(400, () -> ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == Level.NETHER));
		ctx.waitTicks(40);
		full();
		says("cap sur 80 60 16", "Cap sur");
		arrives("between the walls of the Nether, over its lava", 80, 16, 2400);
		shot("c_nether");
	}
}
