package com.mcumod.phases.stark;

import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.menu.ReactorMenu;
import com.mcumod.phases.stark.power.PowerFlow;
import com.mcumod.phases.stark.power.PowerReceiver;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.ticks.ContainerSingleItem;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleSidedEnergyContainer;

/** The single place is for palladium: hoppers fill it, nothing takes it out. */
public class ArcGeneratorBlockEntity extends BlockEntity implements ContainerSingleItem, ReactorMenu.Host {

	/** Ticks over which what is taken is measured, for the player. */
	private static final int MEASURE = 20;

	private final ReactorBay bay = new ReactorBay();
	private final Stored stored = new Stored();
	/** Machines and cables on the sides current comes out of. */
	private List<PowerReceiver> around;
	private Direction facing;
	/** A redstone signal holds it: nothing comes out. */
	private boolean held;
	/** What was there after the last tick of work, then what has been taken since the last measure, and the measure. */
	private long made, taken, rate;

	/** Waiting to be taken: a few ticks of work. */
	private final class Stored extends SimpleSidedEnergyContainer {

		@Override
		public long getCapacity() {
			StarkPower.Output output = output();
			return output == null ? 0 : output.capacity();
		}

		@Override
		public long getMaxInsert(Direction side) {
			return 0;
		}

		@Override
		public long getMaxExtract(Direction side) {
			return held ? 0 : Long.MAX_VALUE;
		}

		@Override
		protected void onFinalCommit() {
			setChanged();
		}
	}

	public ArcGeneratorBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.GENERATOR_ENTITY, pos, state);
	}

	static void register() {
		EnergyStorage.SIDED.registerForBlockEntity((machine, side) ->
				side == machine.getBlockState().getValue(ArcGeneratorBlock.FACING) ? null : machine.stored.getSideStorage(side), StarkBlocks.GENERATOR_ENTITY);
	}

	/** Null without a reactor. */
	public StarkPower.Output output() {
		return StarkPower.of(ReactorBay.reactor(getBlockState()));
	}

	/** FE a tick taken from it, over the last second. */
	public long rate() {
		return rate;
	}

	/** It can give current, whether somebody takes it or not. */
	public boolean isRunning() {
		return getBlockState().getValue(ArcGeneratorBlock.LIT);
	}

	@Override
	public ReactorBay bay() {
		return bay;
	}

	void tick() {
		if (!(level instanceof ServerLevel server)) return;
		held = level.hasNeighborSignal(worldPosition);
		taken += made - stored.amount;
		if (level.getGameTime() % MEASURE == 0) {
			rate = taken / MEASURE;
			taken = 0;
		}
		StarkPower.Output output = output();
		boolean on = output != null && !held && bay.isFed(output.ingot());
		if (on) {
			long more = output.make(stored.amount, () -> bay.burn(output.ingot()));
			stored.amount += more;
			if (more > 0) setChanged();
		}
		made = stored.amount;
		if (!held && stored.amount > 0) push(server);
		if (on == getBlockState().getValue(ArcGeneratorBlock.LIT)) return;
		level.setBlock(worldPosition, getBlockState().setValue(ArcGeneratorBlock.LIT, on), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		ReactorBay.startSound(level, worldPosition, on);
	}

	private void push(ServerLevel server) {
		Direction front = getBlockState().getValue(ArcGeneratorBlock.FACING);
		if (around == null || front != facing) {
			facing = front;
			around = Stream.of(Direction.values()).filter(side -> side != front)
					.map(side -> new PowerReceiver(server, worldPosition.relative(side), List.of(side.getOpposite()))).toList();
		}
		try (Transaction transaction = Transaction.openOuter()) {
			long given = PowerFlow.share(around, stored.amount, null, server.getServer().getTickCount(), transaction);
			if (given > 0 && stored.getSideStorage(null).extract(given, transaction) == given) transaction.commit();
		}
	}

	// ------------------------------------------------------------------------------------------------ by hand

	/** Puts that reactor in and gives back the one that was there; 0 only takes it. */
	void swap(ServerPlayer player, InteractionHand hand, int which) {
		int before = getBlockState().getValue(ArcGeneratorBlock.REACTOR);
		if (before == which) {
			tell(player);
			return;
		}
		ReactorBay.exchange(player, hand, before, which);
		plug(which);
		if (which > 0) tell(player);
	}

	@Override
	public int plugged() {
		return getBlockState().getValue(ArcGeneratorBlock.REACTOR);
	}

	@Override
	public void plug(int which) {
		level.setBlock(worldPosition, getBlockState().setValue(ArcGeneratorBlock.REACTOR, which).setValue(ArcGeneratorBlock.LIT, false), Block.UPDATE_ALL);
		stored.amount = made = Math.min(stored.amount, stored.getCapacity());
		setChanged();
		ReactorBay.exchangeSound(level, worldPosition, which);
	}

	@Override
	public int shown(int data) {
		StarkPower.Output output = output();
		if (output == null) return 0;
		return (int) switch (data) {
			case ReactorMenu.NOW -> rate;
			case ReactorMenu.MOST -> output.rate();
			case ReactorMenu.MINUTES -> output.ingot() > 0 ? bay.minutes(output.ingot()) : 0;
			case ReactorMenu.BURNS -> output.ingot() > 0 ? 1 : 0;
			case ReactorMenu.HELD -> held ? 1 : 0;
			default -> 0;
		};
	}

	void open(ServerPlayer player) {
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ReactorMenu(id, inventory, this), getBlockState().getBlock().getName()));
	}

	void feed(ServerPlayer player, ItemStack stack) {
		if (bay.feed(level, worldPosition, player, stack)) setChanged();
		tell(player);
	}

	/** In a few words, over the hotbar. */
	void tell(ServerPlayer player) {
		StarkPower.Output output = output();
		if (output == null) {
			player.sendOverlayMessage(ReactorBay.emptyWords());
			return;
		}
		MutableComponent words = Component.translatable("message.mcu.arc_generator.output", rate, output.rate());
		bay.tell(words, output.ingot(), held);
		player.sendOverlayMessage(words);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null) ReactorBay.drop(level, pos, state);
	}

	// ------------------------------------------------------------------------------------------------ palladium

	@Override
	public ItemStack getTheItem() {
		return bay.palladium();
	}

	@Override
	public void setTheItem(ItemStack stack) {
		bay.setPalladium(stack);
		setChanged();
	}

	@Override
	public int getMaxStackSize() {
		return ReactorBay.STOCK;
	}

	/** Hoppers look at the size of the stack, not at ours. */
	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return stack.is(Phase1Items.PALLADIUM_INGOT) && getTheItem().getCount() < ReactorBay.STOCK;
	}

	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack stack) {
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		bay.write(out);
		out.putLong("Energy", stored.amount);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		bay.read(in);
		stored.amount = made = in.getLongOr("Energy", 0);
	}
}
