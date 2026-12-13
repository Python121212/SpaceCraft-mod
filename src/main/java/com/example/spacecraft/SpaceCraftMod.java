package com.example.spacecraft;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(SpaceCraftMod.MOD_ID)
public class SpaceCraftMod {

    public static final String MOD_ID = "spacecraft";

    private static final Logger LOGGER = LogUtils.getLogger();

    public SpaceCraftMod() {
        LOGGER.info("Hello from {}!", MOD_ID);
    }
}
