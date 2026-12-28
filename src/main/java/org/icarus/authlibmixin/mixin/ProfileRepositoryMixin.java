// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin.mixin;

import com.mojang.authlib.Environment;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.yggdrasil.YggdrasilGameProfileRepository;
import com.mojang.authlib.yggdrasil.response.NameAndId;

import java.net.Proxy;
import java.util.Optional;

import org.icarus.authlibmixin.AuthConfig;
import org.icarus.authlibmixin.ProfileRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = YggdrasilGameProfileRepository.class)
abstract class ProfileRepositoryMixin {
    @Unique
    private ProfileRepository authlibmixin$repository;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void authlibmixin$init(Proxy proxy, Environment environment, CallbackInfo ci) {
        AuthConfig config = AuthConfig.current().orElse(null);
        if (config != null && environment == config.environment()) {
            authlibmixin$repository = new ProfileRepository(config, proxy);
        }
    }

    @Inject(method = "findProfileByName", at = @At("HEAD"), cancellable = true)
    private void authlibmixin$single(String name, CallbackInfoReturnable<Optional<NameAndId>> cir) {
        if (authlibmixin$repository != null) cir.setReturnValue(authlibmixin$repository.findProfileByName(name));
    }

    @Inject(method = "findProfilesByNames", at = @At("HEAD"), cancellable = true)
    private void authlibmixin$bulk(String[] names, ProfileLookupCallback callback, CallbackInfo ci) {
        if (authlibmixin$repository != null) {
            authlibmixin$repository.findProfilesByNames(names, callback);
            ci.cancel();
        }
    }
}
