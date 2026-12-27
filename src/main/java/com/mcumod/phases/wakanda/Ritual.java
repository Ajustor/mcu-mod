package com.mcumod.phases.wakanda;

import com.mcumod.McuMod;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The challenge, in the circle under the falls. One against one, bare of armour and of powers; nobody else's blows count; the blow that
 * would kill ends it instead; out of the circle is out of the fight. Nothing of it is saved: whoever leaves gives up.
 */
public final class Ritual {

	/** Of the circle; a step in the water around it is one too many. */
	public static final double RADIUS = WakandaPlan.ARENA_RADIUS + 0.5;
	private static final double OUT = RADIUS + 1.1;
	private static final int COUNTDOWN = 60, ASKED = 300;
	/** Before there is something to win again: three days. */
	private static final long PRIZE = 72000;
	/** Most that one blow of the challenger counts for, and what the other one still has when yielding. */
	private static final float HARDEST = 9, YIELDS = 4;

	/** What a player did there. @param next when there is something to win again */
	private record Record(int wins, long next) {
		static final Codec<Record> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("wins").forGetter(Record::wins), Codec.LONG.fieldOf("next").forGetter(Record::next)).apply(i, Record::new));
	}

	private static final AttachmentType<Record> RECORD = AttachmentRegistry.create(McuMod.id("wakanda_challenge"), b -> b.persistent(Record.CODEC).copyOnDeath());

	private static final class Duel {
		final ServerLevel level;
		final UUID challenger;
		final Wakandan other;
		final Vec3 middle;
		final float health;
		int clock;

		Duel(ServerPlayer challenger, Wakandan other, Vec3 middle) {
			this.level = challenger.level();
			this.challenger = challenger.getUUID();
			this.other = other;
			this.middle = middle;
			this.health = challenger.getHealth();
		}

		ServerPlayer player() {
			return level.getServer().getPlayerList().getPlayer(challenger);
		}
	}

	private static final List<Duel> DUELS = new ArrayList<>();
	private static final Map<UUID, Integer> ASKING = new HashMap<>();

	private Ritual() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Duel duel : List.copyOf(DUELS)) tick(duel);
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(Ritual::mayBeHurt);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			DUELS.clear();
			ASKING.clear();
		});
	}

	// ------------------------------------------------------------------------------------------------ what others ask

	private static Duel of(Entity one) {
		for (Duel duel : DUELS) if (duel.other == one || duel.challenger.equals(one.getUUID())) return duel;
		return null;
	}

	public static boolean isFighting(Entity one) {
		return !DUELS.isEmpty() && of(one) != null;
	}

	/** The countdown is over. */
	public static boolean isOn(Wakandan other) {
		Duel duel = of(other);
		return duel != null && duel.clock >= COUNTDOWN;
	}

	public static ServerPlayer challenger(Wakandan other) {
		Duel duel = of(other);
		return duel == null ? null : duel.player();
	}

	public static Vec3 middle(Wakandan other) {
		Duel duel = of(other);
		return duel == null ? null : duel.middle;
	}

	// ------------------------------------------------------------------------------------------------ before

	/** Somebody speaks to the master of the circle. @return whether that was about the challenge */
	public static boolean ask(ServerPlayer player, Wakandan master) {
		Component name = master.getDisplayName();
		WakandaCities.City city = WakandaCities.around(player.level(), master.blockPosition());
		if (city == null) return false;
		Vec3 middle = Vec3.atBottomCenterOf(city.at(WakandaPlan.ARENA[0], WakandaPlan.ARENA[1], WakandaPlan.ARENA[2]));
		int now = player.level().getServer().getTickCount();
		if (now - ASKING.getOrDefault(player.getUUID(), -ASKED) >= ASKED) {
			ASKING.put(player.getUUID(), now);
			if (Stories.giveOnce(player, "mcu:met_mbaku")) for (int i = 0; i < 3; i++) Stories.hear(player, name, "message.mcu.wakanda.mbaku.first." + i);
			else Stories.hear(player, name, "message.mcu.wakanda.mbaku." + player.getRandom().nextInt(4));
			player.sendOverlayMessage(Component.translatable("message.mcu.challenge_ask"));
			return true;
		}
		Wakandan other = kingsTurn(player) ? king(player.level(), city) : master;
		String refused = DUELS.stream().anyMatch(duel -> duel.level == player.level() && duel.middle.equals(middle)) ? "busy" : !bare(player) ? "armour"
				: player.isCreative() || flat(player.position(), middle) > RADIUS ? "outside" : player.getHealth() < player.getMaxHealth() * 0.6f ? "hurt" : other == null ? "busy" : null;
		if (refused != null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.challenge_" + refused));
			return true;
		}
		ASKING.remove(player.getUUID());
		begin(player, other, middle);
		return true;
	}

	/** Whether that player ever won it. */
	public static boolean hasWon(ServerPlayer player) {
		Record record = player.getAttached(RECORD);
		return record != null && record.wins() > 0;
	}

	/** Whoever beat the one meets the other next. */
	private static boolean kingsTurn(ServerPlayer player) {
		Record record = player.getAttached(RECORD);
		return record != null && record.wins() % 2 == 1;
	}

	private static Wakandan king(ServerLevel level, WakandaCities.City city) {
		return level.getEntitiesOfClass(Wakandan.class, AABB.ofSize(Vec3.atCenterOf(city.middle()), 130, 90, 130),
				w -> w.getType() == WakandaEntities.TCHALLA && w.isAlive() && !isFighting(w)).stream().findFirst().orElse(null);
	}

	private static boolean bare(ServerPlayer player) {
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (!player.getItemBySlot(slot).isEmpty()) return false;
		return !HeroPowers.profile(player).transformed();
	}

	private static double flat(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	private static void begin(ServerPlayer player, Wakandan other, Vec3 middle) {
		DUELS.add(new Duel(player, other, middle));
		other.setHealth(other.getMaxHealth());
		// Face to face across the circle.
		Vec3 from = player.position().subtract(middle).multiply(1, 0, 1);
		from = from.length() < 1 ? new Vec3(-1, 0, 1).normalize() : from.normalize();
		Vec3 mine = middle.add(from.scale(4)), theirs = middle.subtract(from.scale(4));
		float yaw = (float) Math.toDegrees(Math.atan2(from.x, -from.z));
		player.connection.teleport(mine.x, mine.y, mine.z, yaw, 0);
		other.teleportTo(theirs.x, theirs.y, theirs.z);
		other.setYHeadRot(yaw + 180);
		other.setYBodyRot(yaw + 180);
		tell(player.level(), middle, Component.translatable("message.mcu.challenge_begins", player.getDisplayName(), other.getDisplayName()));
		player.level().playSound(null, middle.x, middle.y, middle.z, SoundEvents.RAID_HORN.value(), SoundSource.NEUTRAL, 3, 0.8f);
	}

	private static void tell(ServerLevel level, Vec3 middle, Component what) {
		for (ServerPlayer player : level.players()) if (player.position().distanceTo(middle) < 40) player.sendSystemMessage(what);
	}

	// ------------------------------------------------------------------------------------------------ during

	private static void tick(Duel duel) {
		ServerPlayer player = duel.player();
		if (player == null || !player.isAlive() || player.level() != duel.level || !duel.other.isAlive()) {
			end(duel, null);
			return;
		}
		if (duel.clock < COUNTDOWN && duel.clock % 20 == 0) {
			player.sendOverlayMessage(Component.translatable("message.mcu.challenge_count", (COUNTDOWN - duel.clock) / 20));
			duel.level.playSound(null, duel.middle.x, duel.middle.y, duel.middle.z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.NEUTRAL, 2, 0.8f);
		}
		if (duel.clock == COUNTDOWN) player.sendOverlayMessage(Component.translatable("message.mcu.challenge_fight"));
		duel.clock++;
		boolean out = flat(player.position(), duel.middle) > OUT || Math.abs(player.getY() - duel.middle.y) > 5;
		if (out || !bare(player) || player.isCreative() || player.isSpectator()) lose(duel, player, out ? "out" : "armour_on");
	}

	/** Only the blows of the other one reach the challenger, and never the last. */
	private static boolean mayBeHurt(LivingEntity victim, DamageSource source, float amount) {
		if (DUELS.isEmpty() || !(victim instanceof ServerPlayer player)) return true;
		Duel duel = of(player);
		if (duel == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
		if (source.getEntity() != duel.other || duel.clock < COUNTDOWN) return false;
		if (player.getHealth() + player.getAbsorptionAmount() - amount > 1) return true;
		lose(duel, player, "beaten");
		return false;
	}

	/** What a blow counts for the one who defends the circle: nothing if it is not the challenger's own hand. */
	public static float blow(Wakandan other, DamageSource source, float amount) {
		Duel duel = of(other);
		if (duel == null || duel.clock < COUNTDOWN || source.getEntity() != duel.player() || source.getDirectEntity() != source.getEntity()) return 0;
		float blow = Math.min(amount, HARDEST);
		if (other.getHealth() - blow > YIELDS) return blow;
		win(duel, duel.player());
		return 0;
	}

	/** Unloaded, or taken away. */
	public static void gone(Wakandan other) {
		if (DUELS.isEmpty()) return;
		Duel duel = of(other);
		if (duel != null) end(duel, duel.player());
	}

	// ------------------------------------------------------------------------------------------------ after

	private static void end(Duel duel, ServerPlayer player) {
		DUELS.remove(duel);
		duel.other.setHealth(duel.other.getMaxHealth());
		if (player == null || !player.isAlive()) return;
		player.setHealth(Math.max(player.getHealth(), duel.health));
		player.clearFire();
	}

	private static void lose(Duel duel, ServerPlayer player, String why) {
		end(duel, player);
		if (why.equals("beaten")) Combat.knock(player, player.position().subtract(duel.other.position()), 0.4, 0.2);
		player.sendOverlayMessage(Component.translatable("message.mcu.challenge_" + why));
		tell(duel.level, duel.middle, Component.translatable("message.mcu.challenge_lost", duel.other.getDisplayName()));
		Stories.hear(player, duel.other.getDisplayName(), "message.mcu.wakanda.challenge.lost");
		duel.level.playSound(null, duel.middle.x, duel.middle.y, duel.middle.z, SoundEvents.RAID_HORN.value(), SoundSource.NEUTRAL, 2, 0.6f);
	}

	private static void win(Duel duel, ServerPlayer player) {
		end(duel, player);
		Record before = player.getAttachedOrElse(RECORD, new Record(0, 0));
		long now = duel.level.getGameTime();
		boolean prize = now >= before.next();
		player.setAttached(RECORD, new Record(before.wins() + 1, prize ? now + PRIZE : before.next()));
		tell(duel.level, duel.middle, Component.translatable("message.mcu.challenge_won", player.getDisplayName()));
		Stories.hear(player, duel.other.getDisplayName(), prize ? "message.mcu.wakanda.challenge.won" : "message.mcu.wakanda.challenge.won_again");
		if (before.wins() == 0) Stories.hear(player, duel.other.getDisplayName(), "message.mcu.wakanda.challenge.king");
		Vec3 at = player.position();
		duel.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 1, at.z, 40, 0.4, 0.8, 0.4, 0.3);
		duel.level.playSound(null, at.x, at.y, at.z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1, 1);
		if (!prize) return;
		LootParams params = new LootParams.Builder(duel.level).withParameter(LootContextParams.ORIGIN, at).withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.GIFT);
		for (ItemStack stack : duel.level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("gameplay/wakanda_challenge"))).getRandomItems(params)) {
			player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
		}
	}

}
