package mods.flammpfeil.slashblade.registry.slashblade;

import com.google.common.collect.Lists;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mods.flammpfeil.slashblade.item.SwordType;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.SlashArtsRegistry;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class PropertiesDefinition {
    public static final Codec<PropertiesDefinition> CODEC = RecordCodecBuilder
            .create(instance -> instance
                    .group(ResourceLocation.CODEC.optionalFieldOf("root_combo", ComboStateRegistry.STANDBY.getId())
                                    .forGetter(PropertiesDefinition::getComboRoot),
                            ResourceLocation.CODEC.optionalFieldOf("slash_art", SlashArtsRegistry.JUDGEMENT_CUT.getId())
                                    .forGetter(PropertiesDefinition::getSpecialAttackType),
                            Codec.FLOAT.optionalFieldOf("attack_base", 4.0F)
                                    .forGetter(PropertiesDefinition::getBaseAttackModifier),
                            Codec.INT.optionalFieldOf("max_damage", 40).forGetter(PropertiesDefinition::getMaxDamage),
                            SwordType.CODEC.listOf().optionalFieldOf("sword_type", Lists.newArrayList())
                                    .forGetter(PropertiesDefinition::getDefaultType),
                            // 声明式种型的等价别名（1.21.1 语义名），与 sword_type 合并，二者任一即可
                            SwordType.CODEC.listOf().optionalFieldOf("default_sword_types", Lists.newArrayList())
                                    .forGetter(PropertiesDefinition::getDeclaredSwordTypes),
                            ResourceLocation.CODEC.listOf().optionalFieldOf("special_effects", Lists.newArrayList())
                                    .forGetter(PropertiesDefinition::getSpecialEffects),
                            Codec.BOOL.optionalFieldOf("unbreakable", false)
                                    .forGetter(PropertiesDefinition::isUnbreakable),
                            Codec.BOOL.optionalFieldOf("destructable", false)
                                    .forGetter(PropertiesDefinition::isDestructable)
                    )
                    .apply(instance, PropertiesDefinition::new));

    private final ResourceLocation comboRoot;
    private final ResourceLocation specialAttackType;
    private final float baseAttackModifier;
    private final int maxDamage;
    private final List<SwordType> defaultType;
    private final List<SwordType> declaredSwordTypes;
    private final List<ResourceLocation> specialEffects;
    private final boolean unbreakable;
    private final boolean destructable;

    private PropertiesDefinition(ResourceLocation comboRoot, ResourceLocation specialAttackType,
                                 float baseAttackModifier, int damage, List<SwordType> defaultType,
                                 List<SwordType> declaredSwordTypes, List<ResourceLocation> specialEffects,
                                 boolean unbreakable, boolean destructable) {
        this.comboRoot = comboRoot;
        this.specialAttackType = specialAttackType;
        this.baseAttackModifier = baseAttackModifier;
        this.maxDamage = damage;
        this.declaredSwordTypes = declaredSwordTypes == null ? Lists.newArrayList() : declaredSwordTypes;
        // sword_type 与 default_sword_types 合并为一份声明式种型表
        List<SwordType> merged = new ArrayList<>(defaultType == null ? Lists.newArrayList() : defaultType);
        this.declaredSwordTypes.forEach(type -> {
            if (!merged.contains(type)) {
                merged.add(type);
            }
        });
        this.defaultType = merged;
        this.specialEffects = specialEffects;
        this.unbreakable = unbreakable;
        this.destructable = destructable;
    }

    public List<ResourceLocation> getSpecialEffects() {
        return specialEffects;
    }

    public ResourceLocation getComboRoot() {
        return comboRoot;
    }

    public ResourceLocation getSpecialAttackType() {
        return specialAttackType;
    }

    public float getBaseAttackModifier() {
        return baseAttackModifier;
    }

    public int getMaxDamage() {
        return maxDamage;
    }

    public List<SwordType> getDefaultType() {
        return defaultType;
    }

    /**
     * 仅 {@code default_sword_types} 字段声明的那部分种型（不含 {@code sword_type}）。
     *
     * @return 种型列表，缺省为只读的独立列表
     */
    public List<SwordType> getDeclaredSwordTypes() {
        return declaredSwordTypes;
    }

    public boolean isUnbreakable() {
        return unbreakable;
    }

    /**
     * 该刀断刀（耐久耗尽）时是否销毁物品。
     *
     * @return {@code true} 表示断刀即消失，缺省 {@code false}
     */
    public boolean isDestructable() {
        return destructable;
    }

    public static class Builder {
        private ResourceLocation comboRoot;
        private ResourceLocation specialAttackType;
        private float baseAttackModifier;
        private int maxDamage;
        private List<SwordType> defaultType;
        private List<SwordType> declaredSwordTypes;
        private final List<ResourceLocation> specialEffects;
        private boolean unbreakable;
        private boolean destructable;

        private Builder() {
            this.comboRoot = ComboStateRegistry.STANDBY.getId();
            this.specialAttackType = SlashArtsRegistry.JUDGEMENT_CUT.getId();
            this.baseAttackModifier = 4.0F;
            this.maxDamage = 40;
            this.defaultType = Lists.newArrayList();
            this.declaredSwordTypes = Lists.newArrayList();
            this.specialEffects = Lists.newArrayList();
            this.unbreakable = false;
            this.destructable = false;
        }

        public static Builder newInstance() {
            return new Builder();
        }

        public Builder rootComboState(ResourceLocation comboRoot) {
            this.comboRoot = comboRoot;
            return this;
        }

        public Builder slashArtsType(ResourceLocation specialAttackType) {
            this.specialAttackType = specialAttackType;
            return this;
        }

        public Builder baseAttackModifier(float baseAttackModifier) {
            this.baseAttackModifier = baseAttackModifier;
            return this;
        }

        public Builder maxDamage(int maxDamage) {
            this.maxDamage = maxDamage;
            return this;
        }

        public Builder defaultSwordType(List<SwordType> defaultType) {
            this.defaultType = defaultType;
            return this;
        }

        public Builder addDefaultSwordType(SwordType type) {
            this.defaultType.add(type);
            return this;
        }

        public Builder addSpecialEffect(ResourceLocation se) {
            this.specialEffects.add(se);
            return this;
        }

        public Builder setUnbreakable(boolean unbreakable) {
            this.unbreakable = unbreakable;
            return this;
        }

        public Builder setDestructable(boolean destructable) {
            this.destructable = destructable;
            return this;
        }

        public PropertiesDefinition build() {
            return new PropertiesDefinition(comboRoot, specialAttackType, baseAttackModifier, maxDamage, defaultType,
                    declaredSwordTypes, specialEffects, unbreakable, destructable);
        }
    }

}
