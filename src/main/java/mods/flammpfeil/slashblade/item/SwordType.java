package mods.flammpfeil.slashblade.item;

import com.mojang.serialization.Codec;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * 刀种型。
 * <p>
 * 每个种型自带 {@link #checkFunction} 判定函数，{@link #from(ItemStack)} 遍历全部注册值求值，
 * 最后合并刀状态上的声明式默认种型（{@link ISlashBladeState#getDefaultSwordTypes()}）。
 * <p>
 * 1.20.1 无 NeoForge 的 {@code IExtensibleEnum} 扩展机制，此处为普通 enum；Forge 的
 * {@code IExtensibleEnum} 需要额外的注册回调与注册表，收益不足以抵消接入风险，故不实现。
 */
public enum SwordType {
    NONE((state, item) -> false),
    EDGEFRAGMENT((state, item) -> state.isEmpty()),
    BROKEN((state, item) -> !isUnbreakable(item) && state.map(ISlashBladeState::isBroken).orElse(false)),
    ENCHANTED((state, item) -> item.isEnchanted() && !state.map(ISlashBladeState::isSealed).orElse(false)),
    BEWITCHED((state, item) -> state
            .map(s -> !s.isSealed() && item.isEnchanted() && (item.hasCustomHoverName() || s.isDefaultBewitched()))
            .orElse(false)),
    FIERCEREDGE((state, item) -> state.map(s -> s.getKillCount() >= 1000).orElse(false)),
    NOSCABBARD((state, item) -> state.isEmpty()),
    SEALED((state, item) -> state.map(ISlashBladeState::isSealed).orElse(false)),
    UNBREAKABLE((state, item) -> false),
    SOULEATER((state, item) -> state.map(s -> s.getProudSoulCount() >= 10000).orElse(false)),
    ;

    /** 种型判定函数：入参为（刀状态（可能缺失）、物品栈），返回是否命中该种型 */
    public final BiFunction<Optional<ISlashBladeState>, ItemStack, Boolean> checkFunction;

    SwordType(BiFunction<Optional<ISlashBladeState>, ItemStack, Boolean> checkFunction) {
        this.checkFunction = checkFunction;
    }

    public static final Codec<SwordType> CODEC = Codec.STRING.xmap(string -> SwordType.valueOf(string.toUpperCase()),
            instance -> instance.name().toLowerCase());

    /**
     * 安全解析种型名（大小写不敏感）。
     *
     * @param name 枚举名（存档中保存的形式）
     * @return 对应种型；无法解析时返回 {@code null}
     */
    @Nullable
    public static SwordType byName(@Nullable String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        try {
            return SwordType.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static EnumSet<SwordType> from(ItemStack itemStackIn) {
        EnumSet<SwordType> types = EnumSet.noneOf(SwordType.class);

        Optional<ISlashBladeState> state = itemStackIn.getCapability(CapabilitySlashBlade.BLADESTATE).resolve();

        for (SwordType type : SwordType.values()) {
            if (Boolean.TRUE.equals(type.checkFunction.apply(state, itemStackIn))) {
                types.add(type);
            }
        }

        // 声明式默认种型（刀定义里的 sword_type），BROKEN / SEALED 等为永久种型。
        // 1.20.1 的 ItemSlashBlade 尚无 getSwordType(...) 扩展钩子，此处直接合并，未知名忽略。
        state.map(ISlashBladeState::getDefaultSwordTypes).orElse(java.util.List.of()).forEach(name -> {
            SwordType type = byName(name);
            if (type != null) {
                types.add(type);
            }
        });

        return types;
    }

    private static boolean isUnbreakable(ItemStack itemStackIn) {
        return itemStackIn.getTag() != null && itemStackIn.getTag().getBoolean("Unbreakable");
    }
}
