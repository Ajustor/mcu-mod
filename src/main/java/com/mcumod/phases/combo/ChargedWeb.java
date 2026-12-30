package com.mcumod.phases.combo;

import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.Deed.Way;
import com.mcumod.core.combo.Relay;
import com.mcumod.core.combo.Relay.Link;
import com.mcumod.core.combo.Relay.Step;
import com.mcumod.core.combo.TeamCombo;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase3.ability.SpiderTactics;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Spider-Man wraps several of them, then the lightning of Thor, or his hammer spun first, comes down on one: the threads take it to all the others. */
public final class ChargedWeb implements ComboEffect {

	/** Blocks from where it comes down to somebody in a web. */
	private static final double NEAR = 3.5;
	/** And from that one to the others. */
	public static final double REACH = 10;
	/** They may have been dragged about since they were caught. */
	private static final double DRAGGED = 24;
	private static final float DAMAGE = 5;
	private static final int STUNS = 30;
	/** Share of a full spin from which the hammer holds enough of a storm. */
	public static final float SPUN = 0.5f;

	/** @param prey whom it was after, for when it is over */
	private record Numb(long until, LivingEntity prey) {
	}

	/** The web alone lets them strike and shoot. */
	private final Map<LivingEntity, Numb> numb = new HashMap<>();
	private final TeamCombo combo = new Relay("charged_web", Step.of(Way.BINDS, TeamCombos.WEB), Step.of(Way.LANDS, TeamCombos.LIGHTNING, TeamCombos.HAMMER), Link.NEAR, DRAGGED, Relay.WINDOW);

	@Override
	public TeamCombo combo() {
		return combo;
	}

	/** With nobody else in a web, there is nowhere for it to run. */
	@Override
	public boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed) {
		return ThorAbilities.wields(ally) && first.level().getEntity((UUID) deed.whom()) instanceof LivingEntity caught && !others(first, ally, caught).isEmpty();
	}

	/** The hammer comes down there, on somebody or not. Asked before it hurts them. */
	public static void struck(ThrownMjolnir hammer, Vec3 at) {
		if (hammer.spun() >= SPUN && hammer.getOwner() instanceof ServerPlayer thor) TeamCombos.tell(thor, Way.LANDS, TeamCombos.HAMMER, null, at, hammer);
	}

	private static List<LivingEntity> others(ServerPlayer spider, ServerPlayer thor, LivingEntity caught) {
		Vec3 from = caught.getBoundingBox().getCenter();
		return Blows.foes(spider, thor, from, REACH).stream()
				.filter(e -> e != caught && SpiderTactics.webbed(e) && !EnergyDomes.shelters(e.level(), from, e.getBoundingBox().getCenter())).toList();
	}

	@Override
	public boolean fits(Moment moment) {
		LivingEntity caught = moment.marked();
		Vec3 at = new Vec3(moment.done().x(), moment.done().y(), moment.done().z());
		return caught != null && SpiderTactics.webbed(caught) && Blows.canHit(moment.first(), moment.second(), caught) && Blows.distance(caught, at) <= NEAR
				&& !others(moment.first(), moment.second(), caught).isEmpty();
	}

	/** From one to the nearest, and on. */
	@Override
	public List<LivingEntity> go(Moment moment) {
		ServerPlayer spider = moment.first(), thor = moment.second();
		List<LivingEntity> chain = new ArrayList<>(List.of(moment.marked())), left = new ArrayList<>(others(spider, thor, moment.marked()));
		while (!left.isEmpty()) {
			LivingEntity last = chain.getLast(), next = left.stream().min(Comparator.comparingDouble(last::distanceToSqr)).orElseThrow();
			left.remove(next);
			chain.add(next);
		}
		float damage = HeroPowers.damage(thor, ThorAbilities.PATH, DAMAGE);
		for (LivingEntity e : chain.subList(1, chain.size())) {
			Blows.strike(thor, spider, e, damage);
			if (!e.isAlive() || Blows.isFirm(e)) continue;
			Blows.stun(e, STUNS);
			numb.put(e, new Numb(e.level().getGameTime() + STUNS, e instanceof Mob mob ? mob.getTarget() : null));
			hold(e);
		}
		return chain;
	}

	private static void hold(LivingEntity e) {
		e.stopUsingItem();
		if (e instanceof Mob mob) mob.setTarget(null);
	}

	@Override
	public void tick(MinecraftServer server) {
		numb.entrySet().removeIf(one -> {
			LivingEntity e = one.getKey(), prey = one.getValue().prey();
			if (!e.isAlive() || e.isRemoved()) return true;
			if (e.level().getGameTime() < one.getValue().until()) {
				hold(e);
				return false;
			}
			if (prey != null && prey.isAlive() && prey.level() == e.level() && e instanceof Mob mob && mob.getTarget() == null && mob.canAttack(prey)) mob.setTarget(prey);
			return true;
		});
	}

	@Override
	public void clear() {
		numb.clear();
	}
}
