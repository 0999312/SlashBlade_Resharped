package mods.flammpfeil.slashblade.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;

@Cancelable
public class BladeMotionEvent extends Event {
    private final LivingEntity entity;

    private ResourceLocation combo;

    private long actionTime;

    public BladeMotionEvent(LivingEntity entity, ResourceLocation combo) {
        this(entity, combo, 0L);
    }

    public BladeMotionEvent(LivingEntity entity, ResourceLocation combo, long actionTime) {
        this.entity = entity;
        this.combo = combo;
        this.actionTime = actionTime;
    }

    public long getActionTime() {
        return this.actionTime;
    }

    public void setActionTime(long actionTime) {
        this.actionTime = actionTime;
    }

    public LivingEntity getEntity() {
        return entity;
    }

    public ResourceLocation getCombo() {
        return this.combo;
    }

    public void setCombo(ResourceLocation combo) {
        this.combo = combo;
    }

}
