package com.maxi.client.fx;

import com.maxi.fx.GlowOptions;
import com.maxi.registry.ModParticles;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;

/**
 * All Maxi particles. Glow, spark, soul and flash are additive and full-bright (they read as light);
 * blood uses normal blending and world light (it reads as liquid).
 */
public class MaxiParticle extends TextureSheetParticle {
	public static final ParticleRenderType ADDITIVE = new ParticleRenderType() {
		@Override
		public BufferBuilder begin(Tesselator t, TextureManager tm) {
			RenderSystem.depthMask(false);
			RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
			RenderSystem.enableBlend();
			RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
			return t.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
		}

		@Override
		public String toString() { return "MAXI_ADDITIVE"; }
	};

	private final boolean additive;
	private final boolean flash;
	private final boolean spark;
	private final float baseSize;
	private final float baseAlpha;
	private final SpriteSet sprites;

	protected MaxiParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
		super(level, x, y, z, 0, 0, 0);
		this.xd = vx;
		this.yd = vy;
		this.zd = vz;
		this.additive = o.kind() != ModParticles.BLOOD;
		this.flash = o.kind() == ModParticles.FLASH;
		this.spark = o.kind() == ModParticles.SPARK;
		this.lifetime = Math.max(2, o.life());
		this.gravity = o.gravity();
		this.sprites = sprites;
		// pixel sprites: smaller quads than the old soft blobs
		this.baseSize = o.size() * (flash ? 0.22f : additive ? 0.2f : 0.3f);
		this.quadSize = baseSize;
		int c = o.color();
		this.rCol = ((c >> 16) & 255) / 255f;
		this.gCol = ((c >> 8) & 255) / 255f;
		this.bCol = (c & 255) / 255f;
		this.friction = spark ? 0.86f : additive ? 0.9f : 0.96f;
		this.hasPhysics = !additive;
		this.baseAlpha = flash ? 0.8f : 1f;
		this.alpha = baseAlpha;
		setSpriteFromAge(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		float t = (float) age / lifetime;
		if (!removed) setSpriteFromAge(sprites);
		alpha = t > 0.75f ? baseAlpha * (1 - (t - 0.75f) / 0.25f) : baseAlpha;
		if (flash) quadSize = baseSize * (0.8f + 0.4f * t);
	}

	@Override
	protected int getLightColor(float pt) {
		return additive ? 0xF000F0 : super.getLightColor(pt);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return additive ? ADDITIVE : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public static class Provider implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Provider(SpriteSet sprites) { this.sprites = sprites; }

		@Override
		public Particle createParticle(GlowOptions o, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
			if (o.kind() != ModParticles.FLASH && !budget(level)) return null;
			return new MaxiParticle(level, x, y, z, vx, vy, vz, o, sprites);
		}
	}

	/** New Maxi particles per client tick, scaled by the particle setting; past half of it they thin out. */
	private static final int BUDGET = 90;
	private static long budgetTick = Long.MIN_VALUE;
	private static int spawned;

	static boolean budget(ClientLevel level) {
		long t = level.getGameTime();
		if (t != budgetTick) { budgetTick = t; spawned = 0; }
		int cap = switch (net.minecraft.client.Minecraft.getInstance().options.particles().get()) {
			case ALL -> BUDGET;
			case DECREASED -> BUDGET / 3;
			case MINIMAL -> BUDGET / 10;
		};
		if (spawned >= cap) return false;
		if (spawned > cap / 2 && level.random.nextInt(cap) < spawned) return false;
		spawned++;
		return true;
	}
}
