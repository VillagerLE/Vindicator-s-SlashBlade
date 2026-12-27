package com.vindicators.slashblade;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import org.slf4j.Logger;

@Mod(VindicatorsSlashBlade.MODID)
public class VindicatorsSlashBlade {
    public static final String MODID = "vindicators_slash_blade";
    public static final Logger LOGGER = LogUtils.getLogger();

    static Path directory() {
        return FMLPaths.CONFIGDIR.get().resolve(MODID);
    }

    private static String prepareConfig() {
        String name = MODID + "-common.toml";
        Path old = directory().resolveSibling(name);
        Path current = directory().resolve(name);
        try {
            Files.createDirectories(directory());
            if (Files.isRegularFile(old) && Files.notExists(current)) Files.move(old, current);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot migrate " + old, ex);
        }
        try {
            BladeMigration.upgrade(directory(), current);
        } catch (IOException | RuntimeException ex) {
            LOGGER.error("Cannot upgrade blade groups. Check born_with_blade.json and the TOML backup", ex);
        }
        return MODID + "/" + name;
    }

    public VindicatorsSlashBlade() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC, prepareConfig());
    }
}
