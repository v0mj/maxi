package com.maxi.client.render;

import com.maxi.Maxi;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;

import java.io.IOException;

/**
 * The body masks of the Mirror path (textures/entity/mirror_body_t1..t4.png, painted in Blockbench, alpha = chrome) on the 64x64
 * player-skin layout, as a texture the chrome shader can use as its cutout. The painted masks only cover the base layer of the skin;
 * the second layer (sleeves, jacket, pants, hat) lies over it and would hide the chrome, so the mask is copied into those regions once
 * when it is first used (a runtime texture, not a file: the painted PNGs stay as they are). Rebuilt on every resource reload, so
 * F3+T picks up a repainted mask.
 */
public final class MirrorBodyTextures {
	private MirrorBodyTextures() {}

	private static final ResourceLocation[] SRC = new ResourceLocation[5], DYN = new ResourceLocation[5];
	static {
		for (int i = 1; i <= 4; i++) { SRC[i] = Maxi.id("textures/entity/mirror_body_t" + i + ".png"); DYN[i] = Maxi.id("dynamic/mirror_body_t" + i); }
	}
	private static final boolean[] BUILT = new boolean[5], FAILED = new boolean[5];

	/** Where each base region goes in the second layer: {source x, y, width, height, target x, y}. */
	private static final int[][] COPY = {
			{0, 0, 32, 16, 32, 0},    // head -> hat
			{16, 16, 24, 16, 16, 32}, // body -> jacket
			{40, 16, 16, 16, 40, 32}, // right arm -> right sleeve
			{0, 16, 16, 16, 0, 32},   // right leg -> right pants
			{16, 48, 16, 16, 0, 48},  // left leg -> left pants
			{32, 48, 16, 16, 48, 48}, // left arm -> left sleeve
	};

	public static void init() {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override public ResourceLocation getFabricId() { return Maxi.id("mirror_body_masks"); }
			@Override public void onResourceManagerReload(ResourceManager manager) { clear(); }
		});
	}

	/** The mask texture of tier 1..4 (the painted one if the runtime copy cannot be made). */
	public static ResourceLocation mask(int tier) {
		int t = Mth.clamp(tier, 1, 4);
		if (!BUILT[t]) {
			BUILT[t] = true;
			try (var in = Minecraft.getInstance().getResourceManager().open(SRC[t])) {
				NativeImage img = NativeImage.read(in);
				for (int[] c : COPY) copy(img, c);
				DynamicTexture tex = new DynamicTexture(img);
				tex.setFilter(false, false);
				Minecraft.getInstance().getTextureManager().register(DYN[t], tex);
			} catch (IOException | RuntimeException e) {
				Maxi.LOG.warn("Mirror body mask {} not built: {}", SRC[t], e.toString());
				FAILED[t] = true;
			}
		}
		return FAILED[t] ? SRC[t] : DYN[t];
	}

	private static void copy(NativeImage img, int[] c) {
		for (int y = 0; y < c[3]; y++)
			for (int x = 0; x < c[2]; x++) {
				int px = img.getPixelRGBA(c[0] + x, c[1] + y);
				if ((px >>> 24) != 0) img.setPixelRGBA(c[4] + x, c[5] + y, px);
			}
	}

	/** Drops the runtime textures (resource reload, world change); they are made again when next used. */
	public static void clear() {
		for (int i = 1; i <= 4; i++) {
			if (BUILT[i] && !FAILED[i]) Minecraft.getInstance().getTextureManager().release(DYN[i]);
			BUILT[i] = false;
			FAILED[i] = false;
		}
	}
}
