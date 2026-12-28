// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin.mixin;

import com.mojang.authlib.yggdrasil.TextureUrlChecker;

import java.util.List;

import org.icarus.authlibmixin.AuthConfig;
import org.icarus.authlibmixin.DomainPattern;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TextureUrlChecker.class)
abstract class TextureUrlCheckerMixin {
    @Shadow
    @Final
    private static List<String> ALLOWED_DOMAINS;

    // Keep Authlib's URL parsing, scheme and blocked-domain checks in place.
    @Inject(method = "isDomainOnList", at = @At("RETURN"), cancellable = true)
    private static void authlibmixin$domains(String domain, List<String> list, CallbackInfoReturnable<Boolean> cir) {
        if (list == ALLOWED_DOMAINS && !cir.getReturnValueZ()) {
            AuthConfig config = AuthConfig.current().orElse(null);
            if (config != null && DomainPattern.matches(config.skinDomains(), domain)) cir.setReturnValue(true);
        }
    }
}
