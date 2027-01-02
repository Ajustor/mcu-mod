package com.mcumod.phases.phase3.space;

import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.power.MachineBuffer;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Two bottles side by side, filled in half a minute each as long as there is current. */
public class OxygenCompressorBlockEntity extends BlockEntity implements MachineBuffer.Owner {

	public static final int PLACES = 2;
	/** Added to each bottle every tick. */
	private static final int RATE = Oxygen.FULL / 600;
	private static final int MOST_ICE = Oxygen.FULL * 8;

	/** What is in each place, -1 for none. */
	private final int[] bottles = {-1, -1};
	/** Blocks of ice that wait for their turn, where there is no air. */
	private ItemStack spare = ItemStack.EMPTY;
	/** Oxygen still to be drawn from the ice put in. */
	private int ice;
	private final MachineBuffer power = new MachineBuffer(StarkPower.COMPRESSOR_CAPACITY, this::setChanged);

	public OxygenCompressorBlockEntity(BlockPos pos, BlockState state) {
		super(SpaceBlocks.COMPRESSOR_ENTITY, pos, state);
	}

	@Override
	public MachineBuffer power() {
		return power;
	}

	void put(ServerPlayer player, ItemStack stack) {
		int free = place(-1);
		if (free < 0) {
			tell(player, Component.translatable("message.mcu.oxygen_full"));
			return;
		}
		bottles[free] = stack.getOrDefault(Oxygen.LEFT, 0);
		stack.consume(1, player);
		sound(player, 1.4f);
		changed();
		if (dry()) tell(player, Component.translatable("message.mcu.oxygen_needs_ice"));
		else if (!hasCurrent()) player.sendOverlayMessage(MachineBuffer.noneWords());
	}

	void feed(ServerPlayer player, ItemStack stack) {
		int more = OxygenCompressorBlock.ice(stack);
		if (ice + more > MOST_ICE) {
			tell(player, Component.translatable("message.mcu.oxygen_ice", ice * 100 / Oxygen.FULL));
			return;
		}
		ice += more;
		stack.consume(1, player);
		level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.5f, 1.2f);
		tell(player, Component.translatable("message.mcu.oxygen_ice", ice * 100 / Oxygen.FULL));
		setChanged();
	}

	/** The fullest first. */
	void take(ServerPlayer player) {
		int most = Math.max(bottles[0], bottles[1]);
		if (most < 0) {
			tell(player, Component.translatable("message.mcu.oxygen_empty"));
			return;
		}
		bottles[place(most)] = -1;
		player.getInventory().placeItemBackInInventory(Oxygen.bottle(most), Prediction.SERVER_ONLY);
		sound(player, 1.7f);
		tell(player, Component.translatable("message.mcu.oxygen_taken", most * 100 / Oxygen.FULL));
		changed();
	}

	private void sound(ServerPlayer player, float pitch) {
		level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, pitch);
	}

	private void tell(ServerPlayer player, MutableComponent words) {
		player.sendOverlayMessage(hasCurrent() ? words : words.append(" · ").append(MachineBuffer.noneWords()));
	}

	private boolean hasCurrent() {
		return StarkPower.compressorRuns(getBlockState().getValue(OxygenCompressorBlock.RUNNING), power.amount);
	}

	/** Nothing to work with. */
	private boolean dry() {
		return ice <= 0 && spare.isEmpty() && Vacuum.isAirless(level);
	}

	/** The first that holds that, -1 for none. */
	private int place(int left) {
		for (int i = 0; i < PLACES; i++) if (bottles[i] == left) return i;
		return -1;
	}

	/** Its places, for its screen: no hopper reaches them. */
	private final class Rack implements Container {
		@Override
		public int getContainerSize() {
			return CompressorMenu.PLACES;
		}

		@Override
		public boolean isEmpty() {
			return bottles[0] < 0 && bottles[1] < 0 && spare.isEmpty();
		}

		@Override
		public ItemStack getItem(int place) {
			return place == CompressorMenu.ICE ? spare : bottles[place] < 0 ? ItemStack.EMPTY : Oxygen.bottle(bottles[place]);
		}

		@Override
		public ItemStack removeItem(int place, int count) {
			if (place != CompressorMenu.ICE) return count > 0 ? removeItemNoUpdate(place) : ItemStack.EMPTY;
			ItemStack out = spare.split(count);
			changed();
			return out;
		}

		@Override
		public ItemStack removeItemNoUpdate(int place) {
			ItemStack out = getItem(place);
			setItem(place, ItemStack.EMPTY);
			return out;
		}

		@Override
		public void setItem(int place, ItemStack stack) {
			if (place == CompressorMenu.ICE) spare = stack;
			else bottles[place] = stack.isEmpty() ? -1 : stack.getOrDefault(Oxygen.LEFT, 0);
			changed();
		}

		@Override
		public void setChanged() {
			changed();
		}

		@Override
		public boolean stillValid(Player player) {
			return Container.stillValidBlockEntity(OxygenCompressorBlockEntity.this, player);
		}

		@Override
		public void clearContent() {
			for (int i = 0; i < CompressorMenu.PLACES; i++) setItem(i, ItemStack.EMPTY);
		}
	}

	void open(ServerPlayer player) {
		ContainerData shown = new ContainerData() {
			@Override
			public int get(int index) {
				return switch (index) {
					case CompressorMenu.MELTED -> Math.ceilDiv(ice * 100, Oxygen.FULL);
					case CompressorMenu.CURRENT -> hasCurrent() ? 1 : 0;
					default -> Vacuum.isAirless(level) ? 1 : 0;
				};
			}

			@Override
			public void set(int index, int value) {
			}

			@Override
			public int getCount() {
				return CompressorMenu.DATA;
			}
		};
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CompressorMenu(id, inventory, new Rack(), shown), getBlockState().getBlock().getName()));
	}

	void tick() {
		boolean run = false, current = hasCurrent();
		for (int i = 0; i < PLACES && current && !dry(); i++) {
			int more = bottles[i] < 0 ? 0 : Math.min(RATE, Oxygen.FULL - bottles[i]);
			if (more <= 0) continue;
			run = true;
			bottles[i] += more;
			if (Vacuum.isAirless(level)) {
				if (ice <= 0) {
					ice += OxygenCompressorBlock.ice(spare);
					spare.shrink(1);
				}
				ice = Math.max(0, ice - more);
			}
			if (bottles[i] == Oxygen.FULL) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7f, 1.4f);
		}
		if (run) {
			power.use(StarkPower.COMPRESSOR_RATE); // for both alike
			setChanged();
			if (level.getGameTime() % 30 == 0) level.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5f, 1.8f);
			if (level.getGameTime() % 8 == 0) ((ServerLevel) level).sendParticles(ParticleTypes.SNOWFLAKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5, 1, 0.15, 0, 0.15, 0.005);
		}
		if (getBlockState().getValue(OxygenCompressorBlock.RUNNING) != run) level.setBlock(worldPosition, getBlockState().setValue(OxygenCompressorBlock.RUNNING, run), 3);
	}

	private void changed() {
		setChanged();
		level.setBlock(worldPosition, getBlockState().setValue(OxygenCompressorBlock.BOTTLES, (bottles[0] < 0 ? 0 : 1) + (bottles[1] < 0 ? 0 : 1)), 3);
	}

	/** Broken: the bottles fall out. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null) {
			for (int one : bottles) if (one >= 0) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), Oxygen.bottle(one));
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), spare);
		}
		Arrays.fill(bottles, -1);
		spare = ItemStack.EMPTY;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		Arrays.fill(bottles, -1);
		for (int i = 0; i < Math.min(PLACES, input.getIntOr("bottles", 0)); i++) bottles[i] = input.getIntOr("bottle_" + i, 0);
		spare = input.read("spare_ice", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		ice = input.getIntOr("ice", 0);
		power.read(input);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("bottles", PLACES);
		for (int i = 0; i < PLACES; i++) output.putInt("bottle_" + i, bottles[i]);
		if (!spare.isEmpty()) output.store("spare_ice", ItemStack.CODEC, spare);
		output.putInt("ice", ice);
		power.write(output);
	}
}
