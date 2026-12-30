package com.mcumod.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;

/** Looks at the player from anywhere, as somebody else would: the player still aims where they look. */
final class FixedCamera extends Camera {

	private static Camera own;

	private Vec3 at;
	private float yaw, pitch;

	private FixedCamera(Vec3 at, float yaw, float pitch) {
		this.at = at;
		this.yaw = yaw;
		this.pitch = pitch;
	}

	/** Until {@link #leave}, without the panels. */
	static void place(ClientGameTestContext ctx, Vec3 at, Vec3 towards, int fov) {
		follow(ctx, at, towards, fov);
		ctx.waitTicks(10);
	}

	/** The same without waiting: for a camera that moves, from one tick to the next. */
	static void follow(ClientGameTestContext ctx, Vec3 at, Vec3 towards, int fov) {
		ctx.runOnClient(mc -> put(mc, at, towards, fov));
	}

	/** The same for whoever is on the thread of the client already. */
	static void put(Minecraft mc, Vec3 at, Vec3 towards, int fov) {
		Vec3 way = towards.subtract(at);
		float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
		if (mc.gameRenderer.mainCamera() instanceof FixedCamera there) { // it only moves
			there.at = at;
			there.yaw = yaw;
			there.pitch = pitch;
			return;
		}
		if (own == null) own = mc.gameRenderer.mainCamera();
		FixedCamera camera = new FixedCamera(at, yaw, pitch);
		camera.setLevel(mc.level);
		camera.setEntity(mc.player);
		camera.tick();
		put(mc, camera);
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		mc.options.fov().set(fov);
		if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
	}

	static void leave(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			put(mc, own);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		own = null;
	}

	private static void put(Minecraft mc, Camera camera) {
		try {
			var field = GameRenderer.class.getDeclaredField("mainCamera");
			field.setAccessible(true);
			field.set(mc.gameRenderer, camera);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	protected void setPosition(Vec3 position) {
		super.setPosition(at == null ? position : at);
	}

	@Override
	protected void setPosition(double x, double y, double z) {
		if (at == null) super.setPosition(x, y, z);
		else super.setPosition(at.x, at.y, at.z);
	}

	@Override
	protected void setRotation(float yRot, float xRot) {
		super.setRotation(yaw, pitch);
	}

	@Override
	protected void move(float forwards, float up, float left) {
	}
}
