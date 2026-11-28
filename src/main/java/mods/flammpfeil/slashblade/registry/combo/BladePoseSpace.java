package mods.flammpfeil.slashblade.registry.combo;

/**
 * 定义拔刀剑主刀渲染（{@code bladeholder.pmd} 等）相对于玩家实体与 {@code playeranimator}
 * {@code body} 骨骼的姿态坐标空间。
 * <p>
 * 默认值为 {@link #LEGACY}，以保证所有针对历史矩阵行为调参的原版与附属模组动画 100% 向后兼容；
 * 新制作的动画可按自身导出基准显式声明 {@link #ENTITY_ROOT} 或 {@link #PLAYER_BODY}。
 */
public enum BladePoseSpace {
    /**
     * 历史兼容模式（默认）：保留原有的 {@code setUserPose} 近似逆变换矩阵，
     * 专用于兼容内置 {@code motion.vmd} 及现有附属模组的历史动画资产。
     */
    LEGACY,

    /**
     * 实体根空间模式：刀动画在未跟随 {@code body} 旋转/位移的实体根坐标系下烘焙。
     */
    ENTITY_ROOT,

    /**
     * 玩家躯干父空间模式：刀动画在 {@code Alex_arm.body}（{@code Child Of body}）局部空间中烘焙。
     */
    PLAYER_BODY;

    /**
     * 玩家模型统一渲染缩放（{@code 15 / 16}）。
     */
    public static final float PLAYER_RENDER_SCALE = 0.9375F;

    /**
     * 玩家模型原点相对实体脚部的纵向偏移（世界单位，方块）。
     */
    public static final float PLAYER_MODEL_Y_OFFSET = 1.501F;

    /**
     * {@code playeranimator} 的 {@code body} 骨骼旋转枢轴在玩家模型局部坐标系中的 Y 值。
     * <p>
     * 枢轴相对脚部高出 {@code 0.7} 方块（{@code PlayerRendererMixin} 中的旋转枢轴世界向上量），
     * 换算到模型局部坐标需先减去模型原点偏移、再除以统一缩放：
     * {@code PA_BODY_PIVOT_IN_MODEL_Y = PLAYER_MODEL_Y_OFFSET - (0.7F / PLAYER_RENDER_SCALE)}。
     * <p>
     * 用于把世界空间朝向/旋转量正确带入 {@link #PLAYER_BODY} 空间（模型空间 Y 轴向下为负，
     * 故以脚部为 0 的世界向上量在该空间内需要取负后参与矩阵平移）。
     */
    public static final float PA_BODY_PIVOT_IN_MODEL_Y = PLAYER_MODEL_Y_OFFSET - (0.7F / PLAYER_RENDER_SCALE);
}
