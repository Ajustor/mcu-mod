package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.SuitTask.Kind;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.platform.FloorItem;
import com.mcumod.phases.stark.platform.FloorPlan;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mcumod.phases.stark.ward.Lent;
import com.mcumod.phases.stark.ward.SuitOrders;
import com.mcumod.phases.stark.ward.Wards;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** An arc reactor in the suit itself: by hand, wherever the suit goes, and what it is worth. Every reactor there is is counted at every tick. */
final class ReactorSuitScenes extends HeroScenes {

	/** Somebody who does not play. */
	private static final UUID TONY = new UUID(0, 7);
	private static final int CHEST = Inventory.INVENTORY_SIZE + EquipmentSlot.CHEST.getIndex();
	private static final String KEEP = "gamerule keep_inventory ";
	private static final java.util.Set<SuitCarrier> CARRIERS = new java.util.HashSet<>();
	private static volatile List<BlockPos> places = List.of();
	/** How many there should be, one digit for each kind, the best first; how many there were instead. */
	private static volatile int expected;
	private static volatile String odd = "";
	/** How often the client changed its mind about the path. */
	private static volatile int turns;
	private static boolean open, counting;

	private final BlockPos near, other;

	private ReactorSuitScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		near = new BlockPos(52, y, 2);
		other = new BlockPos(66, y, 4);
		places = List.of(near, other);
	}

	static void play(ClientGameTestContext ctx) {
		if (!counting) {
			ServerTickEvents.END_SERVER_TICK.register(server -> {
				int n = tally(server);
				if (n != expected && odd.length() < 200) odd += (odd.isEmpty() ? "" : ", ") + named(n) + " at " + server.getTickCount();
			});
			ClientTickEvents.END_CLIENT_TICK.register(mc -> {
				if (mc.player == null) return;
				boolean now = HeroPowers.has(mc.player, HeroProfile.IRON_MAN);
				if (now != open) turns++;
				open = now;
			});
		}
		counting = true;
		int ground, failures;
		TestWorldSave save;
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			ReactorSuitScenes scenes = new ReactorSuitScenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("bag")) scenes.bag();
			if (part.isEmpty() || part.equals("standing")) scenes.standing();
			if (part.isEmpty() || part.equals("moves")) scenes.moves();
			if (part.isEmpty() || part.equals("battery")) scenes.battery();
			if (part.isEmpty() || part.equals("charge")) scenes.charge();
			if (part.isEmpty() || part.equals("best")) scenes.best();
			if (part.isEmpty() || part.equals("path")) scenes.path();
			if (part.isEmpty() || part.equals("lent")) scenes.lent();
			if (part.isEmpty() || part.equals("fists")) scenes.fists();
			if (part.equals("look")) scenes.look();
			if (part.equals("films")) scenes.films();
			if (part.isEmpty() || part.equals("save")) scenes.beforeStopping();
			failures = scenes.failures;
			save = sp.getWorldSave();
			if (!part.isEmpty() && !part.equals("save")) {
				McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
				return;
			}
		}
		try (TestSingleplayerContext sp = save.open()) {
			ReactorSuitScenes scenes = new ReactorSuitScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ counting

	private static int tally(MinecraftServer server) {
		int n = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += in(p.getInventory().getItem(i));
			n += in(p.containerMenu.getCarried()) + worth(ArcReactor.inChest(p));
			for (SuitPiece piece : SuitPiece.values()) n += in(UnderSuit.get(p, piece));
		}
		for (ServerLevel level : server.getAllLevels()) for (Entity e : level.getAllEntities()) {
			if (e.isRemoved()) continue;
			if (e instanceof SuitCarrier carrier) CARRIERS.add(carrier);
			if (e instanceof FlyingSuitPiece piece) n += in(piece.getItem());
			if (e instanceof ItemEntity item) n += in(item.getItem());
			if (e instanceof SuitSentry suit) for (SuitPiece piece : SuitPiece.values()) n += in(suit.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)));
		}
		CARRIERS.removeIf(carrier -> carrier.isRemoved() || carrier.level().getServer() != server);
		for (SuitCarrier carrier : CARRIERS) for (ItemStack held : carrier.held()) n += in(held);
		ServerLevel overworld = server.overworld();
		n += Stations.of(overworld).inTransit().mapToInt(ReactorSuitScenes::in).sum();
		for (BlockPos at : places) {
			if (overworld.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) continue;
			if (overworld.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPiece piece : SuitPiece.values()) n += in(station.piece(piece));
			if (overworld.getBlockEntity(at.below()) instanceof SuitPlatformBlockEntity platform) for (SuitPiece piece : SuitPiece.values()) n += in(platform.piece(piece));
			if (overworld.getBlockEntity(at) instanceof ChestBlockEntity chest) for (int i = 0; i < chest.getContainerSize(); i++) n += in(chest.getItem(i));
		}
		return n;
	}

	/** What is written on it, and not what {@link SuitReactor#get} makes of it: one left on a share without the torso counts too. */
	private static int in(ItemStack stack) {
		int n = (stack.getItem() instanceof ArcReactorItem item ? worth(item.reactor()) : worth((ArcReactor) stack.get(BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(McuMod.id("suit_reactor"))))) * stack.getCount();
		for (ItemStack inside : SuitCarrierItem.contents(stack)) n += in(inside);
		return n;
	}

	private static int worth(ArcReactor reactor) {
		return reactor == null ? 0 : (int) Math.pow(10, reactor.ordinal());
	}

	private static String named(int tally) {
		return "%04d".formatted(tally);
	}

	/** Those and no others, from now on. */
	private void count(ArcReactor... reactors) {
		ctx.waitTicks(1);
		int n = 0;
		for (ArcReactor reactor : reactors) n += worth(reactor);
		expected = n;
		ctx.waitTicks(1);
		odd = "";
	}

	private void whole(String what) {
		ctx.waitTicks(2);
		int now = sp.getServer().computeOnServer(ReactorSuitScenes::tally);
		check(what + ": " + named(expected) + " at every tick, now " + named(now) + (odd.isEmpty() ? "" : ", but " + odd), odd.isEmpty() && now == expected);
		odd = "";
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "immediate_respawn true", "mob_griefing false", "show_advancement_messages false", "send_command_feedback false")) command("gamerule " + rule);
		command("time set noon");
		command("spawnpoint @a 60 " + y + " 2");
		clean();
	}

	/** Nobody has ever had a reactor. */
	private void clean() {
		ctx.setScreen(() -> null);
		command("gamemode survival @a");
		command(KEEP + "false");
		server(p -> Wards.detach(p, Wards.Why.QUIT));
		for (BlockPos at : places) level(l -> {
			if (l.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPart part : SuitPart.values()) while (!station.release(part).isEmpty()) ;
			if (l.getBlockEntity(at) instanceof ChestBlockEntity chest) chest.clearContent();
			return l.removeBlock(at, false);
		});
		command("kill @e[type=!minecraft:player]");
		command("kill @e[type=minecraft:item]");
		command("effect clear @a");
		for (int up = 0; up <= 10; up += 5) command("fill 35 " + (y + up) + " -40 85 " + (y + up + 4) + " 12 air");
		command("fill 35 " + (y - 1) + " -40 85 " + (y - 1) + " 12 grass_block");
		server(p -> {
			p.containerMenu.setCarried(ItemStack.EMPTY);
			p.getAbilities().flying = false;
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			p.removeAttached(McuAttachments.HAD_REACTOR);
			p.setAttached(McuAttachments.ARC_REACTOR, 0);
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.getInventory().setSelectedSlot(0);
		});
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.player.getInventory().setSelectedSlot(0);
		});
		stand(60.5, 0.5, 180, 5);
		count();
	}

	/** Has the path, all of it, and one in the chest or not. */
	private void iron(ArcReactor own) {
		server(p -> {
			HeroPowers.grantPath(p, HeroProfile.IRON_MAN);
			maxOut(p, HeroProfile.IRON_MAN);
			if (own == null) ArcReactorItem.uninstall(p);
			else p.setAttached(McuAttachments.ARC_REACTOR, own.ordinal());
		});
		ctx.waitTicks(2);
	}

	private void stand(double x, double z, float yaw, float pitch) {
		command("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(15);
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T player(Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	private Vec3 at(double x, double z) {
		return new Vec3(x, y, z);
	}

	private UUID me() {
		return player(ServerPlayer::getUUID);
	}

	private static ItemStack chest(SuitDefinition suit, ArcReactor reactor, long charge) {
		ItemStack chest = new ItemStack(Phase1Items.piece(suit, SuitPiece.CHEST));
		SuitReactor.set(chest, reactor);
		if (SuitCharge.isIn(chest)) SuitCharge.set(chest, charge);
		return chest;
	}

	private static List<ItemStack> pieces(SuitDefinition suit, ArcReactor reactor, long charge) {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET)) pieces.add(piece == SuitPiece.CHEST ? chest(suit, reactor, charge) : new ItemStack(Phase1Items.piece(suit, piece)));
		return pieces;
	}

	private void wear(SuitDefinition suit, ArcReactor reactor, long charge) {
		server(p -> {
			dress(p, suit);
			p.setItemSlot(EquipmentSlot.CHEST, chest(suit, reactor, charge));
		});
		ctx.waitTicks(3);
	}

	private void station(BlockPos at, UUID owner, SuitDefinition suit, ArcReactor reactor, long charge) {
		level(l -> {
			var state = StarkBlocks.STATION.defaultBlockState().setValue(SuitStationBlock.FACING, Direction.SOUTH);
			l.setBlock(at, state, 2);
			return l.setBlock(at.above(), state.setValue(SuitStationBlock.HALF, SuitStationBlock.Half.UPPER), 3);
		});
		int[] id = UUIDUtil.uuidToIntArray(owner);
		command("data merge block " + at.getX() + " " + at.getY() + " " + at.getZ() + " {owner:[I;" + id[0] + "," + id[1] + "," + id[2] + "," + id[3] + "]}");
		level(l -> {
			if (suit != null && !((SuitStationBlockEntity) l.getBlockEntity(at)).accept(owner, pieces(suit, reactor, charge))) McuMod.LOGGER.error("[check] FAIL the station refused the suit");
			return 0;
		});
		ctx.waitTicks(12);
	}

	private SuitSentry post(UUID owner, SuitDefinition suit, ArcReactor reactor, long charge, Vec3 at, float yaw) {
		level(l -> SuitSentry.stand(l, owner, pieces(suit, reactor, charge), at, yaw, SuitTask.guard(at)));
		ctx.waitTicks(8);
		return left(suit);
	}

	private SuitSentry left(SuitDefinition suit) {
		return level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.suit() == suit).stream().findFirst().orElse(null));
	}

	private boolean stands() {
		return level(l -> !l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved()).isEmpty());
	}

	private ItemStack chestOf(SuitSentry suit) {
		return suit.getItemBySlot(EquipmentSlot.CHEST);
	}

	private ArcReactor inside(SuitSentry suit) {
		return level(l -> SuitReactor.get(chestOf(suit)));
	}

	private ArcReactor inside(BlockPos station) {
		return level(l -> l.getBlockEntity(station) instanceof SuitStationBlockEntity s ? SuitReactor.get(s.chest()) : null);
	}

	private ArcReactor worn() {
		return player(ArcReactor::inSuit);
	}

	private boolean wears(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem item) || item.suit() != suit) return false;
			return !SuitParts.isShare(p.getItemBySlot(EquipmentSlot.CHEST));
		});
	}

	private void hold(ItemStack stack) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, stack));
		ctx.waitTicks(3);
	}

	private static ItemStack item(ArcReactor reactor) {
		return new ItemStack(Phase1Items.reactor(reactor));
	}

	private boolean holds(ArcReactor reactor) {
		return test(p -> p.getMainHandItem().is(Phase1Items.reactor(reactor)));
	}

	private boolean emptyHanded() {
		return test(p -> p.getMainHandItem().isEmpty());
	}

	/** The key, on whatever they look at. */
	private void use() {
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(4);
	}

	private void press(KeyMapping key) {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
		tap(key, 2);
	}

	private String overlay() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component text ? text.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private void silence() {
		ctx.runOnClient(mc -> mc.gui.hud.setOverlayMessage(Component.empty(), false));
	}

	// ------------------------------------------------------------------------------------------------ the mouse

	/** Where in the open screen is that slot of their inventory; from the screen itself, or 1000 on, of the chest that is open. */
	private double[] middle(int slot) {
		return ctx.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			for (Slot one : screen.getMenu().slots) {
				boolean mine = one.container == mc.player.getInventory();
				int at = mine ? screen instanceof CreativeModeInventoryScreen ? inCreative(one) : one.getContainerSlot() : 1000 + one.getContainerSlot();
				if (at != slot) continue;
				double scale = mc.getWindow().getGuiScale();
				return new double[]{(field(screen, "leftPos") + one.x + 8) * scale, (field(screen, "topPos") + one.y + 8) * scale};
			}
			throw new AssertionError("no slot " + slot);
		});
	}

	/** Its wrapper knows the place in the menu, not the one in the inventory. */
	private static int inCreative(Slot slot) {
		int at = slot.getContainerSlot();
		return at >= 36 && at < 45 ? at - 36 : at == 6 ? CHEST : at >= 9 && at < 36 ? at : -1;
	}

	private static int field(Object screen, String name) {
		try {
			var field = AbstractContainerScreen.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(screen);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void click(int slot, int button) {
		double[] at = middle(slot);
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(3);
	}

	private void left(int slot) {
		click(slot, InputConstants.MOUSE_BUTTON_LEFT);
	}

	private void right(int slot) {
		click(slot, InputConstants.MOUSE_BUTTON_RIGHT);
	}

	private void open(KeyMapping key) {
		tap(key, 5);
	}

	private void close() {
		tap(InputConstants.KEY_ESCAPE, 4);
	}

	private void put(int slot, ItemStack stack) {
		server(p -> p.getInventory().setItem(slot, stack));
	}

	private ArcReactor kept(int slot) {
		return player(p -> SuitReactor.get(p.getInventory().getItem(slot)));
	}

	/** On both sides. Null for nothing at all. */
	private boolean cursor(ArcReactor reactor) {
		ItemStack client = ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().copy());
		return test(p -> ItemStack.matches(p.containerMenu.getCarried(), client)) && (reactor == null ? client.isEmpty() : client.is(Phase1Items.reactor(reactor)));
	}

	private String tooltip(SuitDefinition suit, ArcReactor reactor) {
		return ctx.computeOnClient(mc -> String.join(" | ", chest(suit, reactor, 1000).getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList()));
	}

	// ------------------------------------------------------------------------------------------------ in the inventory

	private void bag() {
		check("its name on the tooltip, and what the battery gets: " + tooltip(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT), tooltip(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT).contains("New Element Arc Reactor, +12"));
		check("only its name without a battery: " + tooltip(Phase1Suits.MARK_III, ArcReactor.REFINED), tooltip(Phase1Suits.MARK_III, ArcReactor.REFINED).contains("Reactor:") && !tooltip(Phase1Suits.MARK_III, ArcReactor.REFINED).contains("FE/t"));
		check("nothing without one", !tooltip(Phase2Suits.MARK_43, null).contains("eactor"));
		check("nowhere else than in a chestplate", level(l -> {
			ItemStack boots = new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.BOOTS)), iron = new ItemStack(Items.IRON_CHESTPLATE);
			SuitReactor.set(boots, ArcReactor.REFINED);
			SuitReactor.set(iron, ArcReactor.REFINED);
			return SuitReactor.get(boots) == null && SuitReactor.get(iron) == null && boots.getComponentsPatch().isEmpty() && iron.getComponentsPatch().isEmpty();
		}));

		// Every slot of theirs, then a chest.
		put(10, chest(Phase1Suits.MARK_III, null, 0));
		put(11, item(ArcReactor.REFINED));
		put(12, item(ArcReactor.NEW_ELEMENT));
		put(13, chest(Phase3Suits.MARK_50, null, 0));
		put(14, chest(Phase2Suits.HULKBUSTER, null, 0));
		count(ArcReactor.REFINED, ArcReactor.NEW_ELEMENT);
		open(Keys.INVENTORY);
		check("the inventory of the game", ctx.computeOnClient(mc -> mc.gui.screen() instanceof InventoryScreen));
		left(11);
		check("in hand", cursor(ArcReactor.REFINED));
		right(10);
		check("a right click puts it in", kept(10) == ArcReactor.REFINED && cursor(null));
		shot("a0_in_the_inventory");
		left(12);
		right(10);
		check("another one takes its place", kept(10) == ArcReactor.NEW_ELEMENT && cursor(ArcReactor.REFINED));
		left(12);
		right(10);
		check("empty-handed it comes out", kept(10) == null && cursor(ArcReactor.NEW_ELEMENT) && player(p -> p.getInventory().getItem(10).getComponentsPatch().isEmpty()));
		silence();
		right(13);
		check("the nanites take none: " + overlay(), overlay().contains("no room") && cursor(ArcReactor.NEW_ELEMENT));
		silence();
		right(14);
		check("nor does the Hulkbuster: " + overlay(), overlay().contains("no room") && cursor(ArcReactor.NEW_ELEMENT));
		right(10);
		left(10);
		check("a left click takes the chestplate, and what is in it", test(p -> SuitReactor.get(p.containerMenu.getCarried()) == ArcReactor.NEW_ELEMENT) && player(p -> p.getInventory().getItem(10).isEmpty()));
		left(15); // twice the same slot is a double click
		left(12);
		right(15);
		check("put down again, it takes another one", kept(15) == ArcReactor.REFINED && cursor(ArcReactor.NEW_ELEMENT));
		left(12);
		close();
		whole("by hand in the inventory");

		server(p -> {
			ItemStack lent = chest(Phase1Suits.MARK_III, ArcReactor.NEW_ELEMENT, 0);
			p.getInventory().clearContent();
			for (int i = 9; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
			for (int i = 0; i < 8; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
			p.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
			p.setItemSlot(EquipmentSlot.CHEST, lent);
		});
		count(ArcReactor.NEW_ELEMENT);
		put(8, item(ArcReactor.NANOTECH));
		count(ArcReactor.NEW_ELEMENT, ArcReactor.NANOTECH);
		open(Keys.INVENTORY);
		left(8);
		right(CHEST);
		check("worn, bolted on, and no room anywhere: they change places", worn() == ArcReactor.NANOTECH && cursor(ArcReactor.NEW_ELEMENT));
		left(8);
		left(CHEST);
		check("but the chestplate itself stays on", test(p -> !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && p.containerMenu.getCarried().isEmpty()));
		right(CHEST);
		check("out of what one wears", worn() == null && cursor(ArcReactor.NANOTECH));
		close();
		whole("a full inventory, closed with one in hand");
		check("it was dropped, for want of room", level(l -> l.getEntities(EntityTypes.ITEM, e -> e.getItem().is(Phase1Items.ARC_REACTOR_NANOTECH)).size()) == 1);
		clean();

		// On the screen of the hero equipment, whose menu is another one.
		wear(Phase1Suits.MARK_VII, null, 0);
		put(11, item(ArcReactor.REFINED));
		count(ArcReactor.REFINED);
		open(Keys.GEAR);
		boolean there = ctx.computeOnClient(mc -> ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu().slots.stream().anyMatch(s -> s.container == mc.player.getInventory() && s.getContainerSlot() == CHEST));
		left(11);
		if (there) right(CHEST);
		McuMod.LOGGER.info("[check] note: the equipment screen {} the armour", there ? "shows" : "does not show");
		check("on the screen of the equipment", !there || worn() == ArcReactor.REFINED);
		left(11);
		close();
		whole("the screen of the equipment");
		clean();

		// Somebody's chest.
		command("setblock " + other.getX() + " " + other.getY() + " " + other.getZ() + " minecraft:chest[facing=north]");
		level(l -> {
			((ChestBlockEntity) l.getBlockEntity(other)).setItem(4, chest(Phase2Suits.MARK_43, null, 1000));
			return 0;
		});
		put(11, item(ArcReactor.NANOTECH));
		count(ArcReactor.NANOTECH);
		server(p -> p.openMenu((ChestBlockEntity) p.level().getBlockEntity(other)));
		ctx.waitTicks(5);
		left(11);
		right(1004);
		check("in a chest", level(l -> SuitReactor.get(((ChestBlockEntity) l.getBlockEntity(other)).getItem(4))) == ArcReactor.NANOTECH && cursor(null));
		ctx.waitTicks(100);
		check("where it gives nothing", level(l -> SuitCharge.get(((ChestBlockEntity) l.getBlockEntity(other)).getItem(4))) == 1000);
		right(1004);
		check("and out", cursor(ArcReactor.NANOTECH));
		right(1004);
		close();
		whole("in a chest");
		level(l -> l.destroyBlock(other, true));
		whole("the chest broken");
		clean();

		creative();
	}

	/** There the player's own game does it all, and tells the server afterwards. */
	private void creative() {
		command("gamemode creative @a");
		ctx.waitTicks(5);
		put(10, chest(Phase1Suits.MARK_III, null, 0));
		put(11, item(ArcReactor.REFINED));
		// Its battery full: in creative, whatever the server says of a slot while a click on it is on its way undoes that click, and a battery that fills is said every two seconds.
		server(p -> p.setItemSlot(EquipmentSlot.CHEST, chest(Phase2Suits.MARK_43, ArcReactor.PALLADIUM, StarkPower.SUIT_CAPACITY)));
		ctx.waitTicks(3);
		open(Keys.INVENTORY);
		ctx.runOnClient(mc -> {
			try {
				var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
				select.setAccessible(true);
				select.invoke(mc.gui.screen(), net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(net.minecraft.world.item.CreativeModeTabs.INVENTORY));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		ctx.waitTicks(3);
		left(11);
		right(10);
		check("creative: in", kept(10) == ArcReactor.REFINED && ctx.computeOnClient(mc -> mc.player.inventoryMenu.getCarried().isEmpty()));
		right(10);
		check("creative: out", kept(10) == null && ctx.computeOnClient(mc -> mc.player.inventoryMenu.getCarried().is(Phase1Items.ARC_REACTOR_MARK_2)));
		right(CHEST);
		check("creative: on what one wears", worn() == ArcReactor.REFINED && ctx.computeOnClient(mc -> mc.player.inventoryMenu.getCarried().is(Phase1Items.ARC_REACTOR)));
		left(11);
		close();
		count(ArcReactor.REFINED, ArcReactor.PALLADIUM);
		whole("creative");
		clean();
	}

	// ------------------------------------------------------------------------------------------------ a suit that stands there

	private void standing() {
		iron(ArcReactor.PALLADIUM);
		SuitSentry suit = post(me(), Phase2Suits.MARK_43, null, 150_000, at(60.5, -2), 0);
		hold(item(ArcReactor.REFINED));
		count(ArcReactor.PALLADIUM, ArcReactor.REFINED);
		command("tp @a 60.5 " + y + " 0.3 180 8");
		ctx.waitTicks(10);
		use();
		check("clicked with one in hand: it is in the suit", inside(suit) == ArcReactor.REFINED && emptyHanded() && stands());
		check("and not in the chest of whoever clicks", player(ArcReactor::inChest) == ArcReactor.PALLADIUM);
		shot("b0_standing");
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, item(ArcReactor.NEW_ELEMENT)));
		count(ArcReactor.PALLADIUM, ArcReactor.REFINED, ArcReactor.NEW_ELEMENT);
		use();
		check("the other one is in hand instead", inside(suit) == ArcReactor.NEW_ELEMENT && holds(ArcReactor.REFINED));
		use();
		use();
		check("and back again, twice", inside(suit) == ArcReactor.NEW_ELEMENT && holds(ArcReactor.REFINED));
		server(p -> {
			p.getInventory().setItem(20, p.getMainHandItem().copyAndClear());
			p.setItemInHand(InteractionHand.MAIN_HAND, item(ArcReactor.NEW_ELEMENT));
		});
		count(ArcReactor.PALLADIUM, ArcReactor.REFINED, ArcReactor.NEW_ELEMENT, ArcReactor.NEW_ELEMENT);
		use();
		check("the same one: nothing moves", inside(suit) == ArcReactor.NEW_ELEMENT && holds(ArcReactor.NEW_ELEMENT) && player(ArcReactor::inChest) == ArcReactor.PALLADIUM);
		whole("on a suit that stands there");

		// Dark.
		clean();
		SuitSentry dark = post(me(), Phase2Suits.MARK_43, null, 0, at(60.5, -2), 0);
		until(60, () -> level(l -> dark.isDark()));
		hold(item(ArcReactor.PALLADIUM));
		count(ArcReactor.PALLADIUM);
		command("tp @a 60.5 " + y + " 0.3 180 20");
		ctx.waitTicks(10);
		check("out of power", level(l -> dark.isDark()));
		use();
		check("a dark one takes it too", inside(dark) == ArcReactor.PALLADIUM && emptyHanded());
		check("without having ever had the path, that gives none", !test(p -> HeroPowers.has(p, HeroProfile.IRON_MAN)));
		whole("on a dark suit");
		clean();

		// Not theirs.
		SuitSentry his = post(TONY, Phase2Suits.MARK_43, ArcReactor.REFINED, 150_000, at(60.5, -2), 0);
		hold(item(ArcReactor.NEW_ELEMENT));
		count(ArcReactor.REFINED, ArcReactor.NEW_ELEMENT);
		command("tp @a 60.5 " + y + " 0.3 180 8");
		ctx.waitTicks(10);
		silence();
		use();
		check("that of somebody else: " + overlay(), inside(his) == ArcReactor.REFINED && holds(ArcReactor.NEW_ELEMENT) && overlay().contains("not yours") && player(ArcReactor::inChest) == null);
		whole("somebody else's");
		clean();

		SuitSentry big = post(me(), Phase2Suits.HULKBUSTER, null, 0, at(60.5, -3), 0);
		if (big != null) {
			hold(item(ArcReactor.NEW_ELEMENT));
			count(ArcReactor.NEW_ELEMENT);
			command("tp @a 60.5 " + y + " 0.3 180 0");
			ctx.waitTicks(10);
			silence();
			use();
			check("the Hulkbuster: " + overlay(), overlay().contains("no room") && holds(ArcReactor.NEW_ELEMENT) && player(ArcReactor::inChest) == null);
			whole("the Hulkbuster");
		} else check("a Hulkbuster stands there", false);
		clean();

		// In a station.
		station(other, me(), Phase2Suits.MARK_43, null, 50_000);
		hold(item(ArcReactor.REFINED));
		count(ArcReactor.REFINED);
		command("tp @a " + (other.getX() + 0.5) + " " + y + " " + (other.getZ() + 3) + " 180 5");
		ctx.waitTicks(10);
		use();
		check("in a station", inside(other) == ArcReactor.REFINED && emptyHanded());
		ctx.waitTicks(5);
		shot("b1_in_a_station");
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, item(ArcReactor.PALLADIUM)));
		count(ArcReactor.REFINED, ArcReactor.PALLADIUM);
		use();
		check("and the other way round", inside(other) == ArcReactor.PALLADIUM && holds(ArcReactor.REFINED));
		check("the client sees it", ctx.computeOnClient(mc -> mc.level.getBlockEntity(other) instanceof SuitStationBlockEntity s && SuitReactor.get(s.chest()) == ArcReactor.PALLADIUM));
		int[] id = UUIDUtil.uuidToIntArray(TONY);
		command("data merge block " + other.getX() + " " + other.getY() + " " + other.getZ() + " {owner:[I;" + id[0] + "," + id[1] + "," + id[2] + "," + id[3] + "],owner_name:\"Steve\"}");
		silence();
		use();
		check("that of somebody else: " + overlay(), inside(other) == ArcReactor.PALLADIUM && holds(ArcReactor.REFINED) && player(ArcReactor::inChest) == null && !overlay().isEmpty());
		whole("in a station");
		level(l -> l.destroyBlock(other, true));
		whole("the station broken");
		clean();

		station(other, me(), null, null, 0);
		hold(item(ArcReactor.REFINED));
		count(ArcReactor.REFINED);
		command("tp @a " + (other.getX() + 0.5) + " " + y + " " + (other.getZ() + 3) + " 180 5");
		ctx.waitTicks(10);
		silence();
		use();
		check("an empty one has nowhere to put it: " + overlay(), holds(ArcReactor.REFINED) && player(ArcReactor::inChest) == null && overlay().contains("breastplate"));
		whole("an empty station");
		clean();
	}

	// ------------------------------------------------------------------------------------------------ wherever the suit goes

	private void moves() {
		check("in two: it stays with the torso", level(l -> {
			ItemStack chest = chest(Phase2Suits.MARK_42, ArcReactor.NEW_ELEMENT, 70_000);
			ItemStack arm = SuitParts.take(chest, SuitPart.LEFT_ARM), torso = SuitParts.take(chest, SuitPart.TORSO);
			boolean apart = in(arm) == 0 && in(chest) == 0 && in(torso) == worth(ArcReactor.NEW_ELEMENT) && !SuitReactor.fits(arm);
			return apart && in(SuitParts.join(arm, SuitParts.join(chest, torso))) == worth(ArcReactor.NEW_ELEMENT);
		}));

		// Called, sent off, called again; it comes in parts.
		iron(ArcReactor.REFINED);
		station(near, me(), Phase2Suits.MARK_42, ArcReactor.NEW_ELEMENT, 150_000);
		count(ArcReactor.REFINED, ArcReactor.NEW_ELEMENT);
		press(Keys.SLOT_5);
		check("called: it is on, with its reactor", until(300, () -> wears(Phase2Suits.MARK_42)) && worn() == ArcReactor.NEW_ELEMENT);
		press(Keys.SLOT_5);
		check("and back in its station", until(300, () -> level(l -> ((SuitStationBlockEntity) l.getBlockEntity(near)).isWhole())) && inside(near) == ArcReactor.NEW_ELEMENT);
		whole("a Mark 42 there and back");
		// Without any of one's own: all of it leaves at once, and closes the path behind it.
		server(ArcReactorItem::uninstall);
		count(ArcReactor.NEW_ELEMENT);
		server(p -> Stations.of(p.level()).call(p, Phase2Suits.MARK_42));
		check("on somebody who has none in the chest", until(300, () -> wears(Phase2Suits.MARK_42)) && opened(true));
		turns = 0;
		press(Keys.SLOT_5);
		check("sent off, it takes the path with it", until(300, () -> level(l -> ((SuitStationBlockEntity) l.getBlockEntity(near)).isWhole())) && opened(false) && inside(near) == ArcReactor.NEW_ELEMENT);
		check("once, and for good (" + turns + ")", turns == 1);
		whole("without one in the chest");
		clean();

		// A whole one, walked into and out of.
		iron(ArcReactor.REFINED);
		station(near, me(), Phase2Suits.MARK_43, ArcReactor.NANOTECH, 150_000);
		count(ArcReactor.REFINED, ArcReactor.NANOTECH);
		press(Keys.SLOT_5);
		check("it comes and stands there", until(300, this::stands) && inside(left(Phase2Suits.MARK_43)) == ArcReactor.NANOTECH);
		level(l -> Stations.of(l).sendBack(l, left(Phase2Suits.MARK_43)));
		check("sent home", until(300, () -> inside(near) == ArcReactor.NANOTECH));
		whole("a Mark 43 there and back");
		clean();
		iron(null);
		SuitSentry suit = post(me(), Phase2Suits.MARK_43, ArcReactor.NANOTECH, 150_000, at(60.5, -2), 0);
		count(ArcReactor.NANOTECH);
		command("tp @a 60.5 " + y + " 0.3 180 8");
		ctx.waitTicks(10);
		check("nothing of the path outside", opened(false));
		use();
		check("one gets into it all the same, and has the path", until(100, () -> wears(Phase2Suits.MARK_43)) && opened(true) && suit.isRemoved());
		ctx.waitTicks(20);
		press(Keys.SLOT_5);
		check("and out of it", until(100, this::stands) && until(60, () -> opened(false)) && inside(left(Phase2Suits.MARK_43)) == ArcReactor.NANOTECH);
		whole("in and out of a suit, without one in the chest");

		// Destroyed.
		SuitSentry broken = left(Phase2Suits.MARK_43);
		until(60, () -> level(l -> !broken.isBusy()));
		level(l -> {
			broken.hurtServer(l, l.damageSources().genericKill(), 10_000);
			return 0;
		});
		ctx.waitTicks(30);
		check("destroyed: it lies there with the rest", !stands());
		whole("a suit destroyed");
		clean();

		steeredFromOutside();
		inACase();
		dead();
		wornOut();
		eaten();
		platform();
	}

	private void steeredFromOutside() {
		iron(null);
		wear(Phase2Suits.MARK_42, ArcReactor.NEW_ELEMENT, 150_000);
		count(ArcReactor.NEW_ELEMENT);
		silence();
		press(Reserve.key(ctx, com.mcumod.phases.phase2.ability.Phase2SuitWeapons.REMOTE));
		check("steered from outside without one in the chest: " + overlay(), overlay().contains("from outside") && wears(Phase2Suits.MARK_42) && !stands() && opened(true));
		whole("not steered from outside");
		clean();
	}

	private void inACase() {
		for (boolean own : new boolean[]{true, false}) {
			String who = own ? "" : ", without one in the chest";
			iron(own ? ArcReactor.PALLADIUM : null);
			ItemStack suitcase = new ItemStack(Phase2Items.MARK_5_CASE);
			suitcase.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces(Phase1Suits.MARK_V, ArcReactor.REFINED, 0)));
			hold(suitcase);
			if (own) count(ArcReactor.PALLADIUM, ArcReactor.REFINED);
			else count(ArcReactor.REFINED);
			turns = 0;
			use();
			check("out of its case" + who, until(200, () -> wears(Phase1Suits.MARK_V)) && worn() == ArcReactor.REFINED && opened(true));
			ctx.waitTicks(20);
			use();
			check("into its case" + who, until(200, () -> test(p -> in(p.getMainHandItem()) == worth(ArcReactor.REFINED) && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty())) && opened(own));
			ctx.waitTicks(100);
			check("the path came and went once" + who + " (" + turns + ")", turns == (own ? 0 : 2));
			whole("the suitcase" + who);
			clean();
		}
		iron(ArcReactor.PALLADIUM);
		server(p -> {
			ItemStack bracelets = new ItemStack(Phase2Items.MARK_7_BRACELETS);
			bracelets.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces(Phase1Suits.MARK_VII, ArcReactor.NEW_ELEMENT, 150_000)));
			p.setItemInHand(InteractionHand.MAIN_HAND, bracelets);
		});
		count(ArcReactor.PALLADIUM, ArcReactor.NEW_ELEMENT);
		use();
		check("out of the pod", until(500, () -> wears(Phase1Suits.MARK_VII)) && worn() == ArcReactor.NEW_ELEMENT);
		until(200, () -> test(p -> !SuitCarrier.isPlaying(p)));
		ctx.waitTicks(40);
		use();
		until(200, () -> test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
		whole("the pod");
		clean();
	}

	private void die() {
		command("kill @a");
		ctx.waitTicks(30);
		ctx.setScreen(() -> null);
	}

	private void dead() {
		iron(null);
		wear(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 150_000);
		int xp = player(p -> HeroPowers.progress(p).xp(HeroProfile.IRON_MAN));
		count(ArcReactor.NEW_ELEMENT);
		command(KEEP + "true");
		die();
		check("dead, and nothing lost", worn() == ArcReactor.NEW_ELEMENT && opened(true));
		whole("dead, nothing lost");
		command(KEEP + "false");
		die();
		check("dead: the suit is on the ground, the path closed", worn() == null && opened(false) && player(p -> HeroPowers.progress(p).xp(HeroProfile.IRON_MAN)) == xp);
		whole("dead");
		check("remembered all the same", test(p -> p.getAttachedOrElse(McuAttachments.HAD_REACTOR, false)));
		clean();
	}

	private void wornOut() {
		iron(ArcReactor.PALLADIUM);
		wear(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 150_000);
		count(ArcReactor.PALLADIUM, ArcReactor.NEW_ELEMENT);
		server(p -> p.getItemBySlot(EquipmentSlot.CHEST).hurtAndBreak(100_000, p, EquipmentSlot.CHEST));
		ctx.waitTicks(2);
		check("worn out: whoever wore it has its reactor", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && p.getInventory().countItem(Phase1Items.ARC_REACTOR_NEW_ELEMENT) == 1));
		whole("worn out");
		clean();
		// Destroyed as it lies on the ground.
		level(l -> l.addFreshEntity(new ItemEntity(l, 62.5, y + 0.5, -3.5, chest(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 0))));
		count(ArcReactor.NEW_ELEMENT);
		level(l -> {
			for (ItemEntity item : l.getEntities(EntityTypes.ITEM, e -> true)) item.hurtServer(l, l.damageSources().cactus(), 1000);
			return 0;
		});
		ctx.waitTicks(2);
		check("a chestplate destroyed on the ground leaves it there", level(l -> l.getEntities(EntityTypes.ITEM, e -> !e.isRemoved()).stream().map(e -> e.getItem().getItem()).toList()).equals(List.of(Phase1Items.ARC_REACTOR_NEW_ELEMENT)));
		whole("destroyed on the ground");
		clean();
	}

	/** Nothing that takes a chestplate for good takes one that has a reactor. */
	private void eaten() {
		server(p -> {
			ItemStack bare = chest(Phase2Suits.MARK_43, null, 0), full = chest(Phase2Suits.MARK_43, ArcReactor.NANOTECH, 0);
			bare.setDamageValue(50);
			full.setDamageValue(50);
			var ingredient = net.minecraft.world.item.crafting.Ingredient.of(bare.getItem());
			check("as an ingredient", ingredient.test(bare) && !ingredient.test(full));
			for (boolean first : new boolean[]{true, false}) {
				var anvil = new net.minecraft.world.inventory.AnvilMenu(1, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(p.level(), p.blockPosition()));
				anvil.getSlot(0).set((first ? full : bare).copy());
				anvil.getSlot(1).set((first ? bare : full).copy());
				anvil.createResult();
				check("on an anvil, " + (first ? "the one that is mended keeps it" : "the one that is used up is refused"), first ? in(anvil.getSlot(2).getItem()) == worth(ArcReactor.NANOTECH) : anvil.getSlot(2).getItem().isEmpty());
				var stone = new net.minecraft.world.inventory.GrindstoneMenu(1, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(p.level(), p.blockPosition()));
				stone.getSlot(0).set((first ? full : bare).copy());
				stone.getSlot(1).set((first ? bare : full).copy());
				stone.slotsChanged(stone.getSlot(0).container);
				ItemStack result = stone.getSlot(2).getItem();
				check("on a grindstone, " + (first ? "above" : "below") + ": " + in(result), result.isEmpty() || in(result) == worth(ArcReactor.NANOTECH));
			}
			var grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(bare, full));
			check("two worn ones put together", p.level().getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, p.level()).isEmpty());
			var bares = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(bare, bare.copy()));
			McuMod.LOGGER.info("[check] note: two of them without any {} put together", p.level().getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, bares, p.level()).isEmpty() ? "are not" : "are");
		});
	}

	private SuitPlatformBlockEntity platformAt(ServerLevel level) {
		return (SuitPlatformBlockEntity) level.getBlockEntity(other.below());
	}

	private void platform() {
		server(p -> FloorItem.set(FloorPlan.PLATFORM, p.level(), other.below(), Direction.NORTH));
		for (boolean followed : new boolean[]{false, true}) {
			if (followed) iron(null);
			server(p -> {
				if (platformAt(p.level()).isEmpty()) for (ItemStack piece : pieces(Phase1Suits.MARK_III, ArcReactor.REFINED, 0)) platformAt(p.level()).hang(piece);
				platformAt(p.level()).power().amount = StarkPower.PLATFORM_CAPACITY;
			});
			count(ArcReactor.REFINED);
			command("tp @a " + (other.getX() + 0.5) + " " + y + " " + (other.getZ() + 0.5) + " 180 0");
			ctx.waitTicks(10);
			boolean starts = player(p -> platformAt(p.level()).tryStart(p));
			check("a platform dresses " + (followed ? "whoever had the path once" : "nobody who never had it"), starts == followed);
			if (!followed) continue;
			until(400, () -> level(l -> !platformAt(l).sequence().isRunning()));
			check("out of the platform, with the path", wears(Phase1Suits.MARK_III) && opened(true));
			whole("dressed by the platform");
			server(p -> SuitReactor.takeOut(p.getItemBySlot(EquipmentSlot.CHEST)));
			count();
			check("its reactor gone, and with it the path", opened(false));
			check("one still gets out of it", player(p -> platformAt(p.level()).tryStart(p)) && until(400, () -> level(l -> !platformAt(l).sequence().isRunning())) && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
			level(l -> {
				SuitReactor.set(platformAt(l).piece(SuitPiece.CHEST), ArcReactor.REFINED);
				return 0;
			});
			count(ArcReactor.REFINED);
			level(l -> l.destroyBlock(other.below(), true));
			whole("a platform broken with the suit on it");
		}
		clean();
	}

	/** The path of Iron Man, for both sides alike. */
	private boolean opened(boolean is) {
		ctx.waitTicks(3);
		boolean server = test(p -> HeroPowers.has(p, HeroProfile.IRON_MAN)), client = ctx.computeOnClient(mc -> HeroPowers.has(mc.player, HeroProfile.IRON_MAN));
		if (server != client) McuMod.LOGGER.error("[check] FAIL the server says {}, the client {}", server, client);
		return server == is && client == is;
	}

	// ------------------------------------------------------------------------------------------------ the battery

	private record Read(long charge, long tick) {
	}

	private Read read(Function<ServerLevel, ItemStack> chest) {
		return level(l -> new Read(SuitCharge.get(chest.apply(l)), l.getGameTime()));
	}

	/** Each tick, between two of the moments when it is written down. */
	private double rate(Function<ServerLevel, ItemStack> chest) {
		Read from = next(chest), to = from;
		for (int i = 0; i < 5; i++) {
			Read then = next(chest);
			if (then.equals(to)) break;
			to = then;
		}
		return to.tick == from.tick ? 0 : (to.charge - from.charge) / (double) (to.tick - from.tick);
	}

	/** As soon as it changes, or as it is after a while. */
	private Read next(Function<ServerLevel, ItemStack> chest) {
		long before = read(chest).charge;
		for (int i = 0; i < 90; i++) {
			ctx.waitTicks(1);
			Read now = read(chest);
			if (now.charge != before) return now;
		}
		return new Read(before, -1);
	}

	private void gains(String what, double expected, Function<ServerLevel, ItemStack> chest) {
		double rate = rate(chest);
		check("%s: %.2f FE a tick (%.0f)".formatted(what, rate, expected), Math.abs(rate - expected) < 0.05);
	}

	private void battery() {
		Function<ServerLevel, ItemStack> mine = l -> l.players().getFirst().getItemBySlot(EquipmentSlot.CHEST), stationed = l -> ((SuitStationBlockEntity) l.getBlockEntity(near)).chest();
		ArcReactor[] every = {null, ArcReactor.PALLADIUM, ArcReactor.REFINED, ArcReactor.NEW_ELEMENT, ArcReactor.NANOTECH};
		for (ArcReactor reactor : every) {
			String name = reactor == null ? "none" : reactor.name().toLowerCase(java.util.Locale.ROOT);
			SuitSentry guard = post(me(), Phase2Suits.MARK_43, reactor, 100_000, at(60.5, -4.5), 0);
			gains("on guard, " + name, StarkPower.regain(reactor) - StarkPower.SUIT_GUARD, l -> chestOf(guard));
			level(l -> {
				guard.discard();
				return 0;
			});
			station(near, me(), Phase2Suits.MARK_43, reactor, 100_000);
			gains("in a station without current, " + name, StarkPower.regain(reactor), stationed);
			clean();
			wear(Phase2Suits.MARK_43, reactor, 10_000); // or the best of them would fill it meanwhile
			gains("worn by somebody who has none, " + name, StarkPower.regain(null, reactor), mine);
			iron(ArcReactor.PALLADIUM);
			gains("worn over a palladium one, " + name, StarkPower.regain(ArcReactor.PALLADIUM, reactor), mine);
			iron(ArcReactor.NEW_ELEMENT);
			gains("worn over a new element, " + name, StarkPower.regain(ArcReactor.NEW_ELEMENT, reactor), mine);
			clean();
		}
		put(20, chest(Phase2Suits.MARK_43, ArcReactor.NANOTECH, 100_000));
		check("in a bag it gives nothing", rate(l -> l.players().getFirst().getInventory().getItem(20)) == 0);
		clean();
		wear(Phase2Suits.MARK_43, ArcReactor.NANOTECH, StarkPower.SUIT_CAPACITY - 10);
		ctx.waitTicks(90);
		check("never more than it holds", read(mine).charge == StarkPower.SUIT_CAPACITY);
		clean();

		// Nothing is written down at every tick.
		SuitSentry guard = post(me(), Phase2Suits.MARK_43, ArcReactor.PALLADIUM, 100_000, at(60.5, -4.5), 0);
		int written = 0;
		long last = read(l -> chestOf(guard)).charge;
		for (int i = 0; i < 200; i++) {
			ctx.waitTicks(1);
			long now = read(l -> chestOf(guard)).charge;
			if (now != last) written++;
			last = now;
		}
		check("written " + written + " times in 200 ticks", written >= 3 && written <= 200 / SuitCharge.PERIOD + 1);
		clean();

		relight();
	}

	private void relight() {
		SuitSentry suit = post(me(), Phase2Suits.MARK_43, null, 0, at(60.5, -4.5), 0);
		check("no charge: it goes out", until(100, () -> level(l -> suit.isDark())));
		Vec3 where = level(l -> suit.position());
		level(l -> {
			SuitReactor.set(chestOf(suit), ArcReactor.NANOTECH);
			SuitCharge.set(chestOf(suit), StarkPower.SUIT_CAPACITY / 10 - 4_000);
			return 0;
		});
		count(ArcReactor.NANOTECH);
		boolean early = false;
		long at = 0;
		for (int i = 0; i < 300 && level(l -> suit.isDark()); i++) {
			ctx.waitTicks(1);
			at = read(l -> chestOf(suit)).charge;
			early |= at < StarkPower.SUIT_CAPACITY / 10 && !level(l -> suit.isDark());
		}
		check("it comes back to life at a tenth of its charge (" + at + ")", !early && !level(l -> suit.isDark()) && at >= StarkPower.SUIT_CAPACITY / 10);
		int out = 0;
		for (int i = 0; i < 200; i++) {
			ctx.waitTicks(1);
			if (level(l -> suit.isDark())) out++;
		}
		check("and stays so (" + out + " ticks out)", out == 0);
		check("on guard, where it is", level(l -> suit.task().kind() == Kind.GUARD && suit.position().distanceTo(where) < 1.5 && suit.belongsTo(l.players().getFirst())));
		whole("back to life");

		// Out again, though standing there a reactor gives more than it takes.
		level(l -> {
			SuitCharge.set(chestOf(suit), 0);
			return 0;
		});
		check("out once more", until(100, () -> level(l -> suit.isDark())));
		level(l -> {
			SuitCharge.set(chestOf(suit), StarkPower.SUIT_CAPACITY / 20 + 100);
			return 0;
		});
		ctx.waitTicks(80);
		check("above the twentieth where it lands, it still waits", level(l -> suit.isDark()));
		clean();
	}

	// ------------------------------------------------------------------------------------------------ the best of the two

	private float cost() {
		var repulsor = McuCore.ABILITIES.get(IronManAbilities.REPULSOR).orElseThrow();
		return player(p -> new PlayerCaster(p).adjustCost(repulsor, repulsor.cost()).amount());
	}

	/** What a shot really takes, and what it does. */
	private float[] shoot() {
		target(-6);
		refill();
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 50));
		});
		ctx.waitTicks(2);
		float hp = health();
		tap(Keys.PRIMARY, 6);
		return new float[]{hp - health(), cost()};
	}

	/** Into a full suit with a small reactor that has little left: what the suit holds comes with it. */
	private void charge() {
		for (ArcReactor own : new ArcReactor[]{ArcReactor.PALLADIUM, ArcReactor.REFINED, ArcReactor.NANOTECH}) {
			iron(own);
			post(me(), Phase2Suits.MARK_43, null, StarkPower.SUIT_CAPACITY, at(60.5, -2), 0);
			server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 50)));
			command("tp @a 60.5 " + y + " 0.3 180 8");
			ctx.waitTicks(10);
			float before = energy();
			use();
			boolean in = until(200, () -> test(p -> p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem));
			ctx.waitTicks(12);
			float after = energy();
			long left = player(p -> SuitCharge.get(p.getItemBySlot(EquipmentSlot.CHEST)));
			McuMod.LOGGER.info("[charge] {}: {} before, {} once in, battery {}", own.id, before, after, left);
			check(own.id + ": the full suit gives what it holds (" + before + ", then " + after + ", " + left + " left in it)", in && after > 990);
			check(own.id + ": and pays for it", left < StarkPower.SUIT_CAPACITY && left >= StarkPower.SUIT_LOW * StarkPower.SUIT_CAPACITY - 1);
			ctx.waitTicks(60);
			check(own.id + ": it does not fall afterwards (" + energy() + ")", energy() >= after - 1);
			clean();
		}
		iron(ArcReactor.PALLADIUM);
		wear(Phase2Suits.MARK_43, null, 30_000);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 50)));
		ctx.waitTicks(12);
		check("one that is low keeps it to go home with (" + energy() + ")", energy() < 100 && player(p -> SuitCharge.get(p.getItemBySlot(EquipmentSlot.CHEST))) >= 30_000);
		clean();
	}

	private float energy() {
		return player(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
	}

	private void best() {
		iron(ArcReactor.PALLADIUM);
		wear(Phase2Suits.MARK_43, null, 150_000);
		stand(60.5, 0.5, 180, 2);
		float[] bare = shoot();
		check("a shot hurts (" + bare[0] + ", for " + bare[1] + ")", bare[0] > 0);
		for (ArcReactor own : new ArcReactor[]{ArcReactor.PALLADIUM, ArcReactor.NEW_ELEMENT, null}) for (ArcReactor in : new ArcReactor[]{ArcReactor.PALLADIUM, ArcReactor.REFINED, ArcReactor.NANOTECH}) {
			iron(own);
			server(p -> SuitReactor.set(p.getItemBySlot(EquipmentSlot.CHEST), in));
			ctx.waitTicks(3);
			ArcReactor best = own == null || in.ordinal() > own.ordinal() ? in : own;
			float[] now = shoot();
			float base = player(p -> HeroPowers.damage(p, HeroProfile.IRON_MAN, 10f)), first = 10f * (1f + player(p -> HeroPowers.bonus(p, HeroProfile.IRON_MAN, com.mcumod.core.progression.SkillNode.Passive.DAMAGE)));
			check((own == null ? "none" : own.id) + " in the chest, " + in.id + " in the suit: as " + best.id + " alone (" + now[0] + ", for " + now[1] + ")",
					Math.abs(now[1] - bare[1] * ArcReactor.PALLADIUM.output / best.output) < 0.01f && Math.abs(base - first - 10f * best.power) < 0.01f && (best.power == 0 ? Math.abs(now[0] - bare[0]) < 0.2f : now[0] > bare[0] + 0.2f));
		}
		iron(ArcReactor.PALLADIUM);
		server(p -> {
			p.setAttached(McuAttachments.REACTOR_CELLS, new com.mcumod.core.progression.ReactorCells(3, 0, 0));
			SuitReactor.set(p.getItemBySlot(EquipmentSlot.CHEST), null);
		});
		ctx.waitTicks(2);
		float cells = cost();
		server(p -> ArcReactorItem.uninstall(p));
		server(p -> SuitReactor.set(p.getItemBySlot(EquipmentSlot.CHEST), ArcReactor.PALLADIUM));
		ctx.waitTicks(2);
		check("the cells only count with one's own (" + cells + ", then " + cost() + ")", cells < bare[1] - 0.01f && Math.abs(cost() - bare[1]) < 0.01f);
		server(p -> p.removeAttached(McuAttachments.REACTOR_CELLS));

		// Neither putting it on nor taking it off fills anything.
		server(p -> {
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			HeroPowers.grantPath(p, HeroProfile.IRON_MAN);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 10));
		});
		float[] seen = {10, 0};
		for (int i = 0; i < 6; i++) {
			boolean on = i % 2 == 0;
			server(p -> p.setItemSlot(EquipmentSlot.CHEST, on ? chest(Phase2Suits.MARK_43, ArcReactor.NANOTECH, 150_000) : ItemStack.EMPTY));
			ctx.waitTicks(1);
			float now = player(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
			seen[1] = Math.max(seen[1], now - seen[0]);
			seen[0] = now;
		}
		check("putting it on gives no energy (at most " + seen[1] + " in a tick)", seen[1] < 40); // of a thousand: what the best of them makes in a moment
		clean();
	}

	// ------------------------------------------------------------------------------------------------ the path

	private int xp() {
		return player(p -> HeroPowers.progress(p).xp(HeroProfile.IRON_MAN));
	}

	private boolean fires() {
		target(-6);
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
		float hp = health();
		tap(Keys.PRIMARY, 6);
		return health() < hp;
	}

	private void path() {
		// Never followed.
		wear(Phase1Suits.MARK_VII, ArcReactor.NANOTECH, 0);
		count(ArcReactor.NANOTECH);
		stand(60.5, 0.5, 180, 2);
		check("who never had one gains nothing", opened(false) && test(p -> HeroPowers.paths(p).isEmpty()));
		check("no weapon either", !fires());
		check("nor flight", test(p -> !p.getAbilities().mayfly));
		clean();

		iron(ArcReactor.REFINED);
		wear(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 150_000);
		server(p -> p.setAttached(McuAttachments.SUIT_LOCK, SuitLock.NONE)); // it comes off by hand
		count(ArcReactor.REFINED, ArcReactor.NEW_ELEMENT);
		int xp = xp();
		String skill = com.mcumod.core.progression.SkillTree.ofPath(HeroProfile.IRON_MAN).stream().filter(node -> !node.isInnate() && test(p -> HeroPowers.rank(p, node.id()) > 0)).findFirst().orElseThrow().id();
		int rank = player(p -> HeroPowers.rank(p, skill));
		open(Keys.GEAR);
		turns = 0;
		left(1000 + GearSlot.REACTOR.ordinal());
		check("one's own comes out, in a suit that has its own", cursor(ArcReactor.REFINED) && player(ArcReactor::inChest) == null && test(p -> !HeroPowers.profile(p).ironMan()));
		left(20);
		close();
		check("and the path stays open (" + turns + ")", opened(true) && turns == 0 && xp() == xp && player(p -> HeroPowers.rank(p, skill)) == rank && test(p -> HeroPowers.paths(p).contains(HeroProfile.IRON_MAN)));
		check("its weapons too", fires());
		server(p -> HeroPowers.addXp(p, HeroProfile.IRON_MAN, 0));
		whole("one's own taken out");

		open(Keys.INVENTORY);
		turns = 0;
		left(CHEST);
		check("the chestplate off, it closes at once", opened(false) && turns == 1);
		left(21);
		check("nothing of it is lost (" + skill + ", " + rank + ")", xp() == xp && test(p -> HeroPowers.rank(p, skill) == 0 && HeroPowers.progress(p).rank(skill) == rank));
		close();
		check("no weapon any more", !fires());
		open(Keys.INVENTORY);
		left(21);
		left(CHEST);
		check("on again, it opens again", opened(true) && turns == 2);
		close();
		whole("off and on");

		inFlight(xp);

		// Their own, from the hand and from the equipment, while the path is only reopened.
		put(20, ItemStack.EMPTY);
		server(p -> SuitReactor.set(p.getItemBySlot(EquipmentSlot.CHEST), ArcReactor.NEW_ELEMENT));
		hold(item(ArcReactor.REFINED));
		count(ArcReactor.REFINED, ArcReactor.NEW_ELEMENT);
		check("open once more", opened(true));
		clearTargets();
		use();
		check("used in hand, one's own is back in the chest", player(ArcReactor::inChest) == ArcReactor.REFINED && worn() == ArcReactor.NEW_ELEMENT && emptyHanded());
		whole("used in hand");
		server(p -> SuitReactor.set(p.getItemBySlot(EquipmentSlot.CHEST), null));
		count(ArcReactor.REFINED);
		open(Keys.GEAR);
		left(1000 + GearSlot.REACTOR.ordinal());
		check("a suit without one still keeps one's own where it is", cursor(null) && player(ArcReactor::inChest) == ArcReactor.REFINED);
		close();
		whole("kept in the chest");
		clean();

		// Another power that does not go with it.
		iron(null);
		wear(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 150_000);
		check("open", opened(true));
		server(p -> HeroPowers.grantPath(p, "thor"));
		check("the power of Thor closes it", opened(false) && test(p -> HeroPowers.has(p, "thor")));
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).without("thor").with("soldier")));
		check("that of a soldier does not", opened(true) && test(p -> HeroPowers.has(p, "soldier")));
		clean();

		nanites();
	}

	/** What keeps the path open leaves while everything is going on. */
	private void inFlight(int xp) {
		clearTargets();
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("tp @a 60.5 " + (y + 6) + " 0.5 180 0");
		ctx.waitTicks(20);
		check("in the air", test(p -> p.getAbilities().mayfly && p.getAbilities().flying && p.getY() > y + 4));
		refill();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(10);
		check("and its beam under way", test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, null) != null && p.getAttached(McuAttachments.CHANNEL).isActive()));
		server(p -> p.getInventory().setItem(22, SuitReactor.takeOut(p.getItemBySlot(EquipmentSlot.CHEST))));
		ctx.waitTicks(3);
		check("its reactor out in the air: the path is closed", opened(false));
		check("no more beam", test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, null) == null || !p.getAttached(McuAttachments.CHANNEL).isActive()));
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("no more flight, for either side", until(40, () -> test(p -> !p.getAbilities().mayfly && !p.getAbilities().flying) && ctx.computeOnClient(mc -> !mc.player.getAbilities().mayfly && !mc.player.getAbilities().flying)));
		check("down on the ground, alive", until(100, () -> test(p -> p.onGround() && p.isAlive())));
		check("no gauge left", ctx.computeOnClient(mc -> !PlayerCaster.resources(mc.player).isEnabled(ResourceType.ARC_ENERGY)) || !test(p -> HeroPowers.has(p, HeroProfile.IRON_MAN)));
		check("and the same experience", xp() == xp);
		whole("out in the air");
		put(22, ItemStack.EMPTY);
		count(ArcReactor.REFINED);
	}

	/** They live on the one in the chest, whatever the suit underneath has. */
	private void nanites() {
		for (ArcReactor own : new ArcReactor[]{null, ArcReactor.REFINED, ArcReactor.NANOTECH}) {
			iron(own);
			wear(Phase2Suits.MARK_43, ArcReactor.NANOTECH, 150_000);
			ItemStack housing = new ItemStack(Phase3Items.NANO_HOUSING);
			housing.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces(Phase3Suits.MARK_50, null, 0)));
			server(p -> p.setAttached(McuAttachments.SUIT_LOCK, SuitLock.NONE));
			hold(housing);
			silence();
			use();
			ctx.waitTicks(60);
			boolean on = test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Phase1Items.piece(Phase3Suits.MARK_50, SuitPiece.CHEST)));
			McuMod.LOGGER.info("[check] note: the nanites over a Mark 43, {} in the chest: {}, {}", own, on, overlay());
			check("nanites with " + (own == null ? "none" : own.id) + " in the chest and a nanotech one in the suit underneath: " + overlay(), own == ArcReactor.NANOTECH || !on);
			clean();
			iron(own);
			if (own != ArcReactor.NANOTECH) continue;
			housing.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces(Phase3Suits.MARK_50, null, 0)));
			hold(housing);
			use();
			ctx.waitTicks(60);
			check("with it in the chest they come", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).is(Phase1Items.piece(Phase3Suits.MARK_50, SuitPiece.CHEST))));
			clean();
		}
	}

	// ------------------------------------------------------------------------------------------------ lent

	private void lent() {
		Function<ServerLevel, ItemStack> mine = l -> l.players().getFirst().getItemBySlot(EquipmentSlot.CHEST);
		iron(null);
		for (ArcReactor reactor : new ArcReactor[]{null, ArcReactor.REFINED, ArcReactor.NANOTECH}) {
			String name = reactor == null ? "no reactor" : reactor.id;
			post(TONY, Phase2Suits.MARK_43, reactor, 100_000, at(60.5, -4.5), 0);
			level(l -> SuitOrders.give(l, TONY, l.players().getFirst().position(), Phase2Suits.MARK_43, Kind.WEAR, l.players().getFirst()));
			check("lent, with " + name, until(300, () -> wears(Phase2Suits.MARK_43) && test(Lent::wears)));
			ctx.waitTicks(20);
			if (reactor != null) count(reactor);
			gains("lent, with " + name, StarkPower.regain(reactor) - StarkPower.SUIT_WARD, mine);
			check("the path stays closed for whoever is in it", opened(false) && player(ArcReactor::inSuit) == reactor);
			float damage = player(p -> HeroPowers.damage(p, HeroProfile.IRON_MAN, 10f));
			check("its weapons are as strong as its reactor (" + damage + ")", Math.abs(damage - 10f * (1f + (reactor == null ? 0 : reactor.power))) < 0.01f);
			if (reactor != null) {
				open(Keys.INVENTORY);
				silence();
				right(CHEST);
				check("it does not come out: " + overlay(), overlay().contains("lent") && worn() == reactor && cursor(null));
				close();
				server(p -> p.getItemBySlot(EquipmentSlot.CHEST).hurtAndBreak(100_000, p, EquipmentSlot.CHEST));
				ctx.waitTicks(5);
				check("worn out, its reactor is left on the ground for its owner", level(l -> l.getEntities(EntityTypes.ITEM, e -> e.getItem().is(Phase1Items.reactor(reactor))).size()) == 1 || test(p -> p.getInventory().countItem(Phase1Items.reactor(reactor)) == 1));
				whole("lent");
			}
			clean();
			iron(null);
		}
		runsOut();
	}

	/** The smallest one gives what it takes to stand in there; without any, the suit is out of power like any other, until it comes back to life. */
	private void runsOut() {
		for (ArcReactor reactor : new ArcReactor[]{ArcReactor.PALLADIUM, null}) {
			post(TONY, Phase2Suits.MARK_43, reactor, 100_000, at(60.5, -4.5), 0);
			level(l -> SuitOrders.give(l, TONY, l.players().getFirst().position(), Phase2Suits.MARK_43, Kind.WEAR, l.players().getFirst()));
			until(300, () -> wears(Phase2Suits.MARK_43) && test(Lent::wears));
			server(p -> SuitCharge.set(Lent.battery(p), 200 * StarkPower.SUIT_WARD));
			if (reactor != null) {
				count(reactor);
				check("with the smallest reactor, it does not run out", !until(300, () -> !test(Lent::wears)) && player(p -> SuitCharge.get(Lent.battery(p))) >= 200 * StarkPower.SUIT_WARD);
				whole("lent for as long as one likes");
				clean();
				iron(null);
				continue;
			}
			long from = level(ServerLevel::getGameTime);
			check("out of power, they are out of it", until(400, () -> !test(Lent::wears)));
			long lasted = level(ServerLevel::getGameTime) - from;
			check("after " + lasted + " ticks for " + 200 * StarkPower.SUIT_WARD + " FE, " + StarkPower.SUIT_WARD + " a tick", lasted >= 195 && lasted <= 260);
			check("and it is dark", until(60, () -> stands() && level(l -> left(Phase2Suits.MARK_43).isDark())));
			clean();
		}
	}

	// ------------------------------------------------------------------------------------------------ bare fists

	/** What a blow with nothing in the hand takes from a golem, once one is rested. */
	private float blow() {
		target(-1.9);
		stand(60.5, 0.5, 180, 10);
		ctx.waitTicks(25);
		float hp = health();
		tap(Keys.ATTACK, 4);
		return hp - health();
	}

	private void fists() {
		iron(ArcReactor.PALLADIUM);
		float bare = blow();
		check("a bare fist hurts a little (" + bare + ")", bare > 0 && bare < 1.6f);
		for (var suit : List.of(Phase1Suits.MARK_III, Phase1Suits.MARK_VI, Phase1Suits.MARK_VII, Phase2Suits.MARK_43)) {
			server(p -> dress(p, suit));
			refill();
			float more = Phase1Suits.FIRST_SIX.contains(suit) ? 4 : 6, now = blow();
			check("the " + suit.id() + " adds " + more + " (" + now + ")", Math.abs(now - bare - more) < 0.3f);
		}
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK)));
		float stick = blow();
		check("not with something in the hand (" + stick + ")", Math.abs(stick - bare) < 0.3f);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			dress(p, Phase1Suits.MARK_III);
			ArcReactorItem.uninstall(p);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 0));
		});
		float empty = blow();
		check("nor without any energy (" + empty + ")", Math.abs(empty - bare) < 0.3f);
		clean();
	}

	// ------------------------------------------------------------------------------------------------ saved

	private void beforeStopping() {
		clean();
		iron(null);
		wear(Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 100_000);
		station(near, me(), Phase2Suits.MARK_42, ArcReactor.REFINED, 100_000);
		SuitSentry dark = post(me(), Phase3Suits.MARK_46, null, 0, at(66.5, -4.5), 0);
		check("dark before stopping", until(60, () -> level(l -> dark.isDark())));
		level(l -> {
			SuitReactor.set(chestOf(dark), ArcReactor.NANOTECH);
			return 0;
		});
		put(20, chest(Phase1Suits.MARK_III, ArcReactor.PALLADIUM, 0));
		count(ArcReactor.NEW_ELEMENT, ArcReactor.REFINED, ArcReactor.NANOTECH, ArcReactor.PALLADIUM);
		check("open before stopping", opened(true));
		// As a player of before there was anything to remember: their experience says it.
		server(p -> p.removeAttached(McuAttachments.HAD_REACTOR));
		check("forgotten", opened(false) && xp() > 0);
		whole("before stopping");
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
		int now = sp.getServer().computeOnServer(ReactorSuitScenes::tally);
		check("the game starts again: " + named(now), now == 1111);
		expected = now;
		odd = "";
		check("their experience is enough: the path is open", opened(true) && worn() == ArcReactor.NEW_ELEMENT && player(ArcReactor::inChest) == null);
		check("each is where it was", inside(near) == ArcReactor.REFINED && inside(left(Phase3Suits.MARK_46)) == ArcReactor.NANOTECH && kept(20) == ArcReactor.PALLADIUM);
		ctx.waitTicks(2 * SuitCharge.PERIOD);
		SuitSentry dark = left(Phase3Suits.MARK_46);
		long left = level(l -> SuitCharge.get(chestOf(dark)));
		check("the dark one still waits, with " + left + " FE", left > 0 && left < StarkPower.SUIT_CAPACITY / 10 && level(l -> dark.isDark()));
		whole("after stopping");
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/** From the side of the chest, close. */
	private void look() {
		tap(Keys.HIDE_HUD, 2);
		for (String when : new String[]{"noon", "midnight"}) {
			command("time set " + when);
			clean();
			int i = 0;
			for (ArcReactor reactor : new ArcReactor[]{null, ArcReactor.PALLADIUM, ArcReactor.REFINED, ArcReactor.NEW_ELEMENT, ArcReactor.NANOTECH}) {
				Vec3 at = at(56.5 + 2 * i++, -4.5);
				level(l -> SuitSentry.stand(l, me(), pieces(i(reactor), reactor, 150_000), at, 0, SuitTask.guard(at)));
			}
			ctx.waitTicks(20);
			near("c0_side_by_side_" + when, 60.5, 1.3, 1.5, 60.5, 1.2, -4.5, 60);
			for (int one = 0; one < 5; one++) near("c1_" + one + "_" + when, 56.5 + 2 * one + 0.5, 1.4, -2.9, 56.5 + 2 * one, 1.25, -4.5, 40);
			level(l -> {
				for (SuitSentry suit : l.getEntities(Phase2Entities.SUIT_SENTRY, s -> true)) SuitCharge.set(chestOf(suit), 0);
				return 0;
			});
			ctx.waitTicks(80);
			check("all five are dark", level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, SuitSentry::isDark).size()) == 5);
			for (int one = 0; one < 5; one += 3) near("c2_dark_" + one + "_" + when, 56.5 + 2 * one + 0.5, 1.4, -2.9, 56.5 + 2 * one, 1.25, -4.5, 40);
		}
		command("time set noon");
		clean();
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_V, Phase1Suits.MARK_VI, Phase1Suits.MARK_VII, Phase2Suits.MARK_42, Phase3Suits.MARK_46, Phase3Suits.MARK_47)) for (ArcReactor own : new ArcReactor[]{null, ArcReactor.PALLADIUM}) {
			iron(own);
			wear(suit, ArcReactor.NEW_ELEMENT, 150_000);
			front("d_" + suit.id().replace(':', '_') + (own == null ? "" : "_over_one"));
		}
		iron(ArcReactor.PALLADIUM);
		wear(Phase2Suits.MARK_43, null, 150_000);
		front("d_none_in_the_suit");
		clean();
		iron(ArcReactor.PALLADIUM);
		front("d_no_suit");
		// Getting into it.
		clean();
		iron(null);
		post(me(), Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 150_000, at(60.5, -2), 0);
		command("tp @a 60.5 " + y + " 0.3 180 8");
		ctx.waitTicks(10);
		use();
		FixedCamera.place(ctx, new Vec3(62.6, y + 1.7, 0.8), new Vec3(60.5, y + 1.2, -2), 50);
		for (int i = 0; i < 14; i++) {
			ctx.waitTicks(4);
			shot("e" + (char) ('a' + i) + "_getting_in");
		}
		FixedCamera.leave(ctx);
		clean();
		// Half of a suitcase.
		iron(null);
		ItemStack suitcase = new ItemStack(Phase2Items.MARK_5_CASE);
		suitcase.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces(Phase1Suits.MARK_V, ArcReactor.NEW_ELEMENT, 0)));
		hold(suitcase);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		use();
		for (int i = 0; i < 14; i++) {
			ctx.waitTicks(3);
			shot("f" + (char) ('a' + i) + "_suitcase");
		}
		clean();
		station(other, me(), Phase2Suits.MARK_43, ArcReactor.NEW_ELEMENT, 50_000);
		near("g_station", 67.2, 1.7, 6.6, 66.5, 1.4, 4.5, 50);
		clean();
		tap(Keys.HIDE_HUD, 2);
		McuMod.LOGGER.info("[check] pictures taken");
	}

	/** One suit for each, so that more than one paint is seen. */
	private static SuitDefinition i(ArcReactor reactor) {
		return reactor == null || reactor == ArcReactor.NEW_ELEMENT ? Phase2Suits.MARK_43 : reactor == ArcReactor.NANOTECH ? Phase3Suits.MARK_46 : Phase1Suits.MARK_VII;
	}

	private void near(String name, double x, double up, double z, double atX, double atUp, double atZ, int fov) {
		FixedCamera.place(ctx, new Vec3(x, y + up, z), new Vec3(atX, y + atUp, atZ), fov);
		shot(name);
		FixedCamera.leave(ctx);
	}

	private void front(String name) {
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		ctx.runOnClient(mc -> mc.options.fov().set(30));
		ctx.waitTicks(60); // it closes first
		ctx.runOnClient(mc -> mc.player.yBodyRot = 205);
		ctx.waitTicks(1);
		shot(name);
		ctx.runOnClient(mc -> mc.options.fov().set(70));
	}

	/** Somebody seen from outside puts one in their suit: a bright one that did without, then one that was out of power. */
	private void films() {
		tap(Keys.HIDE_HUD, 2);
		sp.getServer().runOnServer(Doll::join);
		command("time set 12400");
		for (boolean dark : new boolean[]{false, true}) {
			String name = dark ? "reacteur_rallume" : "reacteur_pose";
			String only = System.getenv().getOrDefault("MCU_FILM", "");
			if (!only.isEmpty() && !only.equals(name)) continue;
			command("kill @e[type=!minecraft:player]");
			ctx.waitTicks(2);
			command("kill @e[type=minecraft:item]"); // what the suit of the film before leaves
			command("tp @a[name=!" + Doll.NAME + "] 80.5 " + y + " 10.5 180 5");
			for (float yaw : new float[]{130, 180, -149}) {
				command("tp " + Doll.NAME + " 59.5 " + y + " -1.0 " + yaw + " 12");
				ctx.waitTicks(6);
			}
			UUID doll = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayerByName(Doll.NAME).getUUID());
			SuitSentry suit = post(doll, Phase2Suits.MARK_43, null, dark ? 0 : 150_000, at(60.5, -2.6), 0);
			sp.getServer().runOnServer(s -> Doll.with(s, p -> p.setItemInHand(InteractionHand.MAIN_HAND, item(ArcReactor.NEW_ELEMENT))));
			FixedCamera.place(ctx, new Vec3(61.7, y + 1.65, -0.1), new Vec3(60.25, y + 1.18, -2.2), 55);
			ctx.waitTicks(dark ? 60 : 20);
			if (!dark) level(l -> {
				suit.setNoAi(true); // or it looks around
				return 0;
			});
			Film film = Film.start(ctx, name).roll(12);
			sp.getServer().runOnServer(s -> Doll.with(s, p -> {
				p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
				p.interactOn(suit, InteractionHand.MAIN_HAND, suit.position().add(0, 1.3, 0));
				if (dark) SuitCharge.set(chestOf(suit), StarkPower.SUIT_CAPACITY / 10 - 700);
			}));
			check(name + ": it is in", inside(suit) == ArcReactor.NEW_ELEMENT);
			if (dark) film.until(200, () -> !level(l -> suit.isDark()));
			film.roll(dark ? 26 : 45).stop();
			check(name + ": it shines", !level(l -> suit.isDark()));
			FixedCamera.leave(ctx);
		}
		command("time set noon");
		tap(Keys.HIDE_HUD, 2);
	}
}
