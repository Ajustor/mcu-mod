package com.mcumod.client.render.energy;

import com.mcumod.McuMod;
import com.mcumod.core.energy.EnergyDome;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Util;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The savanna one sees where a dome hides a place: real blocks, drawn as the terrain is, that are in no world. Around the place they are those
 * that stand there; within, a meadow made up from the position alone, so that it is the same for everyone and every day. Made once, off
 * the main thread, then drawn like any piece of ground.
 */
final class DomeMirage implements AutoCloseable {

	private final EnergyDome dome;
	private final LongSet columns;
	private final BlockPos origin;
	private LongSet built = new LongOpenHashSet();
	private long next;
	private CompletableFuture<MeshData> making;
	private ByteBufferBuilder memory;
	private GpuBuffer mesh;
	private int indices;
	private GpuBufferSlice transform;

	DomeMirage(EnergyDome dome) {
		this.dome = dome;
		columns = DomeVeil.columns(dome);
		origin = BlockPos.containing(dome.centre().x, dome.ground(), dome.centre().z);
	}

	boolean shows(EnergyDome other) {
		return other.centre().equals(dome.centre()) && other.core() == dome.core() && other.ground() == dome.ground();
	}

	/** Out of every pass: makes it again when more of the land around has come, sends it, and says where it is. */
	void prepare(ClientLevel level, Vec3 eye, Matrix4f view, long now) {
		if (making != null && making.isDone()) {
			MeshData made = making.join();
			making = null;
			if (mesh != null) mesh.close();
			mesh = null;
			if (made != null) {
				indices = made.drawState().indexCount();
				mesh = RenderSystem.getDevice().createBuffer(() -> "MCU mirage", GpuBuffer.USAGE_VERTEX, made.vertexBuffer());
				made.close();
			}
			memory.close();
		}
		if (making == null && now >= next) {
			LongSet there = new LongOpenHashSet();
			for (long column : columns) if (level.getChunkSource().hasChunk(ChunkPos.getX(column), ChunkPos.getZ(column))) there.add(column);
			if (!there.equals(built)) {
				built = there;
				next = now + 30;
				Land land = new Land(level, dome, there);
				BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
				ModelBlockRenderer renderer = new ModelBlockRenderer(Minecraft.getInstance().options.ambientOcclusion().get(), true, Minecraft.getInstance().getBlockColors());
				ByteBufferBuilder bytes = memory = new ByteBufferBuilder(1 << 21);
				making = CompletableFuture.supplyAsync(() -> build(land, there, models, renderer, bytes), Util.backgroundExecutor()).exceptionally(problem -> {
					McuMod.LOGGER.error("No mirage under the dome at {}", dome.source(), problem);
					return null;
				});
			}
		}
		if (mesh == null) return;
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(indices);
		transform = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1), new Vector3f((float) (origin.getX() - eye.x), (float) (origin.getY() - eye.y), (float) (origin.getZ() - eye.z)), new Matrix4f());
	}

	/** Within the pass of the ground. */
	void draw(RenderPass pass) {
		if (mesh == null || transform == null) return;
		Minecraft mc = Minecraft.getInstance();
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.CUTOUT_BLOCK));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", transform);
		var atlas = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS);
		pass.setUniform("Sampler0", atlas.getTextureView(), atlas.getSampler());
		pass.setUniform("Sampler2", mc.gameRenderer.levelLightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		pass.setVertexBuffer(0, mesh.slice());
		pass.setIndexBuffer(quads.getBuffer(indices), quads.type());
		pass.drawIndexed(indices, 1, 0, 0, 0);
	}

	private MeshData build(Land land, LongSet there, BlockStateModelSet models, ModelBlockRenderer renderer, ByteBufferBuilder bytes) {
		BufferBuilder out = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.BLOCK);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (long column : there) {
			for (int i = 0; i < 256; i++) {
				int x = (ChunkPos.getX(column) << 4) + (i & 15), z = (ChunkPos.getZ(column) << 4) + (i >> 4), top = land.top(x, z), low = top;
				for (Direction side : Direction.Plane.HORIZONTAL) low = Math.min(low, land.top(x + side.getStepX(), z + side.getStepZ()));
				for (int y = Math.max(low, top - 24); y <= land.highest(x, z); y++) {
					BlockState state = land.getBlockState(pos.set(x, y, z));
					if (state.getRenderShape() != RenderShape.MODEL) continue;
					renderer.tesselateBlock((qx, qy, qz, quad, instance) -> out.putBlockBakedQuad(qx, qy, qz, quad, instance), x - origin.getX(), y - origin.getY(), z - origin.getZ(),
							land, pos, state, models.get(state), state.getSeed(pos));
				}
			}
		}
		return out.build();
	}

	@Override
	public void close() {
		if (making != null) {
			ByteBufferBuilder bytes = memory;
			making.thenAccept(made -> {
				if (made != null) made.close();
				bytes.close();
			});
			making = null;
		}
		if (mesh != null) mesh.close();
		mesh = null;
	}

	/** The land as it seems to be. What is real in it was read beforehand: it is asked from another thread. */
	private static final class Land implements BlockAndTintGetter {

		private static final int UNDER = 26, OVER = 44;
		/** A crown never hangs further from its trunk. */
		private static final int CROWN = 9;

		private final ClientLevel level;
		private final EnergyDome dome;
		private final int low;
		/** Real blocks around the place, by column of terrain: from {@code low} up. */
		private final Long2ObjectOpenHashMap<BlockState[]> real = new Long2ObjectOpenHashMap<>();
		private final Long2ObjectOpenHashMap<int[]> tops = new Long2ObjectOpenHashMap<>();
		private final Long2ObjectOpenHashMap<BlockState> trees = new Long2ObjectOpenHashMap<>();

		Land(ClientLevel level, EnergyDome dome, LongSet columns) {
			this.level = level;
			this.dome = dome;
			low = dome.ground() - UNDER;
			LongSet read = new LongOpenHashSet();
			for (long column : columns) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) read.add(ChunkPos.pack(ChunkPos.getX(column) + x, ChunkPos.getZ(column) + z));
			for (long column : read) read(level, ChunkPos.getX(column), ChunkPos.getZ(column));
			plant();
		}

		private void read(ClientLevel level, int cx, int cz) {
			if (!level.getChunkSource().hasChunk(cx, cz)) return;
			LevelChunk chunk = level.getChunk(cx, cz);
			BlockState[] states = new BlockState[256 * (UNDER + OVER)];
			int[] top = new int[256];
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			boolean any = false;
			for (int i = 0; i < 256; i++) {
				int x = (cx << 4) + (i & 15), z = (cz << 4) + (i >> 4);
				if (within(x, z)) {
					// A tree of the edge has its crown on both sides: it is seen whole.
					if (Math.hypot(x + 0.5 - dome.centre().x, z + 0.5 - dome.centre().z) > dome.core() - CROWN) for (int y = UNDER + 1; y < UNDER + CROWN + 5; y++) {
						BlockState state = chunk.getBlockState(pos.set(x, low + y, z));
						if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) trees.put(pos.asLong(), state);
					}
					continue;
				}
				any = true;
				top[i] = Math.clamp(chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, i & 15, i >> 4), low, low + UNDER + OVER - 1);
				for (int y = 0; y < UNDER + OVER; y++) states[i * (UNDER + OVER) + y] = chunk.getBlockState(pos.set(x, low + y, z));
			}
			if (!any) return;
			real.put(ChunkPos.pack(cx, cz), states);
			tops.put(ChunkPos.pack(cx, cz), top);
		}

		/** Whether the place itself stands there: then this is a mirage. */
		private boolean within(int x, int z) {
			double dx = x + 0.5 - dome.centre().x, dz = z + 0.5 - dome.centre().z;
			return dx * dx + dz * dz < dome.core() * dome.core();
		}

		int top(int x, int z) {
			if (within(x, z)) return meadow(x, z);
			int[] top = tops.get(ChunkPos.pack(x >> 4, z >> 4));
			return top == null ? dome.ground() : top[(z & 15) << 4 | x & 15];
		}

		int highest(int x, int z) {
			return within(x, z) ? meadow(x, z) + CROWN + 5 : low + UNDER + OVER - 1;
		}

		/** Highest ground of the meadow: level with the edge there, a low hill or two in the middle. */
		private int meadow(int x, int z) {
			double dx = x + 0.5 - dome.centre().x, dz = z + 0.5 - dome.centre().z, in = Math.clamp((dome.core() - Math.sqrt(dx * dx + dz * dz)) / 24, 0, 1);
			double hills = 1.8 + 1.8 * Math.sin(x * 0.061 + 1.3) * Math.cos(z * 0.053 - 0.6) + 0.6 * Math.sin((x + z) * 0.11);
			return dome.ground() + (int) Math.round(in * in * (3 - 2 * in) * hills);
		}

		private static long mixed(int x, int z) {
			long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
			h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
			return h ^ h >>> 29;
		}

		/** Acacias of the usual shape: a leaning trunk, one or two flat crowns. */
		private void plant() {
			int cell = 17, cx = (int) Math.floor(dome.centre().x), cz = (int) Math.floor(dome.centre().z), reach = (int) dome.core() / cell + 1;
			for (int i = -reach; i <= reach; i++) for (int j = -reach; j <= reach; j++) {
				long h = mixed(cx + i * 7919, cz + j * 104729);
				if ((h & 7) > 4) continue;
				int x = cx + i * cell + (int) (h >>> 8 & 7) - 4, z = cz + j * cell + (int) (h >>> 12 & 7) - 4;
				if (Math.hypot(x - dome.centre().x, z - dome.centre().z) > dome.core() - 6) continue;
				Direction lean = Direction.from2DDataValue((int) (h >>> 16 & 3)), other = (h >>> 20 & 1) == 0 ? lean.getClockWise() : lean.getCounterClockWise();
				int height = 4 + (int) (h >>> 24 & 1), bent = 2 + (int) (h >>> 26 & 1), y = meadow(x, z);
				BlockPos at = new BlockPos(x, y, z);
				for (int k = 1; k <= height + 1; k++) {
					if (k > bent && k <= bent + 2) at = at.relative(lean);
					log(at.atY(y + k));
				}
				crown(at.atY(y + height + 1), 3);
				if ((h >>> 28 & 1) == 0) {
					BlockPos branch = new BlockPos(x, y + bent, z);
					for (int k = 1; k <= 2; k++) log(branch = branch.relative(other).above());
					crown(branch, 2);
				}
			}
		}

		private void log(BlockPos at) {
			trees.put(at.asLong(), Blocks.ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
		}

		private void crown(BlockPos at, int wide) {
			for (int x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++) {
				if (Math.abs(x) != wide || Math.abs(z) != wide) trees.putIfAbsent(at.offset(x, 0, z).asLong(), Blocks.ACACIA_LEAVES.defaultBlockState());
				if (Math.abs(x) < wide && Math.abs(z) < wide && Math.abs(x) + Math.abs(z) < 2 * wide - 2) trees.putIfAbsent(at.offset(x, 1, z).asLong(), Blocks.ACACIA_LEAVES.defaultBlockState());
			}
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			int x = pos.getX(), y = pos.getY(), z = pos.getZ();
			BlockState tree = trees.get(pos.asLong());
			if (tree != null) return tree;
			if (!within(x, z)) {
				BlockState[] states = real.get(ChunkPos.pack(x >> 4, z >> 4));
				int up = y - low;
				if (states == null) return up < UNDER ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
				if (up < 0) return Blocks.STONE.defaultBlockState();
				return up >= UNDER + OVER ? Blocks.AIR.defaultBlockState() : states[((z & 15) << 4 | x & 15) * (UNDER + OVER) + up];
			}
			int top = meadow(x, z);
			if (y < top) return Blocks.DIRT.defaultBlockState();
			if (y == top) return Blocks.GRASS_BLOCK.defaultBlockState();
			// Grass comes in patches.
			double patch = Math.sin(x * 0.21) * Math.cos(z * 0.17 + 0.8) + 0.4 * Math.sin((x - z) * 0.37);
			if (y == top + 1 && (mixed(x, z) & 15) < 3 + patch * 5) return Blocks.SHORT_GRASS.defaultBlockState();
			return Blocks.AIR.defaultBlockState();
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public int getHeight() {
			return level.getHeight();
		}

		@Override
		public int getMinY() {
			return level.getMinY();
		}

		@Override
		public CardinalLighting cardinalLighting() {
			return level.cardinalLighting();
		}

		@Override
		public int getBlockTint(BlockPos pos, ColorResolver resolver) {
			return level.getBlockTint(pos, resolver);
		}

		@Override
		public LevelLightEngine getLightEngine() {
			return LevelLightEngine.EMPTY;
		}

		/** Under the open sky. A tree casts a little shade. */
		@Override
		public int getBrightness(LightLayer layer, BlockPos pos) {
			return layer == LightLayer.BLOCK ? 0 : getBlockState(pos).canOcclude() ? 0 : 15;
		}

		@Override
		public int getRawBrightness(BlockPos pos, int darkening) {
			return Math.max(0, 15 - darkening);
		}
	}
}
