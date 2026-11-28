package mods.flammpfeil.slashblade.advancement.trigger;

import com.google.gson.JsonObject;
import mods.flammpfeil.slashblade.SlashBlade;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * 连招状态达成时触发（1.21.1 codec 版对应物，1.20.1 改写为 JSON 反序列化）。
 */
public class ComboStateTrigger extends SimpleCriterionTrigger<ComboStateTrigger.TriggerInstance> {
    static final ResourceLocation ID = SlashBlade.prefix("combo_state");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public TriggerInstance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        ResourceLocation comboState = json.has("combo_state")
                ? new ResourceLocation(json.get("combo_state").getAsString())
                : null;
        ItemPredicate item = json.has("item") ? ItemPredicate.fromJson(json.get("item")) : null;
        ItemPredicate blade = json.has("blade") ? ItemPredicate.fromJson(json.get("blade")) : null;

        return new TriggerInstance(player, comboState, item, blade);
    }

    public void trigger(ServerPlayer player, ResourceLocation comboState, @Nullable ItemStack item) {
        this.trigger(player, triggerInstance -> triggerInstance.matches(comboState, item));
    }

    public static class TriggerInstance extends AbstractCriterionTriggerInstance {
        @Nullable
        private final ResourceLocation comboState;
        @Nullable
        private final ItemPredicate item;
        @Nullable
        private final ItemPredicate blade;

        public TriggerInstance(ContextAwarePredicate player, @Nullable ResourceLocation comboState,
                               @Nullable ItemPredicate item, @Nullable ItemPredicate blade) {
            super(ComboStateTrigger.ID, player);
            this.comboState = comboState;
            this.item = item;
            this.blade = blade;
        }

        public boolean matches(ResourceLocation comboState, @Nullable ItemStack item) {
            if (this.comboState == null || !this.comboState.equals(comboState)) {
                return false;
            }

            boolean flag = true;
            if (item != null) {
                if (this.item != null) {
                    flag = this.item.matches(item);
                }
                if (this.blade != null) {
                    flag &= this.blade.matches(item);
                }
            }
            return flag;
        }

        @Override
        public JsonObject serializeToJson(net.minecraft.advancements.critereon.SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            if (this.comboState != null) {
                json.addProperty("combo_state", this.comboState.toString());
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
