package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.blood.BloodScytheItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.Color;

/** The blood scythe in hand: dark shaft, blood-red blade and a glowing edge (with bloom); grown for the vampire lord. */
public class BloodScytheRenderer extends GeoItemRenderer<BloodScytheItem> {
	private MaterialPasses.Pass pass = MaterialPasses.Pass.WOOD;
	private boolean grown;
	/** The entity whose hand is being drawn (set by ItemInHandLayerMixin), or null (first person, GUI, ground). */
	public static net.minecraft.world.entity.LivingEntity holder;
	/** Per holder: the blade's turn about the shaft in degrees, eased toward its target. */
	private static final java.util.Map<Integer, float[]> TURN = new java.util.HashMap<>();
	private float turn;

	public BloodScytheRenderer() {
		super(new GeoModel<BloodScytheItem>() {
			@Override public ResourceLocation getModelResource(BloodScytheItem a) { return Maxi.id("geo/blood_scythe.geo.json"); }
			@Override public ResourceLocation getTextureResource(BloodScytheItem a) { return MaterialPasses.NIGHT_DARK; }
			@Override public ResourceLocation getAnimationResource(BloodScytheItem a) { return Maxi.id("animations/blood_scythe.animation.json"); }
		});
	}

	public static void install() {
		BloodScytheItem.RENDER_PROVIDER = () -> new GeoRenderProvider() {
			private BloodScytheRenderer renderer;
			@Override public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
				if (renderer == null) renderer = new BloodScytheRenderer();
				return renderer;
			}
		};
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		grown = stack.has(DataComponents.CUSTOM_MODEL_DATA) && ctx != ItemDisplayContext.GUI;
		turn = holder == null ? 0 : turn(holder);
		for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
			if (p == MaterialPasses.Pass.GLOW_BLOOM && ctx == ItemDisplayContext.GUI) continue;
			pass = p;
			super.renderByItem(stack, ctx, ps, buf, light, overlay);
		}
		pass = MaterialPasses.Pass.WOOD;
	}

	/**
	 * The blade turns round in the hands during the wind-up of the back swing (blow 2) and back again as the next
	 * blow lifts it: an eased spin, about a fifth of a second each way.
	 */
	private static float turn(net.minecraft.world.entity.LivingEntity e) {
		var st = com.maxi.client.ClientMagic.POSES.get(e.getId());
		float target = st != null && ("blood_m1_1".equals(st.anim()) || st.anim().startsWith("s_1_")) ? 180f : 0f; // s_1_*: still frames of blow 2 (pose checks)
		float[] t = TURN.computeIfAbsent(e.getId(), id -> new float[]{0, net.minecraft.Util.getMillis()});
		long now = net.minecraft.Util.getMillis();
		float dt = Math.min(0.1f, (now - t[1]) / 1000f);
		t[1] = now;
		float step = 900f * dt; // degrees per second
		t[0] = t[0] < target ? Math.min(target, t[0] + step) : Math.max(target, t[0] - step);
		float k = t[0] / 180f;
		if (TURN.size() > 64) TURN.clear();
		return 180f * k * k * (3 - 2 * k);
	}

	@Override
	public RenderType getRenderType(BloodScytheItem a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return MaterialPasses.type(pass, MaterialPasses.NIGHT_DARK, MaterialPasses.NIGHT_RED);
	}

	@Override
	public Color getRenderColor(BloodScytheItem a, float pt, int light) {
		return switch (pass) {
			case GLOW -> Color.ofARGB(230, 255, 50, 60);
			case GLOW_BLOOM -> Color.ofARGB(255, grown ? 230 : 170, 16, 26);
			default -> Color.WHITE;
		};
	}

	@Override
	public void preRender(PoseStack ps, BloodScytheItem a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
		MaterialPasses.showOnly(model, pass);
		if (!isReRender && (grown || turn != 0)) {
			// super.preRender already moved the origin onto the shaft (0.5, 0.51, 0.5)
			// the back swing cuts with the blade turned round: the scythe is rolled half a turn about its shaft
			if (turn != 0) ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(turn));
			if (grown) ps.scale(1.45f, 1.45f, 1.45f);
		}
	}
}
