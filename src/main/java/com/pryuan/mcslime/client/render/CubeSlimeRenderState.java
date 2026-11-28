package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.slime.FashionAccessory;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class CubeSlimeRenderState extends LivingEntityRenderState {
    public SlimeSpecies species = SlimeSpecies.PINK;
    public SlimeSpecies secondarySpecies = null;
    public boolean isRadiant = false;
    public SlimeExpression expression = SlimeExpression.HAPPY;
    public FashionAccessory accessory = FashionAccessory.NONE;
    public float squish = 0.0F;
    public float visualScale = 1.0F;
    public boolean isTarr = false;
    public String chickenVariant = "hen_hen";
}
