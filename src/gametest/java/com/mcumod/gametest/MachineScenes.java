package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.machine.BenchScreen;
import com.mcumod.client.gui.machine.CrucibleScreen;
import com.mcumod.client.gui.machine.MachineScreen;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.nidavellir.CrucibleMenu;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.stark.menu.MachineMenu;
import com.mcumod.phases.wakanda.block.BenchMenu;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The screens of the machines: what goes in, what comes out, and that nothing is lost on the way. */
final class MachineScenes extends HeroScenes {

	private final BlockPos at;

	MachineScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		at = new BlockPos(60, y, -2);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("time set noon");
		command("gamemode survival @a");
		server(this::reset);
		command("tp @a 60.5 " + y + " 0.8 180 35");
		ctx.waitTicks(10);
		bench();
		crucible();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ the bench

	private void bench() {
		ItemStack named = new ItemStack(Phase1Items.piece(Phase3Suits.BLACK_PANTHER, SuitPiece.CHEST));
		named.setDamageValue(30);
		set("mcu:shuri_bench");
		pack(named, new ItemStack(Phase1Items.VIBRANIUM_INGOT, 20), new ItemStack(Phase1Items.ARC_REACTOR), new ItemStack(StarkItems.STARK_CIRCUIT, 2), new ItemStack(Items.DIAMOND));
		click();
		check("the bench has a screen", opened(BenchScreen.class));
		look("m0_bench_empty");
		bag(Items.DIAMOND);
		check("a diamond has no place in it", empty());
		bag(named.getItem());
		check("the piece goes in, nothing comes of it alone", in(BenchMenu.SUBJECT) == 1 && in(BenchMenu.RESULT) == 0);
		look("m1_bench_missing");
		bag(Phase1Items.VIBRANIUM_INGOT);
		check("with the vibranium, a better one", test(p -> VibraniumWeave.of(p.containerMenu.getSlot(BenchMenu.RESULT).getItem()) == 1));
		look("m2_bench_weave");
		quick(BenchMenu.RESULT);
		check("taken: two ingots, and the piece is gone from the bench", in(BenchMenu.INGOTS) == 18 && in(BenchMenu.SUBJECT) == 0 && in(BenchMenu.RESULT) == 0);
		check("with its wear", test(p -> p.getInventory().getNonEquipmentItems().stream().filter(s -> VibraniumWeave.of(s) == 1).allMatch(s -> s.getDamageValue() == 30)) && carried(named.getItem()) == 1);
		check("no second piece", ctx.computeOnClient(mc -> mc.player.getInventory().countItem(named.getItem())) == 1);
		bag(Phase1Items.ARC_REACTOR);
		check("a reactor alone makes no dome", in(BenchMenu.SUBJECT) == 1 && in(BenchMenu.RESULT) == 0);
		look("m3_bench_dome_missing");
		bag(StarkItems.STARK_CIRCUIT);
		look("m4_bench_dome");
		pick(BenchMenu.RESULT);
		check("with a circuit, the generator in hand", test(p -> p.containerMenu.getCarried().is(BaseDomes.ITEM)) && in(BenchMenu.INGOTS) == 18 - BaseDomes.INGOTS && in(BenchMenu.CIRCUIT) == 1 && in(BenchMenu.SUBJECT) == 0);
		close();
		check("left: all of it is back", carried(BaseDomes.ITEM) == 1 && carried(Phase1Items.VIBRANIUM_INGOT) == 3 && carried(StarkItems.STARK_CIRCUIT) == 1 && carried(named.getItem()) == 1);

		server(p -> p.getInventory().clearContent());
		ItemStack done = new ItemStack(named.getItem());
		done.set(VibraniumWeave.LEVEL, VibraniumWeave.MOST);
		pack(done, new ItemStack(Phase1Items.VIBRANIUM_INGOT, 20));
		click();
		bag(named.getItem());
		bag(Phase1Items.VIBRANIUM_INGOT);
		check("three times and no more", in(BenchMenu.SUBJECT) == 1 && in(BenchMenu.RESULT) == 0);
		set("air");
		ctx.waitTicks(5);
		check("broken while open: it closes", ctx.computeOnClient(mc -> mc.gui.screen() == null));
		check("and gives everything back", carried(done.getItem()) == 1 && carried(Phase1Items.VIBRANIUM_INGOT) == 20);
	}

	// ------------------------------------------------------------------------------------------------ the crucible

	private void crucible() {
		set("mcu:star_crucible");
		pack(new ItemStack(Phase3Items.URU_INGOT, 12), new ItemStack(Items.LEATHER, 5), new ItemStack(Items.GOLD_BLOCK, 5), new ItemStack(Items.DIAMOND));
		click();
		check("the crucible has a screen", opened(CrucibleScreen.class));
		look("n0_crucible_empty");
		bag(Items.DIAMOND);
		check("a diamond has no place in it either", empty());
		bag(Phase3Items.URU_INGOT);
		check("five of uru and no more", in(CrucibleMenu.METAL) == 5 && carried(Phase3Items.URU_INGOT) == 7);
		bag(Items.LEATHER);
		check("two of leather", in(CrucibleMenu.REST) == 2 && carried(Items.LEATHER) == 3);
		bag(Items.GOLD_BLOCK);
		check("one weapon at a time", carried(Items.GOLD_BLOCK) == 5);
		look("n1_crucible_ready");
		quick(CrucibleMenu.REST);
		bag(Items.GOLD_BLOCK);
		check("another one instead", in(CrucibleMenu.REST) == 2 && carried(Items.LEATHER) == 5 && carried(Items.GOLD_BLOCK) == 3);
		command("data merge block " + at.getX() + " " + at.getY() + " " + at.getZ() + " {melted:150}");
		ctx.waitTicks(3);
		look("n2_crucible_melts");
		quick(CrucibleMenu.METAL);
		check("nothing comes out of molten metal", in(CrucibleMenu.METAL) == 5);
		ctx.waitTicks(80);
		quick(CrucibleMenu.METAL);
		check("once cold, it does", in(CrucibleMenu.METAL) == 0 && carried(Phase3Items.URU_INGOT) == 12);
		close();
		click();
		check("what was left is still there", in(CrucibleMenu.REST) == 2);
		close();
		// As it was written down before each thing had its place.
		command("data merge block " + at.getX() + " " + at.getY() + " " + at.getZ() + " {Items:[{Slot:0b,id:\"minecraft:leather\",count:2},{Slot:1b,id:\"mcu:uru_ingot\",count:4}]}");
		click();
		check("one filled before this version is read", in(CrucibleMenu.METAL) == 4 && in(CrucibleMenu.REST) == 2);
		set("air");
		ctx.waitTicks(5);
		check("gone while open: it closes", ctx.computeOnClient(mc -> mc.gui.screen() == null));
	}

	// ------------------------------------------------------------------------------------------------ hands

	private void set(String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
		ctx.waitTicks(3);
	}

	/** In the upper rows of the bag, in this order. */
	private void pack(ItemStack... stacks) {
		server(p -> {
			p.getInventory().clearContent();
			for (int i = 0; i < stacks.length; i++) p.getInventory().setItem(9 + i, stacks[i].copy());
		});
		ctx.waitTicks(3);
	}

	private void click() {
		server(p -> p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
		ctx.waitTicks(5);
	}

	private boolean opened(Class<? extends MachineScreen<?>> type) {
		return ctx.computeOnClient(mc -> type.isInstance(mc.gui.screen()));
	}

	private void input(int slot, ContainerInput how) {
		ctx.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, how, mc.player));
		ctx.waitTicks(4);
	}

	/** Shift-click on a place of the machine. */
	private void quick(int place) {
		input(place, ContainerInput.QUICK_MOVE);
	}

	private void pick(int place) {
		input(place, ContainerInput.PICKUP);
	}

	/** Shift-click on the first of these in the bag. */
	private void bag(Item item) {
		quick(ctx.computeOnClient(mc -> mc.player.containerMenu.slots.stream().filter(s -> !(s instanceof MachineMenu.Place) && s.getItem().is(item)).mapToInt(s -> s.index).findFirst().orElseThrow()));
	}

	/** Without what the game says in the corner. */
	private void look(String name) {
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		ctx.waitTicks(1);
		shot(name);
	}

	private int in(int place) {
		return sp.getServer().computeOnServer(s -> {
			var menu = s.getPlayerList().getPlayers().getFirst().containerMenu;
			return menu instanceof MachineMenu ? menu.getSlot(place).getItem().getCount() : -1;
		});
	}

	private boolean empty() {
		return test(p -> p.containerMenu.slots.stream().filter(s -> s instanceof MachineMenu.Place).noneMatch(s -> s.hasItem()));
	}

	private int carried(Item item) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(item));
	}

	private void close() {
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() != null) mc.gui.screen().onClose();
		});
		ctx.waitTicks(4);
	}
}
