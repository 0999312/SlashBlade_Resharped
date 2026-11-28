package mods.flammpfeil.slashblade.compat.jei;

import mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.ItemStack;

/**
 * 用刀的翻译键作为 JEI 子类型，使不同刀在 JEI 中独立显示。
 *
 * @author yiran1457
 */
public class SlashBladeSubtypeInterpreter implements IIngredientSubtypeInterpreter<ItemStack> {
    public static final SlashBladeSubtypeInterpreter INSTANCE = new SlashBladeSubtypeInterpreter();

    private SlashBladeSubtypeInterpreter() {
    }

    @Override
    public String apply(ItemStack stack, UidContext context) {
        return JEICompat.syncSlashBlade(stack, context);
    }

    public String getStringName(ItemStack stack) {
        return JEICompat.syncSlashBlade(stack, UidContext.Ingredient);
    }
}
