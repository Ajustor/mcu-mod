package com.mcumod.client.hud;

import net.minecraft.client.Minecraft;
import com.mcumod.phases.stark.ward.Gifts;
import com.mcumod.assistant.Suits;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.SuitChoice;
import com.mcumod.phases.phase2.ability.SuitChoice.Act;
import com.mcumod.phases.phase2.ability.SuitChoice.Entry;
import com.mcumod.phases.stark.ward.Lent;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The suits one may call, on the {@link Wheel}, while the key of the call is held: letting go of it over one of them calls it. */
public final class SuitWheel implements Wheel.Content {

	private static final SuitWheel HERE = new SuitWheel();

	private static SuitChoice.View view;

	private SuitWheel() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SuitChoice.View.TYPE, (payload, context) -> view = payload);
	}

	/** Only for whoever wears nothing yet: the key takes a suit off as soon as it goes down. */
	public static boolean isFor(Player player) {
		return !player.isShiftKeyDown() && Suits.worn(player) == null && !Lent.wears(player);
	}

	public static void press(ActionSlot key) {
		Wheel.press(key, HERE);
	}

	/** For the scenes: what is in it, null before that is known. */
	public static SuitChoice.View view() {
		return view;
	}

	@Override
	public void ask() {
		ClientPlayNetworking.send(new SuitChoice.Wish(Act.LOOK, ""));
	}

	@Override
	public void closed() {
		view = null;
	}

	@Override
	public int count() {
		return view == null ? 0 : view.suits().size();
	}

	@Override
	public void pick(int at) {
		ClientPlayNetworking.send(new SuitChoice.Wish(Act.CALL, view.suits().get(at).suit()));
	}

	/** The left button offers the one pointed at to whoever one looks at. The right button makes the one pointed at the favourite; in the middle, it says what happens when that one cannot come. */
	@Override
	public void click(int button, int at) {
		if (button == InputConstants.MOUSE_BUTTON_LEFT && view != null && at >= 0 && Gifts.facing(Minecraft.getInstance().player) != null) {
			ClientPlayNetworking.send(new SuitChoice.Wish(Act.GIVE, view.suits().get(at).suit()));
			Wheel.dismiss();
			return;
		}
		if (button != InputConstants.MOUSE_BUTTON_RIGHT || view == null) return;
		ClientPlayNetworking.send(at >= 0 ? new SuitChoice.Wish(Act.FAVOURITE, view.suits().get(at).suit()) : new SuitChoice.Wish(Act.OR_FIRST, ""));
	}

	@Override
	public void draw(GuiGraphicsExtractor g, Font font, LocalPlayer player, int cx, int cy, int at) {
		List<Entry> suits = view == null ? List.of() : view.suits();
		if (suits.isEmpty()) {
			if (view != null) Wheel.lines(g, font, Component.translatable("screen.mcu.suit_wheel.none"), cx, cy - 4, Wheel.INNER * 2 - 8, Sheet.INK);
			return;
		}
		for (int i = 0; i < suits.size(); i++) {
			Entry entry = suits.get(i);
			int ix = cx + Wheel.across(i, suits.size()), iy = cy + Wheel.down(i, suits.size());
			SuitDefinition suit = Suits.byId(entry.suit());
			if (suit != null) g.item(new ItemStack(Phase1Items.piece(suit, SuitPiece.HELMET)), ix - 8, iy - 14);
			boolean favourite = entry.suit().equals(view.favourite());
			g.centeredText(font, name(entry), ix, iy + 4, !entry.comes() ? Sheet.REFUSED : i == at ? Sheet.WHITE : Sheet.INK);
			if (favourite) g.text(font, "★", ix + 9, iy - 14, Wheel.GOLD);
		}
		if (at >= 0) {
			Entry entry = suits.get(at);
			if (entry.charge() >= 0) {
				g.centeredText(font, entry.charge() + " %", cx, cy - 4, entry.comes() ? Wheel.GOLD : Sheet.REFUSED);
			}
			if (!entry.comes()) Wheel.above(g, font, entry.why(), cx, cy, Sheet.REFUSED);
			else if (Gifts.facing(player) instanceof Player to) Wheel.above(g, font, Component.translatable("screen.mcu.suit_wheel.give", to.getDisplayName()), cx, cy, Wheel.GOLD);
			else Wheel.above(g, font, Component.translatable("screen.mcu.suit_wheel.favourite"), cx, cy, Sheet.INK);
		} else {
			boolean chosen = !view.favourite().isEmpty();
			Wheel.above(g, font, Component.translatable("screen.mcu.suit_wheel." + (!chosen ? "pick" : view.orFirst() ? "or_first" : "only"), Suits.name(view.favourite())), cx, cy, Sheet.INK);
		}
	}

	private static String name(Entry entry) {
		return Suits.name(entry.suit()).getString().replace("Mark ", "");
	}
}
