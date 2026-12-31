package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.StartScreen;
import com.mcumod.core.McuConfig;
import com.mcumod.core.attachment.GearContents;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.ChooseStartPayload;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.ability.WallCrawl;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;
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

	/** Looks at every tick, and stops at the first one that will do. */
	private static boolean soon(ClientGameTestContext ctx, int limit, BooleanSupplier done) {
		for (int i = 0; i < limit; i++) {
			if (done.getAsBoolean()) return true;
			ctx.waitTick();
		}
		return done.getAsBoolean();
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
		check("five powers may be chosen, six are to be found: " + found, test(sp, p -> StartingPower.open(p).containsAll(open) && StartingPower.open(p).size() == 5) && found.size() == 6);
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
			ctx.waitTicks(5); // on purpose: what a closed screen says is heard by then, and nothing must have been chosen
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
			check("Iron Man, reactor in the chest", soon(ctx, 60, () -> test(sp, p -> HeroPowers.has(p, HeroProfile.IRON_MAN) && !StartingPower.isChoosing(p))));
			check("and nothing else", test(sp, p -> p.getInventory().isEmpty() && !Gear.wears(p, Phase2Items.MARK_5_CASE)));
			sp.getServer().runOnServer(s -> StartingPower.choose(s.getPlayerList().getPlayers().getFirst(), "thor"));
			check("one choice only", test(sp, p -> !HeroPowers.has(p, "thor")));
			for (HeroPath path : HeroPath.all()) {
				sp.getServer().runOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
					p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
					p.setAttached(McuAttachments.GEAR, GearContents.EMPTY);
					p.getInventory().clearContent();
					StartingPower.give(p, path.id());
				});
				ctx.waitTicks(30);
				check(path.id() + ": has the power", soon(ctx, 60, () -> test(sp, p -> HeroPowers.has(p, path.id()))));
				int kit = StartingPower.kit(path.id()).size();
				check(path.id() + ": and its " + kit + " things, none lost", test(sp, p -> StartingPower.kit(path.id()).stream().allMatch(item ->
						p.getInventory().contains(s -> s.is(item.getItem())) || Gear.wears(p, item.getItem())
								|| item.is(Phase1Items.ARC_REACTOR) && HeroPowers.has(p, HeroProfile.IRON_MAN))));
				ctx.waitTicks(20);
				ctx.takeScreenshot("82_" + path.id());
				if (path.id().equals("spider") || path.id().equals("panther")) powers(ctx, sp, path.id());
			}
			check("Mjolnir is still in the inventory of the worthy", test(sp, p -> {
				p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
				p.getInventory().clearContent();
				StartingPower.give(p, "thor");
				return p.getInventory().contains(new ItemStack(Phase1Items.MJOLNIR));
			}));
		}
		begin(ctx, "spider", "a power set for everyone", p -> HeroPowers.has(p, "spider") && !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty());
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
			check(what, soon(ctx, 60, () -> test(sp, ok)) && ctx.computeOnClient(mc -> !(mc.gui.screen() instanceof StartScreen)));
		}
	}
}
