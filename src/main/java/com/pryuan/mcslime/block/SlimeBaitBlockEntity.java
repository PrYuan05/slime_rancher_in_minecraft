package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.slime.SlimeDiet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * BlockEntity for {@link SlimeBaitBlock}: attracts slimes matching the loaded diet within 16 blocks.
 */
public class SlimeBaitBlockEntity extends BlockEntity {
    private String dietFilter = "ANY"; // ANY, FRUIT, VEGGIE, MEAT

    public SlimeBaitBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.SLIME_BAIT.get(), pos, state);
    }

    public String getDietFilter() {
        return dietFilter;
    }

    public void setDietFilter(String dietFilter) {
        this.dietFilter = dietFilter == null ? "ANY" : dietFilter;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SlimeBaitBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if ((sl.getGameTime() + pos.asLong()) % 20L != 0L) return;
        if (state.hasProperty(SlimeBaitBlock.FOOD)) {   // 外觀（food 狀態）和 dietFilter 對齊
            SlimeBaitBlock.BaitFood shown = state.getValue(SlimeBaitBlock.FOOD);
            if ("ANY".equals(be.dietFilter) && shown != SlimeBaitBlock.BaitFood.NONE) {
                be.setDietFilter(shown.name());   // 用指令或結構放的、已經有食物的誘餌
            } else if (!"ANY".equals(be.dietFilter) && shown != SlimeBaitBlock.BaitFood.fromFilter(be.dietFilter)) {
                sl.setBlock(pos, state.setValue(SlimeBaitBlock.FOOD, SlimeBaitBlock.BaitFood.fromFilter(be.dietFilter)),
                        net.minecraft.world.level.block.Block.UPDATE_ALL);   // 舊存檔：外觀跟上已放的食物
            }
        }

        Vec3 target = Vec3.atCenterOf(pos).add(0, 0.4, 0);
        AABB box = new AABB(pos).inflate(16.0D, 6.0D, 16.0D);
        List<BaseSlimeEntity> slimes = sl.getEntitiesOfClass(BaseSlimeEntity.class, box, s -> matchesDiet(be.dietFilter, s));

        for (BaseSlimeEntity slime : slimes) {
            double distSq = slime.distanceToSqr(target);
            if (distSq > 3.0D && distSq <= 256.0D) {
                Vec3 dir = target.subtract(slime.position()).normalize();
                slime.setDeltaMovement(slime.getDeltaMovement().add(dir.x * 0.08, 0.04, dir.z * 0.08));
                slime.getNavigation().moveTo(target.x, target.y, target.z, 1.1D);
            }
        }
        if (!slimes.isEmpty() && sl.getRandom().nextInt(3) == 0) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.x, target.y + 0.4, target.z, 3, 0.3, 0.2, 0.3, 0.02);
        }
    }

    public static boolean matchesDiet(String filter, BaseSlimeEntity slime) {
        if (filter == null || "ANY".equals(filter)) return true;
        SlimeDiet diet = slime.getSpecies().getDiet();
        if (diet == SlimeDiet.OMNIVORE) return true;
        return switch (filter) {
            case "FRUIT" -> diet == SlimeDiet.FRUIT;
            case "VEGGIE" -> diet == SlimeDiet.VEGGIE;
            case "MEAT" -> diet == SlimeDiet.MEAT;
            default -> true;
        };
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("dietFilter", dietFilter);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        dietFilter = input.getStringOr("dietFilter", "ANY");
    }
}
