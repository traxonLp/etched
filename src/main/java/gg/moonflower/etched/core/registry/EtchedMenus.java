package gg.moonflower.etched.core.registry;

import gg.moonflower.etched.common.menu.*;
import gg.moonflower.etched.core.Etched;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public class EtchedMenus {

    public static final MenuType<EtchingMenu> ETCHING_MENU = register("etching_table", new MenuType<>(EtchingMenu::new, FeatureFlags.VANILLA_SET));
    public static final ExtendedMenuType<AlbumJukeboxMenu, BlockPos> ALBUM_JUKEBOX_MENU = register("album_jukebox", new ExtendedMenuType<>((windowId, inv, pos) -> new AlbumJukeboxMenu(windowId, inv, pos), BlockPos.STREAM_CODEC));
    public static final MenuType<BoomboxMenu> BOOMBOX_MENU = register("boombox", new MenuType<>(BoomboxMenu::new, FeatureFlags.VANILLA_SET));
    public static final MenuType<AlbumCoverMenu> ALBUM_COVER_MENU = register("album_cover", new MenuType<>(AlbumCoverMenu::new, FeatureFlags.VANILLA_SET));
    public static final ExtendedMenuType<RadioMenu, String> RADIO_MENU = register("radio", new ExtendedMenuType<>((windowId, inv, url) -> new RadioMenu(windowId, url), ByteBufCodecs.STRING_UTF8));

    public static void init() {
    }

    private static <T extends AbstractContainerMenu, M extends MenuType<T>> M register(String id, M type) {
        return Registry.register(BuiltInRegistries.MENU, Etched.etchedPath(id), type);
    }
}
