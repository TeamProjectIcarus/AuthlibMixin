// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin;

import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.HttpAuthenticationService;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.exceptions.MinecraftClientException;
import com.mojang.authlib.minecraft.client.MinecraftClient;
import com.mojang.authlib.yggdrasil.ProfileNotFoundException;
import com.mojang.authlib.yggdrasil.YggdrasilEnvironment;
import com.mojang.authlib.yggdrasil.response.NameAndId;
import com.mojang.authlib.yggdrasil.response.ProfileSearchResultsResponse;

import java.net.Proxy;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ProfileRepository implements GameProfileRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger("AuthlibMixin");
    // The Yggdrasil specification guarantees support for at least two names per request.
    private static final int PAGE_SIZE = 2;
    private final Endpoint custom;
    private final Endpoint official;

    public ProfileRepository(AuthConfig config, Proxy proxy) {
        this(new Endpoint(config.environment().profilesHost(), proxy),
            config.mojangNamespace() ? new Endpoint(YggdrasilEnvironment.PROD.getEnvironment().profilesHost(),
                config.mojangProxy()) : null);
    }

    ProfileRepository(Endpoint custom, Endpoint official) {
        this.custom = custom;
        this.official = official;
    }

    // Older Yggdrasil servers implement bulk POST but not Authlib 7's single-name GET.
    record Endpoint(URL url, MinecraftClient client) {
        Endpoint(String host, Proxy proxy) {
            this(HttpAuthenticationService.constantURL(host + "/profiles/minecraft"), MinecraftClient.unauthenticated(proxy));
        }

        List<NameAndId> lookup(List<String> names) {
            var response = client.post(url, names, ProfileSearchResultsResponse.class);
            return response == null || response.profiles() == null ? List.of() : response.profiles();
        }
    }

    @Override
    public Optional<NameAndId> findProfileByName(String name) {
        if (name == null || name.isEmpty()) return Optional.empty();
        boolean mojang = isOfficial(name);
        try {
            return Optional.ofNullable(lookup(List.of(name), mojang).get(name.toLowerCase(Locale.ROOT)));
        } catch (MinecraftClientException e) {
            LOGGER.warn("Profile lookup failed for {}", name, e);
            return Optional.empty();
        }
    }

    @Override
    public void findProfilesByNames(String[] names, ProfileLookupCallback callback) {
        Map<String, String> unique = new LinkedHashMap<>();
        for (String name : names) {
            if (name != null && !name.isEmpty()) unique.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
        }
        List<String> local = new ArrayList<>();
        List<String> mojang = new ArrayList<>();
        for (String name : unique.values()) {
            (isOfficial(name) ? mojang : local).add(name);
        }
        queryPages(local, false, callback);
        queryPages(mojang, true, callback);
    }

    private boolean isOfficial(String name) {
        return official != null && name.toLowerCase(Locale.ROOT).endsWith(MojangNamespace.SUFFIX);
    }

    private Map<String, NameAndId> lookup(List<String> names, boolean mojang) {
        List<String> query = mojang ? names.stream()
            .map(name -> name.substring(0, name.length() - MojangNamespace.SUFFIX.length())).toList() : names;
        Map<String, NameAndId> found = new LinkedHashMap<>();
        for (NameAndId entry : (mojang ? official : custom).lookup(query)) {
            if (entry == null || entry.name() == null || entry.id() == null) continue;
            String name = mojang ? entry.name() + MojangNamespace.SUFFIX : entry.name();
            UUID id = mojang ? MojangNamespace.mask(entry.id()) : entry.id();
            found.put(name.toLowerCase(Locale.ROOT), new NameAndId(id, name));
        }
        return found;
    }

    private void queryPages(List<String> names, boolean mojang, ProfileLookupCallback callback) {
        for (int i = 0; i < names.size(); i += PAGE_SIZE) {
            List<String> page = names.subList(i, Math.min(i + PAGE_SIZE, names.size()));
            Map<String, NameAndId> found;
            try {
                found = lookup(page, mojang);
            } catch (MinecraftClientException e) {
                page.forEach(name -> callback.onProfileLookupFailed(name, e.toAuthenticationException()));
                continue;
            }
            for (String name : page) {
                NameAndId entry = found.get(name.toLowerCase(Locale.ROOT));
                if (entry == null) callback.onProfileLookupFailed(name, new ProfileNotFoundException());
                else callback.onProfileLookupSucceeded(entry.name(), entry.id());
            }
        }
    }
}
