package com.mcumod.client.render.octopus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** How thick what is worn on the chest is, for the harness to be over it: from the middle of the body, in pixels, behind, in front, sideways, and above the neck. */
public record HarnessFit(float back, float front, float side, float top) {

	/** Over a jacket; and over any armour of the game. */
	public static final HarnessFit BARE = new HarnessFit(2.3f, 2.3f, 4.3f, 0.3f);
	private static final HarnessFit ARMOUR = new HarnessFit(3.05f, 3.05f, 5.05f, 1.05f);
	private static final Map<String, HarnessFit> SUITS = new HashMap<>();
	/** From the back to the sockets. */
	private static final float SOCKET = ArmChain.SOCKET_BARE - BARE.back;

	/** Where the arms begin, see {@link ArmChain#socket}. */
	public float depth() {
		return back + SOCKET;
	}

	public static HarnessFit of(ItemStack chest) {
		if (chest.isEmpty()) return BARE;
		return SuitParts.overTorso(chest).getItem() instanceof MarkSuitPieceItem worn ? SUITS.computeIfAbsent(worn.suit().id(), HarnessFit::measure) : ARMOUR;
	}

	/** Out of its model: whatever is under the harness, however little of it. */
	private static HarnessFit measure(String suit) {
		JsonObject parts = SuitModelLoader.read("/assets/mcu/suit_models/" + suit + ".json").getAsJsonObject("slots").getAsJsonObject("chest");
		float back = BARE.back, front = BARE.front, side = BARE.side, top = BARE.top;
		if (parts == null || !parts.has("body")) return BARE;
		for (JsonElement element : parts.getAsJsonArray("body")) {
			JsonObject box = element.getAsJsonObject();
			Vector3f from = vector(box, "from"), half = vector(box, "size").div(2f), grow = vector(box, "grow"), rotation = vector(box, "rotation").mul((float) Math.PI / 180f);
			Vector3f middle = from.add(half);
			Matrix3f turn = new Matrix3f().rotationZYX(rotation.z, rotation.y, rotation.x);
			for (int i = 0; i < 8; i++) {
				Vector3f corner = turn.transform(new Vector3f((half.x + grow.x) * ((i & 1) == 0 ? -1 : 1), (half.y + grow.y) * ((i & 2) == 0 ? -1 : 1), (half.z + grow.z) * ((i & 4) == 0 ? -1 : 1))).add(middle);
				if (corner.y > 13f) continue; // what hangs lower than the belt
				back = Math.max(back, corner.z);
				front = Math.max(front, -corner.z);
				if (corner.y > 6f) side = Math.max(side, Math.abs(corner.x));
				if (Math.abs(corner.x) < 4f) top = Math.max(top, -corner.y);
			}
		}
		return new HarnessFit(back + 0.05f, front + 0.05f, Math.min(side, 5.5f) + 0.05f, Math.min(top, 1.5f));
	}

	private static Vector3f vector(JsonObject box, String key) {
		if (!box.has(key)) return new Vector3f();
		JsonArray all = box.getAsJsonArray(key);
		return new Vector3f(all.get(0).getAsFloat(), all.get(1).getAsFloat(), all.get(2).getAsFloat());
	}
}
