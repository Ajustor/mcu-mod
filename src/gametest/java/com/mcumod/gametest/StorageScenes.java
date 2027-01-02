package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.JarvisBase;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.jarvis.WorkshopScreen;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The workshop of a base: what its assistant finds in the chests, what it makes of it over several crafts, and all that can go wrong meanwhile. */
final class StorageScenes extends HeroScenes {

	/** Ground level, where the workshop stands: cables behind it, a chest on its right, a furnace on its left. */
	private final int y;
	private final BlockPos shop, server, chest, furnace;
	private long answered;

	private StorageScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		this.y = y;
		server = new BlockPos(62, y, 0);
		shop = new BlockPos(65, y, 0);
		chest = shop.east();
		furnace = shop.west();
	}

	static void play(ClientGameTestContext ctx, String part) {
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			StorageScenes scenes = new StorageScenes(ctx, sp, ground);
			scenes.build(part.equals("toms"));
			switch (part) {
				case "orders" -> scenes.orders();
				case "trouble" -> scenes.trouble();
				case "screen" -> scenes.screen();
				case "toms" -> scenes.toms();
				case "save" -> scenes.beforeStopping();
				case "film" -> scenes.film();
				default -> throw new IllegalArgumentException(part);
			}
			failures = scenes.failures;
			save = sp.getWorldSave();
			if (!part.equals("save")) {
				McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
				return;
			}
		}
		try (TestSingleplayerContext sp = save.open()) {
			StorageScenes scenes = new StorageScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T shop(Function<WorkshopBlockEntity, T> what) {
		return level(l -> what.apply((WorkshopBlockEntity) l.getBlockEntity(shop)));
	}

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private static Map<Item, Integer> in(ServerLevel level, BlockPos... places) {
		Map<Item, Integer> all = new HashMap<>();
		for (BlockPos pos : places) if (level.getBlockEntity(pos) instanceof Container box) for (int i = 0; i < box.getContainerSize(); i++) if (!box.getItem(i).isEmpty()) all.merge(box.getItem(i).getItem(), box.getItem(i).getCount(), Integer::sum);
		return all;
	}

	private int has(Item item) {
		return level(l -> in(l, chest).getOrDefault(item, 0));
	}

	/** In the chest and in the furnace. */
	private int all(Item item) {
		return level(l -> in(l, chest, furnace).getOrDefault(item, 0));
	}

	private void fill(Object... items) {
		level(l -> {
			fill((Container) l.getBlockEntity(chest), items);
			return 0;
		});
	}

	private static void fill(Container box, Object... items) {
		box.clearContent();
		int at = 0;
		for (int i = 0; i < items.length; i += 2) for (int left = (int) items[i + 1]; left > 0; ) {
			ItemStack stack = new ItemStack((Item) items[i]);
			stack.setCount(Math.min(left, stack.getMaxStackSize()));
			left -= stack.getCount();
			box.setItem(at++, stack);
		}
		box.setChanged();
	}

	private void say(String sentence) {
		until(60, () -> level(ServerLevel::getGameTime) - answered >= 10);
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
	}

	private String hear(String part, int ticks) {
		String said = null;
		for (int i = 0; i < ticks; i++) {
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

	private void expect(String sentence, String part) {
		say(sentence);
		String said = hear(part, 300);
		check("\"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	/** By itself, once it is over. */
	private void told(String part, int ticks) {
		String said = hear(part, ticks);
		check("it says so: " + said, said != null && said.contains(part));
	}

	private boolean idle() {
		return shop(one -> !one.isBusy());
	}

	// ------------------------------------------------------------------------------------------------ in order

	private void build(boolean toms) {
		for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamemode creative @a"}) command(command);
		server(p -> p.connection.teleport(64.5, y, 4.5, 180, 25));
		check("the land is there", until(600, () -> level(l -> l.isLoaded(server.west(8)) && l.isLoaded(shop.east(12)))));
		command("fill 54 " + (y - 1) + " -8 78 " + (y - 1) + " 12 minecraft:smooth_stone");
		command("fill 58 " + y + " -1 67 " + y + " -1 mcu:stark_cable");
		server(p -> {
			BlockState state = StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(JarvisServerBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(server, state);
			state.getBlock().setPlacedBy(p.level(), server, state, p, ItemStack.EMPTY);
		});
		set(new BlockPos(59, y, 0), "mcu:arc_generator[facing=south,reactor=3]");
		check("the base listens", until(600, () -> ctx.computeOnClient(mc -> JarvisBase.hearing() != null)));
		if (!toms) expect("make a piston", "no workshop");
		set(shop, "mcu:jarvis_workshop[facing=south]");
		check("it knows the workshop", until(100, () -> level(l -> l.getBlockEntity(server) instanceof JarvisServerBlockEntity base && base.devices().stream().anyMatch(one -> one.kind() == DeviceKind.WORKSHOP))));
		check("so does this game", until(100, () -> ctx.computeOnClient(mc -> JarvisBase.hearing().crafts())));
		check("it takes current", until(200, () -> shop(one -> one.power().getAmount()) >= 1000));
		if (toms) return;
		expect("make a piston", "no chest");
		set(chest, "minecraft:chest[facing=south]");
		set(furnace, "minecraft:furnace[facing=south]");
	}

	private void orders() {
		fill(Items.OAK_LOG, 12, Items.COBBLESTONE, 192, Items.RAW_IRON, 20, Items.REDSTONE, 20, Items.COAL, 5);
		expect("how much iron is left?", "20 × Raw Iron");
		expect("how many diamonds are left?", "None left");
		expect("make two pistons", "2 × Piston");
		check("it works", until(100, () -> shop(one -> one.isBusy() && one.held() == WorkshopBlockEntity.Held.NOTHING)));
		check("the ore goes into the furnace", until(200, () -> level(l -> in(l, furnace).getOrDefault(Items.RAW_IRON, 0)) > 0));
		check("what it makes is seen", until(100, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(shop) instanceof WorkshopBlockEntity one && one.shown() != Items.AIR)));
		shot("a_at_work");
		expect("how far is the production?", "of 2");
		expect("make a chest", "still at it");
		told("2 × Piston: finished", 1200);
		check("the pistons are in the chest", has(Items.PISTON) == 2);
		check("made of what they take, and no more: " + level(l -> in(l, chest, furnace)), all(Items.RAW_IRON) == 18 && all(Items.IRON_INGOT) == 0 && has(Items.COBBLESTONE) == 184 && has(Items.REDSTONE) == 18
				&& has(Items.OAK_LOG) == 10 && has(Items.OAK_PLANKS) == 2);
		check("nothing floats over it any more", until(60, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(shop) instanceof WorkshopBlockEntity one && one.shown() == Items.AIR)));

		expect("make three hundred cobblestone slabs", "Shall I");
		check("nothing is touched before one agrees", idle() && has(Items.COBBLESTONE) == 184);
		expect("no", "Nothing was touched");
		check("nor after a no", idle() && has(Items.COBBLESTONE) == 184);
		expect("make three hundred cobblestone slabs", "Shall I");
		expect("yes", "at once");
		told("300 × Cobblestone Slab: finished", 600);
		check("half a stone each", has(Items.COBBLESTONE_SLAB) == 300 && has(Items.COBBLESTONE) == 34);

		fill(Items.DIAMOND, 4, Items.STICK, 64, Items.OAK_LOG, 4, Items.BIRCH_LOG, 4, Items.MILK_BUCKET, 3, Items.SUGAR, 2, Items.EGG, 1, Items.WHEAT, 3);
		expect("make five diamond pickaxes", "11 × Diamond");
		expect("make five diamond pickaxes", "I could make 1");
		check("nothing was taken for that", idle() && has(Items.DIAMOND) == 4);
		expect("make four planks", "Which of these");
		expect("the birch ones", "4 × Birch Planks");
		told("finished", 200);
		check("of birch", has(Items.BIRCH_PLANKS) == 4 && has(Items.BIRCH_LOG) == 3 && has(Items.OAK_LOG) == 4);
		expect("make a cake", "1 × Cake");
		told("finished", 200);
		check("the buckets come back", has(Items.CAKE) == 1 && has(Items.BUCKET) == 3 && has(Items.MILK_BUCKET) == 0);
		expect("make bedrock", "nobody crafts that");

		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		expect("combien de diamond il me reste ?", "En réserve, monsieur : 4 × "); // the game itself stays in English
		expect("fabrique deux sticks", "tout de suite");
		told("terminé et rangé", 200);
		ctx.runOnClient(mc -> ModLanguage.choose("en_us"));
	}

	/** The same orders, pointed at. */
	private void screen() {
		fill(Items.OAK_LOG, 12, Items.COBBLESTONE, 192, Items.RAW_IRON, 20, Items.REDSTONE, 20, Items.COAL, 5);
		click();
		check("its screen opens", until(60, () -> shown(one -> true)));
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		shot("s0_workshop");
		check("it makes a good deal (" + read(one -> one.found().size()) + ")", shown(one -> one.found().size() > 500 && !one.found().contains(Items.BEDROCK)));
		type("piston");
		check("found by name", shown(one -> one.found().equals(List.of(Items.PISTON, Items.STICKY_PISTON))));
		point(one -> one.choose(Items.PISTON));
		point(one -> one.count(2));
		check("what two take: " + read(one -> one.view().order()), until(60, () -> shown(one -> one.view().order().count() == 2 && one.view().order().isPossible() && one.view().order().rows().size() >= 4)));
		shot("s1_workshop_possible");
		check("nothing is taken for a look", idle() && has(Items.OAK_LOG) == 12);
		point(one -> one.count(64));
		check("too many: what is missing, and how many it could make: " + read(one -> one.view().order()), until(60, () -> shown(one -> one.view().order().count() == 64 && !one.view().order().isPossible() && one.view().order().most() > 2)));
		shot("s2_workshop_missing");
		point(WorkshopScreen::press);
		ctx.waitTicks(10); // on purpose: nothing is to happen
		check("and it does not begin", idle());
		point(one -> one.count(2));
		until(60, () -> shown(one -> one.view().order().count() == 2));
		point(WorkshopScreen::press);
		check("it works, and the screen says so", until(60, () -> shown(one -> one.view().work().isBusy() && one.view().work().item() == Items.PISTON)));
		shot("s3_workshop_works");
		point(WorkshopScreen::press);
		check("stopped from there", until(60, this::idle) && until(60, () -> shown(one -> !one.view().work().isBusy())));
		point(one -> one.choose(Items.STICK));
		point(one -> one.count(4));
		until(60, () -> shown(one -> one.view().order().item() == Items.STICK && one.view().order().count() == 4));
		point(WorkshopScreen::press);
		check("something else, to the end", until(300, () -> has(Items.STICK) >= 4) && until(600, this::idle)); // what was in the furnace comes out first

		// Only what the server allows.
		server(p -> com.mcumod.phases.stark.craft.ShopPayloads.heard(p, new com.mcumod.phases.stark.craft.ShopPayloads.Wish(shop, 1, Items.BEDROCK, 1)));
		server(p -> com.mcumod.phases.stark.craft.ShopPayloads.heard(p, new com.mcumod.phases.stark.craft.ShopPayloads.Wish(shop, 9, Items.STICK, 1)));
		check("nothing that nobody crafts, no act that is not one", idle());
		server(p -> p.connection.teleport(64.5, y, 14.5, 180, 25));
		check("gone away: it closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
		server(p -> com.mcumod.phases.stark.craft.ShopPayloads.heard(p, new com.mcumod.phases.stark.craft.ShopPayloads.Wish(shop, 1, Items.STICK, 1)));
		check("nor from so far", idle());
		server(p -> p.connection.teleport(64.5, y, 4.5, 180, 25));
		ctx.waitTicks(10); // on purpose: the game follows
		// Somebody else's, whose server is far away: plugged into this one, it does not change hands.
		command("data merge block " + shop.getX() + " " + shop.getY() + " " + shop.getZ() + " {home:[I;100000,64,100000],keeper:[I;1,2,3,4]}");
		ctx.waitTicks(90); // on purpose: it looks around every two seconds, and nothing is to happen
		check("nobody takes a workshop over by plugging it in", sp.getServer().computeOnServer(s -> s.overworld().getBlockEntity(shop).saveWithoutMetadata(s.registryAccess()).getIntArray("keeper").map(k -> k.length == 4 && k[0] == 1 && k[3] == 4).orElse(false)));
		click();
		ctx.waitTicks(20); // on purpose: nothing is to happen
		check("nor does it open for anybody else", !shown(one -> true));
		expect("make two sticks", "This base has no workshop");
		check("nor by voice", idle());
		command("data remove block " + shop.getX() + " " + shop.getY() + " " + shop.getZ() + " home");
		// Without a base.
		set(server, "air");
		click();
		check("without a base too", until(60, () -> shown(one -> true)));
		set(shop, "air");
		check("broken while open: it closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
	}

	private <T> T read(Function<WorkshopScreen, T> what) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof WorkshopScreen screen ? what.apply(screen) : null);
	}

	private boolean shown(java.util.function.Predicate<WorkshopScreen> what) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof WorkshopScreen screen && what.test(screen));
	}

	private void point(java.util.function.Consumer<WorkshopScreen> what) {
		ctx.waitTicks(5); // on purpose: the server listens to one wish in four ticks
		ctx.runOnClient(mc -> what.accept((WorkshopScreen) mc.gui.screen()));
	}

	private void type(String text) {
		point(one -> one.seek(text));
	}

	private void click() {
		server(p -> p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(shop), Direction.UP, shop, false)));
	}

	private void trouble() {
		// Somebody helps themselves while the ore cooks.
		fill(Items.RAW_IRON, 3, Items.COAL, 2, Items.STICK, 8);
		expect("make an iron pickaxe", "1 × Iron Pickaxe");
		check("the ore cooks", until(200, () -> level(l -> in(l, furnace).getOrDefault(Items.RAW_IRON, 0)) == 3));
		level(l -> ((Container) l.getBlockEntity(chest)).getItem(2).split(8));
		told("we lack", 900);
		check("the iron is in the chest, none is lost: " + level(l -> in(l, chest, furnace)), idle() && until(200, () -> has(Items.IRON_INGOT) == 3));

		// Nothing to burn.
		fill(Items.RAW_IRON, 3, Items.STICK, 8);
		level(l -> {
			((Container) l.getBlockEntity(furnace)).clearContent();
			return 0;
		});
		expect("make an iron pickaxe", "1 × Coal");
		// No room: the chest has no empty place but the one the stone leaves.
		fill(Items.STONE, 64, Items.DIRT, 64 * 26);
		expect("make four stone bricks", "4 × Stone Bricks");
		check("it waits for room", until(100, () -> shop(WorkshopBlockEntity::held) == WorkshopBlockEntity.Held.FULL));
		check("and has taken nothing for it", has(Items.STONE) == 64);
		expect("how far is the production?", "no room left");
		shot("b_full");
		level(l -> ((Container) l.getBlockEntity(chest)).getItem(5).split(64));
		told("finished", 200);
		check("there they are", has(Items.STONE_BRICKS) == 4);

		// Stopped: what is in the furnace still comes back.
		fill(Items.RAW_IRON, 4, Items.COAL, 2);
		expect("make four iron ingots", "4 × Iron Ingot");
		check("the ore is in", until(200, () -> level(l -> in(l, furnace).getOrDefault(Items.RAW_IRON, 0)) >= 1));
		expect("stop the production", "stopped");
		check("no more of it", idle());
		check("what was cooking is fetched all the same", until(1200, () -> has(Items.IRON_INGOT) == 4));
		expect("how far is the production?", "idle");

		// Cut off in the middle.
		fill(Items.RAW_IRON, 2, Items.COAL, 2);
		expect("make two iron ingots", "2 × Iron Ingot");
		level(l -> {
			l.setBlockAndUpdate(shop.north(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			((WorkshopBlockEntity) l.getBlockEntity(shop)).power().amount = 0;
			return 0;
		});
		check("without current it waits", until(60, () -> shop(WorkshopBlockEntity::held) == WorkshopBlockEntity.Held.CURRENT));
		check("and goes dark", until(60, () -> level(l -> !l.getBlockState(shop).getValue(com.mcumod.phases.stark.craft.WorkshopBlock.WORKING))));
		set(shop.north(), "mcu:stark_cable");
		told("2 × Iron Ingot: finished", 1200);
		check("all of it", has(Items.IRON_INGOT) == 2);

		// Broken: nothing was in it.
		fill(Items.OAK_LOG, 1);
		level(l -> l.destroyBlock(shop, true));
		check("it gives itself back", until(40, () -> test(p -> p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(shop).inflate(3)).stream().anyMatch(one -> one.getItem().is(StarkBlocks.WORKSHOP.asItem())))));
		expect("make four oak planks", "no workshop");
	}

	private void beforeStopping() {
		fill(Items.RAW_IRON, 8, Items.COAL, 4, Items.STICK, 8);
		expect("make two iron pickaxes", "Shall I"); // over a minute
		expect("yes", "2 × Iron Pickaxe");
		check("the ore cooks", until(300, () -> level(l -> in(l, furnace).getOrDefault(Items.IRON_INGOT, 0) + in(l, chest).getOrDefault(Items.IRON_INGOT, 0)) >= 1));
		check("not over yet", !idle());
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		check("it goes on where it was", until(200, () -> shop(WorkshopBlockEntity::isBusy)));
		check("until they are made", until(1600, this::idle));
		check("two of them, and nothing lost: " + level(l -> in(l, chest, furnace)), has(Items.IRON_PICKAXE) == 2 && all(Items.RAW_IRON) + all(Items.IRON_INGOT) == 2 && has(Items.STICK) == 4);
	}

	/** A whole network behind one block of Tom's Simple Storage: chests it never touches. */
	private void toms() {
		if (!FabricLoader.getInstance().isModLoaded("toms_storage")) {
			check("Tom's Simple Storage is there", false);
			return;
		}
		BlockPos connector = shop.east(), first = connector.east(), second = first.east();
		set(first, "minecraft:barrel");
		set(second, "minecraft:barrel");
		set(connector, "toms_storage:inventory_connector");
		level(l -> {
			fill((Container) l.getBlockEntity(first), Items.OAK_LOG, 8, Items.COBBLESTONE, 64);
			fill((Container) l.getBlockEntity(second), Items.IRON_INGOT, 9, Items.REDSTONE, 9);
			return 0;
		});
		ctx.waitTicks(60); // on purpose: the network looks around itself now and then
		expect("how much iron is left?", "9 × Iron Ingot");
		expect("make nine pistons", "9 × Piston");
		told("finished", 400);
		Map<Item, Integer> all = level(l -> in(l, first, second));
		check("made out of both barrels, and put back there: " + all, all.getOrDefault(Items.PISTON, 0) == 9 && !all.containsKey(Items.IRON_INGOT) && !all.containsKey(Items.REDSTONE) && all.get(Items.COBBLESTONE) == 28);
		shot("c_toms");
	}

	private void film() {
		fill(Items.OAK_LOG, 12, Items.COBBLESTONE, 192, Items.RAW_IRON, 20, Items.REDSTONE, 20, Items.COAL, 5, Items.IRON_INGOT, 40);
		ctx.waitTicks(60); // on purpose: what was told at the start goes away
		FixedCamera.follow(ctx, new Vec3(66.1, y + 1.75, 1.9), new Vec3(65.5, y + 0.85, 0.5), 60);
		Film film = Film.start(ctx, "atelier").roll(5);
		say("make six crafters");
		film.roll(75);
		film.stop();
		FixedCamera.leave(ctx);
		check("filmed", true);
	}
}
