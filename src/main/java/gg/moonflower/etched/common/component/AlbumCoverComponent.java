package gg.moonflower.etched.common.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gg.moonflower.etched.api.record.PlayableRecord;
import gg.moonflower.etched.core.registry.EtchedComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TooltipProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public class AlbumCoverComponent implements TooltipProvider {

    public static final int MAX_RECORDS = 9;
    public static final Codec<AlbumCoverComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.optionalEmptyMap(ItemStackTemplate.CODEC)
                    .listOf(0, MAX_RECORDS)
                    .fieldOf("items")
                    .forGetter(component -> component.templates),
            ItemStackTemplate.CODEC
                    .optionalFieldOf("coverStack")
                    .forGetter(component -> component.coverTemplate)
    ).apply(instance, AlbumCoverComponent::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, AlbumCoverComponent> STREAM_CODEC = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC.apply(ByteBufCodecs::optional).apply(ByteBufCodecs.list(MAX_RECORDS)),
            component -> component.templates,
            ItemStackTemplate.STREAM_CODEC.apply(ByteBufCodecs::optional),
            component -> component.coverTemplate,
            AlbumCoverComponent::new);

    // Items are stored as templates so the component can be parsed before item components are bound
    private final List<Optional<ItemStackTemplate>> templates;
    private final Optional<ItemStackTemplate> coverTemplate;
    private NonNullList<ItemStack> items;
    private List<ItemStack> itemsView;
    private ItemStack coverStack;

    private AlbumCoverComponent(List<Optional<ItemStackTemplate>> templates, Optional<ItemStackTemplate> coverTemplate) {
        this.templates = List.copyOf(templates.subList(0, Math.min(MAX_RECORDS, templates.size())));
        this.coverTemplate = coverTemplate.map(template -> template.withCount(1));
    }

    private static AlbumCoverComponent of(List<ItemStack> items, ItemStack coverStack) {
        List<Optional<ItemStackTemplate>> templates = new ArrayList<>(MAX_RECORDS);
        for (int i = 0; i < Math.min(MAX_RECORDS, items.size()); i++) {
            ItemStack stack = items.get(i);
            templates.add(stack == null || stack.isEmpty() ? Optional.empty() : Optional.of(ItemStackTemplate.fromNonEmptyStack(stack)));
        }
        return new AlbumCoverComponent(templates, coverStack.isEmpty() ? Optional.empty() : Optional.of(ItemStackTemplate.fromNonEmptyStack(coverStack)));
    }

    private NonNullList<ItemStack> items() {
        if (this.items == null) {
            NonNullList<ItemStack> items = NonNullList.withSize(MAX_RECORDS, ItemStack.EMPTY);
            for (int i = 0; i < this.templates.size(); i++) {
                int slot = i;
                this.templates.get(i).ifPresent(template -> items.set(slot, template.create()));
            }
            this.items = items;
            this.itemsView = Collections.unmodifiableList(items);
        }
        return this.items;
    }

    public ItemStack getRecord(int slot) {
        return slot >= 0 && slot < MAX_RECORDS ? this.items().get(slot) : ItemStack.EMPTY;
    }

    public ItemStack getCoverStack() {
        if (this.coverStack == null) {
            this.coverStack = this.coverTemplate.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
        }
        return this.coverStack;
    }

    public List<ItemStack> getItems() {
        this.items();
        return this.itemsView;
    }

    public boolean isEmpty() {
        for (Optional<ItemStackTemplate> template : this.templates) {
            if (template.isPresent()) {
                return false;
            }
        }
        return true;
    }

    public Builder toBuilder() {
        return new Builder(this);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static Builder builder(ItemStack stack) {
        AlbumCoverComponent.Builder builder;
        AlbumCoverComponent component = stack.get(EtchedComponents.ALBUM_COVER);
        if (component != null) {
            builder = component.toBuilder();
        } else {
            builder = AlbumCoverComponent.builder();
        }
        return builder;
    }

    public static boolean isValid(ItemStack stack) {
        return PlayableRecord.isPlayableRecord(stack) && !stack.has(EtchedComponents.ALBUM_COVER);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || this.getClass() != o.getClass()) {
            return false;
        }

        AlbumCoverComponent component = (AlbumCoverComponent) o;
        return this.trimmedTemplates().equals(component.trimmedTemplates()) && this.coverTemplate.equals(component.coverTemplate);
    }

    private List<Optional<ItemStackTemplate>> trimmedTemplates() {
        int size = this.templates.size();
        while (size > 0 && this.templates.get(size - 1).isEmpty()) {
            size--;
        }
        return this.templates.subList(0, size);
    }

    @Override
    public int hashCode() {
        return 31 * this.trimmedTemplates().hashCode() + this.coverTemplate.hashCode();
    }

    @Override
    public String toString() {
        return "AlbumCoverComponent[items=" + this.templates + ", coverStack=" + this.coverTemplate + ']';
    }

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag, DataComponentGetter components) {
        for (ItemStack record : this.getItems()) {
            if (!record.isEmpty()) {
                record.addToTooltip(DataComponents.JUKEBOX_PLAYABLE, context, TooltipDisplay.DEFAULT, tooltipAdder, tooltipFlag);
                PlayableRecord.addToTooltip(record, context, tooltipAdder);
            }
        }
    }

    public static class Builder implements Container {

        private final NonNullList<ItemStack> items;
        private ItemStack coverStack;
        private boolean coverStackSet;

        public Builder() {
            this.items = NonNullList.withSize(MAX_RECORDS, ItemStack.EMPTY);
            this.coverStack = ItemStack.EMPTY;
        }

        private Builder(AlbumCoverComponent component) {
            this();
            for (int i = 0; i < MAX_RECORDS; i++) {
                this.items.set(i, component.getItems().get(i).copy());
            }
            this.coverStack = component.getCoverStack().copy();
        }

        private void updateCover(ItemStack stack) {
            if (!stack.isEmpty() && !this.coverStackSet && this.coverStack.isEmpty()) {
                this.coverStack = stack;
            }
        }

        public ItemStack insert(ItemStack insert) {
            if (insert.isEmpty()) {
                return ItemStack.EMPTY;
            }

            ItemStack copy = insert.copy();
            for (int i = 0; i < this.items.size(); i++) {
                if (!this.canPlaceItem(i, copy)) {
                    continue;
                }

                ItemStack stack = this.items.get(i);
                int split = Math.min(copy.getCount(), this.getMaxStackSize(copy) - stack.getCount());
                if (split <= 0) {
                    continue;
                }

                if (stack.isEmpty()) {
                    this.items.set(i, copy.split(split));
                    this.updateCover(this.items.get(i));
                } else if (ItemStack.isSameItemSameComponents(stack, copy)) {
                    copy.shrink(split);
                    stack.grow(split);
                    this.updateCover(stack);
                }
                if (copy.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }

            return copy;
        }

        public ItemStack extract(Container inventory) {
            for (int i = this.items.size() - 1; i >= 0; i--) {
                ItemStack stack = this.items.get(i);
                if (!this.canTakeItem(inventory, i, stack)) {
                    continue;
                }

                if (!stack.isEmpty()) {
                    return this.removeItem(i, stack.getMaxStackSize());
                }
            }

            return ItemStack.EMPTY;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(this.getMaxStackSize(), stack.getMaxStackSize());
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return isValid(stack);
        }

        @Override
        public int getContainerSize() {
            return this.items.size();
        }

        @Override
        public boolean isEmpty() {
            for (ItemStack stack : this.items) {
                if (!stack.isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return slot >= 0 && slot < this.items.size() ? this.items.get(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return ContainerHelper.removeItem(this.items, slot, amount);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack stack = this.getItem(slot);
            if (!stack.isEmpty()) {
                this.items.set(slot, ItemStack.EMPTY);
            }
            return stack;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot >= 0 && slot < this.items.size()) {
                this.items.set(slot, stack);
                this.updateCover(stack);
            }
        }

        @Override
        public void setChanged() {
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            this.items.clear();
        }

        public Builder setCoverStack(ItemStack coverStack) {
            this.coverStack = coverStack;
            this.coverStackSet = true;
            return this;
        }

        public AlbumCoverComponent build() {
            return AlbumCoverComponent.of(this.items, this.coverStack.copyWithCount(1));
        }
    }
}
