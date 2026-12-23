package com.mcumod.client.render.portal;

import com.mcumod.core.portal.PortalFrame;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The player's eye as it stands on the other side of a portal. */
final class PortalCamera extends Camera {

	private final EnvironmentAttributeProbe surroundings = new EnvironmentAttributeProbe();
	private Frustum frustum;
	private FogType fluid = FogType.NONE;
	private long lastTick = Long.MIN_VALUE;
	private ClientLevel shown;

	void place(ClientLevel level, Entity viewer, Camera eye, PortalFrame here, PortalFrame there, float aspect, float far) {
		if (level != shown) {
			shown = level;
			lastTick = Long.MIN_VALUE;
			surroundings.reset();
		}
		setLevel(level);
		setEntity(viewer);
		setPosition(here.map(eye.position(), there));
		setRotation(eye.yRot() + here.turn(there), eye.xRot());
		// A little wider than the lens: view bobbing shifts it.
		Matrix4f wide = new Matrix4f().perspective((float) Math.toRadians(Math.min(170, eye.getFov() + 6)), aspect, 0.05f, far);
		frustum = new Frustum(getViewRotationMatrix(new Matrix4f()), wide);
		Vec3 at = position();
		frustum.prepare(at.x, at.y, at.z);
		FluidState exit = level.getFluidState(BlockPos.containing(there.center()));
		fluid = exit.is(FluidTags.WATER) ? FogType.WATER : exit.is(FluidTags.LAVA) ? FogType.LAVA : FogType.NONE;
		if (level.getGameTime() != lastTick) {
			lastTick = level.getGameTime();
			surroundings.tick(level, there.center());
		}
	}

	@Override
	public boolean isInitialized() {
		return true;
	}

	/** Someone looking into a portal can see themself from behind. */
	@Override
	public boolean isDetached() {
		return true;
	}

	@Override
	public Frustum getCullFrustum() {
		return frustum;
	}

	@Override
	public FogType getFluidInCamera() {
		return fluid;
	}

	@Override
	public EnvironmentAttributeProbe attributeProbe() {
		return surroundings == null ? super.attributeProbe() : surroundings;
	}
}
