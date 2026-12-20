package com.fhdh1.beaconbeam.client;

import com.fhdh1.beaconbeam.BeaconBeamConfig;
import com.fhdh1.beaconbeam.BeaconBeamMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Minimal Mod Menu config screen (1.20.1): one button that cycles through the four tiers, persisted immediately.
 * The same config file (config/beacon_beam_tuner.json) is shared by every Minecraft version of this mod.
 */
public final class BeaconBeamConfigScreen extends Screen {
    private final Screen parent;

    public BeaconBeamConfigScreen(Screen parent) {
        super(Component.translatable("beacon_beam_tuner.screen.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int y = this.height / 2 - 20;
        this.addRenderableWidget(Button.builder(modeLabel(BeaconBeamConfig.getMode()), button -> {
            BeaconBeamMode[] values = BeaconBeamMode.values();
            BeaconBeamMode next = values[(BeaconBeamConfig.getMode().ordinal() + 1) % values.length];
            BeaconBeamConfig.setMode(next);
            button.setMessage(modeLabel(next));
        }).bounds(centerX - 110, y, 220, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose())
                .bounds(centerX - 110, y + 28, 220, 20).build());
    }

    private static Component modeLabel(BeaconBeamMode mode) {
        return Component.translatable("beacon_beam_tuner.option.mode.name")
                .append(": ")
                .append(Component.translatable(mode.nameKey()));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 30, 0xFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("beacon_beam_tuner.screen.hint"),
                this.width / 2, this.height / 2 + 60, 0xA0A0A0);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}