package gg.moonflower.etched.client;

import gg.moonflower.etched.client.screen.EditMusicLabelScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import gg.moonflower.etched.core.mixin.client.level.ClientLevelAccessor;
import gg.moonflower.etched.core.mixin.client.render.LevelEventHandlerAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.ApiStatus;

import java.util.Collections;
import java.util.Map;

/**
 * Client-only helpers that are safe to reference from common code as long as they are only invoked on the client.
 */
@ApiStatus.Internal
public final class EtchedClientHooks {

    /**
     * The arm a boombox is being played in, attached to humanoid render states.
     */
    public static final RenderStateDataKey<HumanoidArm> BOOMBOX_ARM = RenderStateDataKey.create(() -> "etched:boombox_arm");

    private EtchedClientHooks() {
    }

    /**
     * @return The map of currently playing "jukebox" sounds in the current client level
     */
    public static Map<BlockPos, SoundInstance> getPlayingJukeboxSongs() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return Collections.emptyMap();
        }
        return getPlayingJukeboxSongs(level);
    }

    public static Map<BlockPos, SoundInstance> getPlayingJukeboxSongs(ClientLevel level) {
        return ((LevelEventHandlerAccessor) ((ClientLevelAccessor) level).getLevelEventHandler()).getPlayingJukeboxSongs();
    }

    /**
     * Spawns a note particle above the specified position if a sound is actively playing there.
     */
    public static void spawnNoteParticle(Level level, BlockPos pos, RandomSource random, double yOffset) {
        Minecraft minecraft = Minecraft.getInstance();
        Map<BlockPos, SoundInstance> sounds = getPlayingJukeboxSongs();
        SoundInstance sound = sounds.get(pos);
        if (sound != null && minecraft.getSoundManager().isActive(sound)) {
            level.addParticle(ParticleTypes.NOTE, pos.getX() + 0.5D, pos.getY() + yOffset, pos.getZ() + 0.5D, random.nextInt(25) / 24D, 0, 0);
        }
    }

    public static void openMusicLabelEditScreen(Player player, InteractionHand hand, ItemStack stack) {
        Minecraft.getInstance().gui.setScreen(new EditMusicLabelScreen(player, hand, stack));
    }

    public static void setNowPlaying(Component text) {
        Minecraft.getInstance().gui.hud.setNowPlaying(text);
    }
}
