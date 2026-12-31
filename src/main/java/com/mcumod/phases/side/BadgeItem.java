package com.mcumod.phases.side;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.item.PathItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The badge of S.H.I.E.L.D.: once it has nothing left to teach, those who sneak hand it back. */
public class BadgeItem extends PathItem {

	public BadgeItem(Properties properties, String path) {
		super(properties, path);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		boolean known = HeroPowers.has(player, path()) || HeroPowers.refuses(player, path());
		if (!known || !player.isShiftKeyDown() || Sides.side(player) != Side.SHIELD) return super.use(level, player, hand);
		if (player instanceof ServerPlayer one) Vows.leave(one);
		return InteractionResult.SUCCESS;
	}
}
