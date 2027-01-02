package com.mcumod.phases.phase3.nidavellir;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.nidavellir.StarForge.Work;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Holds the metal, and melts it while somebody keeps the iris open. The one who does stands in the full force of a star: it
 * burns, a little less whoever has the powers of Thor. Let go, and the metal cools down.
 */
public class StarCrucibleBlockEntity extends BlockEntity {

	public static final StarForge<Item> FORGE = new StarForge<>();
	/** Ticks of light the metal needs. */
	public static final int MELT = 200;
	/** The game repeats a click held down every four ticks; a little more, for slow connections. */
	private static final int GRIP = 12;
	/** Thirty points in all for a mortal, who needs armour, healing or friends to relay them; fifteen for Thor. */
	private static final int BURN_EVERY = 20;
	private static final float BURN = 3f, BURN_THOR = 1.5f;
	/** The iris closes this long after it was let go. */
	private static final int CLOSES = 20;

	static {
		FORGE.add("mjolnir", Map.of(Phase3Items.URU_INGOT, 5, Items.LEATHER, 2), () -> Phase1Items.MJOLNIR);
		FORGE.add("stormbreaker", Map.of(Phase3Items.URU_INGOT, 5, Phase3Items.GROOT_BRANCH, 2), () -> Phase3Items.STORMBREAKER);
		FORGE.add("infinity_gauntlet", Map.of(Phase3Items.URU_INGOT, 5, Items.GOLD_BLOCK, 2), () -> Phase2Items.INFINITY_GAUNTLET);
	}

	private final NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
	private int melted;
	private long held = Long.MIN_VALUE / 2;
	/** Last time the handle was touched, for whatever reason. */
	private long touched = Long.MIN_VALUE / 2;
	private boolean open;

	public StarCrucibleBlockEntity(BlockPos pos, BlockState state) {
		super(NidavellirBlocks.CRUCIBLE_ENTITY, pos, state);
	}

	public static boolean isMaterial(Item item) {
		return FORGE.all().stream().anyMatch(work -> work.cost().containsKey(item));
	}

	private Map<Item, Integer> contents() {
		Map<Item, Integer> contents = new LinkedHashMap<>();
		for (ItemStack stack : items) if (!stack.isEmpty()) contents.merge(stack.getItem(), stack.getCount(), Integer::sum);
		return contents;
	}

	/** As many as are still needed. */
	void put(ServerPlayer player, ItemStack stack) {
		int before = stack.getCount();
		Item item = stack.getItem();
		while (!stack.isEmpty() && FORGE.accepts(contents(), item)) {
			ItemStack one = stack.copyWithCount(1);
			if (!store(one)) break;
			if (player.isCreative()) {
				if (--before <= 0) break;
			} else {
				stack.shrink(1);
			}
		}
		level.playSound(null, worldPosition, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.4f, 1.4f);
		changed();
		tell(player);
	}

	private boolean store(ItemStack one) {
		int place = CrucibleMenu.place(one.getItem());
		ItemStack there = items.get(place);
		if (there.isEmpty()) {
			items.set(place, one);
			return true;
		}
		if (!ItemStack.isSameItemSameComponents(there, one) || there.getCount() >= there.getMaxStackSize()) return false;
		there.grow(1);
		return true;
	}

	/** Filled before each thing had its place. */
	private void sort() {
		List<ItemStack> all = items.stream().filter(stack -> !stack.isEmpty()).toList();
		items.replaceAll(stack -> ItemStack.EMPTY);
		int spare = CrucibleMenu.PLACES;
		for (ItemStack stack : all) {
			int place = CrucibleMenu.place(stack.getItem());
			items.set(items.get(place).isEmpty() ? place : spare++, stack);
		}
	}

	/** Its two places, for its screen: no hopper reaches them. */
	private final class Basin implements Container {
		@Override
		public int getContainerSize() {
			return CrucibleMenu.PLACES;
		}

		@Override
		public boolean isEmpty() {
			return contents().isEmpty();
		}

		@Override
		public ItemStack getItem(int place) {
			return items.get(place);
		}

		@Override
		public ItemStack removeItem(int place, int count) {
			ItemStack out = ContainerHelper.removeItem(items, place, count);
			if (!out.isEmpty()) changed();
			return out;
		}

		@Override
		public ItemStack removeItemNoUpdate(int place) {
			return ContainerHelper.takeItem(items, place);
		}

		@Override
		public void setItem(int place, ItemStack stack) {
			items.set(place, stack);
			changed();
		}

		@Override
		public void setChanged() {
			changed();
		}

		@Override
		public boolean stillValid(Player player) {
			return Container.stillValidBlockEntity(StarCrucibleBlockEntity.this, player);
		}

		@Override
		public void clearContent() {
			items.replaceAll(stack -> ItemStack.EMPTY);
			changed();
		}
	}

	void open(ServerPlayer player) {
		ContainerData shown = new ContainerData() {
			@Override
			public int get(int index) {
				return melted == 0 ? 0 : Math.max(1, 100 * melted / MELT);
			}

			@Override
			public void set(int index, int value) {
			}

			@Override
			public int getCount() {
				return CrucibleMenu.DATA;
			}
		};
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CrucibleMenu(id, inventory, new Basin(), shown), getBlockState().getBlock().getName()));
	}

	void empty(ServerPlayer player) {
		if (melted > 0) return;
		for (int i = 0; i < items.size(); i++) {
			if (!items.get(i).isEmpty()) player.getInventory().placeItemBackInInventory(items.get(i), Prediction.SERVER_ONLY);
			items.set(i, ItemStack.EMPTY);
		}
		changed();
	}

	/** What is still missing, for each weapon that can still be made. */
	void tell(ServerPlayer player) {
		Map<Item, Integer> contents = contents();
		Work<Item> ready = FORGE.ready(contents);
		if (ready != null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.forge_ready", ready.result().get().getDefaultInstance().getHoverName()));
			return;
		}
		for (Work<Item> work : FORGE.possible(contents)) {
			MutableComponent missing = Component.empty();
			work.cost().forEach((item, count) -> {
				int more = count - contents.getOrDefault(item, 0);
				if (more <= 0) return;
				if (!missing.getSiblings().isEmpty()) missing.append(", ");
				missing.append(more + " × ").append(item.getDefaultInstance().getHoverName());
			});
			player.sendSystemMessage(Component.translatable("message.mcu.forge_missing", work.result().get().getDefaultInstance().getHoverName(), missing));
		}
	}

	/** Called again and again while the handle is held. */
	void hold(ServerPlayer player) {
		long now = level.getGameTime();
		// Said once, not again and again to somebody who keeps the handle down.
		boolean still = now - touched <= GRIP;
		touched = now;
		if (FORGE.ready(contents()) == null) {
			if (!still) tell(player);
			return;
		}
		if (!open) turn(true);
		held = now;
		if (player.isCreative() || !(level instanceof ServerLevel server) || now % BURN_EVERY >= 4) return;
		player.hurtServer(server, server.damageSources().inFire(), HeroPowers.has(player, ThorAbilities.PATH) ? BURN_THOR : BURN);
	}

	static void serverTick(Level level, BlockPos pos, BlockState state, StarCrucibleBlockEntity crucible) {
		crucible.tick((ServerLevel) level);
	}

	private void tick(ServerLevel server) {
		long since = server.getGameTime() - held;
		Work<Item> work = FORGE.ready(contents());
		if (open && since <= GRIP && work != null) {
			melted++;
			if (melted % 5 == 0) server.sendParticles(ParticleTypes.LAVA, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0);
			if (melted % 20 == 0) {
				server.playSound(null, worldPosition, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 1.2f, 0.7f + melted / 400f);
				Component progress = Component.translatable("message.mcu.forge_melting", 100 * melted / MELT);
				server.players().stream().filter(p -> p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 24 * 24).forEach(p -> p.sendOverlayMessage(progress));
			}
			if (melted >= MELT) finish(server, work);
		} else if (melted > 0) {
			melted = Math.max(0, melted - 2);
		}
		if (open && since > CLOSES) turn(false);
		show();
	}

	private void finish(ServerLevel server, Work<Item> work) {
		items.replaceAll(stack -> ItemStack.EMPTY);
		melted = 0;
		double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.3, z = worldPosition.getZ() + 3;
		ItemEntity made = new ItemEntity(server, x, y, z, new ItemStack(work.result().get()));
		made.setDeltaMovement(0, 0, 0);
		server.addFreshEntity(made);
		server.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 0.5, z, 120, 0.5, 0.8, 0.5, 0.5);
		server.sendParticles(ParticleTypes.LAVA, x, y + 0.7, worldPosition.getZ() + 0.5, 40, 0.4, 0.3, 0.4, 0);
		server.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.5f, 0.6f);
		server.playSound(null, worldPosition, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 1.5f, 1f);
		Component done = Component.translatable("message.mcu.forge_done." + work.name());
		server.players().stream().filter(p -> p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 32 * 32).forEach(p -> p.sendSystemMessage(done));
		turn(false);
		changed();
	}

	/** Every petal at once. */
	private void turn(boolean opening) {
		open = opening;
		int radius = NidavellirPlan.IRIS;
		for (BlockPos pos : BlockPos.betweenClosed(-radius, NidavellirPlan.STAR_Y - radius, NidavellirPlan.IRIS_Z, radius, NidavellirPlan.STAR_Y + radius, NidavellirPlan.IRIS_Z)) {
			BlockState petal = level.getBlockState(pos);
			if (petal.is(NidavellirBlocks.IRIS)) level.setBlock(pos, petal.setValue(ForgeIrisBlock.OPEN, opening), 2);
		}
		level.playSound(null, 0, NidavellirPlan.STAR_Y, NidavellirPlan.IRIS_Z, opening ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 3f, 0.5f);
		if (opening) level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2f, 0.6f);
		setChanged();
	}

	/** The state every client sees. */
	private void show() {
		int fill = melted > 0 ? StarCrucibleBlock.MOLTEN : contents().isEmpty() ? StarCrucibleBlock.EMPTY : StarCrucibleBlock.FILLED;
		if (getBlockState().getValue(StarCrucibleBlock.FILL) != fill) level.setBlock(worldPosition, getBlockState().setValue(StarCrucibleBlock.FILL, fill), 3);
	}

	private void changed() {
		setChanged();
		show();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items.replaceAll(stack -> ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		sort();
		melted = input.getIntOr("melted", 0);
		open = input.getBooleanOr("open", false);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items, true);
		output.putInt("melted", melted);
		output.putBoolean("open", open);
	}
}
