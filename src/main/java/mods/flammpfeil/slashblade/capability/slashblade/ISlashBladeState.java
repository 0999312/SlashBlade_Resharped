package mods.flammpfeil.slashblade.capability.slashblade;

import com.google.common.collect.ImmutableRangeMap;
import com.google.common.collect.Range;
import com.google.common.collect.RangeMap;
import mods.flammpfeil.slashblade.client.renderer.CarryType;
import mods.flammpfeil.slashblade.event.BladeMotionEvent;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.item.SwordType;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.SlashArtsRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import mods.flammpfeil.slashblade.util.AdvancementHelper;
import mods.flammpfeil.slashblade.util.EnumSetConverter;
import mods.flammpfeil.slashblade.util.NBTHelper;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.INBTSerializable;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.awt.*;
import java.util.List;
import java.util.*;

public interface ISlashBladeState extends INBTSerializable<CompoundTag> {

    @Override
    default CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        // action state
        tag.putLong("lastActionTime", this.getLastActionTime());
        tag.putInt("TargetEntity", this.getTargetEntityId());
        tag.putBoolean("_onClick", this.onClick());
        tag.putFloat("fallDecreaseRate", this.getFallDecreaseRate());
        tag.putFloat("AttackAmplifier", this.getAttackAmplifier());
        tag.putString("currentCombo", this.getComboSeq().toString());
        // 不毁刀（UNBREAKABLE / maxDamage<=0 / 负耐久）以 Damage=-1 + maxDamage=0 的哨兵写回，
        // 反序列化时原样还原，不再归一化为 0 或正数。
        boolean indestructible = this.isIndestructible();
        tag.putInt("Damage", indestructible ? -1 : this.getDamage());
        tag.putInt("maxDamage", indestructible ? 0 : this.getMaxDamage());
        tag.putInt("proudSoul", this.getProudSoulCount());
        tag.putBoolean("isBroken", this.isBroken());

        // passive state
        tag.putBoolean("isSealed", this.isSealed());

        tag.putFloat("baseAttackModifier", this.getBaseAttackModifier());

        tag.putInt("killCount", this.getKillCount());
        tag.putInt("RepairCounter", this.getRefine());

        // performance setting

        tag.putString("SpecialAttackType",
                Objects.requireNonNull(Optional.ofNullable(this.getSlashArtsKey()).orElse(SlashArtsRegistry.JUDGEMENT_CUT.getId())).toString());
        tag.putBoolean("isDefaultBewitched", this.isDefaultBewitched());
        tag.putBoolean("destructable", this.isDestructable());
        ListTag defaultSwordTypes = new ListTag();
        if (this.getDefaultSwordTypes() != null) {
            this.getDefaultSwordTypes().forEach(name -> defaultSwordTypes.add(StringTag.valueOf(name)));
        }
        tag.put("defaultSwordTypes", defaultSwordTypes);
        tag.putString("translationKey", this.getTranslationKey());

        // render info
        tag.putByte("StandbyRenderType", (byte) this.getCarryType().ordinal());
        tag.putInt("SummonedSwordColor", this.getColorCode());
        tag.putBoolean("SummonedSwordColorInverse", this.isEffectColorInverse());
        tag.put("adjustXYZ", NBTHelper.newDoubleNBTList(this.getAdjust()));
        tag.put("firstPersonOffsetXYZ", NBTHelper.newDoubleNBTList(this.getFirstPersonOffset()));

        this.getTexture().ifPresent(loc -> tag.putString("TextureName", loc.toString()));
        this.getModel().ifPresent(loc -> tag.putString("ModelName", loc.toString()));

        tag.putString("ComboRoot",
                Objects.requireNonNull(Optional.ofNullable(this.getComboRoot()).orElse(ComboStateRegistry.STANDBY.getId())).toString());

        if (this.getSpecialEffects() != null && !this.getSpecialEffects().isEmpty()) {
            ListTag seList = new ListTag();
            this.getSpecialEffects().forEach(se -> seList.add(StringTag.valueOf(se.toString())));
            tag.put("SpecialEffects", seList);
        }

        return tag;
    }

    @Override
    default void deserializeNBT(CompoundTag tag) {
        if (tag == null) {
            return;
        }
        this.setNonEmpty();
        // action state
        this.setLastActionTime(tag.getLong("lastActionTime"));
        this.setTargetEntityId(tag.getInt("TargetEntity"));
        this.setOnClick(tag.getBoolean("_onClick"));
        this.setFallDecreaseRate(tag.getFloat("fallDecreaseRate"));
        this.setAttackAmplifier(tag.getFloat("AttackAmplifier"));
        this.setComboSeq(ResourceLocation.tryParse(tag.getString("currentCombo")));
        this.setDamage(tag.getInt("Damage"));
        this.setMaxDamage(tag.getInt("maxDamage"));
        this.setProudSoulCount(tag.getInt("proudSoul"));
        this.setBroken(tag.getBoolean("isBroken"));

        // passive state
        this.setSealed(tag.getBoolean("isSealed"));

        this.setBaseAttackModifier(tag.getFloat("baseAttackModifier"));

        this.setKillCount(tag.getInt("killCount"));
        this.setRefine(tag.getInt("RepairCounter"));

        // performance setting

        this.setSlashArtsKey(ResourceLocation.tryParse(tag.getString("SpecialAttackType")));
        this.setDefaultBewitched(tag.getBoolean("isDefaultBewitched"));
        this.setDestructable(tag.getBoolean("destructable"));
        if (tag.contains("defaultSwordTypes", 9)) {
            ListTag defaultSwordTypes = tag.getList("defaultSwordTypes", 8);
            List<String> names = new ArrayList<>();
            for (int i = 0; i < defaultSwordTypes.size(); i++) {
                String name = defaultSwordTypes.getString(i);
                if (!name.isEmpty()) {
                    names.add(name);
                }
            }
            this.setDefaultSwordTypes(names);
        }

        this.setTranslationKey(tag.getString("translationKey"));

        // render info
        this.setCarryType(
                EnumSetConverter.fromOrdinal(CarryType.values(), tag.getByte("StandbyRenderType"), CarryType.PSO2));
        this.setColorCode(tag.getInt("SummonedSwordColor"));
        this.setEffectColorInverse(tag.getBoolean("SummonedSwordColorInverse"));
        this.setAdjust(NBTHelper.getVector3d(tag, "adjustXYZ"));
        if (tag.contains("firstPersonOffsetXYZ")) {
            this.setFirstPersonOffset(NBTHelper.getVector3d(tag, "firstPersonOffsetXYZ"));
        }

        if (tag.contains("TextureName")) {
            this.setTexture(new ResourceLocation(tag.getString("TextureName")));
        } else {
            this.setTexture(null);
        }

        if (tag.contains("ModelName")) {
            this.setModel(new ResourceLocation(tag.getString("ModelName")));
        } else {
            this.setModel(null);
        }

        this.setComboRoot(ResourceLocation.tryParse(tag.getString("ComboRoot")));
        if (tag.contains("SpecialEffects")) {
            ListTag list = tag.getList("SpecialEffects", 8);
            this.setSpecialEffects(list);
        }
    }

    long getLastActionTime();

    void setLastActionTime(long lastActionTime);

    default long getElapsedTime(LivingEntity user) {
        long ticks = (Math.max(0, user.level().getGameTime() - this.getLastActionTime()));

        if (user.level().isClientSide()) {
            ticks = Math.max(0, ticks + 1);
        }

        return ticks;
    }

    boolean onClick();

    void setOnClick(boolean onClick);

    float getFallDecreaseRate();

    void setFallDecreaseRate(float fallDecreaseRate);

    float getAttackAmplifier();

    void setAttackAmplifier(float attackAmplifier);

    ResourceLocation getComboSeq();

    void setComboSeq(ResourceLocation comboSeq);

    boolean isBroken();

    void setBroken(boolean broken);

    boolean isSealed();

    void setSealed(boolean sealed);

    float getBaseAttackModifier();

    void setBaseAttackModifier(float baseAttackModifier);

    int getProudSoulCount();

    void setProudSoulCount(int psCount);

    int getKillCount();

    void setKillCount(int killCount);

    int getRefine();

    void setRefine(int refine);

    @Nonnull
    default SlashArts getSlashArts() {
        ResourceLocation key = getSlashArtsKey();
        SlashArts result = null;
        if (key != null) {
            result = SlashArtsRegistry.REGISTRY.get().containsKey(key) ? SlashArtsRegistry.REGISTRY.get().getValue(key)
                    : SlashArtsRegistry.JUDGEMENT_CUT.get();
        }

        if (key == SlashArtsRegistry.NONE.getId()) {
            result = null;
        }

        return result != null ? result : SlashArtsRegistry.JUDGEMENT_CUT.get();
    }

    void setSlashArtsKey(ResourceLocation slashArts);

    ResourceLocation getSlashArtsKey();

    boolean isDefaultBewitched();

    void setDefaultBewitched(boolean defaultBewitched);

    /**
     * 该刀被击碎（耐久耗尽）时是否销毁物品。
     *
     * @return {@code true} 表示断刀即消失
     */
    boolean isDestructable();

    void setDestructable(boolean destructable);

    /**
     * 声明式默认剑种（由刀定义 {@code sword_type} 写入，BROKEN / SEALED 等为永久种型）。
     * <p>
     * 1.20.1 以 {@link SwordType} 枚举名保存，反序列化与合并时做安全解析，未知名忽略。
     *
     * @return 枚举名列表，默认空列表
     */
    List<String> getDefaultSwordTypes();

    void setDefaultSwordTypes(List<String> defaultSwordTypes);

    @Nonnull
    String getTranslationKey();

    void setTranslationKey(String translationKey);

    @Nonnull
    CarryType getCarryType();

    void setCarryType(CarryType carryType);

    @Nonnull
    Color getEffectColor();

    void setEffectColor(Color effectColor);

    boolean isEffectColorInverse();

    void setEffectColorInverse(boolean effectColorInverse);

    default void setColorCode(int colorCode) {
        setEffectColor(new Color(colorCode));
    }

    default int getColorCode() {
        return getEffectColor().getRGB();
    }

    @Nonnull
    Vec3 getAdjust();

    void setAdjust(Vec3 adjust);

    /**
     * 第一人称手持时刀模型的整体偏移。
     *
     * @return 偏移向量，默认 {@link Vec3#ZERO}
     */
    @Nonnull
    default Vec3 getFirstPersonOffset() {
        return Vec3.ZERO;
    }

    default void setFirstPersonOffset(Vec3 firstPersonOffset) {
    }

    /**
     * 是否为不可毁刀（不消耗耐久）。
     * <p>
     * 状态层判定：最大耐久 {@code <= 0}，或伤害值为负数（旧存档负耐久哨兵）。
     * 物品层的 {@code Unbreakable} 标签判定见 {@link CapabilitySlashBlade#isIndestructible(net.minecraft.world.item.ItemStack)}。
     *
     * @return {@code true} 表示不可毁
     */
    default boolean isIndestructible() {
        return this.getMaxDamage() <= 0 || this.getDamage() < 0;
    }

    @Nonnull
    Optional<ResourceLocation> getTexture();

    void setTexture(ResourceLocation texture);

    @Nonnull
    Optional<ResourceLocation> getModel();

    void setModel(ResourceLocation model);

    int getTargetEntityId();

    void setTargetEntityId(int id);

    /**
     * @deprecated 时间线动作游标已迁移至实体 {@code persistentData}
     *             （见 {@link ComboState#LAST_PROCESSED_TICK_KEY}），此处仅为 API 兼容保留。
     */
    @Deprecated
    long getLastProcessedComboTick();

    /**
     * @deprecated 时间线动作游标已迁移至实体 {@code persistentData}
     *             （见 {@link ComboState#LAST_PROCESSED_TICK_KEY}），此处仅为 API 兼容保留。
     */
    @Deprecated
    void setLastProcessedComboTick(long tick);

    @Nullable
    default Entity getTargetEntity(Level world) {
        int id = getTargetEntityId();
        if (id < 0) {
            return null;
        }
        Entity entity = world.getEntity(id);
        // issue #213: 实体 id 会随存档重登失效或被复用, 失效目标一律视为无锁定
        if (entity == null || entity.isRemoved() || !entity.isAlive()) {
            return null;
        }
        return entity;
    }

    default void setTargetEntityId(Entity target) {
        if (target != null) {
            this.setTargetEntityId(target.getId());
        } else {
            this.setTargetEntityId(-1);
        }
    }

    default int getFullChargeTicks(LivingEntity user) {
        return SlashArts.ChargeTicks;
    }

    default boolean isCharged(LivingEntity user) {
        if (!(SwordType.from(user.getMainHandItem()).contains(SwordType.ENCHANTED))) {
            return false;
        }
        if (this.isBroken() || this.isSealed()) {
            return false;
        }
        int elapsed = user.getTicksUsingItem();
        return getFullChargeTicks(user) < elapsed;
    }

    default ResourceLocation progressCombo(LivingEntity user, boolean isVirtual) {
        ResourceLocation currentloc = resolvCurrentComboState(user);
        ComboState current = ComboStateRegistry.REGISTRY.get().getValue(currentloc);

        if (current == null) {
            return ComboStateRegistry.NONE.getId();
        }
        
        var event = new SlashBladeEvent.NextComboEvent(user.getMainHandItem(), this, user, current.getNext(user));
        MinecraftForge.EVENT_BUS.post(event);
        ResourceLocation next = event.getNextCombo();
        if (!next.equals(ComboStateRegistry.NONE.getId()) && next.equals(currentloc)) {
            return ComboStateRegistry.NONE.getId();
        }

        ComboState comboRoot = ComboStateRegistry.REGISTRY.get().getValue(getComboRoot());
        ResourceLocation rootNext = null;
        if (comboRoot != null) {
            rootNext = comboRoot.getNext(user);
        }
        ComboState nextCS = ComboStateRegistry.REGISTRY.get().getValue(next);
        ComboState rootNextCS = ComboStateRegistry.REGISTRY.get().getValue(rootNext);
        ResourceLocation resolved = null;
        if (rootNextCS != null) {
            if (nextCS != null) {
                resolved = nextCS.getPriority() <= rootNextCS.getPriority() ? next : rootNext;
            }
        }

        if (!isVirtual) {
            this.updateComboSeq(user, resolved);
        }

        return resolved;
    }

    default ResourceLocation progressCombo(LivingEntity user) {
        return progressCombo(user, false);
    }

    /**
     * 判断当前刀或当前连招状态是否启用原生左键连招脉冲通道。
     *
     * @param user 持刀实体
     * @return {@code true} 表示启用原生左键连招通道
     */
    default boolean acceptsLeftClickCombo(LivingEntity user) {
        if (this.isBroken() || this.isSealed()) {
            return false;
        }
        ComboState comboRoot = ComboStateRegistry.REGISTRY.get().getValue(this.getComboRoot());
        if (comboRoot != null && comboRoot.isLeftClickCombo()) {
            return true;
        }
        ComboState current = ComboStateRegistry.REGISTRY.get().getValue(this.resolvCurrentComboState(user));
        return current != null && current.isLeftClickCombo();
    }

    default ResourceLocation doChargeAction(LivingEntity user, int elapsed) {
        if (elapsed <= 2) {
            return ComboStateRegistry.NONE.getId();
        }

        if (this.isBroken() || this.isSealed()) {
            return ComboStateRegistry.NONE.getId();
        }

        Map.Entry<Integer, ResourceLocation> currentloc = resolvCurrentComboStateTicks(user);

        ComboState current = ComboStateRegistry.REGISTRY.get().getValue(currentloc.getValue());
        if (current == null) {
            return ComboStateRegistry.NONE.getId();
        }

        // Uninterrupted
        if (currentloc.getValue() != ComboStateRegistry.NONE.getId() && current.getNext(user) == currentloc.getValue()) {
            return ComboStateRegistry.NONE.getId();
        }

        int fullChargeTicks = getFullChargeTicks(user);
        int justReceptionSpan = SlashArts.getJustReceptionSpan(user);
        int justChargePeriod = fullChargeTicks + justReceptionSpan;

        RangeMap<Integer, SlashArts.ArtsType> charge_accept = ImmutableRangeMap.<Integer, SlashArts.ArtsType>builder()
                .put(Range.lessThan(fullChargeTicks), SlashArts.ArtsType.Fail)
                .put(Range.closedOpen(fullChargeTicks, justChargePeriod), SlashArts.ArtsType.Jackpot)
                .put(Range.atLeast(justChargePeriod), SlashArts.ArtsType.Success).build();

        SlashArts.ArtsType type = charge_accept.get(elapsed);

        if (type != SlashArts.ArtsType.Jackpot) {
            // quick charge
            SlashArts.ArtsType result = current.releaseAction(user, currentloc.getKey());

            if (result != SlashArts.ArtsType.Fail) {
                type = result;
            }
        }

        ResourceLocation csloc = null;
        if (type != null) {
            csloc = this.getSlashArts().doArts(type, user);
        }

        SlashBladeEvent.PerformSlashArtEvent event = new SlashBladeEvent.PerformSlashArtEvent(user, elapsed, this, csloc,
                type);
        MinecraftForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return ComboStateRegistry.NONE.getId();
        }

        csloc = event.getComboState();
        ComboState cs = ComboStateRegistry.REGISTRY.get().getValue(csloc);

        if (csloc != ComboStateRegistry.NONE.getId() && !currentloc.getValue().equals(csloc)) {

            if (cs != null && current.getPriority() > cs.getPriority()) {
                if (type == SlashArts.ArtsType.Jackpot) {
                    AdvancementHelper.grantedIf(Enchantments.SOUL_SPEED, user);
                }
                this.updateComboSeq(user, csloc);
            }
        }
        return csloc;
    }

    default void updateComboSeq(LivingEntity entity, ResourceLocation loc) {
        if (!applyComboSeq(entity, loc, entity.level().getGameTime())) {
            return;
        }
        ComboState cs = ComboStateRegistry.REGISTRY.get().getValue(this.getComboSeq());
        if (cs != null) {
            cs.clickAction(entity);
        }
    }

    /**
     * 以当前 {@code lastActionTime} 为动作起始时间，仅同步连招序列而不重置时间线游标之外的点击动作。
     *
     * @param entity 持刀实体
     * @param loc    目标连招 ID
     */
    default void synchronizeComboSeq(LivingEntity entity, ResourceLocation loc) {
        applyComboSeq(entity, loc, this.getLastActionTime());
    }

    default ResourceLocation resolvCurrentComboState(LivingEntity user) {
        if (!(user.getMainHandItem().getItem() instanceof ItemSlashBlade)) {
            return ComboStateRegistry.NONE.getId();
        }
        return resolvCurrentComboStateTicks(user).getValue();
    }

    /**
     * 只读地推演当前连招序列推进后的结果（不修改状态、不重置时间线游标）。
     *
     * @param user 持刀实体
     * @return tick 与连招 ID 的组合
     */
    default Map.Entry<Integer, ResourceLocation> peekCurrentComboStateTicks(LivingEntity user) {
        return resolveCurrentComboStateTicks(user, false);
    }

    default Map.Entry<Integer, ResourceLocation> resolvCurrentComboStateTicks(LivingEntity user) {
        return resolveCurrentComboStateTicks(user, true);
    }

    private Map.Entry<Integer, ResourceLocation> resolveCurrentComboStateTicks(LivingEntity user, boolean updateState) {
        ResourceLocation current = ComboStateRegistry.REGISTRY.get().containsKey(getComboSeq()) ? getComboSeq()
                : ComboStateRegistry.NONE.getId();
        ComboState currentCS = ComboStateRegistry.REGISTRY.get().getValue(current) != null
                ? ComboStateRegistry.REGISTRY.get().getValue(current)
                : ComboStateRegistry.NONE.get();
        int time = (int) TimeValueHelper.getMSecFromTicks(getElapsedTime(user));

        if (currentCS != null) {
            while (!current.equals(ComboStateRegistry.NONE.getId()) && currentCS.getTimeoutMS() < time) {
                time -= currentCS.getTimeoutMS();

                if (updateState) {
                    var event = new SlashBladeEvent.NextOfTimeOutComboEvent(user.getMainHandItem(), this, user, currentCS.getNextOfTimeout(user));
                    MinecraftForge.EVENT_BUS.post(event);
                    current = event.getNextCombo();
                    this.updateComboSeq(user, current);
                } else {
                    current = currentCS.getNextOfTimeout(user);
                }
                currentCS = ComboStateRegistry.REGISTRY.get().getValue(current);
                if (currentCS == null) {
                    current = ComboStateRegistry.NONE.getId();
                    currentCS = ComboStateRegistry.NONE.get();
                }
            }
        }

        int ticks = (int) TimeValueHelper.getTicksFromMSec(time);
        return new AbstractMap.SimpleImmutableEntry<>(ticks, current);
    }

    /**
     * 应用连招序列切换：发布 {@link BladeMotionEvent}，写入连招与动作起始时间，
     * 并清除实体上的时间线游标以让新动作的时间线从头播放。
     * <p>
     * 两侧都会执行：1.20.1 的玩家位置由客户端权威上报，若只在服务端执行点击动作，
     * 抬升/上挑等自带位移的招式会被客户端移动包立刻拉回（表现为「不跳起」）。
     * 服务端仍通过 {@code MotionBroadcastMessage} 把定案结果广播回客户端，
     * 客户端本地预测只影响手感，异常状态会被广播覆盖。
     *
     * @param entity     持刀实体
     * @param loc        目标连招 ID，{@code null} 表示不切换
     * @param actionTime 新的动作起始时间
     * @return 是否实际发生了切换
     */
    private boolean applyComboSeq(LivingEntity entity, @Nullable ResourceLocation loc, long actionTime) {
        if (loc == null) {
            return false;
        }
        BladeMotionEvent event = new BladeMotionEvent(entity, loc, actionTime);
        MinecraftForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return false;
        }
        this.setComboSeq(event.getCombo());
        this.setLastActionTime(event.getActionTime());
        entity.getPersistentData().remove(ComboState.LAST_PROCESSED_TICK_KEY);
        return true;
    }

    ResourceLocation getComboRoot();

    void setComboRoot(ResourceLocation resourceLocation);

    int getDamage();

    void setDamage(int damage);

    int getMaxDamage();

    void setMaxDamage(int damage);

    Collection<ResourceLocation> getSpecialEffects();

    /**
     * 从 NBT 字符串列表回填特殊效果。
     * <p>
     * 未注册或格式非法的 {@link ResourceLocation} 一律被过滤掉，不再抛异常。
     *
     * @param list NBT 字符串列表
     * @return 实际生效的特殊效果列表；列表为 {@code null} 时返回 {@link Optional#empty()}
     */
    Optional<List<ResourceLocation>> setSpecialEffects(ListTag list);

    boolean addSpecialEffect(ResourceLocation se);

    boolean removeSpecialEffect(ResourceLocation se);

    boolean hasSpecialEffect(ResourceLocation se);

    boolean isEmpty();

    void setNonEmpty();
}