// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.Environment;
import com.mojang.authlib.yggdrasil.ServicesKeyInfo;
import com.mojang.authlib.yggdrasil.ServicesKeySet;
import com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public record AuthConfig(Environment environment, ServicesKeySet keys, List<String> skinDomains,
                         boolean usernameCheck, boolean mojangNamespace, Proxy mojangProxy) {
    private static final Logger LOGGER = LoggerFactory.getLogger("AuthlibMixin");

    private static final class Holder {
        static final Optional<AuthConfig> CONFIG = initialize();
    }

    public static Optional<AuthConfig> current() {
        return Holder.CONFIG;
    }

    private static Optional<AuthConfig> initialize() {
        String api = System.getProperty("authlibmixin.api");
        if (api == null) {
            LOGGER.info("No -Dauthlibmixin.api configured. Keeping the original authentication service.");
            return Optional.empty();
        }
        try {
            AuthConfig config = MetadataLoader.load(api, System.getProperty("authlibinjector.yggdrasil.prefetched"));
            LOGGER.info("Loaded Yggdrasil API. Username check = {}, Mojang namespace = {}",
                config.usernameCheck, config.mojangNamespace);
            return Optional.of(config);
        } catch (RuntimeException | IOException e) {
            throw new IllegalStateException("Cannot initialize AuthlibMixin. Check -Dauthlibmixin.api and API metadata.", e);
        }
    }

    static AuthConfig parse(String root, JsonObject data) throws IOException {
        JsonObject meta = data.has("meta") ? data.getAsJsonObject("meta") : new JsonObject();
        JsonObject routes = data.has("serverRoutes") && data.get("serverRoutes").isJsonObject()
            ? data.getAsJsonObject("serverRoutes") : new JsonObject();
        Environment environment = new Environment(
            route(root, routes, "sessionserver.mojang.com", "/sessionserver"),
            route(root, routes, "api.minecraftservices.com", "/minecraftservices"),
            route(root, routes, "api.mojang.com", "/api"), "AuthlibMixin");

        List<String> domains = new ArrayList<>();
        if (data.has("skinDomains")) {
            for (JsonElement entry : data.getAsJsonArray("skinDomains")) {
                if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException("skinDomains must contain strings");
                }
                String pattern = entry.getAsString();
                if (pattern.matches("\\*+")) {
                    LOGGER.warn("skinDomains contains a wildcard permitting all texture hosts");
                }
                domains.add(pattern);
            }
        }
        return new AuthConfig(environment, readKeys(data), List.copyOf(domains),
            feature("usernameCheck", enabled(meta, "feature.username_check")),
            feature("mojangNamespace", !enabled(meta, "feature.no_mojang_namespace")),
            proxy(System.getProperty("authlibinjector.mojangProxy")));
    }

    // Authlib 7 only uses HTTPS origins on port 443 for the three environment hosts.
    private static String route(String root, JsonObject routes, String host, String fallback) {
        for (String key : List.of("https://" + host + ":443", "https://" + host, host + ":443", host)) {
            for (var entry : routes.entrySet()) {
                if (!entry.getKey().equalsIgnoreCase(key)) continue;
                JsonElement value = entry.getValue();
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                    String path = value.getAsString();
                    if (path.startsWith("//")) path = URI.create(root).getScheme() + ":" + path;
                    if (!path.endsWith("/")) {
                        try {
                            return MetadataLoader.checked(path).toString();
                        } catch (IllegalArgumentException ignored) {
                            // An invalid entry must not prevent a less specific route from matching.
                        }
                    }
                }
                LOGGER.warn("Ignoring invalid serverRoutes destination for {}", key);
            }
        }
        return root + fallback;
    }

    private static ServicesKeySet readKeys(JsonObject data) throws IOException {
        List<ServicesKeyInfo> keys = new ArrayList<>();
        try (InputStream in = AuthConfig.class.getResourceAsStream("mojang_publickey.der")) {
            if (in == null) throw new IOException("Missing bundled Mojang key");
            keys.add(YggdrasilServicesKeyInfo.parse(in.readAllBytes()));
        }
        if (data.has("signaturePublickey")) {
            String pem = data.get("signaturePublickey").getAsString().strip();
            String start = "-----BEGIN PUBLIC KEY-----";
            String end = "-----END PUBLIC KEY-----";
            if (!pem.startsWith(start) || !pem.endsWith(end)) {
                throw new IllegalArgumentException("Invalid signaturePublickey PEM");
            }
            String encoded = pem.substring(start.length(), pem.length() - end.length()).replaceAll("\\s", "");
            keys.addFirst(YggdrasilServicesKeyInfo.parse(Base64.getDecoder().decode(encoded)));
        }
        List<ServicesKeyInfo> trusted = List.copyOf(keys);
        return type -> trusted;
    }

    private static boolean enabled(JsonObject meta, String name) {
        JsonElement value = meta.get(name);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean();
    }

    private static boolean feature(String name, boolean fallback) {
        String property = "authlibinjector." + name;
        return switch (System.getProperty(property, "default").toLowerCase(Locale.ROOT)) {
            case "default" -> fallback;
            case "enabled" -> true;
            case "disabled" -> false;
            default -> throw new IllegalArgumentException(property + " must be default, enabled or disabled");
        };
    }

    private static Proxy proxy(String address) {
        if (address == null) return Proxy.NO_PROXY;
        URI uri = URI.create(address);
        if (!"socks".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getPort() < 1
            || uri.getPort() > 65535 || uri.getUserInfo() != null || !uri.getPath().isEmpty()
            || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Expected authlibinjector.mojangProxy=socks://host:port");
        }
        return new Proxy(Proxy.Type.SOCKS, new InetSocketAddress(uri.getHost(), uri.getPort()));
    }
}
