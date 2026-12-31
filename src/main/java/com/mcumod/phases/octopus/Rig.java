package com.mcumod.phases.octopus;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.phases.octopus.ArmTasks.Job;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** All that goes on with the arms of one player, for as long as they are that body in that world. Server only: see {@link OctopusPowers}. */
final class Rig {

	/** A claw on its way. @param target null for whatever is there by then */
	record Blow(int arm, long starts, LivingEntity target, Vec3 at, float damage, Job job, boolean[] sent) {

		long lands() {
			return starts + ArmMotion.DRAWN + ArmMotion.THROWN;
		}
	}

	final ServerPlayer player;
	final ServerLevel level;
	final ArmTasks tasks = new ArmTasks();
	/** Energy spent little by little, not taken from the battery yet. */
	float owed;
	/** Anything of theirs is going on: something to end. */
	boolean active;

	/** How much of them is out of the harness: they do nothing before all of it is. And what they do then, or null. */
	float out;
	Runnable asked;
	/** They go in once their wearer is on the ground; two of them cross once they are out. */
	boolean stows, crosses;

	final List<Blow> blows = new ArrayList<>();
	/** Before then no other strike: a row of four takes longer than its key. */
	long nextStrike;

	/** The arm that holds, and whom, or what. Pulled from then on, and let go of then. */
	int claw = ArmTasks.NONE;
	LivingEntity held;
	ItemEntity item;
	long pulls, lets;
	/** The way they are given, when they are a player. */
	final HeldLead lead = new HeldLead();
	int far;
	/** Squeezed until then; swung since then. */
	long squeezed, swung = -1;

	/** Carried, being put down, or neither. */
	final LiftCheck check = new LiftCheck();
	ArmMode stance = ArmMode.REST;
	int stands;

	/** What each claw went to stop. */
	final Projectile[] watched = new Projectile[ArmChain.ARMS];

	/** Digs until then; when each claw strikes next; and in what order they began. */
	long digs;
	final long[] picks = new long[ArmChain.ARMS];

	/** Two of them fight until then, and the next blow. */
	long free, nextFree;
	/** What a claw brings back. */
	ItemEntity fetched;
	long pullsItem;

	Rig(ServerPlayer player) {
		this.player = player;
		this.level = player.level();
	}

	/** Whether they can do that now. If they are in the harness they come out, fast, and it is cast again once they are there. */
	boolean isOut(AbilityId id, AbilityContext ctx) {
		if (out >= 1f) return true;
		hurry();
		asked = () -> McuCore.PIPELINE.cast(id, ctx);
		return false;
	}

	/** Somebody needs them now. */
	void hurry() {
		stows = false;
		OctopusPowers.stow(this, ArmsStow.RUSH);
	}

	long now() {
		return level.getGameTime();
	}

	/** That arm goes back to what all of them do. */
	void release(int arm) {
		if (arm == ArmTasks.NONE) return;
		tasks.drop(arm);
		OctopusArms.release(player, arm);
	}

	/** Those that do that job. */
	void release(Job job) {
		for (int i = 0; i < ArmChain.ARMS; i++) if (tasks.job(i) == job) release(i);
	}

	/** Out of the battery when it adds up to something: each time, its wearer is told. */
	void drain(float cost) {
		owed += cost;
	}

	void forget() {
		tasks.clear();
		blows.clear();
		Arrays.fill(picks, 0);
		Arrays.fill(watched, null);
		claw = ArmTasks.NONE;
		held = null;
		item = fetched = null;
		squeezed = digs = free = 0;
		swung = -1;
		stance = ArmMode.REST;
		stands = 0;
		check.forget();
		asked = null;
		crosses = false;
	}
}
