package com.maxi.magic;

public enum PathType {
	EARTH("earth", 0xE0B060),
	BLOOD("blood", 0xFF2236),
	NECRO("necro", 0x5CFFB4),
	WATER("water", 0x3F9CFF),
	NATURE("nature", 0x6BD43A),
	TIME("time", 0xE8C860),
	LIGHT("light", 0xFFE14A),
	BONE("bone", 0xE8DCC4),
	/** Replaced Shadow in 0.26.0 (same slot: the ordinal is a bitmask bit); old saves say "shadow". */
	DECAY("decay", 0x8DB83A),
	/** Infinite Reflections (0.29.0, took Sound's place: the ordinal is a bitmask bit); old saves say "sound". */
	ILLUSION("illusion", 0x9B7BF0);

	public final String id;
	public final int color;

	PathType(String id, int color) {
		this.id = id;
		this.color = color;
	}

	public static PathType byId(String id) {
		for (PathType p : values()) if (p.id.equals(id)) return p;
		if ("shadow".equals(id)) return DECAY;
		if ("sound".equals(id)) return ILLUSION;
		return null;
	}

	public String nameKey() {
		return "path.maxi." + id;
	}
}
