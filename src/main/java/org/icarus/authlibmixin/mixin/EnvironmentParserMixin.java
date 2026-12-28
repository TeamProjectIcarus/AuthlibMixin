// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin.mixin;

import com.mojang.authlib.Environment;
import com.mojang.authlib.EnvironmentParser;

import java.util.Optional;

import org.icarus.authlibmixin.AuthConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// PaperAuthenticationService and its superclass resolve separate Environment fields here.
@Mixin(value = EnvironmentParser.class)
abstract class EnvironmentParserMixin {
    @Inject(method = "getEnvironmentFromProperties", at = @At("HEAD"), cancellable = true)
    private static void authlibmixin$environment(CallbackInfoReturnable<Optional<Environment>> cir) {
        Optional<Environment> environment = AuthConfig.current().map(AuthConfig::environment);
        if (environment.isPresent()) cir.setReturnValue(environment);
    }
}
