package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.item.Phase2Items;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The Infinity Stones: bare they burn whoever carries them, in what was made to hold them they only cost when used. */
public enum InfinityStone {

	SPACE(0x3A86FF, () -> Phase2Items.SPACE_STONE, () -> List.of(Phase1Blocks.TESSERACT_ITEM, Phase2Items.SPACE_VESSEL)),
	MIND(0xFFD23F, () -> Phase2Items.MIND_STONE, () -> List.of(Phase2Items.LOKI_SCEPTER)),
	REALITY(0xE0243C, () -> Phase2Items.REALITY_STONE, () -> List.of(Phase2Items.AETHER_VESSEL)),
	POWER(0xA64DFF, () -> Phase2Items.POWER_STONE, () -> List.of(Phase2Items.POWER_ORB)),
	/** The Eye asks for a sorcerer: it has its own spell. */
	TIME(0x38E8B0, () -> Phase2Items.TIME_STONE, List::of),
	SOUL(0xFF8A1F, () -> Phase2Items.SOUL_STONE, () -> List.of(Phase2Items.SOUL_VESSEL));

	public final int color;
	private final Supplier<Item> bare;
	private final Supplier<List<Item>> held;

	InfinityStone(int color, Supplier<Item> bare, Supplier<List<Item>> held) {
		this.color = color;
		this.bare = bare;
		this.held = held;
	}

	public Item bare() {
		return bare.get();
	}

	/** Bare, from that universe. */
	public ItemStack bare(int universe) {
		return StoneOrigin.mark(new ItemStack(bare()), universe);
	}

	/** Its name, in its colour. */
	public Component title() {
		return new ItemStack(bare()).getHoverName().copy().withStyle(style -> style.withColor(color));
	}

	/** In either hand: bare, in something that lets its power out, or on the gauntlet. */
	public boolean inHand(Player player) {
		return is(player.getMainHandItem()) || is(player.getOffhandItem()) || InfinityGauntletItem.wears(player, this);
	}

	private boolean is(ItemStack stack) {
		return stack.is(bare()) || held.get().stream().anyMatch(stack::is);
	}

	/** Bare, or in whatever was made for it, the Eye too. */
	boolean isIn(ItemStack stack) {
		return is(stack) || this == TIME && stack.is(Phase2Items.EYE_OF_AGAMOTTO);
	}

	public static boolean carriesBare(Player player) {
		return player.getInventory().contains(stack -> {
			for (InfinityStone stone : values()) if (stack.is(stone.bare())) return true;
			return false;
		});
	}
}
