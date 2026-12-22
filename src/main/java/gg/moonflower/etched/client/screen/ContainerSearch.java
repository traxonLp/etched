package gg.moonflower.etched.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import gg.moonflower.etched.core.Etched;
import gg.moonflower.etched.core.mixin.client.gui.AbstractContainerScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Search bar for container screens. Pressing Ctrl+Shift opens a text field above the container and every slot whose
 * item does not match the search (name, enchantments, effects or anything else in the tooltip) is dimmed.
 */
public final class ContainerSearch {

    private static final Component HINT = Component.translatable("container." + Etched.MOD_ID + ".search.hint");
    private static final Component NARRATION = Component.translatable("container." + Etched.MOD_ID + ".search");
    private static final int DIM_COLOR = 0xD0202020;
    private static final int HEIGHT = 14;

    private static final Map<Screen, ContainerSearch> SEARCHES = new WeakHashMap<>();

    private final AbstractContainerScreen<?> screen;
    private final Map<ItemStack, String> textCache = new WeakHashMap<>();
    private final boolean onlyContainerSlots;
    private EditBox box;
    private boolean open;
    private String[] terms = new String[0];

    private ContainerSearch(AbstractContainerScreen<?> screen) {
        this.screen = screen;
        // Only the container is searched, unless the screen has no slots besides the player inventory
        this.onlyContainerSlots = screen.getMenu().slots.stream().anyMatch(slot -> !(slot.container instanceof Inventory));
    }

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen) || screen instanceof CreativeModeInventoryScreen || screen instanceof AnvilScreen) {
                return;
            }

            ContainerSearch search = SEARCHES.computeIfAbsent(screen, key -> new ContainerSearch(containerScreen));
            search.createBox(client);
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> search.keyPressed(client, event));
            ScreenEvents.remove(screen).register(SEARCHES::remove);
        });
    }

    /**
     * Called after a slot was drawn to dim it when it does not match the search.
     */
    public static void extractSlot(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, Slot slot) {
        ContainerSearch search = SEARCHES.get(screen);
        if (search != null && search.open && search.terms.length > 0 && search.isSearched(slot) && !search.matches(slot.getItem())) {
            graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, DIM_COLOR);
        }
    }

    private void createBox(Minecraft client) {
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) this.screen;
        int width = Math.min(accessor.getImageWidth(), 170);
        int x = accessor.getLeftPos() + (accessor.getImageWidth() - width) / 2;
        int y = Math.max(accessor.getTopPos() - HEIGHT - 2, 2);

        EditBox old = this.box;
        this.box = new EditBox(client.font, x, y, width, HEIGHT, old, NARRATION);
        this.box.setHint(HINT);
        this.box.setMaxLength(64);
        this.box.setResponder(this::setQuery);
        this.box.visible = this.open;
        Screens.getWidgets(this.screen).add(this.box);
        if (this.open && old != null && old.isFocused()) {
            this.screen.setFocused(this.box);
        }
    }

    private void setOpen(boolean open) {
        this.open = open;
        this.box.visible = open;
        if (open) {
            this.screen.setFocused(this.box);
        } else {
            this.box.setValue("");
            if (this.screen.getFocused() == this.box) {
                this.screen.setFocused(null);
            }
        }
    }

    private void setQuery(String query) {
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        this.terms = normalized.isEmpty() ? new String[0] : normalized.split("\\s+");
    }

    /**
     * @return Whether the key press should continue to the screen
     */
    private boolean keyPressed(Minecraft client, KeyEvent event) {
        if (isToggle(client, event)) {
            GuiEventListener focused = this.screen.getFocused();
            // Don't steal Ctrl+Shift from other text fields, where it is used to select words
            if (!(focused instanceof EditBox) || focused == this.box) {
                this.setOpen(!this.open);
                return false;
            }
        }

        if (!this.open || !this.box.isFocused()) {
            return true;
        }

        if (event.isEscape()) {
            this.setOpen(false);
            return false;
        }
        if (event.isConfirmation()) {
            // Keep the filter, but give the keyboard back to the container
            this.screen.setFocused(null);
            return false;
        }

        // Swallow everything else so typing doesn't close the screen or move items
        this.box.keyPressed(event);
        return false;
    }

    private static boolean isToggle(Minecraft client, KeyEvent event) {
        int key = event.key();
        boolean control = key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL;
        boolean shift = key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT;
        if (!control && !shift) {
            return false;
        }

        var window = client.getWindow();
        boolean otherDown = control
                ? InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT)
                : InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
        return otherDown;
    }

    private boolean isSearched(Slot slot) {
        return !this.onlyContainerSlots || !(slot.container instanceof Inventory);
    }

    private boolean matches(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }

        String text = this.textCache.computeIfAbsent(stack, ContainerSearch::getSearchText);
        for (String term : this.terms) {
            if (!text.contains(term)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Collects all searchable text of an item: its tooltip (name, enchantments, effects, lore...), its id and the
     * names of items stored inside it.
     */
    private static String getSearchText(ItemStack stack) {
        Minecraft client = Minecraft.getInstance();
        StringBuilder builder = new StringBuilder();
        appendTooltip(builder, client, stack);
        builder.append(BuiltInRegistries.ITEM.getKey(stack.getItem())).append('\n');

        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if (container != null) {
            for (ItemStackTemplate template : container.nonEmptyItems()) {
                appendTooltip(builder, client, template.create());
            }
        }

        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            for (ItemStackTemplate template : bundle.items()) {
                appendTooltip(builder, client, template.create());
            }
        }

        return builder.toString().toLowerCase(Locale.ROOT);
    }

    private static void appendTooltip(StringBuilder builder, Minecraft client, ItemStack stack) {
        builder.append(stack.getHoverName().getString()).append('\n');

        // Attribute lines like "Attack Speed" would make searches for effects match every tool
        ItemStack copy = stack.copy();
        copy.set(DataComponents.TOOLTIP_DISPLAY, copy.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).withHidden(DataComponents.ATTRIBUTE_MODIFIERS, true));
        try {
            for (Component line : copy.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL)) {
                builder.append(line.getString()).append('\n');
            }
        } catch (Exception ignored) {
            // Some modded tooltips may fail outside of rendering, the name is enough then
        }
    }
}
