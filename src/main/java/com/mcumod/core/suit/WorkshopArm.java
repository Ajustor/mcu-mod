package com.mcumod.core.suit;

import org.joml.Vector3f;

/**
 * An arm of the workshop: a foot, two bones and a hand, whose lengths never change. Any machine may use it, it only knows where its foot is
 * and what it is told to reach. In blocks, y up. No Minecraft types, unit-tested.
 *
 * @param reached whether the hand is where it was told to be; if not, the arm is stretched towards it
 */
public record WorkshopArm(Vector3f foot, Vector3f elbow, Vector3f wrist, Vector3f tip, boolean reached) {

	/** @param upper from the foot to the elbow @param fore from the elbow to the wrist @param hand from the wrist to the tip */
	public record Build(float upper, float fore, float hand) {
	}

	/**
	 * @param out     from the tip back to the wrist
	 * @param towards the side the elbow goes to
	 */
	public static WorkshopArm reach(Build build, Vector3f foot, Vector3f tip, Vector3f out, Vector3f towards) {
		Vector3f wrist = new Vector3f(out).normalize(build.hand).add(tip), line = new Vector3f(wrist).sub(foot);
		float far = line.length(), most = build.upper + build.fore, least = Math.abs(build.upper - build.fore);
		float reach = Math.max(least + 1e-4f, Math.min(most - 1e-4f, far));
		Vector3f along = far < 1e-5f ? new Vector3f(0f, 1f, 0f) : line.div(far);
		// How far along that line the elbow is, then how far aside.
		float before = (reach * reach + build.upper * build.upper - build.fore * build.fore) / (2f * reach);
		float aside = (float) Math.sqrt(Math.max(0f, build.upper * build.upper - before * before));
		Vector3f side = new Vector3f(towards).sub(new Vector3f(along).mul(towards.dot(along)));
		if (side.lengthSquared() < 1e-8f) side.set(along.y, along.z, along.x).sub(new Vector3f(along).mul(along.y * along.x + along.z * along.y + along.x * along.z));
		Vector3f elbow = new Vector3f(along).mul(before).add(side.normalize(aside)).add(foot);
		Vector3f end = new Vector3f(along).mul(reach).add(foot);
		return new WorkshopArm(foot, elbow, end, new Vector3f(tip).sub(wrist).add(end), Math.abs(reach - far) < 1e-3f);
	}
}
