package com.mcumod.phases.stark.platform;

import com.mcumod.assistant.Line;
import com.mcumod.assistant.Suits;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.jarvis.DeviceNames;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.talk.BaseOrders;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.MachineBuffer;
import com.mcumod.phases.stark.station.SuitRacks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A machine set into a floor that puts one of the first suits on somebody, or takes it off: the floor it took the place of, the pieces of a suit,
 * the current, its name, and whoever is awaited. How it does it is up to each of them; a piece is only ever moved, never copied.
 */
public abstract class DresserBlockEntity extends BlockEntity implements MachineBuffer.Owner, SuitDresser {

	/** To put blocks in place of others without any of them reacting yet, see {@link #tell}. */
	static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	/** Ticks between two looks at its own blocks, and how long it waits for whoever had it called. */
	static final int LOOKS = 20, WAITS = 20 * 30;
	/** Client: ticks a piece is still drawn here when nobody has it yet. */
	private static final int LINGER = 20;

	/** What it would do for somebody just then. */
	public enum Ready {
		DRESS, UNDRESS,
		BUSY, AWAY,
		/** No reactor to power the suit. */
		REACTOR,
		EMPTY,
		/** Other armour is in the way. */
		WORN,
		/** Not enough current. */
		LACKS;

		public boolean goes() {
			return this == DRESS || this == UNDRESS;
		}
	}

	final NonNullList<ItemStack> pieces = NonNullList.withSize(SuitPiece.values().length, ItemStack.EMPTY);
	/** Only putting a suit on uses it: nobody is ever kept in one for want of current. */
	final MachineBuffer power = new MachineBuffer(StarkPower.PLATFORM_CAPACITY, this::setChanged);
	private final BlockState[] floor;
	/** Whoever hung or left what is there, null if nobody knows. */
	UUID keeper;
	private String name = "";
	/** Whoever asked JARVIS for the suit, and the ticks left for them to come. */
	UUID awaited;
	int waits;
	int age;
	/** Its floor has been given back, or is about to be; and whether it is to be picked up. */
	private boolean gone, drops = true;
	/** Client: what was last seen on its way, here or on the wearer, and since when nobody has it as far as this game knows. */
	private final ItemStack[] between = new ItemStack[SuitPiece.values().length];
	private final int[] since = new int[SuitPiece.values().length];
	final FloorPlan plan;

	DresserBlockEntity(BlockEntityType<?> type, FloorPlan plan, BlockPos pos, BlockState state) {
		super(type, pos, state);
		this.plan = plan;
		floor = new BlockState[plan.count()];
	}

	/** Whoever it is at work on, null if they are not around. */
	public abstract Player wearer();

	// ------------------------------------------------------------------------------------------------ what it has, on both sides

	@Override
	public MachineBuffer power() {
		return power;
	}

	public Direction facing() {
		return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
	}

	public ItemStack piece(SuitPiece piece) {
		return pieces.get(piece.ordinal());
	}

	@Override
	public BlockPos place() {
		return worldPosition;
	}

	@Override
	public List<ItemStack> rack() {
		return List.copyOf(pieces);
	}

	@Override
	public UUID keeper() {
		return keeper;
	}

	@Override
	public void rack(List<ItemStack> now, UUID whose) {
		for (int i = 0; i < pieces.size(); i++) pieces.set(i, i < now.size() ? now.get(i) : ItemStack.EMPTY);
		keeper = whose;
		forgetCall();
		sound(SoundEvents.PISTON_EXTEND, 0.6f, 0.7f);
		changed();
	}

	/** Empty until it is given one. */
	@Override
	public String name() {
		return name;
	}

	@Override
	public void rename(String to) {
		if (to.equals(name)) return;
		name = to;
		changed();
	}

	/** The suit that is there, by its torso if there are pieces of several; null without any. */
	public SuitDefinition suit() {
		if (piece(SuitPiece.CHEST).getItem() instanceof MarkSuitPieceItem torso) return torso.suit();
		return pieces.stream().filter(piece -> !piece.isEmpty()).findFirst().map(piece -> ((MarkSuitPieceItem) piece.getItem()).suit()).orElse(null);
	}

	/** Some of that suit, or of any for null. */
	public boolean has(SuitDefinition suit) {
		return suit == null ? !isEmpty() : pieces.stream().anyMatch(piece -> piece.getItem() instanceof MarkSuitPieceItem one && one.suit() == suit);
	}

	/** Somebody had it called and is not there yet. */
	@Override
	public boolean isAwaiting() {
		return awaited != null;
	}

	public static boolean takes(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && Phase1Suits.FIRST_SIX.contains(piece.suit());
	}

	static ItemStack worn(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
	}

	// ------------------------------------------------------------------------------------------------ what one does with it

	/** Nothing in the way of a suit. */
	static boolean wearsAny(Player player) {
		return Arrays.stream(SuitPiece.values()).anyMatch(piece -> !worn(player, piece).isEmpty());
	}

	/** A reactor runs that suit on them: theirs, or its own. */
	static boolean powers(Player player, ItemStack chest) {
		return HeroPowers.has(player, HeroProfile.IRON_MAN) || HeroPowers.opens(player, SuitReactor.get(chest));
	}

	public boolean hang(Player player, ItemStack stack) {
		if (!hang(stack)) return false;
		keeper = player.getUUID();
		setChanged();
		return true;
	}

	/** By nobody in particular. */
	public boolean hang(ItemStack stack) {
		if (isBusy() || !takes(stack)) return false;
		int slot = ((MarkSuitPieceItem) stack.getItem()).piece().ordinal();
		if (!pieces.get(slot).isEmpty()) return false;
		pieces.set(slot, stack.split(1));
		sound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.7f, 1.2f);
		changed();
		return true;
	}

	/** Gives the last piece back to somebody who is not in the middle. */
	public boolean unhang(ServerPlayer player) {
		if (isBusy() || isInMiddle(player)) return false;
		for (int i = pieces.size() - 1; i >= 0; i--) {
			ItemStack piece = pieces.get(i);
			if (piece.isEmpty()) continue;
			pieces.set(i, ItemStack.EMPTY);
			player.getInventory().placeItemBackInInventory(piece, Prediction.SERVER_ONLY);
			changed();
			return true;
		}
		return false;
	}

	/**
	 * What it would do for them, wherever they are if that is not to be looked at. A suit that is part on, part here can go both ways, for a
	 * piece that is where it should be is left there; it is finished rather than taken off, unless the current does not allow it. What is
	 * bolted on comes off without any reactor.
	 */
	public Ready ready(Player player, boolean anywhere) {
		if (isBusy()) return Ready.BUSY;
		if (!anywhere && !isInMiddle(player)) return Ready.AWAY;
		boolean undress = false, room = true, free = true;
		int there = 0;
		for (SuitPiece piece : SuitPiece.values()) {
			boolean here = !piece(piece).isEmpty();
			if (here) there++;
			if (here && !worn(player, piece).isEmpty()) free = false;
			if (!takes(worn(player, piece))) continue;
			undress = true;
			if (here) room = false;
		}
		undress &= room;
		boolean powered = powers(player, piece(SuitPiece.CHEST));
		if (powered && there > 0 && free && lacks(there) == 0) return Ready.DRESS;
		if (undress) return Ready.UNDRESS;
		return there == 0 ? Ready.EMPTY : !free ? Ready.WORN : !powered ? Ready.REACTOR : Ready.LACKS;
	}

	@Override
	public long lacks(int pieces) {
		return StarkPower.platformLacks(pieces, power.amount);
	}

	/** What it needs to put on all it has, 0 if it has enough. */
	public long lacks() {
		return lacks((int) pieces.stream().filter(piece -> !piece.isEmpty()).count());
	}

	/** Why not, in words. */
	public static Component why(Ready ready) {
		return Component.translatable("message.mcu.platform." + ready.name().toLowerCase(java.util.Locale.ROOT));
	}

	void forgetCall() {
		awaited = null;
		waits = 0;
	}

	static Component lacking(long much, boolean undress) {
		return Component.translatable(undress ? "message.mcu.platform.undresses" : "message.mcu.platform.lacks", much).withStyle(ChatFormatting.RED);
	}

	/** They have it called; whoever is there already need not wait, see {@link #call}. */
	void await(ServerPlayer player) {
		awaited = player.getUUID();
		waits = WAITS;
		changed();
	}

	/** The one piece leaves here for them, against current. @return false if it cannot go on */
	boolean putOn(ServerPlayer player, SuitPiece piece) {
		EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
		int i = piece.ordinal();
		ItemStack stack = pieces.get(i);
		if (stack.isEmpty() || !player.getItemBySlot(slot).isEmpty()) return true;
		if (!power.use(StarkPower.PLATFORM_PIECE)) { // it had enough when it started: somebody meddled with it
			player.sendOverlayMessage(lacking(lacks(1), false));
			return false;
		}
		// Sealed first, then moved: the rule of the suits never sees a piece that is not. One that comes off by hand would leave its seal to the next.
		if (MarkSuitPieceItem.isStationOnly(stack)) player.setAttached(McuAttachments.SUIT_LOCK, player.getAttachedOrCreate(McuAttachments.SUIT_LOCK).seal(i));
		pieces.set(i, ItemStack.EMPTY);
		stack.remove(Phase1Items.SPENT_LASERS); // put there by hand, after a death
		player.setItemSlot(slot, stack);
		clanks();
		return true;
	}

	/** And the other way, for nothing. */
	void takeOff(ServerPlayer player, SuitPiece piece) {
		EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
		int i = piece.ordinal();
		ItemStack stack = player.getItemBySlot(slot);
		if (!takes(stack) || !pieces.get(i).isEmpty()) return;
		player.setItemSlot(slot, ItemStack.EMPTY);
		stack.remove(Phase1Items.SPENT_LASERS); // it fits new cartridges
		pieces.set(i, stack);
		player.setAttached(McuAttachments.SUIT_LOCK, player.getAttachedOrCreate(McuAttachments.SUIT_LOCK).unseal(i));
		clanks();
	}

	private void clanks() {
		sound(SoundEvents.ANVIL_PLACE, 0.35f, 1.7f);
		changed();
	}

	/** What somebody has just taken off goes to a station of theirs; it stays there without one, and they are told. */
	void putAway(ServerLevel level, UUID whose) {
		keeper = whose;
		setChanged();
		if (isEmpty() || !(SuitRacks.base(level, worldPosition) instanceof JarvisServerBlockEntity base) || !base.works()) return;
		SuitDefinition suit = suit();
		if (SuitRacks.store(base, this, whose) || !(level.getPlayerByUUID(whose) instanceof ServerPlayer player)) return;
		if (JarvisBases.hearing(player) instanceof JarvisBases.Heard heard && heard.base() == base) BaseOrders.relays(player, List.of(Line.SUIT_KEPT.with(Suits.name(suit.id()))));
	}

	void sound(SoundEvent sound, float volume, float pitch) {
		if (level != null) level.playSound(null, worldPosition.above(), sound, SoundSource.BLOCKS, volume, pitch);
	}

	// ------------------------------------------------------------------------------------------------ its floor

	BlockPos cell(int index) {
		return plan.cell(worldPosition, facing(), index);
	}

	/** What stands there while nothing is open. */
	BlockState block(int index) {
		return plan.block(facing(), index);
	}

	boolean isOwn(BlockState state, BlockPos pos) {
		return worldPosition.equals(plan.middle(state, pos));
	}

	void keep(BlockState[] before) {
		System.arraycopy(before, 0, floor, 0, floor.length);
		setChanged();
	}

	/** What was in that place. */
	public BlockState before(int index) {
		return floor[index] == null ? Blocks.AIR.defaultBlockState() : floor[index];
	}

	/** Something may take a block away without telling anybody. */
	boolean isWhole(ServerLevel level) {
		for (int i = 0; i < plan.count(); i++) {
			BlockPos pos = cell(i);
			if (CableNetworks.isThere(level, pos) && !isOwn(level.getBlockState(pos), pos)) return false;
		}
		return true;
	}

	void brokenBy(Player player) {
		drops = !player.isCreative() && player.hasCorrectToolForDrops(getBlockState());
	}

	/**
	 * Gives the floor back as it was, and all it holds. What has been put in place of one of its blocks stays.
	 *
	 * @param at the one that has just been broken, or null
	 */
	void dismantle(ServerLevel level, BlockPos at) {
		if (gone) return;
		gone = true;
		stop();
		List<BlockPos> back = new ArrayList<>();
		for (int i = 0; i < plan.count(); i++) {
			BlockPos pos = cell(i);
			BlockState there = level.getBlockState(pos); // loaded if need be
			if (!isOwn(there, pos) && !(pos.equals(at) && there.canBeReplaced())) continue;
			level.setBlock(pos, before(i), QUIETLY);
			back.add(pos);
		}
		BlockPos above = (at == null ? worldPosition : at).above();
		Containers.dropContents(level, above, pieces);
		if (drops) Block.popResource(level, above, new ItemStack(getBlockState().getBlock()));
		for (BlockPos pos : back) {
			tell(level, pos);
			BlockState now = level.getBlockState(pos);
			Block.updateOrDestroy(now, Block.updateFromNeighbourShapes(now, level, pos), level, pos, Block.UPDATE_ALL);
		}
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

	/** Commands take it away without its side effects: the rest of the floor is given back all the same. Not when it is only unloaded. */
	@Override
	public void setRemoved() {
		super.setRemoved();
		if (gone || !(level instanceof ServerLevel server) || !CableNetworks.isThere(server, worldPosition)) return;
		if (!server.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4).getBlockState(worldPosition).is(getBlockState().getBlock())) dismantle(server, null);
	}

	/** Nothing is under way any more: its floor is about to go. */
	abstract void stop();

	/** One of its looks at itself. @return false once it is gone */
	boolean lookAfter(ServerLevel level) {
		if (++age % LOOKS != 0) return true;
		if (!isWhole(level)) {
			dismantle(level, null);
			return false;
		}
		if (isBusy()) send(); // whoever has just come, or lags behind
		return true;
	}

	// ------------------------------------------------------------------------------------------------ for others to see

	/** Client, every tick: what is seen of the pieces on their way. It never moves anything. */
	void follow() {
		Player wearer = isBusy() ? wearer() : null;
		for (SuitPiece piece : SuitPiece.values()) {
			int i = piece.ordinal();
			ItemStack here = piece(piece).isEmpty() && wearer != null ? worn(wearer, piece) : piece(piece);
			if (wearer == null || ++since[i] > LINGER && !takes(here)) between[i] = null;
			if (wearer == null || !takes(here)) continue;
			between[i] = here.copy();
			since[i] = 0;
		}
	}

	/** Client: what is to be drawn of a suit here, as long as it is not on the wearer: the two do not hear of it at the same time. */
	public ItemStack shown(SuitPiece piece) {
		ItemStack here = piece(piece).isEmpty() && between[piece.ordinal()] != null ? between[piece.ordinal()] : piece(piece);
		return here.isEmpty() || !isBusy() || !(wearer() instanceof Player on) || worn(on, piece).isEmpty() ? here : ItemStack.EMPTY;
	}

	void changed() {
		setChanged();
		send();
	}

	void send() {
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		for (int i = 0; i < pieces.size(); i++) pieces.set(i, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, pieces);
		awaited = input.read("awaited", UUIDUtil.CODEC).orElse(null);
		waits = input.getIntOr("waits", 0);
		keeper = input.read("keeper", UUIDUtil.CODEC).orElse(null);
		name = DeviceNames.clean(input.getStringOr("name", ""));
		power.read(input);
		input.child("floor").ifPresent(all -> {
			for (int i = 0; i < floor.length; i++) floor[i] = all.read("" + i, BlockState.CODEC).orElse(null);
		});
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, pieces, true);
		output.storeNullable("awaited", UUIDUtil.CODEC, awaited);
		output.putInt("waits", waits);
		output.storeNullable("keeper", UUIDUtil.CODEC, keeper);
		if (!name.isEmpty()) output.putString("name", name);
		power.write(output);
		ValueOutput all = output.child("floor");
		for (int i = 0; i < floor.length; i++) all.storeNullable("" + i, BlockState.CODEC, floor[i]);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** Without the floor, which is nobody's business. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = saveWithoutMetadata(registries);
		tag.remove("floor");
		return tag;
	}
}
