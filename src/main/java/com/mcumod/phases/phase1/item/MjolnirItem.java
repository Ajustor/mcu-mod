package com.mcumod.phases.phase1.item;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Mjolnir: heavy melee, sneak + right-click to throw. Its powers live in {@link ThorAbilities}. */
public class MjolnirItem extends Item implements ThrowableWeapon {

	public MjolnirItem(Properties properties) {
		super(properties);
	}

	@Override
	public AbilityId throwAbility() {
		return ThorAbilities.THROW;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		InteractionResult thrown = useThrow(player);
		return thrown != null ? thrown : InteractionResult.PASS;
	}
}
