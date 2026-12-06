package com.pryuan.mcslime.item;

import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class SlimeToyItem extends Item {
    private final String toyId;

    public SlimeToyItem(String toyId, Properties properties) {
        super(properties.stacksTo(16));
        this.toyId = toyId;
    }

    public String getToyId() {
        return toyId;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level instanceof ServerLevel serverLevel) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            SlimeToyEntity toy = McSlimeEntities.SLIME_TOY.get().create(serverLevel, EntitySpawnReason.SPAWN_ITEM_USE);
            if (toy != null) {
                toy.setToyId(toyId);
                toy.setPos(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5);
                serverLevel.addFreshEntity(toy);
                toy.playSound(com.pryuan.mcslime.registry.McSlimeSounds.toyHit(toyId), 0.8F, 1.0F);
                if (context.getPlayer() != null && !context.getPlayer().getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}
