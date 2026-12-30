package com.mcumod.phases.phase2.astral;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.phase2.synth.SynthMind;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.side.Sides;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * The astral form: the mind walks out, the body stays asleep where it was. The spirit is a spectator of the game, which gives it
 * everything it needs (no walls, no harm, no hands, seen by other spirits only), kept on a leash and fed by mystic energy. What
 * it carries stays on it and is out of reach; the body only wears a likeness of the armour, which protects it all the same.
 */
public final class Astral {

	public static final AbilityId ID = AbilityId.mcu("astral_form");
	private static final String TAG = "mcu.astral_body";
	/** Level the skill is learnt at, reach there, and what each level adds. */
	public static final int LEVEL = 8;
	private static final int REACH = 100, REACH_PER_LEVEL = 10;
	/** Level from which one goes no further. */
	private static final int FURTHEST = 20;
	/** Per tick. More than what comes back by itself: about a minute, more with practice. */
	private static final float DRAIN = 1.25f;
	private static final int PATIENCE = 200, LURE = 16;
	/** Minds that left since the server started. Whoever is out and not in here has just come back to the game. */
	private static final Set<UUID> OUT = new HashSet<>();
	/** The key that let the mind out has not been let go yet: its repeats must not bring it back at once. */
	private static final Set<UUID> PRESSED = new HashSet<>();
	/** Since when a body has been looked for. */
	private static final Map<UUID, Integer> SEARCHED = new HashMap<>();

	private Astral() {
	}

	/** Known by both sides. */
	public static boolean is(LivingEntity player) {
		return player.hasAttached(McuAttachments.ASTRAL);
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				AstralState state = player.getAttached(McuAttachments.ASTRAL);
				if (state != null) tick(player, state);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> forgetAll());
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mannequin body && body.entityTags().contains(TAG)) bodyDies(body, source);
		});
		// The mind can still be struck down by a command: it dies where its body is.
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer player && player.getAttached(McuAttachments.ASTRAL) instanceof AstralState state) wake(player, state, find(player, state));
			return true;
		});
	}

	/** The server stops: whoever is still out will be brought home when they are back in the game. */
	public static void forgetAll() {
		OUT.clear();
		PRESSED.clear();
		SEARCHED.clear();
	}

	// ------------------------------------------------------------------------------------------------ going out

	/** @return why not, or null */
	private static String obstacle(ServerPlayer player) {
		if (player.isSpectator()) return "message.mcu.not_here";
		if (SyntheticBody.is(player)) return "message.mcu.astral_synth";
		if (HulkAbilities.isHulk(player)) return "message.mcu.synth_hulk";
		if (player.isPassenger() || !player.onGround()) return "message.mcu.synth_stand";
		if (MirrorDimension.isMirror(player.level()) || DarkDimension.isDark(player.level())) return "message.mcu.not_here";
		return null;
	}

	private static boolean leave(ServerPlayer player) {
		String why = obstacle(player);
		if (why != null) {
			player.sendOverlayMessage(Component.translatable(why));
			return false;
		}
		ServerLevel level = player.level();
		Mannequin body = SynthMind.lay(level, player, TAG);
		if (body == null) return false;
		for (EquipmentSlot slot : SynthMind.ARMOR) body.setItemSlot(slot, player.getItemBySlot(slot).copy());
		body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(player.getMaxHealth());
		body.setHealth(player.getHealth());
		body.setPermanentlyInvulnerable(player.hasInfiniteMaterials());
		int reach = REACH + REACH_PER_LEVEL * Math.max(0, Math.min(FURTHEST, HeroPowers.progress(player).level(MysticAbilities.PATH)) - LEVEL);
		player.setAttached(McuAttachments.ASTRAL, new AstralState(body.getUUID(), GlobalPos.of(level.dimension(), player.blockPosition()),
				player.gameMode().getId(), body.getHealth(), reach));
		OUT.add(player.getUUID());
		PRESSED.add(player.getUUID());
		player.setGameMode(GameType.SPECTATOR);
		glow(level, body.position());
		Vec3 back = Vec3.directionFromRotation(0f, player.getYRot()).scale(-2.2);
		player.teleportTo(level, player.getX() + back.x, player.getY() + 1.2, player.getZ() + back.z, Set.of(), player.getYRot(), 35f, true);
		show(player);
		return true;
	}

	private static void glow(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.6, at.z, 40, 0.4, 0.5, 0.4, 0.06);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.9f, 0.7f);
	}

	/** Knows how to look at spirits. */
	public static boolean sees(Player viewer) {
		return HeroPowers.has(viewer, MysticAbilities.PATH);
	}

	/** Who is told of this mind: the game only asks itself when somebody has walked far enough. */
	private static void show(ServerPlayer player) {
		var tracked = player.level().getChunkSource().chunkMap.entityMap.get(player.getId());
		if (tracked != null) tracked.updatePlayers(player.level().players());
	}

	// ------------------------------------------------------------------------------------------------ out there

	/** Every key of a mind that is out: only its own brings it back. */
	public static void key(ServerPlayer player, AbilityId ability) {
		if (PRESSED.contains(player.getUUID())) return;
		if (ID.equals(ability)) wake(player, player.getAttached(McuAttachments.ASTRAL), find(player, player.getAttached(McuAttachments.ASTRAL)));
		else player.sendOverlayMessage(Component.translatable("message.mcu.astral_hands"));
	}

	public static void released(ServerPlayer player) {
		PRESSED.remove(player.getUUID());
	}

	private static Mannequin find(ServerPlayer player, AstralState state) {
		ServerLevel there = player.level().getServer().getLevel(state.place().dimension());
		return there != null && there.getEntity(state.body()) instanceof Mannequin body && body.isAlive() ? body : null;
	}

	private static void tick(ServerPlayer player, AstralState state) {
		ServerLevel there = player.level().getServer().getLevel(state.place().dimension());
		int now = player.level().getServer().getTickCount();
		if (there != null && now % 100 == 0 || !OUT.contains(player.getUUID()) && !SEARCHED.containsKey(player.getUUID())) {
			if (there != null) there.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(state.place().pos()), 3);
		}
		Mannequin body = find(player, state);
		if (body == null) {
			if (there == null || SEARCHED.merge(player.getUUID(), 1, Integer::sum) > PATIENCE) wake(player, state, null);
			return;
		}
		SEARCHED.remove(player.getUUID());
		if (now % 20 == 0) show(player); // somebody may just have learnt
		if (!OUT.contains(player.getUUID()) || !player.isSpectator() || player.level() != there) {
			wake(player, state, body);
			return;
		}
		if (body.getHealth() < state.health()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.astral_hurt"));
			player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
					.wrapAsHolder(SoundEvents.PLAYER_HURT), SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), 0.8f, 0.7f, 0L));
		}
		if (body.getHealth() != state.health()) player.setAttached(McuAttachments.ASTRAL, state = state.hurt(body.getHealth()));
		if (now % 20 == 0) lure(there, body, player);

		if (!GameType.byId(state.mode()).isCreative()) {
			ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
			float drain = DRAIN * (1f - Math.min(0.75f, HeroPowers.bonus(player, MysticAbilities.PATH, Passive.COST)));
			if (!pool.canAfford(ResourceType.MYSTIC_MANA, drain)) {
				wake(player, state, body);
				player.sendOverlayMessage(Component.translatable("message.mcu.astral_spent"));
				return;
			}
			player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.MYSTIC_MANA, -drain));
		}
		Vec3 away = player.position().subtract(body.position());
		if (away.length() > state.reach()) {
			Vec3 edge = body.position().add(away.scale((state.reach() - 1.5) / away.length()));
			player.teleportTo(there, edge.x, edge.y, edge.z, Set.of(), player.getYRot(), player.getXRot(), false);
			player.sendOverlayMessage(Component.translatable("message.mcu.astral_far"));
		}
	}

	/** A sleeper is a prey: monsters that see the body go for it. By themselves they only look for players. */
	private static void lure(ServerLevel level, Mannequin body, ServerPlayer player) {
		for (Mob mob : level.getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(LURE), m -> m instanceof Enemy && !Sides.areComrades(m, player))) {
			if (mob.getTarget() == null && mob.canAttack(body) && mob.hasLineOfSight(body)) mob.setTarget(body);
		}
	}

	// ------------------------------------------------------------------------------------------------ coming back

	/** The mind is in its body again, as hurt as it was left. {@code body} is null when it is nowhere to be found. */
	private static void wake(ServerPlayer player, AstralState state, Mannequin body) {
		ServerLevel there = player.level().getServer().getLevel(state.place().dimension());
		player.removeAttached(McuAttachments.ASTRAL);
		OUT.remove(player.getUUID());
		PRESSED.remove(player.getUUID());
		SEARCHED.remove(player.getUUID());
		if (there == null) there = player.level();
		Vec3 home = body == null ? Vec3.atBottomCenterOf(state.place().pos()) : body.position();
		float yaw = body == null ? player.getYRot() : body.getYRot();
		if (body != null) body.discard();
		player.teleportTo(there, home.x, home.y, home.z, Set.of(), yaw, 0f, true);
		if (player.isSpectator()) player.setGameMode(GameType.byId(state.mode()));
		show(player);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		if (player.isAlive()) player.setHealth(Math.clamp(body == null ? state.health() : body.getHealth(), 1f, player.getMaxHealth()));
		glow(there, home);
	}

	private static void bodyDies(Mannequin body, DamageSource source) {
		ServerLevel level = (ServerLevel) body.level();
		for (ServerPlayer player : List.copyOf(level.getServer().getPlayerList().getPlayers())) {
			AstralState state = player.getAttached(McuAttachments.ASTRAL);
			if (state == null || !state.body().equals(body.getUUID())) continue;
			// Back first, so that what they carry falls beside their body and not inside some wall.
			wake(player, state, body);
			player.setHealth(2f);
			player.hurtServer(level, source, Float.MAX_VALUE);
			if (player.isAlive() && player.getHealth() == 2f) player.hurtServer(level, player.damageSources().genericKill(), Float.MAX_VALUE); // something stopped the blow; a totem would have changed their health
		}
	}

	/** Also asked by the client, for the key bar. */
	public static final class Form extends PlayerAbility {
		public Form() {
			super(ID, MysticAbilities.PATH, new AbilityCost(ResourceType.MYSTIC_MANA, 40f, 0f, 200));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, MysticAbilities.PATH) && !SyntheticBody.is(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return leave(player);
		}
	}
}
