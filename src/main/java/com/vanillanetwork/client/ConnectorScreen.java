package com.vanillanetwork.client;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.ConnectorSettings.Mode;
import com.vanillanetwork.menu.ConnectorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class ConnectorScreen extends AbstractContainerScreen<ConnectorMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "textures/gui/container/connector.png");
    private static final String KEY = "container.vanillanetwork.connector.";
    private static final int LABEL_COLOR = 0xFF404040;

    private Button modeButton;
    private Button lowerButton;
    private Button raiseButton;
    private String shownMode = "";

    public ConnectorScreen(ConnectorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 172);
    }

    @Override
    protected void init() {
        super.init();
        this.shownMode = "";
        this.modeButton = this.addButton(ConnectorMenu.BUTTON_MODE, Component.empty(), 7, 41, 162);
        this.lowerButton = this.addButton(ConnectorMenu.BUTTON_LOWER, Component.literal("-"), 113, 60, 14);
        this.raiseButton = this.addButton(ConnectorMenu.BUTTON_RAISE, Component.literal("+"), 155, 60, 14);
        Tooltip priority = Tooltip.create(Component.translatable(KEY + "priority.tooltip"));
        this.lowerButton.setTooltip(priority);
        this.raiseButton.setTooltip(priority);
        boolean isStorage = this.menu.type() == ConnectorType.STORAGE;
        this.lowerButton.visible = isStorage;
        this.raiseButton.visible = isStorage;
        this.modeButton.visible = this.menu.type() != ConnectorType.EXPORT;
        this.updateButtons();
    }

    private Button addButton(int id, Component label, int x, int y, int width) {
        return this.addRenderableWidget(Button.builder(label, button -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id))
                .bounds(this.leftPos + x, this.topPos + y, width, 16).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateButtons();
    }

    private void updateButtons() {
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
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        if (this.menu.type() == ConnectorType.EXPORT) {
            graphics.text(this.font, Component.translatable(this.menu.type().translationKey() + ".help"), 8, 45, LABEL_COLOR, false);
            graphics.text(this.font, Component.translatable(this.menu.type().translationKey() + ".help_amount"), 8, 57, LABEL_COLOR, false);
        }
        if (this.menu.type() != ConnectorType.STORAGE) {
            return;
        }
        Component priority = Component.translatable(KEY + "priority");
        graphics.text(this.font, priority, 108 - this.font.width(priority), 64, LABEL_COLOR, false);
        String value = Integer.toString(this.menu.priority());
        graphics.text(this.font, value, 141 - this.font.width(value) / 2, 64, LABEL_COLOR, false);
    }
}
