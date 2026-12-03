package com.maxi.client.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * A {@link MultiBufferSource} that draws everything as liquid chrome: every render type asked for is mapped to its chrome version
 * ({@link MirrorMaterials#chromeOf}, which keeps the type's texture for the alpha cutout). Hand it to any vanilla or GeckoLib
 * renderer (a player renderer with its armour and held items, an entity renderer, a GeckoLib model) in place of the real buffer.
 * Types that cannot be chrome (text such as name tags, enchant glint, lines) are thrown away.
 * <p>
 * It owns an immediate buffer and draws when the scope closes (or whenever another render type is asked for), so the
 * {@link ChromeState} of the scope is current at every draw:
 * <pre>
 *   try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(0.4f).form(f, feetY, 1.9f))) {
 *       renderer.render(entity, yaw, pt, ps, cb, light);
 *   }
 * </pre>
 * A scope opened inside another one shares it (the outer state stays).
 */
public final class ChromeBuffers implements MultiBufferSource, AutoCloseable {
	private static ByteBufferBuilder builder;
	private static ChromeBuffers active;

	private static final VertexConsumer NOOP = new VertexConsumer() {
		@Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
		@Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
		@Override public VertexConsumer setUv(float u, float v) { return this; }
		@Override public VertexConsumer setUv1(int u, int v) { return this; }
		@Override public VertexConsumer setUv2(int u, int v) { return this; }
		@Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
	};

	private final BufferSource source;
	private final boolean nested;

	private ChromeBuffers(BufferSource source, boolean nested) {
		this.source = source;
		this.nested = nested;
	}

	/** A scope that draws with the default chrome (calm, whole, no holes). */
	public static ChromeBuffers open() { return open(null); }

	/** A scope that draws with this state; close it (try-with-resources) to draw. */
	public static ChromeBuffers open(ChromeState state) {
		if (active != null) return new ChromeBuffers(active.source, true);
		if (builder == null) builder = new ByteBufferBuilder(1 << 18);
		ChromeBuffers cb = new ChromeBuffers(MultiBufferSource.immediate(builder), false);
		ChromeState.current = state;
		active = cb;
		return cb;
	}

	@Override
	public VertexConsumer getBuffer(RenderType type) {
		RenderType chrome = MirrorMaterials.chromeOf(type);
		return chrome == null ? NOOP : source.getBuffer(chrome);
	}

	/** Draws what was collected and ends the scope. */
	@Override
	public void close() {
		if (nested) return;
		try {
			source.endBatch();
		} finally {
			ChromeState.current = null;
			active = null;
		}
	}
}
