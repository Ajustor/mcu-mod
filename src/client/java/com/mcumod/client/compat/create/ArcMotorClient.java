package com.mcumod.client.compat.create;

import com.mcumod.client.render.stark.ReactorAim;
import com.mcumod.compat.create.ArcMotor;
import com.mcumod.compat.create.ArcMotorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.zurrtum.create.client.AllBlockEntityBehaviours;
import com.zurrtum.create.client.AllPartialModels;
import com.zurrtum.create.client.catnip.render.CachedBuffers;
import com.zurrtum.create.client.content.kinetics.base.KineticBlockEntityRenderer;
import com.zurrtum.create.client.content.kinetics.base.SingleKineticRenderState;
import com.zurrtum.create.client.content.kinetics.motor.MotorValueBox;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.audio.KineticAudioBehaviour;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.scrollValue.KineticScrollValueBehaviour;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.tooltip.GeneratingKineticTooltipBehaviour;
import com.zurrtum.create.client.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Its shaft, the box its speed is set on, and what the goggles of Create say of it. Only loaded along with Create. */
public final class ArcMotorClient implements BlockEntityRenderer<ArcMotorBlockEntity, SingleKineticRenderState> {

	public static void register() {
		BlockEntityRendererRegistry.register(ArcMotor.ENTITY, context -> new ArcMotorClient());
		AllBlockEntityBehaviours.add(ArcMotor.ENTITY, GeneratingKineticTooltipBehaviour::new, KineticAudioBehaviour::new,
				motor -> new KineticScrollValueBehaviour(Component.translatable("screen.mcu.arc_motor.speed"), motor, new MotorValueBox()));
		ReactorAim.add(ArcMotor.BLOCK, state -> state.getValue(BlockStateProperties.FACING).getOpposite());
	}

	@Override
	public SingleKineticRenderState createRenderState() {
		return new SingleKineticRenderState();
	}

	@Override
	public void extractRenderState(ArcMotorBlockEntity motor, SingleKineticRenderState state, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		Level level = SmartBlockEntityRenderer.extractBase(motor, state, crumbling);
		Direction facing = motor.getBlockState().getValue(BlockStateProperties.FACING);
		state.model = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, motor.getBlockState(), facing).cardinalLighting(level).light(state.lightCoords)
				.color(KineticBlockEntityRenderer.getTintColor(motor)).extractRenderState();
		state.axis = facing.getAxis();
		state.angle = KineticBlockEntityRenderer.getDegreesWithoutBeOffset(state.axis, motor, state, level);
	}

	@Override
	public void submit(SingleKineticRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		state.submit(pose, collector);
	}
}
