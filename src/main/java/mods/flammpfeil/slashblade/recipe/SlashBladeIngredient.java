package mods.flammpfeil.slashblade.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.SlashBladeItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class SlashBladeIngredient implements ICustomIngredient {
    private final Set<Item> items;
    private final RequestDefinition request;
    
    @SuppressWarnings("NotNullFieldNotInitialized")
    public static Supplier<IngredientType<SlashBladeIngredient>> TYPE;
    
    private static final Codec<Set<Item>> ITEMS_CODEC =
        ResourceLocation.CODEC.listOf().flatXmap(
            SlashBladeIngredient::decodeItems,
            items -> DataResult.success(items.stream().map(BuiltInRegistries.ITEM::getKey).toList())
        );
    
    public static final MapCodec<SlashBladeIngredient> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
        ITEMS_CODEC.fieldOf("items").forGetter(i -> i.items),
        RequestDefinition.CODEC.fieldOf("request").forGetter(i -> i.request)
    ).apply(inst, SlashBladeIngredient::new));
    
    public static final StreamCodec<? super RegistryFriendlyByteBuf, SlashBladeIngredient> STREAM_CODEC =
        ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());
    
    public SlashBladeIngredient(Set<Item> items, RequestDefinition request) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(request, "request");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Cannot create a SlashBladeIngredient with no items");
        }
        for (Item item : items) {
            if (!(item instanceof ItemSlashBlade)) {
                throw new IllegalArgumentException("SlashBladeIngredient items must be SlashBlades: " + item);
            }
        }
        this.items = Collections.unmodifiableSet(new LinkedHashSet<>(items));
        this.request = request;
    }

    private static DataResult<Set<Item>> decodeItems(List<ResourceLocation> ids) {
        Set<Item> decoded = new LinkedHashSet<>();
        for (ResourceLocation id : ids) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == null) {
                return DataResult.error(() -> "Unknown item in SlashBlade ingredient: " + id);
            }
            if (!(item instanceof ItemSlashBlade)) {
                return DataResult.error(() -> "Item is not a SlashBlade: " + id);
            }
            decoded.add(item);
        }
        if (decoded.isEmpty()) {
            return DataResult.error(() -> "SlashBlade ingredient must contain at least one item");
        }
        return DataResult.success(Collections.unmodifiableSet(decoded));
    }
    
    public static Ingredient of(Set<ItemLike> item, RequestDefinition request) {
        return new SlashBladeIngredient(toItemSet(item), request).toVanilla();
    }
    
    public static Ingredient of(ItemLike item, RequestDefinition request) {
        return new SlashBladeIngredient(Set.of(item.asItem()), request).toVanilla();
    }
    
    public static Ingredient of(RequestDefinition request) {
        return new SlashBladeIngredient(Set.of(SlashBladeItems.SLASHBLADE.get()), request).toVanilla();
    }
    
    public static Ingredient of(Set<ItemLike> item, ResourceLocation request) {
        return new SlashBladeIngredient(toItemSet(item),
            RequestDefinition.Builder.newInstance().name(request).build()).toVanilla();
    }
    
    public static Ingredient of(ItemLike item, ResourceLocation request) {
        return new SlashBladeIngredient(Set.of(item.asItem()),
            RequestDefinition.Builder.newInstance().name(request).build()).toVanilla();
    }
    
    public static Ingredient of(ResourceLocation request) {
        return new SlashBladeIngredient(Set.of(SlashBladeItems.SLASHBLADE.get()),
            RequestDefinition.Builder.newInstance().name(request).build()).toVanilla();
    }
    
    public static Ingredient blankNameless() {
        return of(RequestDefinition.Builder.newInstance().build());
    }

    private static Set<Item> toItemSet(Set<ItemLike> items) {
        Objects.requireNonNull(items, "items");
        return items.stream().map(ItemLike::asItem).collect(Collectors.toCollection(LinkedHashSet::new));
    }
    
    @Override
    public boolean test(ItemStack input) {
        return items.contains(input.getItem()) && this.request.test(input);
    }
    
    @Override
    public boolean isSimple() {
        return false;
    }
    
    @Override
    public Stream<ItemStack> getItems() {
        return items.stream().map(item -> {
            ItemStack result = new ItemStack(item);
            this.request.initItemStack(result);
            return result;
        });
    }
    
    @Override
    public IngredientType<?> getType() {
        return TYPE.get();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof SlashBladeIngredient other)) {
            return false;
        }
        return this.items.equals(other.items) && this.request.equals(other.request);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.items, this.request);
    }
}
