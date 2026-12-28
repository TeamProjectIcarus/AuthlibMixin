// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.ServicesKeyType;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class AuthConfigTest {
  private static AuthConfig prefetched(String json) throws IOException {
    String base64 = Base64.getEncoder().encodeToString(json.getBytes(UTF_8));
    return MetadataLoader.load("login.example.org/ygg///", base64 + "\r\n");
  }

  @Test
  void defaultPathsAndFeatures() throws Exception {
    var config = prefetched("{}");
    var env = config.environment();
    assertEquals("https://login.example.org/ygg/sessionserver", env.sessionHost());
    assertEquals("https://login.example.org/ygg/api", env.profilesHost());
    assertEquals("https://login.example.org/ygg/minecraftservices", env.servicesHost());
    assertTrue(config.mojangNamespace());
    assertFalse(config.usernameCheck());
    assertEquals(1, config.keys().keys(ServicesKeyType.PROFILE_PROPERTY).size());
  }

  @Test
  void routesAndFlags() throws Exception {
    var config = prefetched("""
        {
          "serverRoutes": {
            "api.mojang.com": "https://fallback.example.org",
            "api.mojang.com:443": "https://port.example.org",
            "HTTPS://API.MOJANG.COM": "//profiles.example.org/v2",
            "https://sessionserver.mojang.com": "https://bad.example.org/",
            "sessionserver.mojang.com:443": "https://session.example.org",
            "api.minecraftservices.com": "https://user:pass@services.example.org"
          },
          "meta": {"feature.no_mojang_namespace":true, "feature.username_check":true},
          "skinDomains": ["*.example.org"]
        }
        """);
    assertEquals("https://profiles.example.org/v2", config.environment().profilesHost());
    assertEquals("https://session.example.org", config.environment().sessionHost());
    assertEquals("https://login.example.org/ygg/minecraftservices", config.environment().servicesHost());
    assertTrue(config.usernameCheck());
    assertFalse(config.mojangNamespace());
    assertTrue(DomainPattern.matches(config.skinDomains(), "a.example.org"));
  }

  @Test
  void discoversRelativeApiAfterHttpRedirect() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/start", exchange -> {
      try (exchange) {
        exchange.getResponseHeaders().add("Location", "/landing/");
        exchange.sendResponseHeaders(302, -1);
      }
    });
    server.createContext("/landing/", exchange -> {
      try (exchange) {
        exchange.getResponseHeaders().add("X-Authlib-Injector-API-Location", "auth/");
        exchange.sendResponseHeaders(200, -1);
      }
    });
    server.createContext("/landing/auth/", exchange -> {
      try (exchange) {
        exchange.sendResponseHeaders(200, 2);
        exchange.getResponseBody().write("{}".getBytes(UTF_8));
      }
    });
    server.start();
    try {
      String base = "http://127.0.0.1:" + server.getAddress().getPort();
      assertEquals(base + "/landing/auth/api", MetadataLoader.load(base + "/start", null).environment().profilesHost());
      assertThrows(IOException.class, () -> MetadataLoader.load(base + "/missing", null));
    } finally {
      server.stop(0);
    }
  }

  @Test
  void badMetadataAndUrlsAreRejected() {
    assertThrows(IllegalArgumentException.class, () -> prefetched("{\"signaturePublickey\":\"bad\"}"));
    assertThrows(IllegalArgumentException.class, () -> prefetched("{\"skinDomains\":[1]}"));
    assertThrows(IllegalArgumentException.class, () -> MetadataLoader.load("https://host", "!"));
    for (String value : new String[]{"", "file:///path", "https://host:0", "https://host:65536",
        "https://user@host", "https://host?key=1", "https://host/#frag"}) {
      assertThrows(IllegalArgumentException.class, () -> MetadataLoader.load(value, "e30="), value);
    }
  }

  @Test
  void verifiesPropertiesWithMetadataKeyAndRejectsTampering() throws Exception {
    var generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(4096);
    var pair = generator.generateKeyPair();
    var data = new JsonObject();
    data.addProperty("signaturePublickey", "-----BEGIN PUBLIC KEY-----\n"
        + Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----");
    var keys = AuthConfig.parse("https://example.org", data).keys();
    var signer = Signature.getInstance("SHA1withRSA");
    signer.initSign(pair.getPrivate());
    signer.update("original".getBytes(UTF_8));
    String signature = Base64.getEncoder().encodeToString(signer.sign());
    assertEquals(2, keys.keys(ServicesKeyType.PROFILE_KEY).size());
    var propertyKeys = keys.keys(ServicesKeyType.PROFILE_PROPERTY);
    assertTrue(propertyKeys.stream().anyMatch(key -> key.validateProperty(new Property("textures", "original", signature))));
    assertFalse(propertyKeys.stream().anyMatch(key -> key.validateProperty(new Property("textures", "modified", signature))));
  }

  @Test
  void domainsMatchLiteralsSuffixesAndNonOverlappingWildcards() {
    assertTrue(DomainPattern.matches("cdn.test", "cdn.test"));
    assertFalse(DomainPattern.matches("cdn.test", "fakecdn.test"));
    assertTrue(DomainPattern.matches(".cdn.test", "a.cdn.test"));
    assertFalse(DomainPattern.matches(".cdn.test", "cdn.test"));
    assertTrue(DomainPattern.matches("*.cdn.*", "a.b.cdn.test"));
    assertFalse(DomainPattern.matches("a*b*bc", "abc"));
    assertFalse(DomainPattern.matches("ab*bc", "abc"));
    assertTrue(DomainPattern.matches("**", "cdn.test"));
    assertFalse(DomainPattern.matches("", "cdn.test"));
  }
}
