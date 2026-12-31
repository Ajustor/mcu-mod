package com.mcumod.phases.story.item;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.Vanish;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase2.synth.SynthMind;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.entity.Loki;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What the horned helmet lets one do: leave a double of oneself where one stands, and not be seen for a moment. The double fools
 * whatever was hunting its owner, until the first blow. It carries nothing real, and no save ever keeps it.
 */
public final class Illusion extends PlayerAbility {

	public static final AbilityId ID = AbilityId.mcu("illusion");
	/** Ticks one stays hidden, and the double stands. */
	public static final int HIDDEN = 100, STANDS = 180;
	private static final double LURES = 20;
	private static final int REST = 400, PRIORITY = 25;
	private static final String TAG = "mcu.illusion";
	private static final EquipmentSlot[] SHOWN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

	private record Cast(Mannequin body, int until, int hidden) {
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	/** The one being made is not known yet when it enters the world. */
	private static boolean casting;

	private Illusion() {
		super(ID, null, new AbilityCost(ResourceType.STAMINA, 30f, 0f, REST));
	}

	public static void register() {
		McuCore.ABILITIES.register(new Illusion());
		// Behind everything else on that place, a suit, a spell or the Bifrost: the skill screen then puts it wherever one likes.
		McuCore.INPUT_ROUTER.register(PRIORITY, (caster, slot) -> caster.handle(Player.class).filter(player -> slot == ActionSlot.SLOT_6 && wearsHelmet(player))
				.map(player -> new AbilityProvider.Grant(ID, AbilitySource.RELIC, 1)));
		ServerTickEvents.END_SERVER_TICK.register(server -> CASTS.entrySet().removeIf(one -> {
			ServerPlayer player = server.getPlayerList().getPlayer(one.getKey());
			return isOver(player, one.getValue(), server.getTickCount());
		}));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof Mannequin body) || !body.entityTags().contains(TAG)) return true;
			dissolve(body);
			return false;
		});
		// Saved with its chunk while nobody looked, or left by a server that stopped.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mannequin body && body.entityTags().contains(TAG) && !casting && CASTS.values().stream().noneMatch(c -> c.body() == body)) body.discard();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(cast -> cast.body().discard());
			CASTS.clear();
		});
	}

	public static Item helmet() {
		return Phase1Items.piece(Phase3Suits.LOKI, SuitPiece.HELMET);
	}

	public static boolean wearsHelmet(Player player) {
		return player.getItemBySlot(EquipmentSlot.HEAD).is(helmet()) || Gear.wears(player, helmet());
	}

	/** Hidden by this, whatever they know of hiding. */
	public static boolean hides(Player player) {
		Cast cast = CASTS.get(player.getUUID());
		return cast != null && player.level().getServer() != null && player.level().getServer().getTickCount() < cast.hidden();
	}

	@Override
	protected boolean canUse(Player player) {
		return wearsHelmet(player) && !HeroPowers.profile(player).transformed() && !Vanish.is(player); // one way of not being seen at a time
	}

	@Override
	protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
		casting = true;
		Mannequin body = SynthMind.lay(level, player, TAG);
		casting = false;
		if (body == null) return false;
		body.setPose(player.isCrouching() ? Pose.CROUCHING : Pose.STANDING);
		body.setCustomName(null);
		body.setYHeadRot(player.getYHeadRot());
		body.setYBodyRot(player.yBodyRot);
		for (EquipmentSlot slot : SHOWN) body.setItemSlot(slot, player.getItemBySlot(slot).copy());
		if (body.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) body.setItemSlot(EquipmentSlot.HEAD, new ItemStack(helmet()));
		int now = level.getServer().getTickCount();
		Cast old = CASTS.put(player.getUUID(), new Cast(body, now + (HeroPowers.has(player, LokiPath.PATH) ? STANDS * 3 / 2 : STANDS), now + HIDDEN));
		if (old != null) dissolve(old.body());
		player.setAttached(McuAttachments.STEALTH, true);
		fool(player, body);
		shimmer(level, body);
		level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.9f, 1.1f);
		return true;
	}

	/**
	 * Those who hunt the owner go for the double, and so do monsters who have lost them: by themselves they only look for players.
	 * Strong minds see through it.
	 */
	private static void fool(ServerPlayer player, Mannequin body) {
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(32), m -> !m.is(MindControl.STRONG_MINDS))) {
			boolean lost = mob.getTarget() == null && mob instanceof Enemy && mob.distanceTo(body) < LURES && mob.canAttack(body) && mob.hasLineOfSight(body) && !Sides.areComrades(mob, player);
			if (mob.getTarget() == player || lost) mob.setTarget(body);
		}
	}

	private static boolean isOver(ServerPlayer player, Cast cast, int now) {
		Mannequin body = cast.body();
		if (player != null && now == cast.hidden() && AgentAbilities.isHidden(player)) AgentAbilities.reveal(player);
		if (player == null || player.level() != body.level() || now >= cast.until()) dissolve(body);
		else if (!body.isRemoved() && now % 5 == 0 && AgentAbilities.isHidden(player)) fool(player, body);
		return body.isRemoved() && (player == null || now >= cast.hidden());
	}

	private static void dissolve(Entity body) {
		if (body.isRemoved()) return;
		if (body.level() instanceof ServerLevel level) {
			shimmer(level, body);
			level.playSound(null, body.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.6f, 1.6f);
		}
		body.discard();
	}

	private static void shimmer(ServerLevel level, Entity around) {
		level.sendParticles(new DustParticleOptions(Loki.GREEN, 1.4f), around.getX(), around.getY() + 1, around.getZ(), 30, 0.35, 0.8, 0.35, 0);
	}
}
