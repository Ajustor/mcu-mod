package com.mcumod.core.abilities;

import com.mcumod.core.McuCore;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Mastery;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.stark.StarkPower;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Read-only view of a player as a caster, valid on both sides: the HUD uses it to know what each key would do.
 * {@link ServerPlayerCaster} adds the writes.
 */
public class PlayerCaster implements AbilityCaster {

	/** A suit that closed on somebody it does not belong to: its battery stands in for their own energy, and nothing they do in it is theirs to keep. */
	public interface Lent {

		boolean is(Player player);

		/** What is left in it, 0 to 1. */
		float ratio(Player player);

		/** @param share of all it can hold */
		void spend(ServerPlayer player, float share);
	}

	public static Lent lent = new Lent() {
		@Override
		public boolean is(Player player) {
			return false;
		}

		@Override
		public float ratio(Player player) {
			return 0;
		}

		@Override
		public void spend(ServerPlayer player, float share) {
		}
	};

	/** Points of energy a full suit holds, for as many of the first reactor. */
	private static final float LENT_WORTH = StarkPower.SUIT_CAPACITY / (float) StarkPower.SUIT_WARD_ENERGY / ResourceType.ARC_ENERGY.max();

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
		return resources(player);
	}

	/** What that player can spend: their own, or the battery of the suit they were lent. */
	public static ResourcePool resources(Player player) {
		ResourcePool own = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		return lent.is(player) ? own.setEnabled(ResourceType.ARC_ENERGY, true).with(ResourceType.ARC_ENERGY, lent.ratio(player) * ResourceType.ARC_ENERGY.max()) : own;
	}

	/** How many points of the first reactor one of theirs is worth. */
	public static float worth(Player player) {
		if (!lent.is(player)) return ArcReactor.worth(player);
		ArcReactor suit = ArcReactor.inSuit(player);
		return suit == null ? LENT_WORTH : LENT_WORTH * suit.output;
	}

	/** Heat they are spared. In a suit they were lent, by its reactor alone. */
	public static float cooling(Player player) {
		if (!lent.is(player)) return ArcReactor.of(player).cooling;
		ArcReactor suit = ArcReactor.inSuit(player);
		return suit == null ? 0 : suit.cooling;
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
		return node == null || HeroPowers.rank(player, node.id()) > 0 || HeroProfile.IRON_MAN.equals(node.path()) && node.branch() == null && (lent.is(player) || HeroPowers.isGiven(player)); // whatever that suit can do, not what its owner chose to become
	}

	@Override
	public AbilityCost adjustCost(Ability ability, AbilityCost cost) {
		String path = ability.path();
		if (path == null) return cost;
		float saving = Math.min(0.75f, HeroPowers.bonus(player, path, Passive.COST));
		float cooling = Math.min(0.75f, HeroPowers.bonus(player, path, Passive.HEAT));
		float haste = Mastery.haste(Math.min(0.75f, HeroPowers.bonus(player, path, Passive.COOLDOWN)), path, level(path));
		float cooled = cooling(player);
		float output = cost.resource() == ResourceType.ARC_ENERGY ? worth(player) : 1f;
		float expense = ability instanceof PlayerAbility own ? own.expense(player) : 1f;
		return new AbilityCost(cost.resource(), cost.amount() * (1f - saving) * expense / output, cost.heat() * (1f - cooling) * (1f - cooled),
				Math.round(cost.cooldownTicks() * (1f - haste) * (HeroPath.isBody(path) ? SyntheticBody.slowness(player) : 1f)));
	}

	@Override
	public float chargeSkipped(Ability ability) {
		return Math.max(Mastery.charge(ability.path(), level(ability.path())), ability instanceof PlayerAbility own ? own.skips(player) : 0f);
	}

	/** 0 without that path: one may hold a hammer without its power. */
	private int level(String path) {
		return path != null && HeroPowers.has(player, path) ? HeroPowers.progress(player).level(path) : 0;
	}

	@Override
	public boolean isCrouching() {
		return player.isShiftKeyDown();
	}

	/** Kept but ignored while the player no longer has the hero path: the key follows the equipment again meanwhile. */
	@Override
	public Optional<AbilityId> assigned(ActionSlot slot) {
		String id = HeroPowers.progress(player).assigned(slot);
		if (id.isEmpty()) return Optional.empty();
		// The keys of that suit, not their own; but what it has besides, somebody has to choose.
		if (lent.is(player)) return Optional.of(AbilityId.parse(id)).filter(McuCore.INPUT_ROUTER.offers(this, ActionSlot.reserve())::contains);
		return Optional.of(AbilityId.parse(id)).filter(this::owned);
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
