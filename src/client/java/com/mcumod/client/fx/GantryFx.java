package com.mcumod.client.fx;

import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.GantryArms;
import com.mcumod.core.suit.GantrySequence;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Sparks and motors of the armor gantry somebody stands on. */
public final class GantryFx {

	private static final int WELD = 6, CLICK = 3;

	private GantryFx() {
	}

	/** Whether that player stands on a gantry at work: their plates have been seen shutting one by one already. */
	public static boolean isHandled(ClientLevel level, Player player) {
		return level.getBlockEntity(platform(player)) instanceof ArmorGantryBlockEntity gantry && gantry.shownPhase() != GantrySequence.Phase.IDLE;
	}

	private static BlockPos platform(Player player) {
		return BlockPos.containing(player.getX(), player.getY() - 0.5, player.getZ());
	}

	/** Whether the arms are dressing or undressing that player: they hold their own arms out of the way. */
	public static boolean tick(ClientLevel level, Player player) {
		if (!(level.getBlockEntity(platform(player)) instanceof ArmorGantryBlockEntity gantry) || gantry.shownPhase() == GantrySequence.Phase.IDLE) return false;
		boolean running = gantry.sequence().isRunning();
		int time = gantry.shownTicks() + gantry.foldingTicks();
		if (!running && gantry.shownTicks() < gantry.sequence().totalTicks()) return false; // interrupted
		GantryArms.Moment moment = GantryArms.at(gantry.shownPhase(), time);
		if (moment.working()) {
			Minecraft minecraft = Minecraft.getInstance();
			boolean dazzling = player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson() && moment.tool().y > 1.4;
			int sparks = dazzling ? (time % 6 == 0 ? 1 : 0) : 2;
			Vec3 middle = new Vec3(player.getX(), gantry.platformCenter().y, player.getZ());
			for (int side = -1; side <= 1; side += 2) {
				Vec3 at = middle.add(side * moment.tool().x, moment.tool().y, moment.tool().z);
				for (int i = 0; i < sparks; i++) {
					level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, side * 0.1 + level.getRandom().nextGaussian() * 0.15,
							0.1 + level.getRandom().nextDouble() * 0.15, -0.2 - level.getRandom().nextDouble() * 0.2);
				}
			}
			if (time % WELD == 0) {
				DynamicLights.flash(middle.add(0, moment.tool().y, moment.tool().z), 9, 4);
				CastFxHandler.sound(level, player, SoundEvents.GRINDSTONE_USE, 0.12f, 1.9f);
			}
		}
		if (moment.working() && time % CLICK == 0) CastFxHandler.sound(level, player, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.16f, 1.6f + level.getRandom().nextFloat() * 0.4f);
		GantryArms.Moment before = GantryArms.at(gantry.shownPhase(), time - 1);
		if (moment.piece() >= 0 && (before.piece() != moment.piece() || before.trip() != moment.trip())) {
			CastFxHandler.sound(level, player, SoundEvents.PISTON_EXTEND, 0.35f, 1.7f);
		}
		return running;
	}
}
