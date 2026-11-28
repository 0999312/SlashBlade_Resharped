package mods.flammpfeil.slashblade.advancement.trigger;

import com.google.gson.JsonObject;
import mods.flammpfeil.slashblade.SlashBlade;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * 特殊效果生效时触发。
 */
public class SpecialEffectEffectiveTrigger extends SimpleCriterionTrigger<SpecialEffectEffectiveTrigger.TriggerInstance> {
    static final ResourceLocation ID = SlashBlade.prefix("special_effect_effective");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public TriggerInstance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        ResourceLocation specialEffect = json.has("special_effect")
                ? new ResourceLocation(json.get("special_effect").getAsString())
                : null;
        ItemPredicate item = json.has("item") ? ItemPredicate.fromJson(json.get("item")) : null;
        ItemPredicate blade = json.has("blade") ? ItemPredicate.fromJson(json.get("blade")) : null;

        return new TriggerInstance(player, specialEffect, item, blade);
    }

    public void trigger(ServerPlayer player, ItemStack item, ResourceLocation specialEffect) {
        this.trigger(player, triggerInstance -> triggerInstance.matches(item, specialEffect));
    }

    public static class TriggerInstance extends AbstractCriterionTriggerInstance {
        @Nullable
        private final ResourceLocation specialEffect;
        @Nullable
        private final ItemPredicate item;
        @Nullable
        private final ItemPredicate blade;

        public TriggerInstance(ContextAwarePredicate player, @Nullable ResourceLocation specialEffect,
                               @Nullable ItemPredicate item, @Nullable ItemPredicate blade) {
            super(SpecialEffectEffectiveTrigger.ID, player);
            this.specialEffect = specialEffect;
            this.item = item;
            this.blade = blade;
        }

        public boolean matches(ItemStack item, ResourceLocation specialEffect) {
            boolean flag = this.specialEffect != null && this.specialEffect.equals(specialEffect);

            if (this.item != null) {
                flag &= this.item.matches(item);
            }
            if (this.blade != null) {
                flag &= this.blade.matches(item);
            }
            return flag;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            if (this.specialEffect != null) {
                json.addProperty("special_effect", this.specialEffect.toString());
            }
            if (this.item != null) {
                json.add("item", this.item.serializeToJson());
            }
            if (this.blade != null) {
                json.add("blade", this.blade.serializeToJson());
            }
            return json;
        }
    }
}
