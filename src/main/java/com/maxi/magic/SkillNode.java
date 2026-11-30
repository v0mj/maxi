package com.maxi.magic;

import java.util.List;

/** One node of a path's skill tree. Active nodes have a matching {@link Skill}. */
public record SkillNode(String id, PathType path, Kind kind, int col, int row, int cost, int minLevel, List<String> prereqs, boolean castable) {
	public enum Kind { ACTIVE, PASSIVE, MASTERY, SECRET }

	public String nameKey() { return "skill.maxi." + id; }
	public String descKey() { return "skill.maxi." + id + ".desc"; }
}
