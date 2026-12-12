package com.multickworld;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MultickWorld implements ModInitializer {
    public static final String MOD_ID = "multickworld";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        //? if >=1.21 {
        LOGGER.info("MultickWorld initialized (1.21+)");
        //?} else {
        /*LOGGER.info("MultickWorld initialized (pre-1.21)");
        *///?}
    }
}
