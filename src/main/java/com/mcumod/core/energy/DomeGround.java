package com.mcumod.core.energy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What one sees instead of a place a dome hides whole: nothing at all, but a sheet of plain ground where the place stands. It is made once by
 * the server, from the land around ({@link GroundSurvey}), then kept: the same for everyone, and the same when one comes back.
 */
public final class DomeGround {

	/**
	 * What a column is made of.
	 *
	 * @param cover what lies on the ground (snow), or closes the water (itself, or ice); air for nothing
	 * @param fluid what fills a column of water under its surface; air on land
	 */
	public record Look(BlockState top, BlockState under, BlockState cover, BlockState fluid) {

		static final Codec<Look> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockState.CODEC.fieldOf("top").forGetter(Look::top),
				BlockState.CODEC.fieldOf("under").forGetter(Look::under),
				BlockState.CODEC.optionalFieldOf("cover", Blocks.AIR.defaultBlockState()).forGetter(Look::cover),
				BlockState.CODEC.optionalFieldOf("fluid", Blocks.AIR.defaultBlockState()).forGetter(Look::fluid)).apply(i, Look::new));
		private static final StreamCodec<ByteBuf, BlockState> STATE = ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY);
		static final StreamCodec<ByteBuf, Look> STREAM_CODEC = StreamCodec.composite(STATE, Look::top, STATE, Look::under, STATE, Look::cover, STATE, Look::fluid, Look::new);
	}

	/** Instead of a height: the column stays as it is; there is no ground in it. */
	public static final short REAL = Short.MAX_VALUE, NONE = Short.MIN_VALUE;
	/** How deep the sheet is: under that, what is really there shows if the sheet is steep. */
	public static final int DEEP = 4;

	private final Vec3 centre;
	private final float radius;
	private final long stamp;
	private final int x, z, size;
	private final List<Look> looks;
	/** For each column, row after row: the ground, the surface of the water, the ceiling, all as heights; and which look. */
	private final short[] floor, water, roof;
	private final byte[] look;
	/** Lowest and highest block within the sphere, reckoned from the rest. */
	private final short[] low, high;

	DomeGround(Vec3 centre, float radius, long stamp, int size, List<Look> looks, short[] floor, short[] water, short[] roof, byte[] look) {
		this.centre = centre;
		this.radius = radius;
		this.stamp = stamp;
		this.size = size;
		this.looks = List.copyOf(looks);
		this.floor = floor;
		this.water = water;
		this.roof = roof;
		this.look = look;
		x = corner(centre.x, size);
		z = corner(centre.z, size);
		if (size < 1 || size > 256 || floor.length != size * size || water.length != floor.length || roof.length != floor.length || look.length != floor.length) {
			throw new IllegalArgumentException("Not the ground of a dome");
		}
		for (byte each : look) if (each < 0 || each >= Math.max(1, looks.size())) throw new IllegalArgumentException("Ground of nothing known");
		low = new short[size * size];
		high = new short[size * size];
		for (int i = 0; i < low.length; i++) {
			int[] span = span(centre, radius, x + i % size, z + i / size);
			low[i] = (short) span[0];
			high[i] = (short) span[1];
		}
	}

	static int size(float radius) {
		return 2 * (int) Math.ceil(radius) + 5;
	}

	static int corner(double centre, int size) {
		return (int) Math.floor(centre) - size / 2;
	}

	/** Lowest and highest block of a column whose middle is in the sphere: the first above the second when there is none. */
	static int[] span(Vec3 centre, double radius, int x, int z) {
		double dx = x + 0.5 - centre.x, dz = z + 0.5 - centre.z, left = radius * radius - dx * dx - dz * dz;
		if (left <= 0) return new int[] {1, 0};
		double half = Math.sqrt(left);
		return new int[] {(int) Math.ceil(centre.y - half - 0.5), (int) Math.floor(centre.y + half - 0.5)};
	}

	// ------------------------------------------------------------------------------------------------ what it says

	public Vec3 centre() {
		return centre;
	}

	public float radius() {
		return radius;
	}

	/** Two of them for the same dome are not the same if this is not. */
	public long stamp() {
		return stamp;
	}

	public int minX() {
		return x;
	}

	public int minZ() {
		return z;
	}

	public int size() {
		return size;
	}

	/** From where up the dome is seen: a little under the lowest ground. */
	public int foot() {
		int foot = Integer.MAX_VALUE;
		for (int i = 0; i < floor.length; i++) if (changes(i)) foot = Math.min(foot, lowest(i));
		return foot == Integer.MAX_VALUE ? (int) Math.floor(centre.y) : foot;
	}

	/** Of a column, for all that follows; -1 when out of reach. */
	public int at(int x, int z) {
		int dx = x - this.x, dz = z - this.z;
		return dx < 0 || dz < 0 || dx >= size || dz >= size ? -1 : dz * size + dx;
	}

	/** Whether anything in this column is not as it is in the world. */
	public boolean changes(int column) {
		return column >= 0 && floor[column] != REAL && low[column] <= high[column];
	}

	/** {@link #REAL}, {@link #NONE}, or the height of the highest solid block of the sheet. */
	public int floor(int column) {
		return floor[column];
	}

	public boolean wet(int column) {
		return water[column] != NONE;
	}

	public int water(int column) {
		return water[column];
	}

	/** Lowest block that is not as it is in the world. */
	public int lowest(int column) {
		return floor[column] == NONE ? low[column] : Math.max(low[column], floor[column] - DEEP + 1);
	}

	/** Highest one. */
	public int highest(int column) {
		return Math.min(high[column], roof[column] - 1);
	}

	/** Whether the dome covers this block, whatever is seen of it. */
	public boolean covers(int column, int y) {
		return column >= 0 && y >= low[column] && y <= high[column];
	}

	/**
	 * What one sees there, null for what really is there.
	 *
	 * @param real whether what is really there may show under the sheet
	 */
	public BlockState seen(int column, int y, boolean real) {
		if (!changes(column) || y < low[column] || y > highest(column)) return null;
		int ground = floor[column];
		if (ground == NONE) return Blocks.AIR.defaultBlockState();
		Look look = looks.get(this.look[column]);
		if (y > ground) {
			if (wet(column)) return y < water[column] ? look.fluid : y == water[column] ? look.cover : Blocks.AIR.defaultBlockState();
			return y == ground + 1 ? look.cover : Blocks.AIR.defaultBlockState();
		}
		return y == ground ? look.top : y > ground - DEEP || !real ? look.under : null;
	}

	/** What the ground is made of at that height, or would be where the dome does not reach it: null above it, and in a column without any. */
	public BlockState under(int column, int y) {
		int ground = floor[column];
		if (ground == REAL || ground == NONE || y > (wet(column) ? Math.max(ground, water[column]) : ground)) return null;
		Look look = looks.get(this.look[column]);
		return y < ground ? look.under : y == ground ? look.top : y < water[column] ? look.fluid : look.cover;
	}

	// ------------------------------------------------------------------------------------------------ kept and sent

	private record Raw(Vec3 centre, float radius, long stamp, int size, List<Look> looks, byte[] columns) {

		static final Codec<Raw> CODEC = RecordCodecBuilder.create(i -> i.group(
				Vec3.CODEC.fieldOf("centre").forGetter(Raw::centre),
				Codec.FLOAT.fieldOf("radius").forGetter(Raw::radius),
				Codec.LONG.fieldOf("stamp").forGetter(Raw::stamp),
				Codec.INT.fieldOf("size").forGetter(Raw::size),
				Look.CODEC.listOf().fieldOf("looks").forGetter(Raw::looks),
				Codec.BYTE_BUFFER.xmap(DomeGround::bytes, ByteBuffer::wrap).fieldOf("columns").forGetter(Raw::columns)).apply(i, Raw::new));
		static final StreamCodec<ByteBuf, Raw> STREAM_CODEC = StreamCodec.composite(Vec3.STREAM_CODEC, Raw::centre, ByteBufCodecs.FLOAT, Raw::radius,
				ByteBufCodecs.VAR_LONG, Raw::stamp, ByteBufCodecs.VAR_INT, Raw::size, Look.STREAM_CODEC.apply(ByteBufCodecs.list(128)), Raw::looks,
				ByteBufCodecs.byteArray(1 << 20), Raw::columns, Raw::new);

		DomeGround open() {
			int count = size * size;
			ByteBuffer in = ByteBuffer.wrap(columns);
			if (count <= 0 || size > 256 || columns.length != count * 7) throw new IllegalArgumentException("Not the ground of a dome");
			short[][] heights = new short[3][count];
			for (short[] each : heights) for (int i = 0; i < count; i++) each[i] = in.getShort();
			byte[] look = new byte[count];
			in.get(look);
			return new DomeGround(centre, radius, stamp, size, looks, heights[0], heights[1], heights[2], look);
		}
	}

	private static byte[] bytes(ByteBuffer buffer) {
		byte[] bytes = new byte[buffer.remaining()];
		buffer.duplicate().get(bytes);
		return bytes;
	}

	private Raw raw() {
		ByteBuffer out = ByteBuffer.allocate(size * size * 7);
		for (short[] each : new short[][] {floor, water, roof}) for (short height : each) out.putShort(height);
		out.put(look);
		return new Raw(centre, radius, stamp, size, looks, out.array());
	}

	public static final Codec<DomeGround> CODEC = Raw.CODEC.xmap(Raw::open, DomeGround::raw);
	public static final StreamCodec<ByteBuf, DomeGround> STREAM_CODEC = Raw.STREAM_CODEC.map(Raw::open, DomeGround::raw);
}
