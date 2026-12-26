package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.compat.create.ArcMotorBlock;
import com.mcumod.compat.create.ArcMotorBlockEntity;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.zurrtum.create.content.kinetics.base.KineticBlockEntity;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollValueBehaviour;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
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
		shot("a3_held");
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
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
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
			// The same path as a click, less the crouching player's hands having the first word.
			var state = p.level().getBlockState(motor);
			if (with.isEmpty() || !state.useItemOn(with, p.level(), p, InteractionHand.MAIN_HAND, hit).consumesAction()) state.useWithoutItem(p.level(), p, hit);
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(2);
	}
}
