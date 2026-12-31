package com.mcumod.phases.phase3.ability;

import com.mcumod.core.Leaving;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.combat.FastMoves;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase3.entity.WebTrap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** The two ways of Spider-Man: the acrobat, or the weaver. */
public final class SpiderTactics {

	/** The first skill of each way has its name. The rest are passives of theirs. */
	public static final String ACROBAT = "spider_acrobat", WEAVER = "spider_weaver";
	public static final AbilityId KICK = AbilityId.mcu("swing_kick");
	public static final AbilityId TRAP = AbilityId.mcu("web_trap");
	public static final String NIMBLE = "nimble_dodge", KEEN = "keen_sense", MORE = "more_webs", TANGLED = "dragged_along";

	/** Blocks a tick: from a run, which adds nothing, to the best of a swing. */
	private static final double RUN = 0.3, FULL_SPEED = 1.3;
	private static final float FASTER_BLOWS = 0.5f, SHORTER_WEBS = 0.7f, CAUGHT = 1.2f, DEARER_DODGE = 1.3f, CHEAPER_DODGE = 0.1f;
	/** Slower than that, letting go is only letting go. */
	public static final double KICK_SPEED = 0.55;
	/** What letting go adds, where one looks and upwards. */
	public static final double THROWS = 0.22, LIFTS = 0.28;
	private static final double LEAPS = WebSwing.FASTEST + Math.hypot(THROWS, LIFTS);
	/** The server sees him a little slower than his own game does, and must not refuse a kick that game has begun. */
	private static final double LAG = 0.8;
	/** What the air leaves him of his speed each tick once he let go: see SpiderMotion. */
	private static final double COASTS = 0.985, COASTS_UP = 0.99, GRAVITY = 0.08;
	private static final double KICK_AIM = 14, KICK_WIDE = Math.cos(Math.toRadians(35)), NEIGHBOURS = 5;
	private static final int KICK_TICKS = 40;
	/** What is left of the pace of a shot, and how near it has to come. */
	private static final double SLOW = 0.25, SLOWED_FROM = 9, GRAZES = 1.6;

	private record Kick(int since, double speed) {
	}

	/** @param pace what it flew at, and will again */
	private record Slowed(ServerPlayer by, Vec3 pace) {
	}

	private record Web(ServerPlayer by, long until) {
	}

	private static final Map<ServerPlayer, Kick> KICKING = new WeakHashMap<>();
	/** Whether they touched the ground at their last step on a web. */
	private static final Map<ServerPlayer, Boolean> DOWN = new WeakHashMap<>();
	/** When they let go of a web, for as long as it carries them. */
	private static final Map<ServerPlayer, Integer> THROWN = new WeakHashMap<>();
	private static final Map<Projectile, Slowed> SLOWED = new WeakHashMap<>();
	private static final Map<LivingEntity, Web> WOVEN = new WeakHashMap<>();

	private SpiderTactics() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new SwingKick());
		registry.register(new Trap());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(KICKING.keySet())) kick(player, false);
			for (Projectile shot : List.copyOf(SLOWED.keySet())) hold(shot);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) if (slows(player)) watch(player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> WebTrap.forsaken(player, from));
		FastMoves.register(SpiderTactics::pace);
		Leaving.listen(player -> WebTrap.forsaken(player, player.level()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			KICKING.clear();
			DOWN.clear();
			THROWN.clear();
			SLOWED.clear();
			WOVEN.clear();
		});
	}

	// ------------------------------------------------------------------------------------------------ what each way is worth

	/** What a blow of an acrobat is worth at the pace he goes, and any blow to somebody a weaver has wrapped. */
	public static float blow(LivingEntity victim, DamageSource source, float damage) {
		if (source.getEntity() == null) return damage;
		if (source.getEntity() instanceof ServerPlayer player && player != victim && HeroPowers.rank(player, ACROBAT) > 0) damage *= atSpeed(player.getKnownMovement().length());
		Web web = WOVEN.get(victim);
		if (web != null && web.until() > victim.level().getGameTime() && victim.hasAttached(McuAttachments.WEBBED) && victim != source.getEntity()) damage *= CAUGHT;
		return damage;
	}

	/** @param speed blocks a tick */
	static float atSpeed(double speed) {
		return 1 + FASTER_BLOWS * (float) Mth.clamp((speed - RUN) / (FULL_SPEED - RUN), 0, 1);
	}

	/** How long a web of that player holds. */
	static int holds(ServerPlayer player, int ticks) {
		return HeroPowers.rank(player, ACROBAT) > 0 ? Math.round(ticks * SHORTER_WEBS) : ticks;
	}

	/** Somebody was just wrapped. */
	static void woven(ServerPlayer player, LivingEntity target, long until) {
		if (HeroPowers.rank(player, WEAVER) > 0) WOVEN.put(target, new Web(player, until));
	}

	/** How much more, or less, a dodge takes. */
	static float dodge(Player player) {
		return dodge(HeroPowers.rank(player, NIMBLE), HeroPowers.rank(player, WEAVER) > 0);
	}

	static float dodge(int nimble, boolean weaver) {
		return (1 - CHEAPER_DODGE * nimble) * (weaver ? DEARER_DODGE : 1);
	}

	/** Who else a web shot catches: those nearest to whom it was meant for. */
	static List<LivingEntity> others(ServerPlayer player, LivingEntity target) {
		int more = HeroPowers.rank(player, MORE);
		return more == 0 ? List.of() : near(player, target).stream().limit(more).toList();
	}

	private static List<LivingEntity> near(ServerPlayer player, LivingEntity target) {
		return Combat.inRadius(player, target.getBoundingBox().getCenter(), NEIGHBOURS).stream().filter(e -> e != target && target.hasLineOfSight(e)).toList();
	}

	/** A thread from one to another, for everybody to see. */
	static void thread(ServerLevel level, LivingEntity from, LivingEntity to) {
		Vec3 a = from.getBoundingBox().getCenter(), b = to.getBoundingBox().getCenter();
		int steps = Math.max(2, (int) (a.distanceTo(b) * 4));
		for (int i = 0; i <= steps; i++) {
			Vec3 at = a.lerp(b, i / (double) steps);
			level.sendParticles(ParticleTypes.ITEM_COBWEB, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
		}
	}

	/** Pulled out of a crowd held by the same web, somebody brings the rest of it along. Those too big stay where they are. */
	static void drag(ServerPlayer player, ServerLevel level, LivingEntity target, Vec3 way, double push, double lift) {
		if (HeroPowers.rank(player, TANGLED) == 0 || !webbed(target)) return;
		for (LivingEntity e : near(player, target)) {
			if (!webbed(e) || Combat.isMassive(e)) continue;
			thread(level, target, e);
			Combat.knock(e, way, push, lift);
		}
	}

	/** Held by a web, whoever's. */
	public static boolean webbed(LivingEntity target) {
		return target.getAttachedOrElse(McuAttachments.WEBBED, 0L) > target.level().getGameTime();
	}

	// ------------------------------------------------------------------------------------------------ the acrobat

	/** The web is let go: fast enough, it becomes a kick. */
	static void letGo(ServerPlayer player) {
		THROWN.put(player, player.tickCount);
		if (HeroPowers.rank(player, KICK.path()) == 0 || !player.isAlive() || player.isRemoved() || DOWN.getOrDefault(player, player.onGround()) || player.getKnownMovement().length() < KICK_SPEED * LAG) return;
		McuCore.PIPELINE.cast(KICK, new AbilityContext(new ServerPlayerCaster(player), ActionSlot.UTILITY, AbilitySource.INNATE, 1));
	}

	/** Blocks a tick at the most: on a web, as a kick, or thrown by the one just let go. */
	static double pace(ServerPlayer player) {
		if (player.hasAttached(McuAttachments.WEB_LINE)) return WebSwing.FASTEST;
		if (KICKING.containsKey(player)) return LEAPS;
		int since = player.tickCount - THROWN.getOrDefault(player, Integer.MIN_VALUE / 2);
		return since >= 0 && since <= KICK_TICKS ? LEAPS : 0;
	}

	public static boolean isKicking(ServerPlayer player) {
		return KICKING.containsKey(player);
	}

	/** The speed a web let go gives him when it becomes a kick: straight at whoever is ahead. Null when it is no kick, or there is nobody. For his own game, which alone knows where he is. */
	public static Vec3 aims(Player player) {
		double speed = player.getDeltaMovement().length();
		if (HeroPowers.rank(player, KICK.path()) == 0 || !SpiderAbilities.spider(player) || player.onGround() || speed < KICK_SPEED) return null;
		LivingEntity target = ahead(player);
		return target == null ? null : leap(target.getBoundingBox().getCenter().subtract(player.getBoundingBox().getCenter()), Math.max(1, speed));
	}

	/** Whom he flies at: ahead, however high he looks, for one looks up to swing. */
	public static LivingEntity ahead(Player player) {
		Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
		return Combat.inRadius(player, player.getBoundingBox().getCenter(), KICK_AIM).stream()
				.filter(e -> e.position().subtract(player.position()).multiply(1, 0, 1).normalize().dot(look) > KICK_WIDE && player.hasLineOfSight(e)).findFirst().orElse(null);
	}

	/** The speed that takes somebody who coasts from a web that far, falling as he does. @param pace blocks a tick */
	static Vec3 leap(Vec3 way, double pace) {
		int ticks = Math.max(1, (int) Math.round(way.length() / pace));
		double across = 0, up = 0, fallen = 0, falls = 0;
		for (int i = 0; i < ticks; i++) {
			across += Math.pow(COASTS, i);
			up += Math.pow(COASTS_UP, i);
			fallen += falls;
			falls = (falls - GRAVITY) * COASTS_UP;
		}
		return new Vec3(way.x / across, (way.y - fallen) / up, way.z / across);
	}

	/** One step of a player, or none, as his own game tells it. He may have gone on, or back, by the end of the tick: whom he kicks on the way, and what he walks into. */
	public static void steps(ServerPlayer player, Vec3 way) {
		if (player.hasAttached(McuAttachments.WEB_LINE)) DOWN.put(player, player.onGround());
		else if (player.onGround()) THROWN.remove(player);
		if (KICKING.containsKey(player)) kick(player, true);
		if (way.lengthSqr() > 0) WebTrap.crossed(player, way);
	}

	/** @param told by his own game, just now. Without word from it the server lets him fall by itself, and soon believes him on the ground. */
	private static void kick(ServerPlayer player, boolean told) {
		Kick kick = KICKING.get(player);
		int age = player.tickCount - kick.since();
		if (!player.isAlive() || player.isRemoved() || age < 0 || age > KICK_TICKS || player.hasAttached(McuAttachments.WEB_LINE) || !SpiderAbilities.spider(player)
				|| WallCrawl.grip(player) != WallCrawl.NONE || player.getAbilities().flying) {
			KICKING.remove(player);
			return;
		}
		// He goes through a block or two in a tick.
		List<LivingEntity> touched = Combat.around(player, player.getBoundingBox().expandTowards(player.getKnownMovement().scale(-1)).inflate(0.8));
		if (touched.isEmpty()) {
			if (told && age > 4 && (player.onGround() || player.getKnownMovement().length() < 0.2)) KICKING.remove(player); // down, or against a wall
			return;
		}
		KICKING.remove(player);
		LivingEntity target = touched.getFirst();
		ServerLevel level = player.level();
		float damage = HeroPowers.damage(player, SpiderAbilities.PATH, 4f + 4f * (float) Math.min(1.5, kick.speed()));
		TeamCombos.later(player, KICK, () -> target.hurtServer(level, player.damageSources().playerAttack(player), target instanceof Player ? damage * 0.5f : damage));
		Vec3 way = player.getKnownMovement().lengthSqr() < 0.01 ? player.getLookAngle() : player.getKnownMovement();
		Combat.knock(target, way, 1 + 0.5 * kick.speed(), 0.4);
		// He bounces off them.
		player.setDeltaMovement(-way.x * 0.2, 0.5, -way.z * 0.2);
		player.syncVelocity = true;
		FallGuard.protect(player, 100);
		Vec3 at = target.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 24, 0.3, 0.4, 0.3, 0.5);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 10, 0.2, 0.3, 0.2, 0.12);
		level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.7f);
		level.playSound(null, target.blockPosition(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 0.8f, 1.3f);
	}

	/** Has no key of its own: it is the web swing let go in full flight. Straight at whoever is ahead, or straight on. */
	private static final class SwingKick extends PlayerAbility {
		SwingKick() {
			super(KICK, SpiderAbilities.PATH, SpiderAbilities.stamina(0f, 0));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, KICK.path()) > 0 && SpiderAbilities.spider(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			double speed = player.getKnownMovement().length();
			KICKING.put(player, new Kick(player.tickCount, speed));
			FallGuard.protect(player, 100);
			return true;
		}
	}

	// ---- shots that come at him

	private static boolean slows(ServerPlayer player) {
		return HeroPowers.rank(player, KEEN) > 0 && SpiderAbilities.senses(player) && SpiderAbilities.spider(player) && player.isAlive();
	}

	/** Whether something there, going that way, is about to touch him. */
	static boolean comes(Vec3 from, Vec3 pace, Vec3 him) {
		Vec3 to = him.subtract(from);
		double speed = pace.length();
		if (speed < 0.05) return false;
		double ahead = to.dot(pace) / speed;
		return ahead > 0 && to.lengthSqr() - ahead * ahead < GRAZES * GRAZES;
	}

	private static void watch(ServerPlayer player) {
		Vec3 him = player.getBoundingBox().getCenter();
		for (Projectile shot : player.level().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(SLOWED_FROM))) {
			Vec3 pace = shot.getDeltaMovement();
			if (SLOWED.containsKey(shot) || shot.getOwner() == player || shot.getOwner() != null && Combat.isFriend(player, shot.getOwner()) && !(shot.getOwner() instanceof Player other && player.canHarmPlayer(other))) continue;
			if (pace.length() < 0.3 || !comes(shot.position(), pace, him)) continue;
			SLOWED.put(shot, new Slowed(player, pace));
			fly(shot, pace.scale(SLOW));
			player.level().playSound(null, shot.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.5f, 0.5f);
		}
	}

	/** One tick of a slowed shot: straight on, neither falling nor braking, then as fast as before once it cannot touch him any more. */
	private static void hold(Projectile shot) {
		Slowed slowed = SLOWED.get(shot);
		Vec3 now = shot.getDeltaMovement(), pace = slowed.pace();
		if (shot.isRemoved() || now.lengthSqr() < 1.0e-4) { // stuck in something
			SLOWED.remove(shot);
			return;
		}
		// Those that steer themselves have chosen another way.
		if (now.length() > pace.length() * SLOW * 1.4) pace = now;
		ServerPlayer player = slowed.by();
		boolean there = !player.isRemoved() && player.level() == shot.level() && slows(player);
		if (!there || !comes(shot.position(), pace, player.getBoundingBox().getCenter())) {
			SLOWED.remove(shot);
			fly(shot, pace);
			return;
		}
		SLOWED.put(shot, new Slowed(player, pace));
		fly(shot, pace.scale(SLOW));
		if (shot.tickCount % 2 == 0) player.level().sendParticles(ParticleTypes.END_ROD, shot.getX(), shot.getY(), shot.getZ(), 1, 0.03, 0.03, 0.03, 0);
	}

	private static void fly(Projectile shot, Vec3 speed) {
		shot.setDeltaMovement(speed);
		shot.syncVelocity = true;
	}

	/** Whether that shot is held back at the moment. */
	public static boolean isSlowed(Projectile shot) {
		return SLOWED.containsKey(shot);
	}

	// ------------------------------------------------------------------------------------------------ the weaver

	private static final class Trap extends PlayerAbility {
		Trap() {
			super(TRAP, SpiderAbilities.PATH, SpiderAbilities.stamina(20f, 160));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, TRAP.path()) > 0 && SpiderAbilities.armed(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			WebTrap trap = WebTrap.between(player, level);
			if (trap == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_walls"));
				return false;
			}
			WebTrap.limit(player, level);
			level.addFreshEntity(trap);
			return true;
		}
	}
}
