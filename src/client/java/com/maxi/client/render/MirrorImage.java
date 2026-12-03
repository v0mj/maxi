package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * The mirror image of a player: the player's own model (the vanilla one with armour, cape and held items, or the player rig while a
 * Maxi animation runs: the player renderer decides) drawn in a mirror. The drawing goes through whatever buffer is handed in; hand it
 * {@link ChromeBuffers} and the image is liquid chrome.
 * <p>
 * The reflection is a matrix on a fresh pose stack in camera-relative space: x' = x - 2 ((x - q).n) n for the vertical plane through q
 * with the horizontal unit normal n. A mirror turns the winding of every triangle round, which the chrome types do not mind (no culling), and
 * it swaps left and right, which is what sells it: the image's right hand is on the side of the owner's left.
 */
public final class MirrorImage {
	private MirrorImage() {}

	/**
	 * Draws the image of owner in the plane through q (world) with normal n (horizontal, unit), shifted up by dy blocks, at partial tick pt.
	 * The owner's own state (pose, held items, animation) is read as it is this frame: a double copies the owner exactly.
	 */
	@SuppressWarnings("unchecked")
	public static void draw(AbstractClientPlayer owner, Vec3 q, Vec3 n, float dy, float pt, MultiBufferSource buf, int light) {
		Minecraft mc = Minecraft.getInstance();
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		float nx = (float) n.x, nz = (float) n.z;
		// the plane in camera-relative space: p.n = d
		float d = (float) ((q.x - cam.x) * n.x + (q.z - cam.z) * n.z);
		Matrix4f m = new Matrix4f();
		m.m00(1 - 2 * nx * nx).m02(-2 * nx * nz).m20(-2 * nx * nz).m22(1 - 2 * nz * nz);
		m.m30(2 * d * nx).m31(dy).m32(2 * d * nz);

		PoseStack ps = new PoseStack();
		ps.last().pose().mul(m);
		ps.last().normal().mul(new Matrix3f().set(m));
		Vec3 o = owner.getPosition(pt);
		ps.translate(o.x - cam.x, o.y - cam.y, o.z - cam.z);

		// the player rig keeps the last drawn bones of every player for particle keyframes and the held items: the image must not
		// leave its mirrored bones there, the real body's are what the effects follow
		Map<String, PlayerRigRenderer.Joint> saved = PlayerRigRenderer.JOINTS.get(owner.getId());
		Map<String, PlayerRigRenderer.Joint> copy = saved == null ? null : new HashMap<>(saved);
		try {
			EntityRenderer<AbstractClientPlayer> r = (EntityRenderer<AbstractClientPlayer>) (EntityRenderer<?>) mc.getEntityRenderDispatcher().getRenderer(owner);
			r.render(owner, Mth.lerp(pt, owner.yRotO, owner.getYRot()), pt, ps, buf, light);
		} finally {
			if (copy == null) PlayerRigRenderer.JOINTS.remove(owner.getId());
			else PlayerRigRenderer.JOINTS.put(owner.getId(), copy);
		}
	}
}
