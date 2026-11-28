package mods.flammpfeil.slashblade.event.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class UserPoseOverrider {

    static public boolean UsePoseOverrider = false;

    private static final class SingletonHolder {
        private static final UserPoseOverrider instance = new UserPoseOverrider();
    }

    public static UserPoseOverrider getInstance() {
        return SingletonHolder.instance;
    }

    private UserPoseOverrider() {
    }

    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
        UsePoseOverrider = true;
    }

    private static final String TAG_ROT = "sb_yrot";
    private static final String TAG_ROT_PREV = "sb_yrot_prev";

    @SubscribeEvent
    public void onRenderPlayerEventPre(RenderLivingEvent.Pre<?, ?> event) {
        ItemStack stack = event.getEntity().getMainHandItem();

        if (stack.isEmpty()) {
            return;
        }
        if (!(stack.getItem() instanceof ItemSlashBlade)) {
            return;
        }

        float rot = event.getEntity().getPersistentData().getFloat(TAG_ROT);
        float rotPrev = event.getEntity().getPersistentData().getFloat(TAG_ROT_PREV);

        PoseStack matrixStackIn = event.getPoseStack();
        LivingEntity entityLiving = event.getEntity();
        float partialTicks = event.getPartialTick();

        float f = Mth.rotLerp(partialTicks, entityLiving.yBodyRotO, entityLiving.yBodyRot);
        matrixStackIn.mulPose(Axis.YP.rotationDegrees(180.0F - f));
        anotherPoseRotP(matrixStackIn, entityLiving, partialTicks);

        matrixStackIn.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTicks, rot, rotPrev)));

        anotherPoseRotN(matrixStackIn, entityLiving, partialTicks);
        matrixStackIn.mulPose(Axis.YN.rotationDegrees(180.0F - f));
    }

    static public void anotherPoseRotP(PoseStack matrixStackIn, LivingEntity entityLiving, float partialTicks) {
        final float np = 1;

        float f = entityLiving.getSwimAmount(partialTicks);
        if (entityLiving.isFallFlying()) {
            float f1 = (float) entityLiving.getFallFlyingTicks() + partialTicks;
            float f2 = Mth.clamp(f1 * f1 / 100.0F, 0.0F, 1.0F);
            if (!entityLiving.isAutoSpinAttack()) {
                matrixStackIn.mulPose(Axis.XP.rotationDegrees(np * f2 * (-90.0F - entityLiving.getXRot())));
            }

            Vec3 vector3d = entityLiving.getViewVector(partialTicks);
            Vec3 vector3d1 = entityLiving.getDeltaMovement();
            double d0 = vector3d1.horizontalDistanceSqr();
            double d1 = vector3d.horizontalDistanceSqr();
            if (d0 > 0.0D && d1 > 0.0D) {
                double d2 = (vector3d1.x * vector3d.x + vector3d1.z * vector3d.z) / Math.sqrt(d0 * d1);
                double d3 = vector3d1.x * vector3d.z - vector3d1.z * vector3d.x;
                matrixStackIn.mulPose(Axis.YP.rotation((float) (np * Math.signum(d3) * Math.acos(d2))));
            }
        } else if (f > 0.0F) {
            float f3 = entityLiving.isInWater() ? -90.0F - entityLiving.getXRot() : -90.0F;
            float f4 = Mth.lerp(f, 0.0F, f3);
            matrixStackIn.mulPose(Axis.XP.rotationDegrees(np * f4));
            if (entityLiving.isVisuallySwimming()) {
                matrixStackIn.translate(0.0D, np * -1.0D, (double) np * 0.3F);
            }
        }
    }

    static public void anotherPoseRotN(PoseStack matrixStackIn, LivingEntity entityLiving, float partialTicks) {
        final float np = -1;

        float f = entityLiving.getSwimAmount(partialTicks);
        if (entityLiving.isFallFlying()) {
            Vec3 vector3d = entityLiving.getViewVector(partialTicks);
            Vec3 vector3d1 = entityLiving.getDeltaMovement();
            double d0 = vector3d1.horizontalDistanceSqr();
            double d1 = vector3d.horizontalDistanceSqr();
            if (d0 > 0.0D && d1 > 0.0D) {
                double d2 = (vector3d1.x * vector3d.x + vector3d1.z * vector3d.z) / Math.sqrt(d0 * d1);
                double d3 = vector3d1.x * vector3d.z - vector3d1.z * vector3d.x;
                matrixStackIn.mulPose(Axis.YP.rotation((float) (np * Math.signum(d3) * Math.acos(d2))));
            }

            float f1 = (float) entityLiving.getFallFlyingTicks() + partialTicks;
            float f2 = Mth.clamp(f1 * f1 / 100.0F, 0.0F, 1.0F);
            if (!entityLiving.isAutoSpinAttack()) {
                matrixStackIn.mulPose(Axis.XP.rotationDegrees(np * f2 * (-90.0F - entityLiving.getXRot())));
            }
        } else if (f > 0.0F) {
            if (entityLiving.isVisuallySwimming()) {
                matrixStackIn.translate(0.0D, np * -1.0D, (double) np * 0.3F);
            }

            float f3 = entityLiving.isInWater() ? -90.0F - entityLiving.getXRot() : -90.0F;
            float f4 = Mth.lerp(f, 0.0F, f3);
            matrixStackIn.mulPose(Axis.XP.rotationDegrees(np * f4));
        }
    }

    static public void setRot(Entity target, float rotYaw, boolean isOffset) {
        CompoundTag tag = target.getPersistentData();

        float prevRot = tag.getFloat(TAG_ROT);
        tag.putFloat(TAG_ROT_PREV, prevRot);

        if (isOffset) {
            rotYaw += prevRot;
        }

        tag.putFloat(TAG_ROT, rotYaw);
    }

    static public void resetRot(Entity target) {
        CompoundTag tag = target.getPersistentData();
        tag.putFloat(TAG_ROT_PREV, 0);
        tag.putFloat(TAG_ROT, 0);
    }

    static public void invertRot(PoseStack matrixStack, Entity entity, float partialTicks) {
        float rot = entity.getPersistentData().getFloat(TAG_ROT);
        float rotPrev = entity.getPersistentData().getFloat(TAG_ROT_PREV);
        matrixStack.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTicks, rot, rotPrev)));
    }

    // ------------------------------------------------------------------
    // 连招关键帧旋转（1.21.1 从 LayerMainBlade 挪到这里的派生状态查询）
    // ------------------------------------------------------------------

    /**
     * 取连招关键帧在 {@code elapsed + tickOffset} tick 处的偏航角。
     * <p>
     * 客户端的 elapsed 是本地预测值，比服务端早一拍，这里减 1 与服务端时间基准对齐。
     */
    public static float getComboRotation(ISlashBladeState state, LivingEntity entity, int tickOffset) {
        ComboState cs = ComboStateRegistry.REGISTRY.get().getValue(state.getComboSeq());
        if (cs == null) {
            return 0f;
        }

        long elapsed = state.getElapsedTime(entity);
        if (entity.level().isClientSide) {
            elapsed = Math.max(0, elapsed - 1);
        }

        return cs.getRotationYaw((int) elapsed + tickOffset);
    }

    public static float getComboRotation(LivingEntity entity, int tickOffset) {
        return entity.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
                .map(state -> getComboRotation(state, entity, tickOffset))
                .orElse(0f);
    }

    public static float getInterpolatedComboRotation(ISlashBladeState state, LivingEntity entity, float partialTicks) {
        return getInterpolatedRotation(getComboRotation(state, entity, 0), getComboRotation(state, entity, -1),
                partialTicks);
    }

    public static float getInterpolatedComboRotation(LivingEntity entity, float partialTicks) {
        return entity.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
                .map(state -> getInterpolatedComboRotation(state, entity, partialTicks))
                .orElse(0f);
    }

    private static float getInterpolatedRotation(float currRot, float prevRot, float partialTicks) {
        return Mth.rotLerp(partialTicks, currRot, prevRot);
    }
}
