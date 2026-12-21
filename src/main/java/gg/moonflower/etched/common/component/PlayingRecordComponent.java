package gg.moonflower.etched.common.component;

import com.mojang.serialization.Codec;
import gg.moonflower.etched.api.record.PlayableRecord;
import gg.moonflower.etched.core.Etched;
import gg.moonflower.etched.core.registry.EtchedComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TooltipProvider;

import java.util.function.Consumer;

public final class PlayingRecordComponent implements TooltipProvider {

    // Stored as a template so the component can be parsed before item components are bound
    public static final Codec<PlayingRecordComponent> CODEC = ItemStackTemplate.CODEC.xmap(PlayingRecordComponent::new, component -> component.template);
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayingRecordComponent> STREAM_CODEC = ItemStackTemplate.STREAM_CODEC.map(PlayingRecordComponent::new, component -> component.template);

    private final ItemStackTemplate template;
    private ItemStack stack;

    private PlayingRecordComponent(ItemStackTemplate template) {
        this.template = template;
    }

    public PlayingRecordComponent(ItemStack stack) {
        this(ItemStackTemplate.fromNonEmptyStack(stack));
        this.stack = stack.copy();
    }

    public ItemStack stack() {
        if (this.stack == null) {
            this.stack = this.template.create();
        }
        return this.stack;
    }

    private static final Component RECORDS = Component.translatable("item." + Etched.MOD_ID + ".boombox.records");

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag, DataComponentGetter components) {
        ItemStack stack = this.stack();
        if (!stack.isEmpty()) {
            tooltipAdder.accept(Component.empty());
            tooltipAdder.accept(RECORDS);
            stack.addToTooltip(EtchedComponents.ALBUM_COVER, context, TooltipDisplay.DEFAULT, tooltipAdder, tooltipFlag);
            stack.addToTooltip(DataComponents.JUKEBOX_PLAYABLE, context, TooltipDisplay.DEFAULT, tooltipAdder, tooltipFlag);
            PlayableRecord.addToTooltip(stack, context, tooltipAdder);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || this.getClass() != o.getClass()) {
            return false;
        }

        PlayingRecordComponent that = (PlayingRecordComponent) o;
        return this.template.equals(that.template);
    }

    @Override
    public int hashCode() {
        return this.template.hashCode();
    }
}
