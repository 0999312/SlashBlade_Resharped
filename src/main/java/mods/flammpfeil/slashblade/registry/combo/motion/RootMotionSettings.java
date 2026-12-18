package mods.flammpfeil.slashblade.registry.combo.motion;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/**
 * 单个 {@link mods.flammpfeil.slashblade.registry.combo.ComboState} 的动画根骨骼位移（Root Motion）解算配置。
 * <p>
 * 用于声明是否将该动作对应的根骨骼（默认 {@code "body"}）每帧曲线位移实时解算并施加到实体物理坐标上，
 * 同时支持按轴开关、倍率缩放、起跳时的朝向锁定以及自定义根位移源 VMD 资源位置。
 *
 * @param enabled            是否启用实时根骨骼位移解算
 * @param motionLoc          用于提取根骨骼曲线的 VMD 资源位置；为 {@code null} 时使用默认玩家动画资源
 * @param boneName           提取位移的骨骼名称（默认 {@code "body"}）
 * @param startFrame         采样起始帧；小于 {@code 0} 时回退使用所属 {@code ComboState} 的起始帧
 * @param endFrame           采样结束帧；小于 {@code 0} 时回退使用所属 {@code ComboState} 的结束帧
 * @param visualOriginFrame  客户端渲染层用于抵消根骨骼视觉位移的整段动作基准帧；小于 {@code 0} 时自动继承连续子状态或使用采样起始帧
 * @param applyX             是否提取并应用横向（左右）位移，同时在客户端渲染侧抵消对应轴的视觉偏移
 * @param applyY             是否提取并应用纵向（上下）位移，同时在客户端渲染侧抵消对应轴的视觉偏移
 * @param applyZ             是否提取并应用前后向位移，同时在客户端渲染侧抵消对应轴的视觉偏移
 * @param scale              位移整体缩放倍率（{@code 1.0f} 对应玩家渲染比例 {@code 1 VMD = 0.1171875 方块}）
 * @param lockInitialYaw     为 {@code true} 时锁定动作开始瞬间的实体水平朝向作为位移基准，否则每 tick 跟随当前实体朝向
 * @param airborneZeroGravity 当 {@code applyY} 生效且动画存在纵向曲线时，是否在持续期间抑制原版重力下坠并刷新摔落保护
 * @param backOffFromEdge    为 {@code true} 时，对处于平地或地面支撑高度内的根位移执行边缘防掉落退避裁剪
 */
public record RootMotionSettings(
    boolean enabled,
    @Nullable ResourceLocation motionLoc,
    String boneName,
    double startFrame,
    double endFrame,
    double visualOriginFrame,
    boolean applyX,
    boolean applyY,
    boolean applyZ,
    float scale,
    boolean lockInitialYaw,
    boolean airborneZeroGravity,
    boolean backOffFromEdge
) {
    /**
     * 向后兼容的 12 参数构造器。
     * <p>
     * 未显式指定 {@code backOffFromEdge} 时，沿用与旧构建器一致的自动规则：
     * 仅启用了纵向位移（{@code applyY}）的动作默认关闭边缘退避，其余启用动作默认开启。
     */
    public RootMotionSettings(
        boolean enabled,
        @Nullable ResourceLocation motionLoc,
        String boneName,
        double startFrame,
        double endFrame,
        double visualOriginFrame,
        boolean applyX,
        boolean applyY,
        boolean applyZ,
        float scale,
        boolean lockInitialYaw,
        boolean airborneZeroGravity
    ) {
        this(
            enabled,
            motionLoc,
            boneName,
            startFrame,
            endFrame,
            visualOriginFrame,
            applyX,
            applyY,
            applyZ,
            scale,
            lockInitialYaw,
            airborneZeroGravity,
            enabled && !applyY
        );
    }

    /**
     * 向后兼容的不含 {@code visualOriginFrame} 与 {@code backOffFromEdge} 的 11 参数构造器
     * （默认 {@code visualOriginFrame = -1.0D}，边缘退避按 {@code enabled && !applyY} 推导）。
     */
    public RootMotionSettings(
        boolean enabled,
        @Nullable ResourceLocation motionLoc,
        String boneName,
        double startFrame,
        double endFrame,
        boolean applyX,
        boolean applyY,
        boolean applyZ,
        float scale,
        boolean lockInitialYaw,
        boolean airborneZeroGravity
    ) {
        this(
            enabled,
            motionLoc,
            boneName,
            startFrame,
            endFrame,
            -1.0D,
            applyX,
            applyY,
            applyZ,
            scale,
            lockInitialYaw,
            airborneZeroGravity,
            enabled && !applyY
        );
    }

    /**
     * 标准 VMD 单位到 Minecraft 玩家世界方块单位的换算比例（{@code (2 / 16) * 0.9375 = 0.1171875}）。
     */
    public static final double VMD_TO_BLOCK_SCALE = 0.125D * 0.9375D;

    /**
     * 默认根骨骼名称（{@code playeranimator} / {@code alex.pmd} 的全身根骨骼）。
     */
    public static final String DEFAULT_BONE_NAME = "body";

    /**
     * 默认关闭的根位移配置单例（零额外开销）。
     */
    public static final RootMotionSettings DISABLED = new RootMotionSettings(
        false,
        null,
        DEFAULT_BONE_NAME,
        -1.0D,
        -1.0D,
        -1.0D,
        false,
        false,
        false,
        1.0F,
        false,
        false,
        false
    );

    /**
     * 创建启用水平（前后 + 左右）根位移的快捷构建器（默认开启边缘防掉落退避）。
     *
     * @return 默认开启 X/Z 水平轴根位移与边缘退避的构建器
     */
    public static Builder horizontal() {
        return new Builder().enabled(true).axes(true, false, true).backOffFromEdge(true);
    }

    /**
     * 创建启用全三维（X/Y/Z）根位移的快捷构建器（默认关闭边缘退避）。
     *
     * @return 默认开启 X/Y/Z 全轴根位移与重力抑制、关闭边缘退避的构建器
     */
    public static Builder full3D() {
        return new Builder().enabled(true).axes(true, true, true).airborneZeroGravity(true).backOffFromEdge(false);
    }

    /**
     * 创建自定义根位移配置构建器。
     *
     * @return 新的构建器实例
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * 解析实际生效的起始帧。
     *
     * @param fallbackStart 所属 {@code ComboState} 的起始帧
     * @return 实际采样的起始帧
     */
    public double resolveStartFrame(double fallbackStart) {
        return this.startFrame >= 0.0D ? this.startFrame : fallbackStart;
    }

    /**
     * 解析实际生效的结束帧。
     *
     * @param fallbackEnd 所属 {@code ComboState} 或玩家动画的结束帧
     * @return 实际采样的结束帧
     */
    public double resolveEndFrame(double fallbackEnd) {
        return this.endFrame >= 0.0D ? this.endFrame : fallbackEnd;
    }

    /**
     * 解析客户端渲染层用于抵消根骨骼视觉位移的整段动作基准帧。
     *
     * @param fallbackOrigin 回退基准帧（例如连续子状态继承的起始帧或当前段起始帧）
     * @return 实际生效的视觉抵消基准帧
     */
    public double resolveVisualOriginFrame(double fallbackOrigin) {
        return this.visualOriginFrame >= 0.0D ? this.visualOriginFrame : fallbackOrigin;
    }

    /**
     * 判断当前配置是否至少启用了一个坐标轴的根位移提取。
     *
     * @return 若启用且至少有一个轴生效则返回 {@code true}
     */
    public boolean hasActiveAxis() {
        return this.enabled && (this.applyX || this.applyY || this.applyZ) && this.scale != 0.0F;
    }

    /**
     * {@link RootMotionSettings} 的链式构建器。
     */
    public static class Builder {
        protected boolean enabled = true;
        @Nullable
        protected ResourceLocation motionLoc = null;
        protected String boneName = DEFAULT_BONE_NAME;
        protected double startFrame = -1.0D;
        protected double endFrame = -1.0D;
        protected double visualOriginFrame = -1.0D;
        protected boolean applyX = true;
        protected boolean applyY = false;
        protected boolean applyZ = true;
        protected float scale = 1.0F;
        protected boolean lockInitialYaw = false;
        protected boolean airborneZeroGravity = false;
        /**
         * {@code null} 表示未显式指定，构建时按 {@code !applyY} 推导，避免自定义三维轴意外开启平地边缘限制。
         */
        @Nullable
        protected Boolean backOffFromEdge = null;

        /**
         * 构造默认构建器实例。
         */
        public Builder() {
        }

        /**
         * 设置是否启用根位移解算。
         *
         * @param enabled 是否启用
         * @return 构建器自身
         */
        public Builder enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        /**
         * 指定用于解算根骨骼曲线的 VMD 资源位置（例如独立的玩家动画 VMD）。
         *
         * @param motionLoc VMD 资源位置，{@code null} 表示使用默认玩家动画资源
         * @return 构建器自身
         */
        public Builder motionLoc(@Nullable ResourceLocation motionLoc) {
            this.motionLoc = motionLoc;
            return this;
        }

        /**
         * 指定用于提取位移的根骨骼名称。
         *
         * @param boneName 骨骼名称（例如 {@code "body"} 或 {@code "センター"}）
         * @return 构建器自身
         */
        public Builder boneName(String boneName) {
            this.boneName = boneName;
            return this;
        }

        /**
         * 显式覆写根位移曲线的采样起止帧区间（当玩家动画与刀动画帧区间不同时使用）。
         *
         * @param startFrame 起始帧
         * @param endFrame   结束帧
         * @return 构建器自身
         */
        public Builder frameRange(double startFrame, double endFrame) {
            this.startFrame = startFrame;
            this.endFrame = endFrame;
            return this;
        }

        /**
         * 显式指定客户端渲染层用于抵消根骨骼视觉位移的整段动作基准帧。
         *
         * @param visualOriginFrame 整段动作的起始基准帧；小于 {@code 0} 时自动继承或使用 {@code startFrame}
         * @return 构建器自身
         */
        public Builder visualOriginFrame(double visualOriginFrame) {
            this.visualOriginFrame = visualOriginFrame;
            return this;
        }

        /**
         * 设置各坐标轴是否提取并应用根位移。
         *
         * @param applyX 横向（左右）轴开关
         * @param applyY 纵向（上下）轴开关
         * @param applyZ 前后向轴开关
         * @return 构建器自身
         */
        public Builder axes(boolean applyX, boolean applyY, boolean applyZ) {
            this.applyX = applyX;
            this.applyY = applyY;
            this.applyZ = applyZ;
            return this;
        }

        /**
         * 设置根位移整体缩放倍率。
         *
         * @param scale 缩放倍率
         * @return 构建器自身
         */
        public Builder scale(float scale) {
            this.scale = scale;
            return this;
        }

        /**
         * 设置是否锁定动作起始时刻的实体水平朝向作为位移方向基准。
         *
         * @param lockInitialYaw 是否锁定初始水平朝向
         * @return 构建器自身
         */
        public Builder lockInitialYaw(boolean lockInitialYaw) {
            this.lockInitialYaw = lockInitialYaw;
            return this;
        }

        /**
         * 设置当纵向根位移生效时是否抑制原版重力下坠并刷新摔落保护。
         *
         * @param airborneZeroGravity 是否抑制重力下坠
         * @return 构建器自身
         */
        public Builder airborneZeroGravity(boolean airborneZeroGravity) {
            this.airborneZeroGravity = airborneZeroGravity;
            return this;
        }

        /**
         * 设置是否对地面上的根位移执行边缘防掉落退避裁剪。
         * <p>
         * 未调用本方法时，启用纵向位移的动作默认关闭，其余动作默认开启。
         *
         * @param backOffFromEdge 是否启用边缘退避
         * @return 构建器自身
         */
        public Builder backOffFromEdge(boolean backOffFromEdge) {
            this.backOffFromEdge = backOffFromEdge;
            return this;
        }

        /**
         * 构建不可变的 {@link RootMotionSettings} 实例。
         *
         * @return 构建完成的配置对象
         */
        public RootMotionSettings build() {
            if (!this.enabled) {
                return DISABLED;
            }
            return new RootMotionSettings(
                true,
                this.motionLoc,
                this.boneName,
                this.startFrame,
                this.endFrame,
                this.visualOriginFrame,
                this.applyX,
                this.applyY,
                this.applyZ,
                this.scale,
                this.lockInitialYaw,
                this.airborneZeroGravity,
                this.backOffFromEdge != null ? this.backOffFromEdge : !this.applyY
            );
        }
    }
}
