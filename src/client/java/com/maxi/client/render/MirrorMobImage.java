package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The mirror image of any creature: its own renderer (a husk with its armour, a skeleton with its bow, a player with the rig) drawn in a
 * mirror, through the buffer handed in (hand it {@link ChromeBuffers} and the image is chrome). Same reflection as {@link MirrorImage}
 * (which does players, and keeps the player rig's bones for the real body), for creatures that are not players.
 * The cabinet's reflections of its prisoner (MirrorFormEntity CLONE) are drawn this way.
 */
public final class MirrorMobImage {
	private MirrorMobImage() {}

	/** Draws the image of e in the plane through q (world) with the horizontal unit normal n, shifted up by dy blocks. */
	@SuppressWarnings("unchecked")
	public static void draw(LivingEntity e, Vec3 q, Vec3 n, float dy, float pt, MultiBufferSource buf, int light) {
		if (e instanceof AbstractClientPlayer p) { MirrorImage.draw(p, q, n, dy, pt, buf, light); return; }
		Minecraft mc = Minecraft.getInstance();
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		float nx = (float) n.x, nz = (float) n.z;
		float d = (float) ((q.x - cam.x) * n.x + (q.z - cam.z) * n.z);
		Matrix4f m = new Matrix4f();
		m.m00(1 - 2 * nx * nx).m02(-2 * nx * nz).m20(-2 * nx * nz).m22(1 - 2 * nz * nz);
		m.m30(2 * d * nx).m31(dy).m32(2 * d * nz);
		PoseStack ps = new PoseStack();
		ps.last().pose().mul(m);
		ps.last().normal().mul(new Matrix3f().set(m));
		Vec3 o = e.getPosition(pt);
		ps.translate(o.x - cam.x, o.y - cam.y, o.z - cam.z);
		EntityRenderer<LivingEntity> r = (EntityRenderer<LivingEntity>) (EntityRenderer<?>) mc.getEntityRenderDispatcher().getRenderer(e);
		r.render(e, Mth.lerp(pt, e.yRotO, e.getYRot()), pt, ps, buf, light);
	}
}
