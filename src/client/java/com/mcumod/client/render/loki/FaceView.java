package com.mcumod.client.render.loki;

import com.mcumod.McuMod;
import com.mcumod.phases.loki.Face;
import com.mcumod.phases.loki.LokiAttachments;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Draws somebody who has borrowed a look: a creature that is nowhere in the world, moved as they move. */
public final class FaceView {

	/** @param body null when it could not be made: they are then drawn as themselves */
	private record Stand(Face face, LivingEntity body) {
	}

	private static final Map<Player, Stand> STANDS = new WeakHashMap<>();

	private FaceView() {
	}

	static void forget() {
		STANDS.clear();
	}

	/** Who is drawn in place of that one; the very same nearly always. */
	public static Entity of(Entity entity, float partial) {
		if (!(entity instanceof Player player) || !(player.level() instanceof ClientLevel level)) return entity;
		Face face = player.getAttached(LokiAttachments.FACE);
		if (face == null) {
			STANDS.remove(player);
			return entity;
		}
		Stand stand = STANDS.get(player);
		if (stand == null || stand.face.since() != face.since() || stand.body != null && stand.body.level() != level) STANDS.put(player, stand = new Stand(face, make(level, face, player)));
		if (stand.body == null) return entity;
		place(stand.body, player);
		return stand.body;
	}

	/** It cannot be drawn after all: not tried again. */
	public static void failed(Entity entity, Throwable why) {
		if (!(entity instanceof Player player) || !(STANDS.get(player) instanceof Stand stand)) return;
		McuMod.LOGGER.warn("Cannot draw somebody as {}", stand.face.type(), why);
		STANDS.put(player, new Stand(stand.face, null));
	}

	private static LivingEntity make(ClientLevel level, Face face, Player as) {
		try {
			if (!(face.entity().create(level, EntitySpawnReason.LOAD) instanceof LivingEntity body)) return null;
			body.setId(as.getId()); // whoever draws it asks for one, and the game stops at a creature without
			body.setItemSlot(EquipmentSlot.MAINHAND, face.held().copy());
			return body;
		} catch (RuntimeException e) {
			McuMod.LOGGER.warn("Cannot make a {}", face.type(), e);
			return null;
		}
	}

	private static void place(LivingEntity body, Player as) {
		body.setPos(as.getX(), as.getY(), as.getZ());
		body.xo = body.xOld = as.xo;
		body.yo = body.yOld = as.yo;
		body.zo = body.zOld = as.zo;
		body.setYRot(as.getYRot());
		body.yRotO = as.yRotO;
		body.setXRot(as.getXRot());
		body.xRotO = as.xRotO;
		body.yBodyRot = as.yBodyRot;
		body.yBodyRotO = as.yBodyRotO;
		body.yHeadRot = as.yHeadRot;
		body.yHeadRotO = as.yHeadRotO;
		body.hurtTime = as.hurtTime;
		body.hurtDuration = as.hurtDuration;
		body.setOnGround(as.onGround());
	}

	/** Its legs go as fast as theirs. */
	static void tick() {
		STANDS.forEach((player, stand) -> {
			if (stand.body == null) return;
			stand.body.tickCount = player.tickCount;
			double far = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
			stand.body.walkAnimation.update(Math.min(1f, (float) far * 4), 0.4f, stand.body.isBaby() ? 3 : 1);
		});
	}
}
