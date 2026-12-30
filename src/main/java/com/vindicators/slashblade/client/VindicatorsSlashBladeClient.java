package com.vindicators.slashblade.client;

import com.vindicators.slashblade.VindicatorsSlashBlade;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import com.vindicators.slashblade.BladeConfigScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = VindicatorsSlashBlade.MODID, dist = Dist.CLIENT)
public class VindicatorsSlashBladeClient {
    public VindicatorsSlashBladeClient(ModContainer container) {

        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new BladeConfigScreen(parent));
    }
}
