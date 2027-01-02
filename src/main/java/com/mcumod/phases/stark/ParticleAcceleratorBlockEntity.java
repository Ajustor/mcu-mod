package com.mcumod.phases.stark;

import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.menu.AcceleratorMenu;
import com.mcumod.phases.stark.power.MachineBuffer;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A place for each thing that goes in, one for the element. The ingredients stay what they are until the very end: cut off,
 * saved or broken half way, nothing is lost but the beam.
 */
public class ParticleAcceleratorBlockEntity extends BlockEntity implements WorldlyContainer, MachineBuffer.Owner {

	/** The vibranium, the four diamonds, the element. */
	public static final int VIBRANIUM = 0, DIAMONDS = 1, ELEMENT = 5;
	private static final int[] INSIDE = IntStream.rangeClosed(VIBRANIUM, ELEMENT).toArray(), RESULT = {ELEMENT};
	/** Ticks over which what is taken is measured, for the player; the beam is also sent anew that often. */
	private static final int MEASURE = 20;
	/** Ticks without current before the beam goes out: a weak generator gives some now and then. */
	private static final int GRACE = 10;
	/** Ticks the flash of a new element lasts. */
	public static final int FLASH = 14;

	private final NonNullList<ItemStack> items = NonNullList.withSize(ELEMENT + 1, ItemStack.EMPTY);
	private final Acceleration beam = new Acceleration();
	/** What it takes in a tick at most, so that several generators do not hurry it. */
	private final MachineBuffer power = new MachineBuffer(StarkPower.ACCELERATOR_RATE, this::setChanged);
	private boolean working, held, stale;
	private int idle = GRACE;
	private long taken, rate;
	/** Client: the way the beam has gone, and the progress shown, which follows the real one. */
	private float angle, angleBefore, shown, shownBefore;
	private int flash;

	public ParticleAcceleratorBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.ACCELERATOR_ENTITY, pos, state);
	}

	@Override
	public MachineBuffer power() {
		return power;
	}

	public Acceleration beam() {
		return beam;
	}

	/** The beam is turning. */
	public boolean isWorking() {
		return working;
	}

	private boolean isLoaded() {
		return items.subList(VIBRANIUM, ELEMENT).stream().noneMatch(ItemStack::isEmpty);
	}

	void tick() {
		ServerLevel server = (ServerLevel) level;
		held = server.hasNeighborSignal(worldPosition);
		boolean ready = isLoaded() && !held;
		long used = ready ? beam.tick(power.amount) : 0;
		if (used > 0) {
			power.use(used);
			taken += used;
			idle = 0;
			setChanged();
		} else if (idle < GRACE) idle++;
		boolean on = ready && idle < GRACE;
		if (beam.isDone()) {
			finish(server);
			on = false;
		}
		boolean measure = server.getGameTime() % MEASURE == 0;
		if (measure) {
			rate = taken / MEASURE;
			taken = 0;
		}
		if (on && server.getGameTime() % 60 == 0) server.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.35f, 0.9f + beam.part());
		if (on != working) {
			working = on;
			stale = true;
			if (on || getItem(ELEMENT).isEmpty()) ReactorBay.startSound(level, worldPosition, on);
		}
		int stage = !getItem(ELEMENT).isEmpty() ? Acceleration.STAGES + 1 : on ? beam.stage() : 0;
		if (getBlockState().getValue(ParticleAcceleratorBlock.STAGE) != stage) {
			level.setBlock(worldPosition, getBlockState().setValue(ParticleAcceleratorBlock.STAGE, stage), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		if (!stale && !(measure && on)) return;
		stale = false;
		level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	private void finish(ServerLevel server) {
		for (int i = VIBRANIUM; i < ELEMENT; i++) items.set(i, ItemStack.EMPTY);
		beam.set(0);
		setItem(ELEMENT, new ItemStack(StarkItems.NEW_ELEMENT));
		server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8f, 1.2f);
		server.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9f, 1.5f);
		server.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 0.95, worldPosition.getZ() + 0.5, 12, 0.1, 0.1, 0.1, 0.6);
	}

	// ------------------------------------------------------------------------------------------------ by hand

	/** One, or all that fit for a crouching player. */
	void put(ServerPlayer player, ItemStack stack) {
		boolean in = false;
		for (int i = VIBRANIUM; i < ELEMENT && (!in || player.isShiftKeyDown()); i++) {
			if (stack.isEmpty() || !canPlaceItem(i, stack)) continue;
			setItem(i, stack.copyWithCount(1));
			stack.consume(1, player);
			in = true;
		}
		if (in) level.playSound(null, worldPosition, SoundEvents.VAULT_INSERT_ITEM, SoundSource.BLOCKS, 0.6f, 1.6f);
		tell(player);
	}

	/** The element comes out; else, for a crouching player, what was put in for nothing yet. */
	void empty(ServerPlayer player) {
		boolean out = give(player, ELEMENT);
		if (!out && player.isShiftKeyDown() && !beam.isStarted()) for (int i = VIBRANIUM; i < ELEMENT; i++) out |= give(player, i);
		if (out) level.playSound(null, worldPosition, SoundEvents.VAULT_EJECT_ITEM, SoundSource.BLOCKS, 0.6f, 1.4f);
		else tell(player);
	}

	private boolean give(ServerPlayer player, int slot) {
		if (getItem(slot).isEmpty()) return false;
		player.getInventory().placeItemBackInInventory(removeItemNoUpdate(slot), Prediction.SERVER_ONLY);
		return true;
	}

	/** For its screen. */
	private final ContainerData shownData = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case AcceleratorMenu.PERCENT -> beam.percent();
				case AcceleratorMenu.RATE -> working ? (int) rate : 0;
				default -> state().ordinal();
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return AcceleratorMenu.DATA;
		}
	};

	private AcceleratorMenu.State state() {
		if (!getItem(ELEMENT).isEmpty()) return AcceleratorMenu.State.DONE;
		if (!isLoaded()) return AcceleratorMenu.State.EMPTY;
		if (held) return AcceleratorMenu.State.HELD;
		return idle >= GRACE && power.amount == 0 ? AcceleratorMenu.State.NO_CURRENT : AcceleratorMenu.State.WORKS;
	}

	void open(ServerPlayer player) {
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new AcceleratorMenu(id, inventory, this, shownData), getBlockState().getBlock().getName()));
	}

	/** In a few words, over the hotbar. */
	void tell(ServerPlayer player) {
		if (!getItem(ELEMENT).isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.accelerator.ready"));
			return;
		}
		if (!isLoaded()) {
			int diamonds = (int) items.subList(DIAMONDS, ELEMENT).stream().filter(stack -> !stack.isEmpty()).count();
			player.sendOverlayMessage(Component.translatable("message.mcu.accelerator.needs", getItem(VIBRANIUM).getCount(), diamonds));
			return;
		}
		MutableComponent words = Component.translatable("message.mcu.accelerator.progress", beam.percent());
		if (held) words.append(" · ").append(Component.translatable("message.mcu.accelerator.held").withStyle(ChatFormatting.RED));
		else if (idle >= GRACE && power.amount == 0) words.append(" · ").append(MachineBuffer.noneWords());
		else if (rate > 0) words.append(" · ").append(Component.translatable("message.mcu.accelerator.rate", rate));
		player.sendOverlayMessage(words);
	}

	// ------------------------------------------------------------------------------------------------ client

	void clientTick() {
		angleBefore = angle;
		shownBefore = shown;
		if (working) {
			shown += (beam.part() - shown) * 0.12f;
			angle += Acceleration.speed(shown);
		} else shown = shownBefore = beam.part();
		if (flash > 0) flash--;
	}

	public float angle(float partial) {
		return Mth.lerp(partial, angleBefore, angle);
	}

	public float shown(float partial) {
		return Mth.lerp(partial, shownBefore, shown);
	}

	/** 1 when the element appears, then down to 0. */
	public float flash(float partial) {
		return Math.max(0, flash - partial) / FLASH;
	}

	// ------------------------------------------------------------------------------------------------ hoppers

	@Override
	public int getContainerSize() {
		return items.size();
	}

	@Override
	public boolean isEmpty() {
		return items.stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		return changed(ContainerHelper.removeItem(items, slot, count));
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return changed(ContainerHelper.takeItem(items, slot));
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		changed(items.set(slot, stack));
	}

	/** Sent at the end of the tick, with whatever else happens until then. */
	private ItemStack changed(ItemStack what) {
		stale = true;
		setChanged();
		return what;
	}

	@Override
	public void clearContent() {
		items.clear();
		changed(ItemStack.EMPTY);
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	/** Nothing goes in as long as the element has not come out. */
	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return slot != ELEMENT && getItem(slot).isEmpty() && getItem(ELEMENT).isEmpty() && stack.is(slot == VIBRANIUM ? Phase1Items.VIBRANIUM_INGOT : Items.DIAMOND);
	}

	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack stack) {
		return slot == ELEMENT;
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return side == Direction.DOWN ? RESULT : INSIDE;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
		return canPlaceItem(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return slot == ELEMENT;
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	// ------------------------------------------------------------------------------------------------ saved and sent

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		ContainerHelper.saveAllItems(out, items, true);
		out.putLong("Done", beam.done());
		power.write(out);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		boolean before = beam.part() > Acceleration.STRIKES && getItem(ELEMENT).isEmpty();
		items.clear();
		ContainerHelper.loadAllItems(in, items);
		beam.set(in.getLongOr("Done", 0));
		power.read(in);
		working = in.getBooleanOr("Working", false);
		if (before && !getItem(ELEMENT).isEmpty() && level != null && level.isClientSide()) flash = FLASH;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = saveWithoutMetadata(registries);
		tag.putBoolean("Working", working);
		return tag;
	}
}
