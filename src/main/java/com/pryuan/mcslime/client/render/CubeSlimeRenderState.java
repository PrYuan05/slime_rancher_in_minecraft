package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class CubeSlimeRenderState extends LivingEntityRenderState {
    public SlimeSpecies species = SlimeSpecies.PINK;
    public SlimeSpecies secondarySpecies = null;
    public boolean isRadiant = false;
    public SlimeExpression expression = SlimeExpression.NEUTRAL;
    public float squish = 0.0F;
    public float visualScale = 1.0F;
    public boolean isTarr = false;
    public String chickenVariant = "hen_hen";
    /** Vacpack suction look (1 / 1 / 0 = not being pulled). */
    public float vacShrink = 1.0F;
    public float vacStretch = 1.0F;
    public float vacSpin = 0.0F;
    public boolean isNight = false;
    /** Liquid slimes: 0 = still .. 1 = sliding, and the crawl-wave phase. */
    public float glide = 0.0F;
    public float glidePhase = 0.0F;
    public boolean isPetrified = false;
    public boolean twinBlue = false;
    public float twinBlend = 0.0F;
    /** 0..1: Ringtail sunlight stiffening progress (render a growing stone coat). */
    public float petrifyProg = 0.0F;
    /** Fire: flame doused by water (hide the flame mantle). */
    public boolean fireOut = false;
    /** Tangle pod on the flower: 0 none, 1 fruit, 2 veggie, 3 meat. */
    public int tangleBud = 0;
    public final net.minecraft.client.renderer.item.ItemStackRenderState tanglePodItem = new net.minecraft.client.renderer.item.ItemStackRenderState();
    /** Eating: ticks since the gulp started (-1 = not eating) and the swallowed food. */
    public float gulpT = -1.0F;
    public final net.minecraft.client.renderer.item.ItemStackRenderState gulpItem = new net.minecraft.client.renderer.item.ItemStackRenderState();
    public SlimeBodyMesh.Params shellParams = null;
    public SlimeBodyMesh.Params coreParams = null;
    public float bodySquash01 = 0.0F;
    public SlimeBodyMesh.Frame bodyFrame = null;
    public SlimeBodyMesh.FaceSurface faceSurface = null;   // 每隻一份，臉貼到外殼上的點每幀只算一次
    public SlimeFace.FaceParams faceParams = SlimeFace.Expr.NEUTRAL.params;
    public double faceDistSq = 0.0D;
    public float tarrBiteOpen = 0.0F;
    public java.util.List<QuantumTrail.View> quantumGhosts = java.util.List.of();   // Partner：Quantum 殘影
    /** Smooth remaining skill animation ticks (0 = inactive). */
    public float skillDervish = 0.0F;
    public float skillBoom = 0.0F;
    public float boomGlow = 0.0F;   // Boom 裂紋發光 0..1（爆炸前漸亮＋閃爍、爆炸當下最亮；平常 0）
    public float boomChar = 0.0F;   // Boom 爆炸後焦黑 0..1
    public float skillRockRoll = 0.0F;
    public float skillAnglerFlash = 0.0F;
    public float skillTangleVine = 0.0F;
    /** Tangle 藤蔓抓取：長出來的比例（0 = 沒有）、根和尖端（相對史萊姆位置，世界方向）、纏繞半徑。 */
    public float tangleGrow = 0.0F, tangleWrapR = 0.25F;
    public boolean tangleWrap = false;
    public final float[] tangleRoot = new float[3], tangleTip = new float[3];
    public float skillTabbyWiggle = 0.0F;
    public float skillSaberRoar = 0.0F;
    public float skillTwinHop = 0.0F;
    public float skillHyperCharge = 0.0F;
    public boolean hyperFlying = false;
    public float skillFlutterCalm = 0.0F;
}
