package com.vanillanetwork.client;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.ConnectorSettings.Mode;
import com.vanillanetwork.block.entity.CrafterStatus;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.registry.ModItems;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class ConnectorScreen extends AbstractContainerScreen<ConnectorMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "textures/gui/container/connector.png");
    private static final Identifier CRAFTER_BACKGROUND = Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "textures/gui/container/crafter_connector.png");
    private static final String KEY = "container.vanillanetwork.connector.";
    private static final int LABEL_COLOR = 0xFF404040;

    private Button modeButton;
    private Button lowerButton;
    private Button raiseButton;
    private String shownMode = "";
    private boolean shiftHeld;

    public ConnectorScreen(ConnectorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 172);
    }

    @Override
    protected void init() {
        super.init();
        this.shownMode = "";
        this.modeButton = this.addButton(ConnectorMenu.BUTTON_MODE, Component.empty(), 7, 41, 162);
        ConnectorType type = this.menu.type();
        boolean isCrafter = type == ConnectorType.CRAFTER;
        int y = isCrafter ? 39 : 60;
        this.lowerButton = this.addButton(ConnectorMenu.BUTTON_LOWER, Component.literal("-"), isCrafter ? 98 : 113, y, 14);
        this.raiseButton = this.addButton(ConnectorMenu.BUTTON_RAISE, Component.literal("+"), 155, y, 14);
        Tooltip amount = Tooltip.create(Component.translatable(isCrafter ? type.translationKey() + ".stock.tooltip" : KEY + "priority.tooltip"));
        this.lowerButton.setTooltip(amount);
        this.raiseButton.setTooltip(amount);
        this.lowerButton.visible = type == ConnectorType.STORAGE || isCrafter;
        this.raiseButton.visible = this.lowerButton.visible;
        this.modeButton.visible = type == ConnectorType.STORAGE || type == ConnectorType.IMPORT;
        this.updateButtons();
    }

    private Button addButton(int id, Component label, int x, int y, int width) {
        return this.addRenderableWidget(Button.builder(label, button -> this.press(id))
                .bounds(this.leftPos + x, this.topPos + y, width, 16).build());
    }

    // Buttons do not say which keys were held when they were pressed.
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        this.shiftHeld = event.hasShiftDown();
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        this.shiftHeld = event.hasShiftDown();
        return super.keyPressed(event);
    }

    private void press(int id) {
        if (this.menu.type() == ConnectorType.CRAFTER && this.shiftHeld) {
            id = id == ConnectorMenu.BUTTON_LOWER ? ConnectorMenu.BUTTON_LOWER_MORE : ConnectorMenu.BUTTON_RAISE_MORE;
        }
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateButtons();
    }

    private void updateButtons() {
        if (this.menu.type() == ConnectorType.CRAFTER) {
            this.lowerButton.active = this.menu.stock() > 0;
            this.raiseButton.active = this.menu.stock() < ConnectorSettings.MAX_STOCK;
            return;
        }
        Mode mode = this.menu.mode();
        // With nothing listed, both list modes simply mean "anything".
        String name = mode == Mode.NOTHING ? "nothing" : this.menu.isFilterEmpty() ? "anything" : mode == Mode.ONLY ? "only" : "except";
        String shown = name + mode;
        if (!shown.equals(this.shownMode)) {
            this.shownMode = shown;
            this.modeButton.setMessage(Component.translatable(this.menu.type().translationKey() + ".mode." + name));
            this.modeButton.setTooltip(Tooltip.create(Component.translatable(this.menu.type().translationKey() + ".mode." + name + ".tooltip")));
        }
        this.lowerButton.active = this.menu.priority() > -ConnectorSettings.MAX_PRIORITY;
        this.raiseButton.active = this.menu.priority() < ConnectorSettings.MAX_PRIORITY;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        Identifier background = this.menu.type() == ConnectorType.CRAFTER ? CRAFTER_BACKGROUND : BACKGROUND;
        graphics.blit(RenderPipelines.GUI_TEXTURED, background, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        if (this.menu.type() == ConnectorType.EXPORT) {
            graphics.text(this.font, Component.translatable(this.menu.type().translationKey() + ".help"), 8, 45, LABEL_COLOR, false);
            graphics.text(this.font, Component.translatable(this.menu.type().translationKey() + ".help_amount"), 8, 57, LABEL_COLOR, false);
        }
        if (this.menu.type() == ConnectorType.CRAFTER) {
            this.extractCrafterLabels(graphics, mouseX - this.leftPos, mouseY - this.topPos);
        }
        if (this.menu.type() != ConnectorType.STORAGE) {
            return;
        }
        Component priority = Component.translatable(KEY + "priority");
        graphics.text(this.font, priority, 108 - this.font.width(priority), 64, LABEL_COLOR, false);
        String value = Integer.toString(this.menu.priority());
        graphics.text(this.font, value, 141 - this.font.width(value) / 2, 64, LABEL_COLOR, false);
    }

    private void extractCrafterLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        String key = ConnectorType.CRAFTER.translationKey();
        graphics.text(this.font, Component.translatable(key + ".stock"), 68, 43, LABEL_COLOR, false);
        String stock = Integer.toString(this.menu.stock());
        graphics.text(this.font, stock, 134 - this.font.width(stock) / 2, 43, LABEL_COLOR, false);

        String status = this.menu.status().translationKey();
        graphics.text(this.font, Component.translatable(status), 68, 62, LABEL_COLOR, false);
        if (mouseX >= 68 && mouseX < 170 && mouseY >= 60 && mouseY < 72) {
            boolean describe = this.menu.isProcessing() && this.menu.status() == CrafterStatus.NO_RECIPE;
            this.showTooltip(graphics, describe ? key + ".processing.help" : status + ".tooltip", mouseX, mouseY);
        }
        if (this.menu.isProcessing() && this.menu.result().isEmpty() && this.menu.getCarried().isEmpty()
                && mouseX >= 98 && mouseX < 114 && mouseY >= 18 && mouseY < 34) {
            this.showTooltip(graphics, key + ".processing.result", mouseX, mouseY);
        }
        if (this.menu.isUpgraded() && !this.menu.isProcessing()) {
            graphics.item(new ItemStack(ModItems.REDSTONE_UPGRADE.get()), 152, 18);
            if (mouseX >= 152 && mouseX < 168 && mouseY >= 18 && mouseY < 34) {
                this.showTooltip(graphics, key + ".upgraded", mouseX, mouseY);
            }
        }
    }

    private void showTooltip(GuiGraphicsExtractor graphics, String key, int mouseX, int mouseY) {
        graphics.setTooltipForNextFrame(this.font, this.font.split(Component.translatable(key), 170), mouseX + this.leftPos, mouseY + this.topPos);
    }
}
