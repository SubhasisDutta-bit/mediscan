package com.mediscan.model;

public enum Relationship {
	SELF, SPOUSE, CHILD, PARENT, SIBLING, GRANDPARENT, GRANDCHILD, OTHER;

	public static Relationship fromString(String v) {
		if (v == null)
			return OTHER;
		try {
			return Relationship.valueOf(v.trim().toUpperCase());
		} catch (IllegalArgumentException ex) {
			return OTHER;
		}
	}
}
