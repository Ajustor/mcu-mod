package com.mcumod.phases.phase2.ability;

import com.mcumod.core.McuCore;
import com.mcumod.core.McuSounds;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.hooks.BarrierComponent;
import com.mcumod.core.abilities.hooks.ProjectionZone;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.network.OpenDestinationsPayload;
import com.mcumod.core.portal.PortalMark;
import com.mcumod.core.portal.Tilt;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.zone.FrozenZones;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.entity.MirrorImage;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.world.MirrorDimension;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

/** Spells of the Masters of the Mystic Arts, fed by MYSTIC_MANA. */
public final class MysticAbilities {

	public static final String PATH = "mystic";

	public static final AbilityId BOLT = AbilityId.mcu("eldritch_bolt");
	public static final AbilityId WHIP = AbilityId.mcu("eldritch_whip");
	public static final AbilityId MANDALA = AbilityId.mcu("mandala_shield");
	public static final AbilityId MARK = AbilityId.mcu("sling_mark");
	public static final AbilityId PORTAL = AbilityId.mcu("sling_portal");
	public static final AbilityId MIRROR = AbilityId.mcu("mirror_dimension");
	public static final AbilityId TIME_STOP = AbilityId.mcu("time_stop");
	/** Skill teaching the combos: one per rank. */
	public static final String COMBOS = "spell_weaving";
	/** Combo results: never on a key. */
	public static final AbilityId NOVA = AbilityId.mcu("rune_nova");
	public static final AbilityId BANDS = AbilityId.mcu("crimson_bands");

	public static final double BOLT_RANGE = 28;
	private static final double PORTAL_RANGE = 96;
	private static final double CLOSE_RANGE = 6;
	private static final BarrierComponent RUNES = new BarrierComponent(BarrierComponent.Shape.DIRECTIONAL, 80, 1f, 7f);
	private static final double TIME_RADIUS = 10;
	private static final int TIME_TICKS = 120;

	private MysticAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Bolt());
		registry.register(new Whip());
		registry.register(new Mandala());
		registry.register(new Mark());
		registry.register(new Portal());
		registry.register(new Mirror());
		registry.register(new TimeStop());
		registry.register(new Nova());
		registry.register(new Bands());
		MysticTactics.register(registry);
		Renunciation.ends(PATH, player -> {
			SlingPortal.close(player.getUUID());
			MirrorImage.dismiss(player.getUUID());
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && blockedByRunes(player, source)) && !MysticTactics.covered(entity, source));
	}

	static AbilityCost mana(float amount, int cooldown) {
		return new AbilityCost(ResourceType.MYSTIC_MANA, amount, 0f, cooldown);
	}

	private static boolean initiated(Player player) {
		return HeroPowers.has(player, PATH);
	}

	/** In the inventory or worn. */
	public static boolean carries(Player player, Item item) {
		return Gear.wears(player, item) || player.getInventory().contains(stack -> stack.is(item));
	}

	static boolean blockedByRunes(ServerPlayer player, DamageSource source) {
		ChannelState channel = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
		if (!channel.ability().equals(MANDALA.toString())) return false;
		// The game lets spells through any shield; stopping them is what this one is for.
		if (source.is(DamageTypeTags.BYPASSES_SHIELD) && !source.is(DamageTypes.INDIRECT_MAGIC)) return false;
		Vec3 from = source.getSourcePosition();
		if (from == null || !RUNES.covers(player.getLookAngle(), from.subtract(player.position()))) return false;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		float cost = RUNES.costPerHit() * MysticTactics.runes(player);
		if (!pool.canAfford(ResourceType.MYSTIC_MANA, cost)) return false;
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.MYSTIC_MANA, -cost));
		player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1f, 0.8f);
		return true;
	}

	private abstract static class Spell extends PlayerAbility {
		Spell(AbilityId id, AbilityCost cost) {
			super(id, PATH, cost);
		}

		@Override
		protected boolean canUse(Player player) {
			return initiated(player);
		}

		@Override
		protected int patience(Player player) {
			return MysticTactics.patience(player);
		}
	}

	private static final class Bolt extends Spell {
		Bolt() {
			super(BOLT, mana(12f, 9));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<LivingEntity> hit = Combat.alongBeam(player, Combat.lookEnd(player, BOLT_RANGE), 0.45);
			float damage = HeroPowers.damage(player, PATH, 5.5f);
			if (!hit.isEmpty()) {
				Combat.burn(hit.getFirst(), level, player.damageSources().indirectMagic(player, player), damage);
				Combat.knock(hit.getFirst(), player.getLookAngle(), 0.35, 0.1);
			}
			MysticTactics.echo(player, level, hit.isEmpty() ? null : hit.getFirst(), damage);
			return true;
		}
	}

	/** Whip of light: strikes everyone in front and pulls them in. */
	private static final class Whip extends Spell {
		Whip() {
			super(WHIP, mana(18f, 16));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inCone(player, 7, 35)) {
				Combat.burn(e, level, player.damageSources().indirectMagic(player, player), HeroPowers.damage(player, PATH, 4f));
				Combat.knock(e, player.position().subtract(e.position()), 0.8, 0.25);
			}
			return true;
		}
	}

	/** Hold: discs of runes in front of both hands. Hits from the front cost mana instead of health. */
	private static final class Mandala extends PlayerAbility.Channeled {
		Mandala() {
			super(MANDALA, PATH, mana(8f, 15), mana(0.9f, 0), 0);
		}

		@Override
		protected float expense(Player player) {
			return MysticTactics.runes(player);
		}

		@Override
		protected boolean canUse(Player player) {
			return initiated(player);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return true;
		}
	}

	/** Remembers where one stands, for a later portal from anywhere, any dimension. */
	private static final class Mark extends Spell {
		Mark() {
			super(MARK, mana(0f, 5));
		}

		@Override
		protected boolean canUse(Player player) {
			return initiated(player) && carries(player, Phase2Items.SLING_RING);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			PortalPlaces.of(player);
			ServerPlayNetworking.send(player, new OpenDestinationsPayload());
			return true;
		}
	}

	/**
	 * Hold to draw the circle. Opens towards what one looks at, or towards the mark while crouching. Looking at one's feet
	 * or straight up, the ring lies flat there and always leads to the mark.
	 */
	static class Portal extends PlayerAbility.Channeled {
		/** Time left to the far end to load once the gesture is complete. */
		private static final int PATIENCE = 200;
		/** Chosen when the gesture started: standing up or walking meanwhile changes nothing. */
		private final Map<UUID, Remote> remote = new HashMap<>();

		private record Remote(PortalMark mark, Tilt tilt) {
		}

		Portal() {
			this(PORTAL, PATH, mana(60f, 60));
		}

		Portal(AbilityId id, String path, AbilityCost cost) {
			super(id, path, cost, AbilityCost.FREE, 18, 18 + PATIENCE);
		}

		/** Mana on top of the portal's own. */
		protected float distanceCost(ServerPlayer player, ServerLevel level, PortalMark mark) {
			return PortalPlaces.distanceCost(level.dimension(), player.blockPosition(), mark.place());
		}

		/** Blue smoke instead of sparks. */
		protected boolean smoke() {
			return false;
		}

		@Override
		protected boolean canUse(Player player) {
			return initiated(player) && carries(player, Phase2Items.SLING_RING);
		}

		@Override
		public boolean brokenByDamage() {
			return true;
		}

		/** Pressed next to one's open portal: closes it. */
		@Override
		public boolean endPrevious(AbilityContext ctx) {
			return ctx.caster().handle(ServerPlayer.class).map(p -> SlingPortal.closeNear(p, CLOSE_RANGE)).orElse(false);
		}

		/** Refused before anything is paid if it could not open. */
		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			remote.remove(player.getUUID());
			Tilt tilt = Tilt.of(player);
			if (tilt == Tilt.UPRIGHT && !player.isShiftKeyDown() && !PortalPlaces.picked(player)) return true;
			PortalMark mark = PortalPlaces.of(player).target().orElse(null);
			ServerLevel there = mark == null ? null : level.getServer().getLevel(mark.place().dimension());
			if (there == null || !MirrorDimension.joins(level, there)) {
				player.sendOverlayMessage(Component.translatable(there == null ? "message.mcu.no_mark" : "message.mcu.mirror_apart"));
				return false;
			}
			float far = distanceCost(player, level, mark);
			if (far > 0 && !PortalPlaces.canPay(player, ctx.caster().adjustCost(this, cost()).amount() + far)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.cast.not_enough_resource"));
				return false;
			}
			PortalPlaces.prepare(there, mark.place().pos());
			remote.put(player.getUUID(), new Remote(mark, tilt));
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			Remote far = remote.get(player.getUUID());
			PortalMark mark = far == null ? null : far.mark();
			Tilt tilt = far == null ? Tilt.UPRIGHT : far.tilt();
			SlingPortal.End exit;
			if (mark == null) {
				exit = aim(player, level);
			} else {
				ServerLevel there = level.getServer().getLevel(mark.place().dimension());
				if (there == null || !MirrorDimension.joins(level, there)) return false; // they may have changed worlds since
				if (!PortalPlaces.isLoaded(there, mark.place().pos())) {
					if (tick % 20 == 1) player.sendOverlayMessage(Component.translatable("message.mcu.portal_reaching"));
					if (tick < PATIENCE - 1) return true;
					player.sendOverlayMessage(Component.translatable("message.mcu.portal_unreachable"));
					return false;
				}
				exit = tilt == Tilt.UPRIGHT ? arrive(there, mark) : PortalPlaces.flatExit(there, mark, tilt.opposite());
				// The distance is only paid once the way is open: letting go early costs no more than an ordinary portal.
				if (exit != null && !PortalPlaces.pay(player, distanceCost(player, level, mark))) {
					player.sendOverlayMessage(Component.translatable("message.mcu.cast.not_enough_resource"));
					exit = null;
				}
			}
			remote.remove(player.getUUID());
			if (exit == null) return false;
			SlingPortal.End entry = tilt == Tilt.UPRIGHT ? upright(level, PortalPlaces.entry(player, level), player.getYRot() + 180f)
					: PortalPlaces.flatEntry(player, level, tilt);
			PortalPlaces.used(player);
			PortalPlaces.opened(player);
			SlingPortal.open(player.getUUID(), entry, exit, smoke() ? SlingPortal.Look.SMOKE : SlingPortal.Look.SPARKS);
			level.playSound(null, player.blockPosition(), smoke() ? SoundEvents.PORTAL_TRAVEL : McuSounds.PORTAL, SoundSource.PLAYERS, smoke() ? 0.35f : 1f, smoke() ? 1.6f : 1f);
			return false;
		}

		/** Let go before the circle was whole: say so, and give back what it cost. */
		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			if (elapsed >= chargeTicks()) return;
			ctx.caster().handle(ServerPlayer.class).ifPresent(player -> {
				remote.remove(player.getUUID());
				McuCore.COMBOS.forget(player.getUUID()); // no portal, no combo
				player.sendOverlayMessage(Component.translatable("message.mcu.portal_hold"));
				if (!player.isCreative()) ctx.caster().setResources(ctx.caster().resources().add(cost().resource(), ctx.caster().adjustCost(this, cost()).amount()));
			});
		}

		private static SlingPortal.End upright(ServerLevel level, BlockPos pos, float yaw) {
			return new SlingPortal.End(level, Vec3.atBottomCenterOf(pos), Mth.wrapDegrees(yaw), Tilt.UPRIGHT);
		}

		private static Vec3 ahead(Player player) {
			return Vec3.directionFromRotation(0f, player.getYRot());
		}

		private static SlingPortal.End arrive(ServerLevel there, PortalMark mark) {
			BlockPos pos = PortalPlaces.landing(there, mark.place().pos(), mark.yaw()).orElseGet(() -> PortalPlaces.forced(there, mark.place().pos()));
			return upright(there, pos, mark.yaw());
		}

		/** Where the far end goes: always somewhere, even without room for it. */
		private static SlingPortal.End aim(ServerPlayer player, ServerLevel level) {
			Vec3 end = Combat.lookEnd(player, PORTAL_RANGE);
			if (end.distanceTo(player.getEyePosition()) < 4) return upright(level, PortalPlaces.beyond(player, level), player.getYRot());
			BlockPos pos = PortalPlaces.exit(player, level, end).orElse(null);
			if (pos == null) pos = floor(level, BlockPos.containing(end.subtract(ahead(player).scale(1.5))));
			return upright(level, pos, player.getYRot());
		}

		/** Climbs out of the ground, or settles down onto it when it is close. */
		private static BlockPos floor(ServerLevel level, BlockPos pos) {
			for (int i = 0; i < 4 && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); i++) pos = pos.above();
			for (int i = 0; i < 3 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++) pos = pos.below();
			return pos;
		}
	}

	/** Hold to shatter reality and enter the Mirror Dimension. Inside, one press leads out: free, so nobody is stuck there without mana. */
	private static final class Mirror extends PlayerAbility.Channeled {
		Mirror() {
			super(MIRROR, PATH, mana(120f, 400), mana(0f, 0), 25, 40);
		}

		@Override
		protected boolean canUse(Player player) {
			return initiated(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!Universes.is(level, Level.OVERWORLD)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.not_here"));
				return false;
			}
			MirrorDimension.prepare(player);
			return true;
		}

		@Override
		public boolean brokenByDamage() {
			return true;
		}

		@Override
		public boolean endPrevious(AbilityContext ctx) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			if (player == null || !MirrorDimension.isMirror(player.level())) return false;
			MirrorDimension.exit(player);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			MirrorDimension.enter(player);
			return false;
		}
	}

	/** Eye of Agamotto: time stops all around, except for players. */
	private static final class TimeStop extends PlayerAbility {
		TimeStop() {
			super(TIME_STOP, null, mana(150f, 900));
		}

		@Override
		protected boolean canUse(Player player) {
			return initiated(player) && carries(player, Phase2Items.EYE_OF_AGAMOTTO);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			stopTime(player, level);
			return true;
		}
	}

	static void stopTime(ServerPlayer player, ServerLevel level) {
		FrozenZones.add(level.getServer(), new ProjectionZone(UUID.randomUUID(), player.getUUID(),
				level.dimension().identifier().toString(), player.position(), TIME_RADIUS,
				level.getServer().overworld().getGameTime() + TIME_TICKS));
		level.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.5f, 0.6f);
	}

	/** Combo mandala → bolt: the shield bursts outwards. */
	private static final class Nova extends Spell {
		Nova() {
			super(NOVA, mana(0f, 0));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, COMBOS) >= 1;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			// The bolt that sets it off must not shield its own target from the burst.
			for (LivingEntity e : Combat.inRadius(player, player.position(), 7)) e.damageCooldownTime = 0;
			Combat.shockwave(player, player.damageSources().indirectMagic(player, player), player.position(), 7,
					HeroPowers.damage(player, PATH, 9f), 1.4, e -> { });
			MysticTactics.woven(player);
			return true;
		}
	}

	/** Combo whip, whip → bolt: the Crimson Bands of Cyttorak bind everyone in front. */
	private static final class Bands extends Spell {
		Bands() {
			super(BANDS, mana(0f, 0));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, COMBOS) >= 2;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inCone(player, 14, 40)) {
				e.setDeltaMovement(Vec3.ZERO);
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 9, false, true));
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 3, false, true));
				Combat.burn(e, level, player.damageSources().indirectMagic(player, player), HeroPowers.damage(player, PATH, 5f));
			}
			MysticTactics.woven(player);
			return true;
		}
	}
}
