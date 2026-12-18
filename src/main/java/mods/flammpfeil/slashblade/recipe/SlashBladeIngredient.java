package mods.flammpfeil.slashblade.recipe;

import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import mods.flammpfeil.slashblade.registry.SlashBladeItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class SlashBladeIngredient extends Ingredient {
    private final Set<Item> items;
    private final RequestDefinition request;

    public SlashBladeIngredient(Set<Item> items, RequestDefinition request) {
        super(items.stream().map(item -> {
            ItemStack stack = new ItemStack(item);
            // copy NBT to prevent the stack from modifying the original, as capabilities or
            // vanilla item durability will modify the tag
            request.initItemStack(stack);
            return new Ingredient.ItemValue(stack);
        }));
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Cannot create a SlashBladeIngredient with no items");
        }
        this.items = Collections.unmodifiableSet(items);
        this.request = request;
    }

    public static SlashBladeIngredient of(ItemLike item, RequestDefinition request) {
        return new SlashBladeIngredient(Set.of(item.asItem()), request);
    }

    /**
     * 创建可匹配多个不同刀物品的原材料。所有物品共用同一把刀的属性要求，
     * 实际匹配仍由 {@link RequestDefinition#test(ItemStack)} 决定。
     *
     * @param items   允许的刀物品集合，按 {@link ItemLike#asItem()} 转换为真实物品并去重
     * @param request 刀属性要求
     * @return 支持多物品编码、匹配与网络同步的原料
     */
    public static Ingredient of(Set<ItemLike> items, RequestDefinition request) {
        return new SlashBladeIngredient(items.stream().map(ItemLike::asItem).collect(Collectors.toSet()), request);
    }

    public static SlashBladeIngredient of(RequestDefinition request) {
        return new SlashBladeIngredient(Set.of(SlashBladeItems.SLASHBLADE.get()), request);
    }

    public static SlashBladeIngredient of(ItemLike item, ResourceLocation request) {
        return new SlashBladeIngredient(Set.of(item.asItem()),
                RequestDefinition.Builder.newInstance().name(request).build());
    }

    /**
     * 创建要求匹配指定刀名、且可来自多个不同刀物品的原材料。
     *
     * @param items   允许的刀物品集合，按 {@link ItemLike#asItem()} 转换为真实物品并去重
     * @param request 要求的刀名对应的注册表位置
     * @return 支持多物品编码、匹配与网络同步的原料
     */
    public static Ingredient of(Set<ItemLike> items, ResourceLocation request) {
        return new SlashBladeIngredient(items.stream().map(ItemLike::asItem).collect(Collectors.toSet()),
                RequestDefinition.Builder.newInstance().name(request).build());
    }

    public static SlashBladeIngredient of(ResourceLocation request) {
        return new SlashBladeIngredient(Set.of(SlashBladeItems.SLASHBLADE.get()),
                RequestDefinition.Builder.newInstance().name(request).build());
    }

    public static SlashBladeIngredient blankNameless() {
        return of(RequestDefinition.Builder.newInstance().build());
    }

    @Override
    public boolean test(ItemStack input) {
        if (input == null) {
            return false;
        }
        return items.contains(input.getItem()) && this.request.test(input);
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public @NotNull IIngredientSerializer<? extends Ingredient> getSerializer() {
        return Serializer.INSTANCE;
    }

    @Override
    public @NotNull JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", Objects.requireNonNull(CraftingHelper.getID(Serializer.INSTANCE)).toString());
        if (items.size() == 1) {
            json.addProperty("item", Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(items.iterator().next())).toString());
        } else {
            JsonArray items = new JsonArray();
            // ensure the order of items in the set is deterministic when saved to JSON
            this.items.stream().map(ForgeRegistries.ITEMS::getKey).sorted().forEach(name -> items.add(name.toString()));
            json.add("items", items);
        }
        json.add("request", this.request.toJson());
        return json;
    }

    public static class Serializer implements IIngredientSerializer<SlashBladeIngredient> {
        public static final Serializer INSTANCE = new Serializer();

        @Override
        public @NotNull SlashBladeIngredient parse(FriendlyByteBuf buffer) {
            Set<Item> items = Stream.generate(() -> buffer.readRegistryIdUnsafe(ForgeRegistries.ITEMS))
                    .limit(buffer.readVarInt()).collect(Collectors.toSet());
            RequestDefinition request = RequestDefinition.fromNetwork(buffer);
            return new SlashBladeIngredient(items, request);
        }

        @Override
        public @NotNull SlashBladeIngredient parse(JsonObject json) {
            // parse items
            Set<Item> items;
            if (json.has("item")) {
                items = Set.of(CraftingHelper.getItem(GsonHelper.getAsString(json, "item"), true));
            } else if (json.has("items")) {
                ImmutableSet.Builder<Item> builder = ImmutableSet.builder();
                JsonArray itemArray = GsonHelper.getAsJsonArray(json, "items");
                for (int i = 0; i < itemArray.size(); i++) {
                    builder.add(CraftingHelper.getItem(GsonHelper.convertToString(itemArray.get(i), "items[" + i + ']'),
                            true));
                }
                items = builder.build();
            } else {
                throw new JsonSyntaxException("Must set either 'item' or 'items'");
            }
            var request = RequestDefinition.fromJSON(json.getAsJsonObject("request"));
            return new SlashBladeIngredient(items, request);
        }

        @Override
        public void write(FriendlyByteBuf buffer, SlashBladeIngredient ingredient) {
            buffer.writeVarInt(ingredient.items.size());
            for (Item item : ingredient.items) {
                buffer.writeRegistryIdUnsafe(ForgeRegistries.ITEMS, item);
            }
            ingredient.request.toNetwork(buffer);
        }

    }
}
