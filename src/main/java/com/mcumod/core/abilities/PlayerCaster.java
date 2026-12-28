package com.mcumod.core.abilities;

import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Mastery;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;

/**
 * Read-only view of a player as a caster, valid on both sides: the HUD uses it to know what each key would do.
 * {@link ServerPlayerCaster} adds the writes.
 */
public class PlayerCaster implements AbilityCaster {

	private final Player player;

	public PlayerCaster(Player player) {
		this.player = player;
	}

	@Override
	public Object key() {
		return player.getUUID();
	}

	@Override
	public ResourcePool resources() {
		return player.getAttachedOrCreate(McuAttachments.RESOURCES);
	}

	@Override
	public void setResources(ResourcePool pool) {
		throw new UnsupportedOperationException("read-only caster");
	}

	@Override
	public CooldownTracker cooldowns() {
		return player.getAttachedOrCreate(McuAttachments.COOLDOWNS);
	}

	@Override
	public void setCooldowns(CooldownTracker cooldowns) {
		throw new UnsupportedOperationException("read-only caster");
	}

	@Override
	public long gameTime() {
		return player.level().getGameTime();
	}

	@Override
	public void emitCastEvent(AbilityId ability, ActionSlot slot) {
		throw new UnsupportedOperationException("read-only caster");
	}

	@Override
	public boolean isUnlocked(AbilityId ability) {
		SkillNode node = SkillTree.forAbility(ability);
		return node == null || HeroPowers.rank(player, node.id()) > 0;
	}

	@Override
	public AbilityCost adjustCost(Ability ability, AbilityCost cost) {
		String path = ability.path();
		if (path == null) return cost;
		float saving = Math.min(0.75f, HeroPowers.bonus(player, path, Passive.COST));
		float cooling = Math.min(0.75f, HeroPowers.bonus(player, path, Passive.HEAT));
		float haste = Mastery.haste(Math.min(0.75f, HeroPowers.bonus(player, path, Passive.COOLDOWN)), path, level(path));
		ArcReactor reactor = ArcReactor.of(player);
		float output = cost.resource() == ResourceType.ARC_ENERGY ? ArcReactor.worth(player) : 1f;
		float expense = ability instanceof PlayerAbility own ? own.expense(player) : 1f;
		return new AbilityCost(cost.resource(), cost.amount() * (1f - saving) * expense / output, cost.heat() * (1f - cooling) * (1f - reactor.cooling),
				Math.round(cost.cooldownTicks() * (1f - haste)));
	}

	@Override
	public float chargeSkipped(Ability ability) {
		return Math.max(Mastery.charge(ability.path(), level(ability.path())), ability instanceof PlayerAbility own ? own.skips(player) : 0f);
	}

	/** 0 without that path: one may hold a hammer without its power. */
	private int level(String path) {
		return path != null && HeroPowers.has(player, path) ? HeroPowers.progress(player).level(path) : 0;
	}

	/** Kept but ignored while the player no longer has the hero path: the key follows the equipment again meanwhile. */
	@Override
	public Optional<AbilityId> assigned(ActionSlot slot) {
		String id = HeroPowers.progress(player).assigned(slot);
		return id.isEmpty() ? Optional.empty() : Optional.of(AbilityId.parse(id)).filter(this::owned);
	}

	/** Stricter than {@link #isUnlocked}, which lets anyone use the innate skills of what they wear or hold. */
	private boolean owned(AbilityId ability) {
		SkillNode node = SkillTree.forAbility(ability);
		return node == null || HeroPowers.has(player, node.path()) && isUnlocked(ability);
	}

	@Override
	public <T> Optional<T> handle(Class<T> type) {
		return type.isInstance(player) ? Optional.of(type.cast(player)) : Optional.empty();
	}
}
