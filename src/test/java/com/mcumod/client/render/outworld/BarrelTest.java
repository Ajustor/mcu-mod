package com.mcumod.client.render.outworld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcumod.phases.phase3.entity.Barrel;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** What leaves a rifle leaves from the mouth one sees. */
class BarrelTest {

	/** The middle of the face at the front of the barrel, from the hand, in the pixels of the drawing. */
	private static Vector3f mouth(String body) throws Exception {
		JsonObject json = JsonParser.parseReader(new InputStreamReader(BarrelTest.class.getResourceAsStream("/assets/mcu/suit_models/" + body + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
		Vector3f mouth = null;
		for (JsonElement part : json.getAsJsonArray("moving")) {
			if (!part.getAsJsonObject().get("name").getAsString().equals("rifle")) continue;
			for (JsonElement box : part.getAsJsonObject().getAsJsonArray("boxes")) {
				var from = box.getAsJsonObject().getAsJsonArray("from");
				var size = box.getAsJsonObject().getAsJsonArray("size");
				if (size.get(0).getAsFloat() < 2 || mouth != null && mouth.z <= from.get(2).getAsFloat()) continue;
				mouth = new Vector3f(from.get(0).getAsFloat() + size.get(0).getAsFloat() / 2, from.get(1).getAsFloat() + size.get(1).getAsFloat() / 2, from.get(2).getAsFloat());
			}
		}
		return mouth;
	}

	/** The same point as the model finds it, on somebody who stands at 0 and looks south. */
	private static Vec3 drawn(Vector3f mouth, float size, float down, float aside) {
		Stance.Turn arm = OutworldModel.AIMED.right().plus(down, aside, 0), gun = OutworldModel.AIMED.held().plus(down, aside, 0);
		Vector3f at = Stance.at(new Vector3f(-5, 2, 0), arm, Stance.GRIP).add(gun.apply(mouth)).mul(size / 16);
		return new Vec3(at.x, 1.501 * size - at.y, -at.z);
	}

	/** Of the three who have one: what their classes say must be these. */
	private static final Map<String, Barrel> BARRELS = Map.of("dark_elf", new Barrel(14.4f, 3.2f, 1f), "korath", new Barrel(15.4f, 3.45f, 1.03f), "sakaaran", new Barrel(13.2f, 3.1f, 0.98f));

	@Test
	void aShotLeavesTheMouthOfTheRifle() throws Exception {
		for (String body : BARRELS.keySet()) {
			Vector3f mouth = mouth(body);
			float size = OutworldRenderer.Look.valueOf(body.toUpperCase(Locale.ROOT)).size;
			for (float[] look : new float[][]{{0, 0}, {25, 0}, {-30, 20}, {10, -35}}) {
				Vec3 seen = drawn(mouth, size, (float) Math.toRadians(look[0]), (float) Math.toRadians(look[1])), shot = BARRELS.get(body).end(Vec3.ZERO, 0, look[1], look[0]);
				assertTrue(seen.distanceTo(shot) < 0.02, body + " " + look[0] + ", " + look[1] + ": " + seen + " seen, shot from " + shot);
			}
		}
	}

	@Test
	void itTurnsWithThem() {
		Barrel barrel = BARRELS.get("dark_elf");
		Vec3 south = barrel.end(Vec3.ZERO, 0, 0, 0), west = barrel.end(new Vec3(10, 64, 10), 90, 90, 0);
		assertTrue(south.z > 1.2 && south.x < 0 && south.y > 1.4 && south.y < 1.8, south.toString());
		assertEquals(south.z, 10 - west.x, 1.0e-4);
		assertEquals(south.x, west.z - 10, 1.0e-4);
		assertEquals(south.y + 64, west.y, 1.0e-4);
	}
}
