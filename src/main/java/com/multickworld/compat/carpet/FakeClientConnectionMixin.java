package com.multickworld.compat.carpet;

import carpet.patches.FakeClientConnection;
import com.multickworld.social.Presence;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = FakeClientConnection.class, remap = false)
abstract class FakeClientConnectionMixin implements Presence.FakeConnection {
}
