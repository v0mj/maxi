package com.maxi.fx;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Options shared by all Maxi particles: colour, size, life in ticks and gravity. */
public record GlowOptions(ParticleType<GlowOptions> kind, int color, float size, int life, float gravity) implements ParticleOptions {
	@Override
	public ParticleType<?> getType() { return kind; }

	public static MapCodec<GlowOptions> codec(ParticleType<GlowOptions> type) {
		return RecordCodecBuilder.mapCodec(i -> i.group(
				Codec.INT.fieldOf("color").forGetter(GlowOptions::color),
				Codec.FLOAT.fieldOf("size").forGetter(GlowOptions::size),
				Codec.INT.fieldOf("life").forGetter(GlowOptions::life),
				Codec.FLOAT.fieldOf("gravity").forGetter(GlowOptions::gravity)
		).apply(i, (c, s, l, g) -> new GlowOptions(type, c, s, l, g)));
	}

	public static StreamCodec<ByteBuf, GlowOptions> stream(ParticleType<GlowOptions> type) {
		return StreamCodec.composite(
				ByteBufCodecs.INT, GlowOptions::color,
				ByteBufCodecs.FLOAT, GlowOptions::size,
				ByteBufCodecs.VAR_INT, GlowOptions::life,
				ByteBufCodecs.FLOAT, GlowOptions::gravity,
				(c, s, l, g) -> new GlowOptions(type, c, s, l, g));
	}
}
