package mods.flammpfeil.slashblade.compat.jei.utils;

import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.SpecialEffectsRegistry;
import mods.flammpfeil.slashblade.registry.specialeffects.SpecialEffect;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author yiran1457
 */
public class SERecipeManager implements ISimpleRecipeManagerPlugin<SpecialEffect> {
    public static final SERecipeManager INSTANCE = new SERecipeManager();

    private static Optional<ISlashBladeState> getState(ItemStack stack) {
        return stack.getCapability(ItemSlashBlade.BLADESTATE).resolve();
    }

    @Override
    public boolean isHandledInput(ITypedIngredient<?> iTypedIngredient) {
        return iTypedIngredient.getItemStack().filter(stack -> getState(stack).isPresent()).isPresent();
    }

    @Override
    public boolean isHandledOutput(ITypedIngredient<?> iTypedIngredient) {
        return false;
    }

    @Override
    public List<SpecialEffect> getRecipesForInput(ITypedIngredient<?> iTypedIngredient) {
        return iTypedIngredient.getItemStack()
                .flatMap(SERecipeManager::getState)
                .map(ISlashBladeState::getSpecialEffects)
                .stream()
                .flatMap(list -> list.stream())
                .map(SpecialEffectsRegistry.REGISTRY.get()::getValue)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public List<SpecialEffect> getRecipesForOutput(ITypedIngredient<?> iTypedIngredient) {
        return List.of();
    }

    @Override
    public List<SpecialEffect> getAllRecipes() {
        return List.copyOf(SpecialEffectsRegistry.REGISTRY.get().getValues());
    }
}
