package com.mcumod.core.suit;

import com.mcumod.core.suit.PlatformRig.Arm;
import com.mcumod.core.suit.PlatformRig.Load;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Writes where everything is at each half beat, for tools/preview_platform.py to draw it without the game. */
final class PlatformPictures {

	private PlatformPictures() {
	}

	static void write(Path folder) throws IOException {
		Files.createDirectories(folder);
		StringBuilder out = new StringBuilder("{\"floor\": ");
		models(out, PlatformParts::floor);
		out.append(",\n\"beats\": [");
		for (int i = 0; i <= 2 * PlatformRig.ASLEEP; i++) {
			float t = i / 2f;
			models(out.append(i > 0 ? ",\n" : "").append("{\"models\": "), to -> PlatformParts.moving(t, PlatformSequence.Manner.FINE, to, (which, arm, tool) -> { }));
			out.append(", \"glow\": ").append(PlatformRig.glow(t)).append(", \"arms\": [");
			matrix(out, PlatformRig.arm(1, t));
			matrix(out.append(", "), PlatformRig.arm(-1, t));
			out.append("], \"loads\": {");
			for (Load load : Load.values()) {
				out.append(load.ordinal() > 0 ? ", " : "").append('"').append(load.name().toLowerCase(Locale.ROOT)).append("\": {\"at\": ");
				matrix(out, PlatformRig.place(load, t));
				out.append(", \"open\": [");
				for (int plate = 0; plate < load.plates; plate++) out.append(plate > 0 ? ", " : "").append(PlatformRig.open(load, plate, t));
				out.append("]}");
			}
			out.append("}, \"tools\": [");
			for (int pair = 0; pair < 2; pair++) {
				Arm tool = PlatformRig.tool(pair, t);
				Vector3f tip = tool.bones().tip();
				out.append(pair > 0 ? ", " : "").append(String.format(Locale.ROOT, "[%f, %f, %f, %f]", tip.x, tip.y, tip.z, tool.hold()));
			}
			out.append("]}");
		}
		Files.writeString(folder.resolve("frames.json"), out.append("]}\n"));
	}

	private interface Drawn {
		void by(PlatformParts.Painter painter);
	}

	private static void models(StringBuilder out, Drawn drawn) {
		out.append('[');
		boolean[] more = {false};
		drawn.by((model, at) -> {
			matrix(out.append(more[0] ? ", " : "").append("[\"").append(model).append("\", "), at);
			out.append(']');
			more[0] = true;
		});
		out.append(']');
	}

	/** Row after row. */
	private static void matrix(StringBuilder out, Matrix4f m) {
		out.append('[');
		for (int row = 0; row < 3; row++) for (int column = 0; column < 4; column++) out.append(row + column > 0 ? ", " : "").append(m.get(column, row));
		out.append(']');
	}
}
