package gg.moonflower.etched.core.registry;

import gg.moonflower.etched.common.component.DiscAppearanceComponent;
import gg.moonflower.etched.common.component.MusicLabelComponent;
import gg.moonflower.etched.common.item.AlbumCoverItem;
import gg.moonflower.etched.common.item.BoomboxItem;
import gg.moonflower.etched.common.item.MinecartJukeboxItem;
import gg.moonflower.etched.common.item.MusicLabelItem;
import gg.moonflower.etched.core.Etched;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

import java.util.function.Function;

public class EtchedItems {

    public static final Item MUSIC_LABEL = register("music_label", MusicLabelItem::new, new Item.Properties().component(EtchedComponents.MUSIC_LABEL, MusicLabelComponent.DEFAULT));
    public static final Item BLANK_MUSIC_DISC = register("blank_music_disc", Item::new, new Item.Properties());
    public static final Item ETCHED_MUSIC_DISC = register("etched_music_disc", Item::new, new Item.Properties().component(EtchedComponents.DISC_APPEARANCE, DiscAppearanceComponent.DEFAULT).stacksTo(1));
    public static final Item JUKEBOX_MINECART = register("jukebox_minecart", MinecartJukeboxItem::new, new Item.Properties().stacksTo(1));
    public static final Item BOOMBOX = register("boombox", BoomboxItem::new, new Item.Properties().stacksTo(1));
    public static final Item ALBUM_COVER = register("album_cover", AlbumCoverItem::new, new Item.Properties().stacksTo(1));

    public static void init() {
    }

    static Item register(String id, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Etched.etchedPath(id));
        Item item = factory.apply(properties.setId(key));
        if (item instanceof BlockItem blockItem) {
            blockItem.registerBlocks(Item.BY_BLOCK, item);
        }
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }
}
