package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase2.ability.SuitCall;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitAloft;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

/** The charging station and the suits that come from one, wherever it is. The parts of every suit are counted at the end of every tick. */
final class StationScenes extends HeroScenes {

	/** Parts of a whole suit, a chestplate being five. */
	private static final int SUIT = 8;
	private static final int FAR = 600;
	private static volatile int least, most;
	private static volatile List<BlockPos> places = List.of();
	private static String counted = "", odd = "";
	private static boolean counting;

	private final BlockPos near, second, third, far;
	/** Name of the picture of the panel, for the next click. */
	private String panel;

	private StationScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		near = new BlockPos(60, y, -4);
		second = new BlockPos(64, y, -4);
		third = new BlockPos(56, y, -4);
		far = new BlockPos(60 + FAR, y, 0);
		places = List.of(near, second, third, far);
	}

	static void play(ClientGameTestContext ctx) {
		int ground, failures;
		TestWorldSave save;
		if (!counting) ServerTickEvents.END_SERVER_TICK.register(server -> {
			int n = everywhere(server.overworld());
			if (n < least || n > most) odd = counted;
			least = Math.min(least, n);
			most = Math.max(most, n);
		});
		counting = true;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			StationScenes scenes = new StationScenes(ctx, sp, ground);
			scenes.stage();
			String part = Played.part("");
			if (part.isEmpty() || part.equals("block")) scenes.block();
			if (part.isEmpty() || part.equals("calls")) scenes.calls();
			if (part.isEmpty() || part.equals("trouble")) scenes.trouble();
			if (part.isEmpty() || part.equals("apart")) scenes.apart();
			if (part.isEmpty() || part.equals("mishaps")) scenes.mishaps();
			if (part.equals("look")) scenes.look();
			if (part.equals("bodies")) scenes.bodies();
			if (part.equals("dark")) scenes.dark();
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
			StationScenes scenes = new StationScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ counting

	private static int everywhere(ServerLevel overworld) {
		ServerLevel nether = overworld.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
		return parts(overworld) + (nether == null ? 0 : carried(nether));
	}

	/** Whoever they belong to: some change hands here. */
	private static int parts(ServerLevel level) {
		int stationed = 0, transit = Stations.of(level).inTransit().mapToInt(StationScenes::one).sum(), carried = carried(level);
		for (BlockPos at : places) {
			if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) {
				for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) for (KnownStation station : Stations.of(level).of(p.getUUID())) if (station.pos().equals(at)) stationed += Integer.bitCount(station.mask());
			} else if (level.getBlockEntity(at) instanceof SuitStationBlockEntity there) for (SuitPiece piece : SuitPiece.values()) stationed += one(there.piece(piece));
		}
		counted = stationed + " in stations, " + transit + " on their way, " + carried + " in the world";
		return stationed + transit + carried;
	}

	static int carried(ServerLevel level) {
		int n = 0;
		for (ServerPlayer p : level.players()) for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += one(p.getInventory().getItem(i));
		for (SuitSentry suit : level.getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved())) for (SuitPiece piece : SuitPiece.values()) n += one(suit.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)));
		for (FlyingSuitPiece piece : level.getEntities(Phase2Entities.FLYING_SUIT_PIECE, e -> !e.isRemoved())) n += one(piece.getItem());
		for (ItemEntity item : level.getEntities(EntityTypes.ITEM, e -> !e.isRemoved())) n += one(item.getItem());
		return n;
	}

	static int one(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && piece.suit().isAutonomous() ? SuitParts.of(stack).size() * stack.getCount() : 0;
	}

	private void count(int suits) {
		ctx.waitTicks(2);
		least = most = suits * SUIT;
	}

	private void whole(String what, int suits) {
		int now = level(StationScenes::everywhere);
		check(what + ": " + suits + " suit(s) at every tick (" + least + " to " + most + " parts, now " + now + ")" + (least == most ? "" : " " + odd), least == suits * SUIT && most == suits * SUIT && now == suits * SUIT);
		least = most = suits * SUIT;
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("gamerule immediate_respawn true");
		command("gamemode survival @a");
		command("time set noon");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		clean();
	}

	/** Nothing left of what came before. */
	private void clean() {
		command("kill @e[type=!minecraft:player]");
		for (BlockPos at : List.of(near, second, third)) {
			remove(at);
			set(at.north(), "air");
			set(at.north(2), "air");
			set(at.west(), "air");
			set(at.west(2), "air");
		}
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.getInventory().clearContent();
		});
		stand(60.5, 0.5, 180, 10);
		refill();
	}

	/** Without its pieces on the ground. */
	private void remove(BlockPos at) {
		level(l -> {
			if (l.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPart part : SuitPart.values()) while (!station.release(part).isEmpty()) ;
			return l.removeBlock(at, false);
		});
	}

	private void stand(double x, double z, float yaw, float pitch) {
		command("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(15);
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T station(BlockPos at, Function<SuitStationBlockEntity, T> what) {
		return level(l -> what.apply((SuitStationBlockEntity) l.getBlockEntity(at)));
	}

	private boolean holds(BlockPos at, boolean whole) {
		return station(at, s -> whole ? s.isWhole() : s.isEmpty());
	}

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private void hold(ItemStack with, java.util.function.Consumer<ServerPlayer> then, boolean crouching) {
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, with);
			p.setShiftKeyDown(crouching);
			then.accept(p);
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(1);
	}

	/** Puts one down there, as a player does. */
	private void place(BlockPos at) {
		hold(new ItemStack(StarkBlocks.STATION), p -> p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false))), false);
	}

	/** Clicks on the suit, at the height of its chest. */
	private void use(BlockPos at, ItemStack with, boolean crouching) {
		hold(with, p -> {
			BlockPos upper = at.above();
			var hit = new BlockHitResult(Vec3.atCenterOf(upper), Direction.SOUTH, upper, false);
			BlockState state = p.level().getBlockState(upper);
			if (with.isEmpty() || !state.useItemOn(with, p.level(), p, InteractionHand.MAIN_HAND, hit).consumesAction()) state.useWithoutItem(p.level(), p, hit);
		}, crouching);
	}

	/** Enchanted and worn, to be recognised. */
	static ItemStack marked(ServerLevel level, SuitDefinition suit, SuitPiece piece, long charge) {
		ItemStack stack = new ItemStack(Phase1Items.piece(suit, piece));
		stack.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 2);
		stack.setDamageValue(20 + piece.ordinal());
		SuitCharge.set(stack, charge);
		return stack;
	}

	/** Nothing changed but its battery. */
	private static boolean same(ServerLevel level, SuitDefinition suit, SuitPiece piece, ItemStack now) {
		ItemStack bare = now.copy();
		SuitCharge.forget(bare);
		return ItemStack.matches(bare, marked(level, suit, piece, StarkPower.SUIT_CAPACITY));
	}

	private void fill(BlockPos at, SuitDefinition suit, long charge) {
		server(p -> {
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(marked(p.level(), suit, piece, charge));
			if (!((SuitStationBlockEntity) p.level().getBlockEntity(at)).accept(p.getUUID(), pieces)) McuMod.LOGGER.error("[check] FAIL the station refused the suit");
		});
		ctx.waitTicks(1);
	}

	private boolean intact(SuitDefinition suit, Function<SuitPiece, ItemStack> where) {
		return level(l -> {
			for (SuitPiece piece : SuitPiece.values()) if (!same(l, suit, piece, where.apply(piece))) return false;
			return true;
		});
	}

	private boolean intact(SuitDefinition suit, SuitSentry sentry) {
		return sentry != null && intact(suit, piece -> sentry.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)));
	}

	private boolean intact(SuitDefinition suit, BlockPos at) {
		return intact(suit, piece -> level(l -> ((SuitStationBlockEntity) l.getBlockEntity(at)).piece(piece)));
	}

	private boolean worn(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem item) || item.suit() != suit) return false;
			return !SuitParts.isShare(p.getItemBySlot(EquipmentSlot.CHEST));
		});
	}

	private SuitSentry sentry() {
		return level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved()).stream().findFirst().orElse(null));
	}

	private boolean stands() {
		return sentry() != null;
	}

	private boolean travels(int suits) {
		return level(l -> Stations.of(l).travelling(player(l)).size()) == suits;
	}

	private static UUID player(ServerLevel level) {
		return level.getServer().getPlayerList().getPlayers().getFirst().getUUID();
	}

	private boolean loaded(BlockPos pos) {
		return level(l -> l.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null);
	}

	/** The key, once it is ready again. */
	private void call() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		ctx.waitTicks(2);
		tap(Keys.SLOT_5, 2);
	}

	private Stations.Answer answers(SuitDefinition suit) {
		return sp.getServer().computeOnServer(s -> SuitCall.answers(s.getPlayerList().getPlayers().getFirst(), suit).answer());
	}

	private String overlay() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof net.minecraft.network.chat.Component text ? text.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private long charge(BlockPos at) {
		return station(at, s -> SuitCharge.get(s.chest()));
	}

	private void camera(double x, double up, double z, double yaw, double pitch) {
		command("gamemode spectator @a");
		command("tp @a " + x + " " + (y + up) + " " + z + " " + yaw + " " + pitch);
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(34);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(12);
	}

	private void shown(boolean hud) {
		ctx.runOnClient(mc -> {
			if (mc.gui.hud.isHidden() == hud) mc.gui.hud.toggle();
		});
	}

	/** The camera that faces the player moves away from what is behind them. */
	private void aside() {
		ctx.runOnClient(mc -> {
			mc.player.setYRot(mc.player.getYRot() - 50);
			mc.player.setXRot(4);
		});
		shown(false);
		ctx.waitTicks(1);
	}

	/** From there, whatever the player does. They do not move meanwhile, and are not in the picture. */
	private void film(double x, double up, double z, double yaw, double pitch) {
		film(x, up, z, yaw, pitch, 40);
	}

	private void film(double... c) {
		film(c[0], c[1], c[2], c[3], c[4], (int) c[5]);
	}

	private void film(double x, double up, double z, double yaw, double pitch, int fov) {
		String eye = "minecraft:armor_stand " + x + " " + (y + up) + " " + z;
		command("summon " + eye + " {Marker:1b,Invisible:1b,NoGravity:1b,Rotation:[" + yaw + "f," + pitch + "f]}");
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.ARMOR_STAND) mc.setCameraEntity(e);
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
		command("kill @e[type=minecraft:armor_stand]");
	}

	private void down() {
		ctx.runOnClient(mc -> {
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		command("gamemode survival @a");
	}

	// ------------------------------------------------------------------------------------------------ the block

	private void block() {
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase3Suits.MARK_39, com.mcumod.phases.warmachine.WarMachine.SUIT, Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase3Suits.MARK_45, Phase3Suits.MARK_46, Phase3Suits.MARK_47)) check(suit.id() + " goes on its own", suit.isAutonomous());
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase2Suits.HULKBUSTER, Phase3Suits.MARK_50, Phase3Suits.MARK_85)) check(suit.id() + " does not", !suit.isAutonomous());
		place(near);
		check("two blocks, looking at the player", level(l -> l.getBlockState(near).is(StarkBlocks.STATION) && l.getBlockState(near).getValue(SuitStationBlock.FACING) == Direction.SOUTH
				&& l.getBlockState(near.above()).is(StarkBlocks.STATION)));
		check("it is its owner's, and known", test(p -> Stations.of(p.level()).of(p.getUUID()).stream().anyMatch(s -> s.pos().equals(near) && s.isEmpty())));
		pictures("a0_empty");

		count(0);
		use(near, new ItemStack(Phase1Items.piece(Phase2Suits.HULKBUSTER, SuitPiece.HELMET)), false);
		check("a suit that has no business there is refused: " + overlay(), holds(near, false) && test(p -> !p.getMainHandItem().isEmpty()));
		server(p -> p.getInventory().clearContent());
		for (SuitPiece piece : SuitPiece.values()) {
			if (piece == SuitPiece.HELMET) {
				use(near, ItemStack.EMPTY, false);
				check("it does not open before it is whole: " + overlay(), !stands() && !holds(near, true));
			}
			ItemStack stack = level(l -> marked(l, Phase2Suits.MARK_43, piece, 20_000));
			use(near, stack, false);
			check("the " + piece + " is hung, out of the hand", test(p -> p.getMainHandItem().isEmpty()) && station(near, s -> !s.piece(piece).isEmpty()));
		}
		use(near, new ItemStack(Phase1Items.piece(Phase3Suits.MARK_46, SuitPiece.BOOTS)), false);
		check("one suit at a time: " + overlay(), test(p -> !p.getMainHandItem().isEmpty()));
		server(p -> p.getInventory().clearContent());
		count(1);
		check("a whole suit, as it was", holds(near, true) && intact(Phase2Suits.MARK_43, near));
		check("known from afar", test(p -> Stations.of(p.level()).of(p.getUUID()).stream().anyMatch(s -> s.suit().equals("mark43") && s.whole() && s.charge() == 20_000)));
		check("63 % on its tooltip: " + tooltip(126_000), tooltip(126_000).contains("63"));
		current();

		// Somebody else's.
		command("data merge block " + near.getX() + " " + near.getY() + " " + near.getZ() + " {owner:[I;1,2,3,4],owner_name:\"Steve\"}");
		station(near, s -> s.pay(0)); // tells everybody
		check("known as somebody else's", level(l -> Stations.of(l).of(player(l)).isEmpty()));
		use(near, ItemStack.EMPTY, false);
		String said = overlay();
		use(near, ItemStack.EMPTY, true);
		check("somebody else is told whose it is: " + said, said.contains("Steve") && holds(near, true) && !stands());
		command("data merge block " + near.getX() + " " + near.getY() + " " + near.getZ() + " {owner:[I;" + ints() + "],owner_name:\"Tony\"}");
		ctx.waitTicks(5);

		inAndOut();

		for (int i = 0; i < 4; i++) {
			use(near, ItemStack.EMPTY, true);
			// Out of the hand, that the next one needs empty.
			server(p -> {
				ItemStack piece = p.getMainHandItem().copyAndClear();
				if (piece.getItem() instanceof MarkSuitPieceItem item) p.getInventory().setItem(20 + item.piece().ordinal(), piece);
			});
		}
		check("crouching: the four pieces are back", holds(near, false) && test(p -> p.getInventory().getNonEquipmentItems().stream().mapToInt(StationScenes::one).sum() == SUIT));
		whole("taken back", 1);
		server(p -> p.getInventory().clearContent());
		fill(near, Phase2Suits.MARK_43, 50_000);
		count(1);
		breakIt(near.above(), "minecraft:netherite_pickaxe", 1);
		remove(near);
		command("kill @e[type=minecraft:item]");
		server(p -> p.getInventory().clearContent());
		place(near);
		fill(near, Phase2Suits.MARK_43, 50_000);
		count(1);
		command("gamemode creative @a");
		breakIt(near.above(), "air", 0);
		command("gamemode survival @a");
		clean();
		shares();
	}

	private String ints() {
		int[] id = level(l -> net.minecraft.core.UUIDUtil.uuidToIntArray(player(l)));
		return id[0] + "," + id[1] + "," + id[2] + "," + id[3];
	}

	private String tooltip(long charge) {
		return ctx.computeOnClient(mc -> {
			ItemStack chest = new ItemStack(Phase1Items.piece(Phase2Suits.MARK_43, SuitPiece.CHEST));
			SuitCharge.set(chest, charge);
			return String.join(" | ", chest.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream().map(net.minecraft.network.chat.Component::getString).toList());
		});
	}

	private void breakIt(BlockPos at, String tool, int blocks) {
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, tool.equals("air") ? ItemStack.EMPTY : new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
			p.gameMode.destroyBlock(at);
		});
		ctx.waitTicks(3);
		int dropped = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return p.level().getEntities(EntityTypes.ITEM, e -> !e.isRemoved()).stream().map(ItemEntity::getItem).filter(i -> i.is(StarkBlocks.STATION.asItem())).mapToInt(ItemStack::getCount).sum()
					+ p.getInventory().getNonEquipmentItems().stream().filter(i -> i.is(StarkBlocks.STATION.asItem())).mapToInt(ItemStack::getCount).sum();
		});
		check("broken from the top: both halves are gone, " + dropped + " station(s) back", dropped == blocks && level(l -> l.getBlockState(near).isAir() && l.getBlockState(near.above()).isAir()));
		check("and forgotten", test(p -> Stations.of(p.level()).of(p.getUUID()).isEmpty()));
		whole("broken", 1);
	}

	/** The current that comes in, where it goes, and what shows it. */
	private void current() {
		check("no socket in front, on top or below", level(l -> EnergyStorage.SIDED.find(l, near, Direction.SOUTH) == null && EnergyStorage.SIDED.find(l, near, Direction.UP) == null && EnergyStorage.SIDED.find(l, near, Direction.DOWN) == null));
		check("one behind and on both sides", level(l -> EnergyStorage.SIDED.find(l, near, Direction.NORTH) != null && EnergyStorage.SIDED.find(l, near, Direction.EAST) != null && EnergyStorage.SIDED.find(l, near, Direction.WEST) != null));
		long before = charge(near);
		ctx.waitTicks(20);
		check("no current: nothing moves, no light", charge(near) == before && !station(near, SuitStationBlockEntity::isLive));
		pictures("a1_low_no_current");

		set(near.west(), "comparator[facing=east]");
		set(near.north(), "mcu:stark_cable");
		set(near.north(2), "mcu:arc_generator[facing=north,reactor=4]");
		ctx.waitTicks(20);
		long[] from = level(l -> new long[] {SuitCharge.get(((SuitStationBlockEntity) l.getBlockEntity(near)).chest()), l.getGameTime()});
		ctx.waitTicks(40);
		long[] to = level(l -> new long[] {SuitCharge.get(((SuitStationBlockEntity) l.getBlockEntity(near)).chest()), l.getGameTime()});
		double rate = (to[0] - from[0]) / (double) (to[1] - from[1]);
		check("the suit gains " + rate + " FE/t", rate == StarkPower.STATION_RATE);
		check("the client knows", ctx.computeOnClient(mc -> mc.level.getBlockEntity(near) instanceof SuitStationBlockEntity s && s.isLive() && s.isCharging()));
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(near)).chest(), 16_000);
			return 0;
		});
		pictures("a2_low");
		int low = comparator();
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(near)).chest(), StarkPower.SUIT_CAPACITY - 2_000);
			return 0;
		});
		ctx.waitTicks(40);
		int full = comparator();
		check("full: it says nothing more of its charge, and its buffer fills", charge(near) == StarkPower.SUIT_CAPACITY && station(near, s -> intact43(s)) && station(near, SuitStationBlockEntity::energy) > StarkPower.STATION_CAPACITY / 2);
		check("the comparator reads it: " + low + " then " + full, low >= 1 && low <= 5 && full == 15);
		pictures("a3_full");
		camera(64, 1.2, -8.5, 37, 17);
		shot("a4_back_with_cable");
		down();
		stand(60.5, 0.5, 180, 10);
		set(near.west(), "air");
		set(near.north(2), "air");
		set(near.north(), "air");
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(near)).chest(), 100_000);
			return 0;
		});
	}

	/** Only the home it remembers sets it apart from a new one. */
	private static boolean intact43(SuitStationBlockEntity station) {
		ItemStack chest = station.chest().copy(), fresh = marked((ServerLevel) station.getLevel(), Phase2Suits.MARK_43, SuitPiece.CHEST, StarkPower.SUIT_CAPACITY);
		SuitCharge.setHome(fresh, SuitCharge.home(chest));
		return ItemStack.matches(chest, fresh);
	}

	private int comparator() {
		ctx.waitTicks(6);
		return level(l -> l.getBlockState(near.west()).getBlock() instanceof ComparatorBlock && l.getBlockEntity(near.west()) instanceof ComparatorBlockEntity c ? c.getOutputSignal() : -1);
	}

	private void inAndOut() {
		stand(60.5, -1.2, 180, 5);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		use(near, ItemStack.EMPTY, false);
		check("the suit opens where it is", stands() && sentry().dock() != null && holds(near, false));
		ctx.waitTicks(12);
		shot("b0_stepping_in");
		until(100, () -> worn(Phase2Suits.MARK_43));
		ctx.waitTicks(3);
		check("closed on its owner, on the platform", worn(Phase2Suits.MARK_43) && !stands() && test(p -> Math.abs(p.getX() - 60.5) < 0.1 && Math.abs(p.getZ() + 3.5) < 0.1 && Math.abs(p.getY() - y - SuitStationBlock.FLOOR) < 0.05));
		ctx.waitTicks(60);
		check("who stays there stays in it", worn(Phase2Suits.MARK_43));
		whole("stepped in", 1);

		stand(60.5, -0.5, 180, 5);
		camera3(CameraType.THIRD_PERSON_FRONT);
		command("tp @a 60.5 " + (y + SuitStationBlock.FLOOR) + " -3.5 180 5");
		until(60, this::stands);
		aside();
		check("standing on it is enough: it opens", stands() && !worn(Phase2Suits.MARK_43));
		ctx.waitTicks(8);
		shot("b1_stepping_out");
		ctx.waitTicks(8);
		shot("b2_stepping_out");
		until(80, () -> !stands());
		ctx.waitTicks(5);
		shot("b3_parked");
		shown(true);
		check("the suit is parked, its owner in front of it (" + playerZ() + ")", holds(near, true) && !stands() && playerZ() > -2.6 && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
		check("nothing of it changed", intact(Phase2Suits.MARK_43, near));
		whole("stepped out", 1);
		check("it remembers this station", station(near, s -> SuitCharge.home(s.chest())).pos().equals(near));

		// Changes their mind halfway.
		stand(60.5, -1.2, 180, 5);
		use(near, ItemStack.EMPTY, false);
		ctx.waitTicks(8);
		stand(60.5, 12.5, 180, 5);
		until(80, () -> !stands());
		check("nobody got in: it closes and is parked again", holds(near, true) && !stands());
		whole("left halfway", 1);
		stand(60.5, 0.5, 180, 10);
		camera3(CameraType.FIRST_PERSON);
	}

	private void camera3(CameraType type) {
		ctx.runOnClient(mc -> mc.options.setCameraType(type));
	}

	/** The battery follows the torso, and its owner fills it. */
	private void shares() {
		check("the battery stays with the torso", level(l -> {
			ItemStack chest = new ItemStack(Phase1Items.piece(Phase2Suits.MARK_42, SuitPiece.CHEST));
			SuitCharge.set(chest, 70_000);
			ItemStack glove = SuitParts.take(chest, SuitPart.LEFT_GLOVE), torso = SuitParts.take(chest, SuitPart.TORSO);
			boolean apart = !SuitCharge.isIn(glove) && !SuitCharge.isIn(chest) && SuitCharge.get(torso) == 70_000 && SuitCharge.get(chest) == 0;
			ItemStack whole = SuitParts.join(SuitParts.join(torso, glove), chest);
			return apart && !SuitParts.isShare(whole) && SuitCharge.get(whole) == 70_000;
		}));
		server(p -> {
			dress(p, Phase2Suits.MARK_43);
			SuitCharge.set(p.getItemBySlot(EquipmentSlot.CHEST), 100_000);
		});
		ctx.waitTicks(45);
		long[] from = regained();
		ctx.waitTicks(200);
		long[] to = regained();
		double rate = (to[0] - from[0]) / (double) (to[1] - from[1]);
		check("worn by Iron Man it regains " + rate + " FE/t", rate >= 16 && rate <= 18); // full in ten minutes
		clean();
	}

	private long[] regained() {
		return sp.getServer().computeOnServer(s -> new long[] {SuitCharge.get(s.getPlayerList().getPlayers().getFirst().getItemBySlot(EquipmentSlot.CHEST)), s.overworld().getGameTime()});
	}

	// ------------------------------------------------------------------------------------------------ calls

	private void calls() {
		place(near);
		fill(near, Phase2Suits.MARK_43, 100_000);
		count(1);
		stand(80.5, -3.5, 90, -25);
		film(86.5, 1.5, 3, 128, -12);
		check("it would come", answers(Phase2Suits.MARK_43) == Stations.Answer.COMING && answers(Phase3Suits.MARK_46) == Stations.Answer.NONE);
		call();
		String said = overlay();
		until(100, () -> travels(1));
		check("called from 20 blocks: it leaves (" + said + ")", travels(1) && holds(near, false));
		call();
		check("a second call sends nothing else: " + overlay(), answers(null) == Stations.Answer.ON_ITS_WAY);
		// In front of the camera.
		until(120, () -> level(l -> !l.getEntities(Phase2Entities.SUIT_FLIGHT, e -> e.piece(EquipmentSlot.CHEST) != null && e.getX() > 70).isEmpty()));
		ctx.waitTicks(12);
		shot("c0_from_the_sky");
		ctx.waitTicks(10);
		shot("c1_from_the_sky");
		// It may have landed by now: a picture takes as long as it takes.
		int seen = level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved()).size() + l.getEntities(Phase2Entities.SUIT_FLIGHT, e -> !e.isRemoved() && e.getX() > 70).size());
		check("coming down or standing, never both (" + seen + ")", seen <= 1);
		until(200, this::stands);
		cut();
		stand(80.5, -3.5, 90, 0);
		camera3(CameraType.THIRD_PERSON_FRONT);
		ctx.waitTicks(50); // it walks up to its owner first
		aside();
		shot("c2_landed");
		shown(true);
		SuitSentry suit = sentry();
		check("it stands next to its owner (" + (suit == null ? "nowhere" : level(l -> suit.distanceTo(l.players().getFirst()))) + ")", suit != null && level(l -> suit.distanceTo(l.players().getFirst()) < 7));
		check("the very same", intact(Phase2Suits.MARK_43, suit));
		long left = level(l -> SuitCharge.get(suit.getItemBySlot(EquipmentSlot.CHEST)));
		// Once it is there it stands guard, for one a tick.
		check("the way cost " + (100_000 - left) + " FE", 100_000 - left >= 1190 && 100_000 - left <= 1300);
		whole("called", 1);

		check("sent back to the station it knows", level(l -> Stations.of(l).home(suit).equals(near) && Stations.of(l).sendBack(l, suit)));
		check("gone from here", !stands() && travels(1));
		until(300, () -> holds(near, true));
		check("and parked there", holds(near, true) && travels(0) && intact(Phase2Suits.MARK_43, near));
		whole("sent back", 1);

		// Too low, and the player is told.
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(near)).chest(), 1_100);
			return 0;
		});
		stand(80.5, -3.5, 90, 0);
		station(near, s -> s.pay(0));
		call();
		String why = overlay();
		ctx.waitTicks(60);
		check("too low to come: " + why, answers(Phase2Suits.MARK_43) == Stations.Answer.NO_CHARGE && why.contains("1 %") && why.contains("2 %") && holds(near, true) && travels(0) && !stands());
		check("JARVIS says it too: " + order("call mark 43"), order("call mark 43").contains("charge"));
		whole("refused", 1);
		clean();

		// On an armour stand.
		server(p -> {
			var stand = new net.minecraft.world.entity.decoration.ArmorStand(p.level(), 63.5, y, 3.5);
			stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Phase1Items.piece(Phase2Suits.MARK_42, SuitPiece.CHEST)));
			p.level().addFreshEntity(stand);
		});
		ctx.waitTicks(3);
		call();
		check("an armour stand sends nothing any more: " + overlay(), overlay().contains("station") && level(l -> l.getEntities(Phase2Entities.FLYING_SUIT_PIECE, e -> true).isEmpty()));
		clean();

		mark42();
		farAway();
	}

	private String order(String words) {
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		ctx.waitTicks(15);
		ctx.runOnClient(mc -> {
			com.mcumod.client.config.ClientSettings.get().assistant = com.mcumod.client.assistant.Assistant.JARVIS;
			com.mcumod.client.config.ClientSettings.get().listening = false;
			com.mcumod.client.assistant.AssistantHud.clear();
			mc.player.connection.sendCommand("jarvis " + words);
		});
		String[] said = {""};
		until(60, () -> {
			String last = ctx.computeOnClient(mc -> com.mcumod.client.assistant.AssistantHud.last());
			if (last != null) said[0] = last;
			return last != null;
		});
		server(p -> Gear.set(p, GearSlot.FACE, ItemStack.EMPTY));
		return said[0];
	}

	private void mark42() {
		place(near);
		fill(near, Phase2Suits.MARK_42, 100_000);
		count(1);
		stand(60.5, 4.5, 180, 5);
		camera3(CameraType.THIRD_PERSON_FRONT);
		call();
		ctx.waitTicks(18);
		check("the Mark 42 comes part by part", level(l -> l.getEntities(Phase2Entities.FLYING_SUIT_PIECE, e -> true).size()) >= 3);
		shot("c3_mark42_from_a_station");
		until(120, () -> worn(Phase2Suits.MARK_42));
		check("and is on, the station empty", worn(Phase2Suits.MARK_42) && holds(near, false));
		check("nothing of it changed", intact(Phase2Suits.MARK_42, piece -> level(l -> l.players().getFirst().getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)))));
		long left = level(l -> SuitCharge.get(l.players().getFirst().getItemBySlot(EquipmentSlot.CHEST)));
		check("the way cost " + (100_000 - left) + " FE, less what its owner gave back since its torso came", 100_000 - left > 100 && 100_000 - left < 1_200);
		whole("Mark 42 called", 1);
		clean();
	}

	private void farAway() {
		command("forceload add " + far.getX() + " " + far.getZ());
		until(200, () -> loaded(far));
		stand(far.getX() + 0.5, 4.5, 180, 10);
		ctx.waitTicks(20);
		place(far);
		fill(far, Phase2Suits.MARK_43, 100_000);
		count(1);
		stand(60.5, 0.5, 180, -15);
		command("forceload remove all");
		until(600, () -> !loaded(far));
		check("a station " + FAR + " blocks away, whose land is not loaded", !loaded(far));
		whole("left there", 1);
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		ctx.waitTicks(60);
		List<SuitReport.Entry> suits = ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.SUIT_REPORT, SuitReport.NONE).suits());
		check("the glasses know it: " + suits, suits.size() == 1 && suits.getFirst().place() == SuitReport.Place.STATION && suits.getFirst().charge() == 50 && suits.getFirst().at().equals(far) && suits.getFirst().pieces() == 4);
		camera3(CameraType.FIRST_PERSON);
		shot("d0_glasses");
		check("looking at it loads nothing", !loaded(far));
		server(p -> Gear.set(p, GearSlot.FACE, ItemStack.EMPTY));
		camera3(CameraType.THIRD_PERSON_BACK);
		long started = level(ServerLevel::getGameTime);
		call();
		until(400, this::stands);
		SuitSentry suit = sentry();
		check("it comes from there, in " + (level(ServerLevel::getGameTime) - started) + " ticks", intact(Phase2Suits.MARK_43, suit) && level(l -> suit.distanceTo(l.players().getFirst()) < 7));
		long left = level(l -> SuitCharge.get(suit.getItemBySlot(EquipmentSlot.CHEST)));
		check("the way cost " + (100_000 - left) + " FE", 100_000 - left >= 6_900 && 100_000 - left <= 7_100);
		whole("called from afar", 1);
		until(400, () -> !loaded(far));
		check("the land there is let go", !loaded(far));
		check("back there, though nobody is", level(l -> Stations.of(l).sendBack(l, suit)));
		until(400, () -> travels(0));
		check("known to be there again", test(p -> Stations.of(p.level()).of(p.getUUID()).stream().anyMatch(s -> s.pos().equals(far) && s.whole())));
		whole("sent back afar", 1);
		until(400, () -> !loaded(far));
		check("saved with it (" + loaded(far) + ")", !loaded(far));

		stand(far.getX() + 0.5, 4.5, 180, 10);
		until(200, () -> loaded(far));
		check("and it is", intact(Phase2Suits.MARK_43, far));
		remove(far);
		place(far);
		fill(far, Phase2Suits.MARK_42, 100_000);
		count(1);
		stand(60.5, 0.5, 180, 5);
		until(600, () -> !loaded(far));
		camera3(CameraType.THIRD_PERSON_FRONT);
		call();
		until(400, () -> worn(Phase2Suits.MARK_42));
		check("a Mark 42 from as far, part by part", worn(Phase2Suits.MARK_42) && intact(Phase2Suits.MARK_42, piece -> level(l -> l.players().getFirst().getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)))));
		whole("Mark 42 from afar", 1);
		camera3(CameraType.FIRST_PERSON);
		stand(far.getX() + 0.5, 4.5, 180, 10);
		until(200, () -> loaded(far));
		remove(far);
		stand(60.5, 0.5, 180, 10);
		clean();
	}

	// ------------------------------------------------------------------------------------------------ what goes wrong

	/** A suit in the station, its owner 20 blocks away, and it is on its way. */
	private void underway() {
		clean();
		place(near);
		fill(near, Phase2Suits.MARK_43, 100_000);
		stand(80.5, -3.5, 90, 0);
		count(1);
		call();
		until(100, () -> travels(1));
	}

	private void trouble() {
		underway();
		remove(near);
		until(300, this::stands);
		check("its station broken on the way: it lands all the same", intact(Phase2Suits.MARK_43, sentry()));
		whole("station broken", 1);
		check("without a station it stays where it is", level(l -> !Stations.of(l).sendBack(l, l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst())) && stands());

		underway();
		until(300, this::stands);
		check("sent back", level(l -> Stations.of(l).sendBack(l, l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst())));
		remove(near);
		ctx.waitTicks(150);
		check("its station gone meanwhile: it is kept, not dropped", travels(1) && !stands());
		whole("no station left", 1);
		stand(66.5, 0.5, 180, 10);
		place(second);
		until(300, () -> holds(second, true));
		check("the next one is for it", intact(Phase2Suits.MARK_43, second) && travels(0));
		whole("a new station", 1);

		// Broken within the very tick of the call.
		clean();
		place(near);
		fill(near, Phase2Suits.MARK_43, 100_000);
		count(1);
		stand(80.5, -3.5, 90, 0);
		server(p -> {
			boolean comes = Stations.of(p.level()).call(p, Phase2Suits.MARK_43).answer() == Stations.Answer.COMING;
			p.level().destroyBlock(near, true);
			if (!comes) McuMod.LOGGER.error("[check] FAIL it did not answer");
		});
		ctx.waitTicks(200);
		check("broken as it is called: its pieces lie there", !stands() && travels(0) && level(l -> l.getEntities(EntityTypes.ITEM, e -> one(e.getItem()) > 0).size()) == 4);
		whole("broken in the same tick", 1);

		// Nowhere to land.
		clean();
		place(near);
		fill(near, Phase2Suits.MARK_43, 100_000);
		count(1);
		command("fill 70 " + (y - 1) + " -14 91 " + (y + 12) + " 7 minecraft:stone");
		command("fill 80 " + y + " -4 80 " + (y + 1) + " -4 minecraft:air");
		stand(80.5, -3.5, 90, 0);
		call();
		ctx.waitTicks(150);
		check("no room next to its owner: it waits up there", !stands() && travels(1));
		whole("no room", 1);
		command("fill 77 " + y + " -4 79 " + (y + 2) + " -4 minecraft:air");
		until(100, this::stands);
		check("room at last", intact(Phase2Suits.MARK_43, sentry()));
		level(l -> Stations.of(l).sendBack(l, l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst()));
		until(300, () -> holds(near, true));
		command("fill 77 " + y + " -4 79 " + (y + 2) + " -4 minecraft:stone");
		ctx.waitTicks(5);
		call();
		until(100, () -> travels(1));
		until(1200, () -> holds(near, true));
		check("none after a while: it goes back", holds(near, true) && travels(0) && intact(Phase2Suits.MARK_43, near));
		whole("never any room", 1);
		command("fill 70 " + y + " -14 91 " + (y + 12) + " 7 minecraft:air");
		command("fill 70 " + (y - 1) + " -14 91 " + (y - 1) + " 7 minecraft:grass_block");

		// Its owner is gone.
		underway();
		command("gamemode creative @a"); // the fall there would bring them back
		command("execute in minecraft:the_nether run tp @a 0.5 200 0.5");
		until(600, () -> travels(0));
		check("its owner in another dimension: it goes back", holds(near, true) && intact(Phase2Suits.MARK_43, near));
		whole("owner in another dimension", 1);
		command("execute in minecraft:overworld run tp @a 80.5 " + y + " -3.5 90 0");
		ctx.waitTicks(40);
		command("gamemode survival @a");
		underway();
		command("kill @a"); // back at once
		until(300, this::stands);
		check("its owner dead and back: it finds them", intact(Phase2Suits.MARK_43, sentry()) && level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst().distanceTo(l.players().getFirst()) < 7));
		whole("owner back", 1);
		underway();
		command("gamerule immediate_respawn false");
		command("kill @a");
		until(600, () -> travels(0));
		check("its owner dead: it goes back", holds(near, true) && intact(Phase2Suits.MARK_43, near));
		whole("owner dead", 1);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(40);
		command("gamerule immediate_respawn true");

		// Called again on its way back.
		underway();
		until(300, this::stands);
		level(l -> Stations.of(l).sendBack(l, l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst()));
		ctx.waitTicks(3);
		call();
		until(300, this::stands);
		check("called again on its way back: it turns round", intact(Phase2Suits.MARK_43, sentry()) && travels(0) && holds(near, false));
		whole("called back", 1);

		clean();
		camera3(CameraType.FIRST_PERSON);
	}

	// ------------------------------------------------------------------------------------------------ part by part

	private void watch() {
		ctx.runOnClient(mc -> Trajectories.start(places));
	}

	/** Every part was drawn once at every tick, and none of them jumped. */
	private void smooth(String what) {
		List<String> wrong = ctx.computeOnClient(mc -> Trajectories.stop());
		check(what + ": nothing jumps, vanishes or is seen twice (" + ctx.computeOnClient(mc -> Trajectories.summary()) + ")" + (wrong.isEmpty() ? "" : " " + wrong), wrong.isEmpty());
	}

	/** Crouches, opens the panel, and clicks on that part. */
	private void click(SuitPart part) {
		refill();
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 3);
		ctx.getInput().releaseKey(Keys.SNEAK);
		if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.SuitPartsScreen)) {
			check("the panel opens", false);
			return;
		}
		int row = List.of(SuitPart.HELMET, SuitPart.TORSO, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE, SuitPart.LEGS, SuitPart.BOOTS).indexOf(part);
		double[] spot = ctx.computeOnClient(mc -> {
			double scale = mc.getWindow().getGuiScale();
			int width = mc.getWindow().getGuiScaledWidth(), height = mc.getWindow().getGuiScaledHeight();
			return new double[]{((width - 250) / 2 + 130) * scale, (Math.max(4, (height - 196) / 2) + 30 + 18 * row) * scale};
		});
		ctx.getInput().setCursorPos(spot[0], spot[1]);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		if (panel != null) shot(panel);
		panel = null;
		tap(Keys.SLOT_5, 1);
	}

	private Set<SuitPart> on() {
		return sp.getServer().computeOnServer(s -> ModularSuit.worn(s.getPlayerList().getPlayers().getFirst()));
	}

	private Set<SuitPart> in(BlockPos at) {
		return station(at, SuitStationBlockEntity::parts);
	}

	private static Set<SuitPart> but(SuitPart... parts) {
		Set<SuitPart> all = EnumSet.allOf(SuitPart.class);
		for (SuitPart part : parts) all.remove(part);
		return all;
	}

	/** Those parts of a marked Mark 42, as they are when they are apart. */
	private static List<ItemStack> some(ServerLevel level, long charge, SuitPart... parts) {
		List<ItemStack> some = new ArrayList<>();
		for (SuitPart part : parts) {
			ItemStack piece = marked(level, Phase2Suits.MARK_42, part.piece(), charge);
			some.add(SuitParts.take(piece, part));
		}
		return some;
	}

	private void fill(BlockPos at, long charge, SuitPart... parts) {
		server(p -> {
			for (ItemStack part : some(p.level(), charge, parts)) {
				if (!((SuitStationBlockEntity) p.level().getBlockEntity(at)).accept(p.getUUID(), List.of(part))) McuMod.LOGGER.error("[check] FAIL the station refused a part");
			}
		});
		ctx.waitTicks(1);
	}

	private boolean wornIntact() {
		return worn(Phase2Suits.MARK_42) && intact(Phase2Suits.MARK_42, piece -> level(l -> l.players().getFirst().getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))));
	}

	private long wornCharge() {
		return level(l -> SuitCharge.get(l.players().getFirst().getItemBySlot(EquipmentSlot.CHEST)));
	}

	/** A station far away, holding these parts of a Mark 42, or all of it; nobody is there. */
	private void leaveFar(long charge, SuitPart... parts) {
		command("forceload add " + far.getX() + " " + far.getZ());
		until(200, () -> loaded(far));
		stand(far.getX() + 0.5, 4.5, 180, 10);
		ctx.waitTicks(20);
		remove(far);
		place(far);
		if (parts.length == 0) fill(far, Phase2Suits.MARK_42, charge);
		else fill(far, charge, parts);
		command("forceload remove all");
		stand(60.5, 0.5, 180, 5);
		until(600, () -> !loaded(far));
	}

	private void noFar() {
		stand(far.getX() + 0.5, 4.5, 180, 10);
		until(200, () -> loaded(far));
		remove(far);
		stand(60.5, 0.5, 180, 10);
		clean();
	}

	private void apart() {
		clean();
		place(near);
		fill(near, Phase2Suits.MARK_42, 100_000);
		count(1);

		// There and back, close by.
		stand(72.5, -3.5, 90, 0);
		ctx.waitTicks(10);
		watch();
		call();
		until(200, () -> worn(Phase2Suits.MARK_42));
		ctx.waitTicks(12);
		smooth("called part by part");
		int left = ctx.computeOnClient(mc -> Trajectories.departures()), there = ctx.computeOnClient(mc -> Trajectories.arrivals());
		check("each leaves the station on its own, and closes on its owner on its own (" + left + ", " + there + " different ticks)", left == SUIT && there >= 6);
		check("all of it is on", wornIntact() && holds(near, false));
		whole("called part by part", 1);
		watch();
		call();
		Set<Integer> held = new java.util.TreeSet<>();
		until(300, () -> {
			held.add(in(near).size());
			return holds(near, true);
		});
		ctx.waitTicks(12);
		smooth("back part by part");
		left = ctx.computeOnClient(mc -> Trajectories.departures());
		check("each leaves its owner on its own (" + left + " different ticks), and takes its place in turn: " + held, left >= 7 && held.size() >= 6);
		check("the station has it all, as it was", intact(Phase2Suits.MARK_42, near) && travels(0));
		whole("back part by part", 1);

		// One part alone, further than it flies in full view.
		stand(130.5, -3.5, 90, 0);
		camera3(CameraType.THIRD_PERSON_FRONT);
		ctx.waitTicks(20);
		long before = charge(near), share = StarkPower.call(130.5 - 60.5, 1);
		watch();
		panel = "e0_panel_from_afar";
		click(SuitPart.HELMET);
		until(200, () -> on().size() == 1);
		ctx.waitTicks(10);
		smooth("a helmet from 70 blocks");
		check("only the helmet came, the others stay in the station", on().equals(Set.of(SuitPart.HELMET)) && in(near).equals(but(SuitPart.HELMET)));
		check("the torso paid " + (before - charge(near)) + " FE for it, an eighth of the way (" + share + ")", before - charge(near) == share);
		whole("a helmet from 70 blocks", 1);
		click(SuitPart.RIGHT_ARM);
		until(200, () -> on().size() == 2);
		check("then the right arm", on().equals(Set.of(SuitPart.HELMET, SuitPart.RIGHT_ARM)) && in(near).equals(but(SuitPart.HELMET, SuitPart.RIGHT_ARM)));
		ctx.waitTicks(10);
		watch();
		click(SuitPart.HELMET);
		until(300, () -> in(near).contains(SuitPart.HELMET));
		smooth("the helmet goes back");
		check("sent off, the helmet goes back to the rest; the arm stays on", on().equals(Set.of(SuitPart.RIGHT_ARM)) && in(near).equals(but(SuitPart.RIGHT_ARM)) && test(p -> p.getInventory().getNonEquipmentItems().stream().noneMatch(i -> one(i) > 0)));
		whole("the helmet went back", 1);

		// Two trips of the same suit at once.
		call();
		until(300, () -> worn(Phase2Suits.MARK_42));
		check("the call brings what was missing", wornIntact() && holds(near, false));
		call();
		ctx.waitTicks(25);
		click(SuitPart.HELMET);
		until(400, () -> on().size() == 1 && in(near).size() == SUIT - 1);
		check("all sent off, and the helmet called back meanwhile: it turns round, the others are parked", on().equals(Set.of(SuitPart.HELMET)) && in(near).equals(but(SuitPart.HELMET)) && travels(0));
		whole("two trips at once", 1);
		click(SuitPart.HELMET);
		until(300, () -> holds(near, true));

		// On its way back, seen from the station.
		stand(130.5, -3.5, 90, 0);
		call();
		until(300, () -> worn(Phase2Suits.MARK_42));
		call();
		until(40, () -> on().isEmpty());
		stand(60.5, 4.5, 180, 0);
		watch();
		until(400, () -> holds(near, true));
		ctx.waitTicks(12);
		smooth("out of the sky into the station");
		check("parked, all of it", intact(Phase2Suits.MARK_42, near));
		whole("out of the sky into the station", 1);
		camera3(CameraType.FIRST_PERSON);
		clean();

		split();
		shortOf();
	}

	/** Helmet on, boots in the pack, arms in one station, the torso in another, the rest far away. */
	private void split() {
		leaveFar(0, SuitPart.LEGS, SuitPart.LEFT_GLOVE);
		place(near);
		place(second);
		fill(near, 100_000, SuitPart.TORSO, SuitPart.RIGHT_GLOVE);
		fill(second, 0, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM);
		server(p -> {
			List<ItemStack> mine = some(p.level(), 0, SuitPart.HELMET, SuitPart.BOOTS);
			p.setItemSlot(EquipmentSlot.HEAD, mine.getFirst());
			p.getInventory().setItem(12, mine.getLast());
		});
		count(1);
		check("a suit in five places", on().equals(Set.of(SuitPart.HELMET)) && in(near).size() == 2 && in(second).size() == 2);
		server(p -> Gear.set(p, GearSlot.FACE, ItemStack.EMPTY));
		call();
		until(500, () -> worn(Phase2Suits.MARK_42));
		check("one call gathers it all, as it was", wornIntact() && holds(near, false) && holds(second, false) && travels(0));
		long cost = StarkPower.call(level(l -> l.players().getFirst().position().distanceTo(Vec3.atBottomCenterOf(near))), 2) + StarkPower.call(level(l -> l.players().getFirst().position().distanceTo(Vec3.atBottomCenterOf(second))), 2)
				+ StarkPower.call(level(l -> l.players().getFirst().position().distanceTo(Vec3.atBottomCenterOf(far))), 2);
		long paid = 100_000 - wornCharge();
		check("its torso paid for all three stations, " + paid + " FE (" + cost + " less what its owner gave back)", paid <= cost && paid > 0);
		whole("gathered", 1);

		// A station that has some of it waits for the rest, and for nothing else.
		remove(second);
		place(second);
		stand(64.5, 1.5, 180, 5);
		click(SuitPart.LEGS);
		until(200, () -> travels(0) && on().size() == SUIT - 1 && in(near).size() + in(second).size() == 1);
		BlockPos with = in(near).isEmpty() ? second : near;
		stand(with == near ? 64.5 : 60.5, 1.5, 180, 5); // now the other is nearer
		click(SuitPart.HELMET);
		click(SuitPart.BOOTS);
		until(200, () -> in(with).size() == 3);
		check("the others join the first one, though another station is nearer", in(with).equals(Set.of(SuitPart.LEGS, SuitPart.HELMET, SuitPart.BOOTS)) && holds(with == near ? second : near, false));
		check("the rest of a suit that comes apart is not a place for another", level(l -> !with.equals(Stations.of(l).nearestFree(player(l), l, with))) && !station(with, s -> s.takes(Phase2Suits.MARK_43, SuitPart.ALL)));
		whole("some of it parked", 1);
		noFar();
	}

	/** Not enough for the way, or nothing to pay with. */
	private void shortOf() {
		place(near);
		fill(near, 0, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM);
		count(0);
		least = most = 2;
		stand(60.5, 0.5, 180, 10);
		click(SuitPart.RIGHT_ARM);
		ctx.waitTicks(4);
		String said = overlay();
		ctx.waitTicks(40);
		check("without its torso a part does not answer: " + said, said.contains("torso") && on().isEmpty() && in(near).size() == 2 && least == 2 && most == 2);
		fill(near, 60, SuitPart.TORSO);
		click(SuitPart.RIGHT_ARM);
		ctx.waitTicks(4);
		said = overlay();
		ctx.waitTicks(40);
		check("nor when that has nothing left: " + said, said.contains("of its charge left") && on().isEmpty() && in(near).size() == 3);
		clean();

		leaveFar(0, SuitPart.LEGS, SuitPart.BOOTS);
		place(near);
		fill(near, 1_500, SuitPart.TORSO, SuitPart.HELMET, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE);
		count(1);
		call();
		said = overlay();
		until(200, () -> on().size() == 6);
		ctx.waitTicks(60);
		check("enough for the near ones only: " + said, said.contains("stay behind") && on().equals(but(SuitPart.LEGS, SuitPart.BOOTS)) && travels(0) && !loaded(far));
		whole("enough for some", 1);
		noFar();
	}

	/** Everything that may happen while its parts are in as many places. */
	private void mishaps() {
		for (int at : new int[]{12, 30, 60}) {
			place(near);
			fill(near, Phase2Suits.MARK_42, 100_000);
			count(1);
			stand(130.5, -3.5, 90, 0);
			call();
			ctx.waitTicks(at);
			remove(near); // with whatever has not left yet, which is nothing
			until(400, () -> worn(Phase2Suits.MARK_42));
			check("its station broken " + at + " ticks after the call: it comes all the same", wornIntact());
			whole("station broken after " + at, 1);
			place(near);
			stand(130.5, -3.5, 90, 0);
			call();
			ctx.waitTicks(at);
			remove(near);
			ctx.waitTicks(200);
			int kept = level(l -> Stations.of(l).inTransit().mapToInt(StationScenes::one).sum());
			check("broken " + at + " ticks after they were sent off: " + kept + " parts are kept", kept + on().size() == SUIT || kept + carriedByPlayer() == SUIT);
			place(near);
			until(500, () -> holds(near, true));
			check("a new one has them all", intact(Phase2Suits.MARK_42, near) && travels(0));
			whole("station broken after they were sent off", 1);

			// Their owner leaves for another dimension, or dies.
			call();
			ctx.waitTicks(at);
			command("gamemode creative @a");
			command("execute in minecraft:the_nether run tp @a 0.5 200 0.5");
			until(900, () -> travels(0));
			int with = carriedByPlayer(), parked = in(near).size();
			check("owner in another dimension after " + at + " ticks: " + with + " with them, " + parked + " in the station", with + parked == SUIT);
			whole("another dimension, part by part", 1);
			command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
			ctx.waitTicks(40);
			command("gamemode survival @a");
			clean();

			place(near);
			fill(near, Phase2Suits.MARK_42, 100_000);
			count(1);
			stand(72.5, -3.5, 90, 0);
			command("gamerule immediate_respawn false");
			command("gamerule keep_inventory true");
			call();
			ctx.waitTicks(at / 2);
			command("kill @a");
			ctx.waitTicks(10);
			int fell = level(l -> l.getEntities(EntityTypes.ITEM, e -> !e.isRemoved()).stream().mapToInt(e -> one(e.getItem())).sum());
			whole("owner dead " + at / 2 + " ticks after the call, " + fell + " parts on the ground", 1);
			ctx.waitTicks(100); // their land is let go meanwhile, with what lies there
			ctx.runOnClient(mc -> mc.player.respawn());
			ctx.waitTicks(20);
			stand(66.5, 3.5, 180, 0);
			until(200, () -> level(StationScenes::everywhere) == SUIT);
			count(1);
			whole("their owner back, all of it is still there", 1);
			command("gamerule immediate_respawn true");
			command("gamerule keep_inventory false");
			clean();
		}
	}

	private int carriedByPlayer() {
		return test(p -> true) ? sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			int n = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += one(p.getInventory().getItem(i));
			return n;
		}) : 0;
	}

	// ------------------------------------------------------------------------------------------------ films

	/** One of each movement, from a camera that does not move: see {@link Film}. */
	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		if (only.isEmpty() || only.contains("whole")) whole();
		if (only.isEmpty() || only.contains("apart")) inParts();
		if (only.isEmpty() || only.contains("steps")) onFoot();
	}

	private static final double[] AT_STATION = {57.2, 0.9, 1.6, -147, -17, 58};

	private void whole() {
		clean();
		place(near);
		fill(near, Phase2Suits.MARK_43, 150_000);
		count(1);
		stand(105.5, -3.5, 90, 0);
		film(AT_STATION);
		watch();
		Film film = Film.start(ctx, "decollage").roll(6);
		server(p -> Stations.of(p.level()).call(p, Phase2Suits.MARK_43));
		film.roll(44).stop();
		cut();
		until(200, this::stands);
		backHome();
		// It lands three blocks in front of its owner, and faces them.
		film(106.2, 1, 0.8, 139, -18, 65);
		server(p -> Stations.of(p.level()).call(p, Phase2Suits.MARK_43));
		until(200, () -> coming(105.5) > 11);
		film = Film.start(ctx, "atterrissage").until(100, this::stands).roll(14);
		film.stop();
		smooth("called");
		cut();
		SuitSentry suit = sentry();
		until(100, () -> level(l -> suit.getDeltaMovement().horizontalDistance() < 0.01));
		ctx.waitTicks(20);
		Vec3 at = level(l -> suit.position());
		film(at.x + 3.6, 0.9, at.z + 4.4, 141, -20, 65);
		watch();
		film = Film.start(ctx, "depart_du_sol").roll(8);
		level(l -> Stations.of(l).sendBack(l, suit));
		film.roll(20).stop();
		smooth("sent back");
		cut();
		until(300, () -> holds(near, true));
		server(p -> Stations.of(p.level()).call(p, Phase2Suits.MARK_43));
		until(200, this::stands);
		command("tp @a 60.5 " + y + " 9.5 180 0");
		film(AT_STATION);
		level(l -> Stations.of(l).sendBack(l, l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst()));
		until(300, () -> coming(60.5) > 8);
		watch();
		film = Film.start(ctx, "station").until(120, () -> holds(near, true)).roll(16);
		film.stop();
		smooth("parked");
		whole("filmed", 1);
		cut();
		clean();
	}

	/** Its owner gets into the suit where it is parked, then backs onto the platform to leave it there. */
	private void onFoot() {
		clean();
		place(near);
		fill(near, Phase2Suits.MARK_43, 150_000);
		count(1);
		stand(60.5, -0.6, 180, 5);
		ctx.runOnClient(mc -> mc.options.bobView().set(false)); // their steps would shake that camera
		Vec3 eye = new Vec3(64.3, y + 1.9, 0.6), middle = new Vec3(60.3, y + 1.2, -2.9);
		FixedCamera.place(ctx, eye, middle, 52);
		Film film = Film.start(ctx, "entrer").roll(8);
		use(near, ItemStack.EMPTY, false);
		film.until(100, () -> worn(Phase2Suits.MARK_43)).roll(24).stop();
		whole("stepped in, filmed", 1);

		stand(60.5, -0.6, 0, 5);
		film = Film.start(ctx, "sortir").roll(6);
		ctx.getInput().holdKey(Keys.BACK);
		film.until(40, () -> playerZ() < -3.35);
		ctx.getInput().releaseKey(Keys.BACK);
		film.until(60, this::stands).until(80, () -> holds(near, true)).roll(20).stop();
		whole("stepped out, filmed", 1);
		FixedCamera.leave(ctx);
		ctx.runOnClient(mc -> mc.options.bobView().set(true));
		clean();
	}

	private void backHome() {
		level(l -> Stations.of(l).sendBack(l, l.getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst()));
		until(300, () -> holds(near, true));
	}

	/** Ticks since one began to come down around there, or less than 0. */
	private int coming(double x) {
		return level(l -> l.getEntities(Phase2Entities.SUIT_FLIGHT, e -> e.plan().kind() == SuitMotion.Kind.DESCEND && Math.abs(e.plan().to().x - x) < 8).stream().mapToInt(SuitAloft::age).findFirst().orElse(-1));
	}

	private void inParts() {
		clean();
		place(near);
		fill(near, Phase2Suits.MARK_42, 150_000);
		count(1);
		stand(60.5, 6.5, 180, 0);
		film(65.6, 1.1, 1.6, 129, -3, 37);
		watch();
		Film film = Film.start(ctx, "morceaux_depart").roll(4);
		server(p -> ModularSuit.call(p, Phase2Suits.MARK_42, SuitPart.ALL, true));
		film.roll(56).stop();
		until(100, () -> worn(Phase2Suits.MARK_42));
		film = Film.start(ctx, "morceaux_retour").roll(1);
		call();
		film.until(120, () -> holds(near, true)).roll(14);
		film.stop();
		smooth("there and back in the same picture");
		cut();
		// Onto their owner, who is only drawn by a camera of their own.
		portrait(6, 62);
		watch();
		server(p -> ModularSuit.call(p, Phase2Suits.MARK_42, SuitPart.ALL, true));
		ctx.waitTicks(18);
		film = Film.start(ctx, "morceaux_joueur");
		film.until(160, () -> worn(Phase2Suits.MARK_42)).roll(18);
		film.stop();
		smooth("onto their owner");
		unseen();
		call();
		until(200, () -> holds(near, true));
		// One of them, out of the sky.
		stand(130.5, -3.5, 0, 0);
		ctx.waitTicks(20);
		portrait(15, 70);
		watch();
		server(p -> ModularSuit.toggle(p, SuitPart.HELMET.ordinal()));
		until(200, () -> level(l -> l.getEntities(Phase2Entities.FLYING_SUIT_PIECE, e -> true).stream().anyMatch(e -> e.distanceTo(l.players().getFirst()) < 16)));
		film = Film.start(ctx, "morceau_seul").until(120, () -> on().size() == 1).roll(16);
		film.stop();
		smooth("one part alone");
		whole("filmed in parts", 1);
		unseen();
		clean();
	}

	/** The player, from a little to the side and from below. */
	private void portrait(float below, int fov) {
		camera3(CameraType.THIRD_PERSON_FRONT);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(mc.player.getYRot() - 45);
			mc.player.setXRot(below);
			mc.options.fov().set(fov);
		});
		shown(false);
		ctx.waitTicks(10);
	}

	private void unseen() {
		camera3(CameraType.FIRST_PERSON);
		ctx.runOnClient(mc -> mc.options.fov().set(70));
		shown(true);
	}

	// ------------------------------------------------------------------------------------------------ stopping halfway

	private void beforeStopping() {
		leaveFar(0, SuitPart.LEGS, SuitPart.BOOTS, SuitPart.LEFT_GLOVE);
		place(near);
		place(second);
		fill(near, Phase2Suits.MARK_43, 100_000);
		fill(second, Phase3Suits.MARK_46, 80_000);
		place(third);
		fill(third, 60_000, SuitPart.TORSO, SuitPart.HELMET, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE);
		count(3);
		stand(64.5, -1.2, 180, 5);
		server(p -> Stations.of(p.level()).call(p, Phase2Suits.MARK_43));
		until(60, () -> travels(1));
		// Out of the platform the parts leave from: nobody is in the way of the other one, which opens.
		server(p -> Stations.of(p.level()).call(p, Phase2Suits.MARK_42));
		until(200, () -> travels(2));
		use(second, ItemStack.EMPTY, false);
		ctx.waitTicks(4);
		check("one is on its way, another opening, five parts of the third in the air and three on their way (" + flying() + ")", travels(2) && stands() && sentry().dock() != null && flying() + on().size() == 5
				&& level(l -> Stations.of(l).inTransit().mapToInt(StationScenes::one).sum()) == SUIT + 3 && holds(near, false) && holds(second, false) && holds(third, false));
		whole("before stopping", 3);
	}

	private int flying() {
		return level(l -> l.getEntities(Phase2Entities.FLYING_SUIT_PIECE, e -> !e.isRemoved()).size());
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		int now = level(StationScenes::parts);
		check("the game stopped and started again: " + now + " parts", now == 3 * SUIT);
		count(3);
		until(600, () -> travels(0) && holds(second, true) && worn(Phase2Suits.MARK_42));
		check("the parts that were in the air are on their owner, the same as before", worn(Phase2Suits.MARK_42) && intact(Phase2Suits.MARK_42, piece -> level(l -> l.players().getFirst().getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)))));
		check("the open one is in its station, whole", intact(Phase3Suits.MARK_46, second));
		check("the other has come", stands() ? intact(Phase2Suits.MARK_43, sentry()) : intact(Phase2Suits.MARK_43, near));
		check("each station is known, with what it has", test(p -> Stations.of(p.level()).of(p.getUUID()).size() == 4 && Stations.of(p.level()).of(p.getUUID()).stream().anyMatch(s -> s.suit().equals("mark46") && s.whole())));
		whole("after stopping", 3);
	}

	// ------------------------------------------------------------------------------------------------ pictures

	private void pictures(String name) {
		camera(60.5, 0.4, 2, 180, 9);
		shot(name + "_front");
		camera(64, 1, 0, 135, 18.5);
		shot(name);
		down();
		stand(60.5, 0.5, 180, 10);
	}

	/** Only for whoever works on the model. */
	private void look() {
		place(near);
		pictures("a0_empty");
		fill(near, Phase2Suits.MARK_43, 16_000);
		set(near.north(), "mcu:stark_cable");
		set(near.north(2), "mcu:arc_generator[facing=north,reactor=4]");
		ctx.waitTicks(20);
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(near)).chest(), 16_000);
			return 0;
		});
		pictures("a2_low");
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(near)).chest(), StarkPower.SUIT_CAPACITY);
			return 0;
		});
		ctx.waitTicks(30);
		pictures("a3_full");
		camera(64, 1.2, -8.5, 37, 17);
		shot("a4_back_with_cable");
		camera(61.6, -0.4, -1.4, 152, 24);
		shot("a5_lamps");
		down();
		remove(near);
		command("time set 13800");
		place(near);
		fill(near, Phase2Suits.MARK_43, 150_000);
		ctx.waitTicks(20);
		pictures("a6_dusk");
		remove(near);
		place(near);
		ctx.waitTicks(20);
		pictures("a7_dusk_empty");
		down();
	}

	/** Suits with an empty battery, standing on their own: their lamps are out, and nothing else changes. With MODS=<folder with Sodium>. */
	private void dark() {
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_VIII, Phase2Suits.MARK_43, Phase3Suits.MARK_46)) {
			for (long charge : new long[] {StarkPower.SUIT_CAPACITY, 0}) {
				server(p -> {
					List<ItemStack> pieces = new ArrayList<>();
					for (SuitPiece piece : SuitPiece.values()) pieces.add(marked(p.level(), suit, piece, charge));
					SuitSentry.stand(p.level(), p, pieces, new Vec3(60.5, p.getY(), -4.5), 0);
					SuitSentry.left(p, suit).guard();
				});
				check(suit.id() + (charge == 0 ? " goes dark" : " is lit"), until(100, () -> stands() && level(l -> sentry().isDark() == (charge == 0))));
				stand(60.5, -0.6, 180, 8);
				shown(false);
				ctx.waitTicks(40); // the lamps flicker before they go out
				shot("dark_" + suit.id() + (charge == 0 ? "_1_empty" : "_0_full"));
				shown(true);
				command("kill @e[type=mcu:suit_sentry]");
				ctx.waitTicks(5);
				command("kill @e[type=minecraft:item]");
			}
		}
	}

	/**
	 * Suits shut, then open, as other mods and resource packs let them be seen: with MODS=<folder with Sodium and Entity Model Features>, and
	 * MCU_PACKS=<folder of resource packs> for a second look with those.
	 */
	private void bodies() {
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_X, Phase3Suits.MARK_39, Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase3Suits.MARK_47)) body(suit, "");
		String packs = System.getenv("MCU_PACKS");
		if (packs == null || packs.isEmpty()) return;
		var loading = ctx.computeOnClient(mc -> {
			var all = mc.getResourcePackRepository();
			try (var files = java.nio.file.Files.list(java.nio.file.Path.of(packs))) {
				for (var file : files.toList()) java.nio.file.Files.copy(file, mc.getResourcePackDirectory().resolve(file.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			all.reload();
			List<String> chosen = new ArrayList<>(all.getSelectedIds());
			for (String id : all.getAvailableIds()) if (id.startsWith("file/")) chosen.add(id);
			all.setSelected(chosen);
			McuMod.LOGGER.info("[check] note: packs {}", all.getSelectedIds());
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 2400);
		ctx.waitTicks(20);
		body(Phase1Suits.MARK_VIII, "_pack");
		body(Phase2Suits.MARK_43, "_pack");
	}

	private void body(SuitDefinition suit, String with) {
		place(near);
		fill(near, suit, StarkPower.SUIT_CAPACITY);
		stand(60.5, -0.6, 180, 8);
		shown(false);
		ctx.waitTicks(20);
		shot("body_" + suit.id() + with + "_0_shut");
		if (!suit.travelsInPieces()) {
			use(near, ItemStack.EMPTY, false);
			check(suit.id() + with + " opens", until(40, this::stands));
			ctx.waitTicks(10);
			shot("body_" + suit.id() + with + "_1_open");
			stand(60.5, 12.5, 180, 5);
			check(suit.id() + with + " goes back", until(120, () -> !stands()));
		}
		shown(true);
		remove(near);
		command("kill @e[type=minecraft:item]");
	}
}
