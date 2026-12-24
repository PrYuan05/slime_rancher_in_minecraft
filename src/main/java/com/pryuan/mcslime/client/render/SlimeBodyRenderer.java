package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.WeakHashMap;

/**
 * Deformable jelly body + parametric vector face renderer for Slimes (MCSLIME_ART_SPEC §2.6 + §2.6A):
 * - order 0: Core (RenderTypes.entityCutout)
 * - order 1: Shell (RenderTypes.entityTranslucent)
 * - order 2: Sheen (RenderTypes.entityTranslucentCull)
 * - order 3: Vector Face (RenderTypes.entityTranslucent(WHITE), wrapped onto deformed shell via SlimeBodyMesh.facePoint)
 * - order 4: Night/Radiant Rim Halo (RenderTypes.eyes(WHITE), depthWrite = false)
 */
public class SlimeBodyRenderer<T extends BaseSlimeEntity> extends EntityRenderer<T, CubeSlimeRenderState> {
    /** Boom 裂紋發光層（paint_boom_cubemap.py 從 SR2 boomslime_cracks cubemap 投影）。 */
    static final net.minecraft.resources.Identifier BOOM_CORE_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/boom_slime_core.png");
    static final net.minecraft.resources.Identifier BOOM_CRACK_GLOW_TEX = com.pryuan.mcslime.McSlimeMod.id("textures/entity/slime/boom_slime_cracks_glow.png");

    /** Hyper 的眼睛往外推多少格才會在墨鏡鏡片前面（鏡片離身體 0.55，身體在那一帶比靜止球面再凹一點）。 */
    private static final float HYPER_EYE_LIFT = 0.9F;
    /** Hyper 身體法線往上偏的量（1.0：朝下的面也接近側面的亮度）。 */
    private static final float HYPER_BODY_UP = 1.0F;

    private static final class ClientAnimHolder {
        final SlimeBodyMesh.BodyAnim anim = new SlimeBodyMesh.BodyAnim();
        final SlimeBodyMesh.Frame frame = new SlimeBodyMesh.Frame();
        final SlimeBodyMesh.FaceSurface faceSurface = new SlimeBodyMesh.FaceSurface();
        final SlimeFace.State face = new SlimeFace.State();
        float glide = 0.0F;
        float twinBlend = -1.0F;
        long twinNanos = -1L;
        int lastAnticipateSeq = 0;
        long lastNanos = -1L;
    }

    private static final WeakHashMap<BaseSlimeEntity, ClientAnimHolder> ANIMS = new WeakHashMap<>();
    private static boolean debugHoldLand = false;
    private static boolean debugSnapFace = false;

    /**
     * 客戶端的 onGround 只在收到移動封包時更新：靜止不動（NoAI、展示用、站著發呆）的史萊姆會一直被當成在空中，
     * 身體就一直是空中拉長的樣子。所以垂直沒在動、腳下 0.06 格內有碰撞時，也算在地面。
     */
    static boolean isGrounded(BaseSlimeEntity entity) {
        if (entity.onGround()) return true;
        if (Math.abs(entity.getY() - entity.yo) > 1.0E-3) return false;
        return !entity.level().noCollision(entity, entity.getBoundingBox().move(0.0D, -0.06D, 0.0D));
    }

    public static void debugSetHoldLand(BaseSlimeEntity entity, boolean hold) {
        debugHoldLand = hold;
        if (hold) {
            ClientAnimHolder holder = ANIMS.get(entity);
            if (holder != null) {
                holder.anim.land();
                holder.lastNanos = System.nanoTime();
            }
        }
    }

    public static void debugSetSnapFace(boolean snap) {
        debugSnapFace = snap;
    }

    private final net.minecraft.client.renderer.item.ItemModelResolver itemModelResolver;

    public SlimeBodyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
        this.shadowRadius = 0.42F;
    }

    @Override
    public CubeSlimeRenderState createRenderState() {
        return new CubeSlimeRenderState();
    }

    @Override
    public void extractRenderState(T entity, CubeSlimeRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.species = entity.getSpecies();
        state.secondarySpecies = (entity instanceof LargoSlimeEntity largo) ? largo.getSecondarySpecies() : null;
        state.isRadiant = entity.isRadiant();
        state.expression = entity.getExpression();
        state.bodyRot = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        state.scale = entity.getScale();
        state.visualScale = 1.0F; // LargoSlimeEntity already has Attributes.SCALE = 1.85D
        state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
        com.pryuan.mcslime.vacpack.VacSuction.Look vacLook = com.pryuan.mcslime.vacpack.VacSuction.look(
                entity.level(), entity.getVacPullerId(), entity, partialTick, entity.tickCount + partialTick);
        state.vacShrink = vacLook.shrink();
        state.vacStretch = vacLook.stretch();
        state.vacSpin = vacLook.spinDeg();
        state.isNight = entity.level().isDarkOutside();
        if (entity.isLiquid()) {
            ClientAnimHolder gh = ANIMS.computeIfAbsent(entity, k -> new ClientAnimHolder());
            float speed = (float) Math.hypot(entity.getX() - entity.xo, entity.getZ() - entity.zo);
            float target = Mth.clamp(speed / 0.05F, 0.0F, 1.0F);
            gh.glide += (target - gh.glide) * 0.12F;
            state.glide = gh.glide;
            state.glidePhase = (entity.tickCount + partialTick) * 0.35F;
        } else {
            state.glide = 0.0F;
        }
        state.isPetrified = entity.isPetrified();
        state.twinBlue = entity.isTwinBlue();
        if (entity.hasSpecies(com.pryuan.mcslime.slime.SlimeSpecies.TWIN)) {
            ClientAnimHolder th = ANIMS.computeIfAbsent(entity, k -> new ClientAnimHolder());
            float tgt = state.twinBlue ? 1.0F : 0.0F;
            long now = now();
            if (th.twinBlend < 0.0F) th.twinBlend = tgt;
            float dt = th.twinNanos < 0 ? 0.0F : Math.min(0.1F, (now - th.twinNanos) / 1.0e9F);
            th.twinNanos = now;
            float step = dt / 0.9F; // ~0.9 s crossfade
            th.twinBlend = th.twinBlend < tgt ? Math.min(tgt, th.twinBlend + step) : Math.max(tgt, th.twinBlend - step);
            state.twinBlend = th.twinBlend;
        }
        state.petrifyProg = entity.getPetrifyProgress01();
        state.fireOut = !entity.isFireLit();
        state.tangleBud = entity.getTangleBud();
        net.minecraft.world.item.ItemStack pod = entity.getTanglePodItem();
        if (pod.isEmpty()) state.tanglePodItem.clear();
        else itemModelResolver.updateForNonLiving(state.tanglePodItem, pod, net.minecraft.world.item.ItemDisplayContext.GROUND, entity);
        net.minecraft.world.item.ItemStack gulp = entity.getGulpItem();
        if (!gulp.isEmpty() && entity.clientGulpStart >= 0) {
            state.gulpT = Math.max(0.0F, entity.tickCount - entity.clientGulpStart + partialTick);
            itemModelResolver.updateForNonLiving(state.gulpItem, gulp, net.minecraft.world.item.ItemDisplayContext.GROUND, entity);
        } else {
            state.gulpT = -1.0F;
            state.gulpItem.clear();
        }
        boolean quantumTrail = state.species == com.pryuan.mcslime.slime.SlimeSpecies.QUANTUM
                || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.QUANTUM;
        state.quantumGhosts = quantumTrail
                ? QuantumTrail.update(entity, state.x, state.y, state.z, state.bodyRot, (entity.tickCount + partialTick) / 20.0F)
                : java.util.List.of();
        state.skillDervish = entity.clientDervishTicks > 0 ? Math.max(0.0F, entity.clientDervishTicks - partialTick) : 0.0F;
        state.skillBoom = entity.clientBoomTicks > 0 ? Math.max(0.0F, entity.clientBoomTicks - partialTick) : 0.0F;
        {   // Boom：平常裂紋暗橘不發光；快爆炸時 1.5 秒內漸亮、閃爍；爆炸後焦黑幾秒再恢復
            float g = 0.0F;
            if (entity.clientBoomChargeTicks > 0) {
                float c01 = 1.0F - Math.max(0.0F, entity.clientBoomChargeTicks - partialTick) / com.pryuan.mcslime.entity.slime.BaseSlimeEntity.BOOM_CHARGE_TICKS;
                float age = entity.tickCount + partialTick;
                g = (float) Math.pow(c01, 0.8) * (0.72F + 0.28F * Mth.sin(age * (1.6F + 2.4F * c01)));   // 第 15 輪 c01^1.6 太晚才亮
            }
            if (state.skillBoom > 0.01F) g = Math.max(g, state.skillBoom / 22.0F);
            // 使用者「稍微熄火不用那麼深色」（附 SR2 爆炸完的圖：身體還是亮的）：爆炸後只是稍微暗一點
            state.boomChar = entity.clientPostBoomTicks > 0 ? Mth.clamp((entity.clientPostBoomTicks - partialTick) / 30.0F, 0.0F, 1.0F) : 0.0F;
            // 使用者（附 SR2 圖）：「這是平常的狀況，熄掉才會變棕色花紋」：平常裂紋就是亮黃（0.72），快爆炸再更亮、閃爍；
            // 爆炸後熄掉（boomChar=1）只剩貼圖上的棕色裂紋，焦黑褪掉時再慢慢亮回來
            if (entity.hasSpecies(com.pryuan.mcslime.slime.SlimeSpecies.BOOM) && state.skillBoom <= 0.01F)
                g = Math.max(0.72F * (1.0F - 0.5F * state.boomChar), 0.72F + 0.28F * g);
            if (state.boomChar > 0.01F && state.skillBoom <= 0.01F) g = Math.min(g, 0.72F * (1.0F - 0.5F * state.boomChar));   // 稍微熄火：裂紋降到一半
            state.boomGlow = Mth.clamp(g, 0.0F, 1.0F);
        }
        state.skillRockRoll = entity.clientRockRollTicks > 0 ? Math.max(0.0F, entity.clientRockRollTicks - partialTick) : 0.0F;
        state.skillAnglerFlash = entity.clientAnglerFlashTicks > 0 ? Math.max(0.0F, entity.clientAnglerFlashTicks - partialTick) : 0.0F;
        state.skillTangleVine = entity.clientTangleVineTicks > 0 ? Math.max(0.0F, entity.clientTangleVineTicks - partialTick) : 0.0F;
        state.tangleGrow = 0.0F;
        state.tangleWrap = false;
        if (entity.clientTangleRoot != null && (entity.clientTangleGrabId >= 0 || entity.clientTangleRetract > 0)) {
            net.minecraft.world.phys.Vec3 tip = entity.clientTangleLastTip;
            if (entity.clientTangleGrabId >= 0) {
                net.minecraft.world.entity.Entity tg = entity.level().getEntity(entity.clientTangleGrabId);
                if (tg != null) {
                    tip = tg.getPosition(partialTick).add(0.0D, tg.getBbHeight() * 0.35D, 0.0D);
                    entity.clientTangleLastTip = tip;
                    state.tangleWrapR = Math.max(0.16F, tg.getBbWidth() * 0.62F);
                }
                state.tangleGrow = Mth.clamp((entity.clientTangleGrabTicks + partialTick)
                        / (float) com.pryuan.mcslime.entity.slime.SlimeAbilities.TANGLE_RISE, 0.0F, 1.0F);
                state.tangleWrap = true;
            } else {
                state.tangleGrow = Mth.clamp((entity.clientTangleRetract - partialTick)
                        / (float) com.pryuan.mcslime.entity.slime.SlimeAbilities.TANGLE_RETRACT, 0.0F, 1.0F);
            }
            if (tip == null) tip = entity.clientTangleRoot;
            net.minecraft.world.phys.Vec3 r0 = entity.clientTangleRoot;
            state.tangleRoot[0] = (float) (r0.x - state.x); state.tangleRoot[1] = (float) (r0.y - state.y); state.tangleRoot[2] = (float) (r0.z - state.z);
            state.tangleTip[0] = (float) (tip.x - state.x); state.tangleTip[1] = (float) (tip.y - state.y); state.tangleTip[2] = (float) (tip.z - state.z);
        }
        state.skillTabbyWiggle = entity.clientTabbyWiggleTicks > 0 ? Math.max(0.0F, entity.clientTabbyWiggleTicks - partialTick) : 0.0F;
        state.skillSaberRoar = entity.clientSaberRoarTicks > 0 ? Math.max(0.0F, entity.clientSaberRoarTicks - partialTick) : 0.0F;
        state.skillTwinHop = entity.clientTwinHopTicks > 0 ? Math.max(0.0F, entity.clientTwinHopTicks - partialTick) : 0.0F;
        state.skillHyperCharge = entity.clientHyperChargeTicks > 0 ? Math.max(0.0F, entity.clientHyperChargeTicks - partialTick) : 0.0F;
        state.hyperFlying = entity.clientHyperFlightTicks > 0 && !entity.onGround();
        state.skillFlutterCalm = entity.clientFlutterCalmTicks > 0 ? Math.max(0.0F, entity.clientFlutterCalmTicks - partialTick) : 0.0F;

        ClientAnimHolder holder = ANIMS.computeIfAbsent(entity, k -> new ClientAnimHolder());
        long now = now();
        float dt = holder.lastNanos < 0L ? 0.0F : Math.min((now - holder.lastNanos) / 1.0e9F, 0.25F);
        holder.lastNanos = now;

        if (holder.lastAnticipateSeq != entity.clientAnticipateSeq) {
            holder.lastAnticipateSeq = entity.clientAnticipateSeq;
            holder.anim.anticipate();
        }
        if (state.isPetrified) {
            // Freeze jelly wobble completely when turned into a solid stone statue
            state.bodySquash01 = 0.0F;
            state.shellParams = SlimeBodyMesh.Params.REST;
            state.coreParams = SlimeBodyMesh.Params.REST;
        } else {
            if (debugHoldLand) {
                holder.anim.land();
            } else {
                holder.anim.update(dt, isGrounded(entity));
            }
            state.shellParams = holder.anim.shell();
            state.coreParams = holder.anim.core();
            if (state.shellParams.stretch() > 0 && !entity.level().noCollision(entity, entity.getBoundingBox().expandTowards(0.0D, 0.25D * entity.getBbHeight(), 0.0D))) {
                // 頭頂貼著天花板時不往上拉長（不然會穿進天花板），改成被頂住的扁一點
                SlimeBodyMesh.Params sp = state.shellParams, cp = state.coreParams;
                state.shellParams = new SlimeBodyMesh.Params(sp.sag() + 0.5F * sp.stretch(), 0.0F, sp.ground(), sp.t(), sp.wobble());
                state.coreParams = new SlimeBodyMesh.Params(cp.sag() + 0.5F * Math.max(cp.stretch(), 0.0F), Math.min(cp.stretch(), 0.0F), cp.ground(), cp.t(), cp.wobble());
            }
            state.bodySquash01 = holder.anim.squash01();
        }
        state.bodyFrame = holder.frame;
        state.faceSurface = holder.faceSurface;

        SlimeFace.Expr targetExpr = SlimeFace.Expr.from(state.expression);
        if (entity.clientPostBoomTicks > 0) targetExpr = SlimeFace.Expr.SURPRISED;   // SR2 face_default_postBoom：大圓眼＋小 O 嘴
        if (debugSnapFace) {
            state.faceParams = holder.face.snap(targetExpr, state.bodySquash01);
        } else {
            // Subtle gaze follow toward nearby client player (§2.6.3)
            float lookX = 0.0F;
            float lookY = 0.0F;
            Player viewer = Minecraft.getInstance().player;
            if (viewer != null && !entity.isNoAi()) {
                double dx = viewer.getX() - entity.getX();
                double dy = viewer.getEyeY() - (entity.getY() + 0.45D * state.visualScale);
                double dz = viewer.getZ() - entity.getZ();
                double distSq = dx * dx + dy * dy + dz * dz;
                state.faceDistSq = distSq;
                if (distSq > 0.04D && distSq < 64.0D) {
                    double yawToPlayer = Math.toDegrees(Math.atan2(-dx, dz));
                    float relYaw = Mth.wrapDegrees((float) yawToPlayer - state.bodyRot);
                    if (Math.abs(relYaw) < 75.0F) {
                        // Positive relYaw means viewer is to slime's left = viewer's right (positive fx)
                        lookX = Mth.clamp(-relYaw / 65.0F, -0.45F, 0.45F);
                        double horiz = Math.sqrt(dx * dx + dz * dz);
                        lookY = Mth.clamp((float) (dy / Math.max(horiz, 0.5D)) * 0.45F, -0.35F, 0.35F);
                    }
                }
            }
            state.faceParams = holder.face.update(targetExpr, state.bodySquash01, lookX, lookY);
        }
        // 使用者「他也很容易震驚」：附近爆炸、被吸塵槍吸住、被 Boom 炸到的史萊姆 → 震驚臉（同 SR2 postBoom）
        boolean shocked = entity.clientShockTicks > 0
                || (entity.hasSpecies(com.pryuan.mcslime.slime.SlimeSpecies.BOOM) && entity.getVacPullerId() >= 0);
        if (shocked) {
            // SR2 face_default_postBoom：大圓眼＋小小的 O 嘴（第 15 輪 SURPRISED 拍起來是張大嘴笑）
            float[] a = state.faceParams.arr();
            a[0] = Math.max(a[0] * 1.30F, 0.80F); a[1] = 1.0F; a[2] = 0.0F;   // 第 16 輪眼睛不夠大、嘴是扁的
            a[8] = 0.0F; a[9] = a[9] - 0.15F; a[10] = 0.82F; a[11] = 0.0F; a[12] = 0.0F; a[13] = 1.0F; a[14] = 1.90F;   // 圓 O 嘴（SlimeFace roundO）
            a[15] = 0.0F; a[16] = 0.0F; a[21] = 0.0F;
            state.faceParams = SlimeFace.FaceParams.of(a);
        }
        if (entity.clientPostBoomTicks > 0) {
            // SR2 Boom 爆炸完（使用者附圖）：@ 暈眩眼＋扁扁的小嘴（不是 O）
            float[] a = state.faceParams.arr();
            a[1] = 1.0F; a[2] = 0.0F; a[5] = 9.0F;   // glint 9 = 螺旋眼旗標（SlimeFace spiralEye）
            a[8] = 0.0F; a[10] = 0.45F; a[11] = 0.0F; a[12] = 0.0F; a[13] = 0.30F; a[14] = 1.40F;
            a[15] = 0.0F; a[16] = 0.0F; a[21] = 0.0F;
            state.faceParams = SlimeFace.FaceParams.of(a);
        }
    }

    /** 這隻史萊姆這一幀的臉曲面（同一幀裡臉的各層共用；沒有 holder 時臨時建一個）。 */
    static SlimeBodyMesh.FaceSurface faceSurface(CubeSlimeRenderState state, SlimeBodyMesh.Params shellP, SlimeBodyMesh.Shape shape, boolean far) {
        return (state.faceSurface != null ? state.faceSurface : new SlimeBodyMesh.FaceSurface()).begin(shellP, shape, far);
    }

    /**
     * 臉的貼花貼在哪個面上：[0] 臉，[1] 眼睛。野化的發光眼有八層，每一層都貼在同一套平面上，才不會互相穿插。
     * 戴 Hyper 墨鏡的：平常的眼睛浮在鏡片前面；野化的整顆（含暗框）緊貼鏡片，像是隔著鏡片看到的（顏色見 SlimeFace.LENS_MIX）。
     */
    static SlimeFace.Surface[] faceSurfaces(SlimeBodyMesh.FaceSurface f, boolean saberFace, boolean hyperShades, float feral) {
        boolean wild = feral > 0.0F;
        SlimeFace.Surface face = wild ? f.facets(saberFace) : f.decal(saberFace, 0.0F);
        SlimeFace.Surface eyes = !hyperShades ? face
                : wild ? f.lens(saberFace, HYPER_EYE_LIFT, SlimeFace.smooth01(feral / 0.3F)) : f.decal(saberFace, HYPER_EYE_LIFT);
        return new SlimeFace.Surface[]{face, eyes};
    }

    /** 臉的貼花最多浮在外殼上多高（身體像素）：Saber 口吻、Hyper 墨鏡、Hunter 口鼻和薄片嘴比較高。 */
    static float faceLift(CubeSlimeRenderState state) {
        float lift = 0.25F;
        for (com.pryuan.mcslime.slime.SlimeSpecies sp : new com.pryuan.mcslime.slime.SlimeSpecies[]{state.species, state.secondarySpecies}) {
            if (sp == com.pryuan.mcslime.slime.SlimeSpecies.SABER || sp == com.pryuan.mcslime.slime.SlimeSpecies.HYPER) lift = Math.max(lift, 1.15F);
            else if (sp == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER) lift = Math.max(lift, 1.0F);   // 口鼻往前凸 0.95
        }
        return lift;
    }

    /**
     * 遠處的臉：大塊貼花只切 2×2（近處維持 4×4 原樣），頂點約少 4 倍（協調 #6 史萊姆太多會卡；使用者：近距離原樣、遠距離再改）。
     * 距離 &gt; 16 格 × 體型；Saber 不切粗（FaceSurface.farAllowed）。切粗後嘴、陰影多陷下去的量在這個距離
     * 小於 1080p 畫面的 1 個像素，也不會比近處更陷進身體（FaceLodGeometryTest 逐物種檢查）。
     */
    public static final double FACE_LOD_BLOCKS = 16.0D;
    /** 拍照比對用：-1 依距離、0 一律近處（4×4）、1 一律遠處（2×2）。 */
    public static int debugFaceLod = -1;

    private static long frozenNanos = 0L;

    /** 拍照比對用：true = 呼吸、眨眼停在這一刻（這些動畫跟真實時間走，tick freeze 停不住）。 */
    public static void debugFreezeTime(boolean on) { frozenNanos = on ? System.nanoTime() : 0L; }

    /** 動畫用的時間；平常就是 System.nanoTime()。 */
    static long now() { return frozenNanos != 0L ? frozenNanos : System.nanoTime(); }

    /** 拍照比對用：true = 照舊送出全部頂點（少送之前的樣子）。 */
    public static void debugSendAll(boolean on) { SlimeBodyMesh.Draw.debugSendAll = on; }

    /**
     * 遠處的身體和飾件用較少的面：距離 > 24 格 × 體型（和臉的細節同一個 24 格）。這個距離一隻史萊姆在 1080p 大約 25 個像素寬。
     */
    public static final double BODY_LOD_BLOCKS = 24.0D;
    /** 已經切到遠處的，要再靠近 6% 才切回來，站在邊界上不會一直來回跳。 */
    static final double LOD_RETURN = 0.94D;

    static boolean beyond(double distSq, double blocks, boolean wasFar) {
        double d = wasFar ? blocks * LOD_RETURN : blocks;
        return distSq > d * d;
    }

    /** 這隻的臉要不要用遠處的切法（faceFar 加上遲滯）。 */
    private static boolean faceFar(CubeSlimeRenderState state, double distSq, float scale) {
        SlimeBodyMesh.FaceSurface s = state.faceSurface;
        boolean far = faceFar(s != null && s.wasFar ? distSq / (LOD_RETURN * LOD_RETURN) : distSq, scale);
        if (s != null) s.wasFar = far;
        return far;
    }

    /** 臉的細節（SlimeFace.build 的 far）：24 格，加上遲滯。 */
    private static boolean facePlain(CubeSlimeRenderState state, double distSq) {
        SlimeBodyMesh.FaceSurface s = state.faceSurface;
        boolean far = beyond(distSq, 24.0D, s != null && s.wasPlain);
        if (s != null) s.wasPlain = far;
        return far;
    }

    static boolean faceFar(double distSq, float scale) {
        if (debugFaceLod >= 0) return debugFaceLod == 1;
        double d = FACE_LOD_BLOCKS * Math.max(scale, 0.01F);
        return distSq > d * d;
    }

    /**
     * 這隻史萊姆從哪裡看過來，決定哪些看不到的面可以不送（見 SlimeBodyMesh.Draw）。
     * @param world 真的在世界裡、鏡頭就在 pose 空間的原點。物品欄、圖鑑、手上拿的史萊姆 pose 不同，一律 false＝照舊全送。
     * @param outside 鏡頭離身體夠遠（不在身體或飾件裡面）
     * @param far 遠到身體和飾件可以用較少的面（BODY_LOD_BLOCKS）；物品欄、圖鑑一律 false
     */
    record View(boolean world, boolean outside, boolean far) {
        static final View UNKNOWN = new View(false, false, false);

        static View of(CubeSlimeRenderState state, PoseStack poseStack, CameraRenderState camera, double distSq, float scale, boolean wasFar) {
            org.joml.Matrix4f m = poseStack.last().pose();
            // 世界裡的實體：pose 只有「實體位置 − 鏡頭位置」的平移，沒有縮放和旋轉
            boolean world = near(m.m30(), state.x - camera.pos.x) && near(m.m31(), state.y - camera.pos.y) && near(m.m32(), state.z - camera.pos.z)
                    && near(m.m00(), 1) && near(m.m11(), 1) && near(m.m22(), 1) && near(m.m01(), 0) && near(m.m02(), 0) && near(m.m12(), 0);
            double r = 1.5D * scale + 0.5D;
            return new View(world, distSq > r * r, world && beyond(distSq, BODY_LOD_BLOCKS * Math.max(scale, 0.01F), wasFar) && !SlimeBodyMesh.Draw.debugSendAll);
        }

        /**
         * 臉上轉到身體背面、一定看不到的貼花先拿掉。不確定鏡頭在哪裡、鏡頭貼著身體，或開了「改良的透明」
         * （半透明外殼不寫深度，背面的臉會透過來）時照舊全部留著。
         */
        java.util.List<float[]> face(java.util.List<float[]> quads, SlimeBodyMesh.FaceSurface surf, PoseStack poseStack, float lift) {
            return canHideFace() ? surf.facing(quads, poseStack.last(), lift) : quads;
        }

        boolean canHideFace() {
            if (!world || !outside || SlimeBodyMesh.Draw.debugSendAll) return false;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            return mc == null || !mc.gameRenderer.useImprovedTransparency();
        }

        private static boolean near(double a, double b) { return Math.abs(a - b) < 1.0e-3D; }

        void layer(net.minecraft.client.renderer.OrderedSubmitNodeCollector to, PoseStack poseStack, net.minecraft.client.renderer.rendertype.RenderType type,
                   SubmitNodeCollector.CustomGeometryRenderer r) {
            final boolean w = world, o = outside, f = far;
            to.submitCustomGeometry(poseStack, type, (pose, vc) -> SlimeBodyMesh.Draw.layer(type, w, o, f, () -> r.render(pose, vc)));
        }
    }

    @Override
    protected float getShadowRadius(CubeSlimeRenderState state) {
        float sag = state.shellParams != null ? state.shellParams.sag() : SlimeBodyMesh.SAG0;
        return 0.40F * (1.0F + sag * 1.15F) * state.visualScale * state.scale * state.vacShrink;
    }

    @Override
    public void submit(CubeSlimeRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // 獵人隱身（維基：只看得到眼睛和嘴）：身體、耳朵、尾巴、鬍鬚都不畫；其他種族隱身照舊整隻看不見
        final boolean faceOnly = state.isInvisible && !state.isPetrified
                && (state.species == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER);
        if ((!state.isInvisible || faceOnly) && state.bodyFrame != null && state.shellParams != null && state.coreParams != null) {
            // Saber Largo（使用者：直接用 Saber 的模型，顏色用另一隻的）：不管 Saber 是主還是副，身體形狀、比例固定用 Saber，
            // 貼圖、光澤、臉的配色全用另一隻（colorSp），不跟 Saber 的暖褐混色
            final boolean saberLargo = state.secondarySpecies != null && state.secondarySpecies != state.species
                    && (state.species == com.pryuan.mcslime.slime.SlimeSpecies.SABER
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.SABER);
            final com.pryuan.mcslime.slime.SlimeSpecies colorSp = saberLargo && state.species == com.pryuan.mcslime.slime.SlimeSpecies.SABER
                    ? state.secondarySpecies : state.species;
            SlimeBodyMesh.Style bodyStyle = SlimeBodyMesh.Style.forSpecies(colorSp, state.isRadiant);
            final boolean goldMetal = colorSp == com.pryuan.mcslime.slime.SlimeSpecies.GOLD;   // 使用者：Gold 是不透明的金屬金
            if (colorSp == com.pryuan.mcslime.slime.SlimeSpecies.TWIN) {
                bodyStyle = bodyStyle.withTex(SlimeBodyMesh.TWIN_PINK_TEX);
            }
            SlimeBodyMesh.Style secStyle = (!saberLargo && state.secondarySpecies != null && state.secondarySpecies != state.species)
                    ? SlimeBodyMesh.Style.forSpecies(state.secondarySpecies, state.isRadiant)
                    : null;
            SlimeBodyMesh.Shape bodyShape = saberLargo ? SlimeBodyMesh.Shape.SABER : bodyStyle.shape();
            int overlay = state.hasRedOverlay
                    ? OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(true))
                    : LivingEntityRenderer.getOverlayCoords(state, 0.0F);
            float scale = state.visualScale * state.scale;
            float rotDeg = 180.0F - state.bodyRot + state.vacSpin;

            double cx = camera.pos.x - state.x;
            double cy = camera.pos.y - (state.y + 0.375D * scale);
            double cz = camera.pos.z - state.z;
            double distSq = cx * cx + cy * cy + cz * cz;
            final View view = View.of(state, poseStack, camera, distSq, scale, state.bodyFrame.far);
            state.bodyFrame.far = view.far();
            SlimeBodyMesh.Frame frame = state.bodyFrame.compute(state.shellParams, state.coreParams, bodyShape);

            SlimeFace.Palette facePal = SlimeFace.Palette.forSpecies(colorSp);
            boolean hasHoney = state.species == com.pryuan.mcslime.slime.SlimeSpecies.HONEY
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.HONEY;
            boolean hasPhosphor = state.species == com.pryuan.mcslime.slime.SlimeSpecies.PHOSPHOR
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.PHOSPHOR;
            boolean hasRad = state.species == com.pryuan.mcslime.slime.SlimeSpecies.RAD
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.RAD;
            boolean hasBoom = state.species == com.pryuan.mcslime.slime.SlimeSpecies.BOOM
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.BOOM;
            boolean hasFire = state.species == com.pryuan.mcslime.slime.SlimeSpecies.FIRE
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.FIRE;
            boolean hasSloomber = state.species == com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER;
            boolean hasQuantum = state.species == com.pryuan.mcslime.slime.SlimeSpecies.QUANTUM
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.QUANTUM;
            boolean hasTwin = state.species == com.pryuan.mcslime.slime.SlimeSpecies.TWIN
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.TWIN;
            boolean hasLuckyGlow = state.species == com.pryuan.mcslime.slime.SlimeSpecies.LUCKY
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.LUCKY;   // 使用者「lucky slime 又 white 又亮」（SR2 實機圖：近白、微微發光）
            boolean hasGlowingBody = hasPhosphor || hasRad || (hasBoom && state.boomGlow > 0.05F) || hasFire || hasSloomber || hasTwin || hasLuckyGlow;   // Boom 平常不發光（使用者）
            float sheenBoost = secStyle != null
                    ? Math.max(bodyStyle.sheenBoost(), secStyle.sheenBoost())
                    : bodyStyle.sheenBoost();
            float[] sheenRgb = secStyle != null
                    ? blendRgb(bodyStyle.sheenRgb(), secStyle.sheenRgb(), 0.55F)
                    : bodyStyle.sheenRgb();
            float[] bounceRgb = secStyle != null
                    ? blendRgb(bodyStyle.bounceRgb(), secStyle.bounceRgb(), 0.65F)
                    : bodyStyle.bounceRgb();
            float[] haloRgb = secStyle != null
                    ? blendRgb(bodyStyle.haloRgb(), secStyle.haloRgb(), 0.50F)
                    : bodyStyle.haloRgb();
            boolean glossy = sheenBoost > 1.01F;

            int emission = state.isRadiant ? 14 : (hasGlowingBody ? (state.isNight ? 14 : 9) : (state.isNight ? 8 : (glossy ? 5 : 0)));
            int bodyLight = emission > 0
                    ? net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, emission)
                    : state.lightCoords;
            int coreLight = (hasGlowingBody || state.species == com.pryuan.mcslime.slime.SlimeSpecies.BOOM)   // Boom 的燃料內核一直亮（稍微熄火也亮著）
                    ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT
                    : bodyLight;
            int sheenLight = glossy
                    ? net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(bodyLight, 15)
                    : bodyLight;

            // Vacpack suction: shrink toward the nozzle, stretched tall (narrower) and spinning
            final com.pryuan.mcslime.slime.SlimeSpecies shapeSp = saberLargo ? com.pryuan.mcslime.slime.SlimeSpecies.SABER : state.species;
            float sxz = scale * SlimeTraitMeshes.speciesScaleXZ(shapeSp) * state.vacShrink / (float) Math.sqrt(state.vacStretch);
            float sy  = scale * SlimeTraitMeshes.speciesScaleY(shapeSp) * state.vacShrink * state.vacStretch;
            float animSec = state.ageInTicks / 20.0F;

            // Eating: gulp (squash) -> swell up with the food inside -> deflate and spit the plort out
            float[] gulpScale = gulpBody(state.gulpT);
            sxz *= gulpScale[0];
            sy *= gulpScale[1];

            // Species skill body deformations (Boom swell, Sloomber sleepy breathing, Saber roar chest puff)
            if (state.skillBoom > 0.01F) {
                float bt = 1.0F - Mth.clamp(state.skillBoom / 22.0F, 0.0F, 1.0F);
                float puff = 1.0F + 0.24F * Mth.sin(bt * Mth.PI);
                sxz *= puff;
                sy *= puff;
            }
            if (state.skillDervish > 0.01F) {
                // Dervish 轉的時候身體被甩扁、邊緣波動（軟的在轉）
                float dk = Mth.sin((1.0F - Mth.clamp(state.skillDervish / 42.0F, 0.0F, 1.0F)) * Mth.PI);
                sxz *= 1.0F + dk * (0.11F + 0.04F * Mth.sin(animSec * 14.0F));
                sy *= 1.0F - dk * (0.13F + 0.03F * Mth.sin(animSec * 14.0F + 1.3F));
            }
            if (state.skillHyperCharge > 0.01F) {
                // Hyper winding up: squats down lower and lower while it trembles
                float ct = 1.0F - Mth.clamp(state.skillHyperCharge / 14.0F, 0.0F, 1.0F);
                float jit = Mth.sin(state.ageInTicks * 3.1F) * 0.05F * (0.4F + ct);
                sxz *= (1.0F + 0.18F * ct + jit);
                sy *= (1.0F - 0.26F * ct - jit);
            } else if (state.hyperFlying) {
                sxz *= 0.90F;   // stretched out like a bullet while it flies
                sy *= 1.16F;
            }
            if (state.skillSaberRoar > 0.01F) {
                float st = Mth.sin((1.0F - Mth.clamp(state.skillSaberRoar / 18.0F, 0.0F, 1.0F)) * Mth.PI);
                sxz *= (1.0F + 0.14F * st);
                sy *= (1.0F + 0.10F * st);
            }
            if (hasSloomber && state.expression == com.pryuan.mcslime.slime.SlimeExpression.SLEEPING) {
                float breath = 0.045F * Mth.sin(animSec * 2.2F);
                sxz *= (1.0F + breath);
                sy *= (1.0F - breath * 0.8F);
            }
            if (!faceOnly && state.gulpT >= 0.0F && state.gulpT < com.pryuan.mcslime.entity.slime.BaseSlimeEntity.GULP_SPIT_AT && !state.gulpItem.isEmpty()) {
                float t = state.gulpT;
                float in = Mth.clamp(t / 7.0F, 0.0F, 1.0F);
                float ease = 1.0F - (1.0F - in) * (1.0F - in);
                float dissolve = Mth.clamp((t - 7.0F) / 17.0F, 0.0F, 1.0F);
                float itemScale = Mth.lerp(ease, 0.95F, 0.5F) * (1.0F - 0.6F * dissolve) * scale;
                float bodyH = 0.75F * sy;
                poseStack.pushPose();
                poseStack.rotateDegrees(Axis.YP, rotDeg);
                // local -Z is the slime's front (face side)
                // ends half sunk into the opaque core, just under the jelly skin and beside the mouth, so it shows through
                float bodyW = sxz / 16.0F * 16.0F;
                poseStack.translate(Mth.lerp(ease, 0.0F, 0.17F * bodyW), Mth.lerp(ease, 0.42F * bodyH, 0.22F * bodyH) - 0.12F * itemScale,
                        Mth.lerp(ease, -0.62F * scale, -0.40F * bodyW));
                // keep it facing out of the front (flat item sprites would vanish edge-on), just tumbling a little
                poseStack.rotateDegrees(Axis.YP, 180.0F + 18.0F * Mth.sin(t * 0.35F));
                poseStack.rotateDegrees(Axis.ZP, 25.0F * Mth.sin(t * 0.5F));
                poseStack.scale(itemScale, itemScale, itemScale);
                state.gulpItem.submit(poseStack, collector, bodyLight, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
            }

            // Petrified Ringtail: render as a solid, matte Minecraft stone statue (no jelly translucency, no gloss, no halo!)
            if (state.isPetrified) {
                poseStack.pushPose();
                poseStack.rotateDegrees(Axis.YP, rotDeg);
                poseStack.scale(sxz / 16.0F, sy / 16.0F, sxz / 16.0F);
                view.layer(collector.order(0), poseStack, RenderTypes.entityCutout(SlimeSkillVisuals.RINGTAIL_STONE_TEX),
                        (pose, vc) -> SlimeBodyMesh.Draw.closed(1, () -> SlimeBodyMesh.emitShell(pose, vc, frame, state.lightCoords, overlay)));   // 石像：不透明的封閉外殼
                // 耳朵、尾巴用同一套特徵網格畫成石頭（尾巴捲到頭頂上，SR2 石像姿勢）；Largo 另一半的特徵一起刻成石頭
                SlimeTraitMeshes.nextStoneCoat = 1.0F;
                SlimeTraitMeshes.nextView = view;
                if (state.secondarySpecies != null && state.secondarySpecies != state.species) SlimeTraitMeshes.nextStatue = 1.0F;
                SlimeTraitMeshes.submitAll(collector, poseStack, state.species, state.secondarySpecies,
                        false, state.isNight, state.shellParams, 0.0F, 0.0F, state.lightCoords, overlay, null);
                if (state.faceParams != null) {
                    SlimeBodyMesh.Params shellP = state.shellParams;
                    java.util.List<float[]> allQuads = SlimeFace.build(state.faceParams, facePal, facePlain(state, distSq), saberLargo, false);
                    final boolean saberFace = state.species == com.pryuan.mcslime.slime.SlimeSpecies.SABER
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.SABER;   // 貼花疊在吻部臉面上面（Saber Largo 也是）
                    final SlimeBodyMesh.FaceSurface faceSurf = faceSurface(state, shellP, bodyShape, faceFar(state, distSq, scale));
                    SlimeFace.Surface surface = faceSurf.decal(saberFace, 0.0F);
                    final java.util.List<float[]> faceQuads = view.face(allQuads, faceSurf, poseStack, faceLift(state));
                    if (SlimeFace.hasLayers(SlimeFace.layerMask(faceQuads), SlimeFace.L_LINE, SlimeFace.L_EYE)) view.layer(collector.order(3), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, StoneTintConsumer.carved(vc, 0x6E6C84), state.lightCoords, faceQuads,
                                    SlimeFace.L_LINE, SlimeFace.L_EYE, surface));   // 石像的臉：刻進石頭的線（SR2 石像閉眼）
                }
                poseStack.popPose();
                super.submit(state, poseStack, collector, camera);
                return;
            }

            poseStack.pushPose();
            // Skill-driven body rotation animations (Rock somersault roll, Dervish cyclone spin, Tabby wiggle, Saber rear-back, Twin 360 spin)
            float extraYaw = 0.0F;
            float extraPitch = 0.0F;
            float extraRoll = 0.0F;
            if (state.skillDervish > 0.01F) {
                float dt = 1.0F - Mth.clamp(state.skillDervish / 42.0F, 0.0F, 1.0F);
                // 使用者「現在的旋轉本體也太僵硬」：慢慢加速、慢慢停（不是等速剛體轉），停下時回彈一下，
                // 轉的時候身體歪向一邊、歪的方向繞圈（像陀螺晃）
                float ease = dt - Mth.sin(dt * 2.0F * Mth.PI) / (2.0F * Mth.PI);
                float spinK = Mth.sin(dt * Mth.PI);
                extraYaw += ease * 1440.0F + 22.0F * Mth.sin(dt * 3.0F * Mth.PI) * dt * dt;
                extraRoll += 11.0F * spinK * Mth.cos(animSec * 9.0F);
                extraPitch += 8.0F * spinK * Mth.sin(animSec * 9.0F);
            }
            if (state.skillTwinHop > 0.01F) {
                float tt = 1.0F - Mth.clamp(state.skillTwinHop / 16.0F, 0.0F, 1.0F);
                extraYaw += tt * 360.0F;
            }
            if (state.skillRockRoll > 0.01F) {
                float rt = 1.0F - Mth.clamp(state.skillRockRoll / 22.0F, 0.0F, 1.0F);
                extraPitch -= rt * 720.0F;
            }
            if (state.skillTabbyWiggle > 0.01F) {
                float wt = 1.0F - Mth.clamp(state.skillTabbyWiggle / 16.0F, 0.0F, 1.0F);
                extraRoll += 16.0F * Mth.sin(wt * Mth.TWO_PI * 3.0F) * (1.0F - wt);
            }
            if (state.skillSaberRoar > 0.01F) {
                float srt = 1.0F - Mth.clamp(state.skillSaberRoar / 18.0F, 0.0F, 1.0F);
                extraPitch += 18.0F * Mth.sin(srt * Mth.PI);
            }
            poseStack.rotateDegrees(Axis.YP, rotDeg + extraYaw);
            if (extraPitch != 0.0F || extraRoll != 0.0F) {
                float pivotY = 0.375F * sy;
                poseStack.translate(0.0F, pivotY, 0.0F);
                if (extraPitch != 0.0F) poseStack.rotateDegrees(Axis.XP, extraPitch);
                if (extraRoll != 0.0F) poseStack.rotateDegrees(Axis.ZP, extraRoll);
                poseStack.translate(0.0F, -pivotY, 0.0F);
            }
            poseStack.scale(sxz / 16.0F, sy / 16.0F, sxz / 16.0F);
            if (state.glide > 0.01F) {
                // snail crawl: stretched along the heading (local z), a bit flatter and narrower, with a slow
                // front-to-back pulse like a foot rippling
                float gl = state.glide, wave = Mth.sin(state.glidePhase) * 0.07F * gl;
                poseStack.scale(1.0F - 0.10F * gl, 1.0F - 0.16F * gl - wave * 0.5F, 1.0F + 0.28F * gl + wave);
            }

            // Mosaic（主或副種族）：透明虹彩玻璃磁磚殼＋裡面的暖色果凍（MosaicGlass；其他種族完全不走這裡）
            // Saber＋Mosaic 的 Largo：玻璃磁磚殼不是 Saber 的形狀，所以改成 Saber 身體外面貼一層磁磚花紋
            final boolean mosaicBody = !saberLargo && state.species == com.pryuan.mcslime.slime.SlimeSpecies.MOSAIC;
            final boolean mosaicCoat = !mosaicBody && (state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.MOSAIC
                    || (saberLargo && colorSp == com.pryuan.mcslime.slime.SlimeSpecies.MOSAIC));
            final float[] mosaicCam = (mosaicBody || mosaicCoat) ? MosaicGlass.toCamLocal(cx, cy, cz, rotDeg) : null;

            if (!faceOnly) {   // 身體、特徵和光澤：到「4. 臉」之前
            if (mosaicBody) {
                // 1+2. Mosaic：不透明發光果凍（order 0）＋ 玻璃磁磚殼（order 1）
                final SlimeBodyMesh.Params mosaicP = state.shellParams;
                final float[] jellyTint = secStyle != null ? secStyle.bounceRgb() : null;
                final int jellyLight = net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(bodyLight, 13);   // 果凍會微微發光
                view.layer(collector.order(0), poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.Draw.closed(1, () -> MosaicGlass.emitJelly(pose, vc, mosaicP, jellyLight, overlay, jellyTint)));
                view.layer(collector.order(1), poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                        (pose, vc) -> MosaicGlass.emitGlass(pose, vc, mosaicP, mosaicCam[0], mosaicCam[1], mosaicCam[2],
                                bodyLight, overlay, 1.0F, 1.0F));
            } else if (goldMetal) {
                // Gold：不透明金屬殼（顏色依鏡頭方向算），沒有內核
                final float[] goldCam = MosaicGlass.toCamLocal(cx, cy, cz, rotDeg);
                final float goldT = state.ageInTicks / 20.0F;   // 液態金流動
                final int goldLight = net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(bodyLight, 13);   // SR2 的金史萊姆自己會發光
                view.layer(collector.order(1), poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.Draw.closed(1, () -> SlimeBodyMesh.emitGoldMetal(pose, vc, frame, goldLight, overlay, goldCam, goldT)));
            } else {
            // 1. Opaque inner jelly core (order 0)
            final net.minecraft.resources.Identifier coreTex = (colorSp == com.pryuan.mcslime.slime.SlimeSpecies.TWIN && state.twinBlend > 0.995F)
                    ? SlimeBodyMesh.TWIN_BLUE_TEX
                    : (state.species == com.pryuan.mcslime.slime.SlimeSpecies.BOOM ? BOOM_CORE_TEX : bodyStyle.tex());   // 使用者：Boom 中心是燃料，黃底
            // Hyper（不是 Largo）：全身都亮（審核第三輪：SR2 實機上下亮度都 ≥ 0.98），法線往上偏，下半不被方向打光壓暗
            final boolean hyperBright = state.species == com.pryuan.mcslime.slime.SlimeSpecies.HYPER && state.secondarySpecies == null;
            view.layer(collector.order(0), poseStack, RenderTypes.entityCutout(coreTex),
                    (pose, vc) -> {
                        SlimeBodyMesh.Draw.closed(1, () -> {
                            if (hyperBright) SlimeBodyMesh.emitCoreLit(pose, vc, frame, coreLight, overlay, HYPER_BODY_UP);
                            else SlimeBodyMesh.emitCore(pose, vc, frame, coreLight, overlay);
                        });
                    });

            // 2. Translucent outer jelly shell (order 1 — MUST draw before Sheen, Crown, Traits & Face!)
            view.layer(collector.order(1), poseStack, RenderTypes.entityTranslucent(bodyStyle.tex()),
                    (pose, vc) -> {
                        if (hyperBright) SlimeBodyMesh.emitShellLit(pose, vc, frame, bodyLight, overlay, HYPER_BODY_UP);
                        else SlimeBodyMesh.emitShell(pose, vc, frame, bodyLight, overlay);
                    });
            if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.BOOM && state.boomChar > 0.01F) {
                final float ch = state.boomChar;   // 爆炸後焦黑：外殼外面薄薄一層半透明深色（1.012 倍，不共面）
                // 使用者「嘴巴與眼睛被背後的顏色融入了」：原本這層寫入深度、把臉蓋住；改用不寫深度的版本，臉畫在它上面
                view.layer(collector.order(2), poseStack, RenderTypes.entityTranslucentEmissive(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, bodyLight, overlay, 0F, 5F * (1F - 1.012F), 0F, 1.012F, 0.30F, 0.12F, 0.06F, 0.22F * ch));   // 稍微熄火：很淡的暗褐（原本 0.62 的近黑）   // 第 16 輪底部和外殼共面露出紅斑：改成繞身體中心放大
            }
            if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.BOOM) {
                // 使用者（SR2 圖）：中心黃、邊緣紅橘，柔和過渡 → 外殼外一層菲涅耳紅橘（正面透明、越到輪廓越紅），蓋掉內核的硬邊
                double fl = Math.sqrt(distSq);
                double fwx = fl > 1.0e-6D ? cx / fl : 0.0D, fwy = fl > 1.0e-6D ? cy / fl : 0.0D, fwz = fl > 1.0e-6D ? cz / fl : 1.0D;
                double frad = Math.toRadians(rotDeg);
                final float ftx = (float) (fwx * Math.cos(frad) - fwz * Math.sin(frad)), fty = (float) fwy, ftz = (float) (fwx * Math.sin(frad) + fwz * Math.cos(frad));
                view.layer(collector.order(2), poseStack, RenderTypes.entityTranslucentEmissive(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitShellFresnel(pose, vc, frame, bodyLight, overlay, ftx, fty, ftz, 5F, 1.004F, 1.0F, 0.26F, 0.06F, 1.0F, 1.1F));   // 使用者「外層可以再不透明一點」「鮮艷一點」
            }
            if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.BOOM && state.boomGlow > 0.01F) {
                final float gl = state.boomGlow;   // 裂紋發光層：SR2 cubemap 投影的裂紋（boom_slime_cracks_glow.png），加法、全亮（1.006 倍，不共面）
                view.layer(collector.order(2), poseStack, RenderTypes.entityTranslucentEmissive(BOOM_CRACK_GLOW_TEX),   // 第 16 輪 eyes 層被半透明外殼蓋掉大半：改成半透明自發光
                        (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, overlay, 0F, 5F * (1F - 1.008F), 0F, 1.008F, 1F, 1F, 1F, Math.min(1F, gl * 1.45F)));   // 平常 0.72×1.45≥1：裂紋不透明
            }
            }
            if (mosaicCoat) {
                // Mosaic 當 Largo 副種族：主種族身體表面貼一層虹彩磁磚花紋（貼著圓滑外殼，主體大小不變）
                final SlimeBodyMesh.Params mosaicP = state.shellParams;
                final float[] coatRgb = bodyStyle.bounceRgb();
                // order 2：一定要在主種族的半透明外殼（order 1）之後畫，否則花紋先寫入深度，外殼會整片被擋掉、只剩內核
                view.layer(collector.order(2), poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                        (pose, vc) -> MosaicGlass.emitCoat(pose, vc, mosaicP, mosaicCam[0], mosaicCam[1], mosaicCam[2],
                                bodyLight, overlay, coatRgb));
            }

            // 2-twin. pink <-> blue crossfade (Twin primary: blue layer over pink; Twin as Largo's 2nd species: soft tint)
            if (colorSp == com.pryuan.mcslime.slime.SlimeSpecies.TWIN && state.twinBlend > 0.01F) {
                final float blend = state.twinBlend;
                view.layer(collector.order(1), poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.TWIN_BLUE_TEX),
                        (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, bodyLight, overlay,
                                0F, 0F, 0F, 1.003F, 1F, 1F, 1F, blend));
            } else if (!saberLargo && state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.TWIN) {   // Saber＋Twin 的身體本來就是 Twin，不再疊色
                final float blend = state.twinBlend;
                view.layer(collector.order(1), poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.TWIN_PINK_TEX),
                        (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, bodyLight, overlay,
                                0F, 0F, 0F, 1.003F, 1F, 1F, 1F, 0.45F * (1.0F - blend)));
                view.layer(collector.order(1), poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.TWIN_BLUE_TEX),
                        (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, bodyLight, overlay,
                                0F, 0F, 0F, 1.004F, 1F, 1F, 1F, 0.45F * blend));
            }

            // 2-shadow. unstable smoky grey rim around the dark body
            if (state.species == com.pryuan.mcslime.slime.SlimeSpecies.SHADOW
                    || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.SHADOW) {
                final float auraT = state.ageInTicks / 20.0F;
                // 審核 r1/r2：調淡之後低模殼的稜角還是看得到 → 不畫（使用者 2026-12-19 決定「維持不畫」）
                if (false) view.layer(collector.order(0), poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitUnstableAura(pose, vc, frame, bodyLight, overlay, auraT,
                                0x3A / 255f, 0x44 / 255f, 0x58 / 255f, 0.30F));   // 審核 P1「身體外灰色有稜角的半透明殼」：變深變淡（原 6A7080 ×0.85）
            }

            // 2a. Ringtail turning to stone: a growing grey stone coat fades in over the jelly
            if (state.petrifyProg > 0.02F) {
                final float coat = state.petrifyProg;
                view.layer(collector.order(2), poseStack, RenderTypes.entityTranslucent(SlimeSkillVisuals.RINGTAIL_STONE_TEX),
                        (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, bodyLight, overlay,
                                0F, 0F, 0F, 1.012F, 1F, 1F, 1F, Math.min(1.0F, coat * coat * 1.15F)));
            }

            // 2b. Quantum Slime: same-mesh translucent ghost afterimages (order 3)
            //     使用者：只在移動或跳躍後出現，位置是牠之前的位置（QuantumTrail 記錄；殘影固定在世界中、0.8 秒淡出）
            if (hasQuantum && !state.quantumGhosts.isEmpty()) {
                int ghostLight = net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(bodyLight, 12);
                for (QuantumTrail.View g : state.quantumGhosts) {
                    poseStack.popPose();
                    poseStack.pushPose();
                    poseStack.translate(g.dx(), g.dy(), g.dz());
                    poseStack.rotateDegrees(Axis.YP, 180.0F - g.bodyRot());
                    poseStack.scale(sxz / 16.0F, sy / 16.0F, sxz / 16.0F);
                    final float fade = 1.0F - g.age01();
                    view.layer(collector.order(3), poseStack, RenderTypes.entityTranslucent(bodyStyle.tex()),
                            (pose, vc) -> SlimeBodyMesh.emitShellOffset(pose, vc, frame, ghostLight, overlay,
                                    0F, 0F, 0F, 0.94F, 1.0F, 0.96F, 0.55F, 0.34F * fade));
                }
                poseStack.popPose();
                poseStack.pushPose();
                poseStack.rotateDegrees(Axis.YP, rotDeg);
                poseStack.scale(sxz / 16.0F, sy / 16.0F, sxz / 16.0F);
            }

            // 3. Soft top-left gloss + belly bounce light + modular Largo 3D traits (order 2..3)
            if (hasHoney) {
                SlimeBodyMesh.Params shellP = state.shellParams;
                // 純蜂蜜維持原版暖焦糖蜂巢；混種 Largo 與 Radiant ★ 異色史萊姆的蜂巢冠自動貼合主體底色！
                float[] crownRgb = (state.species == com.pryuan.mcslime.slime.SlimeSpecies.HONEY && !state.isRadiant)
                        ? null
                        : bodyStyle.bounceRgb();
                view.layer(collector.order(2), poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                        (pose, vc) -> SlimeBodyMesh.emitHoneycombCrown(pose, vc, shellP, bodyLight, overlay, crownRgb));
            }
            SlimeTraitMeshes.nextView = view;
            SlimeTraitMeshes.nextFireOut = state.fireOut;
            SlimeTraitMeshes.nextTangleBud = state.tangleBud;
            SlimeTraitMeshes.nextTwinBlend = state.twinBlend;   // Twin 衛星球跟著粉↔藍變色
            SlimeTraitMeshes.nextStoneCoat = state.petrifyProg;
            SlimeTraitMeshes.nextBodyShape = bodyShape;
            SlimeTraitMeshes.nextCamLocal = MosaicGlass.toCamLocal(cx, cy, cz, rotDeg);   // Hyper 火焰面向鏡頭
            SlimeTraitMeshes.nextCamDistPx = (float) (Math.sqrt(distSq) * 16.0D / Math.max(0.01F, scale));   // Hyper 光環透視修正
            SlimeTraitMeshes.submitAll(collector, poseStack, state.species, state.secondarySpecies,
                    state.isRadiant, state.isNight, state.shellParams, state.bodySquash01,
                    animSec, bodyLight, overlay, state.isTarr ? null : state.faceParams);
            // Tangle pod: the mod fruit / veggie itself sits in the flower, turning slowly like a dropped item
            if (!state.tanglePodItem.isEmpty()) {
                float[] pa = SlimeTraitMeshes.tanglePodAnchor(state.species, state.secondarySpecies, state.shellParams);
                if (pa != null) {
                    poseStack.pushPose();
                    poseStack.translate(pa[0], pa[1], pa[2]);
                    poseStack.scale(16.0F / sxz, 16.0F / sy, 16.0F / sxz);   // undo the shell's squash so the item keeps its shape
                    float podScale = 0.8F * sxz;
                    poseStack.scale(podScale, podScale, podScale);
                    poseStack.translate(0.0F, 0.32F, 0.0F);
                    poseStack.rotateDegrees(Axis.YP, animSec * 45.0F);
                    state.tanglePodItem.submit(poseStack, collector, bodyLight, OverlayTexture.NO_OVERLAY, 0);
                    poseStack.popPose();
                }
            }
            final float finalSheenBoost = sheenBoost;
            if (!mosaicBody && !goldMetal) {   // Mosaic 的光澤由每片玻璃磁磚自己的高光負責；Gold 的金屬反光已經算在殼上
            view.layer(collector.order(2), poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                    (pose, vc) -> SlimeBodyMesh.emitSheen(pose, vc, frame, sheenLight, sheenRgb, bounceRgb, finalSheenBoost));
            }
            }

            // 4. Parametric vector face (art_spec_v6) wrapped onto deformed front surface in strict layer order (orders 3..13)
            if (state.faceParams != null && !state.isTarr) {
                boolean hasGlowEyes = state.species == com.pryuan.mcslime.slime.SlimeSpecies.BATTY
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.BATTY
                        || state.species == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER
                        || hasRad
                        || hasFire
                        || hasQuantum;   // SR2：量子史萊姆是發光的黃眼睛
                int faceLight = hasGlowEyes ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT : bodyLight;
                SlimeBodyMesh.Params shellP = state.shellParams;
                boolean hasCatWhiskers = !faceOnly && (state.species == com.pryuan.mcslime.slime.SlimeSpecies.TABBY
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.TABBY
                        || state.species == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER);
                final boolean hyperLargo = state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.HYPER
                        && state.species != com.pryuan.mcslime.slime.SlimeSpecies.HYPER && !saberLargo;   // 戴 Hyper 墨鏡的 Largo：眼睛、嘴照 Hyper 的位置
                java.util.List<float[]> allQuads = SlimeFace.build(hyperLargo ? SlimeFace.hyperLayout(state.faceParams) : state.faceParams,
                        facePal, facePlain(state, distSq),
                        saberLargo,   // Saber Largo：另一隻的臉色，Saber 的臉部位置
                        hasCatWhiskers, SlimeTraitMeshes.hasModelMouth(state.species, state.secondarySpecies),
                        SlimeFace.hasCatEars(facePal) || saberLargo
                                || (state.secondarySpecies != null && SlimeFace.hasCatEars(SlimeFace.Palette.forSpecies(state.secondarySpecies))),
                        state.species == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.HUNTER);   // 獵手和獵手 Largo 野化時用獵手自己的臉
                    final boolean saberFace = state.species == com.pryuan.mcslime.slime.SlimeSpecies.SABER
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.SABER;   // 貼花疊在吻部臉面上面（Saber Largo 也是）
                final SlimeBodyMesh.FaceSurface faceSurf = faceSurface(state, shellP, bodyShape, faceFar(state, distSq, scale));
                // Hyper：眼睛畫在墨鏡鏡片上（SR2 圖示：深褐鏡片裡兩個黑色橢圓眼），往外推到鏡片前面，不然被不透明的墨鏡蓋住
                final boolean hyperShades = state.species == com.pryuan.mcslime.slime.SlimeSpecies.HYPER
                        || state.secondarySpecies == com.pryuan.mcslime.slime.SlimeSpecies.HYPER;
                final boolean feralFace = state.faceParams.feral() > 0.0F;
                final SlimeFace.Surface[] on = faceSurfaces(faceSurf, saberFace, hyperShades, state.faceParams.feral());
                final SlimeFace.Surface surface = on[0], eyeSurface = on[1];
                // 沒有身體擋著，從背後不能看到臉的反面
                final java.util.List<float[]> faceQuads = faceOnly ? faceSurf.facing(allQuads, poseStack.last(), faceLift(state))
                        : view.face(allQuads, faceSurf, poseStack, faceLift(state));
                final int faceMask = SlimeFace.layerMask(faceQuads);   // 沒有內容的圖層不送
                // 同一批半透明的面會先依遠近排序：野化時眼睛的柔邊陰影（L_BLUSH）和臉的大片陰影疊在一起，要分開送，不然會一條一條
                final int shadeTop = feralFace ? SlimeFace.L_SHADE : SlimeFace.L_BLUSH;
                if (!faceOnly && SlimeFace.hasLayers(faceMask, SlimeFace.L_SHADE, shadeTop))
                view.layer(collector.order(3), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                        (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_SHADE, shadeTop, surface));
                if (!faceOnly && feralFace && SlimeFace.hasLayers(faceMask, SlimeFace.L_BLUSH, SlimeFace.L_BLUSH))
                view.layer(collector.order(4), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                        (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_BLUSH, SlimeFace.L_BLUSH, surface));
                if (SlimeFace.hasLayers(faceMask, SlimeFace.L_MOUTH, SlimeFace.L_TONGUE))
                view.layer(collector.order(4), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                        (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_MOUTH, SlimeFace.L_TONGUE, surface)); // 口腔獨立一層，不和底色混排
                if (SlimeFace.hasLayers(faceMask, SlimeFace.L_LINE, SlimeFace.L_LINE))
                view.layer(collector.order(5), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                        (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_LINE, SlimeFace.L_LINE, surface));
                // 嘴做成貼在捏出口吻上的薄片（Saber 稍微突出、Hunter W 形薄片）：把嘴的圖層往外疊出厚度
                if (SlimeTraitMeshes.hasHunterSheetMouth(state.species, state.secondarySpecies)
                        && SlimeFace.hasLayers(faceMask, SlimeFace.L_LINE, SlimeFace.L_LINE)) {
                    float thick = 0.24F;
                    final int sheets = view.far() ? 1 : 5;   // 遠處厚度不到半個像素，只留最外面那片
                    for (int k = 1; k <= sheets; k++) {
                        final float off = thick * k / sheets;
                        SlimeFace.Surface sheet = faceSurf.lifted(off);
                        view.layer(collector.order(5), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                                (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_LINE, SlimeFace.L_LINE, sheet));
                    }
                }
                if (SlimeFace.hasLayers(faceMask, SlimeFace.L_SMOKE, SlimeFace.L_SMOKE))
                view.layer(collector.order(6), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                        (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_SMOKE, SlimeFace.L_SMOKE, feralFace ? eyeSurface : surface));
                if (SlimeFace.hasLayers(faceMask, SlimeFace.L_EYE, SlimeFace.L_EYE))
                view.layer(collector.order(7), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                        (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_EYE, SlimeFace.L_EYE, eyeSurface, false,
                                facePal == SlimeFace.Palette.HUNTER));   // Hunter：亮黃貓眼不受正面光照壓暗
                for (int r = 0; r < 5; r++) {
                    final int ringLayer = SlimeFace.L_RING0 + r;
                    if (SlimeFace.hasLayers(faceMask, ringLayer, ringLayer))
                    view.layer(collector.order(8 + r), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                            (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, ringLayer, ringLayer, eyeSurface));
                }
                if (!hyperShades && SlimeFace.hasLayers(faceMask, SlimeFace.L_GLINT, SlimeFace.L_GLINT))   // SR2 Hyper 的眼睛是鏡片上的黑色橢圓，沒有白色亮點
                view.layer(collector.order(13), poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                        (pose, vc) -> SlimeFace.emitLayers(pose, vc, faceLight, faceQuads, SlimeFace.L_GLINT, SlimeFace.L_GLINT, surface));
            }

            // 5. Emissive rim halo (order 14, depthWrite = false): Radiant ones, glowing species day and night (使用者：發光的白天、晚上都留),
            //    and Boom at night; no other slime has one
            if (!faceOnly && (state.isRadiant || hasGlowingBody || (hasBoom && state.isNight))) {
                double len = Math.sqrt(distSq);
                double wx = len > 1.0e-6D ? cx / len : 0.0D;
                double wy = len > 1.0e-6D ? cy / len : 0.0D;
                double wz = len > 1.0e-6D ? cz / len : 1.0D;
                double rad = Math.toRadians(rotDeg);
                float cos = (float) Math.cos(rad);
                float sin = (float) Math.sin(rad);
                float toCamX = (float) (wx * cos - wz * sin);
                float toCamY = (float) wy;
                float toCamZ = (float) (wx * sin + wz * cos);
                float pulse = hasGlowingBody ? (0.90F + 0.22F * Mth.sin(animSec * Mth.PI)) : 1.0F;
                float glow = (state.isRadiant ? 1.5F : (hasGlowingBody ? (state.isNight ? 1.55F : 0.55F) : 1.0F)) * pulse;

                view.layer(collector.order(14), poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE),
                        (pose, vc) -> {
                            boolean rainbow = com.pryuan.mcslime.entity.slime.RadiantFx.ready(state.isRadiant, state.species, state.secondarySpecies);
                            if (rainbow) RadiantHalo.emit(pose, vc, frame, toCamX, toCamY, toCamZ, animSec, state.shellParams == null ? 0 : state.shellParams.ground());
                            // 有彩虹光的：普通版這時候也有光圈（一直發光的種類、晚上的爆炸）才再畫原本那一圈
                            if (!rainbow || hasGlowingBody || (hasBoom && state.isNight)) SlimeBodyMesh.emitHalo(pose, vc, frame, toCamX, toCamY, toCamZ, rainbow ? glow / 1.5F : glow, haloRgb);
                        });
            }

            poseStack.popPose();

            // 6. 3D Skill Models & Ecological Aura Visuals (world-aligned around the slime, unaffected by body tumble)
            if (!faceOnly) SlimeSkillVisuals.submitAll(collector, poseStack, state, scale, rotDeg, animSec);
        }
        super.submit(state, poseStack, collector, camera);
    }

    /** Body scale {xz, y} during the eating sequence (t = ticks since the gulp, -1 = none). */
    static float[] gulpBody(float t) {
        if (t < 0.0F) return new float[]{1.0F, 1.0F};
        float spit = com.pryuan.mcslime.entity.slime.BaseSlimeEntity.GULP_SPIT_AT;
        float total = com.pryuan.mcslime.entity.slime.BaseSlimeEntity.GULP_TOTAL;
        if (t < 7.0F) {                       // gulp: quick squash as the food goes in
            float k = Mth.sin(t / 7.0F * Mth.PI);
            return new float[]{1.0F + 0.12F * k, 1.0F - 0.16F * k};
        }
        if (t < spit) {                       // swell: puff up, wobbling while it digests
            float u = Mth.clamp((t - 7.0F) / 6.0F, 0.0F, 1.0F);
            float puff = 1.0F + 0.26F * (1.0F - (1.0F - u) * (1.0F - u));
            float wob = 0.035F * Mth.sin((t - 7.0F) * 1.7F) * u;
            float rise = Mth.clamp((t - (spit - 4.0F)) / 4.0F, 0.0F, 1.0F);   // tense up just before the spit
            return new float[]{puff + wob - 0.06F * rise, puff - wob + 0.08F * rise};
        }
        // spit + settle: snap back below rest size, then damped wobble to 1
        float u = (t - spit) / (total - spit);
        float d = (float) Math.exp(-4.0F * u) * Mth.cos(u * 3.0F * Mth.PI);
        return new float[]{1.0F + 0.16F * d * -1.0F + 0.0F, 1.0F + 0.20F * d};
    }

    private static float[] blendRgb(float[] a, float[] b, float t) {
        return new float[]{
                a[0] + (b[0] - a[0]) * t,
                a[1] + (b[1] - a[1]) * t,
                a[2] + (b[2] - a[2]) * t
        };
    }
}
