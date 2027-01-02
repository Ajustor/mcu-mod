package com.mcumod.client.hud;

import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.StonePickPayload;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The six stones on the {@link Wheel}, always at the same place: letting go of the key over one that is set makes it the one in use, and sets
 * one that is only carried. With all
 * six, a click in the middle snaps the fingers; merely passing there, or letting go, does nothing.
 */
public final class StoneWheel implements Wheel.Content {

	private static final StoneWheel HERE = new StoneWheel();

	/** After the stones, for the Hexarch: Vision again. */
	private static final int VISION = GauntletStones.STONES;

	private static boolean isHexarch(Player player) {
		return player != null && Infinite.is(player) && Infinite.uses(player);
	}

	private StoneWheel() {
	}

	public static void press(ActionSlot key) {
		Wheel.press(key, HERE);
	}

	/** Their fingers are pressed: the same key opens them again. */
	public static boolean isSnapping(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(GauntletAbilities.SNAP.toString());
	}

	public static void stopSnapping() {
		ClientPlayNetworking.send(new StonePickPayload(StonePickPayload.OPEN_FINGERS));
	}

	private static GauntletStones stones(Player player) {
		ItemStack worn = player == null ? ItemStack.EMPTY : InfinityGauntletItem.worn(player);
		return worn.isEmpty() ? GauntletStones.EMPTY : InfinityGauntletItem.stones(worn);
	}

	/** It is about them, and may be set from here. */
	private static boolean carries(Player player, int stone) {
		return !NanoGauntlet.carried(player, InfinityStone.values()[stone]).isEmpty();
	}

	@Override
	public int count() {
		return isHexarch(Minecraft.getInstance().player) ? VISION + 1 : VISION;
	}

	@Override
	public void pick(int at) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (at == VISION) ClientPlayNetworking.send(new StonePickPayload(StonePickPayload.BODY));
		else if (stones(player).has(at) || carries(player, at)) ClientPlayNetworking.send(new StonePickPayload(at));
	}

	@Override
	public void click(int button, int at) {
		if (button != InputConstants.MOUSE_BUTTON_LEFT || at >= 0 || !stones(Minecraft.getInstance().player).isComplete()) return;
		ClientPlayNetworking.send(new StonePickPayload(StonePickPayload.SNAP));
		Wheel.dismiss();
	}

	@Override
	public void draw(GuiGraphicsExtractor g, Font font, LocalPlayer player, int cx, int cy, int at) {
		GauntletStones stones = stones(player);
		int count = count();
		if (count > VISION) g.item(new ItemStack(Phase2Items.VIBRANIUM_BODY), cx + Wheel.across(VISION, count) - 8, cy + Wheel.down(VISION, count) - 8);
		for (InfinityStone stone : InfinityStone.values()) {
			int i = stone.ordinal(), ix = cx + Wheel.across(i, count), iy = cy + Wheel.down(i, count), colour = 0xFF000000 | stone.color;
			boolean set = stones.has(i), carried = !set && carries(player, i);
			if (carried) Sheet.well(g, ix - 10, iy - 10, 20, Wheel.GOLD, colour);
			if (set || carried) g.item(new ItemStack(stone.bare()), ix - 8, iy - 8);
			else Sheet.well(g, ix - 6, iy - 6, 12, Sheet.EDGE, Sheet.EDGE);
			if (set && i == stones.selected()) g.fill(ix - 8, iy + 10, ix + 8, iy + 12, colour);
		}
		if (at == VISION) {
			Wheel.above(g, font, Component.translatable("screen.mcu.stone_wheel.vision"), cx, cy, Sheet.INK);
		} else if (at >= 0) {
			InfinityStone stone = InfinityStone.values()[at];
			boolean set = stones.has(at), carried = !set && carries(player, at);
			Wheel.above(g, font, set ? stone.title() : Component.translatable("screen.mcu.stone_wheel." + (carried ? "set" : "missing"), stone.title()), cx, cy, set || carried ? 0xFF000000 | stone.color : Sheet.REFUSED);
		} else if (stones.isComplete()) {
			Wheel.lines(g, font, Component.translatable("screen.mcu.stone_wheel.snap"), cx, cy - 18, Wheel.INNER * 2 - 10, Wheel.GOLD);
		} else {
			Wheel.above(g, font, Component.translatable("screen.mcu.stone_wheel.pick"), cx, cy, Sheet.INK);
		}
	}
}
