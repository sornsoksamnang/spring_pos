package com.samang.pos.pos_system.util;

import com.samang.pos.pos_system.entity.AppUser;

public final class Texts {
    private Texts() {
    }

    /** Trimmed text; null when there is nothing in it, so optional fields are never saved as "". */
    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** The name to show for a member of staff: their full name, or the username without one. */
    public static String nameOf(AppUser user) {
        if (user == null) return null;
        return user.getFullName() != null ? user.getFullName() : user.getUsername();
    }
}
