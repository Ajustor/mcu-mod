package com.mcumod.phases.wakanda.block;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.stark.menu.MachineMenu;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** As a smithing table: nothing stays in the bench, whoever leaves takes everything back. */
public class BenchMenu extends MachineMenu {

	public static final MenuType<BenchMenu> TYPE = Registry.register(BuiltInRegistries.MENU, McuMod.id("shuri_bench"), new MenuType<>(BenchMenu::new, FeatureFlags.VANILLA_SET));
	public static final int SUBJECT = 0, INGOTS = 1, CIRCUIT = 2, RESULT = 3, INVENTORY_Y = 122;

	public enum Work {
		NONE, WEAVE, FULL, DOME
	}

	/** Says when something in it has changed. */
	private static final class Table extends SimpleContainer {
		private Runnable changed = () -> {
		};

		Table() {
			super(RESULT + 1);
		}

		@Override
		public void setChanged() {
			super.setChanged();
			changed.run();
		}
	}

	private final ContainerLevelAccess access;
	private final Table table;
	private boolean busy;

	BenchMenu(int id, Inventory inventory) {
		this(id, inventory, ContainerLevelAccess.NULL);
	}

	BenchMenu(int id, Inventory inventory, ContainerLevelAccess access) {
		this(id, inventory, access, new Table());
	}

	private BenchMenu(int id, Inventory inventory, ContainerLevelAccess access, Table table) {
		super(TYPE, id, inventory, table, new SimpleContainerData(0), INVENTORY_Y, 14, 38, 48, 38, 88, 38, 146, 38);
		this.access = access;
		this.table = table;
		table.changed = this::weigh;
	}

	public static void bootstrap() {
	}

	private static boolean weaves(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && piece.suit() == Phase3Suits.BLACK_PANTHER;
	}

	public Work work() {
		ItemStack subject = machine.getItem(SUBJECT);
		if (subject.is(Phase1Items.ARC_REACTOR)) return Work.DOME;
		return !weaves(subject) ? Work.NONE : VibraniumWeave.of(subject) >= VibraniumWeave.MOST ? Work.FULL : Work.WEAVE;
	}

	/** Ingots it takes. */
	public int price() {
		return switch (work()) {
			case DOME -> BaseDomes.INGOTS;
			case WEAVE -> VibraniumWeave.price(VibraniumWeave.of(machine.getItem(SUBJECT)));
			default -> 0;
		};
	}

	/** Times that piece has been here. */
	public int woven() {
		return VibraniumWeave.of(machine.getItem(SUBJECT));
	}

	/** What lies in front of whoever uses it makes the result, as soon as all of it is there. */
	private void weigh() {
		if (busy) return;
		busy = true;
		table.setItem(RESULT, made());
		busy = false;
	}

	private ItemStack made() {
		Work work = work();
		if (price() == 0 || machine.getItem(INGOTS).getCount() < price()) return ItemStack.EMPTY;
		if (work == Work.DOME) return machine.getItem(CIRCUIT).isEmpty() ? ItemStack.EMPTY : new ItemStack(BaseDomes.ITEM);
		ItemStack woven = machine.getItem(SUBJECT).copyWithCount(1);
		woven.set(VibraniumWeave.LEVEL, VibraniumWeave.of(woven) + 1);
		return woven;
	}

	@Override
	protected void taken(int place) {
		if (place != RESULT) return;
		int price = price();
		boolean dome = work() == Work.DOME;
		busy = true;
		machine.removeItem(SUBJECT, 1);
		machine.removeItem(INGOTS, price);
		if (dome) machine.removeItem(CIRCUIT, 1);
		busy = false;
		weigh();
		access.execute((level, pos) -> {
			if (level instanceof ServerLevel here) ShuriBenchBlock.works(here, pos);
		});
	}

	@Override
	protected boolean accepts(int place, ItemStack stack) {
		return switch (place) {
			case SUBJECT -> stack.is(Phase1Items.ARC_REACTOR) || weaves(stack);
			case INGOTS -> stack.is(Phase1Items.VIBRANIUM_INGOT);
			case CIRCUIT -> stack.is(StarkItems.STARK_CIRCUIT);
			default -> false;
		};
	}

	@Override
	protected int most(int place, ItemStack stack) {
		return place == SUBJECT ? 1 : super.most(place, stack);
	}

	@Override
	protected boolean releases(int place) {
		return true;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, WakandaBlocks.BENCH);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		table.changed = () -> {
		};
		table.setItem(RESULT, ItemStack.EMPTY);
		access.execute((level, pos) -> clearContainer(player, table));
	}
}
