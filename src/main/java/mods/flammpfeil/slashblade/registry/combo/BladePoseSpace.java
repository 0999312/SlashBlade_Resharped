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
    PLAYER_BODY
}
