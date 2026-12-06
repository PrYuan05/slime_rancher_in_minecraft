package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.economy.RefineryRecipeRegistry;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Interactive Large Refinery BlockEntity!
 * Stores deposited Plorts & resources (fed via Vacpack shots or direct right-click),
 * and crafts Vacpack upgrades, Ranch Devices, Slime Toys & Fashion Accessories by consuming
 * BOTH stored Refinery materials AND Emerald Pouch currency!
 */
public class RefineryBlockEntity extends BlockEntity {
    private final Map<String, Integer> storedMaterials = new LinkedHashMap<>();

    public RefineryBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.REFINERY.get(), pos, state);
    }

    public void depositMaterial(String itemId, int count) {
        if (itemId == null || itemId.isEmpty() || count <= 0) return;
        storedMaterials.merge(itemId, count, Integer::sum);
        setChanged();
        syncToClients();
    }

    /** Stored plorts are shown in the refinery screen, so clients need them. */
    private void syncToClients() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** True if this is a Vacpack upgrade the player already has (or has maxed). */
    public static boolean alreadyOwned(RefineryRecipeRegistry.RefineryRecipe recipe, com.pryuan.mcslime.vacpack.VacpackInventoryModel vac) {
        return switch (recipe.rewardType()) {
            case VACPACK_WATER_TANK -> vac.hasWaterTank();
            case VACPACK_TANK_UPGRADE -> vac.getTankLevel() >= 3;
            case VACPACK_JETPACK -> vac.hasJetpack();
            case VACPACK_PULSE_WAVE -> vac.hasPulseWave();
            case VACPACK_COMPANION_WHISTLE -> vac.hasCompanionWhistle();
            default -> false;
        };
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    public Map<String, Integer> getStoredMaterials() {
        return Collections.unmodifiableMap(storedMaterials);
    }

    public int getStoredCount(String itemId) {
        return storedMaterials.getOrDefault(itemId, 0);
    }

    public boolean craftRecipe(Player player, String recipeId) {
        RefineryRecipeRegistry.RefineryRecipe recipe = RefineryRecipeRegistry.byId(recipeId);
        if (recipe == null) return false;

        EmeraldPouchModel pouch = player.getData(McSlimeAttachments.EMERALD_POUCH);
        if (alreadyOwned(recipe, player.getData(McSlimeAttachments.VACPACK_DATA))) {
            player.sendOverlayMessage(Component.translatable("gui.mcslime.refinery.owned"));
            return false;
        }
        if (!recipe.consume(storedMaterials, pouch)) {
            player.sendOverlayMessage(Component.literal("Not enough Refinery plorts or Emerald Pouch balance!"));
            return false;
        }

        var vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        switch (recipe.rewardType()) {
            case VACPACK_WATER_TANK -> vac.setHasWaterTank(true);
            case VACPACK_TANK_UPGRADE -> {
                vac.setTankLevel(vac.getTankLevel() + 1);
                com.pryuan.mcslime.vacpack.VacHotbar.refreshSlotCaps(player);
            }
            case VACPACK_JETPACK -> vac.setHasJetpack(true);
            case VACPACK_PULSE_WAVE -> vac.setHasPulseWave(true);
            case VACPACK_COMPANION_WHISTLE -> vac.setHasCompanionWhistle(true);
            case ITEM -> {
                Item rewardItem = BuiltInRegistries.ITEM.getValue(Identifier.parse(recipe.rewardItemId()));
                if (rewardItem != null) {
                    player.addItem(new ItemStack(rewardItem, recipe.rewardCount()));
                }
            }
        }

        player.syncData(McSlimeAttachments.EMERALD_POUCH);
        player.syncData(McSlimeAttachments.VACPACK_DATA);
        setChanged();
        syncToClients();
        if (level != null) {
            level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.REFINERY_CRAFT.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        player.sendOverlayMessage(Component.literal("Refinery crafted: " + recipe.displayName() + "!"));
        return true;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ValueOutput matOut = out.child("StoredMaterials");
        // Serialize as parallel lists for clean ValueOutput compatibility
        StringBuilder sb = new StringBuilder();
        for (var e : storedMaterials.entrySet()) {
            if (!sb.isEmpty()) sb.append(";");
            sb.append(e.getKey()).append("=").append(e.getValue());
        }
        matOut.putString("Data", sb.toString());
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        storedMaterials.clear();
        String data = in.childOrEmpty("StoredMaterials").getStringOr("Data", "");
        if (!data.isEmpty()) {
            for (String token : data.split(";")) {
                String[] kv = token.split("=");
                if (kv.length == 2) {
                    try {
                        storedMaterials.put(kv[0], Integer.parseInt(kv[1]));
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
    }
}
