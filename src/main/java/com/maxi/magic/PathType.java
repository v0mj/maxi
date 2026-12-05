package com.maxi.magic;

public enum PathType {
	EARTH("earth", 0xE0B060),
	BLOOD("blood", 0xFF2236),
	NECRO("necro", 0x5CFFB4),
	/** The Alchemist (0.30.0, took Water's slot: the ordinal is a bitmask bit); old saves say "water". */
	ALCHEMY("alchemy", 0xE060B0),
	NATURE("nature", 0x6BD43A),
	TIME("time", 0x4F6BFF),
	LIGHT("light", 0xFFE14A),
	BONE("bone", 0xE8DCC4),
	/** Zuendung, the bomb path (id "fate" since the Inescapable of 0.32.0, so saves keep it): a fuse spirit at your side, marks and bombs. Appended: the ordinal is a bitmask bit. */
	FATE("fate", 0xFF8A3A),
	/** The Mirror (0.33.0): reflect what is thrown at you, copy it, fight among chrome doubles. Appended: the ordinal is a bitmask bit. */
	MIRROR("mirror", 0xC9CED6),
	/** The Wind (0.34.0): an air bender with bare hands, jade wind, breath and momentum. Appended: the ordinal is a bitmask bit. */
	WIND("wind", 0xA8F0D8);

	public final String id;
	public final int color;

	PathType(String id, int color) {
		this.id = id;
		this.color = color;
	}

	public static PathType byId(String id) {
		for (PathType p : values()) if (p.id.equals(id)) return p;
		if ("water".equals(id)) return ALCHEMY;
		return null;
	}

	public String nameKey() {
		return "path.maxi." + id;
	}
}
