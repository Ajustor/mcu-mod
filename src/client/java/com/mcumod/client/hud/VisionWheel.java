package com.mcumod.client.hud;

import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.StonePickPayload;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import com.mcumod.phases.phase2.synth.VisionStone;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The {@link Wheel} of Vision: what he does by himself at the top, then the six stones. Letting go over one he only carries takes it in. */
public final class VisionWheel implements Wheel.Content {

	private static final VisionWheel HERE = new VisionWheel();
	/** Where his body is; the stones follow in their order. */
	private static final int BODY = 0, COUNT = GauntletStones.STONES + 1;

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
		ClientPlayNetworking.send(new StonePickPayload(at == BODY ? StonePickPayload.BODY : at - 1));
	}

	@Override
	public void click(int button, int at) {
		if (button != InputConstants.MOUSE_BUTTON_LEFT || at >= 0 || !Infinite.stones(Minecraft.getInstance().player).isComplete()) return;
		ClientPlayNetworking.send(new StonePickPayload(StonePickPayload.SNAP));
		Wheel.dismiss();
	}

	@Override
	public void draw(GuiGraphicsExtractor g, Font font, LocalPlayer player, int cx, int cy, int at) {
		GauntletStones stones = Infinite.stones(player);
		boolean using = VisionStone.isInUse(player);
		Component said = Component.translatable("screen.mcu.vision_wheel.pick");
		int colour = Sheet.INK;
		for (int i = 0; i < COUNT; i++) {
			int ix = cx + Wheel.across(i, COUNT), iy = cy + Wheel.down(i, COUNT);
			if (i == BODY) {
				g.item(new ItemStack(Phase2Items.VIBRANIUM_BODY), ix - 8, iy - 8);
				if (!using) g.fill(ix - 8, iy + 10, ix + 8, iy + 12, Sheet.INK);
				if (at == i) said = Component.translatable("screen.mcu.vision_wheel.body");
				continue;
			}
			InfinityStone stone = InfinityStone.values()[i - 1];
			int own = 0xFF000000 | stone.color;
			boolean set = stones.has(stone.ordinal()), carried = !set && !NanoGauntlet.carried(player, stone).isEmpty();
			if (carried) Sheet.well(g, ix - 10, iy - 10, 20, Wheel.GOLD, own);
			if (set || carried) g.item(new ItemStack(stone.bare()), ix - 8, iy - 8);
			else Sheet.well(g, ix - 6, iy - 6, 12, Sheet.EDGE, Sheet.EDGE);
			if (using && set && stone.ordinal() == stones.selected()) g.fill(ix - 8, iy + 10, ix + 8, iy + 12, own);
			if (at != i) continue;
			said = set ? stone.title() : Component.translatable("screen.mcu.stone_wheel." + (carried ? "set" : "missing"), stone.title());
			colour = set || carried ? own : Sheet.REFUSED;
		}
		if (at < 0 && stones.isComplete()) Wheel.lines(g, font, Component.translatable("screen.mcu.stone_wheel.snap"), cx, cy - 18, Wheel.INNER * 2 - 10, Wheel.GOLD);
		else Wheel.above(g, font, said, cx, cy, colour);
	}
}
