// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import com.mojang.authlib.Environment;
import com.mojang.authlib.ProfileLookupCallback;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProfileRepositoryTest {
  private static final UUID ID = UUID.fromString("11111111-2222-4333-8444-555555555555");
  private static final UUID MASKED = UUID.fromString("11111111-2222-c333-8444-555555555555");
  private static final String PROFILE = """
      {"id":"11111111222243338444555555555555","name":"Alex",
       "properties":[{"name":"textures","value":"skin","signature":"signature"}]}
      """;
  private final List<String> queries = new CopyOnWriteArrayList<>();
  private HttpServer server;
  private String base;

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      try (exchange) {
        String body = new String(exchange.getRequestBody().readAllBytes(), UTF_8);
        String method = exchange.getRequestMethod();
        queries.add((method + " " + exchange.getRequestURI() + " " + body).strip());
        byte[] response = (method.equals("GET") ? PROFILE : "[" + PROFILE + "]").getBytes(UTF_8);
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
      }
    });
    server.start();
    base = "http://127.0.0.1:" + server.getAddress().getPort();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  @Test
  void splitsAndReassemblesMixedRequests() {
    var repository = new ProfileRepository(new ProfileRepository.Endpoint(base + "/local", Proxy.NO_PROXY),
        new ProfileRepository.Endpoint(base + "/official", Proxy.NO_PROXY));
    Map<String, UUID> profiles = new HashMap<>();
    List<String> failed = new ArrayList<>();
    repository.findProfilesByNames(new String[]{"alex", "ALEX", "Alex@mojang", "missing", null, ""},
        new ProfileLookupCallback() {
          public void onProfileLookupSucceeded(String name, UUID id) {
            profiles.put(name, id);
          }

          public void onProfileLookupFailed(String name, Exception cause) {
            failed.add(name);
          }
        });
    assertEquals(Map.of("Alex", ID, "Alex@mojang", MASKED), profiles);
    assertEquals(List.of("missing"), failed);
    assertEquals(List.of("POST /local/profiles/minecraft [\"alex\",\"missing\"]",
        "POST /official/profiles/minecraft [\"Alex\"]"), queries);
    assertEquals(MASKED, repository.findProfileByName("Alex@MOJANG").orElseThrow().id());
  }

  @Test
  void disabledNamespaceKeepsSuffixOnLocalService() {
    var repository = new ProfileRepository(new ProfileRepository.Endpoint(base, Proxy.NO_PROXY), null);
    assertTrue(repository.findProfileByName("Alex@mojang").isEmpty());
    assertEquals(List.of("POST /profiles/minecraft [\"Alex@mojang\"]"), queries);
  }

  @Test
  void profileLookupPreservesMaskedIdentityAndSignedProperties() {
    var lookup = new MojangNamespace(Proxy.NO_PROXY, new Environment(base, base, base, "test"));
    var result = lookup.fetchProfile(MASKED, true);
    assertTrue(MojangNamespace.isMasked(MASKED));
    assertFalse(MojangNamespace.isMasked(ID));
    assertEquals(ID, MojangNamespace.unmask(MASKED));
    assertEquals(MASKED, result.profile().id());
    assertEquals("Alex@mojang", result.profile().name());
    assertEquals("signature", lookup.getPackedTextures(result.profile()).signature());
    assertEquals(List.of("GET /session/minecraft/profile/11111111222243338444555555555555?unsigned=false"), queries);
  }
}
