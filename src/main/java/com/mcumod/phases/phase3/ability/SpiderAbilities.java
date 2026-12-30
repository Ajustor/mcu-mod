package com.mcumod.phases.phase3.ability;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.WebLine;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Spider-Man. The bite gives the body: strength, leaps, hands that stick ({@link WallCrawl}), a sense for danger. The
 * web-shooters, on the wrists or built into the suit, give the rest. The server decides where a web sticks; the swing
 * itself is computed by the game of whoever hangs from it, or it would stutter with every delay of the network.
 */
public final class SpiderAbilities {

	public static final String PATH = "spider";
	public static final AbilityId SHOT = AbilityId.mcu("web_shot");
	public static final AbilityId PULL = AbilityId.mcu("web_pull");
	public static final AbilityId SWING = AbilityId.mcu("web_swing");
	public static final AbilityId SENSE = AbilityId.mcu("spider_sense");
	/** Passive: webs that hold longer. */
	public static final String FLUID = "web_fluid";

	public static final double SHOT_RANGE = 26, PULL_RANGE = 34, SWING_RANGE = 45;
	/** Height kept above the ground at the lowest of a swing. */
	private static final double CLEAR = 1.5;
	private static final int BIND_TICKS = 70, SENSE_TICKS = 160;
	private static final float DODGE = 10f;
	/** Where a web may go when there is nothing right ahead: {degrees up, degrees aside}, the nearest first. */
	private static final List<int[]> TRIES = new ArrayList<>();

	static {
		for (int up = -32; up <= 60; up += 4) for (int aside = -40; aside <= 40; aside += 8) TRIES.add(new int[]{up, aside});
		TRIES.sort(Comparator.comparingDouble(t -> Math.abs(t[0]) + 1.4 * Math.abs(t[1])));
	}

	private static final Identifier BODY = McuMod.id("spider_bite");
	/** What each one's sense already warned about. */
	private static final Map<ServerPlayer, Set<Integer>> WARNED = new WeakHashMap<>();

	private SpiderAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Shot());
		registry.register(new Pull());
		registry.register(new Swing());
		registry.register(new Sense());
		SpiderTactics.register(registry);
		SpiderGadgets.register(registry);
		IronSpider.register(registry);
		WebWings.register();
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer player) || !dodges(player, source));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) WallCrawl.update(player);
		});
	}

	/** Either suit of Spider-Man: the shooters and the gadgets are built in. */
	public static boolean suited(Player player) {
		return wears(player, Phase3Suits.SPIDER_MAN) || wears(player, Phase3Suits.IRON_SPIDER);
	}

	/** What does the work is in the chestplate. */
	static boolean wears(Player player, SuitDefinition suit) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST)).getItem() instanceof MarkSuitPieceItem worn && worn.suit() == suit;
	}

	static boolean spider(Player player) {
		return HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed();
	}

	/** Has something to shoot webs with. */
	public static boolean armed(Player player) {
		return spider(player) && (suited(player) || MysticAbilities.carries(player, Phase3Items.WEB_SHOOTERS));
	}

	public static boolean senses(Player player) {
		return player.getAttachedOrElse(McuAttachments.SPIDER_SENSE, 0L) > player.level().getGameTime();
	}

	/** Batched every period. */
	public static void update(ServerPlayer player) {
		boolean spider = spider(player);
		// Two bodies do not add up.
		boolean body = spider && !HeroPowers.has(player, SoldierAbilities.PATH) && !HeroPowers.has(player, PantherAbilities.PATH);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, BODY, body, 0.15, Operation.ADD_MULTIPLIED_BASE);
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, BODY, body, 3, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.JUMP_STRENGTH, BODY, body, 0.16, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.SAFE_FALL_DISTANCE, BODY, spider, 12, Operation.ADD_VALUE);
		if (spider) warn(player);
		else WARNED.remove(player);
	}

	/** Tells of whoever starts hunting the player, and of what flies at them. */
	private static void warn(ServerPlayer player) {
		Set<Integer> now = new HashSet<>();
		AABB around = player.getBoundingBox().inflate(20);
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, around, m -> m.isAlive() && m.getTarget() == player)) now.add(mob.getId());
		for (Projectile p : player.level().getEntitiesOfClass(Projectile.class, around, p -> p.getOwner() != player)) {
			Vec3 to = player.getBoundingBox().getCenter().subtract(p.position());
			if (p.getDeltaMovement().length() > 0.2 && p.getDeltaMovement().normalize().dot(to.normalize()) > 0.9) now.add(p.getId());
		}
		Set<Integer> before = WARNED.put(player, now);
		if (now.stream().anyMatch(id -> before == null || !before.contains(id))) tingle(player);
	}

	private static void tingle(ServerPlayer player) {
		player.setAttached(McuAttachments.DANGER, player.level().getGameTime());
	}

	/** With the sense awake, a blow one can see coming misses, as long as there is breath left. */
	private static boolean dodges(ServerPlayer player, DamageSource source) {
		if (!senses(player) || !spider(player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_EXPLOSION)) return false;
		if (source.getDirectEntity() == null) return false;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float cost = DODGE * SpiderTactics.dodge(player);
		if (!pool.canAfford(ResourceType.STAMINA, cost)) return false;
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.STAMINA, -cost));
		Vec3 from = player.position().subtract(source.getDirectEntity().position()).multiply(1, 0, 1);
		Vec3 side = (from.lengthSqr() < 1.0e-4 ? player.getLookAngle().multiply(1, 0, 1) : from).normalize().cross(new Vec3(0, 1, 0));
		if (player.getRandom().nextBoolean()) side = side.scale(-1);
		if (!player.level().noCollision(player, player.getBoundingBox().move(side))) side = side.scale(-1);
		Combat.knock(player, side, 0.5, player.onGround() ? 0.22 : 0.05);
		tingle(player);
		return true;
	}

	/** Where a web would stick: as near as possible to where one looks, and always above. Null if there is nothing. */
	private static Vec3 anchor(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		for (int[] t : TRIES) {
			Vec3 way = Vec3.directionFromRotation(Math.max(-89, player.getXRot() - t[0]), player.getYRot() + t[1]);
			if (way.y <= 0) continue;
			BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(way.scale(SWING_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().y > eye.y + 2) return hit.getLocation();
		}
		return null;
	}

	/** Height of the ground under the player's feet. */
	private static double ground(ServerPlayer player) {
		Vec3 feet = player.position().add(0, 0.1, 0);
		BlockHitResult hit = player.level().clip(new ClipContext(feet, feet.add(0, -SWING_RANGE, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
		return hit.getLocation().y;
	}

	/** Wrapped in webs: cannot move nor strike. */
	private static void bind(ServerPlayer player, LivingEntity target) {
		bind(player, target, BIND_TICKS + 20 * HeroPowers.rank(player, FLUID));
	}

	public static void bind(ServerPlayer player, LivingEntity target, int length) {
		int ticks = SpiderTactics.holds(player, length);
		target.setDeltaMovement(Vec3.ZERO);
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false, true));
		target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 3, false, false, true));
		long until = player.level().getGameTime() + ticks;
		if (target.getAttachedOrElse(McuAttachments.WEBBED, 0L) < until) target.setAttached(McuAttachments.WEBBED, until);
		SpiderTactics.woven(player, target, until);
		TeamCombos.wrapped(player, target);
	}

	static LivingEntity aimed(ServerPlayer player, double range) {
		return Combat.alongBeam(player, Combat.lookEnd(player, range), 0.6).stream().findFirst().orElse(null);
	}

	static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	/** Wraps whoever is ahead. */
	private static final class Shot extends PlayerAbility {
		Shot() {
			super(SHOT, PATH, stamina(10f, 16));
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = aimed(player, SHOT_RANGE);
			if (target == null) return true; // the web flies all the same
			target.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 2f));
			bind(player, target);
			for (LivingEntity other : SpiderTactics.others(player, target)) {
				SpiderTactics.thread(level, target, other);
				bind(player, other);
			}
			return true;
		}
	}

	/** Brings whoever is ahead here, or oneself to the wall one looks at. */
	private static final class Pull extends PlayerAbility {
		Pull() {
			super(PULL, PATH, stamina(12f, 20));
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = aimed(player, PULL_RANGE);
			if (target != null) {
				Vec3 way = player.position().subtract(target.position());
				double distance = way.length();
				target.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 4f));
				double push = Math.min(2.2, 0.25 + distance * 0.13), lift = Math.clamp(0.25 + way.y * 0.08, 0.2, 1.2);
				SpiderTactics.drag(player, level, target, way, push, lift);
				Combat.knock(target, way, push, lift);
				return true;
			}
			Vec3 end = Combat.lookEnd(player, PULL_RANGE);
			if (level.noCollision(AABB.ofSize(end, 0.3, 0.3, 0.3))) return false; // nothing to hold on to
			Vec3 way = end.subtract(player.getEyePosition());
			player.setDeltaMovement(way.normalize().scale(Math.min(2.4, 0.5 + way.length() * 0.1)).add(0, 0.3, 0));
			player.syncVelocity = true;
			FallGuard.protect(player, 100);
			return true;
		}
	}

	/** Held: hangs from a web and swings. Letting go at the right moment throws one ahead. */
	private static final class Swing extends PlayerAbility.Channeled {
		Swing() {
			super(SWING, PATH, stamina(4f, 3), new AbilityCost(ResourceType.STAMINA, 0.15f, 0f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return armed(player) && PymSize.of(player) == PymSize.NORMAL && !player.getAbilities().flying && !player.isPassenger() && !player.isInWater();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			// From a ceiling one lets oneself down on a line, head first.
			boolean down = WallCrawl.grip(player) == WallCrawl.CEILING;
			Vec3 anchor = down ? player.position().add(0, player.getBbHeight() + 0.05, 0) : anchor(player);
			if (anchor == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_anchor"));
				return false;
			}
			double length = down ? 3 : anchor.distanceTo(WebSwing.hands(player)) * 0.94;
			// Short enough not to drag one's feet at the bottom of the arc, when that leaves something to swing from.
			double above = anchor.y - player.getBbHeight() - CLEAR - ground(player);
			if (!down && above > length * 0.45) length = Math.min(length, above);
			if (player.isFallFlying()) player.stopFallFlying(); // the web wings fold
			player.setAttached(McuAttachments.WEB_LINE, new WebLine(level.dimension().identifier().toString(), anchor, (float) Math.max(3, length)));
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			WebLine line = player.getAttached(McuAttachments.WEB_LINE);
			if (line == null || !line.world().equals(level.dimension().identifier().toString())) return false;
			if (!WebSwing.holds(line.anchor().distanceTo(player.position()), line.length(), tick)) return false; // was taken elsewhere
			if (level.noCollision(AABB.ofSize(line.anchor(), 0.3, 0.3, 0.3))) return false; // what held it is gone
			FallGuard.protect(player, 100);
			player.resetFallDistance();
			player.connection.resetFlyingTicks();
			return true;
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(player -> {
				WebLine line = player.getAttached(McuAttachments.WEB_LINE);
				player.removeAttached(McuAttachments.WEB_LINE);
				if (line != null && line.world().equals(player.level().dimension().identifier().toString())) SpiderTactics.letGo(player);
			});
		}
	}

	/** A few seconds with every sense awake: sees whoever is near through walls, and blows miss. */
	private static final class Sense extends PlayerAbility {
		Sense() {
			super(SENSE, PATH, stamina(20f, 500));
		}

		@Override
		protected boolean canUse(Player player) {
			return spider(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			player.setAttached(McuAttachments.SPIDER_SENSE, level.getGameTime() + SENSE_TICKS);
			return true;
		}
	}
}
