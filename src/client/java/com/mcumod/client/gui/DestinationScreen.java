package com.mcumod.client.gui;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.DestinationPayload;
import com.mcumod.core.portal.Destinations;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Realm;
import com.mcumod.core.portal.Realms;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * One's places. Click one to make it the destination of the next portal, or of the Bifrost, which also knows the realms; masters of the
 * coordinates skill can also type any position. Shows synced data, asks the server for every change.
 */
public class DestinationScreen extends Screen {

	private static final int WIDTH = 300;
	private static final int HEIGHT = 214;
	private static final int ROW = 14;
	private static final int ROWS = 8;
	private static final int AMBER = 0xFFFFB12E;

	private EditBox name;
	private final EditBox[] position = new EditBox[3];
	private List<Identifier> dimensions = List.of();
	private int dimension;
	private int scroll;

	public DestinationScreen() {
		super(Component.translatable("screen.mcu.destinations"));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(4, (height - HEIGHT) / 2);
	}

	private int listTop() {
		return top() + 22;
	}

	private Destinations destinations() {
		return minecraft.player == null ? Destinations.NONE
				: minecraft.player.getAttachedOrElse(McuAttachments.DESTINATIONS, Destinations.NONE);
	}

	/** Above the places, for whoever holds Stormbreaker or stands before Heimdall. */
	private List<Realm> realms() {
		return minecraft.player != null && (Bifrost.able(minecraft.player) || Bifrost.atGate(minecraft.player)) ? List.copyOf(Realms.all()) : List.of();
	}

	/** Between the realms and the places: where one's last portal was opened from. */
	private int lasts() {
		return destinations().last().isPresent() ? 1 : 0;
	}

	private int rows() {
		return realms().size() + lasts() + destinations().places().size();
	}

	/** Index of a row below the realms, as the server knows it. */
	private int index(int row) {
		int index = row - realms().size() - lasts();
		return index < 0 ? Destinations.LAST : index;
	}

	@Override
	protected void init() {
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		int y = listTop() + ROWS * ROW + 8;
		String typed = name == null ? "" : name.getValue();
		name = new EditBox(font, left() + 8, y, 166, 18, Component.translatable("screen.mcu.place_name"));
		name.setMaxLength(Destinations.MAX_NAME);
		name.setHint(Component.translatable("screen.mcu.place_name").withStyle(ChatFormatting.DARK_GRAY));
		name.setValue(typed);
		addRenderableWidget(name);
		addRenderableWidget(Button.builder(Component.translatable("screen.mcu.save_place"), b -> {
			send(DestinationPayload.save(name.getValue()));
			name.setValue("");
		}).bounds(left() + 180, y - 1, WIDTH - 188, 20).build());
		if (HeroPowers.rank(player, PortalPlaces.COORDINATES) == 0) return;

		dimensions = player.connection.levels().stream().filter(key -> !key.equals(MirrorDimension.KEY)).map(key -> key.identifier())
				.sorted(Comparator.comparing(id -> !id.equals(player.level().dimension().identifier()))).toList();
		BlockPos start = destinations().coordinates().map(PortalMark::place).map(GlobalPos::pos).orElse(player.blockPosition());
		int[] values = {start.getX(), start.getY(), start.getZ()};
		y += 40;
		for (int i = 0; i < 3; i++) {
			String kept = position[i] == null ? String.valueOf(values[i]) : position[i].getValue();
			position[i] = new EditBox(font, left() + 8 + i * 56, y, 52, 18, Component.literal("XYZ".substring(i, i + 1)));
			position[i].setMaxLength(9);
			position[i].setValue(kept);
			addRenderableWidget(position[i]);
		}
		addRenderableWidget(Button.builder(dimensionName(dimensions.get(dimension)), b -> {
			dimension = (dimension + 1) % dimensions.size();
			b.setMessage(dimensionName(dimensions.get(dimension)));
		}).bounds(left() + 178, y - 1, 68, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("screen.mcu.aim"), b -> aim())
				.bounds(left() + 250, y - 1, WIDTH - 258, 20).build());
	}

	private void aim() {
		int[] values = new int[3];
		for (int i = 0; i < 3; i++) {
			try {
				values[i] = Integer.parseInt(position[i].getValue().strip());
				position[i].setTextColor(0xFFE0E0E0);
			} catch (NumberFormatException e) {
				position[i].setTextColor(0xFFFF5555);
				return;
			}
		}
		send(DestinationPayload.aim(new BlockPos(values[0], values[1], values[2]), dimensions.get(dimension)));
	}

	private static Component dimensionName(Identifier id) {
		return Component.translatableWithFallback("dimension.mcu." + id.getNamespace() + "." + id.getPath(), id.getPath());
	}

	private int rowAt(double mx, double my) {
		if (mx < left() + 6 || mx >= left() + WIDTH - 6 || my < listTop() || my >= listTop() + ROWS * ROW) return -1;
		int row = (int) (my - listTop()) / ROW + scroll;
		return row < rows() ? row : -1;
	}

	private boolean onDelete(double mx) {
		return mx >= left() + WIDTH - 20;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		g.fill(left(), top(), left() + WIDTH, top() + HEIGHT, 0xE0121519);
		g.outline(left(), top(), WIDTH, HEIGHT, AMBER);
		g.centeredText(font, title, width / 2, top() + 8, AMBER);
		Destinations all = destinations();
		scroll = Math.clamp(scroll, 0, Math.max(0, rows() - ROWS));
		List<Realm> realms = realms();
		if (rows() == 0) {
			g.centeredText(font, Component.translatable("screen.mcu.no_place"), width / 2, listTop() + ROWS * ROW / 2 - 4, 0xFF8A8A8A);
		}
		int hovered = rowAt(mouseX, mouseY);
		for (int i = scroll; i < Math.min(rows(), scroll + ROWS); i++) {
			int y = listTop() + (i - scroll) * ROW;
			if (i < realms.size()) {
				Realm realm = realms.get(i);
				boolean chosen = all.realm().filter(realm.id()::equals).isPresent();
				if (chosen || i == hovered) g.fill(left() + 6, y, left() + WIDTH - 6, y + ROW - 1, chosen ? 0xFF1E2C4A : 0xFF20252A);
				g.text(font, Component.translatable(realm.name()), left() + 10, y + 3, chosen ? 0xFF9FE4FF : 0xFFC9D8FF);
				Component kind = Component.translatable("screen.mcu.realm");
				g.text(font, kind, left() + WIDTH - 26 - font.width(kind), y + 3, 0xFF8A9098);
				continue;
			}
			int index = index(i);
			boolean last = index == Destinations.LAST;
			PortalMark at = last ? all.last().orElseThrow() : all.places().get(index).at();
			String label = last ? Component.translatable("screen.mcu.last_portal").getString() : all.places().get(index).name();
			boolean chosen = index == all.chosen() && all.realm().isEmpty();
			if (chosen || i == hovered) g.fill(left() + 6, y, left() + WIDTH - 6, y + ROW - 1, chosen ? 0xFF3A2A12 : 0xFF20252A);
			g.text(font, font.plainSubstrByWidth(label, 116), left() + 10, y + 3, chosen ? AMBER : last ? 0xFFFFE3A0 : 0xFFE0E0E0);
			String where = where(player, at.place());
			g.text(font, where, left() + WIDTH - 26 - font.width(where), y + 3, 0xFF8A9098);
			g.text(font, "x", left() + WIDTH - 16, y + 3, i == hovered && onDelete(mouseX) ? 0xFFFF5555 : 0xFF6A6F75);
		}
		int y = listTop() + ROWS * ROW + 32;
		if (HeroPowers.rank(player, PortalPlaces.COORDINATES) == 0) {
			if (HeroPowers.has(player, MysticAbilities.PATH)) g.textWithWordWrap(font, Component.translatable("screen.mcu.coordinates_locked"), left() + 8, y + 2, WIDTH - 16, 0xFF6A6F75);
		} else {
			boolean aimed = all.chosen() == Destinations.COORDINATES && all.coordinates().isPresent() && all.realm().isEmpty();
			g.text(font, aimed ? Component.translatable("screen.mcu.aimed_at", where(player, all.coordinates().get().place()))
					: Component.translatable("screen.mcu.coordinates"), left() + 8, y + 4, aimed ? AMBER : 0xFFB0B0B0);
		}
		g.centeredText(font, Component.translatable(realms.isEmpty() ? "screen.mcu.destination_hint" : "screen.mcu.bifrost_hint"), width / 2, top() + HEIGHT - 11, 0xFF8A8A8A);
	}

	/** Distance when it means something, else the dimension. */
	private static String where(LocalPlayer player, GlobalPos at) {
		String pos = at.pos().getX() + " " + at.pos().getY() + " " + at.pos().getZ();
		if (!at.dimension().equals(player.level().dimension())) return pos + " (" + dimensionName(at.dimension().identifier()).getString() + ")";
		return pos + " (" + Math.round(Math.sqrt(player.blockPosition().distSqr(at.pos()))) + " m)";
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		int row = rowAt(event.x(), event.y());
		if (row < 0) return super.mouseClicked(event, doubled);
		List<Realm> realms = realms();
		if (row < realms.size()) send(DestinationPayload.realm(realms.get(row).id()));
		else send(DestinationPayload.onPlace(onDelete(event.x()) ? DestinationPayload.REMOVE : DestinationPayload.CHOOSE, index(row)));
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		scroll -= (int) Math.signum(dy);
		return true;
	}

	private static void send(DestinationPayload request) {
		ClientPlayNetworking.send(request);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
