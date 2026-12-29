package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.space.Oxygen;
import com.mcumod.phases.phase3.space.OxygenCompressorBlock;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.stark.Acceleration;
import com.mcumod.phases.stark.ParticleAcceleratorBlock;
import com.mcumod.phases.stark.ParticleAcceleratorBlockEntity;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.power.MachineBuffer;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

/** The particle accelerator and what comes out of it, then the gantry and the oxygen compressor with and without current. */
final class AcceleratorScenes extends HeroScenes {

	private final BlockPos machine, cable;

	AcceleratorScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		machine = new BlockPos(60, y, -2);
		cable = machine.west();
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("time set noon");
		command("gamemode survival @a");
		server(this::reset);
		// Something to stand on, to look down into it.
		set(new BlockPos(59, y, 0), "smooth_stone_slab");
		set(machine, "mcu:particle_accelerator");
		closeUp();
		picture("a0_idle");
		command("tp @a 61.9 " + y + " 1.2 152 25");
		ctx.waitTicks(10);
		picture("a0_idle_from_the_front");
		if ("pictures".equals(System.getenv("MCU_PART"))) {
			fillUp(machine);
			views();
			return;
		}
		ingredients();
		current();
		reload();
		views();
		result();
		hoppers();
		broken();
		recipes();
		gantry();
		compressor();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ the accelerator

	private void ingredients() {
		use(machine, new ItemStack(Phase1Items.VIBRANIUM_INGOT, 2), false);
		check("one ingot goes in", hand() == 1 && inside(Phase1Items.VIBRANIUM_INGOT) == 1);
		use(machine, new ItemStack(Phase1Items.VIBRANIUM_INGOT), false);
		check("and no second one", hand() == 1 && inside(Phase1Items.VIBRANIUM_INGOT) == 1);
		use(machine, new ItemStack(Items.DIAMOND, 6), false);
		check("one diamond a click", hand() == 5 && inside(Items.DIAMOND) == 1);
		check("told what is there: " + words(), said("message.mcu.accelerator.needs"));
		use(machine, new ItemStack(Items.IRON_INGOT), false);
		check("nothing else goes in", hand() == 1);
		// With the real keys: the game itself does not hand a crouching player's click over to a block.
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 6)));
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(4);
		aim();
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(4);
		check("crouching, all that fit at once (" + hand() + " left)", hand() == 3 && inside(Items.DIAMOND) == 4);
		ctx.waitTicks(40);
		check("no current, no beam", done() == 0 && stage() == 0);
		use(machine, new ItemStack(Items.STICK), false);
		check("and it says so: " + words(), said("message.mcu.no_current"));
		closeUp();
		picture("a1_ingredients");
		server(p -> p.getInventory().clearContent());
		use(machine, ItemStack.EMPTY, false);
		check("an empty hand takes nothing back", inside(Items.DIAMOND) == 4);
		use(machine, ItemStack.EMPTY, true);
		check("crouching, it all comes back", inside(Items.DIAMOND) + inside(Phase1Items.VIBRANIUM_INGOT) == 0 && carried(Items.DIAMOND) == 4 && carried(Phase1Items.VIBRANIUM_INGOT) == 1);
	}

	private void current() {
		check("a socket on every side but the top", level(l -> EnergyStorage.SIDED.find(l, machine, Direction.UP) == null
				&& Stream.of(Direction.values()).filter(side -> side != Direction.UP).allMatch(side -> EnergyStorage.SIDED.find(l, machine, side) != null)));
		fillUp(machine);
		// The reactor of the new element gives more than it takes.
		set(cable, "mcu:stark_cable");
		set(cable.west(), "mcu:arc_generator[facing=west,reactor=3]");
		ctx.waitTicks(20);
		double rate = rate();
		check("it takes " + rate + " FE/t and no more", rate == StarkPower.ACCELERATOR_RATE);
		check("the beam gives light", stage() == 1 && level(l -> l.getBlockState(machine).getLightEmission() > 0));
		use(machine, ItemStack.EMPTY, true);
		check("once the beam has started, the ingredients stay", inside(Items.DIAMOND) == 4);
		check("told how far it is: " + words(), said("message.mcu.accelerator.progress") && said("message.mcu.accelerator.rate"));

		set(machine.east(), "redstone_block");
		ctx.waitTicks(5);
		long held = done();
		ctx.waitTicks(30);
		check("a signal holds it", held > 0 && done() == held && stage() == 0);
		use(machine, ItemStack.EMPTY, false);
		check("and it says so: " + words(), said("message.mcu.accelerator.held"));
		set(machine.east(), "air");
		ctx.waitTicks(20);
		check("without it, it goes on", done() > held && stage() > 0);

		set(cable, "air");
		ctx.waitTicks(20);
		long cut = done();
		ctx.waitTicks(40);
		check("cut off, it keeps its progress (" + cut + ")", cut > held && done() == cut && stage() == 0);
		set(cable.west(), "mcu:arc_generator[facing=west,reactor=1]");
		server(p -> ((Container) p.level().getBlockEntity(cable.west())).setItem(0, new ItemStack(Phase1Items.PALLADIUM_INGOT, 4)));
		set(cable, "mcu:stark_cable");
		ctx.waitTicks(20);
		rate = rate();
		check("a weak generator will do: " + rate + " FE/t", rate == 40 && stage() > 0);
		set(cable, "air");
	}

	/** Another one, far away, whose chunk goes and comes back from the disk. */
	private void reload() {
		int x = 6144;
		BlockPos far = new BlockPos(x + 8, 150, 8);
		command("forceload add " + x + " 0");
		waitFor(far, true);
		level(l -> l.setBlockAndUpdate(far, StarkBlocks.ACCELERATOR.defaultBlockState()));
		fillUp(far);
		for (int i = 0; i < 5; i++) {
			level(l -> {
				TestPower.fill(l, far);
				return 0;
			});
			ctx.waitTicks(2);
		}
		ctx.waitTicks(15);
		String before = contents(far);
		command("forceload remove all");
		waitFor(far, false);
		boolean gone = level(l -> l.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null);
		command("forceload add " + x + " 0");
		waitFor(far, true);
		String after = contents(far);
		check("saved and read again: " + before + " -> " + after, gone && before.equals(after) && !before.startsWith("0 "));
		command("forceload remove all");
	}

	private String contents(BlockPos at) {
		return level(l -> l.getBlockEntity(at) instanceof ParticleAcceleratorBlockEntity there
				? there.beam().done() + " " + there.power().amount + " " + there.countItem(Items.DIAMOND) + " " + there.countItem(Phase1Items.VIBRANIUM_INGOT) : "nothing");
	}

	/** On its way, close by, by day then by night. */
	private void views() {
		set(cable.west(), "mcu:arc_generator[facing=west,reactor=3]");
		set(cable, "mcu:stark_cable");
		server(p -> p.getInventory().clearContent());
		at(0.15);
		picture("b0_start");
		at(0.5);
		check("half way: stage " + stage(), stage() == 3);
		picture("b1_half");
		at(0.8);
		picture("b2_strikes");
		at(0.96);
		check("near the end: stage " + stage(), stage() == Acceleration.STAGES);
		picture("b3_near_the_end");
		// From the side, the second beam across.
		command("tp @a 62.2 " + y + " -1.5 90 27");
		progress(0.94);
		ctx.waitTicks(15);
		picture("b3_second_beam");
		command("time set midnight");
		at(0.5);
		picture("b4_half_by_night");
		at(0.96);
		picture("b5_end_by_night");
		command("time set noon");
		progress(0.999);
		for (int i = 0; i < 40 && stage() <= Acceleration.STAGES; i++) ctx.waitTicks(1);
		ctx.waitTicks(1);
		picture("b6_flash");
		ctx.waitTicks(30);
		picture("b7_element");
		if ("pictures".equals(System.getenv("MCU_PART"))) held();
	}

	private void at(double part) {
		progress(part); // not too far while the camera moves
		closeUp();
		progress(part);
		ctx.waitTicks(15);
	}

	private void progress(double part) {
		command("data merge block " + machine.getX() + " " + machine.getY() + " " + machine.getZ() + " {Done:" + (long) (part * StarkPower.ACCELERATOR_TOTAL) + "L}");
	}

	private void result() {
		check("the element is there, the ingredients are not", inside(StarkItems.NEW_ELEMENT) == 1 && inside(Items.DIAMOND) + inside(Phase1Items.VIBRANIUM_INGOT) == 0);
		check("the beam is ready for another", done() == 0 && stage() == Acceleration.STAGES + 1);
		use(machine, new ItemStack(Items.DIAMOND, 3), false);
		check("nothing goes in before it is out: " + words(), hand() == 3 && inside(Items.DIAMOND) == 0 && said("message.mcu.accelerator.ready"));
		use(machine, ItemStack.EMPTY, false);
		check("an empty hand takes it", carried(StarkItems.NEW_ELEMENT) == 1 && inside(StarkItems.NEW_ELEMENT) == 0);
		ctx.waitTicks(3);
		check("the light goes out", stage() == 0);
		check("the advancement comes with it", test(p -> p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(McuMod.id("new_element"))).isDone()));
		held();
	}

	/** In the hand, seen from outside, in the inventory. */
	private void held() {
		server(p -> {
			p.getInventory().clearContent();
			p.getInventory().setItem(0, new ItemStack(StarkItems.NEW_ELEMENT));
			p.getInventory().setItem(1, new ItemStack(StarkBlocks.ACCELERATOR));
			p.getInventory().setItem(2, new ItemStack(Phase1Items.ARC_REACTOR_MARK_2));
			p.getInventory().setItem(3, new ItemStack(Phase1Items.ARC_REACTOR_NEW_ELEMENT));
			p.getInventory().setItem(4, new ItemStack(Phase1Items.VIBRANIUM_INGOT, 3));
			p.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 12));
		});
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		view(CameraType.FIRST_PERSON, 66.5, 180, 5);
		ctx.waitTicks(240); // the messages in the corners go away
		shot("c0_hand");
		ctx.runOnClient(mc -> mc.options.fov().set(40));
		view(CameraType.THIRD_PERSON_FRONT, 66.5, 180, 5);
		ctx.waitTicks(12);
		picture("c1_held");
		ctx.runOnClient(mc -> mc.options.fov().set(70));
		tap(InputConstants.KEY_E, 10);
		for (int i = 0; i < 3; i++) { // what is said of the element, the accelerator and the refined reactor
			ctx.getInput().setCursorPos(282 + 36 * i, 374);
			ctx.waitTicks(3);
			shot("c2_inventory_" + i);
		}
		tap(InputConstants.KEY_ESCAPE, 5);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		server(p -> p.getInventory().clearContent());
	}

	private void hoppers() {
		BlockPos above = machine.above(), below = machine.below();
		set(cable, "air");
		set(below, "hopper");
		set(above, "hopper");
		server(p -> {
			Container hopper = (Container) p.level().getBlockEntity(above);
			hopper.setItem(0, new ItemStack(Items.DIAMOND, 10));
			hopper.setItem(1, new ItemStack(Phase1Items.VIBRANIUM_INGOT, 3));
			hopper.setItem(2, new ItemStack(Items.COAL, 1));
		});
		ctx.waitTicks(120);
		check("a hopper puts in four diamonds and one ingot, no more", inside(Items.DIAMOND) == 4 && inside(Phase1Items.VIBRANIUM_INGOT) == 1 && inside(Items.COAL) == 0
				&& count(above, Items.DIAMOND) == 6 && count(above, Phase1Items.VIBRANIUM_INGOT) == 2);
		check("the one below leaves them alone", level(l -> ((Container) l.getBlockEntity(below)).isEmpty()));
		check("so do the pipes of other mods, on every side", level(l -> {
			long out = 0;
			for (Direction side : Direction.values()) try (Transaction transaction = Transaction.openOuter()) {
				var storage = ItemStorage.SIDED.find(l, machine, side);
				if (storage != null) out += storage.extract(ItemVariant.of(Items.DIAMOND), 4, transaction) + storage.extract(ItemVariant.of(Phase1Items.VIBRANIUM_INGOT), 1, transaction);
			}
			return out == 0;
		}));
		set(above, "air");
		progress(0.999);
		set(cable, "mcu:stark_cable");
		ctx.waitTicks(60);
		check("the element falls into the hopper below", count(below, StarkItems.NEW_ELEMENT) == 1 && inside(StarkItems.NEW_ELEMENT) == 0);
		set(cable, "air");
		set(below, "stone");
		command("kill @e[type=item]");
	}

	private void broken() {
		fillUp(machine);
		set(cable, "mcu:stark_cable");
		ctx.waitTicks(20);
		boolean started = done() > 0;
		server(p -> {
			p.getInventory().clearContent();
			p.level().destroyBlock(machine, true);
		});
		ctx.waitTicks(4);
		check("broken half way, it gives everything back", started && around(Items.DIAMOND) == 4 && around(Phase1Items.VIBRANIUM_INGOT) == 1 && around(StarkBlocks.ACCELERATOR.asItem()) == 1);
		command("kill @e[type=item]");
		server(p -> p.getInventory().clearContent());
		set(cable, "air");
		set(cable.west(), "air");
		ctx.waitTicks(3);
		command("kill @e[type=item]");
	}

	private void recipes() {
		ItemStack no = ItemStack.EMPTY, vibranium = new ItemStack(Phase1Items.VIBRANIUM_INGOT), gold = new ItemStack(Phase1Items.GOLD_TITANIUM_INGOT), refined = new ItemStack(Phase1Items.ARC_REACTOR_MARK_2),
				element = new ItemStack(StarkItems.NEW_ELEMENT), diamond = new ItemStack(Items.DIAMOND), copper = new ItemStack(Items.COPPER_BLOCK.weathering().unaffected()),
				redstone = new ItemStack(Items.REDSTONE), circuit = new ItemStack(StarkItems.ADVANCED_CIRCUIT), iron = new ItemStack(Items.IRON_INGOT), block = new ItemStack(Items.IRON_BLOCK);
		check("the reactor is made around the element", crafts(no, element, no, circuit, refined, gold, no, vibranium, no) == Phase1Items.ARC_REACTOR_NEW_ELEMENT);
		check("and no longer out of diamonds", crafts(diamond, vibranium, diamond, gold, refined, gold, diamond, vibranium, diamond) == Items.AIR);
		check("the accelerator can be made", crafts(copper, gold, copper, circuit, vibranium, redstone, iron, block, iron) == StarkBlocks.ACCELERATOR.asItem());
	}

	private Item crafts(ItemStack... grid) {
		return level(l -> {
			var input = CraftingInput.of(3, 3, List.of(grid));
			return l.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, l).map(recipe -> recipe.value().assemble(input).getItem()).orElse(Items.AIR);
		});
	}

	// ------------------------------------------------------------------------------------------------ the gantry

	private void gantry() {
		BlockPos at = new BlockPos(70, y, 4);
		set(at, "mcu:armor_gantry");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, HeroProfile.IRON_MAN);
			for (SuitPiece piece : SuitPiece.values()) gantryAt(p.level(), at).hang(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, piece)));
		});
		command("tp @a 70.5 " + (y + 1) + " 4.5 180 0");
		ctx.waitTicks(10);
		check("current from every side but the top", level(l -> EnergyStorage.SIDED.find(l, at, Direction.UP) == null && EnergyStorage.SIDED.find(l, at, Direction.DOWN) != null && EnergyStorage.SIDED.find(l, at, Direction.NORTH) != null));
		use(at, ItemStack.EMPTY, false);
		check("no current, no suit: " + words(), !running(at) && worn() == 0 && said("message.mcu.gantry_lacks") && words().contains("8000"));
		shot("d0_gantry_without_current");
		push(at, 7999);
		use(at, ItemStack.EMPTY, false);
		check("one unit short: " + words(), !running(at) && words().contains(" 1 "));
		push(at, 1);
		use(at, ItemStack.EMPTY, false);
		check("with enough, it starts", running(at));
		untilDone(at);
		check("four pieces for 8000", worn() == 4 && hung(at) == 0 && stored(at) == 0);
		use(at, ItemStack.EMPTY, false);
		untilDone(at);
		check("taken off without any current", worn() == 0 && hung(at) == 4 && stored(at) == 0);

		push(at, 100_000);
		check("no more than it holds", stored(at) == StarkPower.GANTRY_CAPACITY);
		use(at, ItemStack.EMPTY, false);
		for (int i = 0; i < 120 && worn() < 2; i++) ctx.waitTicks(1);
		level(l -> gantryAt(l, at).power().amount = 0);
		untilDone(at);
		check("out of current half way, nothing lost nor doubled (" + worn() + " worn, " + hung(at) + " hung)", worn() == 2 && hung(at) == 2);
		use(at, ItemStack.EMPTY, false);
		check("and whoever is half dressed gets out of it: " + words(), running(at) && said("message.mcu.gantry_undresses") && words().contains("4000"));
		untilDone(at);
		check("with nothing on", worn() == 0 && hung(at) == 4);

		push(at, 5000);
		Reloaded round = level(l -> {
			var tag = l.getBlockEntity(at).saveWithFullMetadata(l.registryAccess());
			long kept = ((ArmorGantryBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(at, l.getBlockState(at), tag, l.registryAccess())).power().amount;
			tag.remove("Energy");
			ArmorGantryBlockEntity old = (ArmorGantryBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(at, l.getBlockState(at), tag, l.registryAccess());
			return new Reloaded(kept, old.power().amount, old.rackIsEmpty());
		});
		check("its current is saved, and one from an older world is empty: " + round, round.kept == 5000 && round.old == 0 && !round.lost);

		level(l -> gantryAt(l, at).power().amount = 0);
		use(at, ItemStack.EMPTY, true);
		check("the reactor comes out all the same", test(p -> !p.getAttachedOrCreate(McuAttachments.HERO_PROFILE).ironMan()) && carried(Phase1Items.ARC_REACTOR) == 1);
		command("tp @a 70.5 " + y + " 7.5 180 0");
		ctx.waitTicks(5);
		use(at, ItemStack.EMPTY, true);
		check("and so do the pieces on the rack", hung(at) == 3);
	}

	private record Reloaded(long kept, long old, boolean lost) {
	}

	private static ArmorGantryBlockEntity gantryAt(ServerLevel level, BlockPos at) {
		return (ArmorGantryBlockEntity) level.getBlockEntity(at);
	}

	private boolean running(BlockPos at) {
		return level(l -> gantryAt(l, at).sequence().isRunning());
	}

	private void untilDone(BlockPos at) {
		for (int i = 0; i < 260 && running(at); i++) ctx.waitTicks(1);
	}

	private int hung(BlockPos at) {
		return level(l -> (int) Stream.of(SuitPiece.values()).filter(piece -> !gantryAt(l, at).rackPiece(piece).isEmpty()).count());
	}

	private int worn() {
		return sp.getServer().computeOnServer(s -> (int) Stream.of(SuitPiece.values())
				.filter(piece -> s.getPlayerList().getPlayers().getFirst().getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_III, piece))).count());
	}

	// ------------------------------------------------------------------------------------------------ the compressor

	private void compressor() {
		BlockPos at = new BlockPos(66, y, 4);
		set(at, "mcu:oxygen_compressor");
		command("tp @a 66.5 " + y + " 6.5 180 25");
		use(at, Oxygen.bottle(0), false);
		ctx.waitTicks(20);
		check("no current: the bottle waits, and it says why: " + words(), !fills(at) && said("message.mcu.no_current"));
		push(at, StarkPower.COMPRESSOR_CAPACITY);
		ctx.waitTicks(20);
		check("with current it fills", fills(at));
		ctx.waitTicks(200);
		check("until there is none left (" + stored(at) + ")", !fills(at) && stored(at) < StarkPower.COMPRESSOR_RATE);
		use(at, ItemStack.EMPTY, false);
		int air = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().getNonEquipmentItems().stream()
				.filter(stack -> stack.is(Phase3Items.OXYGEN_TANK)).mapToInt(stack -> stack.getOrDefault(Oxygen.LEFT, 0)).max().orElse(-1));
		check("a third of a bottle for a full buffer: " + air + ", " + words(), air == Oxygen.FULL / 3 && said("message.mcu.oxygen_taken") && said("message.mcu.no_current"));
	}

	private boolean fills(BlockPos at) {
		return level(l -> l.getBlockState(at).is(SpaceBlocks.COMPRESSOR) && l.getBlockState(at).getValue(OxygenCompressorBlock.RUNNING));
	}

	// ------------------------------------------------------------------------------------------------ helpers

	/** Two steps away, looking down on it. */
	private void closeUp() {
		command("tp @a 59.7 " + (y + 0.5) + " 0.3 -157 41");
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(34);
		});
		ctx.waitTicks(20);
	}

	private void aim() {
		ctx.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(machine)));
		ctx.waitTicks(3);
	}

	/** Larger than the others, without anything written over it. */
	private void picture(String name) {
		tap(InputConstants.KEY_F1, 2);
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
		tap(InputConstants.KEY_F1, 1);
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private void waitFor(BlockPos pos, boolean loaded) {
		for (int i = 0; i < 60 && level(l -> l.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null) != loaded; i++) ctx.waitTicks(10);
	}

	private void fillUp(BlockPos at) {
		level(l -> {
			Container there = (Container) l.getBlockEntity(at);
			there.setItem(ParticleAcceleratorBlockEntity.VIBRANIUM, new ItemStack(Phase1Items.VIBRANIUM_INGOT));
			for (int i = ParticleAcceleratorBlockEntity.DIAMONDS; i < ParticleAcceleratorBlockEntity.ELEMENT; i++) there.setItem(i, new ItemStack(Items.DIAMOND));
			return 0;
		});
	}

	/** Through its side, as a cable would. */
	private void push(BlockPos at, long much) {
		level(l -> {
			try (Transaction transaction = Transaction.openOuter()) {
				long given = EnergyStorage.SIDED.find(l, at, Direction.NORTH).insert(much, transaction);
				transaction.commit();
				return given;
			}
		});
	}

	private long stored(BlockPos at) {
		return level(l -> ((MachineBuffer.Owner) l.getBlockEntity(at)).power().amount);
	}

	private long done() {
		return level(l -> ((ParticleAcceleratorBlockEntity) l.getBlockEntity(machine)).beam().done());
	}

	private int stage() {
		return level(l -> l.getBlockState(machine).getValue(ParticleAcceleratorBlock.STAGE));
	}

	private double rate() {
		long[] before = level(l -> new long[] {((ParticleAcceleratorBlockEntity) l.getBlockEntity(machine)).beam().done(), l.getGameTime()});
		ctx.waitTicks(20);
		long[] after = level(l -> new long[] {((ParticleAcceleratorBlockEntity) l.getBlockEntity(machine)).beam().done(), l.getGameTime()});
		return (after[0] - before[0]) / (double) (after[1] - before[1]);
	}

	private int inside(Item item) {
		return count(machine, item);
	}

	private int count(BlockPos at, Item item) {
		return level(l -> ((Container) l.getBlockEntity(at)).countItem(item));
	}

	private int hand() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem().getCount());
	}

	private int carried(Item item) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(item));
	}

	/** On the ground, or already picked up. */
	private int around(Item item) {
		return sp.getServer().computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			return p.getInventory().countItem(item) + p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12)).stream()
					.map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
		});
	}

	/** A click on it as the server gets it, with all that comes before the block. */
	private void use(BlockPos at, ItemStack with, boolean crouching) {
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, with);
			p.setShiftKeyDown(crouching);
			p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0, 0.45), Direction.SOUTH, at, false));
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(3);
	}

	private Component overlay() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component words ? words : Component.empty();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** What stands over the hotbar. */
	private String words() {
		return overlay().getString();
	}

	private boolean said(String key) {
		return contains(overlay(), key);
	}

	private static boolean contains(Component words, String key) {
		return words.getContents() instanceof TranslatableContents contents && contents.getKey().equals(key) || words.getSiblings().stream().anyMatch(part -> contains(part, key));
	}
}
