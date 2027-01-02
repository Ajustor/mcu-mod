package com.mcumod.phases.phase2.synth;

import com.mcumod.core.attachment.GearContents;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.stark.ward.Lent;
import com.mojang.serialization.DynamicOps;
import java.util.Comparator;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Prediction;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * A mind sent into a body of metal, and brought back. The player takes the shape and the powers of that body; their own lies
 * asleep where they left it, in its armour, and it can be hurt: whoever loses it stays in the machine, and dies with it. From one
 * machine a mind can go straight into another.
 */
public final class SynthMind {

	private static final String TAG = "mcu.own_body";
	public static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	/** Ticks a far place is given to load before the body is said to be gone. */
	private static final int PATIENCE = 400;
	/** Since when each mind has been on its way back. */
	private static final Map<UUID, Integer> WAITING = new HashMap<>();

	private SynthMind() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				OwnBody own = player.getAttached(McuAttachments.OWN_BODY);
				if (own != null && own.isReturning()) comeBack(server, player, own);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !SyntheticBody.is(player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
			OwnBody own = player.getAttached(McuAttachments.OWN_BODY);
			return !(own != null && own.isReturning()) && !SynthBodies.isTravelling(player) && !SynthAbilities.isWeightless(player)
					&& !source.is(DamageTypeTags.IS_DROWNING) && !source.is(DamageTypeTags.IS_FREEZING) && !source.is(DamageTypeTags.IS_FALL);
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof ServerPlayer player) || !SyntheticBody.is(player) || dies(player));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mannequin body && body.entityTags().contains(TAG)) bodyDies(body);
		});
	}

	/** Every {@code period} ticks: metal neither eats nor breathes, and no poison bites it. */
	public static void update(ServerPlayer player) {
		if (!SyntheticBody.is(player)) return;
		SynthLife.update(player);
		player.setAirSupply(player.getMaxAirSupply());
		for (var effect : List.of(MobEffects.POISON, MobEffects.HUNGER, MobEffects.WITHER)) player.removeEffect(effect);
	}

	// ------------------------------------------------------------------------------------------------ going in

	/** @return why not, or null */
	static String obstacle(ServerPlayer player) {
		OwnBody own = player.getAttached(McuAttachments.OWN_BODY);
		if (own != null && own.isReturning() || SynthBodies.isTravelling(player)) return "message.mcu.synth_already";
		if (HulkAbilities.isHulk(player)) return "message.mcu.synth_hulk";
		if (player.isPassenger() || !player.onGround()) return "message.mcu.synth_stand";
		if (MirrorDimension.isMirror(player.level())) return "message.mcu.not_here";
		if (!player.getAttachedOrElse(McuAttachments.UNDER_SUIT, GearContents.EMPTY).equals(GearContents.EMPTY)) return "message.mcu.synth_suit";
		if (Lent.wears(player)) return "message.mcu.suit_ward.lent";
		return null;
	}

	/** False: they stay where they are, and were told why. */
	public static boolean enter(ServerPlayer player, Synthezoid synth) {
		String why = obstacle(player);
		if (why != null) {
			player.sendOverlayMessage(Component.translatable(why));
			return false;
		}
		if (SyntheticBody.is(player)) {
			move(player, synth);
			return true;
		}
		ServerLevel level = player.level();
		Mannequin body = lay(level, player, TAG);
		if (body == null) return false;
		for (EquipmentSlot slot : ARMOR) {
			body.setItemSlot(slot, player.getItemBySlot(slot).copy());
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		HeroProfile profile = HeroPowers.profile(player);
		player.setAttached(McuAttachments.OWN_BODY, new OwnBody(profile, GlobalPos.of(level.dimension(), player.blockPosition()), body.getUUID(),
				player.getHealth() / player.getMaxHealth(), player.getFoodData().getFoodLevel(), OwnBody.ASLEEP));
		Set<String> kept = new HashSet<>(profile.paths());
		kept.retainAll(SyntheticBody.LEARNT);
		player.setAttached(McuAttachments.HERO_PROFILE, new HeroProfile(kept, false, profile.valor()));
		flash(level, body.position());
		possess(player, synth, false);
		player.sendSystemMessage(Component.translatable("message.mcu.synth_entered"));
		return true;
	}

	/** From one machine into another: the first is left standing, their own body sleeps on, or stays lost. */
	private static void move(ServerPlayer player, Synthezoid synth) {
		arrive(player, synth, false);
	}

	/** In that body from now on, near or far. @param destroyed nothing but scrap is left of the one they were in */
	static void arrive(ServerPlayer player, Synthezoid synth, boolean destroyed) {
		boolean ultron = SyntheticBody.isUltron(player) || Infinite.canBe(player);
		flash(player.level(), player.position());
		if (destroyed) Synthezoid.wreck(player.level(), SyntheticBody.of(player), stones(player), player.position());
		else leave(player);
		possess(player, synth, ultron);
		OwnBody own = player.getAttached(McuAttachments.OWN_BODY);
		player.sendSystemMessage(Component.translatable(own == null || own.state() == OwnBody.LOST ? "message.mcu.synth_moved_lost" : "message.mcu.synth_moved"));
	}

	/** The player becomes that body, where it stands. @param ultron whose mind comes: in the body made for Vision he may be the Hexarch, when he wants to */
	private static void possess(ServerPlayer player, Synthezoid synth, boolean ultron) {
		boolean was = synth.kind() == SyntheticBody.INFINITE;
		int kind = was ? SyntheticBody.VISION : synth.kind();
		player.setAttached(McuAttachments.SYNTHETIC, kind);
		Infinite.leave(player);
		player.removeAttached(McuAttachments.BODY_DESTROYED);
		ResolvableProfile face = synth.getAttached(McuAttachments.DISGUISE);
		boolean hides = synth.getAttachedOrElse(McuAttachments.STONES_HIDDEN, false);
		if (kind == SyntheticBody.VISION) VisionStone.enter(player, synth.stones());
		else VisionStone.leave(player);
		if (kind == SyntheticBody.VISION && (ultron || was)) {
			player.setAttached(McuAttachments.ULTRON_WITHIN, true);
			player.sendSystemMessage(Component.translatable("message.mcu.infinite_within"));
		} else {
			player.removeAttached(McuAttachments.ULTRON_WITHIN);
		}
		SynthPaths.keep(player);
		SynthLife.begin(player);
		if (kind == SyntheticBody.VISION && face != null) Disguise.resume(player, face);
		else Disguise.drop(player);
		if (kind == SyntheticBody.VISION && hides) player.setAttached(McuAttachments.STONES_HIDDEN, true);
		else player.removeAttached(McuAttachments.STONES_HIDDEN);
		player.removeAllEffects();
		player.setHealth(Math.max(1f, player.getMaxHealth() * synth.getHealth() / synth.getMaxHealth())); // the bar keeps its proportion when it grows
		ItemStack hammer = synth.getMainHandItem().copy();
		Vec3 at = synth.position();
		float yaw = synth.getYRot();
		SynthBodies.dress(player, synth.look());
		if (synth.hasCustomName()) player.setAttached(McuAttachments.BODY_NAME, synth.getCustomName().getString());
		else player.removeAttached(McuAttachments.BODY_NAME);
		ServerLevel there = (ServerLevel) synth.level();
		synth.discard();
		player.teleportTo(there, at.x, at.y, at.z, Set.of(), yaw, 0f, true);
		if (!hammer.isEmpty()) player.getInventory().placeItemBackInInventory(hammer, Prediction.SERVER_ONLY);
		flash(player.level(), at);
	}

	private static boolean isStoneless(ServerPlayer player) {
		return player.getAttachedOrElse(McuAttachments.STONELESS, false);
	}

	/** Those in the body they are in, one bit each. */
	private static int stones(ServerPlayer player) {
		return Infinite.stones(player).pack();
	}

	/** The machine they were in stays where it is, as worn as they leave it. */
	private static void leave(ServerPlayer player) {
		Synthezoid left = Synthezoid.create(player.level(), SyntheticBody.of(player), player.position(), player.getYRot(), player);
		left.stoneless(isStoneless(player)).look(SynthBodies.look(player)).stones(stones(player));
		// The face it wore, and what it kept out of sight: a body stays as it was made to look.
		if (Disguise.of(player) instanceof ResolvableProfile face) left.setAttached(McuAttachments.DISGUISE, face);
		if (VisionStone.areHidden(player)) left.setAttached(McuAttachments.STONES_HIDDEN, true);
		if (player.getAttached(McuAttachments.BODY_NAME) instanceof String name) left.setCustomName(Component.literal(name));
		left.setHealth(left.getMaxHealth() * player.getHealth() / player.getMaxHealth());
		left.guard();
		SynthBodies.saw(player.level(), left, player.getUUID()); // now: its land may fall asleep before it ticks once
	}

	/** Their own body, asleep on the ground: their face, their armour. */
	public static Mannequin lay(ServerLevel level, ServerPlayer player, String mark) {
		Mannequin body = new Mannequin(EntityTypes.MANNEQUIN, level);
		CompoundTag data = new CompoundTag();
		DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		ResolvableProfile.CODEC.encodeStart(ops, ResolvableProfile.createResolved(player.getGameProfile())).ifSuccess(tag -> data.put("profile", tag));
		data.putString("pose", "sleeping");
		data.putBoolean("immovable", true);
		data.putBoolean("hide_description", true);
		body.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
		body.addTag(mark);
		body.setCustomName(player.getName());
		body.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0f);
		return level.addFreshEntity(body) ? body : null;
	}

	private static void flash(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 50, 0.4, 0.8, 0.4, 0.3);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.7f);
	}

	// ------------------------------------------------------------------------------------------------ coming back

	/** Starts the way home. False: there is no home any more. */
	public static boolean recall(ServerPlayer player) {
		OwnBody own = player.getAttached(McuAttachments.OWN_BODY);
		if (own == null || own.state() == OwnBody.LOST) {
			player.sendOverlayMessage(Component.translatable("message.mcu.body_lost"));
			return false;
		}
		player.setAttached(McuAttachments.OWN_BODY, own.now(OwnBody.WAKING));
		return true;
	}

	/** @return whether they really die: only if there is no body to go back to */
	private static boolean dies(ServerPlayer player) {
		if (leaps(player)) return false;
		OwnBody own = player.getAttached(McuAttachments.OWN_BODY);
		if (own != null && own.state() != OwnBody.LOST) {
			player.setHealth(1f);
			player.setAttached(McuAttachments.OWN_BODY, own.now(OwnBody.FLEEING));
			return false;
		}
		if (SynthBodies.flee(player)) {
			player.setHealth(1f);
			return false;
		}
		perishes(player);
		return true;
	}

	/** No body of theirs was left anywhere. */
	static void perish(ServerPlayer player) {
		player.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE);
	}

	private static void perishes(ServerPlayer player) {
		Synthezoid.wreck(player.level(), SyntheticBody.of(player), stones(player), player.position());
		human(player, player.getAttached(McuAttachments.OWN_BODY));
	}

	/** Ultron is in all of them: when one falls he goes on in the nearest of the others. */
	private static boolean leaps(ServerPlayer player) {
		if (!SyntheticBody.isUltron(player)) return false;
		int ranks = HeroPowers.rank(player, SynthPaths.LEAP);
		Synthezoid next = SynthPaths.drones(player, SynthRules.leapRange(ranks)).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
		if (next == null) return false;
		ServerLevel level = player.level();
		Vec3 at = next.position(), left = player.position();
		float health = SynthRules.leaps(next.getHealth() / next.getMaxHealth(), ranks), yaw = next.getYRot();
		next.discard();
		if (Infinite.is(player)) {
			// The stones are not in all of them.
			Synthezoid.wreck(level, SyntheticBody.INFINITE, stones(player), left);
			player.setAttached(McuAttachments.SYNTHETIC, SyntheticBody.ULTRON);
			Infinite.leave(player);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, left.x, left.y + 1, left.z, 3, 0.3, 0.5, 0.3, 0);
		player.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0f, true);
		player.removeAllEffects();
		player.setHealth(Math.max(1f, player.getMaxHealth() * health));
		flash(level, at);
		player.sendOverlayMessage(Component.translatable("message.mcu.ultron_leaps"));
		return true;
	}

	/** Who they were, with what they have learnt since. */
	private static void human(ServerPlayer player, OwnBody own) {
		HeroProfile now = HeroPowers.profile(player);
		Set<String> paths = new HashSet<>(now.paths());
		if (own != null) paths.addAll(own.profile().paths());
		paths.removeAll(Set.of(SynthPaths.VISION, SynthPaths.ULTRON));
		player.setAttached(McuAttachments.HERO_PROFILE, new HeroProfile(paths, false, now.valor()));
		player.removeAttached(McuAttachments.SYNTHETIC);
		player.removeAttached(McuAttachments.ULTRON_WITHIN);
		Infinite.leave(player);
		SynthLife.end(player);
		VisionStone.leave(player);
		player.removeAttached(McuAttachments.BODY_LOOK);
		player.removeAttached(McuAttachments.BODY_DESTROYED);
		player.removeAttached(McuAttachments.BODY_NAME);
		Disguise.drop(player);
		player.removeAttached(McuAttachments.STONES_HIDDEN);
		player.removeAttached(McuAttachments.OWN_BODY);
		WAITING.remove(player.getUUID());
	}

	private static void comeBack(MinecraftServer server, ServerPlayer player, OwnBody own) {
		ServerLevel there = server.getLevel(own.place().dimension());
		int waited = WAITING.merge(player.getUUID(), 1, Integer::sum) - 1;
		if (there != null && waited % 100 == 0) {
			there.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(own.place().pos()), 2);
		}
		if (there != null && there.getEntity(own.body()) instanceof Mannequin body && body.isAlive()) {
			wake(player, own, there, body);
		} else if (there == null || waited > PATIENCE) {
			WAITING.remove(player.getUUID());
			player.setAttached(McuAttachments.OWN_BODY, own.now(OwnBody.LOST));
			if (own.state() == OwnBody.FLEEING) player.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE);
			else player.sendSystemMessage(Component.translatable("message.mcu.body_lost"));
		} else if (waited == 20) {
			player.sendOverlayMessage(Component.translatable("message.mcu.synth_reaching"));
		}
	}

	private static void wake(ServerPlayer player, OwnBody own, ServerLevel there, Mannequin body) {
		ServerLevel here = player.level();
		flash(here, player.position());
		if (own.state() == OwnBody.FLEEING) Synthezoid.wreck(here, SyntheticBody.of(player), stones(player), player.position());
		else leave(player);
		human(player, own);
		for (EquipmentSlot slot : ARMOR) {
			ItemStack worn = player.getItemBySlot(slot).copy();
			player.setItemSlot(slot, body.getItemBySlot(slot).copy());
			if (!worn.isEmpty()) player.getInventory().placeItemBackInInventory(worn, Prediction.SERVER_ONLY);
		}
		float vigour = Math.min(own.vigour(), body.getHealth() / body.getMaxHealth());
		Vec3 home = body.position();
		float yaw = body.getYRot();
		body.discard();
		player.teleportTo(there, home.x, home.y, home.z, Set.of(), yaw, 0f, true);
		player.removeAllEffects();
		player.setHealth(Math.max(1f, player.getMaxHealth() * vigour));
		player.getFoodData().setFoodLevel(own.food());
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
		flash(there, home);
		player.sendSystemMessage(Component.translatable(own.state() == OwnBody.FLEEING ? "message.mcu.synth_fled" : "message.mcu.synth_back"));
	}

	private static void bodyDies(Mannequin body) {
		ServerLevel level = (ServerLevel) body.level();
		for (EquipmentSlot slot : ARMOR) {
			ItemStack worn = body.getItemBySlot(slot);
			if (!worn.isEmpty()) body.spawnAtLocation(level, worn.copyAndClear());
		}
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			OwnBody own = player.getAttached(McuAttachments.OWN_BODY);
			if (own == null || !own.body().equals(body.getUUID())) continue;
			player.setAttached(McuAttachments.OWN_BODY, own.now(OwnBody.LOST));
			player.sendSystemMessage(Component.translatable("message.mcu.body_dead"));
			if (own.state() == OwnBody.FLEEING) player.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE);
		}
	}

	/** Whether that is the sleeping body of a player: the powers that erase living things spare it, its owner is elsewhere. */
	public static boolean isOwnBody(LivingEntity entity) {
		return entity instanceof Mannequin && entity.entityTags().contains(TAG);
	}
}
