package mods.flammpfeil.slashblade.client.renderer.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.client.renderer.layers.LayerMainBlade;
import mods.flammpfeil.slashblade.client.renderer.layers.LayerSlashBlade;
import mods.flammpfeil.slashblade.client.renderer.util.MSAutoCloser;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by Furia on 2016/02/07.
 * <p>
 * 第一人称手持刀渲染。1.21.1 起支持每把刀自己的第一人称偏移
 * （{@code render.firstPersonOffset}），并按玩家朝向做插值旋转。
 */
public class BladeFirstPersonRender {

    @Nullable
    private LayerSlashBlade<LocalPlayer, ?> layer = null;

    private BladeFirstPersonRender() {
    }

    private static final class SingletonHolder {
        private static final BladeFirstPersonRender instance = new BladeFirstPersonRender();
    }

    public static BladeFirstPersonRender getInstance() {
        return SingletonHolder.instance;
    }

    /**
     * 延迟建层：{@code LayerSlashBladeRegistry} 的内容在 {@code FMLClientSetupEvent} 里才有，
     * 构造函数阶段建层会拿到空注册表。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void initLayer() {
        Minecraft mc = Minecraft.getInstance();

        EntityRenderer<?> renderer = null;
        if (mc.player != null) {
            renderer = mc.getEntityRenderDispatcher().getRenderer(mc.player);
        }
        if (renderer instanceof RenderLayerParent) {
            layer = new LayerMainBlade((RenderLayerParent) renderer).initAsMainLayer();
        }
    }

    public void render(PoseStack matrixStack, MultiBufferSource bufferIn, int combinedLightIn) {
        if (layer == null) {
            initLayer();
        }
        if (layer == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean flag = mc.getCameraEntity() instanceof LivingEntity
                && ((LivingEntity) mc.getCameraEntity()).isSleeping();
        if (mc.gameMode != null && !(mc.options.getCameraType() == CameraType.FIRST_PERSON && !flag && !mc.options.hideGui
                && !mc.gameMode.isAlwaysFlying())) {
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }

        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (stack.isEmpty()) {
            return;
        }

        ISlashBladeState state = stack.getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
        if (state == null) {
            return;
        }

        float partialTicks = mc.getPartialTick();

        Vec3 offset = resolveFirstPersonOffset(state);

        try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(matrixStack)) {
            PoseStack.Pose me = matrixStack.last();
            me.pose().identity();
            me.normal().identity();

            // 1.20.1 的第一人称手部渲染本来就在相机空间里做
            // （GameRenderer#renderItemInHand 先 poseStack.setIdentity()，不像 1.21.1 那样
            //  又 mulPose(cameraRot.invert()) 回到世界朝向），所以这里不能按玩家朝向旋转：
            // 照搬 1.21.1 的 Axis.YP.rotationDegrees(180F - yaw) 会让整把刀绕相机原点甩出去。
            // 刀柄基准点在 z=-0.5，刀自己的第一人称偏移叠加在它之上。
            matrixStack.translate(offset.x, offset.y, offset.z - 0.5F);

            matrixStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
            matrixStack.scale(1.2F, 1.0F, 1.0F);

            // no sync pitch
            matrixStack.mulPose(Axis.XP.rotationDegrees(-player.getXRot()));

            layer.render(matrixStack, bufferIn, combinedLightIn, player, 0, 0, partialTicks, 0, 0, 0);
        }
    }

    /**
     * 解析第一人称偏移。
     * <p>
     * 刀自身 NBT 里存了非零偏移时优先用它（玩家/配方可以覆盖）；
     * 否则回退到刀定义里的 {@code render.firstPersonOffset}。
     * 1.20.1 没有 {@code BladeStateAccess}，直接用 capability。
     */
    private static Vec3 resolveFirstPersonOffset(@Nullable ISlashBladeState state) {
        if (state == null) {
            return Vec3.ZERO;
        }

        Vec3 offset = state.getFirstPersonOffset();
        if (offset != null && !Vec3.ZERO.equals(offset)) {
            return offset;
        }

        // translationKey 形如 "item.<namespace>.<path>"，反解回 ResourceLocation
        String translationKey = state.getTranslationKey();
        if (translationKey == null || translationKey.length() <= 5) {
            return Vec3.ZERO;
        }

        ResourceLocation bladeName = ResourceLocation
                .tryParse(translationKey.substring(5).replaceFirst(Pattern.quote("."), Matcher.quoteReplacement(":")));
        if (bladeName == null) {
            return Vec3.ZERO;
        }

        SlashBladeDefinition definition = BladeModelManager.getClientSlashBladeRegistry().get(bladeName);
        if (definition == null || definition.getRenderDefinition() == null) {
            return Vec3.ZERO;
        }

        Vec3 defined = definition.getRenderDefinition().getFirstPersonOffset();
        return defined != null ? defined : Vec3.ZERO;
    }
}
