package ru.swemhm;

import net.minecraftforge.fml.common.Mod;

@Mod(HorseManager.ID)
public class HorseManager {
    public static final String ID = "swemhorsemanager";

    public HorseManager() {
        Network.register();
    }
}
