package com.maxi.item;

import com.maxi.magic.PathType;

import java.util.Locale;

/**
 * How rare a path's grimoire is. The weight is its share when a blank grimoire chooses a path (out of 100 with all nine
 * paths open); the colour tints the item name and the tooltip.
 */
public enum GrimoireTier {
	COMMON(0xD0D0D0, 22),
	UNCOMMON(0x5CE65C, 9),
	RARE(0x55AAFF, 3),
	LEGENDARY(0xFFAA00, 1);

	public final int color;
	public final int weight;

	GrimoireTier(int color, int weight) {
		this.color = color;
		this.weight = weight;
	}

	public String key() { return "tier.maxi." + name().toLowerCase(Locale.ROOT); }

	public static GrimoireTier of(PathType p) {
		return switch (p) {
			case EARTH, WATER, NATURE -> COMMON;
			case BLOOD, LIGHT, BONE -> UNCOMMON;
			case NECRO, DECAY -> RARE;
			case SOUND -> UNCOMMON;
			case TIME -> LEGENDARY;
		};
	}
}
