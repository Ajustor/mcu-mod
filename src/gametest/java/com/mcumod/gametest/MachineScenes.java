package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.machine.BenchScreen;
import com.mcumod.client.gui.machine.CompressorScreen;
import com.mcumod.client.gui.machine.CradleScreen;
import com.mcumod.client.gui.machine.CrucibleScreen;
import com.mcumod.client.gui.machine.MachineScreen;
import com.mcumod.client.gui.machine.ReactorScreen;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.synth.CradleBlock;
import com.mcumod.phases.phase2.synth.CradleMenu;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.nidavellir.CrucibleMenu;
import com.mcumod.phases.phase3.space.CompressorMenu;
import com.mcumod.phases.phase3.space.Oxygen;
import com.mcumod.phases.stark.ArcGeneratorBlock;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.menu.MachineMenu;
import com.mcumod.phases.stark.menu.ReactorMenu;
import com.mcumod.phases.stark.power.MachineBuffer;
import com.mcumod.phases.wakanda.block.BenchMenu;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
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
		if ("power".equals(Played.part(""))) {
			generator();
			compressor();
			cradle();
		} else {
			bench();
			crucible();
		}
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
		check("broken while open: it closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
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
		check("gone while open: it closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
	}

	// ------------------------------------------------------------------------------------------------ the generator

	private void generator() {
		set("mcu:arc_generator[facing=south]");
		pack(new ItemStack(Phase1Items.ARC_REACTOR), new ItemStack(Phase1Items.PALLADIUM_INGOT, 20), new ItemStack(Phase1Items.ARC_REACTOR_NANOTECH), new ItemStack(Items.DIAMOND));
		click();
		check("the generator has a screen", opened(ReactorScreen.class));
		look("o0_generator_empty");
		bag(Items.DIAMOND);
		check("a diamond has no place in it", empty());
		bag(Phase1Items.ARC_REACTOR);
		check("the reactor is in the block", in(ReactorMenu.REACTOR) == 1 && plugged() == 1 && carried(Phase1Items.ARC_REACTOR) == 0);
		look("o1_generator_hungry");
		bag(Phase1Items.PALLADIUM_INGOT);
		check("sixteen ingots and no more, the first of them burning", until(20, () -> in(ReactorMenu.FUEL) == 15) && carried(Phase1Items.PALLADIUM_INGOT) == 4);
		check("it runs, and its minutes are known", until(60, () -> lit() && ctx.computeOnClient(mc -> mc.player.containerMenu instanceof ReactorMenu menu && menu.shown(ReactorMenu.MINUTES) > 100)));
		look("o2_generator_runs");
		bag(Phase1Items.ARC_REACTOR_NANOTECH);
		check("the place is taken: nothing is lost", plugged() == 1 && carried(Phase1Items.ARC_REACTOR_NANOTECH) == 1);
		pick(ctx.computeOnClient(mc -> mc.player.containerMenu.slots.stream().filter(s -> !(s instanceof MachineMenu.Place) && s.getItem().is(Phase1Items.ARC_REACTOR_NANOTECH)).mapToInt(s -> s.index).findFirst().orElseThrow()));
		pick(ReactorMenu.REACTOR);
		check("one for the other, by hand", plugged() == 4 && test(p -> p.containerMenu.getCarried().is(Phase1Items.ARC_REACTOR)));
		look("o3_generator_clean");
		quick(ReactorMenu.FUEL);
		check("the palladium comes back", in(ReactorMenu.FUEL) == 0);
		smash();
		check("broken while open: it closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
		check("and all of it is there, once", until(60, () -> owned(Phase1Items.ARC_REACTOR) == 1 && owned(Phase1Items.ARC_REACTOR_NANOTECH) == 1 && owned(Phase1Items.PALLADIUM_INGOT) == 19));
		sweep();
	}

	private int plugged() {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockState(at).getValueOrElse(ArcGeneratorBlock.REACTOR, -1));
	}

	private boolean lit() {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockState(at).getValueOrElse(ArcGeneratorBlock.LIT, false));
	}

	// ------------------------------------------------------------------------------------------------ the compressor

	private void compressor() {
		set("mcu:oxygen_compressor");
		pack(Oxygen.bottle(0), Oxygen.bottle(Oxygen.FULL / 2), Oxygen.bottle(7), new ItemStack(Items.PACKED_ICE, 3), new ItemStack(Items.DIAMOND));
		click();
		check("the compressor has a screen", opened(CompressorScreen.class));
		look("p0_compressor_empty");
		bag(Items.DIAMOND);
		check("a diamond has no place in it", empty());
		bag(Phase3Items.OXYGEN_TANK);
		bag(Phase3Items.OXYGEN_TANK);
		bag(Phase3Items.OXYGEN_TANK);
		check("two bottles, the third stays", in(0) == 1 && in(1) == 1 && carried(Phase3Items.OXYGEN_TANK) == 1 && left(0) == 0 && left(1) == Oxygen.FULL / 2);
		bag(Items.PACKED_ICE);
		check("the ice waits in its place", in(CompressorMenu.ICE) == 3);
		look("p1_compressor_no_current");
		power();
		check("with current, both fill", until(60, () -> left(0) > 0 && left(1) > Oxygen.FULL / 2));
		look("p2_compressor_fills");
		check("where there is air, no ice goes", in(CompressorMenu.ICE) == 3);
		quick(0);
		check("the left one comes out, the right one stays where it is", in(0) == 0 && in(1) == 1 && carried(Phase3Items.OXYGEN_TANK) == 2);
		smash();
		check("broken while open: it closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
		check("the bottle and the ice are not lost", until(60, () -> owned(Phase3Items.OXYGEN_TANK) == 3 && owned(Items.PACKED_ICE) == 3));
		sweep();
		// As it was written down before each bottle had its place.
		set("mcu:oxygen_compressor{bottles:1,bottle_0:40,ice:12}");
		click();
		check("one filled before this version is read", in(0) == 1 && left(0) == 40 && in(1) == 0 && in(CompressorMenu.ICE) == 0);
		set("air");
		sweep();
	}

	private int left(int place) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().containerMenu.getSlot(place).getItem().getOrDefault(Oxygen.LEFT, -1));
	}

	private void power() {
		server(p -> {
			if (p.level().getBlockEntity(at) instanceof MachineBuffer.Owner machine) machine.power().amount = StarkPower.COMPRESSOR_CAPACITY;
		});
	}

	// ------------------------------------------------------------------------------------------------ the cradle

	private void cradle() {
		bed();
		pack(new ItemStack(Phase2Items.VIBRANIUM_BODY), new ItemStack(Phase2Items.MIND_STONE), new ItemStack(Phase2Items.ULTRON_BODY), new ItemStack(Items.DIAMOND));
		click();
		check("the cradle has a screen", opened(CradleScreen.class));
		look("q0_cradle_empty");
		bag(Items.DIAMOND);
		bag(Phase2Items.MIND_STONE);
		check("no diamond, and no stone without a body", empty() && content() == CradleBlock.EMPTY);
		bag(Phase2Items.VIBRANIUM_BODY);
		check("the body lies in it", content() == CradleBlock.BODY && carried(Phase2Items.VIBRANIUM_BODY) == 0);
		look("q1_cradle_body");
		bag(Phase2Items.ULTRON_BODY);
		check("no second one", content() == CradleBlock.BODY && carried(Phase2Items.ULTRON_BODY) == 1);
		bag(Phase2Items.MIND_STONE);
		check("then the stone", content() == CradleBlock.STONE && carried(Phase2Items.MIND_STONE) == 0);
		look("q2_cradle_stone");
		quick(CradleMenu.BODY);
		check("the body does not leave without its stone", content() == CradleBlock.STONE);
		quick(CradleMenu.STONE);
		quick(CradleMenu.BODY);
		check("the stone first, then the body, once each", content() == CradleBlock.EMPTY && carried(Phase2Items.MIND_STONE) == 1 && carried(Phase2Items.VIBRANIUM_BODY) == 1);
		bag(Phase2Items.ULTRON_BODY);
		check("another body instead", content() == CradleBlock.ULTRON);
		look("q3_cradle_other");
		smash();
		check("broken while open: it closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
		check("and the body is there, once", until(60, () -> owned(Phase2Items.ULTRON_BODY) == 1));
		sweep();
	}

	private void bed() {
		String head = "setblock " + at.getX() + " " + at.getY() + " " + (at.getZ() - 1) + " mcu:regeneration_cradle[facing=north,part=head]";
		command(head);
		set("mcu:regeneration_cradle[facing=north,part=foot]");
		command(head);
		ctx.waitTicks(3);
	}

	private int content() {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockState(at).getValueOrElse(CradleBlock.CONTENT, -1));
	}

	// ------------------------------------------------------------------------------------------------ hands

	/** In the bag, in the hand, or on the ground. */
	private int owned(Item item) {
		return sp.getServer().computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			return p.getInventory().countItem(item) + (p.containerMenu.getCarried().is(item) ? p.containerMenu.getCarried().getCount() : 0)
					+ p.level().getEntities(EntityTypes.ITEM, e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
		});
	}

	/** As a pickaxe does it: the command that sets a block leaves out what it held. */
	private void smash() {
		server(p -> p.level().destroyBlock(at, true));
		ctx.waitTicks(3);
	}

	private void sweep() {
		command("kill @e[type=item]");
		server(p -> p.getInventory().clearContent());
	}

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
