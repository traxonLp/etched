package gg.moonflower.etched.core;

import gg.moonflower.etched.client.render.item.AlbumCoverItemRenderer;
import gg.moonflower.etched.client.render.item.EtchedItemModelProperties;
import gg.moonflower.etched.client.screen.ContainerSearch;
import gg.moonflower.etched.client.screen.*;
import gg.moonflower.etched.common.network.play.handler.EtchedClientPlayPacketHandler;
import gg.moonflower.etched.core.registry.EtchedEntities;
import gg.moonflower.etched.core.registry.EtchedMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.MinecartRenderer;

public class EtchedClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Etched.CLIENT_CONFIG.load();

        EtchedClientPlayPacketHandler.init();
        EtchedItemModelProperties.init();
        AlbumCoverItemRenderer.init();
        ContainerSearch.init();

        MenuScreens.register(EtchedMenus.ETCHING_MENU, EtchingScreen::new);
        MenuScreens.register(EtchedMenus.ALBUM_JUKEBOX_MENU, AlbumJukeboxScreen::new);
        MenuScreens.register(EtchedMenus.BOOMBOX_MENU, BoomboxScreen::new);
        MenuScreens.register(EtchedMenus.ALBUM_COVER_MENU, AlbumCoverScreen::new);
        MenuScreens.register(EtchedMenus.RADIO_MENU, RadioScreen::new);

        EntityRendererRegistry.register(EtchedEntities.JUKEBOX_MINECART, context -> new MinecartRenderer(context, ModelLayers.MINECART));
    }
}
