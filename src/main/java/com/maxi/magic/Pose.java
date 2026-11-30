package com.maxi.magic;

/** Full-body casting poses, played on the player model on every client that sees the caster. */
public enum Pose {
	NONE, THRUST, PUSH, RAISE, SLAM, SWEEP, PULL, CHANNEL, SELF, LEAP, CHARGE;

	public static Pose byIndex(int i) {
		Pose[] v = values();
		return i >= 0 && i < v.length ? v[i] : NONE;
	}
}
