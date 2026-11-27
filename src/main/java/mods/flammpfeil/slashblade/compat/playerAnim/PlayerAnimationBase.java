package mods.flammpfeil.slashblade.compat.playerAnim;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import mods.flammpfeil.slashblade.registry.combo.motion.RootMotionSettings;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;

/**
 * playeranimator {@link IAnimation} 的抽象基类，与具体动画来源（MMD、其他骨骼动画）解耦。
 * <p>
 * 承接与动画格式无关的通用状态机：播放/停止/计 tick、起止区间与循环、采样结果缓存、
 * 四肢混合开关、克隆模板。具体骨骼采样（{@link #get3DTransform(String, dev.kosmx.playerAnim.api.TransformType, float, dev.kosmx.playerAnim.core.util.Vec3f)}）
 * 与每帧动画更新（{@link #updateAnimation(float)}）由子类实现。
 */
public abstract class PlayerAnimationBase implements IAnimation {
    protected final ResourceLocation loc;
    protected final double start;
    protected final double end;
    protected final double span;
    protected double speed = 1;
    protected boolean loop;
    protected boolean blendArms = false;
    protected boolean blendLegs = true;
    protected boolean blendTorso = false;
    protected boolean blendHead = true;
    
    /**
     * 当前玩家动画实例关联的实时根骨骼位移渲染抵消配置（默认 {@link RootMotionSettings#DISABLED}）。
     */
    protected RootMotionSettings rootMotionSettings = RootMotionSettings.DISABLED;
    
    /**
     * 当前玩家动画实例持久持有的视觉抵消基准帧（即使 {@code ComboState} 提前进入 {@code NONE} 清理会话仍保持不跳变）。
     */
    protected double latchedVisualOriginFrame = Double.NaN;
    
    /**
     * 当前播放此动画实例的实体弱引用（用于渲染插值时查询本 tick 已施加的权威根位移窗口）。
     */
    @Nullable
    protected WeakReference<LivingEntity> ownerEntityRef = null;
    
    protected double currentTick;
    protected double lastCachedTick = -1;
    protected float lastCachedPartial = -1.0f;
    protected boolean isRunning = true;
    
    protected PlayerAnimationBase(ResourceLocation loc, double start, double end, boolean loop) {
        this.loc = loc;
        this.start = start;
        this.end = end;
        this.span = TimeValueHelper.getTicksFromFrames((float) Math.abs(end - start));
        this.loop = loop;
        
        this.currentTick = 0;
    }
    
    @Override
    public void tick() {
        if (this.isRunning) {
            this.currentTick += this.speed;
            
            if (this.span <= this.currentTick) {
                if (this.loop) {
                    this.currentTick -= this.span;
                } else {
                    this.stop();
                }
            }
        }
    }
    
    public void play() {
        this.play(0.0D);
    }
    
    public void play(int ticks) {
        this.play((double) ticks);
    }
    
    /**
     * 以指定动画 tick 进度启动播放。
     *
     * @param animTicks 初始动画 tick（允许非整数倍速偏移）
     */
    public void play(double animTicks) {
        this.currentTick = Math.max(0.0D, animTicks);
        this.lastCachedTick = -1.0D;
        this.lastCachedPartial = -1.0F;
        this.isRunning = true;
    }
    
    public void stop() {
        this.isRunning = false;
    }
    
    @Override
    public boolean isActive() {
        return this.isRunning;
    }
    
    public PlayerAnimationBase setBlendArms(boolean blend) {
        this.blendArms = blend;
        return this;
    }
    
    public PlayerAnimationBase setBlendLegs(boolean blend) {
        this.blendLegs = blend;
        return this;
    }
    
    /**
     * 设置是否叠加原版躯干旋转（默认为 {@code false}，隔离原版潜行俯身与左键挥刀扭腰污染）。
     *
     * @param blend 是否混合原版躯干旋转
     * @return 动画实例自身
     */
    public PlayerAnimationBase setBlendTorso(boolean blend) {
        this.blendTorso = blend;
        return this;
    }
    
    /**
     * 设置是否叠加原版头部视角旋转（默认为 {@code true}）。
     *
     * @param blend 是否混合原版头部旋转
     * @return 动画实例自身
     */
    public PlayerAnimationBase setBlendHead(boolean blend) {
        this.blendHead = blend;
        return this;
    }
    
    /**
     * 绑定当前播放该动画的实体实例（内部弱引用持有）。
     *
     * @param owner 目标实体
     * @return 动画实例自身
     */
    public PlayerAnimationBase bindEntity(@Nullable LivingEntity owner) {
        this.ownerEntityRef = owner != null ? new WeakReference<>(owner) : null;
        return this;
    }
    
    /**
     * 获取当前绑定的播放实体（若已被回收或未绑定则返回 {@code null}）。
     *
     * @return 绑定的实体实例，或 {@code null}
     */
    @Nullable
    public LivingEntity getBoundEntity() {
        return this.ownerEntityRef != null ? this.ownerEntityRef.get() : null;
    }
    
    public PlayerAnimationBase setSpeed(double speed) {
        this.speed = speed;
        return this;
    }
    
    /**
     * 配置当前玩家动画实例的实时根骨骼位移渲染抵消策略。
     *
     * @param rootMotion 根骨骼位移配置
     * @return 动画实例自身
     */
    public PlayerAnimationBase configureRootMotion(@Nullable RootMotionSettings rootMotion) {
        this.rootMotionSettings = rootMotion != null ? rootMotion : RootMotionSettings.DISABLED;
        if (this.rootMotionSettings.visualOriginFrame() >= 0.0D) {
            this.latchedVisualOriginFrame = this.rootMotionSettings.visualOriginFrame();
        }
        return this;
    }
    
    /**
     * 锁定当前动画实例在整个剩余生命周期（含收招尾帧）使用的根骨骼视觉抵消基准帧。
     *
     * @param originFrame 整段动作的起始基准帧
     * @return 动画实例自身
     */
    public PlayerAnimationBase latchVisualOriginFrame(double originFrame) {
        this.latchedVisualOriginFrame = originFrame;
        return this;
    }
    
    public PlayerAnimationBase getClone() {
        PlayerAnimationBase tmp = this.createClone();
        tmp.setBlendArms(this.blendArms);
        tmp.setBlendLegs(this.blendLegs);
        tmp.setBlendTorso(this.blendTorso);
        tmp.setBlendHead(this.blendHead);
        tmp.setSpeed(this.speed);
        tmp.configureRootMotion(this.rootMotionSettings);
        tmp.latchedVisualOriginFrame = this.latchedVisualOriginFrame;
        tmp.bindEntity(this.getBoundEntity());
        return tmp;
    }
    
    protected abstract PlayerAnimationBase createClone();
    
    @Override
    public void setupAnim(float tickDelta) {
        if (this.currentTick == this.lastCachedTick
            && Float.floatToIntBits(tickDelta) == Float.floatToIntBits(this.lastCachedPartial)) {
            return;
        }
        this.lastCachedTick = this.currentTick;
        this.lastCachedPartial = tickDelta;
        
        this.updateAnimation((float) (tickDelta * this.speed));
    }
    
    protected abstract void updateAnimation(float tickDelta);
}
