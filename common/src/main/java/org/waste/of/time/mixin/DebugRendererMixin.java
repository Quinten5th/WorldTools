package org.waste.of.time.mixin;

import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class DebugRendererMixin {
    // TODO: 1.21.11 disabled the "renderNotYetCachedContainers" overlay.
    //  DebugRenderer#render no longer receives a MatrixStack or a
    //  VertexConsumerProvider.Immediate, so Events#onDebugRenderStart -- which still
    //  exists and is fully ported -- has no render context to be called with here.
    //  Restoring it needs a different hook that exposes the camera matrices and
    //  vertex consumers, then re-adding the call below.
    @Inject(method = "render", at = @At("HEAD"))
    public void renderInject(
            Frustum frustum,
            double cameraX,
            double cameraY,
            double cameraZ,
            float tickProgress,
            CallbackInfo ci
    ) {
    }
}
