package com.maxi.client.fx;

import com.maxi.fx.GlowOptions;
import com.maxi.net.Net;
import com.maxi.registry.ModEntities;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Zuendung: the owner's own bomb marks (Net.BombMarksS2C, sent to the owner only, so nobody else sees them). Over every mark hangs
 * a tiny pixel bomb (particle sprite textures/particle/bomb_mark.png, always facing the camera, full bright) that follows the
 * marked thing and stands still over it (no bob, no sparks). A contact mark's bomb is tinted brass. Over the owner themself (Lebende Lunte) it is hidden in first person.
 * Also registers the renderers of the skill entities (render/BombRenderers).
 */
public final class BombMarksClient {
	private BombMarksClient() {}

	private static int[] ents = new int[0];
	private static long[] blocks = new long[0];
	private static boolean[] contact = new boolean[0];
	private static SpriteSet sprites;
	/** One pixel bomb per mark, keyed "e<entity id>" or "b<block pos>". */
	private static final Map<String, MarkBomb> SHOWN = new HashMap<>();

	public static void init() {
		EntityRendererRegistry.register(ModEntities.BOMB_SEEKER, com.maxi.client.render.BombRenderers.Seeker::new);
		EntityRendererRegistry.register(ModEntities.BOMB_BUBBLE, com.maxi.client.render.BombRenderers.Bubble::new);
		EntityRendererRegistry.register(ModEntities.BOMB_COIN, com.maxi.client.render.BombRenderers.Coin::new);
		ClientPlayNetworking.registerGlobalReceiver(Net.BombMarksS2C.TYPE, (m, c) -> {
			ents = m.ents();
			blocks = m.blocks();
			contact = m.contact();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { ents = new int[0]; blocks = new long[0]; contact = new boolean[0]; clearShown(); });
		ClientTickEvents.END_CLIENT_TICK.register(BombMarksClient::tick);
	}

	/** The particle provider of maxi:bomb_mark: only keeps the sprite; the bombs are made here, never sent. */
	public static ParticleProvider<GlowOptions> sprites(SpriteSet s) {
		sprites = s;
		return (o, l, x, y, z, vx, vy, vz) -> null;
	}

	private static void clearShown() {
		SHOWN.values().forEach(MarkBomb::remove);
		SHOWN.clear();
	}

	private static void tick(Minecraft mc) {
		ClientLevel l = mc.level;
		if (l == null || sprites == null) { if (!SHOWN.isEmpty()) clearShown(); return; }
		if (mc.isPaused()) return;
		Set<String> live = new HashSet<>();
		for (int i = 0; i < ents.length; i++) {
			String key = ents[i] >= 0 ? "e" + ents[i] : "b" + blocks[i];
			Entity e = ents[i] >= 0 ? l.getEntity(ents[i]) : null;
			if (ents[i] >= 0 && e == null) continue;
			live.add(key);
			MarkBomb b = SHOWN.get(key);
			if (b == null || !b.isAlive() || b.level() != l) {
				if (b != null) b.remove();
				b = new MarkBomb(l, e, ents[i] >= 0 ? null : BlockPos.of(blocks[i]), contact[i], sprites);
				mc.particleEngine.add(b);
				SHOWN.put(key, b);
			}
			b.contact = contact[i];
			b.hidden = e == mc.player && mc.options.getCameraType().isFirstPerson();
		}
		SHOWN.entrySet().removeIf(en -> {
			if (live.contains(en.getKey()) && en.getValue().isAlive()) return false;
			en.getValue().remove();
			return true;
		});
	}

	/** The tiny pixel bomb: follows its entity's head (or sits over its block), bobs, sprays a fuse spark now and then. */
	static final class MarkBomb extends TextureSheetParticle {
		private final Entity target;
		private final Vec3 fixed;
		boolean contact, hidden;

		MarkBomb(ClientLevel l, Entity target, BlockPos block, boolean contact, SpriteSet s) {
			super(l, 0, 0, 0);
			this.target = target;
			this.fixed = block == null ? null : Vec3.atCenterOf(block).add(0, 0.85, 0);
			this.contact = contact;
			gravity = 0;
			hasPhysics = false;
			lifetime = Integer.MAX_VALUE;
			quadSize = 0.14f; // about a quarter of a block across: small, but it reads
			pickSprite(s);
			Vec3 at = spot(0);
			setPos(at.x, at.y, at.z);
			xo = x; yo = y; zo = z;
		}

		ClientLevel level() { return level; }

		private Vec3 spot(float pt) {
			// small things (a dropped item bomb, a chicken) get it just over them, bodies a little higher (clear of the head)
			Vec3 base = target != null ? target.getPosition(pt).add(0, target.getBbHeight() + (target instanceof net.minecraft.world.entity.item.ItemEntity ? 0.7 : target.getBbHeight() < 0.7 ? 0.3 : 0.45), 0) : fixed;
			return base; // a still icon: no bob, no spin (over an item it hangs clear of the item's own bob and spin)
		}

		@Override
		public void tick() {
			xo = x; yo = y; zo = z;
			age++;
			if (target != null && (target.isRemoved() || !target.isAlive())) { remove(); return; }
			Vec3 at = spot(0);
			setPos(at.x, at.y, at.z);
			// contact marks: brass and a slow blink; normal marks: their own colours, steady
			if (contact) { rCol = 1f; gCol = 0.86f; bCol = 0.55f; alpha = 1f; }
			else { rCol = gCol = bCol = 1f; alpha = 1f; }
			if (hidden) alpha = 0f;
		}

		@Override
		public void render(com.mojang.blaze3d.vertex.VertexConsumer vc, Camera cam, float pt) {
			if (hidden) return;
			super.render(vc, cam, pt);
		}

		@Override public int getLightColor(float pt) { return 0xF000F0; }
		@Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	}
}
