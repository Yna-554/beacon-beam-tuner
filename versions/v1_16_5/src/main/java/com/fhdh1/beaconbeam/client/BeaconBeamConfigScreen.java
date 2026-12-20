package com.fhdh1.beaconbeam.client;

import com.fhdh1.beaconbeam.BeaconBeamConfig;
import com.fhdh1.beaconbeam.BeaconBeamMode;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;

/**
 * Minimal Mod Menu config screen (1.16.5): one button that cycles through the four tiers, persisted immediately.
 * The same config file (config/beacon_beam_tuner.json) is shared by every Minecraft version of this mod.
 */
public final class BeaconBeamConfigScreen extends Screen {
    private final Screen parent;

    public BeaconBeamConfigScreen(Screen parent) {
        super(new TranslatableComponent("beacon_beam_tuner.screen.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int y = this.height / 2 - 20;
        this.addButton(new Button(centerX - 110, y, 220, 20, modeLabel(BeaconBeamConfig.getMode()), button -> {
            BeaconBeamMode[] values = BeaconBeamMode.values();
            BeaconBeamMode next = values[(BeaconBeamConfig.getMode().ordinal() + 1) % values.length];
            BeaconBeamConfig.setMode(next);
            button.setMessage(modeLabel(next));
        }));
        this.addButton(new Button(centerX - 110, y + 28, 220, 20, new TranslatableComponent("gui.done"), button -> this.onClose()));
    }

    private static Component modeLabel(BeaconBeamMode mode) {
        return new TranslatableComponent("beacon_beam_tuner.option.mode.name")
                .append(new TextComponent(": "))
                .append(new TranslatableComponent(mode.nameKey()));
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(poseStack);
        super.render(poseStack, mouseX, mouseY, partialTick);
        drawCenteredString(poseStack, this.font, this.title, this.width / 2, 30, 0xFFFFFF);
        drawCenteredString(poseStack, this.font, new TranslatableComponent("beacon_beam_tuner.screen.hint"),
                this.width / 2, this.height / 2 + 60, 0xA0A0A0);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}