package gg.moonflower.etched.core.registry;

import gg.moonflower.etched.common.block.AlbumJukeboxBlock;
import gg.moonflower.etched.common.block.EtchingTableBlock;
import gg.moonflower.etched.common.block.RadioBlock;
import gg.moonflower.etched.common.blockentity.AlbumJukeboxBlockEntity;
import gg.moonflower.etched.common.blockentity.RadioBlockEntity;
import gg.moonflower.etched.common.item.PortalRadioItem;
import gg.moonflower.etched.core.Etched;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.Set;
import java.util.function.Function;

public class EtchedBlocks {

    public static final Block ETCHING_TABLE = registerWithItem("etching_table", EtchingTableBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(2.5F).sound(SoundType.WOOD));
    public static final Block ALBUM_JUKEBOX = registerWithItem("album_jukebox", AlbumJukeboxBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.JUKEBOX));
    public static final Block RADIO = registerWithItem("radio", RadioBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.JUKEBOX).noOcclusion());
    public static final Item PORTAL_RADIO_ITEM = EtchedItems.register("portal_radio", properties -> new PortalRadioItem(RADIO, properties), new Item.Properties());

    public static final BlockEntityType<AlbumJukeboxBlockEntity> ALBUM_JUKEBOX_BE = registerBlockEntity("album_jukebox", new BlockEntityType<>(AlbumJukeboxBlockEntity::new, Set.of(ALBUM_JUKEBOX)));
    public static final BlockEntityType<RadioBlockEntity> RADIO_BE = registerBlockEntity("radio", new BlockEntityType<>(RadioBlockEntity::new, Set.of(RADIO)));

    public static void init() {
    }

    private static <T extends BlockEntityType<?>> T registerBlockEntity(String id, T type) {
        return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Etched.etchedPath(id), type);
    }

    /**
     * Registers a block with a simple item.
     *
     * @param id         The id of the block
     * @param factory    The factory to create the block
     * @param properties The properties of the block to register
     * @return The registered block
     */
    private static Block registerWithItem(String id, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        Block block = Blocks.register(ResourceKey.create(Registries.BLOCK, Etched.etchedPath(id)), factory, properties);
        EtchedItems.register(id, itemProperties -> new BlockItem(block, itemProperties), new Item.Properties().useBlockDescriptionPrefix());
        return block;
    }
}
