package com.mcumod.phases.phase2.item;

import com.mcumod.core.progression.HeroPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Using it opens a hero path. It is a tool of that path, so it is not consumed (sling ring, S.H.I.E.L.D. badge). */
public class PathItem extends Item {

	private final String path;

	public PathItem(Properties properties, String path) {
		super(properties);
		this.path = path;
	}

	public String path() {
		return path;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (HeroPowers.has(player, path) || HeroPowers.refuses(player, path)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer serverPlayer) HeroPowers.grantPath(serverPlayer, path);
		return InteractionResult.SUCCESS;
	}
}
