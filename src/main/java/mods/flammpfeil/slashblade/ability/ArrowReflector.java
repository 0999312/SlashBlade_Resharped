package mods.flammpfeil.slashblade.ability;

import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TargetSelector;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;

public class ArrowReflector {

    static public boolean isMatch(Entity arrow, Entity attacker) {
        if (arrow == null) {
            return false;
        }
        return arrow instanceof Projectile;
    }

    static public void doReflect(Entity arrow, Entity attacker) {
        if (!isMatch(arrow, attacker)) {
            return;
        }

        arrow.hurtMarked = true;
        if (attacker != null) {
            Vec3 dir = attacker.getLookAngle();

            do {
                if (!(attacker instanceof LivingEntity living)) {
                    break;
                }

                ItemStack stack = living.getMainHandItem();

                if (stack.isEmpty()) {
                    break;
                }
                if (!(stack.getItem() instanceof ItemSlashBlade)) {
                    break;
                }

                // LazyOptional.map 内部是 Optional.of(...)，mapper 返回 null 会 NPE（无锁定目标时 getTargetEntity 就是 null）
                Entity target = null;
                ISlashBladeState bladeState = stack.getCapability(ItemSlashBlade.BLADESTATE).orElse(null);
                if (bladeState != null) {
                    target = bladeState.getTargetEntity(living.level());
                }
                // 反射方向：由箭矢指向目标（或玩家视线前方 10 格的点），1.21.1 修正了反向相减的问题
                if (target != null) {
                    dir = target.getEyePosition(1.0f).subtract(arrow.position()).normalize();
                } else {
                    dir = living.getEyePosition(1.0f).add(living.getLookAngle().scale(10)).subtract(arrow.position())
                            .normalize();
                }

            } while (false);

            ((Projectile) arrow).shoot(dir.x, dir.y, dir.z, 3.5f, 0.2f);

            if (arrow instanceof AbstractArrow) {
                ((AbstractArrow) arrow).setCritArrow(true);
            }

        }
    }

    static public void doTicks(LivingEntity attacker) {

        ItemStack stack = attacker.getMainHandItem();

        if (stack.isEmpty()) {
            return;
        }
        if (!(stack.getItem() instanceof ItemSlashBlade)) {
            return;
        }

        stack.getCapability(ItemSlashBlade.BLADESTATE).ifPresent(s -> {
            int ticks = attacker.getTicksUsingItem();

            if (ticks == 0) {
                return;
            }

            ResourceLocation old = s.getComboSeq();
            ResourceLocation current = s.resolvCurrentComboState(attacker);
            ComboState currentCS = ComboStateRegistry.REGISTRY.get().getValue(current) != null
                    ? ComboStateRegistry.REGISTRY.get().getValue(current)
                    : ComboStateRegistry.NONE.get();
            if (!old.equals(current)) {
                // 超时补偿应取「上一式」的 timeout（1.21.1 用 oldCS = REGISTRY.get(old)）
                ComboState oldCS = ComboStateRegistry.REGISTRY.get().getValue(old);
                if (oldCS != null) {
                    ticks -= (int) TimeValueHelper.getTicksFromMSec(oldCS.getTimeoutMS());
                }
            }

            double period = 0;
            if (currentCS != null) {
                period = TimeValueHelper.getTicksFromFrames(currentCS.getEndFrame() - currentCS.getStartFrame())
                        * (1.0f / currentCS.getSpeed());
            }

            if (ticks < period) {
                List<Entity> founds = TargetSelector.getReflectableEntitiesWithinAABB(attacker);

                founds.stream().filter(e -> (e instanceof Projectile) && !Objects.equals(((Projectile) e).getOwner(), attacker))
                        .forEach(e -> doReflect(e, attacker));
            }
        });

    }

}
