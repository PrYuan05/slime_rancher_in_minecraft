package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.slime.FashionAccessory;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class CubeSlimeRenderState extends LivingEntityRenderState {
    public SlimeSpecies species = SlimeSpecies.PINK;
    public SlimeSpecies secondarySpecies = null;
    public boolean isRadiant = false;
    public SlimeExpression expression = SlimeExpression.NEUTRAL;
    public FashionAccessory accessory = FashionAccessory.NONE;
    public float squish = 0.0F;
    public float visualScale = 1.0F;
    public boolean isTarr = false;
    public String chickenVariant = "hen_hen";
    /** Vacpack suction look (1 / 1 / 0 = not being pulled). */
    public float vacShrink = 1.0F;
    public float vacStretch = 1.0F;
    public float vacSpin = 0.0F;
    public boolean isNight = false;
    /** Eating: ticks since the gulp started (-1 = not eating) and the swallowed food. */
    public float gulpT = -1.0F;
    public final net.minecraft.client.renderer.item.ItemStackRenderState gulpItem = new net.minecraft.client.renderer.item.ItemStackRenderState();
    public SlimeBodyMesh.Params shellParams = null;
    public SlimeBodyMesh.Params coreParams = null;
    public float bodySquash01 = 0.0F;
    public SlimeBodyMesh.Frame bodyFrame = null;
    public SlimeFace.FaceParams faceParams = SlimeFace.Expr.NEUTRAL.params;
    public double faceDistSq = 0.0D;
    public float tarrBiteOpen = 0.0F;
    public java.util.List<QuantumTrail.View> quantumGhosts = java.util.List.of();   // Partner：Quantum 殘影
}
