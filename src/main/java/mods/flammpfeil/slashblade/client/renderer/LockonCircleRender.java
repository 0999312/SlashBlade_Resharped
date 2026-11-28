package mods.flammpfeil.slashblade.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.flammpfeil.slashblade.capability.inputstate.CapabilityInputState;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.client.renderer.model.BladeModelManager;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.util.InputCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.awt.*;
import java.util.Optional;

/**
 * 锁定圆环渲染 + 锁视角。
 * <p>
 * 1.21.1 把「潜行锁定目标时看向目标」从服务端的 {@code LockOnManager} 挪到了客户端
 * 渲染帧里（此处 {@link #onEntityUpdate}），避免服务端改朝向造成的抖动与网络负担。
 */
public class LockonCircleRender {
    private static final class SingletonHolder {
        private static final LockonCircleRender instance = new LockonCircleRender();
    }

    public static LockonCircleRender getInstance() {
        return SingletonHolder.instance;
    }

    private LockonCircleRender() {
    }

    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    static final ResourceLocation modelLoc = new ResourceLocation("slashblade", "model/util/lockon.obj");
    static final ResourceLocation textureLoc = new ResourceLocation("slashblade", "model/util/lockon.png");

    /** 当前锁定的目标；渲染圆环时用它做匹配，避免每帧重复解析刀状态。 */
    @Nullable
    private static Entity cachedLockOnTarget;

    @Nullable
    public static Entity getCachedLockOnTarget() {
        return cachedLockOnTarget;
    }

    /**
     * 每渲染帧把玩家朝向插值到锁定目标。
     * <p>
     * 1.20.1 没有 {@code RenderFrameEvent}，用 {@code RenderTickEvent} 的 START 阶段代替，
     * 时机同样在实体渲染之前。
     */
    @SubscribeEvent
    public void onEntityUpdate(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }

        final Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }

        ItemStack stack = player.getMainHandItem();

        if (!(stack.getItem() instanceof ItemSlashBlade)) {
            cachedLockOnTarget = null;
            return;
        }

        if (player.getCapability(CapabilityInputState.INPUT_STATE)
                .filter(input -> input.getCommands().contains(InputCommand.SNEAK)).isEmpty()) {
            cachedLockOnTarget = null;
            return;
        }

        // 注意：Forge 的 LazyOptional.map 内部是 Optional.of(...)，mapper 返回 null 会直接 NPE
        // （getTargetEntity 在没有锁定目标时就是 null），所以这里必须先取 state 再判空。
        Entity target = null;
        ISlashBladeState bladeState = stack.getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
        if (bladeState != null) {
            target = bladeState.getTargetEntity(player.level());
        }

        if (target == null || !target.isAlive()) {
            cachedLockOnTarget = null;
            return;
        }

        cachedLockOnTarget = target;

        float partialTicks = mc.getFrameTime();

        float oldYawHead = player.getYHeadRot();
        float oldYawOffset = player.yBodyRot;
        float oldPitch = player.getXRot();
        float oldYaw = player.getYRot();

        float prevYawHead = player.yHeadRotO;
        float prevYawOffset = player.yBodyRotO;
        float prevYaw = player.yRotO;
        float prevPitch = player.xRotO;

        player.lookAt(EntityAnchorArgument.Anchor.EYES, target.position().add(0, target.getEyeHeight() / 2.0, 0));

        // 朝向变化的越快，插值步长越小，避免瞬间甩头
        float step = 0.125f * partialTicks;
        step *= (float) Math.min(1.0f, Math.abs(Mth.wrapDegrees(oldYaw - player.getYRot()) * 0.5));

        float newYaw = player.getYRot();

        player.setXRot(Mth.rotLerp(step, oldPitch, player.getXRot()));
        player.setYRot(Mth.rotLerp(step, oldYaw, newYaw));
        player.setYHeadRot(Mth.rotLerp(step, oldYawHead, newYaw));
        player.yBodyRot = oldYawOffset;

        // 回填插值起点，保证插值连续，且不把「本帧强行转到的朝向」当成上一帧朝向
        player.yBodyRotO = prevYawOffset;
        player.yHeadRotO = prevYawHead;
        player.yRotO = prevYaw;
        player.xRotO = prevPitch;
    }

    @SubscribeEvent
    public void onRenderLiving(RenderLivingEvent.Post<?, ?> event) {
        final Minecraft minecraftInstance = Minecraft.getInstance();
        Player player = minecraftInstance.player;
        if (player == null) {
            return;
        }

        if (cachedLockOnTarget == null || !cachedLockOnTarget.isAlive()
                || event.getEntity() != cachedLockOnTarget) {
            return;
        }

        ItemStack stack = player.getMainHandItem();
        Optional<Color> effectColor = stack.getCapability(ItemSlashBlade.BLADESTATE)
                .map(ISlashBladeState::getEffectColor);

        if (effectColor.isEmpty()) {
            return;
        }

        LivingEntityRenderer<?, ?> renderer = event.getRenderer();
        LivingEntity livingEntity = event.getEntity();

        if (!livingEntity.isAlive()) {
            return;
        }

        float health = livingEntity.getHealth() / livingEntity.getMaxHealth();

        Color col = new Color(effectColor.get().getRGB() & 0xFFFFFF | 0xAA000000, true);

        PoseStack poseStack = event.getPoseStack();

        float f = livingEntity.getBbHeight() * 0.5f;
        float partialTicks = event.getPartialTick();

        poseStack.pushPose();
        poseStack.translate(0.0D, f, 0.0D);

        Vec3 offset = renderer.entityRenderDispatcher.camera.getPosition()
                .subtract(livingEntity.getPosition(partialTicks).add(0, f, 0));
        offset = offset.scale(0.5f);
        poseStack.translate(offset.x(), offset.y(), offset.z());

        poseStack.mulPose(renderer.entityRenderDispatcher.cameraOrientation());

        float scale = 0.0025f;
        poseStack.scale(scale, -scale, scale);

        WavefrontObject model = BladeModelManager.getInstance().getModel(modelLoc);
        ResourceLocation resourceTexture = textureLoc;

        MultiBufferSource buffer = event.getMultiBufferSource();

        final String base = "lockonBase";
        final String mask = "lockonHealthMask";
        final String value = "lockonHealth";

        BladeRenderState.setCol(col);
        BladeRenderState.renderOverridedLuminous(ItemStack.EMPTY, model, base, resourceTexture, poseStack, buffer,
                BladeRenderState.MAX_LIGHT);
        {
            poseStack.pushPose();
            // 血量越低，遮罩往上露出的部分越多
            poseStack.translate(0, 0, (1.0f - health) * 10.0f);
            BladeRenderState.setCol(new Color(0x20000000, true));
            BladeRenderState.renderOverridedLuminousDepthWrite(ItemStack.EMPTY, model, mask, resourceTexture, poseStack,
                    buffer, BladeRenderState.MAX_LIGHT);
            poseStack.popPose();
        }
        BladeRenderState.setCol(col);
        BladeRenderState.renderOverridedLuminousDepthWrite(ItemStack.EMPTY, model, value, resourceTexture, poseStack,
                buffer, BladeRenderState.MAX_LIGHT);

        poseStack.popPose();
    }
}
