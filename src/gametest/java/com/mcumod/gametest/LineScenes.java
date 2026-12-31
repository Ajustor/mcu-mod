package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.JarvisBase;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.jarvis.LineScreen;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.LineCells;
import com.mcumod.core.suit.LineRig;
import com.mcumod.core.suit.LineSequence;
import com.mcumod.core.suit.LineSequence.Phase;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.line.ProductionLineBlock;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Held;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity.Outcome;
import com.mcumod.phases.stark.line.ProductionLineItem;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The production line of suits: where it goes, what it takes out of the chests and gives back, whom it obeys, and all that can happen meanwhile.
 * Ingredients and pieces are counted at the end of every tick of the server: a piece is worth what it is made of, and the sum never changes.
 */
final class LineScenes extends HeroScenes {

	private static final int SUIT = SuitPiece.values().length;
	private static final Direction FRONT = Direction.SOUTH;
	/** All it makes. */
	private static final List<String> MARKS = Stream.of(2, 3, 4, 5, 6, 7, 8, 9, 10, 39, 42, 43, 44, 45, 46, 47).map(n -> "mark" + n).toList();

	private static volatile BlockPos heart;
	/** What each piece of the suit that is counted is worth, and what they are made of; null while nothing is counted. */
	private static volatile Worth worth;
	private static volatile int least, most, fewest, highest;
	private static String odd = "";
	private static boolean counting;

	/** At the back of it, in the middle; and where its chests are. */
	private final BlockPos at, chest, second;

	private LineScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		at = new BlockPos(64, y, 0);
		chest = at.north();
		second = at.offset(LineCells.REACH + 1, 0, 1);
	}

	static void play(ClientGameTestContext ctx) {
		if (!counting) ServerTickEvents.END_SERVER_TICK.register(server -> look(server.overworld()));
		counting = true;
		int ground, failures;
		TestWorldSave save;
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			LineScenes scenes = new LineScenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("place")) scenes.places();
			if (part.isEmpty() || part.equals("make")) scenes.makes();
			if (part.isEmpty() || part.equals("chests")) scenes.chests();
			if (part.isEmpty() || part.equals("stops")) scenes.stops();
			if (part.isEmpty() || part.equals("jarvis")) scenes.jarvis();
			if (part.isEmpty() || part.equals("screen")) scenes.screen();
			if (part.equals("look")) scenes.look();
			if (part.equals("film")) scenes.films();
			if (part.isEmpty() || part.equals("save")) scenes.beforeStopping();
			failures = scenes.failures;
			save = sp.getWorldSave();
			if (!part.isEmpty() && !part.equals("save")) {
				McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
				return;
			}
		}
		try (TestSingleplayerContext sp = save.open()) {
			LineScenes scenes = new LineScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ at the end of every tick

	private static void look(ServerLevel level) {
		if (worth == null) return;
		int sum = sum(level), lines = lines(level);
		if (sum < least || sum > most || lines < fewest || lines > highest) odd = "worth " + sum + ", " + lines + " line(s) at " + level.getGameTime();
		least = Math.min(least, sum);
		most = Math.max(most, sum);
		fewest = Math.min(fewest, lines);
		highest = Math.max(highest, lines);
	}

	private static ProductionLineBlockEntity there(ServerLevel level) {
		return heart != null && level.getChunkSource().getChunkNow(heart.getX() >> 4, heart.getZ() >> 4) != null && level.getBlockEntity(heart) instanceof ProductionLineBlockEntity line ? line : null;
	}

	private static List<ItemStack> all(ServerLevel level, BlockPos heart) {
		List<ItemStack> all = new ArrayList<>();
		for (ServerPlayer p : level.players()) for (int i = 0; i < p.getInventory().getContainerSize(); i++) all.add(p.getInventory().getItem(i));
		for (ItemEntity item : level.getEntities(EntityTypes.ITEM, e -> !e.isRemoved())) all.add(item.getItem());
		for (BlockPos pos : BlockPos.betweenClosed(heart.offset(-4, -1, -4), heart.offset(4, 3, 4))) if (level.getBlockEntity(pos) instanceof Container box) for (int i = 0; i < box.getContainerSize(); i++) all.add(box.getItem(i));
		if (level.getBlockEntity(heart) instanceof ProductionLineBlockEntity line) {
			for (SuitPiece piece : SuitPiece.values()) all.add(line.piece(piece));
			all.addAll(line.inside());
		}
		return all.stream().filter(stack -> !stack.isEmpty()).toList();
	}

	private static int sum(ServerLevel level) {
		return sum(level, heart, worth);
	}

	private record Worth(int[] pieces, Set<Item> parts) {
	}

	private static int sum(ServerLevel level, BlockPos heart, Worth worth) {
		return all(level, heart).stream().mapToInt(stack -> stack.getCount() * (stack.getItem() instanceof MarkSuitPieceItem piece ? worth.pieces[piece.piece().ordinal()] : worth.parts.contains(stack.getItem()) ? 1 : 0)).sum();
	}

	/** All there is around that line, a piece of that suit being worth what it is made of. */
	static int sum(ServerLevel level, BlockPos heart, SuitDefinition suit) {
		return sum(level, heart, worth(level, suit));
	}

	static int pieces(ServerLevel level, BlockPos heart) {
		return all(level, heart).stream().filter(stack -> stack.getItem() instanceof MarkSuitPieceItem).mapToInt(ItemStack::getCount).sum();
	}

	private static Worth worth(ServerLevel level, SuitDefinition suit) {
		return new Worth(Stream.of(SuitPiece.values()).mapToInt(piece -> made(level, suit, piece).size()).toArray(),
				Stream.of(SuitPiece.values()).flatMap(piece -> made(level, suit, piece).stream()).map(ItemStack::getItem).collect(Collectors.toSet()));
	}

	private static int lines(ServerLevel level) {
		return (there(level) == null ? 0 : 1) + all(level, heart).stream().filter(stack -> stack.is(StarkBlocks.LINE.asItem())).mapToInt(ItemStack::getCount).sum();
	}

	/** From now on, for that suit. */
	private void count(SuitDefinition suit) {
		level(l -> {
			worth = worth(l, suit);
			least = most = sum(l);
			fewest = highest = lines(l);
			odd = "";
			return 0;
		});
	}

	private void counted(String what) {
		check(what + ": nothing is lost, nothing is there twice, at any tick (worth " + least + " to " + most + ", " + fewest + " to " + highest + " line) " + odd, least == most && least > 0 && fewest == 1 && highest == 1);
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "immediate_respawn true", "random_tick_speed 0", "show_advancement_messages false", "send_command_feedback false")) command("gamerule " + rule);
		command("time set noon");
		command("gamemode survival @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		clean();
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T line(Function<ProductionLineBlockEntity, T> what) {
		return level(l -> there(l) instanceof ProductionLineBlockEntity line ? what.apply(line) : null);
	}

	/** Nothing but a floor, and an iron man with empty pockets in front of where it goes. */
	private void clean() {
		worth = null;
		heart = at;
		closed();
		level(l -> {
			if (there(l) instanceof ProductionLineBlockEntity) l.removeBlock(at, false);
			return 0;
		});
		command("kill @e[type=!minecraft:player]");
		command("fill 52 " + (y - 3) + " -10 76 " + (y - 1) + " 12 minecraft:stone");
		command("fill 52 " + y + " -10 76 " + (y + 5) + " 12 minecraft:air");
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			p.getInventory().clearContent();
		});
		stand(at.getX() + 0.5, at.getZ() + 4.5, 180, 25);
	}

	private void stand(double x, double z, float yaw, float pitch) {
		command("tp @a[name=!" + Doll.NAME + "] " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		sp.getConnection().waitForChunksRender();
		ctx.waitTicks(4);
	}

	/** It is there, full of current and theirs, with a chest behind it. */
	private void ready() {
		clean();
		server(p -> {
			ProductionLineItem.set(p.level(), at, FRONT, p);
			TestPower.fill(p.level(), at);
		});
		command("setblock " + at(chest) + " minecraft:chest[facing=north]");
	}

	private static Item item(SuitDefinition suit, SuitPiece piece) {
		return BuiltInRegistries.ITEM.stream().filter(item -> item instanceof MarkSuitPieceItem one && one.suit() == suit && one.piece() == piece).findFirst().orElseThrow();
	}

	/** What a table wants for that piece. */
	private static List<ItemStack> made(ServerLevel level, SuitDefinition suit, SuitPiece piece) {
		String name = BuiltInRegistries.ITEM.getKey(item(suit, piece)).getPath();
		ShapedRecipe recipe = (ShapedRecipe) level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, McuMod.id(name))).orElseThrow().value();
		return recipe.getIngredients().stream().flatMap(Optional::stream).map(LineScenes::one).toList();
	}

	private static ItemStack one(Ingredient wanted) {
		return new ItemStack(wanted.items().findFirst().orElseThrow());
	}

	/** Into that chest, packed. */
	private void fill(BlockPos into, SuitDefinition suit, SuitPiece... pieces) {
		level(l -> {
			fill(l, into, suit, pieces);
			return 0;
		});
	}

	static void fill(ServerLevel level, BlockPos into, SuitDefinition suit, SuitPiece... pieces) {
		for (SuitPiece piece : pieces) made(level, suit, piece).forEach(stack -> put(level, into, stack));
	}

	private static void put(ServerLevel level, BlockPos into, ItemStack stack) {
		Container box = (Container) level.getBlockEntity(into);
		for (int i = 0; i < box.getContainerSize(); i++) {
			ItemStack there = box.getItem(i);
			if (there.isEmpty()) {
				box.setItem(i, stack);
				return;
			}
			if (!ItemStack.isSameItemSameComponents(there, stack) || there.getCount() + stack.getCount() > there.getMaxStackSize()) continue;
			there.grow(stack.getCount());
			box.setChanged();
			return;
		}
		throw new IllegalStateException("the chest is full");
	}

	private int inChest(BlockPos where, Predicate<ItemStack> kind) {
		return level(l -> {
			int n = 0;
			if (l.getBlockEntity(where) instanceof Container box) for (int i = 0; i < box.getContainerSize(); i++) if (kind.test(box.getItem(i))) n += box.getItem(i).getCount();
			return n;
		});
	}

	private Outcome order(SuitDefinition suit) {
		return order(suit.id());
	}

	private Outcome order(String suit) {
		return sp.getServer().computeOnServer(s -> there(s.overworld()).order(s.getPlayerList().getPlayers().getFirst(), suit).outcome());
	}

	private Outcome stop() {
		return sp.getServer().computeOnServer(s -> there(s.overworld()).stop(s.getPlayerList().getPlayers().getFirst()).outcome());
	}

	private int pieces() {
		return line(line -> {
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) if (!line.piece(piece).isEmpty()) n++;
			return n;
		});
	}

	/** The piece it is at is nearly done: only its last ticks are waited for. */
	private void hurry() {
		level(l -> {
			ProductionLineBlockEntity line = there(l);
			TestPower.fill(l, at);
			hurry(line);
			return 0;
		});
	}

	/** Just before it is put on the stand, or just before the next one. */
	static void hurry(ProductionLineBlockEntity line) {
		LineSequence sequence = line.sequence();
		int to = (sequence.isPlaced() ? LineSequence.TICKS : (int) LineRig.PLACED) - 4;
		if (sequence.phase() == Phase.MAKING && sequence.begun() && sequence.ticks() < to) sequence.restore(Phase.MAKING, sequence.piece(), to, true);
	}

	/** So many pieces stand there, one more is begun. */
	private boolean at(int pieces) {
		return until(400, () -> {
			if (pieces() >= pieces && line(line -> !line.inside().isEmpty())) return true;
			if (pieces() < pieces || line(line -> line.sequence().isPlaced())) hurry();
			return false;
		});
	}

	private boolean ends() {
		return until(600, () -> {
			hurry();
			return line(line -> !line.sequence().isRunning());
		});
	}

	private boolean rests() {
		return until(LineSequence.TICKS + 60, () -> line(line -> !line.sequence().isRunning()));
	}

	private static String at(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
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

	private static String words(String key, Object... with) {
		return Component.translatable("message.mcu.line." + key, with).getString();
	}

	private void told(String what, String text) {
		check(what + ": \"" + text + "\"", !text.startsWith("message.") && until(20, () -> overlay().equals(text)));
	}

	private void hold(ItemStack with) {
		ctx.runOnClient(mc -> mc.gui.hud.setOverlayMessage(Component.empty(), false));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, with));
	}

	/** Puts one down in front of that ground, as a player does. */
	private void place(BlockPos on) {
		hold(new ItemStack(StarkBlocks.LINE));
		server(p -> p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false))));
	}

	/** On its stand, as with an empty hand: what they already have stays with them. */
	private void take(boolean crouching) {
		ctx.runOnClient(mc -> mc.gui.hud.setOverlayMessage(Component.empty(), false));
		server(p -> {
			BlockPos stand = at.offset(LineCells.REACH, 1, 1);
			p.setShiftKeyDown(crouching);
			p.level().getBlockState(stand).useWithoutItem(p.level(), p, new BlockHitResult(Vec3.atCenterOf(stand).add(0, 0, 0.5), Direction.SOUTH, stand, false));
			p.setShiftKeyDown(false);
		});
	}

	private int carried() {
		return level(l -> l.players().getFirst().getInventory().getNonEquipmentItems().stream().filter(stack -> stack.getItem() instanceof MarkSuitPieceItem).mapToInt(ItemStack::getCount).sum());
	}

	// ------------------------------------------------------------------------------------------------ where it goes

	private boolean isWhole(Direction facing) {
		return level(l -> {
			int n = 0;
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(6, 4, 6))) if (l.getBlockState(pos).is(StarkBlocks.LINE) && ProductionLineBlock.of(l, pos) == there(l)) n++;
			return n == LineCells.COUNT && there(l).facing() == facing;
		});
	}

	private boolean isGone() {
		return level(l -> {
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(6, 4, 6))) if (l.getBlockState(pos).is(StarkBlocks.LINE)) return false;
			return true;
		});
	}

	private void places() {
		BlockPos ground = at.south().below();
		place(ground);
		check("30 blocks at once, its front to whoever puts it down", isWhole(FRONT));
		check("it leaves their hand, and is theirs", test(p -> p.getMainHandItem().isEmpty()) && l().equals(line(ProductionLineBlockEntity::ownerName)));
		check("it looks the way it stands on the other side too", until(20, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof ProductionLineBlockEntity line && line.facing() == FRONT)));
		level(l -> l.destroyBlock(at.offset(-1, 2, 1), true));
		check("one block goes, all of it goes", until(5, this::isGone));
		check("it is there once, to be picked up", level(LineScenes::lines) == 1);

		command("kill @e[type=minecraft:item]");
		BlockPos corner = at.offset(-LineCells.REACH, LineCells.HIGH - 1, 0);
		command("setblock " + at(corner) + " minecraft:stone");
		place(ground);
		told("something in the way of its corner", words("room", Blocks.STONE.getName(), at(corner)));
		check("nothing is put down, and it stays in the hand", isGone() && test(p -> p.getMainHandItem().is(StarkBlocks.LINE.asItem())));
		command("setblock " + at(corner) + " minecraft:short_grass");
		command("summon minecraft:pig " + (at.getX() + 0.5) + " " + y + " " + (at.getZ() + 0.5) + " {NoAI:1b}");
		place(ground);
		told("somebody in the way", words("somebody", EntityTypes.PIG.getDescription()));
		command("kill @e[type=minecraft:pig]");
		until(40, () -> level(l -> l.getEntities(EntityTypes.PIG, e -> true).isEmpty()));
		command("kill @e[type=minecraft:item]");
		place(ground);
		check("grass gives way", isWhole(FRONT));
		int top = level(Level::getMaxY);
		check("not above the world: " + top, words("height").equals(level(l -> ProductionLineItem.refusal(l, null, new BlockPos(64, top, 0), FRONT).getString())));
		check("not where the land is not loaded", words("far").equals(level(l -> ProductionLineItem.refusal(l, null, new BlockPos(20000, y, 0), FRONT).getString())));

		for (Direction facing : Direction.Plane.HORIZONTAL) {
			clean();
			server(p -> ProductionLineItem.set(p.level(), at, facing, p));
			check("facing " + facing, isWhole(facing));
			command("setblock " + at(at) + " minecraft:air");
			check("its heart is taken by a command: all of it goes", until(25, this::isGone));
			command("kill @e[type=minecraft:item]");
			server(p -> ProductionLineItem.set(p.level(), at, facing, p));
			command("fill " + at(at.offset(-4, 1, -4)) + " " + at(at.offset(4, 1, 4)) + " minecraft:air");
			check("a slice of it is taken by a command: all of it goes", until(45, this::isGone));
		}
		clean();
		server(p -> ProductionLineItem.set(p.level(), at, FRONT, p));
		level(l -> {
			l.explode(null, at.getX() - 1.5, y + 1, at.getZ() + 2.5, 4f, false, Level.ExplosionInteraction.TNT);
			return 0;
		});
		check("blown up: it is given back", until(20, () -> isGone() && level(LineScenes::lines) == 1));
		clean();
	}

	private String l() {
		return ctx.computeOnClient(mc -> mc.player.getPlainTextName());
	}

	// ------------------------------------------------------------------------------------------------ a suit

	private void makes() {
		SuitDefinition suit = Phase1Suits.MARK_III;
		ready();
		check("nothing in the chest: refused", order(suit) == Outcome.LACKS);
		fill(chest, suit, SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST);
		check("refused as long as anything of the whole suit is missing", order(suit) == Outcome.LACKS && inChest(chest, stack -> true) > 0 && line(line -> !line.sequence().isRunning()));
		fill(chest, suit, SuitPiece.HELMET);
		int all = inChest(chest, stack -> true), boots = level(l -> made(l, suit, SuitPiece.BOOTS).size());
		count(suit);
		check("not the first one, nor those that are made of something else", order("mark1") == Outcome.OTHER && order("mark50") == Outcome.OTHER && order("mark85") == Outcome.OTHER && order("nothing") == Outcome.OTHER);
		long began = level(ServerLevel::getGameTime);
		check("a Mark III", order(suit) == Outcome.DONE);
		check("what the boots are made of leaves the chest at once, and nothing more: " + boots + " of " + all, until(10, () -> inChest(chest, stack -> true) == all - boots) && line(line -> line.inside().size()) == boots);
		check("another one has to wait", order(Phase1Suits.MARK_II) == Outcome.BUSY);
		check("the other side sees it work", until(20, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof ProductionLineBlockEntity line && line.sequence().isRunning() && line.suit().equals(suit.id()))));
		check("the boots", until(LineSequence.TICKS + 40, () -> pieces() == 1));
		long used = StarkPower.LINE_CAPACITY - line(line -> line.power().getAmount());
		level(l -> {
			TestPower.fill(l, at);
			return 0;
		});
		check("the legs are next", until(40, () -> line(line -> line.sequence().piece() == SuitPiece.LEGS && line.sequence().begun())));
		long took = level(ServerLevel::getGameTime) - began;
		check("20 seconds for a piece: " + took + " ticks", took >= LineSequence.TICKS && took <= LineSequence.TICKS + 40);
		check("and its current, drawn evenly: " + used + " FE so far", used >= (LineRig.PLACED - 1) * StarkPower.LINE_RATE && used <= LineSequence.TICKS * StarkPower.LINE_RATE);
		take(false);
		ctx.waitTicks(2);
		check("nothing is taken while it works: its screen opens", pieces() == 1 && carried() == 0 && until(20, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof LineScreen)));
		closed();
		for (int i = 2; i <= SUIT; i++) {
			int now = i;
			check("piece " + i, until(200, () -> {
				hurry();
				return pieces() >= now;
			}));
		}
		check("it stops by itself", ends() && line(ProductionLineBlockEntity::hasAll));
		check("the chest is empty", inChest(chest, stack -> true) == 0);
		check("the right suit, new", line(line -> {
			for (SuitPiece piece : SuitPiece.values()) if (!line.piece(piece).is(item(suit, piece)) || line.piece(piece).isDamaged()) return false;
			return true;
		}));
		counted("a whole suit");
		fill(chest, suit, SuitPiece.values());
		count(suit);
		check("no other one while it stands there", order(suit) == Outcome.TAKEN);

		take(true);
		check("crouching, the helmet alone", carried() == 1 && line(line -> line.piece(SuitPiece.HELMET).isEmpty()) && pieces() == SUIT - 1);
		server(p -> {
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty() && i != 20) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		});
		count(suit);
		take(false);
		told("no room for the rest", words("full", SUIT - 1));
		check("nothing moves", pieces() == SUIT - 1 && carried() == 1);
		take(true);
		check("one still fits", carried() == 2 && pieces() == SUIT - 2);
		take(true);
		told("and no more", words("full_one"));
		counted("full pockets");
		server(p -> {
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(Items.DIRT)) p.getInventory().setItem(i, ItemStack.EMPTY);
		});
		take(false);
		check("the rest at once", carried() == SUIT && line(ProductionLineBlockEntity::isEmpty));
		count(suit);
		check("and the next one can begin", order(suit) == Outcome.DONE && ends() && line(ProductionLineBlockEntity::hasAll));
		counted("the next one");

		// Whoever does not know a recipe cannot have it made either, if that is the rule of the world.
		take(false);
		fill(chest, suit, SuitPiece.values());
		command("gamerule limited_crafting true");
		command("recipe take @a *");
		check("recipes they do not know", order(suit) == Outcome.UNKNOWN);
		for (String piece : List.of("boots", "leggings", "chestplate")) command("recipe give @a mcu:mark3_" + piece);
		check("one of them is enough to refuse", order(suit) == Outcome.UNKNOWN);
		command("recipe give @a mcu:mark3_helmet");
		check("all of them known", order(suit) == Outcome.DONE);
		command("recipe take @a *");
		check("it goes on with what they knew", at(2) && ends() && line(ProductionLineBlockEntity::hasAll));
		command("gamerule limited_crafting false");

		// Every other one it makes.
		List<String> marks = new ArrayList<>();
		for (String id : MARKS) {
			SuitDefinition other = Suits.byId(id);
			ready();
			fill(chest, other, SuitPiece.values());
			count(other);
			if (order(other) == Outcome.DONE && ends() && line(line -> line.hasAll() && line.piece(SuitPiece.CHEST).is(item(other, SuitPiece.CHEST))) && least == most) marks.add(other.id());
			else check("the " + other.id() + " " + odd, false);
		}
		check(marks.size() + " suits from the chest to the stand: " + marks, marks.equals(MARKS));
		clean();
	}

	// ------------------------------------------------------------------------------------------------ the chests around it

	private void chests() {
		SuitDefinition suit = Phase1Suits.MARK_III, red = Phase2Suits.MARK_43;
		ready();
		command("setblock " + at(chest) + " minecraft:chest[facing=north,type=left]");
		BlockPos half = chest.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(level(l -> l.getBlockState(chest))));
		command("setblock " + at(half) + " minecraft:chest[facing=north,type=right]");
		fill(chest, suit, SuitPiece.BOOTS, SuitPiece.LEGS);
		fill(half, suit, SuitPiece.CHEST);
		check("both halves of a double chest count once", order(suit) == Outcome.LACKS);
		fill(half, suit, SuitPiece.HELMET);
		count(suit);
		check("and serve together", order(suit) == Outcome.DONE && ends() && line(ProductionLineBlockEntity::hasAll));
		counted("a double chest");

		ready();
		command("setblock " + at(second) + " minecraft:barrel");
		BlockPos below = at.offset(1, -1, 0), far = at.offset(0, 0, -2);
		command("setblock " + at(below) + " minecraft:shulker_box");
		fill(chest, suit, SuitPiece.BOOTS);
		fill(second, suit, SuitPiece.LEGS);
		fill(below, suit, SuitPiece.CHEST);
		command("setblock " + at(far) + " minecraft:barrel");
		command("setblock " + at(at.offset(-LineCells.REACH - 1, 0, 0)) + " minecraft:hopper[enabled=false]");
		command("setblock " + at(at.offset(0, LineCells.HIGH, 0)) + " minecraft:barrel");
		for (BlockPos no : List.of(far, at.offset(-LineCells.REACH - 1, 0, 0), at.offset(0, LineCells.HIGH, 0))) {
			if (no.getX() == at.getX() - LineCells.REACH - 1) level(l -> { // five squares only
				made(l, suit, SuitPiece.HELMET).stream().limit(5).forEach(stack -> put(l, no, stack));
				return 0;
			});
			else fill(no, suit, SuitPiece.HELMET);
		}
		check("not one that does not touch it, nor above it, nor a hopper", order(suit) == Outcome.LACKS);
		fill(second, suit, SuitPiece.HELMET);
		count(suit);
		check("behind, at its side and under it", order(suit) == Outcome.DONE && ends() && line(ProductionLineBlockEntity::hasAll));
		counted("three chests");

		// A furnace is at work with what is in it.
		ready();
		fill(chest, suit, SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST);
		command("setblock " + at(second) + " minecraft:furnace");
		List<ItemStack> helmet = level(l -> made(l, suit, SuitPiece.HELMET));
		level(l -> {
			helmet.stream().skip(1).forEach(stack -> put(l, chest, stack));
			put(l, second, helmet.getFirst().copy());
			return 0;
		});
		check("a furnace at its side keeps what it has", order(suit) == Outcome.LACKS && inChest(second, stack -> stack.is(helmet.getFirst().getItem())) == 1);
		level(l -> {
			put(l, chest, helmet.getFirst().copy());
			return 0;
		});
		check("nothing else was missing", order(suit) == Outcome.DONE);

		// What is somebody's own.
		ready();
		fill(chest, red, SuitPiece.LEGS, SuitPiece.HELMET, SuitPiece.CHEST, SuitPiece.BOOTS);
		level(l -> {
			Container box = (Container) l.getBlockEntity(chest);
			for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).is(Items.DIAMOND_CHESTPLATE)) box.getItem(i).setDamageValue(3);
			return 0;
		});
		check("a worn chestplate is left alone", order(red) == Outcome.LACKS);
		level(l -> {
			Container box = (Container) l.getBlockEntity(chest);
			for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).is(Items.DIAMOND_CHESTPLATE)) {
				box.getItem(i).setDamageValue(0);
				box.getItem(i).enchant(l.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 1);
			}
			return 0;
		});
		check("so is an enchanted one", order(red) == Outcome.LACKS);
		level(l -> {
			ItemStack named = new ItemStack(Items.DIAMOND_CHESTPLATE);
			named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
			Container box = (Container) l.getBlockEntity(chest);
			for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).is(Items.DIAMOND_CHESTPLATE)) box.setItem(i, named);
			put(l, chest, new ItemStack(Items.DIAMOND_CHESTPLATE));
			return 0;
		});
		count(red);
		check("one with a name comes after one without", order(red) == Outcome.DONE && ends() && line(ProductionLineBlockEntity::hasAll) && inChest(chest, stack -> stack.has(DataComponents.CUSTOM_NAME)) == 1);
		take(false);
		level(l -> {
			for (SuitPiece piece : SuitPiece.values()) made(l, red, piece).stream().filter(stack -> !stack.is(Items.DIAMOND_CHESTPLATE)).forEach(stack -> put(l, chest, stack));
			return 0;
		});
		count(red);
		check("but goes when there is no other", order(red) == Outcome.DONE && ends() && line(ProductionLineBlockEntity::hasAll) && inChest(chest, stack -> true) == 0);
		counted("a chestplate with a name");

		pack(suit, red);
		clean();
	}

	/** A data pack of somebody else: the boots of the Mark III are made with lava, the Mark XLIII has no helmet any more. */
	private void pack(SuitDefinition suit, SuitDefinition none) {
		Path folder = sp.getServer().computeOnServer(s -> s.getWorldPath(LevelResource.DATAPACK_DIR)).resolve("other");
		try {
			Path recipes = Files.createDirectories(folder.resolve("data/mcu/recipe"));
			String version = level(l -> net.minecraft.SharedConstants.getCurrentVersion().packVersion(net.minecraft.server.packs.PackType.SERVER_DATA).toString()).replaceAll("^\\D*(\\d+).*$", "$1");
			Files.writeString(folder.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"\",\"min_format\":" + version + ",\"max_format\":" + version + "}}");
			Files.writeString(recipes.resolve("mark3_boots.json"), "{\"type\":\"minecraft:crafting_shaped\",\"key\":{\"L\":\"minecraft:lava_bucket\",\"D\":\"minecraft:dirt\"},\"pattern\":[\"LDL\"],\"result\":{\"id\":\"mcu:mark3_boots\"}}");
			Files.writeString(recipes.resolve("mark43_helmet.json"), "{\"type\":\"minecraft:crafting_shaped\",\"key\":{\"D\":\"minecraft:dirt\"},\"pattern\":[\"D\"],\"result\":{\"id\":\"minecraft:dirt\"}}");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		ready();
		command("datapack enable \"file/other\"");
		command("reload");
		check("other recipes", until(600, () -> level(l -> made(l, suit, SuitPiece.BOOTS).size()) == 3));
		check("a suit that cannot be crafted whole any more is not made", order(none) == Outcome.OTHER);
		fill(chest, suit, SuitPiece.values());
		check("lava", inChest(chest, stack -> stack.is(Items.LAVA_BUCKET)) == 2);
		check("made of what is written now", order(suit) == Outcome.DONE && until(10, () -> line(line -> line.inside().stream().anyMatch(stack -> stack.is(Items.LAVA_BUCKET)))));
		check("stopped: the lava is given back, and no bucket", stop() == Outcome.DONE && inChest(chest, stack -> stack.is(Items.LAVA_BUCKET)) == 2 && inChest(chest, stack -> stack.is(Items.BUCKET)) == 0);
		check("it folds its arms", rests());
		check("again, to the end", order(suit) == Outcome.DONE && ends() && line(ProductionLineBlockEntity::hasAll));
		check("the empty buckets are back", inChest(chest, stack -> stack.is(Items.BUCKET)) == 2 && inChest(chest, stack -> stack.is(Items.LAVA_BUCKET)) == 0);
		command("datapack disable \"file/other\"");
		until(600, () -> level(l -> made(l, suit, SuitPiece.BOOTS).size()) != 3);
	}

	// ------------------------------------------------------------------------------------------------ what can happen meanwhile

	/** The boots and the legs stand there, the torso is begun. */
	private void halfway(SuitDefinition suit) {
		ready();
		fill(chest, suit, SuitPiece.values());
		count(suit);
		check("halfway", order(suit) == Outcome.DONE && at(2));
	}

	private void stops() {
		SuitDefinition suit = Phase2Suits.MARK_43;
		halfway(suit);
		int inside = line(line -> line.inside().size());
		check("stopped: what the torso is made of goes back, " + inside, stop() == Outcome.DONE && line(line -> line.inside().isEmpty()) && pieces() == 2);
		check("nothing more to stop", stop() == Outcome.IDLE);
		check("its arms go back", rests());
		counted("stopped");
		check("what is there has to be taken first", order(suit) == Outcome.TAKEN);
		take(false);
		check("two pieces", carried() == 2);

		halfway(suit);
		level(l -> {
			Container box = (Container) l.getBlockEntity(chest);
			for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).isEmpty()) box.setItem(i, new ItemStack(Items.DIRT, 64));
			return 0;
		});
		count(suit);
		stop();
		ctx.waitTicks(3);
		counted("stopped, with no room in the chest");
		check("what does not fit lies in front of it", level(l -> !l.getEntities(EntityTypes.ITEM, e -> !e.isRemoved()).isEmpty()));

		for (int i : new int[] {LineCells.HEART, 0, LineCells.COUNT - 1}) {
			halfway(suit);
			level(l -> l.destroyBlock(at.offset(-LineCells.x(i), LineCells.y(i), 1 - LineCells.z(i)), true));
			check("its block " + i + " is broken: all of it goes", until(5, this::isGone));
			ctx.waitTicks(3);
			counted("broken while it works");
		}
		halfway(suit);
		level(l -> {
			l.explode(null, at.getX() + 0.5, y + 1.2, at.getZ() + 3, 3f, false, Level.ExplosionInteraction.TNT);
			return 0;
		});
		check("blown up", until(20, this::isGone));
		ctx.waitTicks(3);
		counted("blown up while it works");

		halfway(suit);
		command("setblock " + at(chest) + " minecraft:air destroy");
		check("the chest is broken: it goes on with what it has taken", until(200, () -> {
			hurry();
			return pieces() == 3;
		}));
		check("then waits", until(40, () -> line(line -> line.held() == Held.PARTS)));
		counted("no chest any more");
		command("setblock " + at(chest) + " minecraft:barrel");
		fill(chest, suit, SuitPiece.HELMET);
		check("and goes on by itself once they are there", until(40, () -> line(line -> line.held() == Held.NO && line.sequence().begun())) && ends() && line(ProductionLineBlockEntity::hasAll));

		// Current.
		halfway(suit);
		int[] ticks = {0};
		level(l -> {
			there(l).power().amount = StarkPower.LINE_RATE * 5;
			return 0;
		});
		check("no more current: it stops where it is", until(20, () -> line(line -> line.held() == Held.CURRENT)));
		ticks[0] = line(line -> line.sequence().ticks());
		ctx.waitTicks(30); // on purpose: long enough for it to have gone on
		check("and does not move", line(line -> line.sequence().ticks()) == ticks[0] && pieces() == 2);
		check("the other side sees that", ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof ProductionLineBlockEntity line && line.held() == Held.CURRENT && line.sequence().ticks() == ticks[0]));
		level(l -> {
			TestPower.fill(l, at);
			return 0;
		});
		check("with current it goes on from there", until(20, () -> line(line -> line.held() == Held.NO && line.sequence().ticks() > ticks[0] && line.sequence().ticks() < ticks[0] + 25)));
		check("to the end", ends() && line(ProductionLineBlockEntity::hasAll));
		counted("without current for a while");

		// By the cables, at the pace a generator gives it.
		ready();
		level(l -> {
			there(l).power().amount = 0;
			return 0;
		});
		command("setblock " + at(at.offset(-LineCells.REACH - 1, 0, 1)) + " mcu:stark_cable");
		command("setblock " + at(at.offset(-LineCells.REACH - 2, 0, 1)) + " mcu:arc_generator[facing=south,reactor=3]");
		check("a generator feeds it by a cable", until(400, () -> line(line -> line.power().getAmount()) >= 40 * StarkPower.LINE_RATE));

		// It is somebody's.
		halfway(suit);
		String owner = l();
		sp.getServer().runOnServer(s -> Doll.join(s));
		Outcome[] others = sp.getServer().computeOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME);
			doll.teleportTo(at.getX() + 0.5, y, at.getZ() + 4.5);
			return new Outcome[] {there(s.overworld()).stop(doll).outcome(), there(s.overworld()).order(doll, suit.id()).outcome()};
		});
		check("somebody else may neither stop it nor order", others[0] == Outcome.NOT_ALLOWED && others[1] == Outcome.NOT_ALLOWED && line(line -> line.sequence().phase() == Phase.MAKING));
		check("it says whose it is: " + words("theirs", owner), sp.getServer().computeOnServer(s -> there(s.overworld()).order(s.getPlayerList().getPlayerByName(Doll.NAME), suit.id()).words().getString()).equals(words("theirs", owner)));
		ends();
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME);
			BlockPos stand = at.offset(LineCells.REACH, 1, 1);
			s.overworld().getBlockState(stand).useWithoutItem(s.overworld(), doll, new BlockHitResult(Vec3.atCenterOf(stand).add(0, 0, 0.5), Direction.SOUTH, stand, false));
		});
		check("nor take the suit", pieces() == SUIT);
		counted("somebody else");
		sp.getServer().runOnServer(s -> Doll.with(s, s.getPlayerList()::remove));
		clean();
	}

	// ------------------------------------------------------------------------------------------------ JARVIS

	private <T> T base(Function<JarvisServerBlockEntity, T> what) {
		return level(l -> l.getBlockEntity(new BlockPos(58, y, 3)) instanceof JarvisServerBlockEntity base ? what.apply(base) : null);
	}

	/** Not faster than a mouth would, or the base makes them wait. */
	private void ask(String sentence, String... parts) {
		long since = level(ServerLevel::getGameTime);
		until(60, () -> level(ServerLevel::getGameTime) - since >= 10);
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
		hears("\"" + sentence + "\"", parts);
	}

	private void hears(String what, String... parts) {
		String[] said = {null};
		until(400, () -> {
			String now = ctx.computeOnClient(mc -> AssistantHud.last());
			if (now != null) said[0] = now;
			return now != null && List.of(parts).stream().allMatch(now::contains);
		});
		check(what + ": " + said[0], said[0] != null && List.of(parts).stream().allMatch(said[0]::contains));
	}

	private void jarvis() {
		SuitDefinition suit = Phase2Suits.MARK_43;
		ready();
		String name = level(l -> Suits.name(suit.id()).getString());
		server(p -> {
			for (int x = 58; x <= 61; x++) p.level().setBlockAndUpdate(new BlockPos(x, y, 1), StarkBlocks.CABLE.defaultBlockState());
			p.level().setBlockAndUpdate(new BlockPos(58, y, 2), StarkBlocks.CABLE.defaultBlockState());
			BlockState state = StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(JarvisServerBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(new BlockPos(58, y, 3), state);
			state.getBlock().setPlacedBy(p.level(), new BlockPos(58, y, 3), state, p, ItemStack.EMPTY);
		});
		command("setblock 57 " + y + " 1 mcu:arc_generator[facing=south,reactor=3]");
		check("a base on the same cables", until(600, () -> base(JarvisServerBlockEntity::state) == ServerState.ON));
		check("it knows the line, by its heart: " + base(JarvisServerBlockEntity::devices), until(100, () -> base(b -> b.devices().size() == 1 && b.devices().getFirst().kind() == DeviceKind.LINE && b.devices().getFirst().pos().equals(at))));
		check("and hears them", until(100, () -> ctx.computeOnClient(mc -> JarvisBase.hearing() != null)));
		ask("how far is the production?", "idle");
		ask("make a suit", "Which suit");
		ask("make the mark 43", name, "Diamond", "Red Dye");
		check("nothing begins", line(line -> !line.sequence().isRunning()));
		ask("make the mark 85", "cannot make this one");
		fill(chest, suit, SuitPiece.values());
		count(suit);
		ask("make the mark 43", name, "production begins", "80 seconds");
		check("it begins", line(line -> line.sequence().phase() == Phase.MAKING));
		ask("make the mark 3", "already making");
		at(1);
		check("the base reads it: " + base(b -> b.read(at)), base(b -> b.read(at).measure(Probes.MAKING).value() >= 25 && b.read(at).measure(Probes.SUIT).words().getString().equals(name)));
		ask("how far is the production?", name, "% complete");
		ask("stop the production", name, "stopped");
		check("it stops", rests() && pieces() == 1);
		counted("stopped by JARVIS");
		take(false);
		fill(chest, suit, SuitPiece.BOOTS);
		count(suit);

		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		String french = until(100, () -> !Suits.name(suit.id()).getString().isEmpty()) ? "la fabrication commence" : "";
		ask("Jarvis, fabrique la Mark 43", french);
		at(2);
		ask("où en est la fabrication ?", "fabrication à");
		// Somebody helps themselves in the chest while the torso is made.
		level(l -> {
			Container box = (Container) l.getBlockEntity(chest);
			for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).is(Items.DIAMOND_HELMET)) box.setItem(i, ItemStack.EMPTY);
			return 0;
		});
		worth = null;
		ctx.runOnClient(mc -> AssistantHud.last());
		until(100, () -> {
			hurry();
			return line(line -> line.held() == Held.PARTS);
		});
		hears("it says by itself that something is missing", "Il manque");
		check("the base knows it: " + base(b -> b.read(at).troubles()), base(b -> b.read(at).troubles().contains(JarvisAlert.LINE_LACKS)));
		level(l -> {
			put(l, chest, new ItemStack(Items.DIAMOND_HELMET));
			return 0;
		});
		check("it goes on", until(60, () -> line(line -> line.held() == Held.NO)));
		ctx.runOnClient(mc -> AssistantHud.last());
		check("to the end", ends() && line(ProductionLineBlockEntity::hasAll));
		hears("it says by itself that it is done", "terminée");
		ctx.runOnClient(mc -> ModLanguage.choose("en_us"));
		ask("how far is the production?", "finished");
		welcomed(suit);
		level(l -> l.removeBlock(at, false));
		check("gone with the line", until(100, () -> base(b -> b.devices().isEmpty())));
		ask("make the mark 43", "no production line");
		command("setblock 58 " + y + " 3 minecraft:air");
		clean();
	}

	/** Whoever may command a base of theirs may use the line too. Somebody else's base opens nothing, even if it has them on its list. */
	private void welcomed(SuitDefinition suit) {
		String l = l();
		sp.getServer().runOnServer(s -> Doll.join(s));
		Function<Boolean, Outcome> asks = listed -> sp.getServer().computeOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME), tony = s.getPlayerList().getPlayers().stream().filter(p -> p != doll).findFirst().orElseThrow();
			doll.teleportTo(at.getX() + 0.5, y, at.getZ() + 4.5);
			JarvisServerBlockEntity base = (JarvisServerBlockEntity) s.overworld().getBlockEntity(new BlockPos(58, y, 3));
			if (listed) base.invite(tony, Doll.NAME);
			return there(s.overworld()).order(doll, suit.id()).outcome();
		});
		check("somebody the base does not know", asks.apply(false) == Outcome.NOT_ALLOWED);
		check("somebody it lets command: the stand is only taken", asks.apply(true) == Outcome.TAKEN);
		Outcome theirs = sp.getServer().computeOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME), tony = s.getPlayerList().getPlayers().stream().filter(p -> p != doll).findFirst().orElseThrow();
			BlockPos pos = new BlockPos(58, y, 3);
			BlockState state = s.overworld().getBlockState(pos);
			state.getBlock().setPlacedBy(s.overworld(), pos, state, doll, ItemStack.EMPTY); // it is the doll's now
			JarvisServerBlockEntity base = (JarvisServerBlockEntity) s.overworld().getBlockEntity(pos);
			base.invite(doll, tony.getPlainTextName());
			return there(s.overworld()).order(doll, suit.id()).outcome();
		});
		check("a base of their own with the owner on its list opens nothing", base(base -> base.ownerName().equals(Doll.NAME) && base.friends().stream().anyMatch(friend -> friend.name().equals(l))) && theirs == Outcome.NOT_ALLOWED);
		server(p -> {
			BlockPos pos = new BlockPos(58, y, 3);
			BlockState state = p.level().getBlockState(pos);
			state.getBlock().setPlacedBy(p.level(), pos, state, p, ItemStack.EMPTY);
		});
		sp.getServer().runOnServer(s -> Doll.with(s, s.getPlayerList()::remove));
	}

	// ------------------------------------------------------------------------------------------------ its screen

	private void closed() {
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() != null) mc.setScreenAndShow(null);
		});
	}

	private <T> T screen(Function<LineScreen, T> what) {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof LineScreen screen ? what.apply(screen) : null);
	}

	private double[] spot(String text) {
		return screen(screen -> screen.children().stream().filter(one -> one instanceof AbstractWidget widget && widget.getMessage().getString().equals(text)).map(one -> (AbstractWidget) one)
				.map(one -> new double[] {one.getX() + one.getWidth() / 2.0, one.getY() + one.getHeight() / 2.0}).findFirst().orElse(null));
	}

	private void press(String text) {
		double[] spot = spot(text);
		check("there is \"" + text + "\"", spot != null);
		if (spot == null) return;
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(spot[0] * scale, spot[1] * scale);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
	}

	/** As they do it: they look at it and use it. */
	private void open() {
		hold(ItemStack.EMPTY);
		stand(at.getX() - 0.5, at.getZ() + 4.2, 180, 15);
		until(20, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().isEmpty() && mc.hitResult instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).is(StarkBlocks.LINE)));
		tap(Keys.USE, 1);
		check("its screen opens", until(40, () -> screen(screen -> true) != null));
	}

	private void screen() {
		SuitDefinition suit = Phase2Suits.MARK_43;
		String name = level(l -> Suits.name(suit.id()).getString());
		ready();
		ctx.getInput().resizeWindow(1280, 960);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		open();
		check("all it makes: " + screen(screen -> screen.view().suits()), screen(screen -> screen.view().suits().equals(MARKS)));
		shot("line_screen_empty");
		ctx.getInput().setCursorPos(1, 1);
		ctx.waitTicks(1);
		for (int i = 0; i < 12 && !shown(name); i++) wheel(-1);
		press(name);
		check("the " + suit.id() + " is shown, and what it takes", until(40, () -> screen(screen -> screen.chosen().equals(suit.id()) && screen.view().suit().equals(suit.id()) && !screen.view().rows().isEmpty())));
		check("all of it is missing", screen(screen -> screen.view().rows().stream().allMatch(row -> row.has() == 0)));
		press("Make");
		check("the answer is in words: " + screen(screen -> screen.said() == null ? "" : screen.said().getString()), until(40, () -> screen(screen -> screen.said() != null && screen.said().getString().startsWith("Missing: "))));
		check("nothing begins", line(line -> !line.sequence().isRunning()));
		fill(chest, suit, SuitPiece.LEGS, SuitPiece.HELMET);
		check("it sees what is put in the chest", until(60, () -> screen(screen -> screen.view().rows().stream().anyMatch(row -> row.has() > 0))));
		until(80, () -> screen(screen -> screen.said() == null));
		shot("line_screen_lacks");
		fill(chest, suit, SuitPiece.BOOTS, SuitPiece.CHEST);
		check("there is enough of all", until(60, () -> screen(screen -> screen.view().rows().stream().allMatch(row -> row.has() >= row.needs()))));
		shot("line_screen_ready");
		press("Make");
		check("it begins", until(40, () -> line(line -> line.sequence().phase() == Phase.MAKING)) && until(20, () -> spot("Stop") != null));
		at(2);
		until(60, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof ProductionLineBlockEntity line && !line.piece(SuitPiece.LEGS).isEmpty() && line.sequence().ticks() > 40));
		check("only what is still to be taken is asked for", until(40, () -> screen(screen -> screen.view().rows().stream().mapToInt(row -> row.needs()).sum()) == level(l -> made(l, suit, SuitPiece.HELMET).size())));
		shot("line_screen_makes");
		level(l -> {
			there(l).power().amount = 0;
			return 0;
		});
		until(20, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof ProductionLineBlockEntity line && line.held() == Held.CURRENT));
		ctx.waitTicks(2);
		shot("line_screen_no_current");
		level(l -> {
			TestPower.fill(l, at);
			return 0;
		});
		press("Stop");
		check("stopped", until(40, () -> line(line -> line.sequence().phase() != Phase.MAKING)));
		until(10, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof ProductionLineBlockEntity line && line.sequence().phase() == Phase.RETREATING));
		shot("line_screen_stopped");
		closed();
		open();
		check("the one that was looked at last is still chosen", screen(screen -> screen.chosen().equals(suit.id())));
		check("and in sight", until(20, () -> shown(name)));
		press("Make");
		check("the stand is not free: " + words("taken"), until(40, () -> screen(screen -> screen.said() != null && screen.said().getString().equals(words("taken")))));
		command("tp @a[name=!" + Doll.NAME + "] " + (at.getX() + 30) + " " + y + " 40");
		check("it closes behind whoever goes away", until(100, () -> screen(screen -> true) == null));

		// The same in French, where names are longer.
		ready();
		fill(chest, suit, SuitPiece.values());
		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		ctx.runOnClient(mc -> {
			mc.getLanguageManager().setSelected("fr_fr");
			mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
		});
		open();
		until(40, () -> screen(screen -> screen.view().rows().stream().allMatch(row -> row.has() >= row.needs())));
		shot("line_screen_french");
		// A name that is cut is whole under the mouse.
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		double[] ingot = screen(screen -> new double[] {(screen.width + LineScreen.WIDTH) / 2.0 - 70, Math.max(2, (screen.height - LineScreen.HEIGHT) / 2) + 50.0});
		ctx.getInput().setCursorPos(ingot[0] * scale, ingot[1] * scale);
		ctx.waitTicks(3);
		shot("line_screen_whole_name");
		press("Fabriquer");
		check("fabriquer", until(40, () -> line(line -> line.sequence().phase() == Phase.MAKING)));
		until(60, () -> line(line -> line.sequence().ticks()) > 20);
		shot("line_screen_french_makes");
		ctx.runOnClient(mc -> {
			ModLanguage.choose("en_us");
			mc.getLanguageManager().setSelected("en_us");
			mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
		});
		closed();
		ctx.getInput().resizeWindow(854, 480);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(0);
			mc.resizeGui();
		});
		clean();
	}

	private void wheel(int notches) {
		double[] first = screen(screen -> new double[] {(screen.width - LineScreen.WIDTH) / 2.0 + 30, screen.height / 2.0});
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(first[0] * scale, first[1] * scale);
		ctx.getInput().scroll(notches);
		ctx.waitTicks(12);
	}

	/** In the part of the list that is seen. */
	private boolean shown(String text) {
		double[] spot = spot(text);
		if (spot == null) return false;
		double top = screen(screen -> Math.max(2, (screen.height - LineScreen.HEIGHT) / 2) + 32.0);
		return spot[1] > top + 4 && spot[1] < top + 154;
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/** From in front of it. @param along towards its press; far, from between its two rows; look: what is looked at, along and up */
	private void camera(double along, double up, double far, double lookAlong, double lookUp, int fov) {
		cut();
		double x = at.getX() + 0.5 - along, z = at.getZ() + 1 + far, dx = at.getX() + 0.5 - lookAlong - x, dz = at.getZ() + 1 - z;
		double yaw = Math.toDegrees(Math.atan2(-dx, dz)), pitch = Math.toDegrees(Math.atan2(up - lookUp, Math.hypot(dx, dz)));
		command("summon minecraft:armor_stand " + x + " " + (y + up) + " " + z + " {Marker:1b,Invisible:1b,NoGravity:1b,Tags:[\"eye\"],Rotation:[" + yaw + "f," + pitch + "f]}");
		until(40, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.ARMOR_STAND && e.isInvisible()) mc.setCameraEntity(e);
			return mc.getCameraEntity() != mc.player;
		}));
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(fov);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(12); // the lens takes its time
	}

	private void cut() {
		ctx.runOnClient(mc -> {
			mc.setCameraEntity(mc.player);
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		command("kill @e[tag=eye]");
		until(60, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.ARMOR_STAND && e.isInvisible()) return false;
			return true;
		}));
	}

	private void workshop(SuitDefinition suit) {
		ready();
		command("fill 52 " + (y - 1) + " -10 76 " + (y - 1) + " 12 minecraft:light_gray_concrete");
		command("fill 52 " + y + " -4 76 " + (y + 4) + " -4 minecraft:gray_concrete");
		command("setblock " + at(chest) + " minecraft:barrel");
		command("setblock " + at(at.offset(-LineCells.REACH - 1, 0, 0)) + " minecraft:barrel");
		fill(chest, suit, SuitPiece.values());
		command("gamemode spectator @a");
		command("tp @a 64 " + (y + 1) + " 11");
	}

	/** At that tick of that piece, the ones before it on the stand. */
	private void moment(int pieces, float ticks) {
		until(2000, () -> {
			boolean now = line(line -> line.sequence().piece().ordinal() == pieces);
			if (!now) hurry();
			return now && line(line -> line.sequence().begun() && line.sequence().ticks() >= ticks);
		});
	}

	private void look() {
		SuitDefinition suit = Phase2Suits.MARK_43;
		workshop(suit);
		camera(0.6, 1.9, 4.6, 0, 1.15, 60);
		shot("a0_rest");
		order(suit);
		for (int t : new int[] {40, 85, 130, 185, 240, 284, 291, 297, 320, 345, 365}) {
			moment(0, t);
			shot("b_boots_" + (100 + t));
		}
		camera(1.2, 1.7, 2.6, 0.7, 1.2, 60);
		for (int t : new int[] {50, 150, 220, 284, 288, 292, 296, 300, 330}) {
			moment(2, t);
			shot("c_torso_" + (100 + t));
		}
		moment(3, 200);
		shot("c_helmet_200");
		check("the " + suit.id() + " stands there", ends() && line(ProductionLineBlockEntity::hasAll));
		camera(-1.6, 1.6, 2.8, -1.5, 1.1, 60);
		shot("d_done");
		command("time set midnight");
		camera(0.6, 1.9, 4.6, 0, 1.15, 60);
		shot("d_night");
		command("time set noon");
		for (SuitDefinition other : List.of(Phase2Suits.HULKBUSTER, Phase1Suits.MARK_VII)) {
			workshop(other);
			camera(1.2, 1.9, 3.6, 0.2, 1.2, 60);
			order(other);
			for (int t : new int[] {200, 291}) {
				moment(2, t);
				shot("e_" + other.id() + "_" + (100 + t));
			}
			check("the " + other.id() + " stands there", ends() && line(ProductionLineBlockEntity::hasAll));
			shot("e_" + other.id() + "_done");
		}
		cut();
		clean();
		command("gamemode survival @a");
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarkBlocks.LINE));
			p.getInventory().setItem(3, new ItemStack(StarkBlocks.PLATFORM));
		});
		ctx.waitTicks(20);
		shot("f_in_hand");
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			clean();
			level(l -> {
				ProductionLineItem.set(l, at, facing, null);
				return 0;
			});
			stand(at.getX() + 0.5 + facing.getStepX() * 5, at.getZ() + 0.5 + facing.getStepZ() * 5, facing.getOpposite().toYRot(), 15);
			ctx.waitTicks(10);
			shot("g_" + facing);
		}
	}

	private void films() {
		SuitDefinition suit = Phase2Suits.MARK_43;
		workshop(suit);
		order(suit);
		moment(2, 1);
		camera(1.0, 1.9, 4.0, 0, 1.15, 60);
		level(l -> {
			TestPower.fill(l, at);
			there(l).sequence().restore(Phase.MAKING, SuitPiece.CHEST, 1, true);
			return 0;
		});
		ctx.waitTicks(3);
		Film film = Film.start(ctx, "line_torso");
		film.until(LineSequence.TICKS + 20, () -> pieces() == 3).roll(20).stop();
		check("the torso is filmed", pieces() == 3);
		level(l -> {
			TestPower.fill(l, at); // the torso took all of it
			return 0;
		});
		check("the helmet is begun", until(200, () -> line(line -> line.sequence().piece() == SuitPiece.HELMET && !line.inside().isEmpty())));
		level(l -> {
			TestPower.fill(l, at);
			there(l).sequence().restore(Phase.MAKING, SuitPiece.HELMET, (int) LineRig.DRAWN + 210, true);
			return 0;
		});
		camera(0.4, 1.8, 2.7, 0.1, 1.2, 60);
		film = Film.start(ctx, "line_helmet");
		film.until(LineSequence.TICKS, () -> pieces() == SUIT).roll(30).stop();
		check("and the end of the helmet", pieces() == SUIT);
		cut();
		clean();
	}

	// ------------------------------------------------------------------------------------------------ the game stops

	private void beforeStopping() {
		halfway(Phase2Suits.MARK_43);
		until(400, () -> line(line -> line.sequence().ticks()) >= 100);
		counted("before stopping");
	}

	private void afterStopping() {
		SuitDefinition suit = Phase2Suits.MARK_43;
		heart = at;
		sp.getConnection().waitForChunksRender();
		int before = most;
		count(suit);
		check("the game stopped halfway and started again: worth " + least, least == before && fewest == 1);
		check("it is still at the torso: " + line(line -> line.sequence().ticks()), pieces() == 2 && line(line -> line.sequence().phase() == Phase.MAKING && line.sequence().piece() == SuitPiece.CHEST && line.sequence().begun() && line.sequence().ticks() >= 100));
		check("and theirs", l().equals(line(ProductionLineBlockEntity::ownerName)));
		check("the other side sees where it is", until(40, () -> ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof ProductionLineBlockEntity line && line.sequence().isRunning() && !line.piece(SuitPiece.LEGS).isEmpty())));
		check("it makes the rest", ends() && line(ProductionLineBlockEntity::hasAll));
		counted("since");
		take(false);
		check("and gives it", carried() == SUIT);

		// Both chunks of a line go away while it works, then come back.
		clean();
		int edge = 43 * 16;
		heart = new BlockPos(edge, y, 8);
		command("tp @a " + edge + " " + (y + 2) + " 14 180 20");
		sp.getConnection().waitForChunksRender();
		BlockPos box = heart.north();
		server(p -> {
			for (BlockPos pos : BlockPos.betweenClosed(heart.offset(-4, -1, -3), heart.offset(4, -1, 7))) p.level().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
			for (BlockPos pos : BlockPos.betweenClosed(heart.offset(-4, 0, -3), heart.offset(4, 4, 7))) p.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			ProductionLineItem.set(p.level(), heart, FRONT, p);
			TestPower.fill(p.level(), heart);
			p.level().setBlockAndUpdate(box, Blocks.BARREL.defaultBlockState());
			p.getInventory().clearContent();
		});
		fill(box, suit, SuitPiece.values());
		count(suit);
		int whole = least;
		check("on the edge of a chunk", order(suit) == Outcome.DONE && until(100, () -> line(line -> line.sequence().ticks()) > 20));
		int[] ticks = {0};
		worth = null;
		command("tp @a 64 " + y + " 4.5");
		check("nobody is near: it is put away", until(1200, () -> level(l -> l.getChunkSource().getChunkNow(edge >> 4, 0) == null && l.getChunkSource().getChunkNow((edge >> 4) - 1, 0) == null)));
		command("tp @a " + edge + " " + (y + 2) + " 14 180 20");
		sp.getConnection().waitForChunksRender();
		check("it is there", until(200, () -> line(line -> true) != null));
		ticks[0] = line(line -> line.sequence().ticks());
		count(suit);
		check("all of it: worth " + least + " of " + whole + ", at tick " + ticks[0], least == whole);
		check("and it goes on", until(40, () -> line(line -> line.sequence().ticks()) > ticks[0]));
		counted("away for a while");

		// Broken while its heart is not loaded: 40 to 42 are kept by a ticket on the first one, the heart is in the next.
		worth = null;
		command("forceload add " + (40 * 16) + " 0 " + (40 * 16) + " 15");
		command("tp @a 64 " + y + " 4.5");
		check("half of it is not loaded any more", until(1200, () -> level(l -> l.getChunkSource().getChunkNow(edge >> 4, 0) == null && l.getChunkSource().getChunkNow((edge >> 4) - 1, 0) != null)));
		level(l -> l.destroyBlock(heart.west(), true));
		command("tp @a " + edge + " " + (y + 2) + " 14 180 20");
		sp.getConnection().waitForChunksRender();
		check("all of it goes", until(200, () -> level(l -> {
			for (BlockPos pos : BlockPos.betweenClosed(heart.offset(-4, 0, -3), heart.offset(4, 4, 4))) if (l.getBlockState(pos).is(StarkBlocks.LINE)) return false;
			return true;
		})));
		until(40, () -> level(l -> sum(l, heart, suit)) == whole);
		count(suit);
		check("and all is given back: worth " + least + " of " + whole + ", " + fewest + " line", least == whole && fewest == 1);
		command("forceload remove all");
	}
}
