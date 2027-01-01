package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.RenderPipelinesInvoker;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Orbit;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.Optional;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The Earth, the Sun and the stars. In space they are the sky; above the clouds of the overworld the same picture is laid over
 * the ground, little by little. Both are drawn from the same place, so that nobody sees when the world changes.
 */
public final class SpaceView {

	/** What is nearer than this is never hidden: the ship and those in it. */
	private static final float NEAR = 48;
	private static final int INDICES = 36;
	private static final RenderPipeline SKY = pipeline("space_sky").build(),
			BEHIND = pipeline("space_behind").withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true)).build(),
			VEIL = pipeline("space_veil").withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false)).build();
	/** How long the ground may stay hidden after coming back, while it gets ready, in ms. */
	private static final long PATIENCE = 12000;

	private static GpuBuffer cube;
	/** Which way out from the middle of the planet one came in; its top, once the ground has shown. */
	private static final Orbit.Point TOP = new Orbit.Point(0, 1, 0);
	private static Orbit.Point side = TOP;
	/** How high they were as they came in. */
	private static double entered = Orbit.EDGE;
	/** Between space and the first sight of the ground. */
	private static boolean landing;
	private static long since;
	/** Coming back: hides the ground until it is there. */
	private static float veil;
	private static boolean waiting;
	private static long lastFrame, waited;
	private static float burning;
	private static long lastRush;
	private static float rushing, jump;
	private static double travelled;
	private static Vec3 heading = new Vec3(0, 0, 1);

	private SpaceView() {
	}

	private static RenderPipeline.Builder pipeline(String name) {
		RenderPipeline.Builder builder = RenderPipeline.builder();
		// Where everything is, from the middle of the Earth.
		for (Planet one : Planet.values()) {
			builder.withShaderDefine(one.name() + "_X", (float) one.x);
			builder.withShaderDefine(one.name() + "_Y", (float) (one.y - Orbit.MIDDLE_Y));
			builder.withShaderDefine(one.name() + "_Z", (float) one.z);
		}
		return builder
				.withLocation(McuMod.id("pipeline/" + name))
				.withVertexShader(McuMod.id("core/space"))
				.withFragmentShader(McuMod.id("core/space"))
				.withBindGroupLayout(BindGroupLayouts.PROJECTION)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withVertexBinding(0, DefaultVertexFormat.POSITION)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
				.withCull(false);
	}

	public static void register() {
		RenderPipelinesInvoker.mcu$register(SKY);
		RenderPipelinesInvoker.mcu$register(BEHIND);
		RenderPipelinesInvoker.mcu$register(VEIL);
		LevelRenderEvents.END_MAIN.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || LivePortals.isDrawing()) return;
			if (!Space.hasAir(mc.level)) {
				veil = 0;
				return;
			}
			var camera = context.levelState().cameraRenderState;
			float alpha = veil(mc, camera.pos);
			if (alpha <= 0) return;
			prepare();
			RenderTarget screen = mc.gameRenderer.mainRenderTarget();
			GpuBufferSlice uniforms = uniforms(new Matrix4f(camera.viewRotationMatrix), from(mc.level, camera.pos), alpha, heat(mc), new Vector4f(0), 0f);
			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "MCU space", screen.getColorTextureView(), Optional.empty(),
					screen.getDepthTextureView(), OptionalDouble.empty())) {
				draw(pass, VEIL, uniforms);
			}
		});
	}

	/** They have just changed world. @param from which way out from the middle of the planet, or null for its top; @param y how high they come in */
	static void arrived(Orbit.Point from, boolean home, double y) {
		side = from == null ? TOP : from;
		entered = y;
		since = Util.getMillis();
		waiting = landing = home;
	}

	/** On the way down from space, with nothing but the planet to see yet. */
	public static boolean comesDown(Level level, double y) {
		landing &= Space.hasAir(level) && y > Orbit.HIDDEN && y <= Orbit.EDGE;
		return landing;
	}

	/** How much of the picture the tunnel of the jump covers, 0 to 1. */
	static float jumping() {
		return Math.clamp(jump, 0f, 1f);
	}

	/** How long the ground took to be ready the last time, in ms (test scenes). */
	public static long waited() {
		return waiting ? -1 : waited;
	}

	/** How much of the ground is hidden just now, 0 to 1 (test scenes). */
	public static float hidden() {
		return veil;
	}

	/** Part of the ground that is hidden. */
	private static float veil(Minecraft mc, Vec3 camera) {
		long now = Util.getMillis();
		float passed = Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		if (waiting && (mc.levelRenderer.hasRenderedAllSections() && now - since > 1000 || now - since > PATIENCE)) {
			waiting = false;
			waited = now - since;
		}
		float wanted = (float) Orbit.hidden(anchor(mc.level, camera).y);
		if (waiting) wanted = 1;
		// All the ground shows: one will leave from right above it, where the server puts the ship, not from where one came in.
		if (wanted == 0 && veil == 0) side = TOP;
		else if (climbs(mc)) side = Orbit.towardsTop(side, Math.exp(-passed)); // up again without having been down: little by little
		// Only the return may lag behind the altitude, and then it clears within two seconds.
		veil = wanted >= veil ? wanted : Math.max(wanted, now - since < PATIENCE + 2000 ? veil - passed / 2 : wanted);
		return veil;
	}

	private static boolean climbs(Minecraft mc) {
		return mc.player != null && mc.player.getRootVehicle().getDeltaMovement().y > 0.1;
	}

	/** The ship tells the altitude; the camera may be well above it. */
	private static Vec3 anchor(Level level, Vec3 camera) {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.level() == level && mc.player.getVehicle() instanceof Benatar ship
				? ship.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)) : camera;
	}

	/** Where that place is in space, from the middle of the Earth. */
	public static Vec3 from(Level level, Vec3 camera) {
		Planet here = Space.planet(level);
		if (here == null) return camera.subtract(0, Orbit.MIDDLE_Y, 0);
		if (!here.hasAir()) return camera.add(here.x, -Planet.OPEN_DOWN - Orbit.MIDDLE_Y, here.z);
		Vec3 ship = anchor(level, camera);
		double far = Orbit.RADIUS + Orbit.height(ship.y);
		Orbit.Point over = Orbit.over(side, ship.y, entered);
		return new Vec3(here.x + over.x() * far, over.y() * far, here.z + over.z() * far).add(camera.subtract(ship));
	}

	/** The panes of the ship would show the ground behind them: they are gone before the ground is, and come back in space. */
	static float panes(Benatar ship, double y) {
		if (Space.isSpace(ship.level())) return 0.3f * Mth.clamp((Util.getMillis() - since) / 2000f, 0f, 1f); // a bright pane would grey the night
		return Space.hasAir(ship.level()) ? (float) Mth.clamp((Orbit.HAZE - y) / 20, 0, 1) : 1f;
	}

	/** The air burns before whoever comes down fast: which way, and how much. */
	private static Vector4f heat(Minecraft mc) {
		if (mc.player == null || !(mc.player.getVehicle() instanceof Benatar ship)) return new Vector4f(0);
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 way = ship.position().subtract(ship.xo, ship.yo, ship.zo);
		double y = ship.getPosition(partial).y, where = Math.clamp((y - Orbit.LEAVING - 20) / 60, 0, 1) * Math.clamp((Orbit.EDGE - 10 - y) / 60, 0, 1);
		burning += ((float) (Math.clamp(-way.y - 0.3, 0, 1) * where) - burning) * 0.05f;
		Vec3 to = way.lengthSqr() < 1e-4 ? new Vec3(0, -1, 0) : way.normalize();
		return new Vector4f((float) to.x, (float) to.y, (float) to.z, burning);
	}

	/**
	 * Once the ground is drawn, before anything else: all of it goes behind the veil. Mods that draw the far land say it is nearer
	 * than it is, and it would show through.
	 */
	public static void groundBehind(RenderPass pass, CameraRenderState camera) {
		if (veil <= 0 || LivePortals.isDrawing() || cube == null) return;
		draw(pass, BEHIND, uniforms(new Matrix4f(camera.viewRotationMatrix).scale(1.3f), Vec3.ZERO, 0f, new Vector4f(0), new Vector4f(0), 0f));
	}

	/** Nothing can be sent to the graphics card once a pass has begun. */
	public static void prepare() {
		if (cube == null) cube = build();
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(INDICES);
	}

	/** As the sky of space, within the pass of the sky. */
	public static void sky(RenderPass pass, Vec3 fromEarth) {
		draw(pass, SKY, uniforms(RenderSystem.getModelViewMatrixCopy(), fromEarth, 1f, new Vector4f(0), rush(), 0f));
	}

	/** In the open world of Nidavellir: its own sky gives way to space as one goes, and what is too far to be there is drawn. */
	public static void openSky(RenderPass pass, Vec3 fromEarth) {
		Planet star = Planet.NIDAVELLIR;
		double far = star.from(fromEarth.x, fromEarth.y + Orbit.MIDDLE_Y, fromEarth.z).length();
		float alpha = Mth.smoothstep((float) Mth.clamp((far - 200) / 80, 0.0, 1.0));
		draw(pass, SKY, uniforms(RenderSystem.getModelViewMatrixCopy(), fromEarth, alpha, new Vector4f(0), rush(), 1f));
	}

	/** Dust that streams past, for a sense of speed: which way one goes, and how much of it. */
	private static Vector4f rush() {
		Minecraft mc = Minecraft.getInstance();
		long now = Util.getMillis();
		float passed = Math.min(0.1f, (now - lastRush) / 1000f);
		lastRush = now;
		if (mc.player == null || !(mc.player.getVehicle() instanceof Benatar ship)) {
			rushing = 0;
			return new Vector4f(0);
		}
		Vec3 way = ship.position().subtract(ship.xo, ship.yo, ship.zo);
		double speed = Math.min(way.length(), 8);
		// Never close to a planet: on the other side of the crossing there is none.
		double clear = Space.isSpace(mc.level) ? Math.clamp((Space.from(Space.near(ship.position()), ship.position()).length() - 320) / 200, 0, 1) : 0;
		rushing += ((float) (Math.clamp((speed - 0.8) / 2, 0, 1) * clear) - rushing) * Math.min(1, passed * 3);
		travelled = (travelled + speed * 20 * passed) % 4800;
		if (speed > 0.05) heading = heading.lerp(way.normalize(), Math.min(1, passed * 6)).normalize();
		jump += Math.clamp(ship.jumping() - jump, -passed * 1.2f, passed * 1.2f);
		return new Vector4f((float) heading.x, (float) heading.y, (float) heading.z, rushing);
	}

	private static GpuBufferSlice uniforms(Matrix4f view, Vec3 fromEarth, float alpha, Vector4f heat, Vector4f rush, float open) {
		float time = Util.getMillis() % 3_600_000L / 1000f;
		Vector3f earth = new Vector3f((float) -fromEarth.x, (float) -fromEarth.y, (float) -fromEarth.z);
		Matrix4f more = new Matrix4f().setColumn(0, new Vector4f((float) Orbit.RADIUS, time, (float) travelled, 0)).setColumn(1, heat).setColumn(2, rush).setColumn(3, new Vector4f(jump, open, 0, 0));
		return RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1, 1, 1, alpha), earth, more);
	}

	private static void draw(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniforms) {
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", uniforms);
		pass.setVertexBuffer(0, cube.slice());
		pass.setIndexBuffer(quads.getBuffer(INDICES), quads.type());
		pass.drawIndexed(INDICES, 1, 0, 0, 0);
	}

	private static GpuBuffer build() {
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);
			for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int corner = 0; corner < 4; corner++) {
				float a = corner == 0 || corner == 3 ? -NEAR : NEAR, b = corner < 2 ? -NEAR : NEAR, c = side * NEAR;
				if (axis == 0) builder.addVertex(c, a, b);
				else if (axis == 1) builder.addVertex(a, c, b);
				else builder.addVertex(a, b, c);
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "MCU space", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
			}
		}
	}
}
