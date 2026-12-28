// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin.mixin;

import com.mojang.authlib.Environment;
import com.mojang.authlib.minecraft.client.MinecraftClient;
import com.mojang.authlib.yggdrasil.ServicesKeySet;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo;

import java.net.URL;

import org.icarus.authlibmixin.AuthConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = YggdrasilAuthenticationService.class)
abstract class AuthenticationServiceMixin {
    @Shadow
    @Final
    private Environment environment;

    // Only the online constructor calls get(). Preserve explicit environments and createOffline().
    @Redirect(
        method = "<init>(Ljava/net/Proxy;Lcom/mojang/authlib/yggdrasil/ServicesKeySet;Lcom/mojang/authlib/Environment;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/authlib/yggdrasil/YggdrasilServicesKeyInfo;get(Ljava/net/URL;Lcom/mojang/authlib/minecraft/client/MinecraftClient;)Lcom/mojang/authlib/yggdrasil/ServicesKeySet;"
        )
    )
    private ServicesKeySet authlibmixin$keys(URL url, MinecraftClient client) {
        AuthConfig config = AuthConfig.current().orElse(null);
        if (config != null && environment == config.environment()) return config.keys();
        return YggdrasilServicesKeyInfo.get(url, client);
    }
}
