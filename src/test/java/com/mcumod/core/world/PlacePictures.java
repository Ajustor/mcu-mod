package com.mcumod.core.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Looks at a {@link Sketch} on an invented land without the game: one ray a pixel, the pictures and shapes of the blocks, a sun. Good enough
 * to judge a silhouette, not the light. Usage: see FirstPlacesPictures.
 */
public final class PlacePictures {

	private static final int REACH = 60, LOW = -30, HIGH = 50, SIDE = REACH * 2 + 1, TALL = HIGH - LOW + 1;
	private static final double[] SUN = norm(0.45, 0.8, 0.35);

	private final BlockState[] blocks = new BlockState[SIDE * SIDE * TALL];
	private final Map<BlockState, Look> looks = new ConcurrentHashMap<>();
	private final List<Path> assets;

	private record Look(List<AABB> boxes, int[][] faces, boolean cross, boolean glows, int tint) {
	}

	public PlacePictures(List<Path> assets) {
		this.assets = assets;
	}

	private static int index(int x, int y, int z) {
		return ((y - LOW) * SIDE + z + REACH) * SIDE + x + REACH;
	}

	public BlockState at(int x, int y, int z) {
		return Math.abs(x) > REACH || Math.abs(z) > REACH || y > HIGH ? null : y < LOW ? Blocks.STONE.defaultBlockState() : blocks[index(x, y, z)];
	}

	private void set(int x, int y, int z, BlockState state) {
		if (Math.abs(x) <= REACH && Math.abs(z) <= REACH && y >= LOW && y <= HIGH) blocks[index(x, y, z)] = state.isAir() ? null : state;
	}

	/** What {@link Stamp} does, on this land. */
	/**
	 * What the main of a class of pictures does: {@code <folder> <jar of the game client> <place> <variant> <cover> <seed> <slope, or
	 * seed of a world/how many steeper lands to leave> [<x,y,z>:<x,y,z>:<fov>:<name>]...}.
	 */
	public static void take(String[] args, LandSurvey.Asked asked, Consumer<Sketch> drawn) throws IOException {
		long seed = Long.parseLong(args[5]);
		Ground.Cover cover = Ground.Cover.valueOf(args[4]);
		Ground.Heights land;
		Ground ground;
		if (args[6].contains("/")) {
			String[] world = args[6].split("/");
			Ground raw = Walks.lands(asked, 40, Long.parseLong(world[0])).get(Integer.parseInt(world[1]));
			land = (x, z) -> (int) Math.round(raw.at(x, z));
			ground = new Ground(raw.mended().heights(), cover);
		} else {
			double slope = Double.parseDouble(args[6]);
			Grain hills = new Grain(seed + 7);
			land = (x, z) -> (int) Math.round(x * slope + (hills.patch(x, z, 22) - 0.5) * 24 * Math.abs(slope));
			ground = Ground.measure(land, cover);
		}
		Sketch s = new Sketch(ground, seed, Rotation.NONE, Mirror.NONE);
		if (asked.place().wet()) s.sea(0);
		drawn.accept(s);
		PlacePictures pictures = new PlacePictures(List.of(Path.of(args[1]), Path.of("src/main/resources"), Path.of("src/main/generated")));
		pictures.lay(s, land);
		for (int i = 7; i < args.length; i++) {
			String[] view = args[i].split(":");
			pictures.picture(new File(args[0], view[3] + ".png"), point(view[0]), point(view[1]), Double.parseDouble(view[2]), 1100, 700);
		}
	}

	private static double[] point(String text) {
		return Arrays.stream(text.split(",")).mapToDouble(Double::parseDouble).toArray();
	}

	public void lay(Sketch sketch, Ground.Heights heights) {
		BlockState skin = switch (sketch.ground.cover()) {
			case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
			case SNOW -> Blocks.SNOW_BLOCK.defaultBlockState();
			case SAND -> Blocks.SAND.defaultBlockState();
			case RED_SAND -> Blocks.RED_SAND.defaultBlockState();
		};
		Map<Long, Integer> feet = new HashMap<>();
		for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) {
			Sketch.Column c = sketch.columnAt(x, z);
			int before = heights.at(x, z), land = c == null || c.weight <= 0 ? before : Sketch.land(c, before);
			for (int y = LOW; y < land; y++) set(x, y, z, y < land - 4 ? Blocks.STONE.defaultBlockState() : y < land - 1 ? c != null && c.under != null ? c.under : Blocks.DIRT.defaultBlockState() : c != null && c.top != null ? c.top : skin);
			feet.put((long) x << 32 | z & 0xFFFFFFFFL, land);
			for (int y = land; y < sketch.sea(); y++) set(x, y, z, Blocks.WATER.defaultBlockState());
		}
		sketch.fixed.forEach((at, state) -> set(BlockPos.getX(at), BlockPos.getY(at), BlockPos.getZ(at), state));
		sketch.resting.forEach((at, state) -> set(BlockPos.getX(at), BlockPos.getY(at) + feet.get((long) BlockPos.getX(at) << 32 | BlockPos.getZ(at) & 0xFFFFFFFFL), BlockPos.getZ(at), state));
	}

	// ------------------------------------------------------------------------------------------------ pictures of blocks

	private InputStream open(String path) throws IOException {
		for (Path root : assets) {
			if (Files.isDirectory(root)) {
				if (Files.exists(root.resolve(path))) return Files.newInputStream(root.resolve(path));
			} else {
				ZipFile zip = new ZipFile(root.toFile());
				var entry = zip.getEntry(path);
				if (entry != null) return zip.getInputStream(entry);
				zip.close();
			}
		}
		return null;
	}

	private JsonObject json(String kind, String id) throws IOException {
		String[] name = id.contains(":") ? id.split(":", 2) : new String[] {"minecraft", id};
		try (InputStream in = open("assets/" + name[0] + "/" + kind + "/" + name[1] + ".json")) {
			return in == null ? new JsonObject() : JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
		}
	}

	private static String model(JsonElement in) {
		if (in.isJsonArray()) return model(in.getAsJsonArray().get(0));
		JsonObject o = in.getAsJsonObject();
		if (o.has("model")) return o.get("model").getAsString();
		if (o.has("apply")) return model(o.get("apply"));
		return null;
	}

	private Look look(BlockState state) {
		return looks.computeIfAbsent(state, s -> {
			try {
				String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
				JsonObject file = json("blockstates", id);
				String model = null;
				if (file.has("variants")) {
					for (var e : file.getAsJsonObject("variants").entrySet()) {
						boolean fits = model == null;
						for (String want : e.getKey().split(",")) if (!want.isEmpty() && !s.toString().contains(want)) fits = false;
						if (fits) model = model(e.getValue());
					}
				} else if (file.has("multipart")) model = model(file.getAsJsonArray("multipart").get(0));
				Map<String, String> textures = new HashMap<>();
				boolean cross = false;
				for (String m = model; m != null; ) {
					cross |= m.contains("cross");
					JsonObject data = json("models", m);
					if (data.has("textures")) data.getAsJsonObject("textures").entrySet().forEach(t -> textures.putIfAbsent(t.getKey(), t.getValue().isJsonObject() ? t.getValue().getAsJsonObject().get("sprite").getAsString() : t.getValue().getAsString()));
					m = data.has("parent") ? data.get("parent").getAsString() : null;
				}
				int[][] faces = new int[6][];
				for (Direction way : Direction.values()) {
					String[] keys = switch (way) {
						case UP -> new String[] {"up", "top", "end", "all", "texture", "wall", "pane", "cross", "side", "particle"};
						case DOWN -> new String[] {"down", "bottom", "end", "all", "texture", "wall", "pane", "cross", "side", "particle"};
						default -> new String[] {"front", "side", "north", "all", "texture", "wall", "pane", "cross", "particle"};
					};
					String found = null;
					for (String key : keys) if (found == null) found = textures.get(key);
					if (found == null && !textures.isEmpty()) found = textures.values().iterator().next();
					while (found != null && found.startsWith("#")) found = textures.get(found.substring(1));
					faces[way.ordinal()] = picture(found);
				}
				String name = id.substring(id.indexOf(':') + 1);
				int tint = name.equals("grass_block") || name.contains("grass") && !name.contains("dry") || name.contains("fern") ? 0x7FB24D : name.contains("spruce_leaves") ? 0x619961 : name.contains("leaves") || name.equals("vine") ? 0x60A030 : 0xFFFFFF;
				List<AABB> boxes = s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs();
				return new Look(boxes.isEmpty() ? List.of(new AABB(0, 0, 0, 1, 1, 1)) : boxes, faces, cross, s.getLightEmission() > 9, tint);
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private final Map<String, int[]> pictures = new ConcurrentHashMap<>();

	private int[] picture(String id) {
		if (id == null) return new int[] {0xFFFF00FF};
		return pictures.computeIfAbsent(id, i -> {
			String[] name = i.contains(":") ? i.split(":", 2) : new String[] {"minecraft", i};
			try (InputStream in = open("assets/" + name[0] + "/textures/" + name[1] + ".png")) {
				if (in == null) return new int[] {0xFFFF00FF};
				BufferedImage image = ImageIO.read(in);
				int wide = image.getWidth();
				int[] out = new int[256];
				for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) out[y * 16 + x] = image.getRGB(x * wide / 16, y * wide / 16);
				return out;
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	// ------------------------------------------------------------------------------------------------ rays

	private static double[] norm(double x, double y, double z) {
		double l = Math.sqrt(x * x + y * y + z * z);
		return new double[] {x / l, y / l, z / l};
	}

	private record Hit(double t, Direction face, int colour, BlockState state, int x, int y, int z) {
	}

	private Hit cast(double ox, double oy, double oz, double[] d, double far, boolean shadow) {
		int x = (int) Math.floor(ox), y = (int) Math.floor(oy), z = (int) Math.floor(oz);
		int sx = d[0] > 0 ? 1 : -1, sy = d[1] > 0 ? 1 : -1, sz = d[2] > 0 ? 1 : -1;
		double ix = Math.abs(1 / d[0]), iy = Math.abs(1 / d[1]), iz = Math.abs(1 / d[2]);
		double tx = (d[0] > 0 ? x + 1 - ox : ox - x) * ix, ty = (d[1] > 0 ? y + 1 - oy : oy - y) * iy, tz = (d[2] > 0 ? z + 1 - oz : oz - z) * iz, t = 0;
		int glass = 0;
		while (t < far) {
			if (y < LOW - 1 || y > HIGH && sy > 0 || Math.abs(x) > REACH + 60 || Math.abs(z) > REACH + 60) return null;
			BlockState state = at(x, y, z);
			if (state != null && !state.is(Blocks.WATER)) {
				Hit hit = inside(state, x, y, z, ox, oy, oz, d);
				if (hit != null && !(shadow && hit.t < 1e-4)) {
					if ((hit.colour >>> 24) > 200 || shadow) return hit;
					if (glass++ > 3) return hit;
				}
			}
			if (tx < ty && tx < tz) {
				t = tx;
				tx += ix;
				x += sx;
			} else if (ty < tz) {
				t = ty;
				ty += iy;
				y += sy;
			} else {
				t = tz;
				tz += iz;
				z += sz;
			}
		}
		return null;
	}

	private Hit inside(BlockState state, int x, int y, int z, double ox, double oy, double oz, double[] d) {
		Look look = look(state);
		Hit best = null;
		if (look.cross) {
			for (int k = 0; k < 2; k++) {
				double nx = 1, nz = k == 0 ? 1 : -1, c = k == 0 ? 1 : 0, px = ox - x, pz = oz - z, den = d[0] * nx + d[2] * nz;
				if (Math.abs(den) < 1e-6) continue;
				double t = (c - px * nx - pz * nz) / den, hx = px + d[0] * t, hy = oy - y + d[1] * t;
				if (t < 0 || hx < 0 || hx >= 1 || hy < 0 || hy >= 1) continue;
				int colour = colour(look, Direction.NORTH, hx, 1 - hy);
				if (colour >>> 24 > 100 && (best == null || t < best.t)) best = new Hit(t, Direction.UP, colour, state, x, y, z);
			}
			return best;
		}
		for (AABB box : look.boxes) {
			double[] from = {box.minX + x, box.minY + y, box.minZ + z}, to = {box.maxX + x, box.maxY + y, box.maxZ + z}, o = {ox, oy, oz};
			double in = -1e9, out = 1e9;
			int axis = 0;
			for (int a = 0; a < 3; a++) {
				double t0 = (from[a] - o[a]) / d[a], t1 = (to[a] - o[a]) / d[a];
				if (Math.min(t0, t1) > in) {
					in = Math.min(t0, t1);
					axis = a;
				}
				out = Math.min(out, Math.max(t0, t1));
			}
			if (in > out || in < 0 || best != null && best.t < in) continue;
			Direction face = axis == 1 ? d[1] < 0 ? Direction.UP : Direction.DOWN : axis == 0 ? d[0] < 0 ? Direction.EAST : Direction.WEST : d[2] < 0 ? Direction.SOUTH : Direction.NORTH;
			double hx = ox + d[0] * in - x, hy = oy + d[1] * in - y, hz = oz + d[2] * in - z;
			int colour = axis == 1 ? colour(look, face, hx, hz) : colour(look, face, axis == 0 ? hz : hx, 1 - hy);
			if (colour >>> 24 < 40) continue;
			best = new Hit(in, face, colour, state, x, y, z);
		}
		return best;
	}

	private static int colour(Look look, Direction face, double u, double v) {
		int[] picture = look.faces[face.ordinal()];
		int c = picture.length == 1 ? picture[0] : picture[Math.clamp((int) (v * 16), 0, 15) * 16 + Math.clamp((int) (u * 16), 0, 15)];
		if (look.tint == 0xFFFFFF || (face != Direction.UP && !look.cross && look.faces[Direction.UP.ordinal()] != picture)) return c;
		return c & 0xFF000000 | (c >> 16 & 255) * (look.tint >> 16) / 255 << 16 | (c >> 8 & 255) * (look.tint >> 8 & 255) / 255 << 8 | (c & 255) * (look.tint & 255) / 255;
	}

	/** From there to there, both around the middle of the place. */
	public void picture(File to, double[] eye, double[] towards, double fov, int wide, int high) throws IOException {
		double[] f = norm(towards[0] - eye[0], towards[1] - eye[1], towards[2] - eye[2]), r = norm(-f[2], 0, f[0]);
		double[] u = {r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0]};
		double k = Math.tan(Math.toRadians(fov / 2));
		BufferedImage image = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
		IntStream.range(0, high).parallel().forEach(py -> {
			for (int px = 0; px < wide; px++) {
				double a = (px + 0.5 - wide / 2.0) / (high / 2.0) * k, b = -(py + 0.5 - high / 2.0) / (high / 2.0) * k;
				double[] d = norm(f[0] + r[0] * a + u[0] * b, f[1] + r[1] * a + u[1] * b + 1e-9, f[2] + r[2] * a + u[2] * b);
				Hit hit = cast(eye[0], eye[1], eye[2], d, 220, false);
				int colour = 0x9CC4F0;
				if (hit != null) {
					double light = switch (hit.face) {
						case UP -> 1;
						case DOWN -> 0.5;
						case NORTH, SOUTH -> 0.8;
						default -> 0.65;
					};
					double hx = eye[0] + d[0] * hit.t, hy = eye[1] + d[1] * hit.t, hz = eye[2] + d[2] * hit.t;
					double e = 2e-3;
					if (look(hit.state).glows) light = 1.15;
					else {
						if (cast(hx + hit.face.getStepX() * e, hy + hit.face.getStepY() * e, hz + hit.face.getStepZ() * e, SUN, 90, true) != null) light *= 0.62;
						int near = 0;
						for (int i = -1; i <= 1; i++) for (int j = 0; j <= 1; j++) for (int l = -1; l <= 1; l++) {
							BlockState s = at((int) Math.floor(hx + hit.face.getStepX() * 0.5) + i, (int) Math.floor(hy + hit.face.getStepY() * 0.5) + j, (int) Math.floor(hz + hit.face.getStepZ() * 0.5) + l);
							if (s != null && s.isSolidRender()) near++;
						}
						light *= 1 - Math.max(0, near - 7) * 0.035;
					}
					int c = hit.colour, out = 0;
					BlockState before = at((int) Math.floor(hx + hit.face.getStepX() * 0.5), (int) Math.floor(hy + hit.face.getStepY() * 0.5), (int) Math.floor(hz + hit.face.getStepZ() * 0.5));
					// Seen through water.
					if (before != null && before.is(Blocks.WATER)) c = ((c & 0xFEFEFE) >> 1) + 0x1A3866;
					for (int shift = 0; shift <= 16; shift += 8) out |= Math.clamp((int) ((c >> shift & 255) * light), 0, 255) << shift;
					colour = out;
				}
				image.setRGB(px, py, colour);
			}
		});
		to.getParentFile().mkdirs();
		ImageIO.write(image, "png", to);
	}
}
