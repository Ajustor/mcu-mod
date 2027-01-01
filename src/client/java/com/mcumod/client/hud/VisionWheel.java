package com.mcumod.client.hud;

import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.StonePickPayload;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.VisionStone;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The {@link Wheel} of Vision: what he does by himself above, the Mind below, grey as long as it is not on his forehead. */
public final class VisionWheel implements Wheel.Content {

	private static final VisionWheel HERE = new VisionWheel();
	private static final int COUNT = 2, MIND = 1;

	private VisionWheel() {
	}

	public static void press(ActionSlot key) {
		Wheel.press(key, HERE);
	}

	@Override
	public int count() {
		return COUNT;
	}

	@Override
	public void pick(int at) {
		ClientPlayNetworking.send(new StonePickPayload(at == MIND ? InfinityStone.MIND.ordinal() : StonePickPayload.BODY));
	}

	@Override
	public void click(int button, int at) {
	}

	@Override
	public void draw(GuiGraphicsExtractor g, Font font, LocalPlayer player, int cx, int cy, int at) {
		boolean has = VisionStone.has(player), mind = VisionStone.isInUse(player);
		for (int i = 0; i < COUNT; i++) {
			int ix = cx + Wheel.across(i, COUNT), iy = cy + Wheel.down(i, COUNT), colour = i == MIND ? 0xFF000000 | InfinityStone.MIND.color : Sheet.INK;
			if (i == MIND && !has) Sheet.well(g, ix - 6, iy - 6, 12, Sheet.EDGE, Sheet.EDGE);
			else g.item(new ItemStack(i == MIND ? Phase2Items.MIND_STONE : Phase2Items.VIBRANIUM_BODY), ix - 8, iy - 8);
			if (mind == (i == MIND)) g.fill(ix - 8, iy + 10, ix + 8, iy + 12, colour);
		}
		Component said = at < 0 ? Component.translatable("screen.mcu.vision_wheel.pick") : at != MIND ? Component.translatable("screen.mcu.vision_wheel.body")
				: has ? InfinityStone.MIND.title() : Component.translatable("message.mcu.vision_stoneless");
		Wheel.above(g, font, said, cx, cy, at == MIND && !has ? Sheet.REFUSED : Sheet.INK);
	}
}
