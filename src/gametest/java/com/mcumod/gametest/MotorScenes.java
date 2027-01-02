package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.compat.create.ArcMotorBlock;
import com.mcumod.compat.create.ArcMotorBlockEntity;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mojang.blaze3d.platform.InputConstants;
import com.zurrtum.create.content.kinetics.base.KineticBlockEntity;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollValueBehaviour;
import com.mcumod.phases.stark.menu.ReactorMenu;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Arc Motor, along with Create: MODS=folder with its jar. */
final class MotorScenes extends HeroScenes {

	private final BlockPos motor, shaft;

	MotorScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		motor = new BlockPos(60, y, -4);
		shaft = motor.west(3);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("time set noon");
		if ("looks".equals(Played.part())) {
			looks();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		String at = " " + (motor.getX()) + " " + motor.getY() + " " + motor.getZ();
		command("setblock" + at + " mcu:arc_motor[facing=west]");
		for (int i = 1; i <= 3; i++) command("setblock " + (motor.getX() - i) + " " + motor.getY() + " " + motor.getZ() + " create:shaft[axis=x]");
		command("setblock " + (motor.getX() - 2) + " " + (motor.getY()) + " " + motor.getZ() + " create:cogwheel[axis=x]");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		command("tp @a 62.6 " + motor.getY() + " -1.2 142 26");
		ctx.waitTicks(20);
		shot("a0_empty");
		check("nothing turns without a reactor", speed() == 0);

		use(new ItemStack(Phase1Items.reactor(ArcReactor.PALLADIUM)), false);
		ctx.waitTicks(20);
		check("the reactor is in, out of the hand", reactor() == 1 && held().isEmpty());
		check("no palladium, no turn", speed() == 0);
		shot("a1_no_palladium");
		use(new ItemStack(Phase1Items.PALLADIUM_INGOT, 5), false);
		ctx.waitTicks(20);
		check("one ingot in", held().getCount() == 4);
		check("it turns (" + speed() + ")", Math.abs(speed()) == 32);
		check("a sensor would read it", test(p -> {
			var reading = com.mcumod.phases.stark.jarvis.Probes.read(p.level(), motor, null);
			return reading.kind().equals(McuMod.id("arc_motor")) && reading.measure(com.mcumod.phases.stark.jarvis.Probes.RUNNING).isOn() && reading.measure(McuMod.id("speed")).value() == 32
					&& reading.measure(com.mcumod.phases.stark.jarvis.Probes.PALLADIUM) != null;
		}));
		shot("a2_palladium");
		use(new ItemStack(Phase1Items.PALLADIUM_INGOT, 64), true);
		check("no more than sixteen, crouching", held().getCount() == 48);
		set(256);
		ctx.waitTicks(20);
		check("no faster than this reactor can (" + speed() + ")", Math.abs(speed()) == 64);
		check("in the network: " + capacity(), capacity() == 128 * 64);
		set(-256);
		ctx.waitTicks(20);
		check("the other way round (" + speed() + ")", speed() * before == -64 * 64);
		command("setblock " + motor.getX() + " " + (motor.getY() + 1) + " " + motor.getZ() + " redstone_block");
		ctx.waitTicks(20);
		check("a signal stops it", speed() == 0);
		use(ItemStack.EMPTY, false);
		check("its screen says so, and in turns", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.machine.ReactorScreen open
				&& open.getMenu().shown(ReactorMenu.TURNS) == 1 && open.getMenu().shown(ReactorMenu.HELD) == 1 && open.getMenu().shown(ReactorMenu.NOW) == 0 && open.getMenu().shown(ReactorMenu.MOST) == 64)));
		shot("a3_held");
		ctx.runOnClient(mc -> mc.gui.screen().onClose());
		command("setblock " + motor.getX() + " " + (motor.getY() + 1) + " " + motor.getZ() + " air");
		ctx.waitTicks(20);
		check("and it starts again", Math.abs(speed()) == 64);

		int[] most = {64, 128, 256, 256}, force = {128, 512, 1024, 4096};
		for (ArcReactor next : ArcReactor.values()) {
			int i = next.ordinal();
			if (i == 0) continue;
			use(new ItemStack(Phase1Items.reactor(next)), false);
			ctx.waitTicks(25);
			check(next + ": in place of the one before, which is given back", reactor() == i + 1 && test(p -> p.getInventory().contains(new ItemStack(Phase1Items.reactors().get(i - 1)))));
			check(next + ": " + speed() + " RPM, " + capacity(), Math.abs(speed()) == most[i] && capacity() == force[i] * most[i]);
			shot("b" + i + "_" + next.id);
		}
		server(p -> p.getInventory().clearContent());
		use(ItemStack.EMPTY, true);
		ctx.waitTicks(20);
		check("crouching with nothing in the hand: the reactor is back", reactor() == 0 && speed() == 0 && test(p -> p.getInventory().contains(new ItemStack(Phase1Items.ARC_REACTOR_NANOTECH))));

		use(new ItemStack(Phase1Items.ARC_REACTOR_MARK_2), false);
		ctx.waitTicks(10);
		command("setblock " + motor.getX() + " " + (motor.getY() + 1) + " " + motor.getZ() + " hopper");
		server(p -> ((net.minecraft.world.Container) p.level().getBlockEntity(motor)).clearContent());
		server(p -> ((net.minecraft.world.Container) p.level().getBlockEntity(motor.above())).setItem(0, new ItemStack(Phase1Items.PALLADIUM_INGOT, 3)));
		server(p -> ((net.minecraft.world.Container) p.level().getBlockEntity(motor.above())).setItem(1, new ItemStack(Items.IRON_INGOT, 3)));
		ctx.waitTicks(80);
		check("a hopper feeds it with palladium and nothing else", Math.abs(speed()) == 128 && test(p -> {
			var hopper = (net.minecraft.world.Container) p.level().getBlockEntity(motor.above());
			return hopper.getItem(0).isEmpty() && hopper.getItem(1).getCount() == 3;
		}));
		command("setblock " + motor.getX() + " " + (motor.getY() + 1) + " " + motor.getZ() + " air");
		command("setblock " + (motor.getX() + 1) + " " + motor.getY() + " " + motor.getZ() + " stone_bricks");
		command("tp @a 59.4 " + motor.getY() + " -1.6 194 32");
		ctx.waitTicks(10);
		shot("c0_shaft");
		command("gamemode survival @a");
		server(p -> {
			p.getInventory().clearContent();
			p.level().destroyBlock(motor, true);
		});
		ctx.waitTicks(5);
		// On the ground, or already picked up.
		check("broken, it gives everything back", test(p -> java.util.stream.Stream.concat(p.getInventory().getNonEquipmentItems().stream(),
				p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(12)).stream().map(e -> e.getItem()))
				.map(ItemStack::getItem).collect(java.util.stream.Collectors.toSet())
				.containsAll(java.util.Set.of(Phase1Items.ARC_REACTOR_MARK_2, Phase1Items.PALLADIUM_INGOT, net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(McuMod.id("arc_motor"))))));
		check("it can be made", test(p -> p.level().getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, McuMod.id("arc_motor"))).isPresent()));
		looks();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** What it looks like, from up close, and its shape on every side. */
	private void looks() {
		int z = -24;
		command("fill 52 " + (y - 1) + " " + (z - 6) + " 82 " + (y - 1) + " " + (z + 6) + " smooth_stone");
		command("fill 52 " + y + " " + (z - 6) + " 82 " + (y + 4) + " " + (z + 6) + " air");
		command("gamemode spectator @a");
		tap(Keys.HIDE_HUD, 2);
		int[] reactors = {0, 1, 1, 2, 3, 4};
		for (int i = 0; i < 6; i++) {
			BlockPos at = new BlockPos(56 + 2 * i, y, z);
			put(at, "mcu:arc_motor[facing=north,reactor=" + reactors[i] + "]");
			put(at.north(), "create:shaft[axis=z]");
			if (i > 1) server(p -> ((Container) p.level().getBlockEntity(at)).setItem(0, new ItemStack(Phase1Items.PALLADIUM_INGOT, 4)));
		}
		closeUp("m0_motors", 61.5, 2.6, z + 9, 61.5, 0.5, z, 38);
		String[] names = {"empty", "stopped", "palladium", "refined", "new_element", "nanotech"};
		for (int i = 0; i < 6; i++) closeUp("m1_" + i + "_" + names[i], 57.5 + 2 * i, 1.4, z + 2.9, 56.55 + 2 * i, 0.5, z + 0.6, 34);
		for (int i = 0; i < 6; i++) {
			BlockPos at = new BlockPos(56 + 2 * i, y, z);
			boolean running = i > 1;
			check("motor " + names[i], test(p -> p.level().getBlockState(at).getValue(ArcMotorBlock.LIT) == running));
		}
		closeUp("m2_shaft_side_empty", 58.2, 1.6, z - 1.8, 56.5, 0.5, z + 0.3, 34);
		closeUp("m3_shaft_side_running", 64.2, 1.6, z - 1.8, 62.5, 0.5, z + 0.3, 34);
		closeUp("m4_side_running", 64, 1.5, z + 0.5, 62.5, 0.5, z + 0.4, 44);

		int x = 72;
		for (Direction side : Direction.values()) {
			BlockPos at = new BlockPos(x, y + 1, z);
			put(at, "mcu:arc_motor[facing=" + side.getSerializedName() + ",reactor=3]");
			check("its shape, towards " + side.getSerializedName(), test(p -> {
				var box = p.level().getBlockState(at).getShape(p.level(), at).bounds();
				boolean back = true;
				for (Direction.Axis axis : Direction.Axis.values()) back &= axis == side.getAxis() || box.min(axis) == 0 && box.max(axis) == 1;
				boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
				double shaft = positive ? 1 - box.max(side.getAxis()) : box.min(side.getAxis()), reactor = positive ? box.min(side.getAxis()) : 1 - box.max(side.getAxis());
				return back && shaft == 0.125 && reactor == 0;
			}));
			x++;
			x++;
		}
		closeUp("m5_every_way", 77.5, 3.8, z + 9, 77.5, 1.5, z + 0.5, 38);
		tap(Keys.HIDE_HUD, 2);

		command("gamemode creative @a");
		BlockPos aimed = new BlockPos(58, y + 1, z + 3);
		put(aimed, "mcu:arc_motor[facing=west]");
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.ARC_REACTOR));
		});
		ctx.waitTicks(100); // what this item unlocks is told, then goes away
		closeUp("n0_aimed", 60.8, 1.8, z + 5, 58.8, 1.5, z + 3.5, 60);
		check("a frame around the housing", ctx.computeOnClient(com.mcumod.client.render.stark.ReactorAim::aimed) == Direction.EAST);
		closeUp("n1_aimed_from_the_shaft", 56.6, 1.9, z + 5.3, 58.2, 1.5, z + 3.5, 60);
		check("from the other side too", ctx.computeOnClient(com.mcumod.client.render.stark.ReactorAim::aimed) == Direction.EAST);

		command("gamemode survival @a");
		server(p -> {
			p.getInventory().clearContent();
			int slot = 0;
			for (String id : new String[]{"arc_motor", "arc_generator", "stark_cable"}) p.getInventory().setItem(slot++, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(McuMod.id(id))));
		});
		ctx.waitTicks(100);
		int before = ctx.computeOnClient(mc -> mc.options.guiScale().get());
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(false);
		});
		tap(Keys.INVENTORY, 10);
		shot("o0_items");
		ctx.runOnClient(mc -> mc.options.guiScale().set(before));
		tap(InputConstants.KEY_ESCAPE, 5);
		ctx.runOnClient(mc -> mc.options.fov().set(70));
	}

	private void put(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private float before;

	/** What the far end of the shaft does. */
	private float speed() {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockEntity(shaft) instanceof KineticBlockEntity end ? end.getSpeed() : -1f);
	}

	private double capacity() {
		return sp.getServer().computeOnServer(s -> {
			KineticBlockEntity end = (KineticBlockEntity) s.overworld().getBlockEntity(shaft);
			return end.hasNetwork() ? (double) end.getOrCreateNetwork().calculateCapacity() : 0d;
		});
	}

	private int reactor() {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockState(motor).getValue(ArcMotorBlock.REACTOR));
	}

	private void set(int speed) {
		before = speed();
		sp.getServer().runOnServer(s -> ((ArcMotorBlockEntity) s.overworld().getBlockEntity(motor)).getBehaviour(ServerScrollValueBehaviour.TYPE).setValue(speed));
	}

	private ItemStack held() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem().copy());
	}

	/** The back of the motor, clicked with that in the hand. */
	private void use(ItemStack with, boolean crouching) {
		command("gamemode survival @a");
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, with);
			p.setShiftKeyDown(crouching);
			var hit = new BlockHitResult(Vec3.atCenterOf(motor).add(0.45, 0, 0), net.minecraft.core.Direction.EAST, motor, false);
			p.gameMode.useItemOn(p, p.level(), with, InteractionHand.MAIN_HAND, hit); // what the server does with a click
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(2);
	}
}
