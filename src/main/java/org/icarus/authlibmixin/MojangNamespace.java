// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin;

import com.mojang.authlib.Environment;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.yggdrasil.ServicesKeySet;
import com.mojang.authlib.yggdrasil.YggdrasilEnvironment;
import com.mojang.authlib.yggdrasil.YggdrasilMinecraftSessionService;

import java.net.Proxy;
import java.util.UUID;

// authlib-injector reserves the high bit of the UUID version nibble for @mojang.
public final class MojangNamespace extends YggdrasilMinecraftSessionService {
    static final String SUFFIX = "@mojang";
    private static final long MASK = 0x8000L;

    public MojangNamespace(Proxy proxy) {
        this(proxy, YggdrasilEnvironment.PROD.getEnvironment());
    }

    // Use the original session host only for profile lookups. Login always uses the configured API.
    MojangNamespace(Proxy proxy, Environment environment) {
        super(ServicesKeySet.EMPTY, proxy, environment);
    }

    static UUID mask(UUID id) {
        return new UUID(id.getMostSignificantBits() | MASK, id.getLeastSignificantBits());
    }

    static UUID unmask(UUID id) {
        return new UUID(id.getMostSignificantBits() & ~MASK, id.getLeastSignificantBits());
    }

    public static boolean isMasked(UUID id) {
        return (id.getMostSignificantBits() & MASK) != 0;
    }

    @Override
    public ProfileResult fetchProfile(UUID id, boolean requireSecure) {
        ProfileResult result = super.fetchProfile(unmask(id), requireSecure);
        if (result == null) return null;
        GameProfile original = result.profile();
        return new ProfileResult(new GameProfile(id, original.name() + SUFFIX, original.properties()), result.actions());
    }
}
