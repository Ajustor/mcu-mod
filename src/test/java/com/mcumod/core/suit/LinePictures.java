package com.mcumod.core.suit;

import com.mcumod.core.suit.LineRig.Size;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Writes where everything is at each tick of each piece, for tools/preview_line.py to draw it without the game. */
final class LinePictures {

	private LinePictures() {
	}

	static void write(Path folder) throws IOException {
		Files.createDirectories(folder);
		for (Size size : Size.values()) Files.writeString(folder.resolve("frames_" + size.name().toLowerCase(Locale.ROOT) + ".json"), frames(size));
	}

	private static String frames(Size size) {
		StringBuilder out = new StringBuilder("{\"bench\": ");
		models(out, LineParts::bench);
		for (SuitPiece piece : SuitPiece.values()) {
			out.append(",\n\"").append(piece.name().toLowerCase(Locale.ROOT)).append("\": [");
			for (int t = 0; t <= LineSequence.TICKS; t++) {
				float now = t;
				models(out.append(t > 0 ? ",\n" : "").append("{\"models\": "), to -> LineParts.moving(size, piece, now, to));
				out.append(", \"tools\": [");
				for (int arm = 0; arm < 2; arm++) {
					Vector3f tip = LineRig.arm(size, piece, arm, t).bones().tip();
					out.append(arm > 0 ? ", " : "").append(String.format(Locale.ROOT, "[%f, %f, %f, %f]", tip.x, tip.y, tip.z, LineRig.arm(size, piece, arm, t).hold()));
				}
				out.append(String.format(Locale.ROOT, "], \"press\": %f, \"gate\": %f}", LineRig.press(t), LineRig.gate(t)));
			}
			out.append(']');
		}
		return out.append("}\n").toString();
	}

	private static void models(StringBuilder out, Consumer<PlatformParts.Painter> drawn) {
		out.append('[');
		boolean[] more = {false};
		drawn.accept((model, at) -> {
			out.append(more[0] ? ", " : "").append("[\"").append(model).append("\", ");
			matrix(out, at);
			out.append(']');
			more[0] = true;
		});
		out.append(']');
	}

	/** Row after row. */
	static void matrix(StringBuilder out, Matrix4f m) {
		out.append('[');
		for (int row = 0; row < 3; row++) for (int column = 0; column < 4; column++) out.append(row + column > 0 ? ", " : "").append(String.format(Locale.ROOT, "%.5f", m.get(column, row)));
		out.append(']');
	}
}
