package mods.flammpfeil.slashblade.registry.combo;

import com.google.common.collect.Maps;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.ability.ArrowReflector;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.init.DefaultResources;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionSettings;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import mods.flammpfeil.slashblade.util.AdvancementHelper;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

public class ComboState {
    public static final ResourceKey<Registry<ComboState>> REGISTRY_KEY = ResourceKey
            .createRegistryKey(new ResourceLocation(SlashBlade.MODID, "combo_state"));

    /**
     * 不含任何时间线动作的空 tick 动作，用于 Builder 默认值与时线游标隔离。
     */
    public static final TimeLineTickAction EMPTY_TICK_ACTION = TimeLineTickAction.getBuilder().build();

    /**
     * 时间线动作每玩家已处理 tick 游标在实体 {@code persistentData} 中的键名。
     */
    public static final String LAST_PROCESSED_TICK_KEY = SlashBlade.MODID + ".lastProcessedTick";

    private final ResourceLocation motionLoc;

    // frame
    private final int start;
    // frame
    private final int end;

    private final float speed;
    private final boolean loop;

    // Next input acceptance period *ms
    public int timeout;

    private final Function<LivingEntity, ResourceLocation> next;
    private final Function<LivingEntity, ResourceLocation> nextOfTimeout;

    private final Consumer<LivingEntity> holdAction;

    private final Consumer<LivingEntity> tickAction;

    private final BiConsumer<LivingEntity, LivingEntity> hitEffect;

    private final Consumer<LivingEntity> clickAction;

    private final BiFunction<LivingEntity, Integer, SlashArts.ArtsType> releaseAction;

    private final boolean isAerial;

    private final int priority;

    private final TreeMap<Integer, Float> rotationKeyframes;

    /**
     * 主刀渲染相对于玩家实体与 {@code playeranimator} {@code body} 骨骼的姿态坐标空间（默认 {@link BladePoseSpace#LEGACY}）。
     */
    protected final BladePoseSpace poseSpace;

    /**
     * 当前动作的实时根骨骼位移（Root Motion）解算配置（默认 {@link RootMotionSettings#DISABLED}）。
     */
    protected final RootMotionSettings rootMotion;

    /**
     * 是否启用原生左键连招脉冲通道（默认 {@code false}，保持原版左键近战/挖掘行为）。
     */
    protected final boolean leftClickCombo;

    public ResourceLocation getMotionLoc() {
        return motionLoc;
    }

    public int getStartFrame() {
        return start;
    }

    public int getEndFrame() {
        return end;
    }

    public float getSpeed() {
        return speed;
    }

    public boolean getLoop() {
        return loop;
    }

    public int getTimeoutMS() {
        return (int) (TimeValueHelper.getMSecFromFrames(Math.abs(getEndFrame() - getStartFrame())) / getSpeed())
                + timeout;
    }

    public void holdAction(LivingEntity user) {
        holdAction.accept(user);
    }

    public void tickAction(LivingEntity user) {
        tickAction.accept(user);
    }

    public void hitEffect(LivingEntity target, LivingEntity attacker) {
        hitEffect.accept(target, attacker);
    }

    public void clickAction(LivingEntity user) {
        clickAction.accept(user);
    }

    public SlashArts.ArtsType releaseAction(LivingEntity user, int elapsed) {
        return this.releaseAction.apply(user, elapsed);
    }

    @Nullable
    public static ResourceLocation getRegistryKey(ComboState state) {
        return ComboStateRegistry.REGISTRY.get().getKey(state);
    }

    private ComboState(Builder builder) {
        this.start = builder.start;
        this.end = builder.end;

        this.speed = builder.speed;
        this.timeout = builder.timeout;
        this.loop = builder.loop;

        this.motionLoc = builder.motionLoc;

        this.next = builder.next;
        this.nextOfTimeout = builder.nextOfTimeout;

        this.holdAction = builder.holdAction;

        this.tickAction = builder.tickAction;

        this.hitEffect = builder.hitEffect;

        this.clickAction = builder.clickAction;

        this.releaseAction = builder.releaseAction;

        this.isAerial = builder.aerial;

        this.priority = builder.priority;

        this.rotationKeyframes = new TreeMap<>(builder.rotationKeyframes);
        this.poseSpace = builder.poseSpace;
        this.rootMotion = builder.rootMotion;
        this.leftClickCombo = builder.leftClickCombo;
    }

    public ResourceLocation getNext(LivingEntity living) {
        return this.next.apply(living);
    }

    public ResourceLocation getNextOfTimeout(LivingEntity living) {
        return this.nextOfTimeout.apply(living);
    }

    @Nullable
    public ComboState checkTimeOut(LivingEntity living, float msec) {
        return this.getTimeoutMS() < msec ? ComboStateRegistry.REGISTRY.get().getValue(this.nextOfTimeout.apply(living))
                : this;
    }

    public boolean isAerial() {
        return this.isAerial;
    }

    public int getPriority() {
        return priority;
    }

    /**
     * 按已流逝 tick 采样旋转关键帧（取不晚于 {@code elapsedTick} 的最近关键帧）。
     *
     * @param elapsedTick 当前动作已流逝 tick
     * @return 该 tick 生效的偏航角度（度）；无关键帧时返回 {@code 0}
     */
    public float getRotationYaw(int elapsedTick) {
        if (rotationKeyframes.isEmpty()) {
            return 0f;
        }
        Map.Entry<Integer, Float> entry = rotationKeyframes.floorEntry(elapsedTick);
        return entry != null ? entry.getValue() : 0f;
    }

    /**
     * 获取旋转关键帧表的副本（键为动作内 tick，值为偏航角度）。
     *
     * @return 关键帧副本，修改不影响本实例
     */
    public TreeMap<Integer, Float> getRotationKeyframes() {
        return new TreeMap<>(this.rotationKeyframes);
    }

    /**
     * 整体替换旋转关键帧表。
     *
     * @param rotationKeyframes 新的关键帧表，{@code null} 视为清空
     */
    public void setRotationKeyframes(TreeMap<Integer, Float> rotationKeyframes) {
        this.rotationKeyframes.clear();
        if (rotationKeyframes != null) {
            this.rotationKeyframes.putAll(rotationKeyframes);
        }
    }

    /**
     * 追加一个旋转关键帧。
     *
     * @param frame         动作内 tick
     * @param yawDegrees    该 tick 生效的偏航角度（度）
     */
    public void addRotationKeyframe(int frame, float yawDegrees) {
        this.rotationKeyframes.put(frame, yawDegrees);
    }

    /**
     * 获取当前动作声明的主刀姿态坐标空间。
     *
     * @return 主刀姿态坐标空间，默认为 {@link BladePoseSpace#LEGACY}
     */
    public BladePoseSpace getPoseSpace() {
        return this.poseSpace;
    }

    /**
     * 获取当前动作声明的实时根骨骼位移解算配置。
     *
     * @return 根位移配置，默认为 {@link RootMotionSettings#DISABLED}
     */
    public RootMotionSettings getRootMotion() {
        return this.rootMotion;
    }

    /**
     * 当前动作（或作为 {@code comboRoot} 的待机根状态）是否启用原生左键连招脉冲通道。
     *
     * @return {@code true} 表示接管客户端左键触发并发送服务端 {@code L_CLICK} 连招脉冲
     */
    public boolean isLeftClickCombo() {
        return this.leftClickCombo;
    }

    static public SlashArts.ArtsType releaseActionQuickCharge(LivingEntity user, Integer elapsed) {
        // 1.20.1 的 getEnchantmentLevel(Enchantment, LivingEntity) 会遍历全部装备槽取最大值，
        // 灵魂疾行只应读取主手，故显式取主手附魔等级（对齐 1.21.1）。
        int level = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SOUL_SPEED, user.getMainHandItem());
        if (elapsed <= 3 + level) {
            AdvancementHelper.grantedIf(Enchantments.SOUL_SPEED, user);
            AdvancementHelper.grantCriterion(user, AdvancementHelper.ADVANCEMENT_QUICK_CHARGE);
            return SlashArts.ArtsType.Jackpot;
        } else {
            return SlashArts.ArtsType.Fail;
        }
    }

    public static class TimeoutNext implements Function<LivingEntity, ResourceLocation> {

        long timeout;
        Function<LivingEntity, ResourceLocation> next;

        static public TimeoutNext buildFromFrame(int timeoutFrame, Function<LivingEntity, ResourceLocation> next) {
            return new TimeoutNext((int) TimeValueHelper.getTicksFromFrames(timeoutFrame), next);
        }

        public TimeoutNext(long timeout, Function<LivingEntity, ResourceLocation> next) {
            this.timeout = timeout;
            this.next = next;
        }

        @Override
        public ResourceLocation apply(LivingEntity livingEntity) {

            long elapsed = ComboState.getElapsed(livingEntity);

            if (timeout <= elapsed) {
                return next.apply(livingEntity);
            } else {
                return livingEntity.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
                        .map(ISlashBladeState::getComboSeq).orElse(SlashBlade.prefix("none"));
            }
        }
    }

    public static class TimeLineTickAction implements TickAction {
        public static TimeLineTickActionBuilder getBuilder() {
            return new TimeLineTickActionBuilder();
        }

        public static class TimeLineTickActionBuilder {
            Map<Integer, Consumer<LivingEntity>> timeLine = Maps.newHashMap();

            public TimeLineTickActionBuilder put(int ticks, Consumer<LivingEntity> action) {
                timeLine.put(ticks, action);
                return this;
            }

            public TimeLineTickAction build() {
                return new TimeLineTickAction(timeLine);
            }
        }

        private final Map<Integer, Consumer<LivingEntity>> timeLine;

        TimeLineTickAction(Map<Integer, Consumer<LivingEntity>> timeLine) {
            this.timeLine = Maps.newHashMap(timeLine);
        }

        @Override
        public void accept(LivingEntity livingEntity) {
            if (livingEntity.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
                    .map(state -> state.getComboSeq().equals(ComboStateRegistry.NONE.getId()))
                    .orElse(false)) {
                return;
            }
            int elapsed = (int) getElapsed(livingEntity);
            CompoundTag persistentData = livingEntity.getPersistentData();

            int lastProcessedTick = persistentData.getInt(LAST_PROCESSED_TICK_KEY);
            if (lastProcessedTick > elapsed) {
                return;
            }

            while (lastProcessedTick <= elapsed) {
                Consumer<LivingEntity> action = timeLine.get(lastProcessedTick);
                if (action != null) {
                    action.accept(livingEntity);
                    persistentData.putInt(LAST_PROCESSED_TICK_KEY, elapsed + 1);
                }
                lastProcessedTick++;
            }
        }
    }

    public static long getElapsed(LivingEntity livingEntity) {
        return livingEntity.getMainHandItem().getCapability(ItemSlashBlade.BLADESTATE)
                .map((state) -> state.getElapsedTime(livingEntity)).orElse(0L);
    }

    public static class Builder {
        private int priority;
        private int start;
        private int end;
        private float speed;
        private boolean loop;
        private int timeout;
        private ResourceLocation motionLoc;
        private Function<LivingEntity, ResourceLocation> next;
        private Function<LivingEntity, ResourceLocation> nextOfTimeout;

        private boolean aerial;

        private Consumer<LivingEntity> holdAction;
        private Consumer<LivingEntity> tickAction;
        private BiConsumer<LivingEntity, LivingEntity> hitEffect;
        private Consumer<LivingEntity> clickAction;
        private BiFunction<LivingEntity, Integer, SlashArts.ArtsType> releaseAction;

        private final TreeMap<Integer, Float> rotationKeyframes = new TreeMap<>();

        /**
         * 主刀姿态坐标空间，默认为 {@link BladePoseSpace#LEGACY} 以兼容现有附属模组动画。
         */
        protected BladePoseSpace poseSpace = BladePoseSpace.LEGACY;

        /**
         * 实时根骨骼位移配置，默认为 {@link RootMotionSettings#DISABLED}。
         */
        protected RootMotionSettings rootMotion = RootMotionSettings.DISABLED;

        /**
         * 是否启用原生左键连招脉冲通道，默认 {@code false} 以保持向后兼容。
         */
        protected boolean leftClickCombo = false;

        private Builder() {
            this.motionLoc = DefaultResources.ExMotionLocation;
            this.priority = 1000;
            this.timeout = 0;
            this.speed = 1.0F;
            this.loop = false;
            this.aerial = false;
            this.next = entity -> SlashBlade.prefix("none");
            this.nextOfTimeout = entity -> SlashBlade.prefix("none");
            this.tickAction = EMPTY_TICK_ACTION.andThen(ArrowReflector::doTicks);
            this.releaseAction = (u, e) -> SlashArts.ArtsType.Fail;
            this.holdAction = (a) -> {
            };
            this.hitEffect = (a, b) -> {
            };
            this.clickAction = (user) -> {
            };
        }

        public static Builder newInstance() {
            return new Builder();
        }

        public ComboState build() {
            return new ComboState(this);
        }

        public Builder startAndEnd(int start, int end) {
            this.start = start;
            this.end = end;
            return this;
        }

        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        public Builder speed(float speed) {
            this.speed = speed;
            return this;
        }

        public Builder loop() {
            this.loop = true;
            return this;
        }

        public Builder aerial() {
            this.aerial = true;
            return this;
        }

        public Builder timeout(int timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder motionLoc(ResourceLocation motionLoc) {
            this.motionLoc = motionLoc;
            return this;
        }

        public Builder next(Function<LivingEntity, ResourceLocation> next) {
            this.next = next;
            return this;
        }

        public Builder nextOfTimeout(Function<LivingEntity, ResourceLocation> nextOfTimeout) {
            this.nextOfTimeout = nextOfTimeout;
            return this;
        }

        public Builder setHoldAction(Consumer<LivingEntity> holdAction) {
            this.holdAction = holdAction;
            return this;
        }

        public Builder addHoldAction(Consumer<LivingEntity> holdAction) {
            this.holdAction = this.holdAction.andThen(holdAction);
            return this;
        }

        public Builder setTickAction(Consumer<LivingEntity> tickAction) {
            this.tickAction = tickAction;
            return this;
        }

        public Builder addTickAction(Consumer<LivingEntity> tickAction) {
            this.tickAction = this.tickAction.andThen(tickAction);
            return this;
        }

        public Builder setHitEffect(BiConsumer<LivingEntity, LivingEntity> hitEffect) {
            this.hitEffect = hitEffect;
            return this;
        }

        public Builder addHitEffect(BiConsumer<LivingEntity, LivingEntity> hitEffect) {
            this.hitEffect = this.hitEffect.andThen(hitEffect);
            return this;
        }

        public Builder clickAction(Consumer<LivingEntity> clickAction) {
            this.clickAction = clickAction;
            return this;
        }

        public Builder addClickAction(Consumer<LivingEntity> clickAction) {
            this.clickAction = this.clickAction.andThen(clickAction);
            return this;
        }

        public Builder releaseAction(BiFunction<LivingEntity, Integer, SlashArts.ArtsType> releaseAction) {
            this.releaseAction = releaseAction;
            return this;
        }

        public Builder rotationKeyframe(int tick, float yawDegrees) {
            this.rotationKeyframes.put(tick, yawDegrees);
            return this;
        }

        /**
         * 设置主刀渲染相对于玩家与 {@code playeranimator} 的姿态坐标空间。
         *
         * @param poseSpace 姿态坐标空间
         * @return 构建器自身
         */
        public Builder poseSpace(BladePoseSpace poseSpace) {
            this.poseSpace = poseSpace;
            return this;
        }

        /**
         * 设置该动作的实时根骨骼位移（Root Motion）配置。
         *
         * @param rootMotion 根位移配置对象
         * @return 构建器自身
         */
        public Builder rootMotion(RootMotionSettings rootMotion) {
            this.rootMotion = rootMotion;
            return this;
        }

        /**
         * 快捷启用默认水平（前后 + 左右）实时根骨骼位移解算。
         *
         * @return 构建器自身
         */
        public Builder enableHorizontalRootMotion() {
            this.rootMotion = RootMotionSettings.horizontal().build();
            return this;
        }

        /**
         * 快捷启用指定玩家动画 VMD 资源的水平实时根骨骼位移解算。
         *
         * @param playerMotionLoc 玩家动画 VMD 资源位置
         * @return 构建器自身
         */
        public Builder enableHorizontalRootMotion(ResourceLocation playerMotionLoc) {
            this.rootMotion = RootMotionSettings.horizontal().motionLoc(playerMotionLoc).build();
            return this;
        }

        /**
         * 快捷启用全三维（前后 + 左右 + 上下）实时根骨骼位移解算。
         *
         * @return 构建器自身
         */
        public Builder enableFull3DRootMotion() {
            this.rootMotion = RootMotionSettings.full3D().build();
            return this;
        }

        /**
         * 设置是否启用原生左键连招脉冲通道。
         *
         * @param leftClickCombo 是否启用
         * @return 构建器自身
         */
        public Builder leftClickCombo(boolean leftClickCombo) {
            this.leftClickCombo = leftClickCombo;
            return this;
        }

        /**
         * 启用原生左键连招脉冲通道（设置在刀的 {@code comboRoot} 上即可让整把刀在挥空、对准方块、对准实体或右键蓄力中统一支持左键连招）。
         *
         * @return 构建器自身
         */
        public Builder enableLeftClickCombo() {
            this.leftClickCombo = true;
            return this;
        }
    }

    /**
     * 可复合的 tick 动作：在组合时隔离 {@link #LAST_PROCESSED_TICK_KEY} 游标，
     * 保证各时间线动作互不吞噬对方的已处理进度。
     */
    public interface TickAction extends Consumer<LivingEntity> {
        @Override
        default TickAction andThen(Consumer<? super LivingEntity> after) {
            return (LivingEntity livingEntity) -> {
                CompoundTag persistentData = livingEntity.getPersistentData();
                int lastProcessedTick = persistentData.getInt(LAST_PROCESSED_TICK_KEY);
                int lastProcessedTick2 = lastProcessedTick;
                if (after instanceof TimeLineTickAction) {
                    accept(livingEntity);
                    lastProcessedTick2 = persistentData.getInt(LAST_PROCESSED_TICK_KEY);
                    persistentData.putInt(LAST_PROCESSED_TICK_KEY, lastProcessedTick);
                } else {
                    accept(livingEntity);
                }
                after.accept(livingEntity);
                if (persistentData.getInt(LAST_PROCESSED_TICK_KEY) == lastProcessedTick) {
                    persistentData.putInt(LAST_PROCESSED_TICK_KEY, lastProcessedTick2);
                }
            };
        }
    }
}
