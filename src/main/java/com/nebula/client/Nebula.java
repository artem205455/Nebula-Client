package com.nebula.client;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.integrity.IntegrityChecker;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * The Forge entry point, and the only class Forge knows about.
 *
 * <p>Everything else lives behind {@link Client}. This class does one thing per
 * phase and nothing else, so the mod's lifecycle stays readable: the client is
 * assembled during init, and the installation is checked off the game thread
 * straight after.</p>
 */
@Mod(modid = Brand.MOD_ID, name = Brand.NAME, version = Brand.VERSION,
        acceptedMinecraftVersions = "[" + Brand.MINECRAFT_VERSION + "]",
        clientSideOnly = true)
public final class Nebula {

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // clientSideOnly keeps this jar off a dedicated server; the guard is the
        // second lock on the same door, because a crash there would be somebody
        // else's outage.
        if (FMLCommonHandler.instance().getSide() != Side.CLIENT) {
            return;
        }
        Client.get().bootstrap();
        IntegrityChecker.refreshAsync();
    }
}
