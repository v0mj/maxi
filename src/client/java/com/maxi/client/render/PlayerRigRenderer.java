package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.WeaponShow;
import com.maxi.client.anim.PlayerRig;
import com.maxi.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.RenderUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Draws a player on the Maxi player rig (PlayerRig) in place of the vanilla model: the rig from geo/player_rig.geo.json
 * (or player_rig_slim for slim skins) in the player's own skin, turned to the body's yaw at the vanilla player scale, then
 * the items in the hands. A weapon whose clip turns it (right_item keyed: blade and scythe blows, the light poses) sits
 * where the clip puts it, at the same spot as in the Blockbench rig; anything else is held like vanilla holds it, at the
 * end of the forearm. In first person only the weapon of a blow is drawn (itemOnly).
 */
public final class PlayerRigRenderer {
	private PlayerRigRenderer() {}

	static final ResourceLocation WIDE = Maxi.id("geo/player_rig.geo.json"), SLIM = Maxi.id("geo/player_rig_slim.geo.json");

	/** Bones whose pose is kept every frame: for the held items and for particle keyframes (RigFx). */
	static final Set<String> TRACKED = Set.of("right_item", "body", "torso", "head", "right_arm", "right_forearm", "left_arm", "left_forearm",
			"right_leg", "right_shin", "left_leg", "left_shin");

	/** The last drawn pose of each tracked bone, per player: the matrix at the bone and its pivot (model units). */
	public record Joint(Matrix4f pose, org.joml.Matrix3f normal, Vector3f pivot) {}
	public static final Map<Integer, Map<String, Joint>> JOINTS = new HashMap<>();

	private static AbstractClientPlayer drawing;
	/** Colour of an extra pass over the rig (the rot of the Decay path), -1 for the plain skin pass. */
	private static int tint = -1;
	/** The player being drawn is rotting: its skin is not drawn, its carved body is (DecayBody). */
	private static boolean carved;
	private static boolean itemOnly;
	/** Shadow Step's level cut through the body (rig px from the feet; NaN = none), which side stays, and the rig's root. */
	private static float cutPx = Float.NaN;
	private static boolean keepBelow;
	private static final Matrix4f ROOT_INV = new Matrix4f();

	private static final GeoObjectRenderer<PlayerRig> RENDERER = new GeoObjectRenderer<>(new GeoModel<PlayerRig>() {
		@Override public ResourceLocation getModelResource(PlayerRig r) { return drawing != null && drawing.getSkin().model() == PlayerSkin.Model.SLIM ? SLIM : WIDE; }
		@Override public ResourceLocation getTextureResource(PlayerRig r) { return drawing != null ? drawing.getSkin().texture() : ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png"); }
		@Override public ResourceLocation getAnimationResource(PlayerRig r) { return r.animationFile(); }
	}) {
		@Override
		public void preRender(PoseStack ps, PlayerRig a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f); // the object renderer centres on a block; the rig stands on the origin
		}

		@Override
		public void renderRecursively(PoseStack ps, PlayerRig a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (!isReRender && TRACKED.contains(bone.getName())) {
				ps.pushPose();
				RenderUtil.prepMatrixForBone(ps, bone);
				JOINTS.computeIfAbsent(a.entityId, k -> new HashMap<>()).put(bone.getName(),
						new Joint(new Matrix4f(ps.last().pose()), new org.joml.Matrix3f(ps.last().normal()), new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ())));
				ps.popPose();
			}
			super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public software.bernie.geckolib.util.Color getRenderColor(PlayerRig a, float pt, int light) {
			return tint == -1 ? software.bernie.geckolib.util.Color.WHITE : new software.bernie.geckolib.util.Color(tint);
		}

		@Override
		public void renderCubesOfBone(PoseStack ps, GeoBone bone, VertexConsumer vc, int light, int overlay, int colour) {
			if (!itemOnly && !carved) super.renderCubesOfBone(ps, bone, vc, light, overlay, colour);
		}

		/** With a cut: faces on the wrong side are dropped, faces across it end exactly at it (position and texture). */
		@Override
		public void createVerticesOfQuad(GeoQuad quad, Matrix4f pose, Vector3f normal, VertexConsumer buf, int light, int overlay, int colour) {
			if (Float.isNaN(cutPx)) { super.createVerticesOfQuad(quad, pose, normal, buf, light, overlay, colour); return; }
			GeoVertex[] v = quad.vertices();
			int n = v.length, kept = 0;
			Vector4f[] w = new Vector4f[n];
			float[] h = new float[n];
			boolean[] keep = new boolean[n];
			for (int i = 0; i < n; i++) {
				w[i] = pose.transform(new Vector4f(v[i].position(), 1f));
				h[i] = ROOT_INV.transform(new Vector4f(w[i])).y * 16f;
				keep[i] = keepBelow ? h[i] <= cutPx : h[i] >= cutPx;
				if (keep[i]) kept++;
			}
			if (kept == 0) return;
			if (kept == n) { super.createVerticesOfQuad(quad, pose, normal, buf, light, overlay, colour); return; }
			for (int i = 0; i < n; i++) {
				float x = w[i].x, y = w[i].y, z = w[i].z, u = v[i].texU(), tv = v[i].texV();
				if (!keep[i]) {
					int a = (i + n - 1) % n, b = (i + 1) % n, j = -1;
					if (keep[a] && keep[b]) j = Math.abs(h[a] - h[i]) >= Math.abs(h[b] - h[i]) ? a : b;
					else if (keep[a]) j = a;
					else if (keep[b]) j = b;
					else for (int k = 0; k < n; k++) if (keep[k]) j = k;
					float t = h[j] == h[i] ? 1f : Math.max(0f, Math.min(1f, (cutPx - h[i]) / (h[j] - h[i])));
					x += (w[j].x - x) * t; y += (w[j].y - y) * t; z += (w[j].z - z) * t;
					u += (v[j].texU() - u) * t; tv += (v[j].texV() - tv) * t;
				}
				buf.addVertex(x, y, z, colour, u, tv, overlay, light, normal.x(), normal.y(), normal.z());
			}
		}
	};

	/** Whether this player is drawn with the rig now. */
	public static boolean handles(AbstractClientPlayer p) { return PlayerRig.active(p.getId()) && !p.isSpectator(); }

	/** Draws the player on the rig at the current pose stack origin (the player's feet). */
	public static void render(AbstractClientPlayer p, float pt, PoseStack ps, MultiBufferSource buf, int light, boolean onlyItem) {
		long perfT0 = com.maxi.client.perf.ClientPerf.begin();
		try {
			render0(p, pt, ps, buf, light, onlyItem);
		} finally {
			com.maxi.client.perf.ClientPerf.end("PlayerRigRenderer.render", perfT0);
		}
	}

	private static void render0(AbstractClientPlayer p, float pt, PoseStack ps, MultiBufferSource buf, int light, boolean onlyItem) {
		PlayerRig rig = PlayerRig.of(p);
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot)));
		ps.scale(0.9375f, 0.9375f, 0.9375f);
		drawing = p;
		itemOnly = onlyItem;
		float[] cut = null; // a level cut through the body (Shadow Step had one); none now
		if (cut != null) { cutPx = cut[0]; keepBelow = cut[1] > 0; ROOT_INV.set(ps.last().pose()).invert(); }
		ResourceLocation skin = p.getSkin().texture();
		int decayTier = DecayBody.tier(p);
		carved = decayTier > 0 && cut == null;
		RENDERER.render(ps, rig, buf, RenderType.entityTranslucent(skin), null, light, pt);
		carved = false;
		cutPx = Float.NaN;
		itemOnly = false;
		drawing = null;
		ps.popPose();
		if (cut == null) renderItems(p, rig, buf, light, onlyItem);
		// skeletal overgrowth: the bone grown out of the body, on the bones just drawn
		if (cut == null && !onlyItem) OvergrowthRenderer.render(p, rig, pt, buf, light);
		// a rotting player: the carved body on the rig's bones, green eyes when transformed
		Joint head = JOINTS.getOrDefault(p.getId(), Map.of()).get("head");
		if (cut == null && !onlyItem && decayTier > 0) DecayBody.render(p, decayTier, JOINTS.get(p.getId()), buf, light);
		if (cut == null && !onlyItem && head != null) DecayHead.render(head.pose(), head.normal(), decayTier, com.maxi.client.fx.DecayClient.mode(p.getId()), p.tickCount + pt, buf, light, pt);
	}

	/** Where an item sits on the rig's right_item bone in a blow (Blockbench rig: blade_root / scythe root), and its scale. */
	static float[] weaponMount(ItemStack s) {
		if (s.is(ModItems.BLOOD_SCYTHE)) return new float[]{-6.804f, 0.85f};
		return new float[]{4f, 1f};
	}

	static void renderItems(AbstractClientPlayer p, PlayerRig rig, MultiBufferSource buf, int light, boolean onlyItem) {
		Map<String, Joint> j = JOINTS.get(p.getId());
		if (j == null) return;
		var mc = Minecraft.getInstance();
		ItemStack main = WeaponShow.stack(p, p.getMainHandItem()), off = onlyItem ? ItemStack.EMPTY : p.getOffhandItem();
		PoseStack ps = new PoseStack();
		BloodScytheRenderer.holder = p;
		WeaponShow.rigHand = true;
		try {
			if (!main.isEmpty()) {
				Joint item = j.get("right_item"), fore = j.get("right_forearm");
				ps.pushPose();
				if (rig.posesItem() && item != null) {
					// as the clip poses it: the item's own model at its mount on the hand bone
					ps.last().pose().set(item.pose());
					ps.last().normal().set(item.normal());
					float[] m = weaponMount(main);
					ps.translate(item.pivot().x / 16f, (item.pivot().y + m[0]) / 16f, item.pivot().z / 16f);
					ps.scale(m[1], m[1], m[1]);
					mc.getItemRenderer().renderStatic(p, main, ItemDisplayContext.NONE, false, ps, buf, p.level(), light, OverlayTexture.NO_OVERLAY, p.getId());
				} else if (fore != null) held(mc, p, main, fore, false, ps, buf, light);
				ps.popPose();
			}
			if (!off.isEmpty() && j.get("left_forearm") != null) {
				ps.pushPose();
				held(mc, p, off, j.get("left_forearm"), true, ps, buf, light);
				ps.popPose();
			}
		} finally {
			WeaponShow.rigHand = false;
			BloodScytheRenderer.holder = null;
		}
	}

	/** An item held like the vanilla model holds it (ItemInHandLayer), at the end of the forearm. */
	static void held(Minecraft mc, AbstractClientPlayer p, ItemStack s, Joint fore, boolean left, PoseStack ps, MultiBufferSource buf, int light) {
		ps.last().pose().set(fore.pose());
		ps.last().normal().set(fore.normal());
		ps.translate(fore.pivot().x / 16f, fore.pivot().y / 16f, fore.pivot().z / 16f);
		// the vanilla arm's space is upside down; from the elbow the hand is 6 px further along the forearm
		ps.scale(-1, -1, 1);
		ps.mulPose(Axis.XP.rotationDegrees(-90));
		ps.mulPose(Axis.YP.rotationDegrees(180));
		ps.translate((left ? -1 : 1) / 16f, 0.125f, -6 / 16f);
		mc.getItemRenderer().renderStatic(p, s, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
				left, ps, buf, p.level(), light, OverlayTexture.NO_OVERLAY, p.getId());
	}

	/** World position of a tracked bone's pivot plus an offset (model px) along it, for particle keyframes; null if not drawn yet. */
	public static Vec3 point(int entityId, String bone, float dy) {
		Map<String, Joint> j = JOINTS.get(entityId);
		Joint b = j == null ? null : j.get(bone);
		if (b == null) return null;
		Vector3f v = b.pose().transformPosition(new Vector3f(b.pivot().x / 16f, (b.pivot().y + dy) / 16f, b.pivot().z / 16f));
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		return cam.add(v.x, v.y, v.z);
	}

	public static void forget(int entityId) { JOINTS.remove(entityId); }
}
