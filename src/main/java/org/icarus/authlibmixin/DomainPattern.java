// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin;

import java.util.List;

// Adapted from authlib-injector's SkinWhitelistTransformUnit (Haowei Wen and contributors).
public final class DomainPattern {
    private DomainPattern() {
    }

    public static boolean matches(List<String> patterns, String domain) {
        for (String pattern : patterns) {
            if (matches(pattern, domain)) return true;
        }
        return false;
    }

    static boolean matches(String pattern, String domain) {
        if (pattern.isEmpty()) return false;
        if (!pattern.contains("*")) {
            return pattern.startsWith(".") ? domain.endsWith(pattern) : domain.equals(pattern);
        }
        // Match literal segments in order without backtracking on server-supplied patterns.
        String[] parts = pattern.split("\\*", -1);
        String suffix = parts[parts.length - 1];
        int limit = domain.length() - suffix.length();
        int offset = parts[0].length();
        if (!domain.startsWith(parts[0]) || !domain.endsWith(suffix) || offset > limit) return false;
        for (int i = 1; i < parts.length - 1; i++) {
            int index = domain.indexOf(parts[i], offset);
            if (index == -1) return false;
            offset = index + parts[i].length();
            if (offset > limit) return false;
        }
        return true;
    }
}
