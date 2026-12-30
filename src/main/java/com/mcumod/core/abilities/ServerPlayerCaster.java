package com.mcumod.core.abilities;

import com.mcumod.core.McuCore;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.CastEventPayload;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase3.ability.NanoMatter;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** {@link AbilityCaster} backed by a server player and its attachments. */
public final class ServerPlayerCaster extends PlayerCaster {

	private final ServerPlayer player;

	public ServerPlayerCaster(ServerPlayer player) {
		super(player);
		this.player = player;
	}

	@Override
	public void setResources(ResourcePool pool) {
		if (lent.is(player)) { // the suit pays, their own energy stays as it is
			lent.spend(player, resources().ratio(ResourceType.ARC_ENERGY) - pool.ratio(ResourceType.ARC_ENERGY));
			ResourcePool own = player.getAttachedOrCreate(McuAttachments.RESOURCES);
			pool = pool.with(ResourceType.ARC_ENERGY, own.get(ResourceType.ARC_ENERGY)).setEnabled(ResourceType.ARC_ENERGY, own.isEnabled(ResourceType.ARC_ENERGY));
		}
		player.setAttached(McuAttachments.RESOURCES, pool);
	}

	@Override
	public void setCooldowns(CooldownTracker cooldowns) {
		player.setAttached(McuAttachments.COOLDOWNS, cooldowns);
	}

	@Override
	public void emitCastEvent(AbilityId ability, ActionSlot slot) {
		NanoMatter.used(player, ability);
		CastEventPayload payload = new CastEventPayload(player.getId(), ability.toString(), slot.ordinal());
		ServerPlayNetworking.send(player, payload);
		for (ServerPlayer other : PlayerLookup.tracking(player)) {
			if (other != player) ServerPlayNetworking.send(other, payload);
		}
	}

	@Override
	public void channelChanged(AbilityId ability, int ahead) {
		int form = ability != null && McuCore.ABILITIES.get(ability).orElse(null) instanceof PlayerAbility own ? own.form(player) : 0;
		player.setAttached(McuAttachments.CHANNEL,
				ability == null ? ChannelState.NONE : new ChannelState(ability.toString(), gameTime() - ahead, form));
	}

	@Override
	public boolean perform(Ability ability, boolean counts, BooleanSupplier act) {
		return TeamCombos.during(player, ability.id(), counts, act);
	}

	@Override
	public void onCast(Ability ability) {
		HeroExperience.used(player, ability.path());
		HeroPowers.addXp(player, ability.path(), 1);
		McuCore.COMBOS.cast(key(), ability.id(), gameTime(), ability instanceof PlayerAbility own ? own.patience(player) : 0).ifPresent(result ->
				McuCore.PIPELINE.triggerCombo(result, this));
	}
}
