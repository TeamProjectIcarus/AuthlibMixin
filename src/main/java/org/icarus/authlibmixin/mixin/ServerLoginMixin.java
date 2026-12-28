// Copyright (C) 2026 Team Project Icarus and contributors
// AGPL-3.0-or-later with the AUTHLIB-INJECTOR exception. See LICENSE and NOTICE.
package org.icarus.authlibmixin.mixin;

import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import net.minecraft.util.StringUtil;
import org.icarus.authlibmixin.AuthConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ServerLoginPacketListenerImpl.class)
abstract class ServerLoginMixin {
    @Redirect(method = "handleHello", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/StringUtil;isReasonablePlayerName(Ljava/lang/String;)Z"))
    private boolean authlibmixin$username(String name) {
        AuthConfig config = AuthConfig.current().orElse(null);
        if (config == null || config.usernameCheck()) return StringUtil.isReasonablePlayerName(name);
        return !name.isBlank() && name.length() <= 16
            && name.codePoints().noneMatch(c -> Character.isISOControl(c) || Character.isWhitespace(c) || c == 0xa7);
    }
}
