package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Those a side sends after somebody who went over to the other: one squad, a little later, wherever they are out in the open by then. */
public final class Squads {

	/**
	 * @param by     the side that was left
	 * @param due    the game time from which they come
	 * @param until  the game time at which they leave, 0 as long as nobody came
	 * @param sent   how many came
	 * @param people those of them who are alive
	 */
	record Squad(UUID id, UUID traitor, Side by, long due, long until, int sent, List<UUID> people) {
		static final Codec<Squad> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Squad::id),
				UUIDUtil.CODEC.fieldOf("traitor").forGetter(Squad::traitor),
				Codec.STRING.xmap(Side::of, Side::id).fieldOf("by").forGetter(Squad::by),
				Codec.LONG.fieldOf("due").forGetter(Squad::due),
				Codec.LONG.optionalFieldOf("until", 0L).forGetter(Squad::until),
				Codec.INT.optionalFieldOf("sent", 0).forGetter(Squad::sent),
				UUIDUtil.CODEC.listOf().optionalFieldOf("people", List.of()).forGetter(Squad::people)).apply(i, Squad::new));

		boolean isHere() {
			return until != 0;
		}

		Squad with(UUID one, long until) {
			List<UUID> all = new ArrayList<>(people);
			all.add(one);
			return new Squad(id, traitor, by, due, until, sent + 1, List.copyOf(all));
		}

		Squad without(UUID one) {
			return new Squad(id, traitor, by, due, until, sent, people.stream().filter(other -> !other.equals(one)).toList());
		}
	}

	/** On the overworld: those on their way, and those who are there. */
	private static final AttachmentType<List<Squad>> SQUADS = AttachmentRegistry.create(McuMod.id("squads"), b -> b.persistent(Squad.CODEC.listOf()));
	/** Ticks between two of them; how far from the traitor they come from, and from how far they see them. */
	private static final int PACE = 5;
	private static final double FROM = 26, UNTIL = 60, SEES = 48;

	private Squads() {
	}

	static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (Universes.is(level, Level.OVERWORLD) && level.getGameTime() % PACE == 0) for (Squad squad : all(level)) tick(level, squad);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim.level().getServer() == null) return;
			if (!(victim.level() instanceof ServerLevel here)) return;
			ServerLevel level = Universes.get(here, Level.OVERWORLD);
			for (Squad squad : all(level)) {
				// They have what they came for; or none of them is left.
				if (victim.getUUID().equals(squad.traitor()) && squad.isHere()) set(level, squad, null);
				else if (squad.people().contains(victim.getUUID())) {
					Squad left = squad.without(victim.getUUID());
					set(level, squad, left.people().isEmpty() && left.sent() >= SquadRules.COUNT ? null : left);
				}
			}
		});
	}

	private static List<Squad> all(ServerLevel level) {
		return level.getAttachedOrElse(SQUADS, List.of());
	}

	private static void set(ServerLevel level, Squad before, Squad after) {
		List<Squad> all = new ArrayList<>(all(level));
		all.removeIf(one -> one.id().equals(before.id()));
		if (after != null) all.add(after);
		if (all.isEmpty()) level.removeAttached(SQUADS);
		else level.setAttached(SQUADS, List.copyOf(all));
	}

	/** Whether that one belongs to a squad that is still about. */
	static boolean has(ServerLevel level, UUID squad, UUID one) {
		return squad != null && all(Universes.get(level, Level.OVERWORLD)).stream().anyMatch(other -> other.id().equals(squad) && other.people().contains(one));
	}

	/** They changed sides, by their own choice. Whoever the new one had sent after them is called back: see {@link SquadRules#isWanted}. */
	public static void betrayed(ServerPlayer player, Side before) {
		if (!SquadRules.betrays(before, Sides.side(player))) return;
		ServerLevel level = Universes.get(player.level(), Level.OVERWORLD);
		Squad squad = new Squad(UUID.randomUUID(), player.getUUID(), before, SquadRules.due(level.getGameTime(), level.getRandom().nextDouble()), 0, 0, List.of());
		set(level, squad, squad);
	}

	private static void tick(ServerLevel level, Squad squad) {
		ServerPlayer traitor = level.getServer().getPlayerList().getPlayer(squad.traitor());
		long now = level.getGameTime();
		if (traitor != null && !SquadRules.isWanted(squad.by(), Sides.side(traitor)) || squad.isHere() && (now >= squad.until() || level.getDifficulty() == Difficulty.PEACEFUL)) {
			set(level, squad, null);
			return;
		}
		if (traitor == null || now < squad.due() || traitor.level() != level || !Stories.takesPart(traitor)) return;
		if (squad.sent() < SquadRules.COUNT && mayCome(level, traitor)) {
			Vec3 at = Sites.unseen(level, traitor.blockPosition(), 0, Math.PI, FROM, UNTIL);
			if (at != null && type(squad).create(level, EntitySpawnReason.EVENT) instanceof Mob one) {
				one.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
				one.setPersistenceRequired();
				one.setHomeTo(traitor.blockPosition(), 8);
				// Where one of them may not be, the others need not try.
				if (!level.addFreshEntity(one)) {
					set(level, squad, null);
					return;
				}
				set(level, squad, squad.with(one.getUUID(), squad.isHere() ? squad.until() : now + SquadRules.STAYS));
				Crew.tag(level, one, squad.id());
				one.setTarget(traitor);
				if (!squad.isHere()) {
					String key = "alert.mcu.squad." + squad.by().id();
					Alerts.send(traitor, new Alert(Component.translatable(key), Component.translatable(key + ".text"), Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 100));
				}
			}
		}
		if (now % 20 != 0) return;
		for (UUID person : squad.people()) {
			if (!(level.getEntity(person) instanceof Mob one)) continue;
			one.setHomeTo(traitor.blockPosition(), 8);
			if (one.getTarget() == null && one.distanceTo(traitor) < SEES && one.canAttack((LivingEntity) traitor)) one.setTarget(traitor);
		}
	}

	/** Out in the open, far from where the world begins, from beds and from all that goes on; and not after whoever builds: they wait for them to play again. */
	private static boolean mayCome(ServerLevel level, ServerPlayer traitor) {
		return !traitor.isCreative() && level.getDifficulty() != Difficulty.PEACEFUL && level.canSeeSky(traitor.blockPosition()) && Sites.isClear(level, traitor.getX(), traitor.getZ());
	}

	private static EntityType<?> type(Squad squad) {
		return squad.by() == Side.SHIELD ? StoryEntities.SHIELD_AGENT : squad.sent() == 0 ? StoryEntities.HYDRA_OFFICER : StoryEntities.HYDRA_RIFLEMAN;
	}
}
