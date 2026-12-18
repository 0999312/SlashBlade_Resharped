package mods.flammpfeil.slashblade.registry.combo.motion;

import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.event.BladeMotionEvent;
import mods.flammpfeil.slashblade.event.RootMotionEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3d;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * 实时动画根骨骼位移（Root Motion）权威端解算与物理驱动器。
 * <p>
 * 遵循 Minecraft / Forge 移动权威模型，完全不含 {@code net.minecraft.client.**} 依赖：
 * <ul>
 *     <li>对于玩家实体：仅在本地控制端（{@code level.isClientSide() && player.isLocalPlayer()}）驱动
 *     {@code move(MoverType.SELF, delta)}，由原版移动包自然同步至服务端并避免拉回（rubber-banding）；
 *     物理服务端对激活了纵向根位移的玩家同步刷新 {@code fallDistance} 以消除误判摔落伤害。</li>
 *     <li>对于非玩家 {@link LivingEntity}（如拔刀剑女仆、Boss 或自定义精怪）：仅在逻辑服务端
 *     （{@code !level.isClientSide()}）权威驱动物理位移。</li>
 * </ul>
 * <p>
 * 1.20.1 侧 tick 钩子映射：玩家使用 {@link TickEvent.PlayerTickEvent}（{@code Phase.END}，等价于 1.21.1 的
 * {@code EntityTickEvent.Post}）；其他实体使用 {@link LivingEvent.LivingTickEvent}（原版在
 * {@code LivingEntity#tick()} 起始处触发，早于 {@code aiStep}/{@code travel}，因此纵向重力抑制只在
 * 当前 delta 上生效一次，不影响根位移本身的碰撞位移）。
 */
public class RootMotionApplier {
    /**
     * 单 tick 允许施加的最大根位移模长上限（方块），防止异常 VMD 数据导致区块加载卡死。
     */
    public static final double MAX_STEP_BLOCKS = 8.0D;

    private static final class SingletonHolder {
        private static final RootMotionApplier INSTANCE = new RootMotionApplier();
    }

    /**
     * 获取全局单例。
     *
     * @return {@link RootMotionApplier} 单例
     */
    public static RootMotionApplier getInstance() {
        return SingletonHolder.INSTANCE;
    }

    /**
     * 每个实体的根位移会话运行态（使用弱引用键，实体卸载后自动回收，无需持久化）。
     */
    protected static final class SessionState {
        @Nullable
        protected ResourceLocation comboId;
        @Nullable
        protected ResourceLocation trackKeyLoc;
        protected long actionTime = Long.MIN_VALUE;
        protected double visualOriginFrame = Double.NaN;
        protected double prevSampledFrame = Double.NaN;
        protected double lastSampledFrame = Double.NaN;
        // 当前片段已消费的未取模进度；与视觉绝对帧分开，避免丢失完整循环。
        protected double lastRawFrame = Double.NaN;
        protected long rawActionTime = Long.MIN_VALUE;
        protected float lockedYaw = 0.0F;
        protected long lastAppliedGameTime = Long.MIN_VALUE;
    }

    /**
     * 客户端实体会话表（仅在客户端主线程访问）。
     */
    protected final Map<LivingEntity, SessionState> clientSessions = new WeakHashMap<>();

    /**
     * 服务端实体会话表（仅在服务端主线程访问）。
     */
    protected final Map<LivingEntity, SessionState> serverSessions = new WeakHashMap<>();

    /**
     * 是否已注册至 {@link MinecraftForge#EVENT_BUS}（避免重复注册导致同 tick 双次施加）。
     */
    protected volatile boolean registered = false;

    /**
     * 构造驱动器实例。
     */
    protected RootMotionApplier() {
    }

    /**
     * 将本驱动器注册至 {@link MinecraftForge#EVENT_BUS}（幂等，可重复调用）。
     */
    public void register() {
        if (this.registered) {
            return;
        }
        this.registered = true;
        MinecraftForge.EVENT_BUS.register(this);
    }

    /**
     * 获取当前逻辑端对应的会话表。
     *
     * @param entity 目标实体
     * @return 当前线程所属逻辑端的会话映射
     */
    protected Map<LivingEntity, SessionState> getSessionMap(LivingEntity entity) {
        return entity.level().isClientSide() ? this.clientSessions : this.serverSessions;
    }

    /**
     * 按注册 ID 取 {@link ComboState}（1.20.1 的 {@code REGISTRY} 为 {@code Supplier<IForgeRegistry>}）。
     *
     * @param comboId 动作注册 ID
     * @return 动作定义；未注册时返回 {@code null}
     */
    @Nullable
    protected static ComboState getComboState(@Nullable ResourceLocation comboId) {
        if (comboId == null) {
            return null;
        }
        return ComboStateRegistry.REGISTRY.get().getValue(comboId);
    }

    /**
     * 判定新子状态是否与当前会话处于同一条连续推进的根位移轨迹上（容忍客户端 {@code +1 tick} 预测相位差）。
     */
    protected static boolean isContinuousSubState(
        SessionState session,
        ResourceLocation newTrackLoc,
        double initFrame,
        double maxStepFrames
    ) {
        if (!Objects.equals(session.trackKeyLoc, newTrackLoc)
            || Double.isNaN(session.lastSampledFrame)
            || Double.isNaN(session.visualOriginFrame)
            || initFrame <= session.visualOriginFrame + 1.0e-4D) {
            return false;
        }
        return Math.abs(initFrame - session.lastSampledFrame) <= maxStepFrames
            || (!Double.isNaN(session.prevSampledFrame)
            && Math.abs(initFrame - session.prevSampledFrame) <= maxStepFrames);
    }

    /**
     * 监听动作起始事件，重置该实体的根位移采样游标并记录初始水平朝向。
     */
    @SubscribeEvent
    public void onBladeMotion(BladeMotionEvent event) {
        LivingEntity entity = event.getEntity();
        ComboState combo = getComboState(event.getCombo());
        Map<LivingEntity, SessionState> sessions = this.getSessionMap(entity);
        if (combo == null || !combo.getRootMotion().hasActiveAxis()) {
            sessions.remove(entity);
            return;
        }
        RootMotionSettings settings = combo.getRootMotion();
        SessionState session = sessions.computeIfAbsent(entity, k -> new SessionState());
        double initFrame = settings.resolveStartFrame(combo.getStartFrame());
        ResourceLocation newTrackLoc = settings.motionLoc() != null ? settings.motionLoc() : combo.getMotionLoc();
        double maxStepFrames = Math.max(2.5D, 2.25D * 1.5D * Math.max(0.5D, combo.getSpeed()));
        boolean continuousSubState = isContinuousSubState(session, newTrackLoc, initFrame, maxStepFrames);
        double resolvedOrigin = settings.resolveVisualOriginFrame(
            continuousSubState ? session.visualOriginFrame : initFrame
        );
        // 若客户端本地 peekCurrentComboStateTicks 已提前 1 tick 推入该连续子状态，保持已推进的采样游标不回退，避免重复位移或回弹
        boolean alreadyAdvancedOnClient = entity.level().isClientSide()
            && Objects.equals(session.comboId, event.getCombo())
            && continuousSubState
            && session.lastSampledFrame >= initFrame - 1.0e-4D;
        session.comboId = event.getCombo();
        session.trackKeyLoc = newTrackLoc;
        session.actionTime = event.getActionTime();
        session.visualOriginFrame = resolvedOrigin;
        if (!alreadyAdvancedOnClient) {
            session.prevSampledFrame = continuousSubState
                ? Math.max(initFrame, Math.min(session.lastSampledFrame, initFrame + maxStepFrames))
                : initFrame;
            session.lastSampledFrame = session.prevSampledFrame;
            session.lastRawFrame = 0.0D;
            session.rawActionTime = event.getActionTime();
            session.lastAppliedGameTime = Long.MIN_VALUE;
        }
        if (!continuousSubState) {
            session.lockedYaw = entity.getYRot();
        }
    }

    /**
     * 查询指定客户端实体当前的视觉抵消基准帧（若会话不存在则返回 {@link Double#NaN}）。
     *
     * @param entity 目标客户端实体
     * @return 当前会话的 {@code visualOriginFrame}，或 {@link Double#NaN}
     */
    public double getClientVisualOriginFrame(LivingEntity entity) {
        SessionState session = this.clientSessions.get(entity);
        return session != null ? session.visualOriginFrame : Double.NaN;
    }

    /**
     * 查询客户端实体在最近一次物理 tick 中实际施加到 {@code [xo, x]} 的根位移帧窗口
     * {@code (visualOriginFrame, prevFrame, currFrame)}。
     * <p>
     * 供客户端 {@code VmdAnimation} 在渲染插值时精确抵消当前已合入实体世界坐标的位移，消除跨子状态与 tick 相位跳变。
     *
     * @param entity 目标客户端实体
     * @param dest   复用输出向量 {@code (visualOriginFrame, prevFrame, currFrame)}
     * @return 若存在有效会话则写入 {@code dest} 并返回 {@code true}，否则返回 {@code false}
     */
    public boolean getClientSampledFrameWindow(LivingEntity entity, Vector3d dest) {
        SessionState session = this.clientSessions.get(entity);
        if (session == null
            || Double.isNaN(session.visualOriginFrame)
            || Double.isNaN(session.prevSampledFrame)
            || Double.isNaN(session.lastSampledFrame)) {
            return false;
        }
        dest.set(session.visualOriginFrame, session.prevSampledFrame, session.lastSampledFrame);
        return true;
    }

    /**
     * 玩家 tick 后置钩子：在本地控制端（客户端）与服务端分别施加根位移。
     * <p>
     * 对应 1.21.1 的 {@code EntityTickEvent.Post}；此处只接管玩家，非玩家实体由
     * {@link #onLivingTick(LivingEvent.LivingTickEvent)} 处理，避免同 tick 双次消费。
     *
     * @param event 玩家 tick 事件
     */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player == null) {
            return;
        }
        this.applyForEntity(event.player);
    }

    /**
     * 非玩家活体实体 tick 钩子（原版在 {@code LivingEntity#tick()} 起始处触发）。
     *
     * @param event 活体 tick 事件
     */
    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity instanceof Player) {
            return;
        }
        this.applyForEntity(entity);
    }

    /**
     * 对单个实体执行根骨骼曲线差分采样并施加碰撞安全的物理位移。
     *
     * @param entity 目标实体
     */
    protected void applyForEntity(LivingEntity entity) {
        if (entity.isRemoved() || entity.isPassenger() || entity.isSleeping()) {
            return;
        }
        ItemStack stack = entity.getMainHandItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
            return;
        }
        ISlashBladeState state = stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (state == null) {
            return;
        }

        Map.Entry<Integer, ResourceLocation> currentEntry = state.peekCurrentComboStateTicks(entity);
        if (currentEntry == null) {
            return;
        }
        ResourceLocation comboId = currentEntry.getValue();
        if (ComboStateRegistry.NONE.getId().equals(comboId)) {
            this.getSessionMap(entity).remove(entity);
            return;
        }

        ComboState combo = getComboState(comboId);
        if (combo == null) {
            return;
        }
        RootMotionSettings settings = combo.getRootMotion();
        if (!settings.hasActiveAxis()) {
            return;
        }

        boolean isClient = entity.level().isClientSide();
        if (entity instanceof Player player) {
            if (!isClient) {
                if (settings.applyY() && settings.airborneZeroGravity()) {
                    player.fallDistance = 0.0F;
                }
                return;
            }
            if (!player.isLocalPlayer()) {
                return;
            }
        } else if (isClient) {
            return;
        }

        RootMotionTrack track = RootMotionManager.getInstance().getTrack(settings);
        if (track.isEmpty()) {
            return;
        }

        long gameTime = entity.level().getGameTime();
        long actionTime = state.getLastActionTime();
        int elapsedTicks = currentEntry.getKey();

        Map<LivingEntity, SessionState> sessions = this.getSessionMap(entity);
        SessionState session = sessions.computeIfAbsent(entity, k -> new SessionState());
        if (session.lastAppliedGameTime == gameTime
            && Objects.equals(session.comboId, comboId)) {
            // 同 tick 的时间戳校正也不能再次消费；rawActionTime 留待下一 tick 重基。
            session.actionTime = actionTime;
            return;
        }

        double startFrame = settings.resolveStartFrame(combo.getStartFrame());
        double endFrame = settings.resolveEndFrame(combo.getEndFrame());
        double clipSpanFrames = Math.abs(endFrame - startFrame);
        if (clipSpanFrames <= 1.0e-5D) {
            return;
        }

        if (!Objects.equals(session.comboId, comboId)
            || Double.isNaN(session.lastSampledFrame)
            || Double.isNaN(session.lastRawFrame)) {
            ResourceLocation newTrackLoc = settings.motionLoc() != null ? settings.motionLoc() : combo.getMotionLoc();
            double maxStepFrames = Math.max(2.5D, 2.25D * 1.5D * Math.max(0.5D, combo.getSpeed()));
            boolean continuousSubState = isContinuousSubState(session, newTrackLoc, startFrame, maxStepFrames);
            double resolvedOrigin = settings.resolveVisualOriginFrame(
                continuousSubState ? session.visualOriginFrame : startFrame
            );
            double prevTicks = Math.max(0.0D, elapsedTicks - 1) * (double) combo.getSpeed();
            double initSample = resolveSampleFrame(startFrame, clipSpanFrames, track.getMaxVmdFrame(), prevTicks, combo.getLoop());
            double bridgePrev = continuousSubState && !Double.isNaN(session.lastSampledFrame)
                ? session.lastSampledFrame
                : initSample;
            session.comboId = comboId;
            session.trackKeyLoc = newTrackLoc;
            session.actionTime = actionTime;
            session.visualOriginFrame = resolvedOrigin;
            if (!continuousSubState) {
                session.lockedYaw = entity.getYRot();
            }
            session.prevSampledFrame = bridgePrev;
            session.lastSampledFrame = bridgePrev;
            // tick 首次发现晚到会话仅从上一 tick 建立游标，不补偿整段历史。
            session.lastRawFrame = TimeValueHelper.getFramesFromTicks(prevTicks);
            session.rawActionTime = actionTime;
        } else if (session.rawActionTime != actionTime) {
            // 同片段 actionTime 校正：在新时间轴上定位上次消费时刻，而非从 0 重放。
            double unappliedTicks = session.lastAppliedGameTime == Long.MIN_VALUE
                ? 1.0D
                : Math.max(0.0D, (double) gameTime - session.lastAppliedGameTime);
            // 与 getElapsedTime 的客户端 +1 预测下限一致，时间戳晚到时也不重播已消费的短循环。
            double rebasedTicks = Math.max(isClient ? 1.0D : 0.0D, elapsedTicks - unappliedTicks) * (double) combo.getSpeed();
            session.lastRawFrame = TimeValueHelper.getFramesFromTicks(rebasedTicks);
            session.rawActionTime = actionTime;
            session.actionTime = actionTime;
        }

        double currAnimTicks = Math.max(0.0D, elapsedTicks) * (double) combo.getSpeed();
        double currRawFrame = TimeValueHelper.getFramesFromTicks(currAnimTicks);
        double targetFrame = resolveSampleFrame(startFrame, clipSpanFrames, track.getMaxVmdFrame(), currAnimTicks, combo.getLoop());
        double prevFrame = session.lastSampledFrame;
        // 时间回退只重基，不把旧圈数解释成待补偿的循环。
        double prevRawFrame = Math.min(session.lastRawFrame, currRawFrame);

        session.prevSampledFrame = prevFrame;
        session.lastSampledFrame = targetFrame;
        session.lastRawFrame = currRawFrame;
        session.lastAppliedGameTime = gameTime;

        // 实际 prevFrame → targetFrame 已含一次连续子状态桥接，不能再重复补差。
        Vec3 localDelta = track.sampleLocalBlockDelta(prevFrame, targetFrame, settings);
        if (combo.getLoop()) {
            double cycles = Math.floor(currRawFrame / clipSpanFrames) - Math.floor(prevRawFrame / clipSpanFrames);
            if (cycles > 0.0D) {
                double loopEnd = Math.min(startFrame + clipSpanFrames, track.getMaxVmdFrame());
                Vec3 cycleDelta = track.sampleLocalBlockDelta(startFrame, loopEnd, settings);
                localDelta = cycleDelta.scale(cycles).add(localDelta);
            }
        }

        if (localDelta.lengthSqr() <= 1.0e-10D) {
            if (settings.applyY() && settings.airborneZeroGravity() && !entity.onGround()) {
                suppressGravityStep(entity, 0.0D);
            }
            return;
        }

        float yawDeg = settings.lockInitialYaw() ? session.lockedYaw : entity.getYRot();
        Vec3 worldDelta = RootMotionTrack.rotateLocalToWorld(localDelta, yawDeg);
        worldDelta = clampMagnitude(worldDelta, MAX_STEP_BLOCKS);

        RootMotionEvent rmEvent = new RootMotionEvent(stack, state, entity, comboId, combo, elapsedTicks, worldDelta);
        MinecraftForge.EVENT_BUS.post(rmEvent);
        if (rmEvent.isCanceled()) {
            return;
        }
        Vec3 finalDelta = clampMagnitude(rmEvent.getWorldDelta(), MAX_STEP_BLOCKS);
        if (settings.backOffFromEdge()) {
            finalDelta = backOffFromEdge(entity, finalDelta);
        }
        if (finalDelta.lengthSqr() <= 1.0e-10D) {
            return;
        }

        boolean wasOnGround = entity.onGround();
        boolean wasVerticalCollision = entity.verticalCollision;
        boolean wasVerticalCollisionBelow = entity.verticalCollisionBelow;
        Vec3 posBefore = entity.position();

        entity.move(MoverType.SELF, finalDelta);

        if (finalDelta.y >= 0.0D && wasOnGround && finalDelta.y <= 1.0e-3D && hasGroundSupportBelow(entity)) {
            // Entity.move 在请求位移 y >= 0 时必将 onGround 与 verticalCollisionBelow 置为 false；
            // 平地推进或自动迈上台阶后脚下仍有支撑时，恢复着地状态与支撑方块，避免平地连招误进空战。
            Vec3 actualMove = entity.position().subtract(posBefore);
            entity.verticalCollision = wasVerticalCollision;
            entity.verticalCollisionBelow = wasVerticalCollisionBelow;
            entity.setOnGroundWithKnownMovement(true, actualMove);
        }
        if (settings.applyY()) {
            if (finalDelta.y > 1.0e-3D) {
                entity.setOnGround(false);
            }
            if (settings.airborneZeroGravity()) {
                suppressGravityStep(entity, finalDelta.y);
            }
        }
    }

    /**
     * 检测实体碰撞箱正下方紧贴处（{@code 1.0e-3} 方块薄层）是否存在物理支撑碰撞体。
     * 平地推进或踏上台阶时返回 {@code true}，水平冲出悬崖边缘悬空时返回 {@code false}。
     *
     * @param entity 目标实体
     * @return 若脚下紧贴处存在支撑碰撞体则返回 {@code true}
     */
    protected static boolean hasGroundSupportBelow(LivingEntity entity) {
        AABB box = entity.getBoundingBox();
        AABB probe = new AABB(box.minX, box.minY - 1.0e-3D, box.minZ, box.maxX, box.minY, box.maxZ);
        return !entity.level().noCollision(entity, probe);
    }

    /**
     * 对地面根位移向量执行边缘防掉落退避裁剪。
     * <p>
     * 算法与 1.20.1 原版 {@code Player#maybeBackOffFromEdge} 对齐：非飞行、纵向分量不大于 0，
     * 且实体着地或位于 {@code maxUpStep} 支撑高度内时，以 {@code 0.05} 方块为步长，
     * 分别及联合回缩 X、Z 分量，阻止根位移把平地连招中的实体推出超过 {@code maxUpStep}
     * 落差的悬崖边缘；不影响主动跳跃或向上位移，也不要求玩家按住潜行键。
     *
     * @param entity 正在执行根位移的实体
     * @param vec    待施加的世界空间位移向量
     * @return 裁剪后的位移向量
     */
    public static Vec3 backOffFromEdge(LivingEntity entity, Vec3 vec) {
        if (entity instanceof Player player && player.getAbilities().flying) {
            return vec;
        }
        float maxUpStep = entity.maxUpStep();
        if (!(vec.y > 0.0D) && isAboveGround(entity, maxUpStep)) {
            double dx = vec.x;
            double dz = vec.z;
            double step = 0.05D;
            double stepX = Math.signum(dx) * step;
            double stepZ = Math.signum(dz) * step;

            while (dx != 0.0D && canFallAtLeast(entity, dx, 0.0D, maxUpStep)) {
                if (Math.abs(dx) <= step) {
                    dx = 0.0D;
                    break;
                }
                dx -= stepX;
            }

            while (dz != 0.0D && canFallAtLeast(entity, 0.0D, dz, maxUpStep)) {
                if (Math.abs(dz) <= step) {
                    dz = 0.0D;
                    break;
                }
                dz -= stepZ;
            }

            while (dx != 0.0D && dz != 0.0D && canFallAtLeast(entity, dx, dz, maxUpStep)) {
                if (Math.abs(dx) <= step) {
                    dx = 0.0D;
                } else {
                    dx -= stepX;
                }
                if (Math.abs(dz) <= step) {
                    dz = 0.0D;
                } else {
                    dz -= stepZ;
                }
            }

            return new Vec3(dx, vec.y, dz);
        }
        return vec;
    }

    /**
     * 判断实体当前是否着地，或下落距离小于 {@code maxUpStep} 且脚下支撑高度内仍有碰撞体。
     *
     * @param entity    目标实体
     * @param maxUpStep 实体最大跨步高度
     * @return 若实体处于可视为受地面支撑的状态则返回 {@code true}
     */
    protected static boolean isAboveGround(LivingEntity entity, float maxUpStep) {
        return entity.onGround()
            || entity.fallDistance < maxUpStep && !canFallAtLeast(entity, 0.0D, 0.0D, maxUpStep - entity.fallDistance);
    }

    /**
     * 等价复刻 1.20.1 原版 {@code Player#canFallAtLeast}：将整个实体碰撞箱平移
     * {@code (dx, -distance, dz)}，检测新位置是否完全无碰撞体。
     * <p>
     * 使用整体碰撞箱而非仅脚底薄片，能正确识别位于脚底到 {@code maxUpStep} 高度内、
     * 可作为跨步目标的悬空碰撞体（如浮空台阶），避免把可踏上的位置误判为悬崖。
     *
     * @param entity   目标实体
     * @param dx       X 轴预判偏移
     * @param dz       Z 轴预判偏移
     * @param distance 整体向下预判的距离
     * @return 若平移后的碰撞箱完全无碰撞体（即会跌落至少 {@code distance}）则返回 {@code true}
     */
    protected static boolean canFallAtLeast(LivingEntity entity, double dx, double dz, float distance) {
        return entity.level().noCollision(entity, entity.getBoundingBox().move(dx, -(double) distance, dz));
    }

    /**
     * 按 {@code VmdAnimation} 完全一致的时间截断与循环语义解析当前采样帧号。
     *
     * @param startFrame     起始帧号
     * @param clipSpanFrames 动作区间总帧长
     * @param maxVmdFrame    VMD 文件最大帧号
     * @param animTicks      已缩放的动画 tick 进度
     * @param loop           是否循环播放
     * @return 当前应采样的 VMD 绝对帧号
     */
    public static double resolveSampleFrame(
        double startFrame,
        double clipSpanFrames,
        float maxVmdFrame,
        double animTicks,
        boolean loop
    ) {
        double framesFromTicks = TimeValueHelper.getFramesFromTicks(animTicks);
        if (loop && clipSpanFrames > 1.0e-5D) {
            framesFromTicks = framesFromTicks % clipSpanFrames;
        } else {
            framesFromTicks = Math.min(clipSpanFrames, framesFromTicks);
        }
        // 1.20.1 目标为 JDK 17，无 Math.clamp，改用 Mth.clamp 的双精度重载。
        double clampedOffset = Mth.clamp(framesFromTicks, 0.0D, (double) maxVmdFrame);
        return Math.min(maxVmdFrame, startFrame + clampedOffset);
    }

    /**
     * 抑制实体在纵向根位移接管期间的原版下坠累积速度并清零摔落距离。
     *
     * @param entity   目标实体
     * @param appliedY 本 tick 施加的纵向根位移量
     */
    protected static void suppressGravityStep(LivingEntity entity, double appliedY) {
        entity.fallDistance = 0.0F;
        Vec3 dm = entity.getDeltaMovement();
        if (dm.y < 0.0D && appliedY >= -1.0e-4D) {
            entity.setDeltaMovement(dm.x, 0.0D, dm.z);
        }
    }

    /**
     * 对三维位移向量的模长执行安全截断。
     *
     * @param vec    原始向量
     * @param maxLen 最大允许长度
     * @return 截断后的向量
     */
    protected static Vec3 clampMagnitude(Vec3 vec, double maxLen) {
        double lenSqr = vec.lengthSqr();
        if (!Double.isFinite(lenSqr)) {
            return Vec3.ZERO;
        }
        double maxSqr = maxLen * maxLen;
        if (lenSqr <= maxSqr) {
            return vec;
        }
        double factor = maxLen / Math.sqrt(lenSqr);
        return new Vec3(
            Mth.clamp(vec.x * factor, -maxLen, maxLen),
            Mth.clamp(vec.y * factor, -maxLen, maxLen),
            Mth.clamp(vec.z * factor, -maxLen, maxLen)
        );
    }
}
