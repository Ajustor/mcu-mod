package com.mcumod.client.fx;

import com.mcumod.client.light.DynamicLights;
import com.mcumod.phases.phase3.nidavellir.ForgeIrisBlock;
import com.mcumod.phases.phase3.nidavellir.Nidavellir;
import com.mcumod.phases.phase3.nidavellir.NidavellirPlan;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The light of the star, through the open iris and onto the crucible. */
public final class StarForgeFx {

	private static final BlockPos PETAL = new BlockPos(0, NidavellirPlan.STAR_Y, NidavellirPlan.IRIS_Z);
	private static final Vec3 STAR = new Vec3(0.5, NidavellirPlan.STAR_Y + 0.5, NidavellirPlan.STAR + 2);
	private static final Vec3 METAL = Vec3.atBottomCenterOf(Nidavellir.CRUCIBLE).add(0, 0.9, 0);
	private static final int GOLD = 0xFFC45A;

	private StarForgeFx() {
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(StarForgeFx::tick);
	}

	private static void tick(ClientLevel level) {
		if (!Nidavellir.isNidavellir(level) || !level.isLoaded(PETAL)) return;
		BlockState petal = level.getBlockState(PETAL);
		if (!petal.hasProperty(ForgeIrisBlock.OPEN) || !petal.getValue(ForgeIrisBlock.OPEN)) return;
		long time = level.getGameTime();
		float throb = 1f + 0.12f * (float) Math.sin(time * 0.7);
		if (time % 2 == 0) {
			BeamRenderer.add(STAR, METAL, GOLD, 0.7f * throb, 4);
			BeamRenderer.glow(METAL, GOLD, 2.2f * throb, 4);
			BeamRenderer.glow(new Vec3(0.5, NidavellirPlan.STAR_Y - 0.5, NidavellirPlan.IRIS_Z + 1), 0xFFE2A0, 5f * throb, 4);
		}
		for (int i = 0; i < 3; i++) {
			double at = level.getRandom().nextDouble();
			Vec3 mote = STAR.lerp(METAL, 0.85 + 0.15 * at);
			level.addParticle(ParticleTypes.END_ROD, mote.x + level.getRandom().nextGaussian() * 0.8, mote.y + level.getRandom().nextGaussian() * 0.8, mote.z, 0, 0, 0.25);
		}
		if (time % 10 == 0) DynamicLights.flash(METAL, 15, 12);
	}
}
