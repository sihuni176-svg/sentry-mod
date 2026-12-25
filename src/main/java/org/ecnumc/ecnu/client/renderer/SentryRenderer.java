package org.ecnumc.ecnu.client.renderer;

import org.ecnumc.ecnu.client.model.CustomModel;
import org.ecnumc.ecnu.entity.SentryEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SentryRenderer extends MobRenderer<SentryEntity, CustomModel<SentryEntity>> {
    private static final ResourceLocation SENTRY_TEX = new ResourceLocation("ecnu", "textures/entity/sentry.png");
    private static final ResourceLocation VOID_TEX = new ResourceLocation("ecnu", "textures/entity/sentry_void.png");

    public SentryRenderer(EntityRendererProvider.Context context) {
        super(context, new CustomModel<>(context.bakeLayer(CustomModel.LAYER_LOCATION)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(SentryEntity entity) {
        return entity.isVoid() ? VOID_TEX : SENTRY_TEX;
    }
}
