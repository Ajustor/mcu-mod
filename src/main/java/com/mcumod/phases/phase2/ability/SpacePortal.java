package com.mcumod.phases.phase2.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.network.OpenDestinationsPayload;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.world.MirrorDimension;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The portals of the Space Stone, in blue smoke. They work like those of a sorcerer ({@link MysticAbilities.Portal}), for
 * whoever holds the Tesseract: no training, no mana, and no place is too far.
 */
public final class SpacePortal extends MysticAbilities.Portal {

	public static final AbilityId ID = AbilityId.mcu("space_portal");
	public static final AbilityId PLACES = AbilityId.mcu("space_places");

	public SpacePortal() {
		super(ID, null, new AbilityCost(ResourceType.STAMINA, 45f, 0f, 60));
	}

	@Override
	protected boolean canUse(Player player) {
		return InfinityStone.SPACE.inHand(player);
	}

	@Override
	protected float distanceCost(ServerPlayer player, ServerLevel level, com.mcumod.core.portal.PortalMark mark) {
		return 0f;
	}

	@Override
	protected boolean smoke() {
		return true;
	}

	/** Where they lead: the same list as a sorcerer's. */
	public static final class Places extends PlayerAbility {
		public Places() {
			super(PLACES, null, AbilityCost.free(5));
		}

		@Override
		protected boolean canUse(Player player) {
			return InfinityStone.SPACE.inHand(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (MirrorDimension.isMirror(level)) return false;
			PortalPlaces.of(player);
			ServerPlayNetworking.send(player, new OpenDestinationsPayload());
			return true;
		}
	}
}
