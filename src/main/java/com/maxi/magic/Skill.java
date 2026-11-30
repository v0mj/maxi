package com.maxi.magic;

import net.minecraft.server.level.ServerPlayer;

/**
 * A castable skill. cost is in the path's resource (stamina, blood or souls). Channelled skills
 * (channel != null) keep running while right-click is held; cost is then the start cost and the
 * channel pays its own upkeep.
 */
public record Skill(String id, PathType path, float cost, int cooldown, Pose pose, int poseTicks, CastFn fn, ChannelFn channel, int maxHold) {
	@FunctionalInterface
	public interface CastFn {
		/** Runs on the server. Return false when the cast cannot happen (nothing is paid). */
		boolean cast(ServerPlayer player, MagicData data, float power);
	}

	@FunctionalInterface
	public interface ChannelFn {
		/** Runs every server tick while held; t counts from 0. Return false to stop. */
		boolean tick(ServerPlayer player, MagicData data, float power, int t);
	}

	public boolean channelled() { return channel != null; }
}
