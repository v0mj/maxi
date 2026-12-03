package com.maxi.mixin.client;

import com.maxi.client.fx.TimeParticleAccess;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Time zones: what a particle needs to be stopped or slowed (see {@link TimeParticleAccess}). */
@Mixin(Particle.class)
public abstract class ParticleTimeMixin implements TimeParticleAccess {
	@Shadow protected double x, y, z, xo, yo, zo;
	@Unique private boolean maxi$timeless;
	@Unique private float maxi$acc;

	@Override public boolean maxi$timeless() { return maxi$timeless; }
	@Override public void maxi$timeless(boolean v) { maxi$timeless = v; }
	@Override public float maxi$acc() { return maxi$acc; }
	@Override public void maxi$acc(float v) { maxi$acc = v; }
	@Override public double maxi$x() { return x; }
	@Override public double maxi$y() { return y; }
	@Override public double maxi$z() { return z; }
	@Override public void maxi$still() { xo = x; yo = y; zo = z; }
}
