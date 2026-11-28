package mods.flammpfeil.slashblade.advancement.trigger;

import com.google.gson.JsonObject;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * 释放 SA 时触发。
 */
public class DoSlashArtsTrigger extends SimpleCriterionTrigger<DoSlashArtsTrigger.TriggerInstance> {
    static final ResourceLocation ID = SlashBlade.prefix("do_slash_arts");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public TriggerInstance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        ResourceLocation slashArts = json.has("slash_arts")
                ? new ResourceLocation(json.get("slash_arts").getAsString())
                : null;
        ItemPredicate item = json.has("item") ? ItemPredicate.fromJson(json.get("item")) : null;
        ItemPredicate blade = json.has("blade") ? ItemPredicate.fromJson(json.get("blade")) : null;

        SlashArts.ArtsType artsType = null;
        if (json.has("type")) {
            try {
                artsType = SlashArts.ArtsType.valueOf(json.get("type").getAsString().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                artsType = null;
            }
        }

        MinMaxBounds.Ints elapsed = MinMaxBounds.Ints.fromJson(json.get("elapsed"));

        return new TriggerInstance(player, slashArts, item, blade, artsType, elapsed);
    }

    public void trigger(ServerPlayer player, ItemStack item, int elapsed, @Nullable SlashArts.ArtsType type) {
        this.trigger(player, triggerInstance -> triggerInstance.matches(item, elapsed, type));
    }

    public static class TriggerInstance extends AbstractCriterionTriggerInstance {
        @Nullable
        private final ResourceLocation slashArts;
        @Nullable
        private final ItemPredicate item;
        @Nullable
        private final ItemPredicate blade;
        @Nullable
        private final SlashArts.ArtsType artsType;
        private final MinMaxBounds.Ints elapsed;

        public TriggerInstance(ContextAwarePredicate player, @Nullable ResourceLocation slashArts,
                               @Nullable ItemPredicate item, @Nullable ItemPredicate blade,
                               @Nullable SlashArts.ArtsType artsType, MinMaxBounds.Ints elapsed) {
            super(DoSlashArtsTrigger.ID, player);
            this.slashArts = slashArts;
            this.item = item;
            this.blade = blade;
            this.artsType = artsType;
            this.elapsed = elapsed;
        }

        public boolean matches(ItemStack item, int elapsed, @Nullable SlashArts.ArtsType type) {
            boolean flag = this.slashArts != null && item.getCapability(ItemSlashBlade.BLADESTATE)
                    .resolve()
                    .map(state -> state.getSlashArtsKey().equals(this.slashArts))
                    .orElse(false);

            if (this.item != null) {
                flag &= this.item.matches(item);
            }
            if (this.blade != null) {
                flag &= this.blade.matches(item);
            }
            if (this.artsType != null) {
                flag &= this.artsType.equals(type);
            }
            flag &= this.elapsed.matches(elapsed);
            return flag;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            if (this.slashArts != null) {
                json.addProperty("slash_arts", this.slashArts.toString());
            }
            if (this.item != null) {
                json.add("item", this.item.serializeToJson());
            }
            if (this.blade != null) {
                json.add("blade", this.blade.serializeToJson());
            }
            if (this.artsType != null) {
                json.addProperty("type", this.artsType.name());
            }
            if (!this.elapsed.isAny()) {
                json.add("elapsed", this.elapsed.serializeToJson());
            }
            return json;
        }
    }
}
