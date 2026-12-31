package com.mcumod.phases.rival;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** What each rival leaves to whoever beat him: something to wear on the face, for the looks. Ids are frozen: {@code trophy_<rival>_helmet}. */
public final class Trophies {

	/** In the order of {@link RivalKind}. */
	public static final List<SuitDefinition> ALL = Arrays.stream(RivalKind.values())
			.map(kind -> new SuitDefinition("trophy_" + kind.id(), SuitEquipMode.MANUAL, EnumSet.of(SuitPiece.HELMET), Map.of())).toList();

	/** Which of them somebody wears in the hero equipment with nothing over it, by its place in {@link #ALL}; none when absent. Never saved. */
	public static final AttachmentType<Integer> WORN = AttachmentRegistry.create(McuMod.id("trophy"), b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	private Trophies() {
	}

	static void register() {
		for (SuitDefinition one : ALL) Phase1Items.suit(one, Phase1Items.material(one.id(), 20, new int[]{0, 0, 0, 2}, 0f, 0f, SoundEvents.ARMOR_EQUIP_LEATHER), Rarity.EPIC);
	}

	public static Item of(RivalKind kind) {
		return Phase1Items.piece(ALL.get(kind.ordinal()), SuitPiece.HELMET);
	}

	public static List<Item> items() {
		return Arrays.stream(RivalKind.values()).map(Trophies::of).toList();
	}

	static void wears(ServerPlayer player) {
		int worn = player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() ? which(Gear.get(player, GearSlot.FACE)) : -1;
		if (player.getAttachedOrElse(WORN, -1) == worn) return;
		if (worn < 0) player.removeAttached(WORN);
		else player.setAttached(WORN, worn);
	}

	private static int which(ItemStack stack) {
		if (stack.isEmpty()) return -1;
		for (RivalKind kind : RivalKind.values()) if (stack.is(of(kind))) return kind.ordinal();
		return -1;
	}
}
