package com.fhdh1.beaconbeam.client;

import com.fhdh1.beaconbeam.BeaconBeamConfig;
import com.fhdh1.beaconbeam.BeaconBeamMode;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Mod Menu entrypoint ("modmenu"). Mod Menu only loads this class when it is installed, so Mod Menu stays optional.
 */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return BeaconBeamConfigScreen::new;
    }
}