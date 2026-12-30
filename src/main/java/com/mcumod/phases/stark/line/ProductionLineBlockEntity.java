package com.mcumod.phases.stark.line;

import com.mcumod.core.suit.LineCells;
import com.mcumod.core.suit.LineSequence;
import com.mcumod.core.suit.LineSequence.Phase;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.line.LineRecipes.Way;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.MachineBuffer;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The production line, kept in one of its blocks: whose it is, the suit that is made, what the piece it is at is made of, what is on the stand,
 * the current and the clock.
 *
 * <p>Nothing is lost and nothing is there twice: what a piece is made of leaves the chests when the piece is begun, and stays in the machine
 * until the piece is on the stand; it is exchanged for it in that one tick. Whatever stops the line before then gives it back.
 */
public class ProductionLineBlockEntity extends BlockEntity implements MachineBuffer.Owner {

	/** Why it does not go on by itself. */
	public enum Held {
		NO, CURRENT, PARTS;

		private static final Held[] ALL = values();
	}

	/** What comes of an order. @param words why not, null if it is done */
	public record Reply(Outcome outcome, Component words) {

		public boolean isDone() {
			return outcome == Outcome.DONE;
		}
	}

	public enum Outcome {
		DONE, NOT_ALLOWED, BUSY,
		/** Something is on the stand. */
		TAKEN,
		/** It does not make that one. */
		OTHER,
		/** Whoever asks does not know the recipe. */
		UNKNOWN, LACKS,
		/** Nothing to stop. */
		IDLE
	}

	static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	/** Ticks between two looks at its own blocks, and between two at the chests when they lack something. */
	private static final int LOOKS = 20, ASKS = 10;

	private final LineSequence sequence = new LineSequence();
	private final MachineBuffer power = new MachineBuffer(StarkPower.LINE_CAPACITY, this::setChanged);
	private final NonNullList<ItemStack> stand = NonNullList.withSize(SuitPiece.values().length, ItemStack.EMPTY);
	private UUID owner;
	private String ownerName = "";
	/** The suit that is made, or was last. */
	private String suit = "";
	/** The recipes whoever ordered it may use: what they know when they ask. */
	private Set<String> ways = Set.of();
	/** What the piece it is at is made of, what it will be, and what it leaves behind: all settled when it is begun. */
	private final List<ItemStack> taken = new ArrayList<>(), left = new ArrayList<>();
	private ItemStack made = ItemStack.EMPTY;
	private Held held = Held.NO;
	private int age;
	/** Already taken away, or about to be; and whether it is to be picked up. */
	private boolean gone, drops = true;

	public ProductionLineBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.LINE_ENTITY, pos, state);
	}

	// ------------------------------------------------------------------------------------------------ what it has, on both sides

	@Override
	public MachineBuffer power() {
		return power;
	}

	public LineSequence sequence() {
		return sequence;
	}

	public Held held() {
		return held;
	}

	/** The one that is made, or was last; empty before the first. */
	public String suit() {
		return suit;
	}

	public Direction facing() {
		return getBlockState().getValue(ProductionLineBlock.FACING);
	}

	/** What is on the stand. */
	public ItemStack piece(SuitPiece piece) {
		return stand.get(piece.ordinal());
	}

	public boolean isEmpty() {
		return stand.stream().allMatch(ItemStack::isEmpty);
	}

	/** A whole suit. */
	public boolean hasAll() {
		return stand.stream().noneMatch(ItemStack::isEmpty);
	}

	/** What the piece it is at is made of, until it is one: server only. */
	public List<ItemStack> inside() {
		return List.copyOf(taken);
	}

	/** Where {@link com.mcumod.core.suit.LineRig} counts from: on the ground, between its two rows. */
	public Vec3 middle() {
		return Vec3.atBottomCenterOf(worldPosition).relative(facing(), 0.5);
	}

	/** Seconds the whole suit still takes, with current. */
	public int seconds() {
		return Math.round((1f - sequence.progress()) * SuitPiece.values().length * LineSequence.TICKS / 20f);
	}

	// ------------------------------------------------------------------------------------------------ whose it is

	public String ownerName() {
		return ownerName;
	}

	void belongTo(Player player) {
		owner = player.getUUID();
		ownerName = player.getPlainTextName();
		setChanged();
	}

	/** Its owner, and whoever may command a base of theirs it is plugged into. Not the base of somebody else: anybody could plug one in and put the owner on its list. */
	public boolean mayUse(Player player) {
		if (owner == null || owner.equals(player.getUUID()) || BaseDomes.isOperator(player)) return true;
		if (!(level instanceof ServerLevel here)) return false;
		for (JarvisServerBlockEntity base : JarvisBases.servers(here)) if (owner.equals(base.owner()) && base.right(player).mayCommand() && base.device(worldPosition) != null) return true;
		return false;
	}

	private Component theirs() {
		return Component.translatable("message.mcu.line.theirs", ownerName);
	}

	// ------------------------------------------------------------------------------------------------ what one does with it

	/** By hand. @param atStand where they clicked */
	boolean use(ServerPlayer player, boolean atStand) {
		if (!mayUse(player)) {
			player.sendOverlayMessage(theirs().copy().withStyle(ChatFormatting.RED));
			return false;
		}
		if (atStand && !isEmpty() && !sequence.isRunning()) return player.isSecondaryUseActive() ? takeOne(player) : takeAll(player);
		LinePayloads.open(player, this);
		return true;
	}

	private static int room(ServerPlayer player) {
		return (int) player.getInventory().getNonEquipmentItems().stream().filter(ItemStack::isEmpty).count();
	}

	private boolean takeAll(ServerPlayer player) {
		int pieces = (int) stand.stream().filter(piece -> !piece.isEmpty()).count();
		if (room(player) < pieces) {
			player.sendOverlayMessage(Component.translatable("message.mcu.line.full", pieces).withStyle(ChatFormatting.RED));
			return false;
		}
		for (SuitPiece piece : SuitPiece.values()) take(player, piece);
		return true;
	}

	/** From the top. */
	private boolean takeOne(ServerPlayer player) {
		if (room(player) < 1) {
			player.sendOverlayMessage(Component.translatable("message.mcu.line.full_one").withStyle(ChatFormatting.RED));
			return false;
		}
		for (int i = stand.size() - 1; i >= 0; i--) {
			if (stand.get(i).isEmpty()) continue;
			take(player, SuitPiece.byOrdinal(i));
			return true;
		}
		return false;
	}

	private void take(ServerPlayer player, SuitPiece piece) {
		ItemStack stack = piece(piece);
		if (stack.isEmpty()) return;
		stand.set(piece.ordinal(), ItemStack.EMPTY);
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		sound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.7f, 1.1f);
		changed();
	}

	/** Has that suit made, if it may and can be. */
	public Reply order(ServerPlayer player, String id) {
		if (!mayUse(player)) return new Reply(Outcome.NOT_ALLOWED, theirs());
		ServerLevel here = (ServerLevel) level;
		if (sequence.isRunning()) return no(Outcome.BUSY);
		if (!isEmpty()) return no(Outcome.TAKEN);
		SuitDefinition wanted = LineRecipes.suit(here, id);
		if (wanted == null) return no(Outcome.OTHER);
		LineNeeds needs = needs(here, wanted, player);
		if (needs.closed()) return no(Outcome.UNKNOWN);
		if (needs.isLacking()) return new Reply(Outcome.LACKS, needs.lacking());
		suit = id;
		ways = EnumSet.allOf(SuitPiece.class).stream().flatMap(piece -> LineRecipes.ways(here, wanted, piece).stream()).filter(way -> LineRecipes.isOpen(player, way)).map(ProductionLineBlockEntity::key).collect(Collectors.toSet());
		held = Held.NO;
		sequence.start();
		sound(SoundEvents.PISTON_EXTEND, 0.8f, 0.6f);
		changed();
		return new Reply(Outcome.DONE, null);
	}

	private static Reply no(Outcome outcome) {
		return new Reply(outcome, Component.translatable("message.mcu.line." + outcome.name().toLowerCase(java.util.Locale.ROOT)));
	}

	private static String key(Way way) {
		return way.id().identifier().toString();
	}

	/** Gives up what is left to do; what is on the stand stays there. */
	public Reply stop(ServerPlayer player) {
		if (!mayUse(player)) return new Reply(Outcome.NOT_ALLOWED, theirs());
		if (sequence.phase() != Phase.MAKING) return no(Outcome.IDLE);
		sequence.stop();
		giveBack((ServerLevel) level);
		held = Held.NO;
		sound(SoundEvents.PISTON_CONTRACT, 0.8f, 0.5f);
		changed();
		return new Reply(Outcome.DONE, null);
	}

	/** All that suit takes, for whoever asks; for the one that is made, what is still to be taken for it. */
	LineNeeds needs(ServerLevel here, SuitDefinition wanted, ServerPlayer player) {
		LineStock stock = LineStock.of(here, this);
		if (sequence.phase() != Phase.MAKING || !wanted.id().equals(suit)) return LineNeeds.of(here, stock, wanted, EnumSet.allOf(SuitPiece.class), way -> LineRecipes.isOpen(player, way));
		return LineNeeds.of(here, stock, wanted, rest(), way -> ways.contains(key(way)));
	}

	/** The pieces that are not begun yet. */
	private List<SuitPiece> rest() {
		return List.of(SuitPiece.values()).subList(sequence.piece().ordinal() + (sequence.waits() ? 0 : 1), SuitPiece.values().length);
	}

	// ------------------------------------------------------------------------------------------------ every tick

	void tick(ServerLevel level) {
		if (++age % LOOKS == 0) {
			if (!isWhole(level)) {
				dismantle(level, null);
				return;
			}
			if (sequence.isRunning()) send(); // whoever has just come, or lags behind
		}
		if (sequence.phase() == Phase.MAKING) work(level);
		else if (sequence.phase() == Phase.RETREATING) {
			sequence.tick();
			if (!sequence.isRunning()) changed();
		}
	}

	private void work(ServerLevel level) {
		if (held == Held.PARTS && age % ASKS != 0) return;
		boolean flows = StarkPower.lineRuns(held != Held.CURRENT && !sequence.waits(), power.amount);
		Held now = !flows ? Held.CURRENT : !sequence.waits() || begin(level) ? Held.NO : Held.PARTS;
		if (now != held) {
			held = now;
			changed();
		}
		if (held != Held.NO) return;
		power.use(StarkPower.LINE_RATE);
		SuitPiece placed = sequence.tick();
		if (placed != null) place(level, placed);
		else setChanged();
		if (sequence.isRunning()) return;
		sound(SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.5f);
		changed();
		for (JarvisServerBlockEntity base : JarvisBases.servers(level)) {
			if (base.device(worldPosition) instanceof Device device) JarvisBases.ALERT.invoker().alert(base, new JarvisAlert(JarvisAlert.LINE_DONE, worldPosition, device, base.read(worldPosition)));
		}
	}

	/** Takes what the next piece is made of out of the chests. */
	private boolean begin(ServerLevel level) {
		SuitDefinition wanted = LineRecipes.suit(level, suit);
		if (wanted == null) return false;
		LineStock stock = LineStock.of(level, this);
		Way way = LineNeeds.best(stock, LineRecipes.ways(level, wanted, sequence.piece()).stream().filter(one -> ways.contains(key(one))).toList());
		if (way == null) return false;
		List<ItemStack> given = stock.pick(way.ingredients());
		if (given == null) return false;
		CraftingInput table = way.table(given);
		ItemStack result = way.recipe().matches(table, level) ? way.recipe().assemble(table) : ItemStack.EMPTY;
		// A data pack may make something else of it, that looked like a piece from outside.
		if (!(result.getItem() instanceof MarkSuitPieceItem piece) || piece.piece() != sequence.piece() || !stock.take(given)) return false;
		result.onCraftedBySystem(level);
		taken.addAll(given);
		made = result;
		for (ItemStack one : way.recipe().getRemainingItems(table)) if (!one.isEmpty()) left.add(one.copy());
		sequence.begin();
		changed();
		return true;
	}

	/** From now on it is the piece that is there, and no longer what it was made of. */
	private void place(ServerLevel level, SuitPiece piece) {
		stand.set(piece.ordinal(), made);
		made = ItemStack.EMPTY;
		taken.clear();
		List<ItemStack> rest = List.copyOf(left);
		left.clear();
		rest.forEach(one -> back(level, one));
		changed();
	}

	private void giveBack(ServerLevel level) {
		List<ItemStack> all = List.copyOf(taken);
		taken.clear();
		left.clear();
		made = ItemStack.EMPTY;
		all.forEach(one -> back(level, one));
	}

	/** Into the chests, or else on the belt. */
	private void back(ServerLevel level, ItemStack stack) {
		ItemStack rest = LineStock.of(level, this).give(stack);
		if (rest.isEmpty()) return;
		Vec3 at = middle().relative(facing(), 0.4).add(0, 1, 0);
		Containers.dropItemStack(level, at.x, at.y, at.z, rest);
	}

	/** What the next piece still needs, for whoever is told that it waits. */
	public Component lacking() {
		ServerLevel here = (ServerLevel) level;
		SuitDefinition wanted = LineRecipes.suit(here, suit);
		return wanted == null ? Component.empty() : LineNeeds.of(here, LineStock.of(here, this), wanted, List.of(sequence.piece()), way -> ways.contains(key(way))).lacking();
	}

	private void sound(SoundEvent sound, float volume, float pitch) {
		if (level != null) level.playSound(null, worldPosition.above(), sound, SoundSource.BLOCKS, volume, pitch);
	}

	// ------------------------------------------------------------------------------------------------ its blocks

	private BlockPos cell(int index) {
		return ProductionLineBlock.cell(worldPosition, index, facing());
	}

	private boolean isOwn(BlockState state, BlockPos pos) {
		return state.is(StarkBlocks.LINE) && ProductionLineBlock.heart(state, pos).equals(worldPosition);
	}

	/** Something may take a block away without telling anybody. */
	private boolean isWhole(ServerLevel level) {
		for (int i = 0; i < LineCells.COUNT; i++) {
			BlockPos pos = cell(i);
			if (CableNetworks.isThere(level, pos) && !isOwn(level.getBlockState(pos), pos)) return false;
		}
		return true;
	}

	void brokenBy(Player player) {
		drops = !player.isCreative() && player.hasCorrectToolForDrops(getBlockState());
	}

	/**
	 * Takes all of it away and gives back what is in it: what is on the stand, and what the piece it was at is made of.
	 *
	 * @param at the block that has just been broken, or null
	 */
	void dismantle(ServerLevel level, BlockPos at) {
		if (gone) return;
		gone = true;
		sequence.stop();
		List<BlockPos> bare = new ArrayList<>();
		for (int i = 0; i < LineCells.COUNT; i++) {
			BlockPos pos = cell(i);
			if (!isOwn(level.getBlockState(pos), pos)) continue; // loaded if need be
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIETLY);
			bare.add(pos);
		}
		BlockPos where = at == null ? worldPosition : at;
		NonNullList<ItemStack> all = NonNullList.create();
		all.addAll(stand);
		all.addAll(taken);
		stand.clear();
		taken.clear();
		left.clear();
		made = ItemStack.EMPTY;
		Containers.dropContents(level, where, all);
		if (drops) Block.popResource(level, where, new ItemStack(StarkBlocks.LINE));
		for (BlockPos pos : bare) tell(level, pos);
	}

	/** What is around a block that has changed without a word may react to it now. */
	static void tell(ServerLevel level, BlockPos pos) {
		BlockState now = level.getBlockState(pos);
		level.updateNeighborsAt(pos, now.getBlock());
		now.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level instanceof ServerLevel server) dismantle(server, pos);
	}

	/** Commands take it away without its side effects: the rest of it goes all the same. Not when it is only unloaded. */
	@Override
	public void setRemoved() {
		super.setRemoved();
		if (gone || !(level instanceof ServerLevel server) || !CableNetworks.isThere(server, worldPosition)) return;
		if (!server.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4).getBlockState(worldPosition).is(StarkBlocks.LINE)) dismantle(server, null);
	}

	// ------------------------------------------------------------------------------------------------ for others to see

	/** Client: the same clock, between two words of the server. */
	void follow() {
		if (held == Held.NO || sequence.phase() == Phase.RETREATING) sequence.tick();
	}

	/** Client: which tick of its piece is to be drawn. */
	public float time(float partial) {
		return sequence.time(held == Held.NO || sequence.phase() == Phase.RETREATING ? partial : 0f);
	}

	/** Which quarter turn it stands at, as {@link SuitPlatformBlock#quarters}. */
	public int quarters() {
		return SuitPlatformBlock.quarters(facing());
	}

	private void changed() {
		setChanged();
		send();
	}

	private void send() {
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		stand.clear();
		ContainerHelper.loadAllItems(input, stand);
		Phase phase = Phase.IDLE;
		for (Phase one : Phase.values()) if (one.name().equals(input.getStringOr("phase", ""))) phase = one;
		SuitPiece piece = SuitPiece.values()[Math.clamp(input.getIntOr("piece", 0), 0, SuitPiece.values().length - 1)];
		int ticks = input.getIntOr("ticks", 0);
		boolean begun = input.getBooleanOr("begun", false);
		Held stopped = Held.ALL[Math.clamp(input.getIntOr("held", 0), 0, Held.ALL.length - 1)];
		// A tick or two of difference is only the way it has come: no need to jump back. Unless it stays there.
		boolean here = level != null && level.isClientSide();
		if (!here || phase != sequence.phase() || piece != sequence.piece() || begun != sequence.begun() || stopped != Held.NO || Math.abs(ticks - sequence.ticks()) > 3) sequence.restore(phase, piece, ticks, begun);
		held = stopped;
		suit = input.getStringOr("suit", "");
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		ownerName = input.getStringOr("owner_name", "");
		ways = input.read("ways", Codec.STRING.listOf()).map(Set::copyOf).orElse(Set.of());
		all(input, "taken", taken);
		all(input, "left", left);
		made = input.read("made", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		power.read(input);
	}

	private static void all(ValueInput input, String key, List<ItemStack> into) {
		into.clear();
		input.read(key, ItemStack.CODEC.listOf()).ifPresent(into::addAll);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, stand, true);
		output.putString("phase", sequence.phase().name());
		output.putInt("piece", sequence.piece().ordinal());
		output.putInt("ticks", sequence.ticks());
		output.putBoolean("begun", sequence.begun());
		output.putInt("held", held.ordinal());
		output.putString("suit", suit);
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
		output.putString("owner_name", ownerName);
		output.store("ways", Codec.STRING.listOf(), List.copyOf(ways));
		output.store("taken", ItemStack.CODEC.listOf(), taken);
		output.store("left", ItemStack.CODEC.listOf(), left);
		if (!made.isEmpty()) output.store("made", ItemStack.CODEC, made);
		power.write(output);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** What one can see of it, and no more. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = saveWithoutMetadata(registries);
		for (String own : new String[]{"owner", "owner_name", "ways", "taken", "left", "made", "Energy"}) tag.remove(own);
		return tag;
	}
}
