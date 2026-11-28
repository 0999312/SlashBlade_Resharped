package mods.flammpfeil.slashblade.item;

import com.google.common.collect.*;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.SlashBladeConfig;
import mods.flammpfeil.slashblade.capability.inputstate.IInputState;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.capability.slashblade.NamedBladeStateCapabilityProvider;
import mods.flammpfeil.slashblade.client.renderer.SlashBladeTEISR;
import mods.flammpfeil.slashblade.data.tag.SlashBladeItemTags;
import mods.flammpfeil.slashblade.entity.BladeItemEntity;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import mods.flammpfeil.slashblade.event.handler.InputCommandEvent;
import mods.flammpfeil.slashblade.init.DefaultResources;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.SlashBladeItems;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.registry.specialeffects.SpecialEffect;
import mods.flammpfeil.slashblade.util.InputCommand;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Consumer;

public class ItemSlashBlade extends SwordItem {
    protected static final UUID ATTACK_DAMAGE_AMPLIFIER = UUID.fromString("2D988C13-595B-4E58-B254-39BB6FA077FD");
    protected static final UUID PLAYER_REACH_AMPLIFIER = UUID.fromString("2D988C13-595B-4E58-B254-39BB6FA077FE");

    public static final Capability<ISlashBladeState> BLADESTATE = CapabilityManager.get(new CapabilityToken<>() {
    });
    public static final Capability<IInputState> INPUT_STATE = CapabilityManager.get(new CapabilityToken<>() {
    });

    public static final List<Enchantment> exEnchantment = List.of(Enchantments.SOUL_SPEED, Enchantments.POWER_ARROWS,
            Enchantments.FALL_PROTECTION, Enchantments.FIRE_PROTECTION,
            ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation("minecraft", "feather_falling")),
            ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation("minecraft", "fire_protection")),
            Enchantments.THORNS);

    public ItemSlashBlade(Tier tier, int attackDamageIn, float attackSpeedIn, Properties builder) {
        super(tier, attackDamageIn, attackSpeedIn, builder);
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        if (exEnchantment.contains(enchantment)) {
            return true;
        }
        return super.canApplyAtEnchantingTable(stack, enchantment);
    }

    @Override
    public String getCreatorModId(ItemStack itemStack) {
        return this.getBladeId(itemStack).getNamespace();
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> def = super.getAttributeModifiers(slot, stack);
        Multimap<Attribute, AttributeModifier> result = ArrayListMultimap.create();

        result.putAll(Attributes.ATTACK_DAMAGE, def.get(Attributes.ATTACK_DAMAGE));
        result.putAll(Attributes.ATTACK_SPEED, def.get(Attributes.ATTACK_SPEED));

        if (slot == EquipmentSlot.MAINHAND) {
            LazyOptional<ISlashBladeState> state = stack.getCapability(BLADESTATE);
            state.ifPresent(s -> {
                // 刀的状态
                var swordType = SwordType.from(stack);
                // 获得基础攻击力
                float baseAttackModifier = s.getBaseAttackModifier();
                // 锻造数
                int refine = s.getRefine();

                s.getAttackAmplifier();
                float attackAmplifier;
                if (s.isBroken()) {
                    // 断刀-0.5伤害
                    attackAmplifier = -0.5F - baseAttackModifier;
                } else {
                    float refineFactor = swordType.contains(SwordType.FIERCEREDGE) ? 0.1F : 0.05F;
                    // 锻造伤害面板增加计算，非线性，收益递减。(理论最大值为额外100%基础攻击)
                    attackAmplifier = (1.0F - (1.0F / (1.0F + (refineFactor * refine)))) * baseAttackModifier;
                }

                double damage = (double) baseAttackModifier + attackAmplifier - 1F;

                var event = new SlashBladeEvent.UpdateAttackEvent(stack, s, damage);
                MinecraftForge.EVENT_BUS.post(event);

                AttributeModifier attack = new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier",
                        event.getNewDamage(), AttributeModifier.Operation.ADDITION);

                result.remove(Attributes.ATTACK_DAMAGE, attack);
                result.put(Attributes.ATTACK_DAMAGE, attack);

                result.put(ForgeMod.ENTITY_REACH.get(),
                        new AttributeModifier(PLAYER_REACH_AMPLIFIER, "Reach amplifer",
                                s.isBroken() ? ReachModifier.BrokendReach() : ReachModifier.BladeReach(),
                                AttributeModifier.Operation.ADDITION));

            });
        }

        return result;
    }

    @Override
    public @NotNull Rarity getRarity(@NotNull ItemStack stack) {
        EnumSet<SwordType> type = SwordType.from(stack);
        if (type.contains(SwordType.BEWITCHED)) {
            return Rarity.EPIC;
        }
        if (type.contains(SwordType.ENCHANTED)) {
            return Rarity.RARE;
        }
        return Rarity.COMMON;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 72000;
    }

    /**
     * 在服务端触发一次瞬时点击脉冲事件（{@link InputCommand#L_CLICK} 或 {@link InputCommand#R_CLICK}），
     * 使下游 {@link InputCommandEvent} 监听器（如预输入时间线流）能够精确区分每一次单次点击而不会粘连按住态。
     *
     * @param player       服务端玩家
     * @param inputState   玩家输入状态
     * @param clickCommand 点击脉冲指令
     */
    public static void fireClickCommandPulse(ServerPlayer player, IInputState inputState, InputCommand clickCommand) {
        EnumSet<InputCommand> before = inputState.getCommands().clone();
        before.remove(clickCommand);
        EnumSet<InputCommand> withClick = before.clone();
        withClick.add(clickCommand);
        inputState.getLastPressTimes().put(clickCommand, player.level().getGameTime());
        InputCommandEvent.onInputChange(player, inputState, before, withClick);
        InputCommandEvent.onInputChange(player, inputState, withClick, before);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level worldIn, Player playerIn, @NotNull InteractionHand handIn) {
        ItemStack itemstack = playerIn.getItemInHand(handIn);
        if (handIn == InteractionHand.OFF_HAND && !(playerIn.getMainHandItem().getItem() instanceof ItemSlashBlade)) {
            return InteractionResultHolder.pass(itemstack);
        }
        boolean result = itemstack.getCapability(BLADESTATE).map((state) -> {

            IInputState inputState = playerIn.getCapability(INPUT_STATE).orElse(null);
            if (inputState == null) {
                return false;
            }

            if (playerIn instanceof ServerPlayer serverPlayer) {
                fireClickCommandPulse(serverPlayer, inputState, InputCommand.R_CLICK);
            }

            inputState.getCommands().add(InputCommand.R_CLICK);
            try {
                ResourceLocation combo = state.progressCombo(playerIn);
                if (!Objects.equals(combo, ComboStateRegistry.NONE.getId())) {
                    playerIn.swing(handIn);
                }
            } finally {
                inputState.getCommands().remove(InputCommand.R_CLICK);
            }

            return true;
        }).orElse(false);

        playerIn.startUsingItem(handIn);
        return new InteractionResultHolder<>(result ? InteractionResult.SUCCESS : InteractionResult.FAIL, itemstack);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack itemstack, Player playerIn, Entity entity) {
        Optional<ISlashBladeState> stateHolder = itemstack.getCapability(BLADESTATE)
                .filter((state) -> !state.onClick());

        if (stateHolder.isPresent() && stateHolder.get().acceptsLeftClickCombo(playerIn)) {
            // 左键连招开启时，点击脉冲由客户端 LeftClickInputHandler 经 LeftClickComboMessage 派发，
            // 此处直接返回 true 阻断原版攻击，避免同一次点击被推进两次。
            return true;
        }

        stateHolder.ifPresent((state) -> {
            IInputState inputState = playerIn.getCapability(INPUT_STATE).orElse(null);
            if (inputState == null) {
                return;
            }

            if (playerIn instanceof ServerPlayer serverPlayer) {
                fireClickCommandPulse(serverPlayer, inputState, InputCommand.L_CLICK);
            }

            inputState.getCommands().add(InputCommand.L_CLICK);
            try {
                state.progressCombo(playerIn);
            } finally {
                inputState.getCommands().remove(InputCommand.L_CLICK);
            }
        });

        return stateHolder.isPresent();
    }

    public static final String BREAK_ACTION_TIMEOUT = "BreakActionTimeout";

    @Override
    public void setDamage(ItemStack stack, int damage) {
        int maxDamage = stack.getMaxDamage();
        if (maxDamage < 0) {
            return;
        }
        var state = stack.getCapability(BLADESTATE).orElseThrow(NullPointerException::new);
        if (state.isBroken()) {
            if (damage <= 0 && !state.isSealed()) {
                state.setBroken(false);
            } else if (maxDamage < damage) {
                damage = Math.min(damage, maxDamage - 1);
            }
        }
        state.setDamage(damage);
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<T> onBroken) {
        if (stack.getMaxDamage() <= 0) {
            return 0;
        }

        if (amount <= 0) {
            return 0;
        }

        var cap = stack.getCapability(BLADESTATE).orElseThrow(NullPointerException::new);
        boolean current = cap.isBroken();

        if (stack.getDamageValue() + amount >= stack.getMaxDamage()) {
            amount = 0;
            stack.setDamageValue(stack.getMaxDamage() - 1);
            cap.setBroken(!MinecraftForge.EVENT_BUS.post(new SlashBladeEvent.BreakEvent(stack, cap)));
        }

        if (current != cap.isBroken()) {
            onBroken.accept(entity);
            if (entity instanceof ServerPlayer player) {
                stack.getShareTag();
                CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);
            }

            if (entity instanceof Player player) {
                player.awardStat(Stats.ITEM_BROKEN.get(stack.getItem()));
            }
        }

        if (cap.isBroken() && this.isDestructable(stack)) {
            stack.shrink(1);
        }

        return amount;
    }

    public static Consumer<LivingEntity> getOnBroken(ItemStack stack) {
        return (user) -> {
            user.broadcastBreakEvent(user.getUsedItemHand());

            var state = stack.getCapability(ItemSlashBlade.BLADESTATE).orElseThrow(NullPointerException::new);
            if (stack.isEnchanted()) {
                int count = state.getProudSoulCount() >= SlashBladeConfig.MAX_ENCHANTED_PROUDSOUL_DROP.get() * 100 ?
                        SlashBladeConfig.MAX_ENCHANTED_PROUDSOUL_DROP.get() : Math.max(1, state.getProudSoulCount() / 100);
                List<Enchantment> enchantments = ForgeRegistries.ENCHANTMENTS.getValues().stream()
                        .filter(stack::canApplyAtEnchantingTable)
                        .filter(enchantment -> !SlashBladeConfig.NON_DROPPABLE_ENCHANTMENT.get()
                                .contains(Objects.requireNonNull(ForgeRegistries.ENCHANTMENTS.getKey(enchantment)).toString()))
                        .toList();
                for (int i = 0; i < count; i += 1) {
                    ItemStack enchanted_soul = new ItemStack(SlashBladeItems.PROUDSOUL_TINY.get());
                    Enchantment enchant = enchantments.get(user.getRandom().nextInt(0, enchantments.size()));
                    if (enchant != null) {
                        enchanted_soul.enchant(enchant, 1);
                        ItemEntity itemEntity = new ItemEntity(user.level(), user.getX(), user.getY(), user.getZ(),
                                enchanted_soul);
                        itemEntity.setDefaultPickUpDelay();
                        user.level().addFreshEntity(itemEntity);
                    }
                    state.setProudSoulCount(state.getProudSoulCount() - 100);
                }
            }
            ItemStack soul = new ItemStack(SlashBladeItems.PROUDSOUL_TINY.get());

            int count = state.getProudSoulCount() >= SlashBladeConfig.MAX_PROUDSOUL_DROP.get() * 100 ?
                    SlashBladeConfig.MAX_PROUDSOUL_DROP.get() : Math.max(1, state.getProudSoulCount() / 100);

            soul.setCount(count);
            state.setProudSoulCount(state.getProudSoulCount() - (count * 100));

            ItemEntity itementity = new ItemEntity(user.level(), user.getX(), user.getY(), user.getZ(), soul);
            BladeItemEntity e = new BladeItemEntity(SlashBlade.RegistryEvents.BladeItem, user.level()) {
                static final String isReleased = "isReleased";

                @Override
                public boolean causeFallDamage(float distance, float damageMultiplier, @NotNull DamageSource ds) {

                    CompoundTag tag = this.getPersistentData();

                    if (!tag.getBoolean(isReleased)) {
                        this.getPersistentData().putBoolean(isReleased, true);

                        if (this.level() instanceof ServerLevel) {
                            Entity thrower = getOwner();

                            if (thrower != null) {
                                thrower.getPersistentData().remove(BREAK_ACTION_TIMEOUT);
                            }
                        }
                    }

                    return super.causeFallDamage(distance, damageMultiplier, ds);
                }
            };

            e.restoreFrom(itementity);
            e.init();
            e.push(0, 0.4, 0);

            e.setModel(state.getModel().orElse(DefaultResources.resourceDefaultModel));
            e.setTexture(state.getTexture().orElse(DefaultResources.resourceDefaultTexture));

            e.setPickUpDelay(20 * 2);
            e.setGlowingTag(true);

            e.setAirSupply(-1);

            e.setThrower(user.getUUID());

            user.level().addFreshEntity(e);

            user.getPersistentData().putLong(BREAK_ACTION_TIMEOUT, user.level().getGameTime() + 20 * 5);
        };
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, @NotNull LivingEntity target, @NotNull LivingEntity attacker) {

        stack.getCapability(BLADESTATE).ifPresent((state) -> {
            ResourceLocation loc = state.resolvCurrentComboState(attacker);
            ComboState cs = ComboStateRegistry.REGISTRY.get().getValue(loc) != null
                    ? ComboStateRegistry.REGISTRY.get().getValue(loc)
                    : ComboStateRegistry.NONE.get();

            if (MinecraftForge.EVENT_BUS.post(new SlashBladeEvent.HitEvent(stack, state, target, attacker))) {
                return;
            }

            if (cs != null) {
                cs.hitEffect(target, attacker);
            }
            stack.hurtAndBreak(1, attacker, ItemSlashBlade.getOnBroken(stack));

        });

        return true;
    }

    @Override
    public boolean mineBlock(@NotNull ItemStack stack, @NotNull Level worldIn, BlockState state, @NotNull BlockPos pos,
                             @NotNull LivingEntity entityLiving) {

        if (state.getDestroySpeed(worldIn, pos) != 0.0F) {
            stack.getCapability(BLADESTATE).ifPresent((s) -> stack.hurtAndBreak(1, entityLiving, ItemSlashBlade.getOnBroken(stack)));
        }

        return true;
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, Level worldIn, @NotNull LivingEntity entityLiving, int timeLeft) {
        int elapsed = this.getUseDuration(stack) - timeLeft;

        if (!worldIn.isClientSide()) {

            stack.getCapability(BLADESTATE).ifPresent((state) -> {

                var swordType = SwordType.from(stack);
                if (state.isBroken() || state.isSealed() || !(swordType.contains(SwordType.ENCHANTED))) {
                    return;
                }

                ResourceLocation sa = state.doChargeAction(entityLiving, elapsed);
                boolean isCreative = false;
                // sa.tickAction(entityLiving);
                if (!sa.equals(ComboStateRegistry.NONE.getId())) {
                    if (entityLiving instanceof Player player) {
                        isCreative = player.getAbilities().instabuild;
                    }
                    if (!isCreative) {
                        var cost = state.getSlashArts().getProudSoulCost();
                        if (state.getProudSoulCount() >= cost) {
                            state.setProudSoulCount(state.getProudSoulCount() - cost);
                        } else {
                            stack.hurtAndBreak(1, entityLiving, ItemSlashBlade.getOnBroken(stack));
                        }
                    }
                    entityLiving.swing(InteractionHand.MAIN_HAND);
                }
            });
        }
    }

    @Override
    public void onUseTick(@NotNull Level level, @NotNull LivingEntity player, ItemStack stack, int count) {

        stack.getCapability(BLADESTATE).ifPresent((state) -> {

            (ComboStateRegistry.REGISTRY.get().getValue(state.getComboSeq()) != null
                    ? ComboStateRegistry.REGISTRY.get().getValue(state.getComboSeq())
                    : ComboStateRegistry.NONE.get()).holdAction(player);
            int ticks = player.getTicksUsingItem();
            
            SlashBladeEvent.ChargeActionEvent event = new SlashBladeEvent.ChargeActionEvent(player, ticks, state);
            MinecraftForge.EVENT_BUS.post(event);
            if (event.isCanceled()) {
                return ;
            }
            
            if (!player.level().isClientSide()) {
                
                int fullChargeTicks = state.getFullChargeTicks(player);
                if (0 < ticks) {
                    if (ticks == fullChargeTicks) {// state.getFullChargeTicks(player)){
                        Vec3 pos = player.getEyePosition(1.0f).add(player.getLookAngle());
                        ((ServerLevel) player.level()).sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z, 7, 0.7,
                                0.7, 0.7, 0.02);
                    }
                }
            }
            
        });
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level worldIn, @NotNull Entity entityIn, int itemSlot, boolean isSelected) {
        super.inventoryTick(stack, worldIn, entityIn, itemSlot, isSelected);

        stack.getCapability(BLADESTATE).ifPresent((state) -> {
            if (MinecraftForge.EVENT_BUS
                    .post(new SlashBladeEvent.UpdateEvent(stack, state, worldIn, entityIn, itemSlot, isSelected))) {
                return;
            }

            if (!isSelected) {
                var swordType = SwordType.from(stack);
                if (entityIn instanceof Player player) {
                    if (!SlashBladeConfig.SELF_REPAIR_ENABLE.get()) {
                        return;
                    }
                    boolean hasHunger = player.hasEffect(MobEffects.HUNGER) && SlashBladeConfig.HUNGER_CAN_REPAIR.get();
                    if (swordType.contains(SwordType.BEWITCHED) || hasHunger) {
                        if (stack.getDamageValue() > 0 && player.getFoodData().getFoodLevel() > 0) {
                            int hungerAmplifier = hasHunger ? player.getEffect(MobEffects.HUNGER).getAmplifier() : 0;
                            int level = 1 + hungerAmplifier;
                            Boolean expCostFlag = SlashBladeConfig.SELF_REPAIR_COST_EXP.get();
                            int expCost = SlashBladeConfig.BEWITCHED_EXP_COST.get() * level;

                            if (expCostFlag && player.experienceLevel < expCost) {
                                return;
                            }

                            player.giveExperiencePoints(expCostFlag ? -expCost : 0);
                            player.causeFoodExhaustion(
                                    SlashBladeConfig.BEWITCHED_HUNGER_EXHAUSTION.get().floatValue() * level);
                            stack.setDamageValue(stack.getDamageValue() - level);
                        }
                    }
                }
            }
            if (entityIn instanceof LivingEntity living) {
                entityIn.getCapability(INPUT_STATE).ifPresent(mInput -> mInput.getScheduler().onTick(living));

                /*
                 * if(0.5f > state.getDamage()) state.setDamage(0.99f);
                 */
                ResourceLocation loc = state.resolvCurrentComboState(living);
                ComboState cs = ComboStateRegistry.REGISTRY.get().getValue(loc) != null
                        ? ComboStateRegistry.REGISTRY.get().getValue(loc)
                        : ComboStateRegistry.NONE.get();

                if (isInMainhand(stack, isSelected, living)) {
                    if (cs != null) {
                        cs.tickAction(living);
                    } else if (!loc.equals(state.getComboRoot())) {
                        state.setComboSeq(state.getComboRoot());
                    }
                }
            }
        });
    }

    public static boolean isInMainhand(ItemStack stack, boolean isSelected, LivingEntity living) {
        return isSelected && stack.equals(living.getMainHandItem(), false);
    }

    @Nullable
    @Override
    public CompoundTag getShareTag(ItemStack stack) {
        var tag = stack.getOrCreateTag();
        stack.getCapability(BLADESTATE).ifPresent(state -> {
            if (!state.isEmpty()) {
                tag.put("bladeState", state.serializeNBT());
            }
        });
        return tag;
    }

    @Override
    public void readShareTag(ItemStack stack, @Nullable CompoundTag nbt) {
        if (nbt != null) {
            if (nbt.contains("bladeState")) {
                stack.getCapability(BLADESTATE).ifPresent(state -> state.deserializeNBT(nbt.getCompound("bladeState")));
            }
        }
        super.readShareTag(stack, nbt);
    }

    // damage ----------------------------------------------------------

    @Override
    public int getDamage(ItemStack stack) {
        return stack.getCapability(BLADESTATE).filter(s -> !s.isEmpty()).map(ISlashBladeState::getDamage).orElse(0);
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return stack.getCapability(BLADESTATE).filter(s -> !s.isEmpty()).map(ISlashBladeState::getMaxDamage).orElse(this.getTier().getUses());
    }

    @Override
    public boolean isBarVisible(@NotNull ItemStack stack) {
        return false;
    }

    @Override
    public @NotNull String getDescriptionId(ItemStack stack) {
        return stack.getCapability(BLADESTATE).filter((s) -> !s.getTranslationKey().isBlank())
                .map(ISlashBladeState::getTranslationKey).orElseGet(() -> stackDefaultDescriptionId(stack));
    }

    public ResourceLocation getBladeId(ItemStack stack) {
        return stack.getCapability(BLADESTATE).filter((s) -> !s.getTranslationKey().isBlank())
                .map((state) -> parseBladeID(state.getTranslationKey())).orElseGet(() -> stackDefaultId(stack));
    }

    private String stackDefaultDescriptionId(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains("bladeState")) {
            return super.getDescriptionId(stack);
        }
        String key = tag.getCompound("bladeState").getString("translationKey");
        return !key.isBlank() ? key : super.getDescriptionId(stack);
    }

    private ResourceLocation stackDefaultId(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains("bladeState")) {
            return ForgeRegistries.ITEMS.getKey(this);
        }
        String key = tag.getCompound("bladeState").getString("translationKey");
        return !key.isBlank() ? parseBladeID(key) : ForgeRegistries.ITEMS.getKey(this);
    }

    public static ResourceLocation parseBladeID(String key) {
        return ResourceLocation.tryParse(key.substring(5).replaceFirst("\\.", ":"));
    }

    public boolean isDestructable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isValidRepairItem(@NotNull ItemStack toRepair, @NotNull ItemStack repair) {

        if (Ingredient.of(ItemTags.STONE_TOOL_MATERIALS).test(repair)) {
            return true;
        }

        /*
         * Tag<Item> tags = ItemTags.getCollection().get(new
         * ResourceLocation("slashblade","proudsouls"));
         *
         * if(tags != null){ boolean result = Ingredient.fromTag(tags).test(repair); }
         */

        // todo: repair custom material
        if (repair.is(SlashBladeItemTags.PROUD_SOULS)) {
            return true;
        }
        return super.isValidRepairItem(toRepair, repair);
    }

    RangeMap<Comparable<?>, Object> refineColor = ImmutableRangeMap.builder()
            .put(Range.lessThan(10), ChatFormatting.GRAY).put(Range.closedOpen(10, 50), ChatFormatting.YELLOW)
            .put(Range.closedOpen(50, 100), ChatFormatting.GREEN).put(Range.closedOpen(100, 150), ChatFormatting.AQUA)
            .put(Range.closedOpen(150, 200), ChatFormatting.BLUE).put(Range.atLeast(200), ChatFormatting.LIGHT_PURPLE)
            .build();

    @OnlyIn(Dist.CLIENT)
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level worldIn, @NotNull List<Component> tooltip, @NotNull TooltipFlag flagIn) {
        stack.getCapability(ItemSlashBlade.BLADESTATE).ifPresent(s -> {
            this.appendSwordType(stack, worldIn, tooltip, flagIn); // √
            this.appendProudSoulCount(tooltip, stack);
            this.appendKillCount(tooltip, stack);
            this.appendSlashArt(stack, tooltip, s); // √
            this.appendRefineCount(tooltip, stack);
            this.appendSpecialEffects(tooltip, s); // √
        });

        super.appendHoverText(stack, worldIn, tooltip, flagIn);
    }

    @OnlyIn(Dist.CLIENT)
    public void appendSlashArt(ItemStack stack, List<Component> tooltip, @NotNull ISlashBladeState s) {
        var swordType = SwordType.from(stack);
        if (swordType.contains(SwordType.BEWITCHED) && !swordType.contains(SwordType.SEALED)) {
            tooltip.add(Component.translatable("slashblade.tooltip.slash_art", s.getSlashArts().getDescription())
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @OnlyIn(Dist.CLIENT)
    public void appendRefineCount(List<Component> tooltip, @NotNull ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains("bladeState")) {
            return;
        }
        int refine = tag.getCompound("bladeState").getInt("RepairCounter");
        if (refine > 0) {
            tooltip.add(Component.translatable("slashblade.tooltip.refine", refine)
                    .withStyle((ChatFormatting) refineColor.get(refine)));
        }
    }

    @OnlyIn(Dist.CLIENT)
    public void appendProudSoulCount(List<Component> tooltip, @NotNull ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains("bladeState")) {
            return;
        }
        int proudsoul = tag.getCompound("bladeState").getInt("proudSoul");
        if (proudsoul > 0) {
            MutableComponent countComponent = Component.translatable("slashblade.tooltip.proud_soul", proudsoul)
                    .withStyle(ChatFormatting.GRAY);
            if (proudsoul > 10000) {
                countComponent = countComponent.withStyle(ChatFormatting.DARK_PURPLE);
            }
            tooltip.add(countComponent);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public void appendKillCount(List<Component> tooltip, @NotNull ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains("bladeState")) {
            return;
        }
        int killCount = tag.getCompound("bladeState").getInt("killCount");
        if (killCount > 0) {
            MutableComponent killCountComponent = Component.translatable("slashblade.tooltip.killcount", killCount)
                    .withStyle(ChatFormatting.GRAY);
            if (killCount > 1000) {
                killCountComponent = killCountComponent.withStyle(ChatFormatting.DARK_PURPLE);
            }
            tooltip.add(killCountComponent);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public void appendSpecialEffects(List<Component> tooltip, @NotNull ISlashBladeState s) {
        if (s.getSpecialEffects().isEmpty()) {
            return;
        }

        Minecraft mcinstance = Minecraft.getInstance();
        Player player = mcinstance.player;

        s.getSpecialEffects().forEach(se -> {

            boolean showingLevel = SpecialEffect.getRequestLevel(se) > 0;

            if (player != null) {
                tooltip.add(Component.translatable("slashblade.tooltip.special_effect", SpecialEffect.getDescription(se),
                                Component.literal(showingLevel ? String.valueOf(SpecialEffect.getRequestLevel(se)) : "")
                                        .withStyle(SpecialEffect.isEffective(se, player.experienceLevel) ? ChatFormatting.RED
                                                : ChatFormatting.DARK_GRAY))
                        .withStyle(ChatFormatting.GRAY));
            }
        });
    }

    @OnlyIn(Dist.CLIENT)
    public void appendSwordType(ItemStack stack, @Nullable Level worldIn, List<Component> tooltip, TooltipFlag flagIn) {
        var swordType = SwordType.from(stack);
        boolean goldenFlag = swordType.containsAll(List.of(SwordType.SOULEATER, SwordType.FIERCEREDGE));
        if (swordType.contains(SwordType.SEALED)) {
            return;
        }
        if (swordType.contains(SwordType.BEWITCHED)) {
            tooltip.add(
                    Component.translatable("slashblade.sword_type.bewitched")
                            .withStyle(goldenFlag ? ChatFormatting.GOLD : ChatFormatting.DARK_PURPLE));
        } else if (swordType.contains(SwordType.ENCHANTED)) {
            tooltip.add(Component.translatable("slashblade.sword_type.enchanted").withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tooltip.add(Component.translatable("slashblade.sword_type.noname").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, CompoundTag nbt) {
        if (!stack.isEmpty() && stack.getItem() instanceof ItemSlashBlade) {
            return new NamedBladeStateCapabilityProvider(stack);
        }
        return null;
    }

    /**
     * @return true = cancel : false = swing
     */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        return stack.getCapability(BLADESTATE).filter(s -> s.getLastActionTime() == entity.level().getGameTime())
                .isEmpty();
    }

    @Override
    public boolean hasCustomEntity(ItemStack stack) {
        return true;
    }

    /**
     * 原来的方法替换掉落实体时无法Copy假物品实体相关的NBT，因为获取物品指令是先生成的物品实体再设置的假物品
     */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!(entity instanceof BladeItemEntity)) {
            Level world = entity.level();
            BladeItemEntity e = new BladeItemEntity(SlashBlade.RegistryEvents.BladeItem, world);
            e.restoreFrom(entity);
            e.init();
            entity.discard();
            world.addFreshEntity(e);
        }
        return false;
    }

    @Override
    public int getEntityLifespan(ItemStack itemStack, Level world) {
        return super.getEntityLifespan(itemStack, world);// Short.MAX_VALUE;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {

        consumer.accept(new IClientItemExtensions() {
            final BlockEntityWithoutLevelRenderer renderer = new SlashBladeTEISR(
                    Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                    Minecraft.getInstance().getEntityModels());

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return renderer;
            }
        });

        super.initializeClient(consumer);
    }
}
