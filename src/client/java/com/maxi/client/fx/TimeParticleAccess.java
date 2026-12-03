package com.maxi.client.fx;

/**
 * Time zones on particles (mixin ParticleTimeMixin on Particle): the Time path's own particles are timeless (they move inside a
 * stopped dome too), and a particle in a slow zone keeps an accumulator like an entity does.
 */
public interface TimeParticleAccess {
	boolean maxi$timeless();
	void maxi$timeless(boolean v);
	float maxi$acc();
	void maxi$acc(float v);
	double maxi$x();
	double maxi$y();
	double maxi$z();
	/** A tick that was skipped: no old position, so nothing interpolates. */
	void maxi$still();
}
