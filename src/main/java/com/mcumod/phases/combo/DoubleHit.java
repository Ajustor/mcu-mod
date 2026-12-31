package com.mcumod.phases.combo;

import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Stunned by the widow's bite: whatever a friend throws then goes to them by itself, and hits harder. */
public final class DoubleHit implements ComboEffect {

	private static final double RANGE = 28, ANGLE = Math.cos(Math.toRadians(60));
	private static final float HARDER = 1.75f;

	private final TeamCombo combo = new Relay("double_hit", Step.of(Way.HIT, AgentAbilities.BITE.toString()), Step.of(Way.CAST, SoldierAbilities.SHIELD_THROW.toString(), ThorAbilities.THROW.toString()), Link.NEAR, RANGE, Relay.WINDOW);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	/** Whoever holds a shield may not know how to throw it: the flawed serum teaches no such thing. */
	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		InteractionHand hand = ThrowableWeapon.hand(ally);
		return hand != null && ally.getItemInHand(hand).getItem() instanceof ThrowableWeapon weapon && new PlayerCaster(ally).isUnlocked(weapon.throwAbility());
	}

	/** Thrown their way, more or less, and nothing between. */
	@Override
	public boolean fits(Moment moment) {
		LivingEntity target = moment.marked();
		ServerPlayer thrower = moment.second();
		if (target == null || weapon(moment) == null || !Blows.canHit(moment.first(), thrower, target)) return false;
		Vec3 way = target.getBoundingBox().getCenter().subtract(thrower.getEyePosition());
		return way.length() <= RANGE && way.normalize().dot(thrower.getLookAngle()) >= ANGLE && thrower.hasLineOfSight(target);
	}

	private static ReturningWeapon weapon(Moment moment) {
		return moment.thrown().stream().filter(ReturningWeapon.class::isInstance).map(ReturningWeapon.class::cast).findFirst().orElse(null);
	}

	@Override
	public List<Entity> go(Moment moment) {
		ReturningWeapon weapon = weapon(moment);
		weapon.seek(moment.marked(), 1 + Blows.forThem(moment.marked(), HARDER - 1));
		return List.of(moment.marked(), weapon);
	}
}
