package mods.flammpfeil.slashblade.event;

import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * 动画根骨骼位移（Root Motion）即将施加至实体前发布的事件。
 * <p>
 * 支持取消本次 tick 的根位移应用，或由外部监听器（如自定义技能、地形阻尼、锁定追击修正等）
 * 动态修改即将传入 {@code entity.move(MoverType.SELF, delta)} 的世界空间位移向量。
 */
public class RootMotionEvent extends SlashBladeEvent implements ICancellableEvent {
    /**
     * 正在执行拔刀剑动作的实体。
     */
    protected final LivingEntity entity;

    /**
     * 当前正在播放的 {@link ComboState} 注册 ID。
     */
    protected final ResourceLocation comboId;

    /**
     * 当前正在播放的 {@link ComboState} 实例。
     */
    protected final ComboState comboState;

    /**
     * 当前动作已经过的整数 tick 数。
     */
    protected final int elapsedTicks;

    /**
     * 即将施加给实体的世界空间位移增量（单位：方块）。
     */
    protected Vec3 worldDelta;

    /**
     * 构造根位移事件实例。
     *
     * @param blade        主手拔刀剑物品栈
     * @param state        拔刀剑状态组件
     * @param entity       执行动作的实体
     * @param comboId      当前动作注册 ID
     * @param comboState   当前动作定义
     * @param elapsedTicks 当前动作已运行 tick 数
     * @param worldDelta   解算得到的世界空间位移向量
     */
    public RootMotionEvent(
        ItemStack blade,
        ISlashBladeState state,
        LivingEntity entity,
        ResourceLocation comboId,
        ComboState comboState,
        int elapsedTicks,
        Vec3 worldDelta
    ) {
        super(blade, state);
        this.entity = entity;
        this.comboId = comboId;
        this.comboState = comboState;
        this.elapsedTicks = elapsedTicks;
        this.worldDelta = worldDelta;
    }

    /**
     * 获取执行动作的实体。
     *
     * @return 目标实体
     */
    public LivingEntity getEntity() {
        return this.entity;
    }

    /**
     * 获取当前动作的注册 ID。
     *
     * @return 动作 {@link ResourceLocation}
     */
    public ResourceLocation getComboId() {
        return this.comboId;
    }

    /**
     * 获取当前动作定义。
     *
     * @return {@link ComboState} 实例
     */
    public ComboState getComboState() {
        return this.comboState;
    }

    /**
     * 获取当前动作已运行的 tick 数。
     *
     * @return 已运行 tick 数
     */
    public int getElapsedTicks() {
        return this.elapsedTicks;
    }

    /**
     * 获取即将施加的世界空间位移向量。
     *
     * @return 世界空间位移增量（方块）
     */
    public Vec3 getWorldDelta() {
        return this.worldDelta;
    }

    /**
     * 修改即将施加的世界空间位移向量。
     *
     * @param worldDelta 新的世界空间位移增量（方块）
     */
    public void setWorldDelta(Vec3 worldDelta) {
        this.worldDelta = worldDelta;
    }
}
