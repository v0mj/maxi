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
	SHADOW("shadow", 0x9B4DFF);

	public final String id;
	public final int color;

	PathType(String id, int color) {
		this.id = id;
		this.color = color;
	}

	public static PathType byId(String id) {
		for (PathType p : values()) if (p.id.equals(id)) return p;
		return null;
	}

	public String nameKey() {
		return "path.maxi." + id;
	}
}
