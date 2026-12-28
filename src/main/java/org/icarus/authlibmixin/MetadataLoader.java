// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class MetadataLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("AuthlibMixin");
    private static final int MAX_BYTES = 1024 * 1024;

    private MetadataLoader() {
    }

    static AuthConfig load(String address, String prefetched) throws IOException {
        String input = address.strip();
        URI root = checked(input.contains("://") ? input : "https://" + input);
        if (prefetched != null) {
            byte[] bytes = Base64.getDecoder().decode(prefetched.replace("\n", "").replace("\r", ""));
            return parse(root, bytes);
        }

        boolean discovered = false;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection connection = (HttpURLConnection) root.toURL().openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            try {
                int status = connection.getResponseCode();
                String next = null;
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    next = connection.getHeaderField("Location");
                } else if (!discovered) {
                    String location = connection.getHeaderField("X-Authlib-Injector-API-Location");
                    if (location != null && !trim(root).equals(trim(root.resolve(location)))) {
                        next = location;
                        discovered = true;
                    }
                }
                if (next != null) {
                    URI destination = checked(root.resolve(next).toString());
                    if (root.getScheme().equalsIgnoreCase("https") && destination.getScheme().equalsIgnoreCase("http")) {
                        throw new IOException("Refusing HTTPS downgrade during API discovery");
                    }
                    root = destination;
                    continue;
                }
                if (status != 200) {
                    throw new IOException("Yggdrasil metadata request returned HTTP " + status);
                }
                try (InputStream stream = connection.getInputStream()) {
                    return parse(root, stream.readNBytes(MAX_BYTES + 1));
                }
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException("Too many Yggdrasil API redirects");
    }

    private static String trim(URI uri) {
        return uri.toString().replaceFirst("/+$", "");
    }

    private static AuthConfig parse(URI root, byte[] bytes) throws IOException {
        if (bytes.length > MAX_BYTES) {
            throw new IOException("Yggdrasil metadata exceeds 1 MiB");
        }
        JsonObject json = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        return AuthConfig.parse(trim(root), json);
    }

    static URI checked(String address) {
        URI uri = URI.create(address);
        if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
            || uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
            || uri.getRawFragment() != null || uri.getPort() == 0 || uri.getPort() > 65535
            || uri.getRawAuthority().endsWith(":")) {
            throw new IllegalArgumentException("Expected an HTTP(S) API URL without credentials, query or fragment");
        }
        if (uri.getScheme().equalsIgnoreCase("http") && !uri.getHost().equalsIgnoreCase("localhost")
            && !uri.getHost().equals("127.0.0.1") && !uri.getHost().equals("[::1]")) {
            LOGGER.warn("Using unencrypted HTTP for Yggdrasil host {}. Prefer HTTPS.", uri.getHost());
        }
        return uri;
    }
}
