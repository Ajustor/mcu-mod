package com.mcumod.gametest;

import com.mcumod.compat.create.ArcMotorBlockEntity;
import com.zurrtum.create.Create;
import com.zurrtum.create.content.kinetics.base.KineticBlockEntity;
import com.zurrtum.create.content.redstone.link.RedstoneLinkBlockEntity;
import com.zurrtum.create.content.redstone.link.ServerLinkBehaviour;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollValueBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** What {@link BaseCreateScenes} asks of Create itself. Only loaded along with it. */
final class CreateSide {

	private CreateSide() {
	}

	private static KineticBlockEntity machine(ServerLevel level, BlockPos at) {
		return level.getBlockEntity(at) instanceof KineticBlockEntity machine ? machine : null;
	}

	/** 0 for anything that does not turn, or is not there. */
	static float speed(ServerLevel level, BlockPos at) {
		return machine(level, at) instanceof KineticBlockEntity machine ? machine.getSpeed() : 0;
	}

	/** Added up by the network itself: only where all of it is loaded. */
	static float[] stress(ServerLevel level, BlockPos at) {
		if (!(machine(level, at) instanceof KineticBlockEntity machine) || !machine.hasNetwork()) return new float[2];
		return new float[] {machine.getOrCreateNetwork().calculateStress(), machine.getOrCreateNetwork().calculateCapacity()};
	}

	static void turn(ServerLevel level, BlockPos motor, int speed) {
		((ArcMotorBlockEntity) level.getBlockEntity(motor)).getBehaviour(ServerScrollValueBehaviour.TYPE).setValue(speed);
	}

	/** Create gives a link what it is made of on its first tick. */
	static boolean isLink(ServerLevel level, BlockPos link) {
		return level.getBlockEntity(link) instanceof RedstoneLinkBlockEntity there && there.getBehaviour(ServerLinkBehaviour.TYPE) != null;
	}

	static void frequency(ServerLevel level, BlockPos link, ItemStack first, ItemStack last) {
		ServerLinkBehaviour there = ((RedstoneLinkBlockEntity) level.getBlockEntity(link)).getBehaviour(ServerLinkBehaviour.TYPE);
		there.setFrequency(true, first);
		there.setFrequency(false, last);
	}

	/** -1 if there is no link. */
	static int received(ServerLevel level, BlockPos link) {
		return level.getBlockEntity(link) instanceof RedstoneLinkBlockEntity there ? there.getReceivedSignal() : -1;
	}

	/** How many times something there is on the network of links, whatever its frequency. */
	static long links(ServerLevel level, BlockPos at) {
		return Create.REDSTONE_LINK_NETWORK_HANDLER.networksIn(level).values().stream().flatMap(java.util.Set::stream).filter(link -> link.getLocation().equals(at)).count();
	}
}
