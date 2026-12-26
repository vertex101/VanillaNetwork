package com.vanillanetwork.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.menu.TerminalClickPayload;
import com.vanillanetwork.menu.TerminalContentsPayload;
import com.vanillanetwork.menu.TerminalMenu;
import com.vanillanetwork.network.StoredItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Screen for both terminals. The crafting terminal adds a panel to the right of the inventory. */
public class TerminalScreen<T extends TerminalMenu> extends AbstractContainerScreen<T> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "textures/gui/container/terminal.png");
    private static final Identifier CRAFTING_PANEL = Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "textures/gui/container/crafting_panel.png");
    private static final Identifier SCROLLER = Identifier.withDefaultNamespace("container/creative_inventory/scroller");
    private static final Identifier SCROLLER_DISABLED = Identifier.withDefaultNamespace("container/creative_inventory/scroller_disabled");
    private static final Identifier HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/slot_highlight_back");
    private static final Identifier HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/slot_highlight_front");

    private static final int SLOT = 18;
    private static final int GRID_X = 8;
    private static final int GRID_Y = 18;
    private static final int GRID_WIDTH = TerminalMenu.COLUMNS * SLOT;
    private static final int GRID_HEIGHT = TerminalMenu.ROWS * SLOT;
    private static final int MAIN_WIDTH = 195;
    private static final int MAIN_HEIGHT = 222;
    private static final int PANEL_WIDTH = 73;
    private static final int PANEL_HEIGHT = 110;
    private static final int PANEL_Y = MAIN_HEIGHT - PANEL_HEIGHT;
    private static final int SCROLLBAR_X = 175;
    private static final int SCROLLER_WIDTH = 12;
    private static final int SCROLLER_HEIGHT = 15;
    /** Leaves a gap between the counts of neighbouring slots. */
    private static final int MAX_COUNT_WIDTH = 16;
    private static final int LABEL_COLOR = 0xFF404040;

    private record Entry(StoredItem item, ItemStack icon, String name, String modId) {
        static Entry of(StoredItem item) {
            ItemStack icon = item.resource().toStack();
            String modId = BuiltInRegistries.ITEM.getKey(icon.getItem()).getNamespace();
            return new Entry(item, icon, icon.getHoverName().getString(), modId);
        }
    }

    private final boolean crafting;
    private @Nullable TerminalContentsPayload shownContents;
    private List<Entry> allEntries = List.of();
    /** What the grid shows: the entries that match the search, in order. */
    private List<Entry> entries = List.of();
    private EditBox searchBox;
    private Button sortButton;
    private int firstRow;
    private boolean scrolling;
    private boolean ignoreNextRelease;

    public TerminalScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu instanceof CraftingTerminalMenu ? MAIN_WIDTH + PANEL_WIDTH : MAIN_WIDTH, MAIN_HEIGHT);
        this.crafting = menu instanceof CraftingTerminalMenu;
    }

    @Override
    protected void init() {
        super.init();
        // Runs again when the window is resized, so keep what was typed.
        String query = this.searchBox == null ? "" : this.searchBox.getValue();
        this.searchBox = new EditBox(this.font, this.leftPos + 101, this.topPos + 6, 67, 9, Component.translatable("itemGroup.search"));
        this.searchBox.setMaxLength(50);
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(0xFFFFFFFF);
        this.searchBox.setInvertHighlightedTextColor(false);
        this.searchBox.setHint(Component.translatable("container.vanillanetwork.terminal.search").withStyle(EditBox.SEARCH_HINT_STYLE));
        this.searchBox.setValue(query);
        this.searchBox.setResponder(text -> {
            this.firstRow = 0;
            this.filterAndSort();
        });
        this.addRenderableWidget(this.searchBox);

        this.sortButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.toggleSortOrder())
                .bounds(this.leftPos + SCROLLBAR_X - 1, this.topPos + 3, 14, 13).build());
        this.updateSortButton();

        if (this.crafting) {
            this.addRenderableWidget(Button.builder(Component.literal("x"), button -> this.send(TerminalClickPayload.Action.CLEAR_GRID, Optional.empty()))
                    .tooltip(Tooltip.create(Component.translatable("container.vanillanetwork.crafting_terminal.clear")))
                    .bounds(this.leftPos + 204, this.topPos + 196, 13, 13).build());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        this.updateEntries();
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, this.leftPos, this.topPos, 0.0F, 0.0F, MAIN_WIDTH, MAIN_HEIGHT, 256, 256);
        if (this.crafting) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, CRAFTING_PANEL, this.leftPos + MAIN_WIDTH, this.topPos + PANEL_Y, 0.0F, 0.0F,
                    PANEL_WIDTH, PANEL_HEIGHT, 128, 128);
        }

        int maxRow = this.maxFirstRow();
        int scrollerY = maxRow == 0 ? 0 : (GRID_HEIGHT - 2 - SCROLLER_HEIGHT) * this.firstRow / maxRow;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, maxRow == 0 ? SCROLLER_DISABLED : SCROLLER,
                this.leftPos + SCROLLBAR_X, this.topPos + GRID_Y + scrollerY, SCROLLER_WIDTH, SCROLLER_HEIGHT);

        int hovered = this.hoveredEntry(mouseX, mouseY);
        int first = this.firstRow * TerminalMenu.COLUMNS;
        int last = Math.min(this.entries.size(), first + TerminalMenu.ROWS * TerminalMenu.COLUMNS);
        for (int index = first; index < last; index++) {
            int x = this.leftPos + GRID_X + (index - first) % TerminalMenu.COLUMNS * SLOT;
            int y = this.topPos + GRID_Y + (index - first) / TerminalMenu.COLUMNS * SLOT;
            this.extractEntry(graphics, this.entries.get(index), x, y, index == hovered);
        }

        if (this.shownContents != null && this.entries.isEmpty()) {
            String reason = this.shownContents.containerCount() == 0 ? "no_containers" : this.allEntries.isEmpty() ? "empty" : "no_matches";
            Component message = Component.translatable("container.vanillanetwork.terminal." + reason);
            int y = this.topPos + GRID_Y + 2 * SLOT + 4;
            int x = this.leftPos + GRID_X + (GRID_WIDTH - this.font.width(message)) / 2;
            graphics.text(this.font, message, x, y, 0xFFFFFFFF, true);
        }
    }

    private void extractEntry(GuiGraphicsExtractor graphics, Entry entry, int x, int y, boolean hovered) {
        if (hovered) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HIGHLIGHT_BACK, x - 4, y - 4, 24, 24);
        }
        graphics.item(entry.icon(), x, y);
        String count = entry.item().count() == 1 ? "" : StoredItem.shorten(entry.item().count());
        int width = this.font.width(count);
        if (width <= MAX_COUNT_WIDTH) {
            graphics.itemDecorations(this.font, entry.icon(), x, y, count);
        } else {
            float scale = this.countScale(width);
            graphics.itemDecorations(this.font, entry.icon(), x, y, "");
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + 17 - width * scale, y + 17 - 8 * scale);
            graphics.pose().scale(scale, scale);
            graphics.text(this.font, count, 0, 0, 0xFFFFFFFF, true);
            graphics.pose().popMatrix();
        }
        if (hovered) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HIGHLIGHT_FRONT, x - 4, y - 4, 24, 24);
        }
    }

    /**
     * Size for a count that is too wide for its slot: the largest that fits while each pixel of the font
     * still covers a whole number of screen pixels, which keeps it sharp.
     */
    private float countScale(int width) {
        int guiScale = this.minecraft.getWindow().getGuiScale();
        for (int pixels = guiScale - 1; pixels > 0; pixels--) {
            float scale = (float) pixels / guiScale;
            if (width * scale <= MAX_COUNT_WIDTH) {
                return scale;
            }
        }
        return 0.5F;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        if (this.shownContents != null) {
            Component containers = Component.translatable("container.vanillanetwork.terminal.containers", this.shownContents.containerCount());
            graphics.text(this.font, containers, GRID_X + GRID_WIDTH - 1 - this.font.width(containers), this.inventoryLabelY, LABEL_COLOR, false);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int hovered = this.hoveredEntry(mouseX, mouseY);
        if (hovered < 0 || !this.menu.getCarried().isEmpty()) {
            super.extractTooltip(graphics, mouseX, mouseY);
            return;
        }
        Entry entry = this.entries.get(hovered);
        ItemStack icon = entry.icon();
        List<Component> lines = new ArrayList<>(this.getTooltipFromContainerItem(icon));
        lines.add(Component.translatable("container.vanillanetwork.terminal.stored", String.format("%,d", entry.item().count()))
                .withStyle(ChatFormatting.GRAY));
        graphics.setTooltipForNextFrame(this.font, lines, icon.getTooltipImage(), icon, mouseX, mouseY, icon.get(DataComponents.TOOLTIP_STYLE));
    }

    private void updateEntries() {
        TerminalContentsPayload contents = this.menu.contents();
        if (contents == this.shownContents || contents == null) {
            return;
        }
        this.shownContents = contents;
        this.allEntries = contents.items().stream().map(Entry::of).toList();
        this.filterAndSort();
    }

    private void filterAndSort() {
        String query = this.searchBox.getValue();
        // Ties are broken by name, so items do not swap places between updates.
        Comparator<Entry> order = Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER);
        if (ClientConfig.SORT_ORDER.get() == ClientConfig.SortOrder.AMOUNT) {
            order = Comparator.comparingLong((Entry entry) -> entry.item().count()).reversed().thenComparing(order);
        }
        this.entries = this.allEntries.stream()
                .filter(entry -> ItemSearch.matches(query, entry.name(), entry.modId()))
                .sorted(order)
                .toList();
        this.firstRow = Math.min(this.firstRow, this.maxFirstRow());
    }

    private void toggleSortOrder() {
        boolean byName = ClientConfig.SORT_ORDER.get() == ClientConfig.SortOrder.NAME;
        ClientConfig.SORT_ORDER.set(byName ? ClientConfig.SortOrder.AMOUNT : ClientConfig.SortOrder.NAME);
        ClientConfig.SORT_ORDER.save();
        this.updateSortButton();
        this.firstRow = 0;
        this.filterAndSort();
    }

    private void updateSortButton() {
        String order = ClientConfig.SORT_ORDER.get().name().toLowerCase(Locale.ROOT);
        this.sortButton.setMessage(Component.translatable("container.vanillanetwork.terminal.sort." + order));
        this.sortButton.setTooltip(Tooltip.create(Component.translatable("container.vanillanetwork.terminal.sort." + order + ".tooltip")));
    }

    private int maxFirstRow() {
        return Math.max(0, Mth.positiveCeilDiv(this.entries.size(), TerminalMenu.COLUMNS) - TerminalMenu.ROWS);
    }

    // One pixel wider than the icons on each side, like vanilla slots.
    private boolean isOverGrid(double mouseX, double mouseY) {
        int x = Mth.floor(mouseX) - this.leftPos - GRID_X + 1;
        int y = Mth.floor(mouseY) - this.topPos - GRID_Y + 1;
        return x >= 0 && y >= 0 && x < GRID_WIDTH && y < GRID_HEIGHT;
    }

    /** Index of the item under the mouse, or -1. */
    private int hoveredEntry(double mouseX, double mouseY) {
        if (!this.isOverGrid(mouseX, mouseY)) {
            return -1;
        }
        int x = Mth.floor(mouseX) - this.leftPos - GRID_X + 1;
        int y = Mth.floor(mouseY) - this.topPos - GRID_Y + 1;
        int index = (this.firstRow + y / SLOT) * TerminalMenu.COLUMNS + x / SLOT;
        return index < this.entries.size() ? index : -1;
    }

    /** An item in the list and where its icon is on the screen. */
    public record ShownItem(ItemStack stack, int x, int y) {}

    /** The network item at this position, if any. */
    public Optional<ShownItem> itemAt(double mouseX, double mouseY) {
        int index = this.hoveredEntry(mouseX, mouseY);
        if (index < 0) {
            return Optional.empty();
        }
        int cell = index - this.firstRow * TerminalMenu.COLUMNS;
        return Optional.of(new ShownItem(this.entries.get(index).icon(),
                this.leftPos + GRID_X + cell % TerminalMenu.COLUMNS * SLOT, this.topPos + GRID_Y + cell / TerminalMenu.COLUMNS * SLOT));
    }

    /** Tells other mods not to react to keys while the player is typing. */
    @Override
    public boolean isInputCaptured() {
        return super.isInputCaptured() || this.searchBox.capturesInput();
    }

    /** The empty area above the crafting panel is outside the screen, so clicking there drops the held item. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
        return super.hasClickedOutside(mouseX, mouseY, left, top)
                || this.crafting && mouseX >= left + MAIN_WIDTH && mouseY < top + PANEL_Y;
    }

    /** While typing, letters must not trigger shortcuts such as closing the screen. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!event.isEscape() && this.searchBox.canConsumeInput()) {
            this.searchBox.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.searchBox.isMouseOver(event.x(), event.y())) {
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                this.searchBox.setValue("");
                this.setFocused(this.searchBox);
                this.ignoreNextRelease = true;
                return true;
            }
        } else {
            this.setFocused(null);
        }
        if (this.maxFirstRow() > 0
                && this.isHovering(SCROLLBAR_X, GRID_Y, SCROLLER_WIDTH, GRID_HEIGHT - 2, event.x(), event.y())) {
            this.scrolling = true;
            this.scrollTo(event.y());
            return true;
        }
        if (this.isOverGrid(event.x(), event.y())) {
            this.ignoreNextRelease = true;
            this.gridClicked(event);
            return true;
        }
        this.ignoreNextRelease = false;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.scrolling) {
            this.scrollTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.scrolling = false;
        if (this.ignoreNextRelease) {
            // Otherwise releasing the button would act on the items just picked up.
            this.ignoreNextRelease = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (super.mouseScrolled(x, y, scrollX, scrollY)) {
            return true;
        }
        this.firstRow = Mth.clamp(this.firstRow - (int) Math.signum(scrollY), 0, this.maxFirstRow());
        return true;
    }

    private void gridClicked(MouseButtonEvent event) {
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        if (!left && event.button() != InputConstants.MOUSE_BUTTON_RIGHT) {
            return;
        }
        if (!this.menu.getCarried().isEmpty()) {
            this.send(left ? TerminalClickPayload.Action.PUT_ALL : TerminalClickPayload.Action.PUT_ONE, Optional.empty());
            return;
        }
        int index = this.hoveredEntry(event.x(), event.y());
        if (index >= 0) {
            TerminalClickPayload.Action action = event.hasShiftDown() ? TerminalClickPayload.Action.TAKE_TO_INVENTORY
                    : left ? TerminalClickPayload.Action.TAKE_STACK : TerminalClickPayload.Action.TAKE_HALF;
            this.send(action, Optional.of(this.entries.get(index).item().resource()));
        }
    }

    private void send(TerminalClickPayload.Action action, Optional<ItemResource> item) {
        ClientPacketDistributor.sendToServer(new TerminalClickPayload(this.menu.containerId, action, item));
    }

    private void scrollTo(double mouseY) {
        double track = GRID_HEIGHT - 2 - SCROLLER_HEIGHT;
        double position = (mouseY - this.topPos - GRID_Y - SCROLLER_HEIGHT / 2.0) / track;
        this.firstRow = (int) Math.round(Mth.clamp(position, 0.0, 1.0) * this.maxFirstRow());
    }
}
