package com.fhdh1.beaconbeam.client;

import com.fhdh1.beaconbeam.BeaconBeamConfig;
import com.fhdh1.beaconbeam.BeaconBeamMode;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.EnumOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Registered through fabric.mod.json entrypoint "sodium:config_api_user".
 * Sodium instantiates this class reflectively (no-arg constructor) while building its config tree.
 */
public final class SodiumConfigIntegration implements ConfigEntryPoint {
    private static final Identifier OPTION_ID = Identifier.parse("beacon_beam_tuner:beacon_beam_mode");
    private static final Identifier ICON_ID = Identifier.parse("beacon_beam_tuner:textures/icon.png");

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        EnumOptionBuilder<BeaconBeamMode> modeOption = builder
                .createEnumOption(OPTION_ID, BeaconBeamMode.class)
                .setName(Component.translatable("beacon_beam_tuner.option.mode.name"))
                .setTooltip(mode -> Component.translatable(mode.tooltipKey()))
                .setDefaultValue(BeaconBeamMode.VANILLA)
                .setBinding(
                        mode -> BeaconBeamConfig.setMode(mode),
                        () -> BeaconBeamConfig.getMode())
                .setStorageHandler(BeaconBeamConfig.STORAGE_HANDLER)
                .setImpact(OptionImpact.HIGH)
                .setElementNameProvider(EnumOptionBuilder.nameProviderFrom(
                        Component.translatable("beacon_beam_tuner.option.mode.vanilla"),
                        Component.translatable("beacon_beam_tuner.option.mode.light"),
                        Component.translatable("beacon_beam_tuner.option.mode.reduced"),
                        Component.translatable("beacon_beam_tuner.option.mode.off")));

        OptionGroupBuilder group = builder.createOptionGroup()
                .setName(Component.translatable("beacon_beam_tuner.option.group.name"))
                .addOption(modeOption);

        OptionPageBuilder page = builder.createOptionPage()
                .setName(Component.translatable("beacon_beam_tuner.page.name"))
                .addOptionGroup(group);

        builder.registerOwnModOptions()
                .setNonTintedIcon(ICON_ID)
                .addPage(page);
        BeaconBeamConfig.LOGGER.info("[Beacon Beam Tuner] Registered Sodium config page (option {})", OPTION_ID);
    }
}