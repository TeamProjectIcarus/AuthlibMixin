// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin.mixin;

import net.minecraft.server.Services;
import org.icarus.authlibmixin.AuthConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Services.class)
abstract class ServicesMixin {
    // Ignite can log a failed transformation and keep loading the original class.
    @Inject(method = "create", at = @At("RETURN"))
    private static void authlibmixin$verify(CallbackInfoReturnable<Services> cir) {
        AuthConfig config = AuthConfig.current().orElse(null);
        if (config != null && cir.getReturnValue().servicesKeySet() != config.keys()) {
            throw new IllegalStateException("AuthlibMixin could not install the configured authentication service");
        }
    }
}
