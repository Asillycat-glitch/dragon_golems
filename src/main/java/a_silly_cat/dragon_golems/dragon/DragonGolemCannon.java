package a_silly_cat.dragon_golems.dragon;

import a_silly_cat.dragon_golems.Dragon_golems;
import a_silly_cat.dragon_golems.content.config.DragonGolemConfig;
import dev.xkmc.modulargolems.content.entity.common.AbstractGolemEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 「傀儡炮击」的运行期：龙把背上的傀儡当炮弹丢出去。
 *
 * <h2>一句话机制</h2>
 * 龙装上 {@code dragon_golems:golem_cannon_upgrade} 之后，只要背上还有傀儡乘客、并且<b>有目标</b>，
 * 就按冷却把其中一只<b>发射出去</b>：乘客下背、拿到一条朝目标的抛物线速度（{@link #solveArc}），
 * 落地 / 砸到实体时按<b>发射高度 + 这只傀儡自己的攻击 / 血量 / 体型</b>结算一次范围伤害。
 * 代价是<b>乘坐期间傀儡不再攻击</b>（见 {@link #disarmPassengers} 与 {@code GolemPassengerNoAttackMixin}）。
 *
 * <h2>为什么不复用本家的 {@code EarthquakeHelper}</h2>
 * 本家那套"大跳"是挂在 {@code GolemMeleeGoal} 上的：它要求傀儡<b>自己站在地上、自己寻路贴近目标、
 * 然后起跳</b>，跳的初速由 modifier 的 {@code performJump} 给。而这里的炮弹是<b>从龙背上被丢出去</b>的
 * （起点在空中、没有寻路、没有目标时的助跑），落地判定也要按"飞行体"而不是"近战跳劈"来算 ——
 * 硬套那套接口要么得伪造一个假目标，要么得改本家的 goal 调度，副作用比收益大。
 *
 * <p>不过视觉与手感是对齐的：初速 = 一条抛物线、落地 = 一次范围震击 + 烟尘。
 *
 * <h2>端与线程</h2>
 * 只跑服务端：{@link DragonGolemCannonModifier#onAiStep} 本身只在服务端被调用，
 * {@link #onLivingTick} 里再判一次 {@code isClientSide}。客户端只负责照常渲染这只被丢出去的傀儡
 * （初速靠 {@code hurtMarked} 同步，见 {@link #launch}）。
 */
@Mod.EventBusSubscriber(modid = Dragon_golems.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonGolemCannon {

    // ---- 弹道常数（原版实体每 tick 的近似积分）----

    /** 原版 {@code LivingEntity#travel} 里每 tick 的竖直加速度（向下 0.08）。 */
    private static final double GRAVITY = 0.08D;

    /** 原版每 tick 的速度阻尼。 */
    private static final double DRAG = 0.98D;

    /** 抛物线解算允许的最短 / 最长飞行 tick（太短会像瞬移，太长会像飘）。 */
    private static final int MIN_FLIGHT_TICKS = 6;
    private static final int MAX_FLIGHT_TICKS = 80;

    /**
     * 飞行体的最长存活 tick。
     *
     * <p>兜底用：无重力傀儡（带浮空类升级）、卡进方块、或者一路飞过头的极端情况，
     * 到点就在当前位置引爆 —— 不然它会一直挂着"炮弹"状态，永远不会结算。
     */
    private static final int SHELL_TIMEOUT_TICKS = 160;

    /** 判定"砸到实体"时判定箱的膨胀量（格）。 */
    private static final double HIT_INFLATE = 0.4D;

    /** 正在飞的炮弹：傀儡 → 这一发的状态。 */
    private static final Map<AbstractGolemEntity<?, ?>, Shell> SHELLS = new WeakHashMap<>();

    private DragonGolemCannon() {
    }

    // ---- 主循环（每 tick，由 modifier 调）----

    /**
     * 龙的炮击主循环：先"缴械"，再尝试开火。
     *
     * <p>顺序很重要：<b>缴械每 tick 都要跑</b>（它是"代价"那半边，和冷却无关），
     * 冷却只在"能不能再打一发"上生效。
     */
    public static void tickDragon(DragonGolemEntity dragon) {
        if (dragon.level().isClientSide()) {
            return;
        }
        if (dragon.cannonCooldown() > 0) {
            dragon.setCannonCooldown(dragon.cannonCooldown() - 1);
            return;
        }
        if (!DragonGolemConfig.golemCannon()) {
            return;
        }
        LivingEntity target = dragon.dragonCurrentTarget();
        if (target == null || !target.isAlive()) {
            return;
        }
        double range = DragonGolemConfig.golemCannonRange();
        if (dragon.distanceToSqr(target) > range * range) {
            return;
        }
        AbstractGolemEntity<?, ?> ammo = pickAmmo(dragon, target);
        if (ammo == null) {
            return;
        }
        if (launch(dragon, ammo, target)) {
            dragon.setCannonCooldown(DragonGolemConfig.golemCannonCooldown());
        }
    }

    /**
     * 代价那半边：装了炮击升级的龙，背上的傀儡<b>一律不许攻击</b>。
     *
     * <p>真正的闸门是 {@code GolemPassengerNoAttackMixin}（它拦的是
     * {@code AbstractGolemEntity#canAttack}，也就是本家所有"能不能打这个人"的唯一出口，
     * 连 {@code setTarget} 都在它后面）。这里每 tick 再补一刀：把<b>已经挂上的目标</b>清掉、
     * 并把远程模式压回近战 —— 有一类目标是绕过 {@code canAttack} 直接写进来的
     * （{@code forcedTarget}、本家 TargetManager 的旧值、受伤反击），不清的话它们会
     * 在上背的头一两秒照旧开火。
     *
     * <p><b>调用点在 {@code DragonGolemEntity.aiStep} 的开头</b>（不是 goal 跑完之后）：
     * 目标要在本 tick 的 {@code goalSelector.tick()} 之前清掉，否则近战 goal 拿着上一 tick
     * 的旧目标还会挥一下。
     */
    public static void disarmPassengers(DragonGolemEntity dragon) {
        if (!dragon.cannonDisarmsPassengers()) {
            return;
        }
        for (Entity passenger : dragon.getPassengers()) {
            if (passenger instanceof AbstractGolemEntity<?, ?> golem) {
                if (golem.getTarget() != null) {
                    golem.setTarget(null);
                }
                if (golem.isInRangedMode()) {
                    golem.setInRangeAttack(false);
                }
            }
        }
    }

    /**
     * 挑一发弹药：背上的傀儡里，<b>离目标最近的那只</b>（其它条件：活着、还在背上、没在飞）。
     *
     * <p>为什么不按座位顺序轮询：龙的目标通常就在某一侧，挑最近的能让落点误差最小，
     * 也顺带避开了"每次都从同一侧丢"的观感问题（座位是左右两列，离目标的远近天然不同）。
     */
    @Nullable
    private static AbstractGolemEntity<?, ?> pickAmmo(DragonGolemEntity dragon, LivingEntity target) {
        AbstractGolemEntity<?, ?> best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity passenger : dragon.getPassengers()) {
            if (!(passenger instanceof AbstractGolemEntity<?, ?> golem)) {
                continue;
            }
            if (!golem.isAlive() || golem.isRemoved() || SHELLS.containsKey(golem)) {
                continue;
            }
            double d = golem.distanceToSqr(target);
            if (d < bestDist) {
                bestDist = d;
                best = golem;
            }
        }
        return best;
    }

    /**
     * 把一只傀儡乘客发射出去。
     *
     * <p>顺序：<b>先记下座位坐标 → 解算 → 下背 → 摆到起点 → 写速度</b>。
     * 先记坐标是因为 {@code stopRiding()} 会把乘客挪到"附近站得住的地方"（原版
     * {@code ServerLevel#removePassenger} 的那套扫描），等它挪完再取坐标就不是炮口位置了。
     *
     * <p>{@code hurtMarked = true} 不能省：服务端 {@code setDeltaMovement} 之后，
     * 只有这个标记会让原版发 {@code ClientboundSetEntityMotionPacket}，客户端才知道这只傀儡
     * 是"被丢出去的"而不是"自己走下背的"。
     */
    private static boolean launch(DragonGolemEntity dragon, AbstractGolemEntity<?, ?> ammo, LivingEntity target) {
        if (!(dragon.level() instanceof ServerLevel server)) {
            return false;
        }
        Vec3 from = ammo.position();
        Vec3 aim = target.getEyePosition();
        // 提前量：按目标当前速度往前多算一点（系数可调，默认 0.5 = 打半个身位）
        aim = aim.add(target.getDeltaMovement().scale(DragonGolemConfig.golemCannonLead()));
        Vec3 shot = solveArc(from, aim, DragonGolemConfig.golemCannonSpeed());
        if (shot == null) {
            return false;
        }
        boolean restoreNoGravity = ammo.isNoGravity();
        ammo.stopRiding();
        if (ammo.getVehicle() != null) {
            // 下背失败（极少见：被别的逻辑强行保持骑乘）→ 这一发不打。
            // 否则会出现"炮弹出去了、背上还留着一个人影"的错位状态。
            return false;
        }
        ammo.moveTo(from.x, from.y + 0.35D, from.z, dragon.getYRot(), 0.0F);
        // 浮空傀儡也要落下来：飞完在 detonate 里还原，别改坏人家原本的状态
        ammo.setNoGravity(false);
        ammo.setDeltaMovement(shot);
        ammo.hasImpulse = true;
        ammo.hurtMarked = true;
        ammo.fallDistance = 0.0F;
        SHELLS.put(ammo, new Shell(dragon, ammo.tickCount, shot,
                ammo.getAttributeValue(Attributes.ATTACK_DAMAGE),
                ammo.getMaxHealth(), ammo.getBbWidth(), restoreNoGravity, from.y));

        server.playSound(null, from.x, from.y, from.z,
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 1.2F, 0.7F);
        server.sendParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 12, 0.4D, 0.2D, 0.4D, 0.05D);
        if (DragonDebug.CANNON) {
            Dragon_golems.LOGGER.info("[cannon] {} 被发射：目标={} 速度={} 起点={}",
                    ammo.getName().getString(), target.getName().getString(), shot, from);
        }
        return true;
    }

    /**
     * 解一条"t tick 后到点"的抛物线初速。
     *
     * <p>用的不是教科书抛物线，而是<b>和 {@link Shell#velocityAt} 同一套递推</b>
     * （原版 {@code v ← v × 0.98 − 0.08}）的闭式解，所以"算出来的落点"和"实际飞出来的落点"
     * 是同一个模型 —— 否则每 tick 都要让 AI 再改一次速度，误差会越滚越大。
     *
     * <p>设 {@code S = Σ_{k=0..t−1} 0.98ᵏ}（t tick 内单位初速能走多远），竖直不动点
     * {@code G = 0.08 / (1 − 0.98) = 4}，则：
     * <pre>
     * vx = dx / S
     * vz = dz / S
     * vy = (dy + G·t) / S − G      ← 反解"t tick 后正好落在目标高度"
     * </pre>
     * 竖直速度再夹到 {@code [−1.2, 1.6]}：上限防止"往天上打一发礼花"，
     * 下限防止"一头扎进地里"。水平速度也封顶（{@code speed × 2}），
     * 免得目标被瞬移/体型巨大时把傀儡甩成几格每 tick 的瞬移炮。
     *
     * <p>飞行 tick 由"水平距离 / 速度"决定（默认 1.4 格/tick ≈ 28 格/秒），
     * 所以远距离是<b>又平又快</b>的一记直炮、近距离才是一道明显的高抛 —— 这正是"炮击"该有的手感。
     */
    @Nullable
    private static Vec3 solveArc(Vec3 from, Vec3 to, double speed) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        int ticks = Mth.clamp((int) Math.round(horiz / Math.max(0.1D, speed)),
                MIN_FLIGHT_TICKS, MAX_FLIGHT_TICKS);
        // S = Σ 0.98^k（k = 0..ticks-1）
        double travelPerSpeed = (1.0D - Math.pow(DRAG, ticks)) / (1.0D - DRAG);
        if (travelPerSpeed <= 1.0E-3D) {
            return null;
        }
        double fixedPoint = GRAVITY / (1.0D - DRAG);   // 4.0：竖直速度的收敛值
        double vx = dx / travelPerSpeed;
        double vz = dz / travelPerSpeed;
        double vy = (dy + fixedPoint * ticks) / travelPerSpeed - fixedPoint;
        vy = Mth.clamp(vy, -1.2D, 1.6D);
        double cap = Math.max(0.2D, speed * 2.0D);
        double horizontal = Math.sqrt(vx * vx + vz * vz);
        if (horizontal > cap) {
            double k = cap / horizontal;
            vx *= k;
            vz *= k;
        }
        return new Vec3(vx, vy, vz);
    }

    // ---- 飞行体（炮弹）状态机 ----

    /** 全局每 tick 一次：只处理"表里有"的那几只傀儡，别的实体直接早退。 */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (SHELLS.isEmpty() || !(event.getEntity() instanceof AbstractGolemEntity<?, ?> golem)) {
            return;
        }
        Shell shell = SHELLS.get(golem);
        if (shell != null) {
            tickShell(golem, shell);
        }
    }

    /**
     * 一发炮弹的每 tick：
     * <ol>
     *   <li>{@code fallDistance} 清零 —— 炮弹不该被自己摔死（原版落地结算读的就是这个值）；</li>
     *   <li>记录最高点（"按高度加成"读的是它，而不是发射点：高抛打出去的确实更高）；</li>
     *   <li>落地 / 入水 / 撞墙 / 砸到实体 / 超时 → {@link #detonate}。</li>
     * </ol>
     */
    private static void tickShell(AbstractGolemEntity<?, ?> golem, Shell shell) {
        if (!golem.isAlive() || golem.isRemoved()) {
            SHELLS.remove(golem);
            golem.setNoGravity(shell.restoreNoGravity);
            return;
        }
        golem.fallDistance = 0.0F;
        shell.peakY = Math.max(shell.peakY, golem.getY());
        int age = golem.tickCount - shell.startTick;
        if (age < 0) {
            // 换维度 / 被重新构造过：以现在为准，别拿旧的 tickCount 算出一个天文数字
            shell.startTick = golem.tickCount;
            return;
        }
        // ★ 每 tick 把抛物线速度<b>写回去</b>。
        //   为什么非写不可：飞行中的傀儡仍然挂着本家那套 AI（跟随主人 / 索敌 / 寻路），
        //   而 {@code Mob.aiStep} 里的 moveControl 会用"自己的"输入重算水平速度 ——
        //   只要它这一刻想往主人那边走，抛物线就会被拧成一条弧线乱飘。
        //   写回之后炮弹的轨迹只由 {@link Shell#velocityAt} 决定，AI 怎么想都没用。
        //   顺手 stop() 导航，免得 goal 每 tick 重新规划一条永远走不出来的路（纯浪费 CPU）。
        golem.getNavigation().stop();
        if (age > 0) {
            golem.setDeltaMovement(shell.velocityAt(age));
        }
        boolean lost = golem.getY() < golem.level().getMinBuildHeight() - 4.0D;
        // 前两 tick 的 onGround 还是"坐在龙背上"那次的结果，不能拿来判落地
        boolean landed = age > 2 && (golem.onGround() || golem.isInWater() || golem.isInLava()
                || golem.horizontalCollision || golem.verticalCollision);
        boolean hit = directHit(golem, shell) != null;
        if (lost || landed || hit || age >= SHELL_TIMEOUT_TICKS) {
            detonate(golem, shell);
        }
    }

    /** 这一 tick 有没有砸到"能打的人"（砸到就直接引爆，不必等落地）。 */
    @Nullable
    private static LivingEntity directHit(AbstractGolemEntity<?, ?> golem, Shell shell) {
        DragonGolemEntity dragon = shell.dragon.get();
        List<LivingEntity> list = golem.level().getEntitiesOfClass(LivingEntity.class,
                golem.getBoundingBox().inflate(HIT_INFLATE),
                e -> validVictim(dragon, golem, e));
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : list) {
            double d = e.distanceToSqr(golem);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    /**
     * 引爆：按"最高点 − 当前高度"算下落高度，再按傀儡自己的攻击 / 血量 / 体型算基伤，
     * 对范围内每个合法目标按距离衰减结算。
     *
     * <p>伤害走 {@link DragonGolemEntity#dealSkillDamage}，所以本家那些
     * "靠伤害事件生效"的升级（药水 / 加成 / 穿甲 / 吸血 …）对炮击<b>同样有效</b>，
     * 和龙息的挂载点完全一致。龙已经死了 / 被卸载时退化成"傀儡自己打的"
     * （{@code mobAttack(傀儡)}），保证这一炮不会白炸。
     */
    private static void detonate(AbstractGolemEntity<?, ?> golem, Shell shell) {
        if (SHELLS.remove(golem) == null) {
            return;
        }
        golem.setNoGravity(shell.restoreNoGravity);
        Level level = golem.level();
        Vec3 center = golem.position();
        double fall = Math.max(0.0D, shell.peakY - golem.getY());
        double radius = shellRadius(shell, fall);
        double damage = shellDamage(shell, fall);
        DragonGolemEntity dragon = shell.dragon.get();
        float knockback = (float) Mth.clamp(0.35D + 0.25D * sizeFactor(shell), 0.3D, 1.6D);

        if (!level.isClientSide()) {
            AABB area = new AABB(
                    center.x - radius, center.y - radius * 0.5D, center.z - radius,
                    center.x + radius, center.y + radius * 0.75D, center.z + radius);
            List<LivingEntity> victims = new ArrayList<>(
                    level.getEntitiesOfClass(LivingEntity.class, area, e -> validVictim(dragon, golem, e)));
            for (LivingEntity victim : victims) {
                double dist = Math.sqrt(victim.distanceToSqr(center));
                double falloff = 1.0D - 0.5D * Mth.clamp(dist / radius, 0.0D, 1.0D);
                float amount = (float) (damage * falloff);
                if (amount <= 0.0F) {
                    continue;
                }
                if (dragon != null && dragon.isAlive() && !dragon.isRemoved()) {
                    dragon.dealSkillDamage(victim, null, amount, knockback);
                } else {
                    victim.hurt(victim.damageSources().mobAttack(golem), amount);
                }
            }
        }

        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.3D, center.z,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
            double spread = Math.min(radius, 3.0D) * 0.3D;
            server.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.3D, center.z,
                    16, spread, 0.15D, spread, 0.05D);
            server.playSound(null, center.x, center.y, center.z,
                    SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.4F, 0.9F);
            if (DragonDebug.CANNON) {
                Dragon_golems.LOGGER.info("[cannon] 落点引爆：{} 高度={} 半径={} 基伤={}",
                        golem.getName().getString(), String.format("%.1f", fall),
                        String.format("%.1f", radius), String.format("%.1f", damage));
            }
        }
    }

    /**
     * 这一炮能打谁。
     *
     * <p>排除：自己、龙、玩家（含主人 —— 炮弹不长眼，但没必要连主人都炸）、
     * 龙背上的其它乘客、友方（{@code isAlliedTo}）、同主人的傀儡。
     *
     * <p><b>刻意不用 {@code dragon.canAttack(e)}</b>：装了坐骑升级（{@code PASSIVE}）的龙
     * 对谁都是"不能打"，拿它当过滤条件会让炮击彻底空放。这里用"敌我关系"判断，
     * 与龙自身的被动/主动无关。
     */
    private static boolean validVictim(@Nullable DragonGolemEntity dragon,
                                       AbstractGolemEntity<?, ?> ammo, LivingEntity e) {
        if (e == ammo || e == dragon || e instanceof Player) {
            return false;
        }
        if (!e.isAlive() || e.isSpectator() || e.isInvulnerable()) {
            return false;
        }
        if (dragon != null) {
            if (dragon.hasPassenger(e) || dragon.isAlliedTo(e)) {
                return false;
            }
        }
        if (e instanceof AbstractGolemEntity<?, ?> other) {
            Player dragonOwner = dragon == null ? null : dragon.getOwner();
            if (dragonOwner != null && other.getOwner() == dragonOwner) {
                return false;
            }
        }
        return true;
    }

    // ---- 数值 ----

    /** 体型系数：金属傀儡宽 1.4 当 1.0（体型升级能把傀儡撑得很大，夹在 0.5~3）。 */
    private static double sizeFactor(Shell shell) {
        return Mth.clamp(shell.bbWidth / 1.4D, 0.5D, 3.0D);
    }

    /** 重量系数：40 血当 1.0（铁傀儡 100 血 → 2.5），夹在 0.5~4。 */
    private static double weightFactor(Shell shell) {
        return Mth.clamp(shell.maxHealth / 40.0D, 0.5D, 4.0D);
    }

    /**
     * 这一炮的基伤：{@code (攻击 + 4) × 重量 × 体型 × 0.6 × 高度加成 × 配置倍率}。
     *
     * <p>高度加成 = {@code 1 + min(下落高度 / 8, 2)}，也就是每 8 格 +100%、封顶 3 倍 ——
     * 从 30 格高处丢下来的东西，比贴脸丢的疼得多，但不会无限涨。
     */
    private static double shellDamage(Shell shell, double fall) {
        double base = (shell.attack + 4.0D) * weightFactor(shell) * sizeFactor(shell) * 0.6D;
        double height = 1.0D + Math.min(fall / 8.0D, 2.0D);
        return base * height * DragonGolemConfig.golemCannonDamageFactor();
    }

    /** 爆炸半径：{@code 2 + 体型 + 下落高度 × 0.15}，夹在 2~10 格。 */
    private static double shellRadius(Shell shell, double fall) {
        double radius = 2.0D + sizeFactor(shell) + Math.min(fall, 24.0D) * 0.15D;
        return Mth.clamp(radius, 2.0D, 10.0D);
    }

    /**
     * 一发炮弹的状态。
     *
     * <p>攻击 / 最大生命 / 体型在<b>发射那一刻冻结</b>：飞行途中傀儡被别的伤害打死、
     * 或者被什么改小了，这一炮的数值也不该跟着变。
     */
    private static final class Shell {

        final WeakReference<DragonGolemEntity> dragon;
        final Vec3 startVelocity;
        final double attack;
        final double maxHealth;
        final double bbWidth;
        final boolean restoreNoGravity;
        int startTick;
        double peakY;

        Shell(DragonGolemEntity dragon, int startTick, Vec3 startVelocity, double attack, double maxHealth,
              double bbWidth, boolean restoreNoGravity, double startY) {
            this.dragon = new WeakReference<>(dragon);
            this.startTick = startTick;
            this.startVelocity = startVelocity;
            this.attack = attack;
            this.maxHealth = maxHealth;
            this.bbWidth = bbWidth;
            this.restoreNoGravity = restoreNoGravity;
            this.peakY = startY;
        }

        /**
         * 第 {@code age} tick 应有的速度（原版递推 {@code v ← v × 0.98 − 0.08} 的闭式解）。
         *
         * <p>竖直那一项：不动点是 {@code −0.08 / (1 − 0.98) = −4}，所以
         * {@code v(n) = (v0 + 4) × 0.98ⁿ − 4}；水平没有加速度，直接乘阻尼。
         */
        Vec3 velocityAt(int age) {
            double damp = Math.pow(DRAG, age);
            double g = GRAVITY / (1.0D - DRAG);
            double vy = (this.startVelocity.y + g) * damp - g;
            return new Vec3(this.startVelocity.x * damp, vy, this.startVelocity.z * damp);
        }
    }
}
