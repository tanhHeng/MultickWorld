package com.multickworld;

import com.multickworld.command.CrossTeleport;
import com.multickworld.command.WorldCommand;
import com.multickworld.net.LoginRouter;
import com.multickworld.social.GlobalTab;
import com.multickworld.text.Messages;
import com.multickworld.world.ChildServer;
import com.multickworld.world.WorldManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MultickWorld implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("multickworld");

    @Override
    public void onInitialize() {
        Messages.load();
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (!(server instanceof ChildServer)) Messages.load();
        });
        WorldManager.install();
        LoginRouter.install();
        GlobalTab.install();
        WorldCommand.register();
        CrossTeleport.install();
    }
}
