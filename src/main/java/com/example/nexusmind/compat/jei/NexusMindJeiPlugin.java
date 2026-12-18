package com.example.nexusmind.compat.jei;

import com.example.nexusmind.NexusMindMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * JEI discovers this via {@link JeiPlugin}. Do not reference this class from
 * always-loaded code paths — it is only safe when the JEI jar is present.
 * Runtime is kept for later client features (open recipe GUI).
 */
@JeiPlugin
public final class NexusMindJeiPlugin implements IModPlugin {

    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "jei_plugin");

    private static volatile @Nullable IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        NexusMindMod.LOGGER.info("[NexusMind] JEI runtime available");
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    public static @Nullable IJeiRuntime runtime() {
        return runtime;
    }
}
