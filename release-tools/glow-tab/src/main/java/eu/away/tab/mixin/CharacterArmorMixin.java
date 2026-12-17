package eu.away.tab.mixin;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorFeatureRenderer.class)
abstract class CharacterArmorMixin {
    @Unique
    private static final Method glow$characterForId = glow$findCharacterResolver();

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;"
        + "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;"
        + "ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V",
        at = @At("HEAD"), cancellable = true, require = 1)
    private void glow$hideArmorOverCharacter(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                            BipedEntityRenderState state, float yaw, float pitch, CallbackInfo ci) {
        if (!(state instanceof PlayerEntityRenderState player) || glow$characterForId == null) return;
        try {
            // Use the same selection as the player model, including shared and owner skins.
            if (glow$characterForId.invoke(null, player.id) instanceof String character
                && !character.isEmpty() && !character.equals("sahur")) {
                ci.cancel();
            }
        } catch (ReflectiveOperationException error) {
            // Keep vanilla armor visible if Glow cannot resolve a model.
        }
    }

    @Unique
    private static Method glow$findCharacterResolver() {
        String owner = FabricLoader.getInstance().isModLoaded("away")
            ? "eu.away.client.AwayClient" : "eu.away.cosmetics.GlowCosmetics";
        try {
            return Class.forName(owner, false, ArmorFeatureRenderer.class.getClassLoader())
                .getMethod("characterForId", int.class);
        } catch (ReflectiveOperationException error) {
            LoggerFactory.getLogger("Glow Tab").warn("Glow character renderer unavailable for {}", owner, error);
            return null;
        }
    }
}
