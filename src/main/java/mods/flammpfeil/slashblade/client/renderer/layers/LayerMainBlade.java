package mods.flammpfeil.slashblade.client.renderer.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import jp.nyatla.nymmd.MmdException;
import jp.nyatla.nymmd.MmdMotionPlayerGL2;
import jp.nyatla.nymmd.MmdPmdModelMc;
import jp.nyatla.nymmd.MmdVmdMotionMc;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.client.renderer.model.BladeModelManager;
import mods.flammpfeil.slashblade.client.renderer.model.BladeMotionManager;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import mods.flammpfeil.slashblade.client.renderer.util.MSAutoCloser;
import mods.flammpfeil.slashblade.init.DefaultResources;
import mods.flammpfeil.slashblade.registry.combo.BladePoseSpace;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import mods.flammpfeil.slashblade.util.VectorHelper;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.io.IOException;

/**
 * 默认刀身渲染层：用 MMD 骨骼（{@code bladeholder.pmd} + 连招 VMD）驱动刀与鞘。
 * <p>
 * 与旧版相比只保留「怎么画」，连招推进/时间基准/层级分派全部上移到
 * {@link LayerSlashBlade}。
 */
public class LayerMainBlade<T extends LivingEntity, M extends EntityModel<T>> extends LayerSlashBlade<T, M> {

    /** 骨骼模型（刀架）缓存；懒加载，避免类加载期就去读资源。 */
    @Nullable
    private MmdPmdModelMc cachedBladeholder;
    /** MMD 运动播放器；与骨骼模型同生命周期。 */
    @Nullable
    private MmdMotionPlayerGL2 cachedMotionPlayer;
    /** nymmd 1.20.1 没有 {@code hasVmdMotion()}，这里自己记是否已经塞过 VMD。 */
    private boolean vmdApplied = false;

    /** 复用的骨骼矩阵缓冲，避免每帧分配。 */
    private final float[] boneMatrixBuf = new float[16];
    /** 复用的法线矩阵缓冲。 */
    private final Matrix3f normalMatrixTmp = new Matrix3f();

    public LayerMainBlade(RenderLayerParent<T, M> entityRendererIn) {
        super(entityRendererIn);
    }

    @Nullable
    private MmdPmdModelMc getBladeholder() {
        if (cachedBladeholder == null) {
            try {
                cachedBladeholder = new MmdPmdModelMc(
                        new ResourceLocation(SlashBlade.MODID, "model/bladeholder.pmd"));
            } catch (IOException | MmdException e) {
                SlashBlade.LOGGER.warn("Failed to load bladeholder model: {}", e.getMessage());
            }
        }
        return cachedBladeholder;
    }

    @Nullable
    private MmdMotionPlayerGL2 getMotionPlayer() {
        if (cachedMotionPlayer == null) {
            MmdMotionPlayerGL2 mmp = new MmdMotionPlayerGL2();
            MmdPmdModelMc pmd = getBladeholder();
            if (pmd != null) {
                try {
                    mmp.setPmd(pmd);
                } catch (MmdException e) {
                    SlashBlade.LOGGER.warn("Failed to bind bladeholder model to motion player: {}", e.getMessage());
                    return null;
                }
            }
            cachedMotionPlayer = mmp;
        }
        return cachedMotionPlayer;
    }

    @Override
    protected double getMaxSeconds(ComboState combo) {
        MmdVmdMotionMc motion = BladeMotionManager.getInstance().getMotion(combo.getMotionLoc());
        if (motion == null) {
            return 0;
        }
        return TimeValueHelper.getMSecFromFrames(motion.getMaxFrame());
    }

    @Override
    protected void renderMainBlade(PoseStack matrixStack, MultiBufferSource bufferIn, int lightIn, T entity,
            float partialTicks, ItemStack stack, ISlashBladeState s, ComboState combo, double timeMSec) {

        MmdMotionPlayerGL2 mmp = getMotionPlayer();
        if (mmp == null) {
            return;
        }

        MmdVmdMotionMc motion = BladeMotionManager.getInstance().getMotion(combo.getMotionLoc());
        if (motion == null && !vmdApplied) {
            return;
        }

        try {
            if (motion != null) {
                mmp.setVmd(motion);
                vmdApplied = true;
            }
            mmp.updateMotionBones((float) timeMSec);
            mmp.updateSkinningMatrices();
        } catch (MmdException e) {
            SlashBlade.LOGGER.warn("Failed to update blade motion: {}", e.getMessage());
        }

        double motionYOffset = 1.5f;
        double motionScale = 1.5 / 12.0;
        double modelScaleBase = 0.0078125F; // 0.5^7
        float modelScale = (float) (modelScaleBase * (1.0f / motionScale));

        BladePoseSpace poseSpace = combo.getPoseSpace() != null ? combo.getPoseSpace() : BladePoseSpace.LEGACY;

        ResourceLocation textureLocation = s.getTexture().orElse(DefaultResources.resourceDefaultTexture);
        WavefrontObject obj = BladeModelManager.getInstance()
                .getModel(s.getModel().orElse(DefaultResources.resourceDefaultModel));

        try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(matrixStack)) {

            this.setUserPose(matrixStack, entity, partialTicks, s, poseSpace);

            // minecraft model neckPoint height = 1.5f
            // mmd model neckPoint height = 12.0f
            matrixStack.translate(0, motionYOffset, 0);
            matrixStack.scale((float) motionScale, (float) motionScale, (float) motionScale);

            // transpoze mmd to mc
            matrixStack.mulPose(Axis.ZP.rotationDegrees(180));

            // 刀身
            try (MSAutoCloser ignoredA = MSAutoCloser.pushMatrix(matrixStack)) {
                applyHardpoint(matrixStack, mmp, "hardpointA");
                matrixStack.scale(modelScale, modelScale, modelScale);

                String part = s.isBroken() ? "blade_damaged" : "blade";

                BladeRenderState.renderOverrided(stack, obj, part, textureLocation, matrixStack, bufferIn, lightIn);
                BladeRenderState.renderOverridedLuminous(stack, obj,
                        s.isBroken() ? BLADE_DAMAGED_LUMINOUS : BLADE_LUMINOUS, textureLocation, matrixStack,
                        bufferIn, lightIn);
            }

            // 刀鞘
            try (MSAutoCloser ignoredB = MSAutoCloser.pushMatrix(matrixStack)) {
                applyHardpoint(matrixStack, mmp, "hardpointB");
                matrixStack.scale(modelScale, modelScale, modelScale);

                BladeRenderState.renderOverrided(stack, obj, "sheath", textureLocation, matrixStack, bufferIn,
                        lightIn);
                BladeRenderState.renderOverridedLuminous(stack, obj, SHEATH_LUMINOUS, textureLocation, matrixStack,
                        bufferIn, lightIn);

                if (s.isCharged(entity)) {
                    float f = (float) entity.tickCount + partialTicks;
                    BladeRenderState.renderChargeEffect(stack, f, obj, "effect",
                            new ResourceLocation("textures/entity/creeper/creeper_armor.png"), matrixStack, bufferIn,
                            lightIn);
                }
            }
        }
    }

    /**
     * 把 MMD 骨骼矩阵叠到 PoseStack 上。
     * <p>
     * 关键点：只改 pose 不改 normal 会让刀在旋转后受光照错误（法线仍按单位矩阵算），
     * 这里同步乘上法线矩阵 {@code (M^-1)^T}。
     */
    private void applyHardpoint(PoseStack matrixStack, MmdMotionPlayerGL2 mmp, String boneName) {
        int idx = mmp.getBoneIndexByName(boneName);
        if (idx < 0) {
            return;
        }

        mmp._skinning_mat[idx].getValue(boneMatrixBuf);
        Matrix4f mat = VectorHelper.matrix4fFromArray(boneMatrixBuf);

        // MMD 与 Minecraft 的手性相反，X 轴翻转后再叠矩阵
        matrixStack.scale(-1, 1, 1);
        PoseStack.Pose entry = matrixStack.last();
        entry.pose().mul(mat);
        entry.normal().mul(normalMatrixTmp.set(mat).invert().transpose());
        matrixStack.scale(-1, 1, 1);
    }
}
