package gg.moonflower.etched.core;

import com.mojang.logging.LogUtils;
import gg.moonflower.etched.api.sound.download.SoundSourceManager;
import gg.moonflower.etched.common.component.MusicLabelComponent;
import gg.moonflower.etched.common.network.EtchedMessages;
import gg.moonflower.etched.common.sound.download.AudiusSource;
import gg.moonflower.etched.common.sound.download.BandcampSource;
import gg.moonflower.etched.common.sound.download.JamendoSource;
import gg.moonflower.etched.common.sound.download.SoundCloudSource;
import gg.moonflower.etched.core.registry.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import org.slf4j.Logger;

public class Etched implements ModInitializer {

    public static final String MOD_ID = "etched";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final EtchedConfig.Client CLIENT_CONFIG = new EtchedConfig.Client();
    public static final EtchedConfig.Server SERVER_CONFIG = new EtchedConfig.Server();

    public static Identifier etchedPath(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        SERVER_CONFIG.load();

        EtchedComponents.init();
        EtchedBlocks.init();
        EtchedItems.init();
        EtchedEntities.init();
        EtchedMenus.init();
        EtchedRecipes.init();
        EtchedSounds.init();
        EtchedVillagers.init();
        EtchedMessages.init();
        EtchedEvents.init();

        SoundSourceManager.registerSource(new SoundCloudSource());
        SoundSourceManager.registerSource(new BandcampSource());
        SoundSourceManager.registerSource(new AudiusSource());
        SoundSourceManager.registerSource(new JamendoSource());

        CauldronInteractions.WATER.put(EtchedItems.MUSIC_LABEL, (state, level, pos, player, hand, stack) -> {
            MusicLabelComponent label = stack.get(EtchedComponents.MUSIC_LABEL);
            if (label == null || !label.isColored()) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }

            if (!level.isClientSide()) {
                ItemStack newStack = stack.copy();
                newStack.set(EtchedComponents.MUSIC_LABEL, label.withColor(-1, -1));
                player.setItemInHand(hand, newStack);
                player.awardStat(Stats.CLEAN_ARMOR);
                LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            }

            return InteractionResult.SUCCESS;
        });

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
            output.accept(EtchedItems.MUSIC_LABEL);
            output.accept(EtchedItems.BLANK_MUSIC_DISC);
            output.accept(EtchedItems.BOOMBOX);
            output.accept(EtchedItems.ALBUM_COVER);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.REDSTONE_BLOCKS).register(output -> output.accept(EtchedItems.JUKEBOX_MINECART));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
            output.accept(EtchedBlocks.ETCHING_TABLE);
            output.accept(EtchedBlocks.ALBUM_JUKEBOX);
            output.accept(EtchedBlocks.RADIO);
        });
    }
}
