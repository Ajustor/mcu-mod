package com.mcumod.client.render.energy;

import com.mcumod.McuMod;
import com.mcumod.core.energy.DomeGround;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryStack;

/**
 * Draws the pieces of terrain a dome takes something out of, as {@link ClearedLand} has them: made off the main thread the way the game makes
 * its own, kept up to date with the blocks and the light around, drawn as the terrain is. What is far behind is left to the game, which sees
 * through these pieces ({@link DomeVeil#seesThrough}).
 */
final class DomeClearing implements AutoCloseable {

	/** Pieces made by one task; sent to the graphics card in one frame. */
	private static final int TOGETHER = 10, SENT = 24;
	/** Pieces with water or glass put back in order in one frame. */
	private static final int SORTED = 6;

	/** One piece of terrain, ready to be drawn. */
	private static final class Piece {
		private final Map<ChunkSectionLayer, GpuBuffer> meshes = new EnumMap<>(ChunkSectionLayer.class);
		private final Map<ChunkSectionLayer, Integer> indices = new EnumMap<>(ChunkSectionLayer.class);
		private final GpuBuffer place;
		private final AABB box;
		/** Of what is seen through: its order, from where it is right, and what it is reckoned from. */
		private GpuBuffer order;
		private Vec3 from;
		private MeshData.SortState sort;
		/** For the frame that is being drawn. */
		private double far;

		private Piece(long section) {
			int x = SectionPos.sectionToBlockCoord(SectionPos.x(section)), y = SectionPos.sectionToBlockCoord(SectionPos.y(section)), z = SectionPos.sectionToBlockCoord(SectionPos.z(section));
			box = new AABB(x, y, z, x + 16, y + 16, z + 16);
			try (MemoryStack stack = MemoryStack.stackPush()) {
				place = RenderSystem.getDevice().createBuffer(() -> "MCU cleared land", GpuBuffer.USAGE_UNIFORM, Std140Builder.onStack(stack, 16).putIVec3(x, y, z).putFloat(1).get());
			}
		}

		private void close() {
			place.close();
			meshes.values().forEach(GpuBuffer::close);
			if (order != null) order.close();
		}

		private void order(ByteBuffer indices, Vec3 from) {
			if (order != null) order.close();
			order = RenderSystem.getDevice().createBuffer(() -> "MCU cleared land", GpuBuffer.USAGE_INDEX, indices);
			this.from = from;
		}

		/** As the game does with its own: the nearer, the sooner it is out of order. */
		private boolean sort(Vec3 eye) {
			if (sort == null || from.distanceTo(eye) < 1 + Math.sqrt(far) / 24) return false;
			try (ByteBufferBuilder memory = new ByteBufferBuilder(1 << 12); ByteBufferBuilder.Result sorted = sort.buildSortedIndexBuffer(memory, sorting((int) box.minX, (int) box.minY, (int) box.minZ, eye))) {
				if (sorted != null) order(sorted.byteBuffer(), eye);
			}
			return true;
		}
	}

	private static VertexSorting sorting(int x, int y, int z, Vec3 eye) {
		return VertexSorting.byDistance((float) (eye.x - x), (float) (eye.y - y), (float) (eye.z - z));
	}

	private record Made(long section, Map<ChunkSectionLayer, MeshData> meshes, List<ByteBufferBuilder> memory, MeshData.SortState sort, Vec3 from) {
		private void close() {
			meshes.values().forEach(MeshData::close);
			memory.forEach(ByteBufferBuilder::close);
		}
	}

	private final ClearLand.Land land;
	/** The pieces that are looked at: those that are drawn here, and those beside them. */
	private final LongSet watched = new LongOpenHashSet();
	private final LongSet columns = new LongOpenHashSet(), there = new LongOpenHashSet(), dirty = new LongOpenHashSet();
	private final Long2ObjectOpenHashMap<PalettedContainer<BlockState>> real = new Long2ObjectOpenHashMap<>();
	private final Long2ObjectOpenHashMap<Piece> pieces = new Long2ObjectOpenHashMap<>();
	private final List<Piece> seen = new ArrayList<>();
	private final Queue<Made> made = new ConcurrentLinkedQueue<>();
	private CompletableFuture<ClearedLand> making;
	private ClearedLand before;
	private long looked = Long.MIN_VALUE;
	private boolean closed;

	DomeClearing(ClearLand.Land land) {
		this.land = land;
		for (LongIterator each = land.hidden().iterator(); each.hasNext(); ) {
			long section = each.nextLong();
			for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) watched.add(SectionPos.offset(section, x, y, z));
		}
		for (LongIterator each = watched.iterator(); each.hasNext(); ) columns.add(ChunkPos.fromSectionNode(each.nextLong()));
	}

	boolean shows(ClearLand.Land other) {
		return land == other;
	}

	/** The game is about to make that piece of terrain again: so are we. */
	void changed(int x, int y, int z) {
		long section = SectionPos.asLong(x, y, z);
		if (watched.contains(section)) dirty.add(section);
	}

	/** Everything is made again: other textures, other settings. */
	void startOver() {
		dirty.addAll(watched);
	}

	private void columns(ClientLevel level) {
		for (LongIterator each = columns.iterator(); each.hasNext(); ) {
			long column = each.nextLong();
			int cx = ChunkPos.getX(column), cz = ChunkPos.getZ(column);
			boolean here = level.getChunkSource().hasChunk(cx, cz);
			if (here ? !there.add(column) : !there.remove(column)) continue;
			// A piece shows the sides that face its neighbours: when one comes, those are made again as well. When one goes they stay as they are, as those of the game.
			int reach = here ? 1 : 0;
			for (LongIterator every = watched.iterator(); every.hasNext(); ) {
				long section = every.nextLong();
				if (Math.abs(SectionPos.x(section) - cx) <= reach && Math.abs(SectionPos.z(section) - cz) <= reach) dirty.add(section);
			}
		}
	}

	/** Out of every pass: looks at what changed, sends what was made, and finds what will be seen. */
	void prepare(ClientLevel level, Vec3 eye, Frustum frustum) {
		if (looked != level.getGameTime()) {
			looked = level.getGameTime();
			columns(level);
		}
		for (int i = 0; i < SENT && !made.isEmpty(); i++) send(made.poll());
		if (making != null && making.isDone() && made.isEmpty()) {
			before = making.join();
			making = null;
		}
		if (making == null && !dirty.isEmpty()) make(level, eye);
		seen.clear();
		int most = 0;
		for (Piece piece : pieces.values()) if (frustum == null || frustum.isVisible(piece.box)) {
			seen.add(piece);
			piece.far = piece.box.distanceToSqr(eye);
			for (int count : piece.indices.values()) most = Math.max(most, count);
		}
		seen.sort(Comparator.comparingDouble(piece -> piece.far));
		int sorted = 0;
		for (Piece piece : seen) if (piece.sort(eye) && ++sorted == SORTED) break;
		if (most > 0) RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(most);
	}

	private void send(Made one) {
		Piece old = pieces.remove(one.section);
		if (old != null) old.close();
		if (!one.meshes.isEmpty()) {
			Piece piece = new Piece(one.section);
			one.meshes.forEach((layer, mesh) -> {
				piece.indices.put(layer, mesh.drawState().indexCount());
				piece.meshes.put(layer, RenderSystem.getDevice().createBuffer(() -> "MCU cleared land", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()));
			});
			if (one.sort != null) {
				piece.sort = one.sort;
				piece.order(one.meshes.get(ChunkSectionLayer.TRANSLUCENT).indexBuffer(), one.from);
			}
			pieces.put(one.section, piece);
		}
		one.close();
	}

	private void make(ClientLevel level, Vec3 eye) {
		LongOpenHashSet again = new LongOpenHashSet();
		for (LongIterator each = dirty.iterator(); each.hasNext(); ) {
			long section = each.nextLong();
			int cx = SectionPos.x(section), cz = SectionPos.z(section), index = level.getSectionIndexFromSectionY(SectionPos.y(section));
			LevelChunk chunk = there.contains(ChunkPos.pack(cx, cz)) ? level.getChunk(cx, cz) : null;
			if (chunk == null) {
				// Its blocks are still known: a tree that stands half in it is not cut for that.
				Piece piece = pieces.remove(section);
				if (piece != null) piece.close();
				continue;
			}
			LevelChunkSection blocks = index < 0 || index >= chunk.getSections().length ? null : chunk.getSections()[index];
			if (blocks == null || blocks.hasOnlyAir()) real.remove(section);
			else real.put(section, blocks.getStates().copy());
			if (land.hidden().contains(section)) again.add(section);
		}
		dirty.clear();
		LongOpenHashSet ready = new LongOpenHashSet();
		for (LongIterator each = land.hidden().iterator(); each.hasNext(); ) {
			long section = each.nextLong();
			if (there.contains(ChunkPos.fromSectionNode(section))) ready.add(section);
		}
		Long2ObjectMap<PalettedContainer<BlockState>> now = real.clone();
		ClearedLand last = before;
		Minecraft mc = Minecraft.getInstance();
		Tools tools = new Tools(mc);
		making = CompletableFuture.supplyAsync(() -> {
			ClearedLand cleared = new ClearedLand(level, land.ground(), now);
			if (last != null) moved(last, cleared, again);
			again.retainAll(ready);
			return cleared;
		}, Util.backgroundExecutor()).thenComposeAsync(cleared -> {
			LongArrayList order = new LongArrayList(again);
			order.sort((a, b) -> Double.compare(far(a, eye), far(b, eye)));
			List<CompletableFuture<?>> tasks = new ArrayList<>();
			for (int from = 0; from < order.size(); from += TOGETHER) {
				LongArrayList some = new LongArrayList(order.subList(from, Math.min(order.size(), from + TOGETHER)));
				tasks.add(CompletableFuture.runAsync(() -> build(cleared, some, tools, eye), Util.backgroundExecutor()));
			}
			return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).thenApply(done -> cleared);
		}, Util.backgroundExecutor()).exceptionally(problem -> {
			McuMod.LOGGER.error("The land under the dome at {} could not be drawn", land.ground().centre(), problem);
			return null;
		});
	}

	private static double far(long section, Vec3 eye) {
		return SectionPos.of(section).center().distToCenterSqr(eye);
	}

	/** A tree of the edge was cut, or a torch lit beside it: pieces further in change with it. */
	private void moved(ClearedLand last, ClearedLand now, LongSet again) {
		now.trees().forEach((at, state) -> {
			if (last.trees().get((long) at) != state) around(again, BlockPos.of(at));
		});
		last.trees().forEach((at, state) -> {
			if (!now.trees().containsKey((long) at)) around(again, BlockPos.of(at));
		});
		DomeGround ground = land.ground();
		for (int i = 0; i < now.glow().length; i++) if (now.glow()[i] != last.glow()[i]) {
			around(again, new BlockPos(ground.minX() + i % ground.size(), ground.floor(i), ground.minZ() + i / ground.size()));
		}
	}

	private static void around(LongSet again, BlockPos at) {
		for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) for (int z = -1; z <= 1; z += 2) again.add(SectionPos.asLong(at.getX() + x >> 4, at.getY() + y >> 4, at.getZ() + z >> 4));
	}

	/** What the game makes its terrain with. */
	private static final class Tools {
		private final net.minecraft.client.renderer.block.BlockStateModelSet models;
		private final net.minecraft.client.renderer.block.FluidStateModelSet fluids;
		private final net.minecraft.client.color.block.BlockColors colours;
		private final boolean smooth, leaves;

		private Tools(Minecraft mc) {
			models = mc.getModelManager().getBlockStateModelSet();
			fluids = mc.getModelManager().getFluidStateModelSet();
			colours = mc.getBlockColors();
			smooth = mc.options.ambientOcclusion().get();
			leaves = mc.options.cutoutLeaves().get();
		}
	}

	private void build(ClearedLand cleared, LongArrayList sections, Tools tools, Vec3 eye) {
		BlockModelLighter.enableCaching();
		try {
			ModelBlockRenderer blocks = new ModelBlockRenderer(tools.smooth, true, tools.colours);
			FluidRenderer fluids = new FluidRenderer(tools.fluids);
			for (int i = 0; i < sections.size() && !closed; i++) build(cleared, sections.getLong(i), tools, blocks, fluids, eye);
		} finally {
			BlockModelLighter.clearCache();
		}
	}

	private void build(ClearedLand cleared, long section, Tools tools, ModelBlockRenderer blocks, FluidRenderer fluids, Vec3 eye) {
		Map<ChunkSectionLayer, BufferBuilder> layers = new EnumMap<>(ChunkSectionLayer.class);
		List<ByteBufferBuilder> memory = new ArrayList<>();
		java.util.function.Function<ChunkSectionLayer, BufferBuilder> layer = which -> layers.computeIfAbsent(which, l -> {
			ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 14);
			memory.add(bytes);
			return new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.BLOCK);
		});
		BlockQuadOutput quads = (x, y, z, quad, instance) -> layer.apply(quad.materialInfo().layer()).putBlockBakedQuad(x, y, z, quad, instance);
		BlockQuadOutput solid = (x, y, z, quad, instance) -> layer.apply(ChunkSectionLayer.SOLID).putBlockBakedQuad(x, y, z, quad, instance);
		int bx = SectionPos.sectionToBlockCoord(SectionPos.x(section)), by = SectionPos.sectionToBlockCoord(SectionPos.y(section)), bz = SectionPos.sectionToBlockCoord(SectionPos.z(section));
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
			BlockState state = cleared.at(bx + x, by + y, bz + z);
			if (state.isAir()) continue;
			pos.set(bx + x, by + y, bz + z);
			FluidState fluid = state.getFluidState();
			if (!fluid.isEmpty()) fluids.tesselate(cleared, pos, layer::apply, state, fluid);
			if (state.getRenderShape() != RenderShape.MODEL) continue;
			blocks.tesselateBlock(ModelBlockRenderer.forceOpaque(tools.leaves, state) ? solid : quads, x, y, z, cleared, pos, state, tools.models.get(state), state.getSeed(pos));
		}
		Map<ChunkSectionLayer, MeshData> meshes = new EnumMap<>(ChunkSectionLayer.class);
		layers.forEach((which, builder) -> {
			MeshData mesh = builder.build();
			if (mesh != null) meshes.put(which, mesh);
		});
		MeshData through = meshes.get(ChunkSectionLayer.TRANSLUCENT);
		MeshData.SortState sort = null;
		if (through != null) {
			ByteBufferBuilder order = new ByteBufferBuilder(1 << 12);
			memory.add(order);
			sort = through.sortQuads(order, sorting(bx, by, bz, eye));
		}
		Made one = new Made(section, meshes, memory, sort, eye);
		made.add(one);
		if (closed) empty();
	}

	/** Within the pass of the ground. The samplers and what is the same for every piece are there already. */
	void draw(RenderPass pass, ChunkSectionLayer layer) {
		if (seen.isEmpty()) return;
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		boolean through = layer.translucent();
		for (Piece piece : through ? seen.reversed() : seen) {
			GpuBuffer mesh = piece.meshes.get(layer);
			if (mesh == null) continue;
			int count = piece.indices.get(layer);
			pass.setUniform("ChunkSection", new GpuBufferSlice(piece.place, 0, 16));
			pass.setVertexBuffer(0, mesh.slice());
			if (through && piece.order != null) pass.setIndexBuffer(piece.order, piece.sort.indexType());
			else pass.setIndexBuffer(quads.getBuffer(count), quads.type());
			pass.drawIndexed(count, 1, 0, 0, 0);
		}
	}

	private void empty() {
		for (Made one = made.poll(); one != null; one = made.poll()) one.close();
	}

	@Override
	public void close() {
		closed = true;
		if (making != null) making.thenRun(this::empty);
		empty();
		pieces.values().forEach(Piece::close);
		pieces.clear();
		seen.clear();
	}
}
