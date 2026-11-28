package mods.flammpfeil.slashblade.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.flammpfeil.slashblade.capability.concentrationrank.IConcentrationRank.ConcentrationRanks;
import mods.flammpfeil.slashblade.client.renderer.model.BladeModelManager;
import mods.flammpfeil.slashblade.client.renderer.model.obj.Face;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import mods.flammpfeil.slashblade.client.renderer.util.MSAutoCloser;
import mods.flammpfeil.slashblade.entity.EntitySlashEffect;
import mods.flammpfeil.slashblade.event.client.SlashEffectRenderConsumerRegistry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SlashEffectRenderer<T extends EntitySlashEffect> extends EntityRenderer<T> {

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return entity.getTextureLocation();
    }

    public SlashEffectRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(T entity, float entityYRot, float partialTick, PoseStack matrixStackIn,
                       MultiBufferSource bufferIn, int packedLightIn) {
        SlashEffectRenderConsumerRegistry.getOrDefault(entity.getRenderConsumerId())
            .render(this, entity, entityYRot, partialTick, matrixStackIn, bufferIn, packedLightIn);
    }

    @FunctionalInterface
    public interface SlashEffectRenderConsumer {
        SlashEffectRenderConsumer DEFAULT = (renderer, entity, entityYRot, partialTick, matrixStackIn, bufferIn, packedLightIn) -> {
            try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(matrixStackIn)) {
                matrixStackIn
                    .mulPose(Axis.YP.rotationDegrees(-Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0F));
                matrixStackIn.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
                matrixStackIn.mulPose(Axis.XP.rotationDegrees(entity.getRotationRoll()));

                WavefrontObject model = BladeModelManager.getInstance().getModel(entity.getModelLocation());

                int lifetime = entity.getLifetime();

                float progress = Math.min(lifetime, (entity.tickCount + partialTick)) / lifetime;

                double deathTime = lifetime;
                double baseAlpha = (Math.clamp(lifetime - (entity.tickCount) - partialTick, 0, deathTime) / deathTime);
                baseAlpha = -Math.pow(baseAlpha - 1, 4.0) + 1.0;

                // time
                matrixStackIn.mulPose(Axis.YP.rotationDegrees(entity.getRotationOffset() - 135.0F * progress));

                matrixStackIn.scale(1, 0.25f, 1);

                float baseScale = 1.2f;
                matrixStackIn.scale(baseScale, baseScale, baseScale);

                float yscale = 0.03f;
                float scale = entity.getBaseSize() * Mth.lerp(progress, 0.03f, 0.035f);

                int color = entity.getColor() & 0xFFFFFF;

                ConcentrationRanks rank = entity.getRankCode();

                ResourceLocation rl = entity.getTextureLocation();

                int alpha = ((0xFF & (int) (0xFF * baseAlpha)) << 24);

                if (rank != null) {
                    // rank color overwrite
                    if (rank.level < ConcentrationRanks.C.level) {
                        color = 0x555555;
                    }

                    // black alpha inside
                    if (ConcentrationRanks.S.level <= rank.level) {
                        try (MSAutoCloser ignored1 = MSAutoCloser.pushMatrix(matrixStackIn)) {
                            float windscale = entity.getBaseSize() * Mth.lerp(progress, 0.035f, 0.03f);
                            matrixStackIn.scale(windscale, yscale, windscale);
                            Face.setAlphaOverride(Face.alphaOverrideYZZ);
                            Face.setUvOperator(1, 1, 0, -0.8f + progress * 0.3f);
                            BladeRenderState.setCol(0x222222 | alpha);
                            BladeRenderState.renderOverridedColorWrite(ItemStack.EMPTY, model, "base", rl, matrixStackIn,
                                bufferIn, packedLightIn);
                        }
                    }

                    // color alpha base
                    if (ConcentrationRanks.D.level <= rank.level) {
                        try (MSAutoCloser ignored1 = MSAutoCloser.pushMatrix(matrixStackIn)) {
                            matrixStackIn.scale(scale, yscale, scale);
                            Face.setAlphaOverride(Face.alphaOverrideYZZ);
                            Face.setUvOperator(1, 1, 0, -0.35f + progress * -0.15f);
                            BladeRenderState.setCol(color | alpha);
                            BladeRenderState.renderOverridedColorWrite(ItemStack.EMPTY, model, "base", rl, matrixStackIn,
                                bufferIn, packedLightIn);
                        }
                    }

                    // white add outside
                    if (ConcentrationRanks.B.level <= rank.level) {
                        try (MSAutoCloser ignored1 = MSAutoCloser.pushMatrix(matrixStackIn)) {
                            float windscale = entity.getBaseSize() * Mth.lerp(progress, 0.03f, 0.0375f);
                            matrixStackIn.scale(windscale, yscale, windscale);
                            Face.setAlphaOverride(Face.alphaOverrideYZZ);
                            Face.setUvOperator(1, 1, 0, -0.5f + progress * -0.2f);
                            BladeRenderState.setCol(0x404040 | alpha);
                            BladeRenderState.renderOverridedLuminous(ItemStack.EMPTY, model, "base", rl, matrixStackIn,
                                bufferIn, packedLightIn);
                        }
                    }
                }

                // color add base
                try (MSAutoCloser ignored1 = MSAutoCloser.pushMatrix(matrixStackIn)) {
                    matrixStackIn.scale(scale, yscale, scale);
                    Face.setAlphaOverride(Face.alphaOverrideYZZ);
                    Face.setUvOperator(1, 1, 0, -0.35f + progress * -0.15f);
                    BladeRenderState.setCol(color | alpha);
                    BladeRenderState.renderOverridedLuminous(ItemStack.EMPTY, model, "base", rl, matrixStackIn, bufferIn,
                        packedLightIn);
                }
            }
        };

        void render(SlashEffectRenderer<?> renderer, EntitySlashEffect entity, float entityYRot, float partialTick,
                    PoseStack matrixStackIn, MultiBufferSource bufferIn, int packedLightIn);
    }
}
