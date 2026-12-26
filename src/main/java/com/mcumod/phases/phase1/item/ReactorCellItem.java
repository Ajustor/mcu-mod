package com.mcumod.phases.phase1.item;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.ReactorCells;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Used, it goes into the reactor in one's chest for good ({@link ReactorCells}). */
public class ReactorCellItem extends Item {

	private final ReactorCells.Kind kind;

	public ReactorCellItem(Properties properties, ReactorCells.Kind kind) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (!HeroPowers.has(server, HeroProfile.IRON_MAN)) return refuse(server, "message.mcu.no_reactor");
		ReactorCells before = server.getAttachedOrElse(McuAttachments.REACTOR_CELLS, ReactorCells.NONE), after = before.with(kind);
		if (after == before) return refuse(server, "message.mcu.reactor_full");
		server.setAttached(McuAttachments.REACTOR_CELLS, after);
		server.getItemInHand(hand).consume(1, server);
		level.playSound(null, server.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, 1.7f);
		server.sendOverlayMessage(Component.translatable("message.mcu.reactor_cell", new ItemStack(this).getHoverName(), after.level(kind), ReactorCells.MOST));
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult refuse(ServerPlayer player, String why) {
		player.sendOverlayMessage(Component.translatable(why));
		return InteractionResult.FAIL;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.mcu.cell_" + kind.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.AQUA));
		lines.accept(Component.translatable("tooltip.mcu.cell_use", ReactorCells.MOST).withStyle(ChatFormatting.GRAY));
	}
}
