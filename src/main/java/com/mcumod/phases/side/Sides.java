package com.mcumod.phases.side;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.entity.Trooper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

/** The one place that says who is whose foe, on both sides of the game. The rules themselves are in {@link SideRules}. */
public final class Sides {

	/** On a player who chose. Everybody is told: who shoots at whom is seen by all. Survives death. */
	private static final AttachmentType<Allegiance> ALLEGIANCE = AttachmentRegistry.create(McuMod.id("allegiance"),
			b -> b.persistent(Allegiance.CODEC).copyOnDeath().syncWith(Allegiance.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private Sides() {
	}

	public static void register() {
		Reprisals.register();
		Duels.register();
		SideCommands.register();
	}

	// ------------------------------------------------------------------------------------------------ who is who

	public static Allegiance of(Player player) {
		return player.getAttachedOrElse(ALLEGIANCE, Allegiance.NONE);
	}

	public static Side side(Player player) {
		return of(player).side();
	}

	/** Two players on opposed sides. Whether they may hurt each other is for the server to say: {@link Player#canHarmPlayer}. */
	public static boolean areFoes(Player one, Player other) {
		return SideRules.areFoes(side(one), side(other));
	}

	/** Whether the people of that side shoot that player on sight. False for those of nobody's side: they have reasons of their own. */
	public static boolean shoots(Side side, Player player) {
		return side != Side.FREE && SideRules.shoots(side, side(player), Reprisals.against(player, side));
	}

	public static boolean areFoes(Trooper one, Player player) {
		return shoots(one.side(), player);
	}

	/** Soldiers of the side of that player, unless they hold something against them or follow somebody else's will. */
	public static boolean areComrades(Entity one, Player player) {
		return one instanceof Trooper trooper && trooper.side() != Side.FREE && MindControl.masterOf(trooper) == null
				&& SideRules.areComrades(trooper.side(), side(player), Reprisals.against(player, trooper.side()));
	}

	/** Whether they leave that one alone, and are left alone: a player of their side, or whatever belongs to one. */
	public static boolean spares(Trooper one, Entity other) {
		if (one.side() == Side.FREE) return false;
		return (other instanceof OwnableEntity pet ? pet.getOwner() : other) instanceof Player player && areComrades(one, player);
	}

	// ------------------------------------------------------------------------------------------------ joining and leaving

	private static long time(ServerPlayer player) {
		return player.level().getServer().overworld().getGameTime();
	}

	/** Their own choice: once a day, and what the old side thought of them is lost. {@link Side#FREE} to leave. @return why not, or null */
	public static String join(ServerPlayer player, Side side) {
		Allegiance now = of(player);
		if (now.side() == side) return "message.mcu.side.already";
		if (!SideRules.mayChange(now, time(player))) return "message.mcu.side.too_soon";
		player.setAttached(ALLEGIANCE, SideRules.join(side, time(player)));
		com.mcumod.phases.contract.Squads.betrayed(player, now.side());
		return null;
	}

	/** More of it, or less. Below zero they are cast out, and told. Nothing for those on nobody's side. */
	public static void trust(ServerPlayer player, int delta) {
		Allegiance before = of(player), after = SideRules.trust(before, delta);
		if (after.equals(before)) return;
		player.setAttached(ALLEGIANCE, after);
		if (after.side() != before.side()) player.sendOverlayMessage(Component.translatable("message.mcu.side.expelled." + before.side().id()));
	}

	/** For operators: whatever the day, as if they had never been anywhere else. */
	static void place(ServerPlayer player, Side side) {
		Reprisals.forgive(player);
		if (side == Side.FREE) player.removeAttached(ALLEGIANCE);
		else player.setAttached(ALLEGIANCE, new Allegiance(side, 0, Allegiance.NEVER));
	}
}
