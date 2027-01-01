package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.StartScreen;
import com.mcumod.core.McuConfig;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.GearContents;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.ChooseStartPayload;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.ability.WallCrawl;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** The first minute of a newcomer, by the mouse, then what comes with each power. */
final class StartScenes {

	private static void check(String what, boolean ok) {
		McuMod.LOGGER.info("[check] {} {}", ok ? "ok" : "FAIL", what);
	}

	private static boolean test(TestSingleplayerContext sp, Predicate<ServerPlayer> what) {
		return sp.getServer().computeOnServer(s -> what.test(s.getPlayerList().getPlayers().getFirst()));
	}

	/** The same, as soon as it is so. */
	private static boolean soon(ClientGameTestContext ctx, TestSingleplayerContext sp, Predicate<ServerPlayer> what) {
		for (int i = 0; i < 60; i++) {
			if (test(sp, what)) return true;
			ctx.waitTick();
		}
		return false;
	}

	private static boolean asked(ClientGameTestContext ctx) {
		for (int i = 0; i < 100; i++) {
			if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof StartScreen)) return true;
			ctx.waitTick();
		}
		return false;
	}

	private static void click(ClientGameTestContext ctx, Function<StartScreen, int[]> where) {
		double[] at = ctx.computeOnClient(mc -> {
			int[] middle = where.apply((StartScreen) mc.gui.screen());
			double scale = mc.getWindow().getGuiScale();
			return new double[]{middle[0] * scale, middle[1] * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(1); // the left one
		ctx.waitTicks(4);
	}

	/** As whoever may give powers. */
	private static void choose(TestSingleplayerContext sp) {
		sp.getServer().runOnServer(s -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withEntity(s.getPlayerList().getPlayers().getFirst()), "mcu choose"));
	}

	private static String chosen(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof StartScreen start ? start.chosen() : null);
	}

	private static void language(ClientGameTestContext ctx, String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}

	/** What the world holds is told, not given: by the mouse, by a game that asks for it all the same, in both languages and at the smallest size. */
	private static void locked(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		List<String> open = List.of("iron_man", "soldier", "hulk", "mystic", "panther");
		List<String> found = HeroPath.all().stream().map(HeroPath::id).filter(path -> !open.contains(path)).toList();
		check("five powers may be chosen, eight are to be found: " + found, test(sp, p -> StartingPower.open(p).containsAll(open) && StartingPower.open(p).size() == 5) && found.size() == 8);
		click(ctx, s -> s.centre("panther"));
		boolean kept = true;
		for (String path : found) {
			click(ctx, s -> s.centre(path));
			kept &= "panther".equals(chosen(ctx));
			ctx.takeScreenshot("80_found_" + path);
			click(ctx, StartScreen::centreOfGo);
			kept &= chosen(ctx) != null && test(sp, StartingPower::isChoosing);
		}
		check("a click on them only tells where they are", kept);
		for (String path : found) ctx.runOnClient(mc -> ClientPlayNetworking.send(new ChooseStartPayload(path)));
		ctx.waitTicks(10); // on purpose: nothing must happen
		check("asked for all the same, they are refused", test(sp, p -> StartingPower.isChoosing(p) && HeroPowers.profile(p).paths().isEmpty()));
		for (String code : new String[]{"fr_fr", "en_us"}) {
			language(ctx, code);
			for (int width : new int[]{640, 1920}) {
				ctx.getInput().resizeWindow(width, width == 640 ? 480 : 1080); // 320 by 240 for the smallest
				ctx.waitTicks(4);
				String name = "80_" + code + (width == 640 ? "_small" : "");
				click(ctx, s -> s.centre("panther"));
				ctx.takeScreenshot(name + "_open");
				boolean fits = true;
				click(ctx, s -> s.centre(HeroProfile.IRON_MAN));
				ctx.takeScreenshot(name + "_iron_man");
				fits &= ctx.computeOnClient(mc -> ((StartScreen) mc.gui.screen()).fits());
				click(ctx, s -> s.centre("panther"));
				for (String path : found) {
					click(ctx, s -> s.centre(path));
					ctx.takeScreenshot(name + "_" + path);
					fits &= ctx.computeOnClient(mc -> ((StartScreen) mc.gui.screen()).fits());
				}
				check(name + ": all of it is on the screen", fits);
			}
		}
	}

	static void play(ClientGameTestContext ctx) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("mcu.json");
		check("settings file written", Files.exists(file));
		McuConfig.setStartingPower(McuConfig.CHOICE);
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			check("a newcomer is asked", asked(ctx));
			ctx.waitTicks(5);
			ctx.takeScreenshot("80_human");
			locked(ctx, sp);
			ctx.setScreen(() -> null);
			ctx.waitTicks(5);
			check("closed without a word: still waiting", test(sp, p -> StartingPower.isChoosing(p) && HeroPowers.profile(p).paths().isEmpty()));
			sp.getServer().runOnServer(s -> s.getCommands().performPrefixedCommand(s.getPlayerList().getPlayers().getFirst().createCommandSourceStack(), "mcu choose"));
			check("asked again on demand", asked(ctx));
			check("among those that are open, for whoever is no operator", test(sp, p -> StartingPower.open(p).size() == 5));
			ctx.setScreen(() -> null);
			choose(sp);
			check("and for an operator too", asked(ctx));
			check("who is a newcomer all the same: only those that are open", test(sp, p -> StartingPower.open(p).size() == 5));
			click(ctx, s -> s.centre(""));
			click(ctx, StartScreen::centreOfGo);
			for (int i = 0; i < 100 && test(sp, StartingPower::isChoosing); i++) ctx.waitTick();
			choose(sp);
			check("asked later, once they have answered", asked(ctx));
			check("an operator may choose any", test(sp, p -> StartingPower.open(p).size() == HeroPath.all().size()));
			ctx.setScreen(() -> null);
			choose(sp);
			check("and still may when the screen was closed meanwhile", asked(ctx) && test(sp, p -> StartingPower.open(p).size() == HeroPath.all().size()));
			for (HeroPath path : HeroPath.all()) {
				click(ctx, s -> s.centre(path.id()));
				check(path.id() + " can be chosen then", path.id().equals(chosen(ctx)));
				ctx.takeScreenshot("81_" + path.id());
			}
			click(ctx, s -> s.centre(HeroProfile.IRON_MAN));
			click(ctx, StartScreen::centreOfGo);
			ctx.waitTicks(10);
			check("Iron Man, reactor in the chest", test(sp, p -> HeroPowers.has(p, HeroProfile.IRON_MAN) && !StartingPower.isChoosing(p)));
			check("and the Mark I on his back, whole", test(sp, p -> worn(p) == 4));
			check("and nothing else", test(sp, p -> carried(p) == 0 && !Gear.wears(p, Phase2Items.MARK_5_CASE)));
			sp.getServer().runOnServer(s -> StartingPower.choose(s.getPlayerList().getPlayers().getFirst(), "thor"));
			check("one choice only", test(sp, p -> !HeroPowers.has(p, "thor")));
			for (HeroPath path : HeroPath.all()) {
				sp.getServer().runOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
					p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
					p.setAttached(McuAttachments.GEAR, GearContents.EMPTY);
					p.getInventory().clearContent();
					begin(p, path.id());
				});
				ctx.waitTicks(30);
				check(path.id() + ": has the power", test(sp, p -> HeroPowers.has(p, path.id())));
				int kit = StartingPower.kit(path.id()).size();
				check(path.id() + ": and its " + kit + " things, none lost", test(sp, p -> StartingPower.kit(path.id()).stream().allMatch(item ->
						p.getInventory().contains(s -> s.is(item.getItem())) || Gear.wears(p, item.getItem())
								|| item.is(Phase1Items.ARC_REACTOR) && HeroPowers.has(p, HeroProfile.IRON_MAN))));
				ctx.waitTicks(20);
				ctx.takeScreenshot("82_" + path.id());
				if (path.id().equals("spider") || path.id().equals("panther")) powers(ctx, sp, path.id());
			}
			markOne(ctx, sp);
			check("Mjolnir is still in the inventory of the worthy", test(sp, p -> {
				p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
				p.getInventory().clearContent();
				StartingPower.give(p, "thor");
				return p.getInventory().contains(new ItemStack(Phase1Items.MJOLNIR));
			}));
		}
		begin(ctx, "spider", "a power set for everyone", p -> HeroPowers.has(p, "spider") && !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty());
		begin(ctx, HeroProfile.IRON_MAN, "Iron Man for everyone, in his Mark I", p -> HeroPowers.has(p, HeroProfile.IRON_MAN) && worn(p) == 4 && carried(p) == 0);
		begin(ctx, McuConfig.RANDOM, "a power drawn at random, of those that are open", p -> HeroPowers.profile(p).paths().size() == 1 && StartingPower.open(p).containsAll(HeroPowers.profile(p).paths()));
		McuConfig.setAllStartingPowers(true);
		McuConfig.setStartingPower(McuConfig.CHOICE);
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			check("a server that opens them all: asked", asked(ctx));
			click(ctx, s -> s.centre("loki"));
			click(ctx, StartScreen::centreOfGo);
			for (int i = 0; i < 100 && !test(sp, p -> HeroPowers.has(p, "loki")); i++) ctx.waitTick();
			check("and Loki it is", test(sp, p -> HeroPowers.has(p, "loki")));
		} finally {
			McuConfig.setAllStartingPowers(false);
		}
		begin(ctx, McuConfig.NONE, "nothing asked, nothing given", p -> HeroPowers.profile(p).paths().isEmpty() && !StartingPower.isChoosing(p));
	}

	/** What they answer to the question of the start, whatever they were before. */
	private static void begin(ServerPlayer p, String path) {
		p.removeAttached(McuAttachments.HAD_REACTOR);
		answer(p, path);
	}

	private static void answer(ServerPlayer p, String path) {
		p.setAttached(McuAttachments.CHOOSING_POWER, true);
		p.setAttached(McuAttachments.CHOOSING_ANY, true);
		StartingPower.choose(p, path);
	}

	/** Pieces of the Mark I in their places. */
	private static int worn(ServerPlayer p) {
		return (int) Arrays.stream(SuitPiece.values()).filter(piece -> p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_I, piece))).count();
	}

	/** Things in the bag and in the hand, whatever they are. */
	private static int carried(ServerPlayer p) {
		return (int) p.getInventory().getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).count();
	}

	private static void nobody(ServerPlayer p) {
		p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
		p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
		p.setAttached(McuAttachments.GEAR, GearContents.EMPTY);
		p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		p.removeAttached(McuAttachments.RESOURCES);
		p.removeAttached(McuAttachments.HAD_REACTOR);
		p.getInventory().clearContent();
	}

	private static void server(TestSingleplayerContext sp, Consumer<ServerPlayer> what) {
		sp.getServer().runOnServer(s -> what.accept(s.getPlayerList().getPlayers().getFirst()));
	}

	/** All that makes a Mark I one, as numbers and words: compared between the one of the start and one put on by hand. */
	private static String state(TestSingleplayerContext sp) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			StringBuilder all = new StringBuilder("worn " + worn(p) + ", sealed " + p.getAttachedOrCreate(McuAttachments.SUIT_LOCK).sealedMask() + ", health " + p.getMaxHealth() + ", armour "
					+ p.getAttributeValue(Attributes.ARMOR) + ", energy " + p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
			for (SuitPiece piece : SuitPiece.values()) all.append(", ").append(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getComponentsPatch());
			return all.toString();
		});
	}

	/** The one of the start is worth one put on by hand, and is only had once. */
	private static void markOne(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		server(sp, p -> {
			nobody(p);
			p.setAttached(McuAttachments.ARC_REACTOR, 0);
			HeroPowers.grantPath(p, HeroProfile.IRON_MAN);
		});
		for (SuitPiece piece : SuitPiece.values()) {
			server(sp, p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.piece(Phase1Suits.MARK_I, piece))));
			ctx.waitTicks(5);
			ctx.getInput().pressKey(Keys.USE);
			ctx.waitTicks(5);
		}
		ctx.waitTicks(25);
		String byHand = state(sp);
		server(sp, p -> {
			nobody(p);
			begin(p, HeroProfile.IRON_MAN);
		});
		ctx.waitTicks(35);
		String given = state(sp);
		check("the Mark I of the start is one put on by hand: " + given + (given.equals(byHand) ? "" : " / " + byHand), given.startsWith("worn 4") && given.equals(byHand));

		sp.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0"); // away from the wall of the spider
		var golem = net.minecraft.world.entity.EntityTypes.IRON_GOLEM;
		float least = ResourceType.ARC_ENERGY.max();
		for (boolean rocket : new boolean[]{false, true}) {
			server(sp, p -> {
				var target = golem.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				target.setNoAi(true);
				target.snapTo(p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(rocket ? 9 : 4)));
				p.level().addFreshEntity(target);
			});
			ctx.waitTicks(10);
			ctx.getInput().holdKeyFor(rocket ? Keys.SECONDARY : Keys.PRIMARY, rocket ? 1 : 25);
			// The reactor makes up for it within a second.
			for (int i = 0; i < (rocket ? 50 : 5); i++) {
				least = Math.min(least, sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY)));
				ctx.waitTicks(1);
			}
			ctx.takeScreenshot("84_" + (rocket ? "rocket" : "flamethrower"));
			check((rocket ? "its rocket" : "its flamethrower") + " works at once", sp.getServer().computeOnServer(s -> s.overworld().getEntities(golem, e -> true).stream().anyMatch(e -> e.getHealth() < e.getMaxHealth())));
			sp.getServer().runOnServer(s -> s.overworld().getEntities(golem, e -> true).forEach(net.minecraft.world.entity.Entity::discard));
		}
		check("and so does what it takes from the reactor (" + least + ")", least < ResourceType.ARC_ENERGY.max());
		// The jump is a skill of level 2, on this one as on any other.
		server(sp, p -> p.setAttached(McuAttachments.HERO_PROGRESS, new HeroProgress(Map.of(HeroProfile.IRON_MAN, 9000), Map.of("rocket_jump", 1), List.of())));
		ctx.waitTicks(5);
		double low = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getY());
		ctx.getInput().pressKey(Keys.UTILITY);
		check("its jump, once learnt", soon(ctx, sp, p -> p.getY() > low + 3));
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		ctx.waitTicks(3);
		for (int slot = 5; slot < 9; slot++) {
			int armour = slot;
			ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, armour, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player));
			ctx.waitTicks(3);
		}
		ctx.setScreen(() -> null);
		check("it comes off by hand", soon(ctx, sp, p -> worn(p) == 0 && carried(p) == 4));
		server(sp, p -> {
			Renunciation.renounce(p, HeroProfile.IRON_MAN);
			answer(p, HeroProfile.IRON_MAN);
		});
		check("given up and chosen again: no second one", test(sp, p -> HeroPowers.has(p, HeroProfile.IRON_MAN) && worn(p) == 0 && carried(p) == 5)); // and the first reactor
		server(sp, p -> {
			nobody(p);
			StartingPower.give(p, HeroProfile.IRON_MAN);
		});
		check("nor any for whoever becomes Iron Man later", test(sp, p -> HeroPowers.has(p, HeroProfile.IRON_MAN) && worn(p) == 0 && carried(p) == 0));
		server(sp, p -> {
			nobody(p);
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
			begin(p, HeroProfile.IRON_MAN);
		});
		check("where something is worn already, the piece is in the bag", test(sp, p -> worn(p) == 3 && carried(p) == 1 && p.getItemBySlot(EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.LEATHER_HELMET)));
	}

	/** By their keys, without a single skill point. */
	private static void powers(ClientGameTestContext ctx, TestSingleplayerContext sp, String path) {
		boolean spider = path.equals("spider");
		check(path + ": a stronger body", test(sp, p -> p.getAttributeValue(Attributes.ATTACK_DAMAGE) > 1.01 && p.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.43));
		sp.getServer().runOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			p.teleportTo(p.getX(), p.getY(), p.getZ());
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
			var at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(spider ? 6 : 2));
			var golem = net.minecraft.world.entity.EntityTypes.IRON_GOLEM.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			golem.setNoAi(true);
			golem.snapTo(at);
			p.level().addFreshEntity(golem);
		});
		ctx.waitTicks(10);
		ctx.getInput().pressKey(Keys.PRIMARY);
		ctx.waitTicks(12);
		ctx.takeScreenshot("83_" + path);
		check(path + ": primary works at once", sp.getServer().computeOnServer(s -> s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, e -> true).stream()
				.anyMatch(e -> spider ? e.hasAttached(McuAttachments.WEBBED) : e.getHealth() < e.getMaxHealth())));
		sp.getServer().runOnServer(s -> s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, e -> true).forEach(net.minecraft.world.entity.Entity::discard));
		if (!spider) return;
		sp.getServer().runOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var source = s.createCommandSourceStack().withSuppressedOutput();
			int x = p.getBlockX(), y = p.getBlockY(), z = p.getBlockZ();
			s.getCommands().performPrefixedCommand(source, "fill " + (x - 2) + " " + y + " " + (z - 3) + " " + (x + 2) + " " + (y + 9) + " " + (z - 3) + " minecraft:stone");
			s.getCommands().performPrefixedCommand(source, "tp @a " + (x + 0.5) + " " + y + " " + (z - 1.5) + " 180 0");
		});
		ctx.waitTicks(10);
		double low = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getY());
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.getInput().holdKeyFor(options -> options.keyJump, 3);
		ctx.waitTicks(25);
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("spider: climbs walls at once", test(sp, p -> p.getAttachedOrElse(McuAttachments.WALL_GRIP, 0) == WallCrawl.WALL && p.getY() > low + 2));
	}

	private static void begin(ClientGameTestContext ctx, String how, String what, Predicate<ServerPlayer> ok) {
		McuConfig.setStartingPower(how);
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			ctx.waitTicks(20);
			check(what, test(sp, ok) && ctx.computeOnClient(mc -> !(mc.gui.screen() instanceof StartScreen)));
		}
	}
}
