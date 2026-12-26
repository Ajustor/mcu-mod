package com.mcumod.phases.phase3.space;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A bottle of oxygen. Used, it is plugged into the space suit or the mask one wears. */
public class OxygenTankItem extends Item {

	private static final int BLUE = 0x7FD8FF;

	public OxygenTankItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		return Oxygen.plugIntoWorn(server, player.getItemInHand(hand)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round((float) MAX_BAR_WIDTH * stack.getOrDefault(Oxygen.LEFT, 0) / Oxygen.FULL);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return BLUE;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.mcu.oxygen", Math.round(100f * stack.getOrDefault(Oxygen.LEFT, 0) / Oxygen.FULL)).withStyle(ChatFormatting.AQUA));
		lines.accept(Component.translatable("tooltip.mcu.oxygen_tank").withStyle(ChatFormatting.GRAY));
	}
}
