package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.Order;
import com.mcumod.assistant.Orders;
import com.mcumod.assistant.Suits;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.JarvisBase;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.render.SuitPlates;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.PlatformCells;
import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PlatformSequence;
import com.mcumod.core.suit.PlatformSequence.Phase;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.Phase1SuitRules;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.UnderSuit;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.platform.FloorItem;
import com.mcumod.phases.stark.platform.FloorPlan;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

/**
 * The suit-up platform: the floor it takes and gives back, the suit it puts on, and all that can happen meanwhile. The pieces of armour and
 * the platforms are counted at the end of every tick of the server, and a piece must be worn exactly when its last plate has shut.
 */
final class PlatformScenes extends HeroScenes {

	private static final int SUIT = SuitPiece.values().length;
	/** Of every kind that something could go wrong with: turned, upside down, under water, that falls, that explodes, that reacts to a signal. */
	private static final List<BlockState> FLOOR = List.of(Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
			Blocks.SMOOTH_STONE.defaultBlockState(), Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN), Blocks.REDSTONE_LAMP.defaultBlockState(),
			Blocks.TNT.defaultBlockState(), Blocks.GLASS.defaultBlockState(), Blocks.SAND.defaultBlockState(), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP).setValue(BlockStateProperties.WATERLOGGED, true),
			Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, Direction.WEST), Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z),
			Blocks.NOTE_BLOCK.defaultBlockState().setValue(BlockStateProperties.NOTEBLOCK_INSTRUMENT, NoteBlockInstrument.BASEDRUM), Blocks.GRAVEL.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(),
			Blocks.SLIME_BLOCK.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), Blocks.TARGET.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(), Blocks.DIRT_PATH.defaultBlockState(),
			Blocks.BOOKSHELF.defaultBlockState(), Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), Blocks.STONE.defaultBlockState());

	private static volatile List<BlockPos> places = List.of();
	private static volatile int least, most, fewest, highest;
	private static volatile BlockPos watched;
	/** Charging stations whose pieces count too. */
	private static volatile List<BlockPos> racks = List.of();
	private static volatile double[] deepest = {};
	private static String odd = "", early = "";
	private static boolean counting;

	/** In the corners of four chunks, and one next to it. */
	private final BlockPos near, next;

	private PlatformScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		near = new BlockPos(64, y - 1, 0);
		next = near.east(PlatformCells.SIDE);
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
			PlatformScenes scenes = new PlatformScenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("rules")) {
				scenes.floor();
				scenes.suit();
				scenes.troubles();
				scenes.unloaded();
			}
			if (part.isEmpty() || part.equals("hand")) scenes.hand();
			if (part.isEmpty() || part.equals("gantry")) scenes.gantry();
			if (part.isEmpty() || part.equals("jarvis")) scenes.jarvis();
			if (part.isEmpty() || part.equals("stations")) scenes.stations();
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
			PlatformScenes scenes = new PlatformScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ at the end of every tick

	private static void look(ServerLevel level) {
		int pieces = pieces(level), platforms = platforms(level);
		if (pieces < least || pieces > most || platforms < fewest || platforms > highest) odd = pieces + " pieces and " + platforms + " platforms at " + level.getGameTime();
		least = Math.min(least, pieces);
		most = Math.max(most, pieces);
		fewest = Math.min(fewest, platforms);
		highest = Math.max(highest, platforms);
		if (watched == null || !(there(level, watched) instanceof SuitPlatformBlockEntity platform)) return;
		for (int i = 0; i < deepest.length; i++) {
			int corner = i;
			level.getEntities(EntityTypes.ARMOR_STAND, e -> e.entityTags().contains("corner" + corner)).forEach(e -> deepest[corner] = Math.min(deepest[corner], e.getY()));
		}
		PlatformSequence sequence = platform.sequence();
		if (!sequence.isRunning() || sequence.phase() == Phase.RETREATING || !(platform.wearer() instanceof ServerPlayer wearer)) return;
		float beat = sequence.beat(0f);
		for (SuitPiece piece : SuitPiece.values()) {
			boolean on = !worn(wearer, piece).isEmpty(), shut = sequence.phase() == Phase.ASSEMBLING ? beat >= PlatformRig.worn(piece) : beat > PlatformRig.worn(piece);
			if (on != shut) early = piece + (on ? " worn" : " not worn") + " at beat " + beat;
		}
	}

	private static SuitPlatformBlockEntity there(ServerLevel level, BlockPos at) {
		return level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null && level.getBlockEntity(at) instanceof SuitPlatformBlockEntity platform ? platform : null;
	}

	private static ItemStack worn(ServerPlayer player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
	}

	private static int pieces(ServerLevel level) {
		int n = in(level, stack -> stack.getItem() instanceof MarkSuitPieceItem);
		for (BlockPos at : places) if (there(level, at) instanceof SuitPlatformBlockEntity platform) for (SuitPiece piece : SuitPiece.values()) if (!platform.piece(piece).isEmpty()) n++;
		for (BlockPos at : racks) if (station(level, at) instanceof SuitStationBlockEntity station) for (SuitPiece piece : SuitPiece.values()) if (!station.piece(piece).isEmpty()) n++;
		return n;
	}

	private static int platforms(ServerLevel level) {
		int n = in(level, stack -> stack.is(StarkBlocks.PLATFORM.asItem()));
		for (BlockPos at : places) if (there(level, at) != null) n++;
		return n;
	}

	private static int in(ServerLevel level, java.util.function.Predicate<ItemStack> kind) {
		int n = 0;
		for (ServerPlayer p : level.players()) for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (kind.test(p.getInventory().getItem(i))) n += p.getInventory().getItem(i).getCount();
		for (ItemEntity item : level.getEntities(EntityTypes.ITEM, e -> !e.isRemoved())) if (kind.test(item.getItem())) n += item.getItem().getCount();
		return n;
	}

	private void count() {
		level(l -> {
			least = most = pieces(l);
			fewest = highest = platforms(l);
			early = odd = "";
			return 0;
		});
	}

	private void counted(String what, int pieces, int platforms) {
		check(what + ": " + pieces + " pieces and " + platforms + " platform(s) at every tick (" + least + " to " + most + ", " + fewest + " to " + highest + ") " + odd,
				least == pieces && most == pieces && fewest == platforms && highest == platforms);
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "immediate_respawn true", "random_tick_speed 0", "show_advancement_messages false", "send_command_feedback false")) command("gamerule " + rule);
		command("time set noon");
		command("gamemode survival @a");
		places = List.of(near, next);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		clean();
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T platform(BlockPos at, Function<SuitPlatformBlockEntity, T> what) {
		return level(l -> what.apply((SuitPlatformBlockEntity) l.getBlockEntity(at)));
	}

	/** An iron man with nothing on nor in the hands, on a new floor that is ready for a platform. */
	private void clean() {
		watched = null;
		level(l -> {
			for (BlockPos at : places) if (there(l, at) != null) l.removeBlock(at, false);
			return 0;
		});
		command("kill @e[type=!minecraft:player]");
		command("fill 56 " + (y - 3) + " -10 74 " + (y - 1) + " 10 minecraft:stone");
		command("fill 56 " + y + " -10 74 " + (y + 4) + " 10 minecraft:air");
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			p.getInventory().clearContent();
			lay(p.level(), near);
			lay(p.level(), next);
		});
		stand(near.getX() + 0.5, near.getZ() + 6.5, 180, 30);
	}

	private static BlockPos cell(BlockPos middle, int i) {
		return middle.offset(PlatformCells.x(i), 0, PlatformCells.z(i));
	}

	private static void lay(ServerLevel level, BlockPos middle) {
		for (int i = 0; i < PlatformCells.COUNT; i++) level.setBlock(cell(middle, i), FLOOR.get(i), 2 | 16);
	}

	/** Blocks of the floor that are not as they were, but those. */
	private String changed(BlockPos middle, Integer... but) {
		return level(l -> {
			List<String> wrong = new ArrayList<>();
			for (int i = 0; i < PlatformCells.COUNT; i++) {
				BlockState now = l.getBlockState(cell(middle, i));
				if (!List.of(but).contains(i) && now != FLOOR.get(i)) wrong.add(i + ": " + now);
			}
			return String.join(", ", wrong);
		});
	}

	private void back(String what, BlockPos middle, Integer... but) {
		until(20, () -> changed(middle, but).isEmpty()); // an observer sees that something has changed, and says so for two ticks
		String wrong = changed(middle, but);
		check(what + ": the floor is as it was " + wrong, wrong.isEmpty());
	}

	private void stand(double x, double z, float yaw, float pitch) {
		command("tp @a[name=!" + Doll.NAME + "] " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		sp.getConnection().waitForChunksRender();
		ctx.waitTicks(4);
	}

	private void inTheMiddle(BlockPos at) {
		stand(at.getX() + 0.5, at.getZ() + 0.5, 180, 90);
	}

	private void hold(ItemStack with, Consumer<ServerPlayer> then) {
		ctx.runOnClient(mc -> mc.gui.hud.setOverlayMessage(Component.empty(), false));
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, with);
			then.accept(p);
		});
	}

	/** Puts one down there, as a player does. */
	private void place(BlockPos on) {
		hold(new ItemStack(StarkBlocks.PLATFORM), p -> p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false))));
	}

	private void use(BlockPos at, ItemStack with, boolean crouching) {
		hold(with, p -> {
			p.setShiftKeyDown(crouching);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
			BlockState state = p.level().getBlockState(at);
			if (with.isEmpty() || !state.useItemOn(with, p.level(), p, InteractionHand.MAIN_HAND, hit).consumesAction()) state.useWithoutItem(p.level(), p, hit);
			p.setShiftKeyDown(false);
		});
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

	private void told(String what, String key, Object... with) {
		String text = Component.translatable("message.mcu." + key, with).getString();
		check(what + ": \"" + text + "\"", !text.startsWith("message.") && until(20, () -> overlay().equals(text)));
	}

	private static ItemStack stack(SuitDefinition suit, SuitPiece piece) {
		ItemStack stack = new ItemStack(Phase1Items.piece(suit, piece));
		stack.setDamageValue(20 + piece.ordinal());
		return stack;
	}

	private boolean wears(SuitDefinition suit, SuitPiece... pieces) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (List.of(pieces).contains(piece) ? !ItemStack.matches(bare(worn(p, piece)), stack(suit, piece)) : !worn(p, piece).isEmpty()) return false;
			return true;
		});
	}

	/** Without what the suit writes on its pieces while it is worn. */
	private static ItemStack bare(ItemStack stack) {
		ItemStack bare = new ItemStack(stack.getItem());
		bare.setDamageValue(stack.getDamageValue());
		return bare;
	}

	private boolean has(BlockPos at, SuitDefinition suit, SuitPiece... pieces) {
		return platform(at, platform -> {
			for (SuitPiece piece : SuitPiece.values()) if (List.of(pieces).contains(piece) ? !ItemStack.matches(bare(platform.piece(piece)), stack(suit, piece)) : !platform.piece(piece).isEmpty()) return false;
			return true;
		});
	}

	private void ready(BlockPos at, SuitDefinition suit, SuitPiece... pieces) {
		level(l -> {
			if (there(l, at) == null) FloorItem.set(FloorPlan.PLATFORM, l, at, Direction.SOUTH);
			for (SuitPiece piece : pieces) if (!there(l, at).hang(stack(suit, piece))) McuMod.LOGGER.error("[check] FAIL a piece was refused");
			TestPower.fill(l, at);
			return 0;
		});
		count();
	}

	private boolean runs(BlockPos at) {
		return level(l -> there(l, at) != null && there(l, at).sequence().isRunning());
	}

	private boolean rests(BlockPos at) {
		return until(400, () -> !runs(at));
	}

	/** As they do it: they look down, for the platform has turned their eyes to the entrance, and use what is under their feet. */
	private void press() {
		ctx.runOnClient(mc -> mc.player.setXRot(90f));
		ctx.waitTicks(2);
		tap(Keys.USE, 1);
	}

	// ------------------------------------------------------------------------------------------------ the floor

	private void floor() {
		count();
		stand(near.getX() + 0.5, near.getZ() + 4.5, 180, 30);
		refused("a hole", Blocks.AIR.defaultBlockState(), "platform.missing", where(6));
		refused("water", Blocks.WATER.defaultBlockState(), "platform.missing", where(6));
		refused("the lower half of a step", Blocks.STONE_SLAB.defaultBlockState(), "platform.missing", where(6));
		refused("a chest", Blocks.CHEST.defaultBlockState(), "platform.holds", Blocks.CHEST.getName(), where(6));
		refused("a barrel", Blocks.BARREL.defaultBlockState(), "platform.holds", Blocks.BARREL.getName(), where(6));
		refused("bedrock", Blocks.BEDROCK.defaultBlockState(), "platform.unbreakable", Blocks.BEDROCK.getName(), where(6));

		command("setblock " + at(cell(near, 0).above()) + " minecraft:torch");
		command("setblock " + at(cell(near, 13).above()) + " minecraft:red_carpet");
		command("setblock " + at(cell(near, 12).above()) + " minecraft:short_grass");
		count();
		place(near.above()); // through the grass
		check("it is in the floor, out of the hand", platformIs(near, Direction.SOUTH) && test(p -> p.getMainHandItem().isEmpty()));
		ctx.waitTicks(3);
		check("what stood on that floor still does", level(l -> l.getBlockState(cell(near, 0).above()).is(Blocks.TORCH) && l.getBlockState(cell(near, 13).above()).is(Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.RED))));
		check("it remembers the floor", platform(near, platform -> java.util.stream.IntStream.range(0, PlatformCells.COUNT).allMatch(i -> platform.before(i) == FLOOR.get(i))));
		check("one walks on it", level(l -> java.util.stream.IntStream.range(0, PlatformCells.COUNT).allMatch(i -> l.getBlockState(cell(near, i)).isCollisionShapeFullBlock(l, cell(near, i)))));
		check("the client sees it", until(40, () -> ctx.computeOnClient(mc -> SuitPlatformBlock.of(mc.level, cell(near, 24)) != null)));
		place(near.east(4));
		told("not one into the other", "platform.taken");
		server(p -> p.getInventory().clearContent());
		check("current comes in by any of its blocks, but not by the top", level(l -> {
			for (int i = 0; i < PlatformCells.COUNT; i++) for (Direction side : Direction.values())
				if ((EnergyStorage.SIDED.find(l, cell(near, i), side) == platform(l).power()) == (side == Direction.UP)) return false;
			return true;
		}));
		stand(near.getX() + 0.5, near.getZ() + 4.5, 90, 30);
		place(next);
		check("one next to the other, looking at whoever puts it down", platformIs(near, Direction.SOUTH) && platformIs(next, Direction.EAST));
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			level(l -> l.removeBlock(cell(next, 7), false));
			back("taken away, looking " + facing, next);
			level(l -> {
				FloorItem.set(FloorPlan.PLATFORM, l, next, facing);
				return 0;
			});
			check("the one next to it does not mind", platformIs(near, Direction.SOUTH) && platformIs(next, facing));
		}
		command("kill @e[type=minecraft:item]");

		for (int i : new int[] {0, 12, 23}) {
			clean();
			ready(near, Phase1Suits.MARK_III, SuitPiece.values());
			server(p -> {
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
				p.gameMode.destroyBlock(cell(near, i));
			});
			ctx.waitTicks(3);
			back("broken at " + i, near);
			counted("broken at " + i, SUIT, 1);
			check("the platform is an item again", level(PlatformScenes::platforms) == 1 && level(l -> there(l, near)) == null);
		}
		clean();
		ready(near, Phase1Suits.MARK_III, SuitPiece.HELMET);
		server(p -> p.gameMode.destroyBlock(cell(near, 3)));
		ctx.waitTicks(3);
		back("broken with bare hands", near);
		check("it is lost then, as any machine is, and not the helmet", level(PlatformScenes::platforms) == 0 && level(PlatformScenes::pieces) == 1);
		clean();
		ready(near, Phase1Suits.MARK_III, SuitPiece.HELMET);
		command("gamemode creative @a");
		server(p -> p.gameMode.destroyBlock(near));
		command("gamemode survival @a");
		ctx.waitTicks(3);
		back("broken by a creative player", near);
		check("nothing but the helmet", level(PlatformScenes::platforms) == 0 && level(PlatformScenes::pieces) == 1);

		for (int[] blast : new int[][] {{0, 0}, {2, 2}, {3, 0}}) {
			clean();
			ready(near, Phase1Suits.MARK_III, SuitPiece.values());
			level(l -> {
				l.explode(null, near.getX() + 0.5 + blast[0], y + 0.5, near.getZ() + 0.5 + blast[1], 3f, false, Level.ExplosionInteraction.TNT);
				return 0;
			});
			until(20, () -> level(l -> there(l, near)) == null);
			ctx.waitTicks(3);
			back("blown up", near);
			counted("blown up", SUIT, 1);
		}
		clean();
		ready(near, Phase1Suits.MARK_III, SuitPiece.values());
		command("setblock " + at(near.west(3)) + " minecraft:sticky_piston[facing=east]");
		command("setblock " + at(near.west(4)) + " minecraft:redstone_block");
		ctx.waitTicks(10);
		check("a piston does not move it", platformIs(near, Direction.SOUTH) && level(l -> !l.getBlockState(near.west(3)).getValue(BlockStateProperties.EXTENDED)));

		command("setblock " + at(cell(near, 8)) + " minecraft:diamond_block");
		until(60, () -> level(l -> there(l, near)) == null);
		back("a command puts a block in it", near, 8);
		check("which stays there", level(l -> l.getBlockState(cell(near, 8)).is(Blocks.DIAMOND_BLOCK)));
		counted("by a command", SUIT, 1);
		clean();
		ready(near, Phase1Suits.MARK_III, SuitPiece.values());
		command("setblock " + at(near) + " minecraft:air");
		until(60, () -> level(l -> there(l, near)) == null);
		back("a command takes its middle", near, 12);
		counted("without its middle", SUIT, 1);
		clean();
		ready(near, Phase1Suits.MARK_III, SuitPiece.values());
		command("fill " + at(cell(near, 0)) + " " + at(cell(near, 24)) + " minecraft:stone");
		ctx.waitTicks(3);
		check("a command that takes all of it is obeyed", level(l -> java.util.stream.IntStream.range(0, PlatformCells.COUNT).allMatch(i -> l.getBlockState(cell(near, i)).is(Blocks.STONE))));
		counted("all of it", SUIT, 1);
		clean();
	}

	// ------------------------------------------------------------------------------------------------ the machine before it

	/** One that was saved in the middle of its work by a version that had it: two pieces were on whoever stood there, two were not. */
	private void gantry() {
		BlockPos at = near.above();
		for (String how : List.of("used", "broken", "blown up")) {
			clean();
			command("setblock " + at(at) + " mcu:armor_gantry{phase:\"ASSEMBLING\",ticks:70,operator:[I;1,2,3,4],Energy:4000L,Items:[{Slot:2b,id:\"mcu:mark3_chestplate\",count:1},{Slot:3b,id:\"mcu:mark3_helmet\",count:1}]}");
			int there = level(l -> {
				ArmorGantryBlockEntity old = (ArmorGantryBlockEntity) l.getBlockEntity(at);
				return (int) java.util.stream.Stream.of(SuitPiece.values()).filter(piece -> !old.rackPiece(piece).isEmpty()).count();
			});
			check("it still has them: " + there, there == 2);
			ctx.waitTicks(20);
			if (how.equals("used")) {
				shot("gantry_left");
				check("no current goes in any more", level(l -> EnergyStorage.SIDED.find(l, at, Direction.DOWN) == null));
				server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK)));
				use(at, new ItemStack(Items.STICK), false);
				told("it says what has replaced it", "gantry_replaced");
				check("into the inventory of whoever uses it", test(p -> p.getInventory().hasAnyMatching(stack -> stack.is(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.CHEST)))
						&& p.getInventory().hasAnyMatching(stack -> stack.is(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.HELMET)))));
				use(at, new ItemStack(Items.STICK), false);
			} else if (how.equals("broken")) {
				server(p -> {
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
					p.gameMode.destroyBlock(at);
				});
			} else {
				level(l -> {
					l.explode(null, at.getX() + 0.5, y + 2, at.getZ() + 0.5, 3f, false, Level.ExplosionInteraction.TNT);
					return 0;
				});
				until(20, () -> level(l -> l.getBlockEntity(at)) == null);
			}
			check(how + ": two pieces, once", level(PlatformScenes::pieces) == 2);
			check(how + ": none left in it", level(l -> !(l.getBlockEntity(at) instanceof ArmorGantryBlockEntity left) || left.rackIsEmpty()));
		}
		clean();
	}

	// ------------------------------------------------------------------------------------------------ JARVIS

	private <T> T base(Function<JarvisServerBlockEntity, T> what) {
		return level(l -> l.getBlockEntity(new BlockPos(60, y, 0)) instanceof JarvisServerBlockEntity base ? what.apply(base) : null);
	}

	private boolean heard() {
		return ctx.computeOnClient(mc -> JarvisBase.hearing() != null);
	}

	/** Not faster than a mouth would, or the base makes them wait. */
	private void ask(String sentence, String part) {
		long since = level(ServerLevel::getGameTime);
		until(60, () -> level(ServerLevel::getGameTime) - since >= 10);
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
		String[] said = {null};
		until(400, () -> {
			String now = ctx.computeOnClient(mc -> AssistantHud.last());
			if (now != null) said[0] = now;
			return now != null && now.contains(part);
		});
		check("\"" + sentence + "\": " + said[0], said[0] != null && said[0].contains(part));
	}

	private void jarvis() {
		clean();
		ready(near, Phase1Suits.MARK_III);
		String[] name = {level(l -> Suits.name(Phase1Suits.MARK_III.id()).getString())};
		server(p -> {
			for (int x = 59; x <= 61; x++) p.level().setBlockAndUpdate(new BlockPos(x, y, -1), StarkBlocks.CABLE.defaultBlockState());
			p.level().setBlockAndUpdate(new BlockPos(61, y - 1, -1), StarkBlocks.CABLE.defaultBlockState()); // by the edge of the platform
			BlockState state = StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(JarvisServerBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(new BlockPos(60, y, 0), state);
			state.getBlock().setPlacedBy(p.level(), new BlockPos(60, y, 0), state, p, ItemStack.EMPTY);
		});
		command("setblock 58 " + y + " -1 mcu:arc_generator[facing=south,reactor=3]");
		check("a base on the same cables", until(600, () -> base(JarvisServerBlockEntity::state) == ServerState.ON));
		check("it knows the platform, by its middle: " + base(JarvisServerBlockEntity::devices), until(100, () -> base(b -> b.devices().size() == 1 && b.devices().getFirst().kind() == DeviceKind.PLATFORM && b.devices().getFirst().pos().equals(near))));
		check("empty", base(b -> b.read(near).isKnown() && b.read(near).measure(Probes.CONDITION) == null && b.read(near).measure(Probes.ENERGY) != null));
		check("and hears them", until(100, this::heard));
		ask("prepare the mark 3", "suit-up platform"); // nothing under the glass
		level(l -> there(l, near).power().amount = 0);
		check("the generator charges it by the cables", until(200, () -> platform(near, platform -> platform.power().amount) == StarkPower.PLATFORM_CAPACITY));

		ready(near, Phase1Suits.MARK_III, SuitPiece.values());
		check("it reads the suit: " + base(b -> b.read(near)), base(b -> b.read(near).measure(Probes.SUIT).words().getString().equals(name[0]) && b.read(near).measure(Probes.CONDITION).value() < 100));
		ask("how are my suits", name[0]);
		ask("prepare the mark 6", "suit-up platform");
		ask("prepare the mark 3", "step onto the platform");
		check("it waits for them", platform(near, platform -> platform.isAwaiting() && !platform.sequence().isRunning()));
		inTheMiddle(near);
		check("and begins once they are there", until(40, () -> runs(near)));
		check("the server says that it runs", base(b -> b.read(near).measure(Probes.RUNNING) != null));
		ask("prepare the mark 3", "at work");
		check("it is put on", rests(near) && wears(Phase1Suits.MARK_III, SuitPiece.values()));
		ask("prepare the suit", "already");
		inTheMiddle(near); // their eyes were turned to the entrance
		press();
		check("and taken off by hand", until(40, () -> runs(near)) && rests(near) && has(near, Phase1Suits.MARK_III, SuitPiece.values()));

		level(l -> {
			there(l, near).power().amount = 0;
			return 0;
		});
		command("setblock 58 " + y + " -1 minecraft:stone"); // the server lives on its reserve
		ctx.waitTicks(5);
		level(l -> {
			there(l, near).power().amount = 0;
			return 0;
		});
		ask("prepare the suit", "FE missing");
		check("nothing begins", !runs(near));
		level(l -> {
			TestPower.fill(l, near);
			return 0;
		});
		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		ask("Jarvis, prépare l'armure", "Ne bougez plus");
		check("at once, for whoever is there already", runs(near));
		check("put on again", rests(near) && wears(Phase1Suits.MARK_III, SuitPiece.values()));
		ctx.runOnClient(mc -> ModLanguage.choose("en_us"));
		counted("with JARVIS", SUIT, 1);
		level(l -> l.removeBlock(near, false));
		check("gone with the platform", until(100, () -> base(b -> b.devices().isEmpty())));
		command("setblock 60 " + y + " 0 minecraft:air");
		clean();
	}

	// ------------------------------------------------------------------------------------------------ the stations of its base

	private static SuitStationBlockEntity station(ServerLevel level, BlockPos at) {
		return level.getBlockEntity(at) instanceof SuitStationBlockEntity station ? station : null;
	}

	private boolean holds(BlockPos at, SuitDefinition suit) {
		return level(l -> station(l, at).suit() == suit && (suit == null ? station(l, at).isEmpty() : station(l, at).isWhole()));
	}

	private void hang(BlockPos at, SuitDefinition suit) {
		for (SuitPiece piece : SuitPiece.values()) use(at, stack(suit, piece), false);
		server(p -> p.getInventory().clearContent());
	}

	private void inHand(BlockPos at) {
		use(at, ItemStack.EMPTY, false);
	}

	/** Suits wait in the stations, come up where JARVIS is told, and go back there: never lost, never twice. */
	private void stations() {
		clean();
		ready(near, Phase1Suits.MARK_III);
		BlockPos first = new BlockPos(59, y, -2), second = new BlockPos(61, y, -2);
		server(p -> {
			for (int x = 59; x <= 61; x++) p.level().setBlockAndUpdate(new BlockPos(x, y, -1), StarkBlocks.CABLE.defaultBlockState());
			p.level().setBlockAndUpdate(new BlockPos(61, y - 1, -1), StarkBlocks.CABLE.defaultBlockState());
			BlockState state = StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(JarvisServerBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(new BlockPos(60, y, 0), state);
			state.getBlock().setPlacedBy(p.level(), new BlockPos(60, y, 0), state, p, ItemStack.EMPTY);
			for (BlockPos at : List.of(first, second)) p.level().setBlockAndUpdate(at, StarkBlocks.STATION.defaultBlockState().setValue(SuitStationBlock.FACING, Direction.NORTH));
		});
		command("setblock 58 " + y + " -1 mcu:arc_generator[facing=south,reactor=3]");
		check("a base with two stations and a platform", until(600, () -> base(JarvisServerBlockEntity::state) == ServerState.ON && base(b -> b.devices().size()) == 3) && until(100, this::heard));
		check("charged", until(200, () -> platform(near, platform -> platform.power().amount) == StarkPower.PLATFORM_CAPACITY));

		hang(first, Phase1Suits.MARK_VI);
		check("a station takes the Mark 6", holds(first, Phase1Suits.MARK_VI));
		hang(second, Phase1Suits.MARK_III);
		check("and the other one the Mark 3", holds(second, Phase1Suits.MARK_III));
		racks = List.of(first, second);
		count();
		inHand(first);
		told("nobody steps into it there", "suit_station.by_machine");
		check("it stays", holds(first, Phase1Suits.MARK_VI) && level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> true).isEmpty()));
		check("it cannot be called", level(l -> com.mcumod.phases.stark.station.Stations.of(l).call(l.players().getFirst(), null).answer()) == com.mcumod.phases.stark.station.Stations.Answer.NONE);
		check("nor sent to fight", !level(l -> com.mcumod.phases.stark.ward.SuitOrders.give(l, l.players().getFirst().getUUID(), l.players().getFirst().position(), Phase1Suits.MARK_VI, com.mcumod.core.suit.SuitTask.Kind.WEAR, l.players().getFirst()).isDone()));

		server(p -> base(p.level()).rename(p, near, "Terrace"));
		check("the platform has a name", base(b -> b.device(near).name()).equals("Terrace") && until(60, () -> ctx.computeOnClient(mc -> JarvisBase.hearing() != null && JarvisBase.hearing().names().contains("Terrace"))));
		stand(near.getX() + 0.5, near.getZ() + 5.5, 180, 30);
		ask("prepare the mark 6 on the balcony", "balcony");
		ask("prepare the mark 5 on the terrace", "none of the stations");
		ask("prepare the mark 43 on the terrace", "closes by itself");
		check("nothing has moved", holds(first, Phase1Suits.MARK_VI) && holds(second, Phase1Suits.MARK_III) && has(near, null));
		ask("prepare the mark 6 on the terrace", "step onto the platform");
		check("it has left its station for the platform", holds(first, null) && has(near, Phase1Suits.MARK_VI, SuitPiece.values()));
		ctx.waitTicks(8);
		shot("stations_swap");
		ctx.waitTicks(30);
		ask("prepare the mark 3 on the terrace", "step onto the platform");
		check("the first one has gone back to its own station", holds(first, Phase1Suits.MARK_VI) && holds(second, null) && has(near, Phase1Suits.MARK_III, SuitPiece.values()));
		inTheMiddle(near);
		check("put on", until(40, () -> runs(near)) && rests(near) && wears(Phase1Suits.MARK_III, SuitPiece.values()));
		stand(near.getX() + 0.5, near.getZ() + 5.5, 180, 30);
		ask("prepare the mark 6 on the terrace", "you are wearing first");
		check("not over another", holds(first, Phase1Suits.MARK_VI) && has(near, null));
		inTheMiddle(near);
		press();
		check("taken off, into its station", until(40, () -> runs(near)) && rests(near) && until(20, () -> holds(second, Phase1Suits.MARK_III)) && has(near, null));

		// Without a place for it.
		ask("prepare the mark 3 on the terrace", "Do hold still");
		check("put on again", rests(near) && wears(Phase1Suits.MARK_III, SuitPiece.values()));
		racks = List.of(first);
		level(l -> l.removeBlock(second, false));
		inTheMiddle(near);
		press();
		check("taken off once more", until(40, () -> runs(near)) && rests(near));
		check("it stays there without a station", has(near, Phase1Suits.MARK_III, SuitPiece.values()));
		ctx.waitTicks(10);
		String told = ctx.computeOnClient(mc -> AssistantHud.last());
		check("and JARVIS says so: " + told, told != null && told.contains("No station is free"));
		stand(near.getX() + 0.5, near.getZ() + 5.5, 180, 30);
		ask("prepare the mark 6", "step onto the platform");
		check("the place that was just left will do", holds(first, Phase1Suits.MARK_III) && has(near, Phase1Suits.MARK_VI, SuitPiece.values()));
		counted("with the stations", 2 * SUIT, 1);
		racks = List.of();
		command("setblock 60 " + y + " 0 minecraft:air");
		clean();
	}

	private JarvisServerBlockEntity base(ServerLevel level) {
		return (JarvisServerBlockEntity) level.getBlockEntity(new BlockPos(60, y, 0));
	}

	private static SuitPlatformBlockEntity platform(ServerLevel level) {
		return (SuitPlatformBlockEntity) level.getBlockEntity(places.getFirst());
	}

	private String where(int i) {
		BlockPos pos = cell(near, i);
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private static String at(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private void refused(String what, BlockState block, String key, Object... with) {
		level(l -> l.setBlock(cell(near, 6), block, 2 | 16));
		place(near);
		told(what, key, with);
		check(what + ": it stays in the hand, nothing has changed " + changed(near, 6), test(p -> p.getMainHandItem().is(StarkBlocks.PLATFORM.asItem())) && changed(near, 6).isEmpty() && level(l -> l.getBlockState(cell(near, 6)).is(block.getBlock())));
		level(l -> l.setBlock(cell(near, 6), FLOOR.get(6), 2 | 16));
	}

	private boolean platformIs(BlockPos middle, Direction facing) {
		return level(l -> {
			for (int i = 0; i < PlatformCells.COUNT; i++) {
				BlockState state = l.getBlockState(cell(middle, i));
				if (!state.is(StarkBlocks.PLATFORM) || state.getValue(SuitPlatformBlock.FACING) != facing || !SuitPlatformBlock.middle(state, cell(middle, i)).equals(middle) || state.getValue(SuitPlatformBlock.OPEN)) return false;
			}
			return there(l, middle) != null;
		});
	}

	// ------------------------------------------------------------------------------------------------ the suit

	private void suit() {
		watched = near;
		level(l -> {
			FloorItem.set(FloorPlan.PLATFORM, l, near, Direction.SOUTH);
			return 0;
		});
		count();
		for (SuitPiece piece : SuitPiece.values()) {
			use(cell(near, 7), stack(Phase1Suits.MARK_III, piece), false);
			check("the " + piece + " is under the glass, out of the hand", test(p -> p.getMainHandItem().isEmpty()) && platform(near, platform -> !platform.piece(piece).isEmpty()));
		}
		use(near, stack(Phase1Suits.MARK_III, SuitPiece.BOOTS), false);
		check("one of each", test(p -> !p.getMainHandItem().isEmpty()));
		use(near, new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, SuitPiece.BOOTS)), false);
		check("no suit that goes on by itself", test(p -> !p.getMainHandItem().isEmpty()));
		server(p -> p.getInventory().clearContent());
		use(cell(near, 9), ItemStack.EMPTY, true);
		check("crouching with an empty hand, one is taken back", has(near, Phase1Suits.MARK_III, SuitPiece.BOOTS, SuitPiece.CHEST, SuitPiece.LEGS)
				&& test(p -> p.getInventory().getNonEquipmentItems().stream().anyMatch(stack -> stack.is(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.HELMET)))));
		server(p -> p.getInventory().clearContent());
		use(near, stack(Phase1Suits.MARK_III, SuitPiece.HELMET), false);

		use(near, ItemStack.EMPTY, false);
		told("from its edge", "platform.away");
		inTheMiddle(near);
		use(near, ItemStack.EMPTY, false);
		told("without current", "platform.lacks", (long) SUIT * StarkPower.PLATFORM_PIECE);
		level(l -> {
			TestPower.fill(l, near);
			return 0;
		});
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET)));
		use(near, ItemStack.EMPTY, false);
		told("with a helmet on", "platform.worn");
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
		});
		use(near, ItemStack.EMPTY, false);
		told("without a reactor", "platform.reactor");
		check("nothing has started", !runs(near));
		server(p -> HeroPowers.grantPath(p, IronManAbilities.PATH));

		corners();
		count();
		press();
		check("its key, in the middle: it starts", until(20, () -> runs(near)));
		int apart = 0;
		while (runs(near)) {
			int there = platform(near, platform -> platform.sequence().ticks());
			int here = ctx.computeOnClient(mc -> SuitPlatformBlock.of(mc.level, near).sequence().ticks());
			if (there > 5 && here > 0 && there < 150) apart = Math.max(apart, Math.abs(there - here));
			ctx.waitTicks(3);
		}
		check("the clocks of the server and of the client never are far apart (" + apart + " ticks)", apart <= 4);
		check("the suit is on, as it was", wears(Phase1Suits.MARK_III, SuitPiece.values()) && platform(near, SuitPlatformBlockEntity::isEmpty));
		counted("put on", SUIT, 1);
		check("each piece just when its last plate shuts " + early, early.isEmpty());
		check("it has taken its current (" + platform(near, platform -> platform.power().amount) + ")", platform(near, platform -> platform.power().amount) == StarkPower.PLATFORM_CAPACITY - SUIT * StarkPower.PLATFORM_PIECE);
		check("one fell into each of its hatches (" + deepest[0] + ", " + deepest[1] + ", " + deepest[2] + ", " + deepest[3] + ")", java.util.Arrays.stream(deepest).allMatch(up -> up < y - 0.85));
		check("and is back up", until(40, () -> level(l -> l.getEntities(EntityTypes.ARMOR_STAND, e -> e.getY() >= y - 0.01).size() == 4)) && platformIs(near, Direction.SOUTH));
		command("kill @e[type=minecraft:armor_stand]");

		count();
		level(l -> platform(l).power().amount = 0);
		press();
		check("again: it takes it off, without any current", until(20, () -> runs(near)));
		check("each in its place", rests(near) && has(near, Phase1Suits.MARK_III, SuitPiece.values()) && wears(Phase1Suits.MARK_III));
		counted("taken off", SUIT, 1);
		check("each piece just before its first plate opens " + early, early.isEmpty());
		use(near, ItemStack.EMPTY, true);
		check("crouching in the middle, without any current either: the reactor comes out, and no piece", test(p -> !p.getAttachedOrCreate(McuAttachments.HERO_PROFILE).ironMan()
				&& p.getInventory().hasAnyMatching(stack -> stack.is(Phase1Items.ARC_REACTOR))) && has(near, Phase1Suits.MARK_III, SuitPiece.values()));

		// Part of a suit, and Mark I in its own way.
		clean();
		ready(near, Phase1Suits.MARK_I, SuitPiece.CHEST, SuitPiece.BOOTS);
		inTheMiddle(near);
		press();
		until(20, () -> runs(near));
		check("a Mark I takes longer", platform(near, platform -> platform.sequence().manner()) == PlatformSequence.Manner.ROUGH);
		check("part of a suit", rests(near) && wears(Phase1Suits.MARK_I, SuitPiece.CHEST, SuitPiece.BOOTS));
		counted("part of a suit", 2, 1);
		clean();
	}

	/** One of each of its hatches, to fall into it. */
	private void corners() {
		int[][] all = {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}};
		for (int i = 0; i < all.length; i++) command("summon minecraft:armor_stand " + (near.getX() + 0.5 + all[i][0]) + " " + y + " " + (near.getZ() + 0.5 + all[i][1]) + " {Tags:[\"corner" + i + "\"]}");
		deepest = new double[] {y, y, y, y};
	}

	// ------------------------------------------------------------------------------------------------ the Mark I, by hand

	/** Slots of the inventory screen: the armour from the helmet down, then what one carries, then the hotbar. */
	private static final int HEAD = 5, PACK = 9, HOTBAR = 36;

	/** In a cave there is no platform: plate after plate, like ordinary armour. The next ones still need one. */
	private void hand() {
		check("bolted on: " + suits(MarkSuitPieceItem::isStationOnly), suits(MarkSuitPieceItem::isStationOnly).equals(List.of("mark2", "mark3", "mark4", "mark6")));
		check("the Mark I alone goes on by hand and has plates", suits(stack -> ((MarkSuitPieceItem) stack.getItem()).suit().isByHand() && ((MarkSuitPieceItem) stack.getItem()).equipMode().isPlated()).equals(List.of("mark1")));

		clean();
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE)); // no reactor, no current
		away();
		List<SuitPiece> on = new ArrayList<>();
		for (SuitPiece piece : List.of(SuitPiece.CHEST, SuitPiece.BOOTS, SuitPiece.HELMET, SuitPiece.LEGS)) {
			hold(stack(Phase1Suits.MARK_I, piece), p -> { });
			until(20, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().getItem() == Phase1Items.piece(Phase1Suits.MARK_I, piece)));
			tap(Keys.USE, 0);
			on.add(piece);
			check("a right click puts on " + piece, soon(() -> wears(Phase1Suits.MARK_I, on.toArray(SuitPiece[]::new))) && test(p -> p.getMainHandItem().isEmpty()));
			check("its plates are seen closing", soon(() -> closing(piece)));
			check("and end shut", until(100, () -> !closing(piece)));
		}
		rounds();
		check("they stay, with no reactor", wears(Phase1Suits.MARK_I, SuitPiece.values()) && all(Phase1Suits.MARK_I) == SUIT);

		click(armour(SuitPiece.HELMET), ContainerInput.QUICK_MOVE);
		check("its plates are seen leaving", soon(() -> ctx.computeOnClient(mc -> BodyAnim.leaving(mc.player, 0f).stream().anyMatch(piece -> isOf(piece.stack(), Phase1Suits.MARK_I)))));
		for (SuitPiece piece : SuitPiece.values()) if (piece != SuitPiece.HELMET) click(armour(piece), ContainerInput.QUICK_MOVE);
		check("shift and a click take each off", until(20, () -> wears(Phase1Suits.MARK_I) && carried(Phase1Suits.MARK_I) == SUIT));
		for (int slot = PACK; slot < HOTBAR + 9; slot++) click(slot, ContainerInput.QUICK_MOVE); // some only go from the pack to the hotbar: a second time
		check("shift and a click put each on", until(20, () -> wears(Phase1Suits.MARK_I, SuitPiece.values())));
		click(armour(SuitPiece.CHEST), ContainerInput.PICKUP);
		click(HOTBAR + 3, ContainerInput.PICKUP);
		check("dragged off", until(20, () -> wears(Phase1Suits.MARK_I, SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.HELMET) && carried(Phase1Suits.MARK_I) == 1));
		click(HOTBAR + 3, ContainerInput.PICKUP);
		click(armour(SuitPiece.CHEST), ContainerInput.PICKUP);
		check("dragged on", until(20, () -> wears(Phase1Suits.MARK_I, SuitPiece.values())));
		rounds();
		check("they stay as well", wears(Phase1Suits.MARK_I, SuitPiece.values()) && all(Phase1Suits.MARK_I) == SUIT);

		// The platform takes off what was put on by hand, and the other way round.
		ready(near, Phase1Suits.MARK_I);
		inTheMiddle(near);
		press();
		check("the platform takes it off, slowly", until(20, () -> runs(near)) && platform(near, platform -> platform.sequence().manner()) == PlatformSequence.Manner.ROUGH && rests(near)
				&& has(near, Phase1Suits.MARK_I, SuitPiece.values()) && wears(Phase1Suits.MARK_I));
		counted("put on by hand, off by the platform", SUIT, 1);
		server(p -> HeroPowers.grantPath(p, IronManAbilities.PATH));
		press();
		check("and puts it on", until(20, () -> runs(near)) && rests(near) && wears(Phase1Suits.MARK_I, SuitPiece.values()));
		check("without leaving a seal", unsealed());
		for (SuitPiece piece : SuitPiece.values()) click(armour(piece), ContainerInput.QUICK_MOVE);
		check("off by hand", until(20, () -> wears(Phase1Suits.MARK_I) && carried(Phase1Suits.MARK_I) == SUIT));
		counted("put on by the platform, off by hand", SUIT, 1);

		// Those that are bolted on still are.
		away();
		refusedByHand("over nothing");
		server(p -> {
			p.getInventory().clearContent();
			dress(p, Phase1Suits.MARK_I); // sealed on, as before one could do it by hand
		});
		check("a Mark I that an older version sealed stays on, and its seals go", until(40, this::unsealed) && test(p -> worn(p, SuitPiece.CHEST).is(Phase1Items.piece(Phase1Suits.MARK_I, SuitPiece.CHEST))) && all(Phase1Suits.MARK_I) == SUIT);
		click(armour(SuitPiece.HELMET), ContainerInput.QUICK_MOVE);
		check("its helmet comes off", until(20, () -> carried(Phase1Suits.MARK_I) == 1));
		refusedByHand("where that one was sealed");
		check("the rest of it is still on", all(Phase1Suits.MARK_I) == SUIT && carried(Phase1Suits.MARK_I) == 1);

		over(Phase1Suits.MARK_V, Phase2Items.MARK_5_CASE);
		over(Phase1Suits.MARK_VII, Phase2Items.MARK_7_BRACELETS);
		instead(Phase2Suits.MARK_42);
		instead(Phase2Suits.MARK_43);
		nanites();
		asked();

		clean();
		command("gamemode creative @a");
		away();
		hold(stack(Phase1Suits.MARK_I, SuitPiece.CHEST), p -> { });
		until(20, () -> ctx.computeOnClient(mc -> !mc.player.getMainHandItem().isEmpty()));
		tap(Keys.USE, 0);
		check("in creative too", soon(() -> wears(Phase1Suits.MARK_I, SuitPiece.CHEST)));
		rounds();
		check("where it stays", wears(Phase1Suits.MARK_I, SuitPiece.CHEST));
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // in creative the hand keeps its own
			p.inventoryMenu.clicked(armour(SuitPiece.CHEST), 0, ContainerInput.QUICK_MOVE, p);
		});
		check("and comes off", wears(Phase1Suits.MARK_I) && carried(Phase1Suits.MARK_I) == 1);
		command("gamemode survival @a");
		clean();
	}

	private static List<String> suits(java.util.function.Predicate<ItemStack> which) {
		return Phase1Items.SUITS.entrySet().stream().filter(suit -> which.test(new ItemStack(suit.getValue().values().iterator().next()))).map(java.util.Map.Entry::getKey).sorted().toList();
	}

	/** With nothing before them to click on. */
	private void away() {
		stand(near.getX() + 0.5, near.getZ() + 7.5, 0, -30);
	}

	private boolean soon(java.util.function.BooleanSupplier done) {
		for (int t = 0; t < 20 && !done.getAsBoolean(); t++) ctx.waitTicks(1);
		return done.getAsBoolean();
	}

	/** The rule of the suits has looked at them several times since. */
	private void rounds() {
		int since = level(l -> l.getServer().getTickCount());
		until(200, () -> level(l -> l.getServer().getTickCount()) > since + 4 * Phase1SuitRules.PERIOD);
	}

	/** On themselves, as they see it. */
	private boolean closing(SuitPiece piece) {
		return ctx.computeOnClient(mc -> {
			SuitPlates plates = BodyAnim.plates(mc.player, 0f);
			if (plates == null) return false;
			for (SuitPart part : SuitPart.values()) if (part.piece() == piece) for (PlateSequence.Plate plate : SuitPlates.of(part)) if (plates.open()[plate.ordinal()] > 0f) return true;
			return false;
		});
	}

	private static int armour(SuitPiece piece) {
		return switch (piece) {
			case HELMET -> HEAD;
			case CHEST -> HEAD + 1;
			case LEGS -> HEAD + 2;
			case BOOTS -> HEAD + 3;
		};
	}

	/** In their inventory, as the screen does it. */
	private void click(int slot, ContainerInput how) {
		ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, slot, 0, how, mc.player));
		ctx.waitTicks(1);
	}

	private boolean unsealed() {
		return test(p -> p.getAttachedOrElse(McuAttachments.SUIT_LOCK, SuitLock.NONE).sealedMask() == 0);
	}

	private static boolean isOf(ItemStack stack, SuitDefinition suit) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && piece.suit() == suit;
	}

	/** Not worn, but with them: in the pack or the hotbar. */
	private int carried(SuitDefinition suit) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().getNonEquipmentItems().stream().filter(stack -> isOf(stack, suit)).mapToInt(ItemStack::getCount).sum());
	}

	private int under(SuitDefinition suit) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) if (isOf(UnderSuit.get(s.getPlayerList().getPlayers().getFirst(), piece), suit)) n++;
			return n;
		});
	}

	/** All there are, wherever they are: worn, carried, under another, in what a suit is kept in, on the ground, in the air or standing. */
	private int all(SuitDefinition suit) {
		return under(suit) + level(l -> {
			int n = in(l, stack -> isOf(stack, suit));
			for (ServerPlayer p : l.players()) for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (p.getInventory().getItem(i).getItem() instanceof SuitCarrierItem) n += (int) SuitCarrierItem.contents(p.getInventory().getItem(i)).stream().filter(stack -> isOf(stack, suit)).count();
			}
			for (SuitSentry sentry : l.getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved())) for (SuitPiece piece : SuitPiece.values()) if (isOf(sentry.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)), suit)) n++;
			return n;
		});
	}

	private int on(SuitDefinition suit) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) if (isOf(worn(s.getPlayerList().getPlayers().getFirst(), piece), suit)) n++;
			return n;
		});
	}

	/** The helmet of a Mark III, by a click, then forced into its slot. */
	private void refusedByHand(String where) {
		server(p -> {
			p.getInventory().setSelectedSlot(0);
			p.getInventory().setItem(0, ItemStack.EMPTY);
		});
		hold(stack(Phase1Suits.MARK_III, SuitPiece.HELMET), p -> { });
		until(20, () -> ctx.computeOnClient(mc -> isOf(mc.player.getMainHandItem(), Phase1Suits.MARK_III)));
		tap(Keys.USE, 5);
		check("a Mark III does not go on with a right click, " + where, on(Phase1Suits.MARK_III) == 0 && carried(Phase1Suits.MARK_III) == 1);
		click(HOTBAR, ContainerInput.PICKUP);
		click(armour(SuitPiece.HELMET), ContainerInput.PICKUP);
		rounds();
		check("nor does it stay in its slot, " + where, until(20, () -> on(Phase1Suits.MARK_III) == 0 && carried(Phase1Suits.MARK_III) == 1));
		server(p -> p.getInventory().getNonEquipmentItems().stream().filter(stack -> isOf(stack, Phase1Suits.MARK_III)).toList().forEach(stack -> stack.setCount(0)));
	}

	/** A Mark I put on by hand, no seal, and all it takes to call another suit. */
	private void inMarkOne() {
		clean();
		away();
		server(p -> {
			maxOut(p, IronManAbilities.PATH);
			p.setAttached(McuAttachments.SUIT_LOCK, SuitLock.NONE);
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), stack(Phase1Suits.MARK_I, piece));
		});
	}

	private void call() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		ctx.waitTicks(2);
		tap(Keys.SLOT_5, 1);
	}

	private static ItemStack full(Item carrier, SuitDefinition suit) {
		ItemStack full = new ItemStack(carrier);
		full.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(java.util.Arrays.stream(SuitPiece.values()).map(piece -> stack(suit, piece)).toList()));
		return full;
	}

	/** Out of what it is kept in, it closes over the Mark I, which is worn again once it is back in there. */
	private void over(SuitDefinition suit, Item carrier) {
		inMarkOne();
		server(p -> p.getInventory().setItem(4, full(carrier, suit)));
		call();
		check(suit.id() + " closes over it", until(400, () -> on(suit) == SUIT && under(Phase1Suits.MARK_I) == SUIT));
		check(suit.id() + ": no piece lost nor doubled", all(Phase1Suits.MARK_I) == SUIT && all(suit) == SUIT);
		until(100, () -> test(p -> !SuitCarrier.isPlaying(p) && !p.getCooldowns().isOnCooldown(new ItemStack(carrier))));
		call();
		check(suit.id() + " goes back, and the Mark I is worn again", until(400, () -> on(Phase1Suits.MARK_I) == SUIT && all(suit) == SUIT && on(suit) == 0));
		rounds();
		check(suit.id() + ": all of it since", on(Phase1Suits.MARK_I) == SUIT && all(Phase1Suits.MARK_I) == SUIT && all(suit) == SUIT);
	}

	/** One that comes, or that one steps into, takes its place, as it does with any armour, which goes into the pack. */
	private void instead(SuitDefinition suit) {
		inMarkOne();
		server(p -> {
			if (suit.travelsInPieces()) {
				for (SuitPiece piece : SuitPiece.values()) p.getInventory().setItem(10 + piece.ordinal(), new ItemStack(Phase1Items.piece(suit, piece)));
				return;
			}
			List<ItemStack> before = java.util.Arrays.stream(SuitPiece.values()).map(piece -> worn(p, piece).copy()).toList();
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), stack(suit, piece));
			SuitCharge.set(worn(p, SuitPiece.CHEST), 150_000);
			SuitSentry.stepOut(p.level(), p);
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), before.get(piece.ordinal()));
		});
		if (!suit.travelsInPieces()) {
			until(200, () -> test(p -> SuitSentry.left(p, suit) != null && !SuitSentry.left(p, suit).isBusy()));
			stand(near.getX() + 0.5, near.getZ() - 1.5, 0, 0);
			call();
			check(suit.id() + " comes when called", until(400, () -> test(p -> SuitSentry.left(p, suit).distanceTo(p) < 4 && SuitSentry.left(p, suit).mode() == com.mcumod.core.suit.SuitStance.Mode.GROUND)));
			server(p -> p.interactOn(SuitSentry.left(p, suit), InteractionHand.MAIN_HAND, Vec3.ZERO));
		} else {
			call();
		}
		check(suit.id() + " takes its place", until(600, () -> on(suit) == SUIT && carried(Phase1Suits.MARK_I) == SUIT));
		until(100, () -> all(suit) == SUIT);
		check(suit.id() + ": no piece lost nor doubled (" + all(Phase1Suits.MARK_I) + ", " + all(suit) + ")", all(Phase1Suits.MARK_I) == SUIT && all(suit) == SUIT);
	}

	private void nanites() {
		inMarkOne();
		server(p -> {
			p.setAttached(McuAttachments.ARC_REACTOR, com.mcumod.core.progression.ArcReactor.NANOTECH.ordinal());
			p.setItemInHand(InteractionHand.MAIN_HAND, full(Phase3Items.NANO_HOUSING, Phase3Suits.MARK_50));
		});
		call();
		check("nanites run over it (" + overlay() + ")", until(200, () -> on(Phase3Suits.MARK_50) == SUIT && under(Phase1Suits.MARK_I) == SUIT) && all(Phase1Suits.MARK_I) == SUIT);
		until(100, () -> test(p -> !p.getCooldowns().isOnCooldown(new ItemStack(Phase3Items.NANO_HOUSING))));
		call();
		check("and back, off all of it", until(400, () -> on(Phase1Suits.MARK_I) == SUIT && all(Phase3Suits.MARK_50) == SUIT) && all(Phase1Suits.MARK_I) == SUIT);
	}

	private Line said(Order order, SuitDefinition suit) {
		return sp.getServer().computeOnServer(s -> Orders.suit(s.getPlayerList().getPlayers().getFirst(), order, suit == null ? "" : suit.id()).getFirst().line());
	}

	/** JARVIS cannot do it for them, and says so; nor does it have them leave it before another suit comes. */
	private void asked() {
		inMarkOne();
		check("told to take it off", said(Order.SEND_SUIT, null) == Line.SUIT_BY_HAND && said(Order.SEND_SUIT, Phase1Suits.MARK_I) == Line.SUIT_BY_HAND);
		check("told to put it on, while it is", said(Order.CALL_SUIT, Phase1Suits.MARK_I) == Line.ALREADY);
		check("a Mark III needs the platform", said(Order.CALL_SUIT, Phase1Suits.MARK_III) == Line.SUIT_STATION);
		refill();
		server(p -> {
			p.getInventory().setItem(4, full(Phase2Items.MARK_7_BRACELETS, Phase1Suits.MARK_VII));
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		});
		Line line = said(Order.CALL_SUIT, Phase1Suits.MARK_VII);
		check("the Mark VII comes over it: " + line, line == Line.SUIT_COMING && until(400, () -> on(Phase1Suits.MARK_VII) == SUIT && under(Phase1Suits.MARK_I) == SUIT));
		clean();
		check("told to put it on", said(Order.CALL_SUIT, Phase1Suits.MARK_I) == Line.SUIT_BY_HAND);
	}

	// ------------------------------------------------------------------------------------------------ what can happen meanwhile

	/** The boots and the legs are on, the rest is not yet. */
	private void halfway(boolean off) {
		clean();
		ready(near, Phase1Suits.MARK_III, SuitPiece.values());
		inTheMiddle(near);
		press();
		if (off) {
			until(20, () -> runs(near));
			rests(near);
			press();
		}
		check(off ? "halfway out of it" : "halfway into it", until(400, () -> level(l -> {
			int in = 0;
			for (SuitPiece piece : SuitPiece.values()) if (!platform(l).piece(piece).isEmpty()) in++;
			return in == 2 && platform(l).sequence().isRunning();
		})));
	}

	private void trouble(String what, Runnable happens) {
		for (boolean off : new boolean[] {false, true}) {
			halfway(off);
			happens.run();
			check(what + ": it stops", until(20, () -> level(l -> there(l, near) == null || platform(l).sequence().phase() == Phase.RETREATING || !platform(l).sequence().isRunning())) && rests(near));
			ctx.waitTicks(3);
			counted(what, SUIT, 1);
		}
	}

	private void troubles() {
		trouble("they walk away", () -> stand(near.getX() + 0.5, near.getZ() + 6.5, 180, 30));
		check("two on, two in", level(l -> java.util.Arrays.stream(SuitPiece.values()).filter(piece -> !platform(l).piece(piece).isEmpty()).count()) == 2);
		trouble("they are hurt", () -> command("damage @p 1"));
		trouble("they die", () -> command("kill @p"));
		trouble("they fly", () -> command("tp @p ~ ~3 ~"));
		trouble("a block is broken", () -> level(l -> l.destroyBlock(cell(near, 20), true)));
		back("in the middle of it", near);
		trouble("it is blown up", () -> level(l -> {
			l.explode(null, near.getX() + 2.5, y + 0.5, near.getZ() + 0.5, 4f, false, Level.ExplosionInteraction.TNT);
			return 0;
		}));
		back("in the middle of it", near);

		halfway(false);
		level(l -> platform(l).power().amount = 0);
		check("no more current: it stops there", until(100, () -> level(l -> platform(l).sequence().phase() == Phase.RETREATING)) && rests(near));
		told("and says so", "platform.lacks", (long) StarkPower.PLATFORM_PIECE);
		counted("no more current", SUIT, 1);
		press();
		told("the rest cannot follow", "platform.undresses", 2L * StarkPower.PLATFORM_PIECE);
		check("what is on comes off without any", until(20, () -> runs(near)) && rests(near) && has(near, Phase1Suits.MARK_III, SuitPiece.values()));
		counted("and comes off", SUIT, 1);

		// Somebody who leaves the game takes with them what is on them, and nothing else.
		clean();
		ready(near, Phase1Suits.MARK_III, SuitPiece.values());
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = Doll.join(s);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
			doll.teleportTo(near.getX() + 0.5, y, near.getZ() + 0.5);
		});
		ctx.waitTicks(2);
		check("somebody else puts it on", sp.getServer().computeOnServer(s -> platform(s.overworld()).tryStart(s.getPlayerList().getPlayerByName(Doll.NAME))));
		check("two pieces are on", until(400, () -> on(Doll.NAME) == 2));
		int[] kept = sp.getServer().computeOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME);
			s.getPlayerList().remove(doll);
			int on = 0, in = 0;
			for (SuitPiece piece : SuitPiece.values()) {
				if (!worn(doll, piece).isEmpty()) on++;
				if (!platform(s.overworld()).piece(piece).isEmpty()) in++;
			}
			return new int[] {on, in};
		});
		check("they leave the game with " + kept[0] + ", " + kept[1] + " stay", kept[0] == 2 && kept[1] == 2 && rests(near) && has(near, Phase1Suits.MARK_III, SuitPiece.HELMET, SuitPiece.CHEST));
		clean();
	}

	private int on(String name) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) if (!worn(s.getPlayerList().getPlayerByName(name), piece).isEmpty()) n++;
			return n;
		});
	}

	// ------------------------------------------------------------------------------------------------ part of it only

	/** Chunks 40 to 42 are loaded by a ticket on the first one, the next one is not. */
	private void unloaded() {
		int edge = 43 * 16;
		command("tp @a " + edge + " " + y + " 8.5 0 0");
		sp.getConnection().waitForChunksRender();
		BlockPos beyond = new BlockPos(edge, y - 1, 8), before = new BlockPos(edge - 1, y - 1, 24);
		places = List.of(near, next, beyond, before);
		level(l -> {
			// A note block takes its sound from what is under it. Not by a command, which does nothing where the land is not there yet.
			for (BlockPos pos : BlockPos.betweenClosed(beyond.offset(-4, -1, -4), before.offset(4, -1, 4))) l.setBlock(pos, Blocks.STONE.defaultBlockState(), 2 | 16);
			for (BlockPos at : List.of(beyond, before)) {
				lay(l, at);
				FloorItem.set(FloorPlan.PLATFORM, l, at, Direction.NORTH);
				for (SuitPiece piece : SuitPiece.values()) there(l, at).hang(stack(Phase1Suits.MARK_II, piece));
			}
			return 0;
		});
		command("forceload add " + (40 * 16) + " 0 " + (40 * 16) + " 31");
		inTheMiddle(near);
		check("half of each is not loaded any more", until(1200, () -> level(l -> !is(l, edge) && is(l, edge - 1))));
		level(l -> l.removeBlock(beyond.west(2), false));
		level(l -> l.removeBlock(before, false));
		back("broken while its middle is not loaded", beyond);
		back("broken while its edge is not loaded", before);
		command("tp @a " + edge + " " + y + " 8.5 0 0");
		sp.getConnection().waitForChunksRender();
		check("their eight pieces and themselves are there", until(100, () -> level(PlatformScenes::pieces) == 2 * SUIT && level(PlatformScenes::platforms) == 2));
		command("forceload remove all");
		places = List.of(near, next);
		clean();
	}

	private static boolean is(ServerLevel level, int x) {
		return level.getChunkSource().getChunkNow(x >> 4, 0) != null && level.getChunkSource().getChunkNow(x >> 4, 1) != null;
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/** Around the middle, from the side of the entrance. @param around degrees towards the right of whoever wears it; look: the height looked at */
	private void camera(double around, double far, double up, double look, int fov) {
		cut();
		double a = Math.toRadians(around), x = near.getX() + 0.5, z = near.getZ() + 0.5, cx = x - far * Math.sin(a), cz = z + far * Math.cos(a);
		double yaw = Math.toDegrees(Math.atan2(cx - x, z - cz)), pitch = Math.toDegrees(Math.atan2(up - look, far));
		command("summon minecraft:armor_stand " + cx + " " + (y + up) + " " + cz + " {Marker:1b,Invisible:1b,NoGravity:1b,Tags:[\"eye\"],Rotation:[" + yaw + "f," + pitch + "f]}");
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

	/** Somebody who is not whoever looks stands in the middle of a workshop, and the suit is under the glass. */
	private void workshop(SuitDefinition suit) {
		clean();
		command("fill 48 " + (y - 1) + " -14 82 " + (y - 1) + " 14 minecraft:light_gray_concrete");
		command("gamemode spectator @a[name=!" + Doll.NAME + "]");
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME) != null ? s.getPlayerList().getPlayerByName(Doll.NAME) : Doll.join(s);
			reset(doll);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
		});
		ready(near, suit, SuitPiece.values());
		for (float way : new float[] {-90, 50, 0}) {
			command("tp " + Doll.NAME + " " + (near.getX() + 0.5) + " " + y + " " + (near.getZ() + 0.5) + " " + way + " 0");
			ctx.waitTicks(6);
		}
	}

	private void starts() {
		check("it starts", sp.getServer().computeOnServer(s -> {
			TestPower.fill(s.overworld(), near);
			return platform(s.overworld()).tryStart(s.getPlayerList().getPlayerByName(Doll.NAME));
		}));
	}

	private boolean dressed() {
		return on(Doll.NAME) == SUIT;
	}

	/** Still pictures, for whoever works on the models. */
	private void look() {
		workshop(Phase1Suits.MARK_III);
		camera(28, 5.2, 3.4, 0.4, 50);
		shot("a0_rest");
		camera(0, 2.6, 2.4, 0, 50);
		shot("a1_glass");
		command("tp " + Doll.NAME + " " + (near.getX() + 6.5) + " " + y + " " + (near.getZ() + 0.5));
		camera(10, 0.1, 6.5, 0, 60);
		shot("a2_above");
		command("tp " + Doll.NAME + " " + (near.getX() + 0.5) + " " + y + " " + (near.getZ() + 0.5) + " 0 0");
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_III, Phase1Suits.MARK_I)) {
			if (suit != Phase1Suits.MARK_III) workshop(suit);
			camera(32, 5, 2.4, 1, 50);
			starts();
			for (int i = 0; runs(near); i++) {
				if (i % 2 == 0) shot("b_" + suit.id() + "_" + (100 + platform(near, platform -> Math.round(platform.sequence().beat(0f)))));
				ctx.waitTicks(3);
			}
			shot("b_" + suit.id() + "_300_worn");
		}
		workshop(Phase1Suits.MARK_III);
		command("time set midnight");
		starts();
		camera(-40, 4, 2.6, 0.6, 50);
		until(200, () -> platform(near, platform -> platform.sequence().beat(0f)) > 60);
		shot("c0_night");
		command("time set noon");
		rests(near);
		cut();
		command("gamemode survival @a");
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarkBlocks.PLATFORM));
			p.getInventory().setItem(3, new ItemStack(StarkBlocks.STATION));
		});
		stand(near.getX() - 6.5, near.getZ() + 6.5, 180, 10);
		ctx.waitTicks(20);
		shot("d0_in_hand");
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			level(l -> {
				if (there(l, next) != null) l.removeBlock(next, false);
				FloorItem.set(FloorPlan.PLATFORM, l, next, facing);
				for (SuitPiece piece : SuitPiece.values()) there(l, next).hang(stack(Phase1Suits.MARK_VI, piece));
				return 0;
			});
			stand(next.getX() + 0.5, next.getZ() + 5.5, 180, 45);
			ctx.waitTicks(10);
			shot("e_" + facing);
		}
	}

	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		if (only.isEmpty() || only.contains("mark3")) third("mark3", Phase1Suits.MARK_III);
		if (only.isEmpty() || only.contains("mark1")) third("mark1", Phase1Suits.MARK_I);
		if (only.isEmpty() || only.contains("eyes")) ownEyes();
	}

	/** Seen from the side, on then off. */
	private void third(String name, SuitDefinition suit) {
		workshop(suit);
		camera(32, 5, 2.4, 1, 50);
		Film film = Film.start(ctx, "platform_" + name).roll(6);
		starts();
		film.until(300, () -> !runs(near)).roll(16).stop();
		check("the " + suit.id() + " is on", dressed());
		film = Film.start(ctx, "platform_" + name + "_off").roll(6);
		starts();
		film.until(300, () -> !runs(near)).roll(16).stop();
		check("the " + suit.id() + " is off", on(Doll.NAME) == 0 && has(near, suit, SuitPiece.values()));
	}

	/** Through the eyes of whoever stands there, with what is on their screen. */
	private void ownEyes() {
		cut();
		sp.getServer().runOnServer(s -> Doll.with(s, s.getPlayerList()::remove));
		clean();
		command("fill 48 " + (y - 1) + " -14 82 " + (y - 1) + " 14 minecraft:light_gray_concrete");
		command("gamemode survival @a");
		ready(near, Phase1Suits.MARK_III, SuitPiece.values());
		stand(near.getX() + 0.8, near.getZ() + 0.1, 40, 60);
		ctx.getInput().resizeWindow(1280, 720);
		ctx.waitTicks(20);
		Film film = Film.start(ctx, "platform_eyes").roll(6);
		ctx.getInput().pressKey(options -> options.keyUse);
		film.until(20, () -> runs(near));
		film.until(300, () -> !runs(near)).roll(30).stop();
		ctx.getInput().resizeWindow(854, 480);
		check("it is on", wears(Phase1Suits.MARK_III, SuitPiece.values()));
		double[] at = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return new double[] {p.getX() - near.getX() - 0.5, p.getZ() - near.getZ() - 0.5, p.getYRot()};
		});
		check("brought to the middle, looking at the entrance (" + at[0] + ", " + at[1] + ", " + at[2] + ")", Math.hypot(at[0], at[1]) < 0.05 && Math.abs(net.minecraft.util.Mth.wrapDegrees(at[2])) < 1);
	}

	// ------------------------------------------------------------------------------------------------ the game stops

	private void beforeStopping() {
		halfway(false);
		counted("before stopping", SUIT, 1);
	}

	private void afterStopping() {
		places = List.of(near, next);
		sp.getConnection().waitForChunksRender();
		count();
		check("the game stopped halfway and started again: " + least + " pieces", least == SUIT && fewest == 1);
		check("it ends one way or the other", rests(near));
		counted("since", SUIT, 1);
		inTheMiddle(near);
		press();
		check("and works again", until(20, () -> runs(near)) && rests(near) && (wears(Phase1Suits.MARK_III, SuitPiece.values()) || has(near, Phase1Suits.MARK_III, SuitPiece.values())));
		counted("again", SUIT, 1);
		level(l -> l.destroyBlock(near, true));
		ctx.waitTicks(3);
		back("it still knows its floor", near);
		counted("and broken", SUIT, 1);
	}
}
