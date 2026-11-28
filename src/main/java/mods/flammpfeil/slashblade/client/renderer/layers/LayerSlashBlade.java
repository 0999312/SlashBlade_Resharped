package mods.flammpfeil.slashblade.client.renderer.layers;

import com.google.common.collect.Maps;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.impl.IAnimatedPlayer;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.client.renderer.CarryType;
import mods.flammpfeil.slashblade.client.renderer.CarryTypeRenderAction;
import mods.flammpfeil.slashblade.client.renderer.model.BladeModelManager;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import mods.flammpfeil.slashblade.client.renderer.util.MSAutoCloser;
import mods.flammpfeil.slashblade.data.tag.SlashBladeEntityTypeTagProvider.EntityTypeTags;
import mods.flammpfeil.slashblade.event.client.LayerSlashBladeRegistry;
import mods.flammpfeil.slashblade.event.client.UserPoseOverrider;
import mods.flammpfeil.slashblade.init.DefaultResources;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.BladePoseSpace;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Objects;

/**
 * 刀身渲染层的抽象骨架：负责「这一帧该用哪个连招状态、时间轴推到哪、由谁真正画」，
 * 具体绘制交给子类的 {@link #renderMainBlade}（见 {@code LayerMainBlade}）。
 * <p>
 * 与旧版 {@code LayerMainBlade} 的三处结构性差异：
 * <ol>
 *     <li><b>状态来源</b>：不再由渲染层自己按 {@code getGameTime() - getLastActionTime()} 推进连招，
 *     改用 {@code ISlashBladeState#peekCurrentComboStateTicks}，把「时间基准」收敛到能力层一处；</li>
 *     <li><b>时间预测</b>：客户端渲染时间取 {@code ticks - 1 + partialTicks} 并下限 0，
 *     抵消「状态先于本体 tick 到达」的一帧滞后；</li>
 *     <li><b>可注册性</b>：{@code comboRoot} 决定由哪个已注册层绘制，主层只做分派，
 *     扩展可以在 {@code LayerSlashBladeInitEvent} 里注册自己的层。</li>
 * </ol>
 */
public abstract class LayerSlashBlade<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    protected static final String BLADE_LUMINOUS = "blade_luminous";
    protected static final String BLADE_DAMAGED_LUMINOUS = "blade_damaged_luminous";
    protected static final String SHEATH_LUMINOUS = "sheath_luminous";

    /** 携带类型 → 待机渲染动作。public 供扩展注册自定义携带类型。 */
    public static final Map<CarryType, CarryTypeRenderAction> CARRY_TYPE_RENDER_ACTION_MAP = Maps.newHashMap();

    static {
        CARRY_TYPE_RENDER_ACTION_MAP.put(CarryType.NONE, CarryTypeRenderAction.NONE_CARRY_TYPE_RENDER_ACTION);
        CARRY_TYPE_RENDER_ACTION_MAP.put(CarryType.DEFAULT, CarryTypeRenderAction.DEFAULT_CARRY_TYPE_RENDER_ACTION);
        CARRY_TYPE_RENDER_ACTION_MAP.put(CarryType.PSO2, CarryTypeRenderAction.PSO2_CARRY_TYPE_RENDER_ACTION);
        CARRY_TYPE_RENDER_ACTION_MAP.put(CarryType.KATANA, CarryTypeRenderAction.KATANA_CARRY_TYPE_RENDER_ACTION);
        CARRY_TYPE_RENDER_ACTION_MAP.put(CarryType.NINJA, CarryTypeRenderAction.NINJA_CARRY_TYPE_RENDER_ACTION);
        CARRY_TYPE_RENDER_ACTION_MAP.put(CarryType.RNINJA, CarryTypeRenderAction.RNINJA_CARRY_TYPE_RENDER_ACTION);
    }

    /** 该层绑定的连招根（null 表示不绑定，由主层自己绘制）。 */
    @Nullable
    protected ResourceLocation comboRoot;
    /** 由连招根 → 已注册层 的绑定表。 */
    protected final Map<ResourceLocation, LayerSlashBlade<T, M>> boundLayers = Maps.newHashMap();
    /** 用于在 {@link #initAsMainLayer()} 时把父渲染器交给工厂。 */
    private final RenderLayerParent<? extends LivingEntity, ? extends EntityModel<? extends LivingEntity>> renderer;

    public LayerSlashBlade(RenderLayerParent<T, M> entityRendererIn) {
        super(entityRendererIn);
        this.renderer = entityRendererIn;
    }

    /**
     * 作为「主层」初始化：清掉旧绑定，遍历 {@link LayerSlashBladeRegistry} 注册的条目，
     * 每个条目建一个绑定到对应 comboRoot 的子层。
     * <p>
     * 必须在渲染器注册表建好之后调用（{@code EntityRenderersEvent.AddLayers} 或首次渲染时懒调用）。
     */
    @SuppressWarnings("unchecked")
    public LayerSlashBlade<T, M> initAsMainLayer() {
        this.boundLayers.clear();
        LayerSlashBladeRegistry.getEntries().forEach((root, factory) -> registerBoundLayer(root,
                ((LayerSlashBlade<T, M>) factory.apply(renderer)).setComboRoot(root)));
        return this;
    }

    public LayerSlashBlade<T, M> setComboRoot(@Nullable ResourceLocation comboRoot) {
        this.comboRoot = comboRoot;
        return this;
    }

    public void registerBoundLayer(ResourceLocation root, LayerSlashBlade<T, M> layer) {
        this.boundLayers.put(root, layer);
    }

    @Nullable
    protected LayerSlashBlade<T, M> resolveBoundLayer(@Nullable ResourceLocation root) {
        if (root == null) {
            return null;
        }
        return this.boundLayers.get(root);
    }

    /** 挖掘加速/缓慢会改变刀身动画的播放速度，这里换算成速度系数。 */
    public float modifiedSpeed(float baseSpeed, LivingEntity entity) {
        float modif = 6.0f;
        if (MobEffectUtil.hasDigSpeed(entity)) {
            modif = 6 - (1 + MobEffectUtil.getDigSpeedAmplification(entity));
        } else if (entity.hasEffect(MobEffects.DIG_SLOWDOWN)) {
            modif = 6 + (1 + Objects.requireNonNull(entity.getEffect(MobEffects.DIG_SLOWDOWN)).getAmplifier()) * 2;
        }

        modif /= 6.0f;

        return baseSpeed / modif;
    }

    public void renderOffhandItem(PoseStack matrixStack, MultiBufferSource bufferIn, int lightIn, T entity) {
        ItemStack offhandStack = entity.getItemInHand(InteractionHand.OFF_HAND);
        if (offhandStack.isEmpty()
                || !offhandStack.getCapability(CapabilitySlashBlade.BLADESTATE).isPresent()) {
            renderHotbarItem(matrixStack, bufferIn, lightIn, entity);
            return;
        }

        renderStandbyBlade(matrixStack, bufferIn, lightIn, offhandStack, entity);
    }

    public void renderHotbarItem(PoseStack matrixStack, MultiBufferSource bufferIn, int lightIn, T entity) {
        if (entity instanceof Player player) {
            if (player.getInventory().selected == 0) {
                return;
            }

            ItemStack blade = player.getInventory().getItem(0);
            if (blade.isEmpty()) {
                return;
            }

            renderStandbyBlade(matrixStack, bufferIn, lightIn, blade, entity);
        }
    }

    /** 绘制收在背后的刀（待机/副手/快捷栏首格）。 */
    public void renderStandbyBlade(PoseStack matrixStack, MultiBufferSource bufferIn, int lightIn, ItemStack blade,
            T entity) {
        ISlashBladeState s = blade.getCapability(CapabilitySlashBlade.BLADESTATE).orElse(null);
        if (s == null) {
            return;
        }

        double modelScaleBase = 0.0078125F; // 0.5^7
        double motionScale = 1.5 / 12.0;
        ResourceLocation textureLocation = s.getTexture().orElse(DefaultResources.resourceDefaultTexture);
        WavefrontObject obj = BladeModelManager.getInstance()
                .getModel(s.getModel().orElse(DefaultResources.resourceDefaultModel));

        try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(matrixStack)) {
            // minecraft model neckPoint height = 1.5f
            // mmd model neckPoint height = 12.0f
            matrixStack.translate(0, 1.5f, 0);

            CarryTypeRenderAction carryTypeRenderAction = CARRY_TYPE_RENDER_ACTION_MAP
                    .getOrDefault(s.getCarryType(), CarryTypeRenderAction.DEFAULT_CARRY_TYPE_RENDER_ACTION);

            if (carryTypeRenderAction.cancelFirstPersonRender()
                    && Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON
                    && entity.equals(Minecraft.getInstance().player)) {
                return;
            }

            carryTypeRenderAction.standbyRenderAction().accept(matrixStack);

            matrixStack.scale((float) motionScale * 3, (float) motionScale * 3, (float) motionScale * 3);
            float modelScale = (float) (modelScaleBase * 3);
            matrixStack.scale(modelScale, modelScale, modelScale);

            String part = s.isBroken() ? "blade_damaged" : "blade";

            BladeRenderState.renderOverrided(blade, obj, part, textureLocation, matrixStack, bufferIn, lightIn);
            BladeRenderState.renderOverridedLuminous(blade, obj,
                    s.isBroken() ? BLADE_DAMAGED_LUMINOUS : BLADE_LUMINOUS, textureLocation, matrixStack, bufferIn,
                    lightIn);
            BladeRenderState.renderOverrided(blade, obj, "sheath", textureLocation, matrixStack, bufferIn, lightIn);
            BladeRenderState.renderOverridedLuminous(blade, obj, SHEATH_LUMINOUS, textureLocation, matrixStack,
                    bufferIn, lightIn);
        }
    }

    @Override
    public void render(@NotNull PoseStack matrixStack, @NotNull MultiBufferSource bufferIn, int lightIn,
            @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
            float netHeadYaw, float headPitch) {

        this.renderOffhandItem(matrixStack, bufferIn, lightIn, entity);

        ItemStack stack = entity.getItemInHand(InteractionHand.MAIN_HAND);
        if (stack.isEmpty()) {
            return;
        }
        if (entity.getType().is(EntityTypeTags.RENDER_LAYER_BLACKLIST)) {
            return;
        }

        ISlashBladeState s = stack.getCapability(CapabilitySlashBlade.BLADESTATE).orElse(null);
        if (s == null) {
            return;
        }

        Map.Entry<Integer, ResourceLocation> comboStateTicks = s.peekCurrentComboStateTicks(entity);
        ComboState combo = ComboStateRegistry.REGISTRY.get().getValue(comboStateTicks.getValue());
        if (combo == null) {
            combo = ComboStateRegistry.NONE.get();
        }

        // 客户端把「已过 tick」减 1：连招状态比本体状态早一 tick 到达，这里抵掉那一帧的滞后；
        // 下限取 0，避免刚起手时算出负时间导致取模得到负索引。
        float renderElapsedTicks = entity.level().isClientSide
                ? Math.max(0.0F, comboStateTicks.getKey() - 1 + partialTicks)
                : comboStateTicks.getKey() + partialTicks;

        double time = TimeValueHelper.getMSecFromTicks(renderElapsedTicks);

        if (combo == ComboStateRegistry.NONE.get()) {
            ComboState rootCombo = ComboStateRegistry.REGISTRY.get().getValue(s.getComboRoot());
            combo = rootCombo != null ? rootCombo : ComboStateRegistry.STANDBY.get();
        }

        double maxSeconds = this.getMaxSeconds(combo);
        double start = TimeValueHelper.getMSecFromFrames(combo.getStartFrame());
        double end = TimeValueHelper.getMSecFromFrames(combo.getEndFrame());
        double speed = combo.getSpeed() <= 0.0f ? 1.0 : combo.getSpeed();
        double span = Math.min(maxSeconds, Math.abs(end - start)) / speed;

        if (span > 0.0) {
            if (combo.getLoop()) {
                time = time % span;
            }
            time = Math.min(span, time);
        } else {
            time = 0.0;
        }

        time = start + time * speed;

        LayerSlashBlade<T, M> boundLayer = this.resolveBoundLayer(s.getComboRoot());
        if (boundLayer != null) {
            boundLayer.renderMainBlade(matrixStack, bufferIn, lightIn, entity, partialTicks, stack, s, combo, time);
        } else {
            this.renderMainBlade(matrixStack, bufferIn, lightIn, entity, partialTicks, stack, s, combo, time);
        }
    }

    /**
     * 真正绘制刀身。
     *
     * @param timeMSec 已经换算好起点/速度/循环后的时间轴位置（毫秒）
     */
    protected abstract void renderMainBlade(PoseStack matrixStack, MultiBufferSource bufferIn, int lightIn, T entity,
            float partialTicks, ItemStack stack, ISlashBladeState state, ComboState combo, double timeMSec);

    /** 该连招运动的最长时长（毫秒），用于给时间轴封顶。 */
    protected abstract double getMaxSeconds(ComboState combo);

    public void setUserPose(PoseStack matrixStack, T entity, float partialTicks) {
        this.setUserPose(matrixStack, entity, partialTicks, null, BladePoseSpace.LEGACY);
    }

    public void setUserPose(PoseStack matrixStack, T entity, float partialTicks, @Nullable ISlashBladeState state) {
        BladePoseSpace poseSpace = BladePoseSpace.LEGACY;
        if (state != null) {
            ComboState combo = ComboStateRegistry.REGISTRY.get().getValue(state.getComboSeq());
            if (combo != null && combo.getPoseSpace() != null) {
                poseSpace = combo.getPoseSpace();
            }
        }
        this.setUserPose(matrixStack, entity, partialTicks, state, poseSpace);
    }

    /**
     * 把玩家本体动画（playeranimator）的姿态搬到刀上。
     * <p>
     * {@link BladePoseSpace#PLAYER_BODY} 表示刀直接跟随玩家模型空间，不再做额外变换；
     * {@link BladePoseSpace#ENTITY_ROOT} 需要先把轴心挪到玩家模型腰高、再按缩放换算位移；
     * {@link BladePoseSpace#LEGACY} 保留旧的「-位置 +0.7 偏移」写法。
     */
    public void setUserPose(PoseStack matrixStack, T entity, float partialTicks, @Nullable ISlashBladeState state,
            BladePoseSpace poseSpace) {
        // UsePoseOverrider 为 true 说明 playeranimator 不可用，此时不能触碰 IAnimatedPlayer（避免 NoClassDefFoundError）
        if (!UserPoseOverrider.UsePoseOverrider && entity instanceof AbstractClientPlayer) {
            var animationPlayer = ((IAnimatedPlayer) entity).playerAnimator_getAnimation();
            animationPlayer.setTickDelta(partialTicks);
            if (animationPlayer.isActive()) {
                if (poseSpace == BladePoseSpace.PLAYER_BODY) {
                    return;
                }

                Vec3f vec3d = animationPlayer.get3DTransform("body", TransformType.POSITION, Vec3f.ZERO);
                Vec3f vec3f = animationPlayer.get3DTransform("body", TransformType.ROTATION, Vec3f.ZERO);

                if (poseSpace == BladePoseSpace.ENTITY_ROOT) {
                    matrixStack.translate(0, BladePoseSpace.PA_BODY_PIVOT_IN_MODEL_Y, 0);
                    matrixStack.mulPose(Axis.XP.rotation(vec3f.getX()));
                    matrixStack.mulPose(Axis.YP.rotation(vec3f.getY()));
                    matrixStack.mulPose(Axis.ZP.rotation(-vec3f.getZ()));
                    matrixStack.translate(vec3d.getX() / BladePoseSpace.PLAYER_RENDER_SCALE,
                            vec3d.getY() / BladePoseSpace.PLAYER_RENDER_SCALE,
                            -vec3d.getZ() / BladePoseSpace.PLAYER_RENDER_SCALE);
                    matrixStack.translate(0, -BladePoseSpace.PA_BODY_PIVOT_IN_MODEL_Y, 0);
                } else {
                    matrixStack.translate(-vec3d.getX(), (vec3d.getY() + 0.7), -vec3d.getZ());
                    // These are additive properties
                    matrixStack.mulPose(Axis.ZP.rotation(vec3f.getZ())); // roll
                    matrixStack.mulPose(Axis.YP.rotation(vec3f.getY())); // pitch
                    matrixStack.mulPose(Axis.XP.rotation(vec3f.getX())); // yaw
                    matrixStack.translate(0, -0.7d, 0);
                }
                return;
            }
        }

        float comboRot = state != null
                ? UserPoseOverrider.getInterpolatedComboRotation(state, entity, partialTicks)
                : UserPoseOverrider.getInterpolatedComboRotation(entity, partialTicks);
        if (comboRot != 0f) {
            matrixStack.mulPose(Axis.YP.rotationDegrees(comboRot));
        }
    }
}
