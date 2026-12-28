// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin.mixin;

import com.mojang.authlib.Environment;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.yggdrasil.ServicesKeySet;
import com.mojang.authlib.yggdrasil.YggdrasilMinecraftSessionService;

import java.net.Proxy;
import java.util.UUID;

import org.icarus.authlibmixin.AuthConfig;
import org.icarus.authlibmixin.MojangNamespace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = YggdrasilMinecraftSessionService.class)
abstract class SessionServiceMixin {
    @Unique
    private MojangNamespace authlibmixin$mojang;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void authlibmixin$init(ServicesKeySet servicesKeySet, Proxy proxy, Environment env, CallbackInfo ci) {
        AuthConfig config = AuthConfig.current().orElse(null);
        if (config != null && config.mojangNamespace() && env == config.environment()) {
            authlibmixin$mojang = new MojangNamespace(config.mojangProxy());
        }
    }

    @Inject(method = "fetchProfileUncached", at = @At("HEAD"), cancellable = true)
    private void authlibmixin$lookup(UUID profileId, boolean requireSecure, CallbackInfoReturnable<ProfileResult> cir) {
        if (authlibmixin$mojang != null && MojangNamespace.isMasked(profileId)) {
            cir.setReturnValue(authlibmixin$mojang.fetchProfile(profileId, requireSecure));
        }
    }
}
