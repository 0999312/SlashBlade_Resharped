package mods.flammpfeil.slashblade.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionf;

import java.util.function.Consumer;

/**
 * 携带类型（{@link CarryType}）对应的待机渲染动作。
 * <p>
 * 1.20.1 的 {@link CarryType} 仍是普通 enum（Forge 侧没有 NeoForge 的枚举扩展机制），
 * 因此「携带类型 → 渲染行为」的映射改成从枚举外部注入：由 {@code LayerSlashBlade}
 * 维护一张 Map，键为枚举常量、值为本 record。这样新增携带类型不必改动渲染代码。
 * <p>
 * 旋转常量放在本 record 内而不是 {@code LayerSlashBlade} 内：两者互相引用，
 * 若常量放在 LayerSlashBlade 的静态初始化里，会与它的静态注册块形成类初始化环，
 * 极端情况下读到 null 常量。
 *
 * @param standbyRenderAction     待机时施加到 PoseStack 上的位移/旋转
 * @param cancelFirstPersonRender 第一人称下是否跳过该携带类型的待机渲染
 */
public record CarryTypeRenderAction(Consumer<PoseStack> standbyRenderAction, boolean cancelFirstPersonRender) {

    /** PSO2 背负：几乎仅绕 Z 轴微旋。 */
    public static final Quaternionf CARRY_ROTATION_PSO2 = new Quaternionf().rotateZYX(-0.122173F, 0, 0);
    /** 拔刀式：刀刃朝上。 */
    public static final Quaternionf CARRY_ROTATION_KATANA = new Quaternionf().rotateZYX(3.1415927F, 1.570796f, 0.261799F);
    /** 默认悬挂：刀身斜向身后。 */
    public static final Quaternionf CARRY_ROTATION_DEFAULT = new Quaternionf().rotateZYX(0F, 1.570796f, 0.261799F);
    /** 忍者式：横向贴在背后。 */
    public static final Quaternionf CARRY_ROTATION_NINJA = new Quaternionf().rotateZYX(-2.094395F, 0f, 3.1415927F);
    /** 反向忍者式。 */
    public static final Quaternionf CARRY_ROTATION_RNINJA = new Quaternionf().rotateZYX(-1.047198F, 0, 0);

    public CarryTypeRenderAction(Consumer<PoseStack> standbyRenderAction) {
        this(standbyRenderAction, false);
    }

    public CarryTypeRenderAction() {
        this(matrixStack -> {
        });
    }

    /** 不做任何变换，也不取消第一人称渲染。 */
    public static final CarryTypeRenderAction NONE_CARRY_TYPE_RENDER_ACTION = new CarryTypeRenderAction();

    public static final CarryTypeRenderAction DEFAULT_CARRY_TYPE_RENDER_ACTION = new CarryTypeRenderAction(
            matrixStack -> {
                matrixStack.translate(0.25F, -0.875f, -0.55f);
                matrixStack.mulPose(CARRY_ROTATION_DEFAULT);
            }, false);

    public static final CarryTypeRenderAction PSO2_CARRY_TYPE_RENDER_ACTION = new CarryTypeRenderAction(
            matrixStack -> {
                matrixStack.translate(1F, -1.125f, 0.20f);
                matrixStack.mulPose(CARRY_ROTATION_PSO2);
            }, true);

    public static final CarryTypeRenderAction KATANA_CARRY_TYPE_RENDER_ACTION = new CarryTypeRenderAction(
            matrixStack -> {
                matrixStack.translate(0.25F, -0.875f, -0.55f);
                matrixStack.mulPose(CARRY_ROTATION_KATANA);
            }, false);

    public static final CarryTypeRenderAction NINJA_CARRY_TYPE_RENDER_ACTION = new CarryTypeRenderAction(
            matrixStack -> {
                matrixStack.translate(-0.5F, -2f, 0.20f);
                matrixStack.mulPose(CARRY_ROTATION_NINJA);
            }, true);

    public static final CarryTypeRenderAction RNINJA_CARRY_TYPE_RENDER_ACTION = new CarryTypeRenderAction(
            matrixStack -> {
                matrixStack.translate(0.5F, -2f, 0.20f);
                matrixStack.mulPose(CARRY_ROTATION_RNINJA);
            }, true);
}
