package com.mcumod.client.render.portal;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/** Projection whose near plane is the portal itself, so that nothing standing behind the exit hides the view. */
final class PortalLens {

	private PortalLens() {
	}

	/**
	 * @param lens      projection of the main view, with the game's reversed depth (near = 1)
	 * @param plane     exit plane in view space, positive on the visible side
	 * @param zeroToOne whether far is at depth 0 (else -1)
	 */
	static Matrix4f clip(Matrix4fc lens, Vector4f plane, boolean zeroToOne) {
		// Kept points satisfy z <= w (near) and z >= far * w: put the near plane on `plane`, and turn the far one as
		// little as possible by making it touch the corner of the frustum the plane leans towards.
		float far = zeroToOne ? 0f : -1f;
		Matrix4f inverse = new Matrix4f(lens).invert();
		Vector4f clipPlane = inverse.transformTranspose(new Vector4f(plane));
		// An infinitely far corner has w = 0, which is fine here: only ratios matter.
		Vector4f corner = inverse.transform(new Vector4f(Math.signum(clipPlane.x), Math.signum(clipPlane.y), far, 1f));
		Vector4f w = lens.getRow(3, new Vector4f());
		float scale = (1f - far) * w.dot(corner) / plane.dot(corner);
		return new Matrix4f(lens).setRow(2, w.sub(new Vector4f(plane).mul(scale)));
	}
}
