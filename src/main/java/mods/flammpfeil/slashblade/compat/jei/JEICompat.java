package mods.flammpfeil.slashblade.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.category.extensions.vanilla.smithing.IExtendableSmithingRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IModIngredientRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.compat.jei.category.EntityDropEntryRecipeCategory;
import mods.flammpfeil.slashblade.compat.jei.category.SARecipeCategory;
import mods.flammpfeil.slashblade.compat.jei.category.SERecipeCategory;
import mods.flammpfeil.slashblade.compat.jei.category.SpecialBladeDescRecipeCategory;
import mods.flammpfeil.slashblade.compat.jei.data.SpecialBladeDescListener;
import mods.flammpfeil.slashblade.compat.jei.ingredient.SAIngredient;
import mods.flammpfeil.slashblade.compat.jei.ingredient.SEIngredient;
import mods.flammpfeil.slashblade.compat.jei.utils.SARecipeManager;
import mods.flammpfeil.slashblade.compat.jei.utils.SERecipeManager;
import mods.flammpfeil.slashblade.event.drop.EntityDropEntry;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.recipe.SlashBladeSmithingRecipe;
import mods.flammpfeil.slashblade.registry.SlashArtsRegistry;
import mods.flammpfeil.slashblade.registry.SlashBladeItems;
import mods.flammpfeil.slashblade.registry.SpecialEffectsRegistry;
import mods.flammpfeil.slashblade.util.BladeRegisterManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@JeiPlugin
public class JEICompat implements IModPlugin {

    @Override
    public @NotNull ResourceLocation getPluginUid() {
        return SlashBlade.prefix(SlashBlade.MODID);
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(SlashBladeItems.SLASHBLADE.get(), SlashBladeSubtypeInterpreter.INSTANCE);
    }

    public static String syncSlashBlade(ItemStack stack, UidContext context) {
        // 同步nbt到Cap
        stack.getCapability(ItemSlashBlade.BLADESTATE).ifPresent(cap -> {
            if (stack.getOrCreateTag().contains("bladeState")) {
                cap.deserializeNBT(stack.getOrCreateTag().getCompound("bladeState"));
            }
        });

        return stack.getCapability(ItemSlashBlade.BLADESTATE).map(ISlashBladeState::getTranslationKey).orElse("");
    }

    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        IExtendableSmithingRecipeCategory smithingCategory = registration.getSmithingCategory();

        smithingCategory.addExtension(SlashBladeSmithingRecipe.class, new SlashBladeSmithingCategoryExtension());
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new SARecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SERecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new EntityDropEntryRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SpecialBladeDescRecipeCategory(registration.getJeiHelpers().getGuiHelper())
        );
    }

    @Override
    public void registerIngredients(IModIngredientRegistration registration) {
        registration.register(SAIngredient.INSTANCE,
                List.copyOf(SlashArtsRegistry.REGISTRY.get().getValues()),
                SAIngredient.INSTANCE, SAIngredient.INSTANCE);
        registration.register(SEIngredient.INSTANCE,
                List.copyOf(SpecialEffectsRegistry.REGISTRY.get().getValues()),
                SEIngredient.INSTANCE, SEIngredient.INSTANCE);
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        registration.addTypedRecipeManagerPlugin(SARecipeCategory.SA_TYPE, SARecipeManager.INSTANCE);
        registration.addTypedRecipeManagerPlugin(SERecipeCategory.SE_TYPE, SERecipeManager.INSTANCE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        BladeRegisterManager.build();

        registration.addRecipes(SARecipeCategory.SA_TYPE,
                List.copyOf(SlashArtsRegistry.REGISTRY.get().getValues()));
        registration.addRecipes(SERecipeCategory.SE_TYPE,
                List.copyOf(SpecialEffectsRegistry.REGISTRY.get().getValues()));

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        ClientPacketListener connection = minecraft.getConnection();
        if (level != null && connection != null) {
            Registry<EntityDropEntry> drops = connection.registryAccess().registryOrThrow(EntityDropEntry.REGISTRY_KEY);
            List<EntityDropEntry> entries = drops.stream()
                    .filter(entry -> BuiltInRegistries.ENTITY_TYPE.containsKey(entry.entityType()))
                    .filter(entry -> SlashBlade.getSlashBladeDefinitionRegistry(level).containsKey(entry.bladeName()))
                    .toList();
            registration.addRecipes(EntityDropEntryRecipeCategory.DROP_TYPE, entries);
        }

        registration.addRecipes(SpecialBladeDescRecipeCategory.DESC_TYPE, SpecialBladeDescListener.DESC_DATA);
    }
}
