package a_silly_cat.dragon_golems.dragon;

/**
 * 排查用的诊断日志开关。
 *
 * <p>骑乘那套（按键 → 包 → 服务端执行）出问题时，"按了没反应"有太多种可能：
 * 包没发出去、服务端没收到、收到了但被校验挡掉、或者收到了但那段逻辑就没跑。
 * 光看代码推不出来，所以留这个开关：打开后客户端发包、服务端收包、骑乘 tick
 * 都会各打一行带 {@code [ride]} 前缀的日志，直接看日志就能定位断在哪一环。
 *
 * <p><b>默认全部关闭</b>。排查时把对应开关改成 {@code true}，定位完再改回 false；
 * 这些日志是高频诊断，正式游玩时开着会持续刷日志。
 */
public final class DragonDebug {

    /** 打开后输出 {@code [ride]} 系列日志。 */
    public static final boolean RIDE = false;

    /**
     * 打开后输出 {@code [cannon]} 系列日志：每一发<b>发射</b>（谁被丢出去、朝谁、初速多少）
     * 和每一次<b>落点引爆</b>（下落高度、爆炸半径、基伤）。
     *
     * <p>排查"装了升级却不开炮 / 打不中 / 伤害不对"时用：
     * 一行都没有 = 没进开火分支（没目标、超射程、没乘客、冷却还没走完）；
     * 有发射没引爆 = 炮弹卡住了（超时兜底会补一发，日志里也能看到）。
     *
     * <p><b>默认关闭</b>；这些是高频诊断，正式游玩时开着会持续刷日志。
     */
    public static final boolean CANNON = false;

    /**
     * 打开后，每次 {@code updateAttributes} 都打一行 {@code [render]}：<b>服务端 / 客户端各自的
     * modifier 表内容</b>。
     *
     * <p>用来排查"第三方视觉升级（mgdp 的倒立 / 前后翻转 / 大风车 / 后空翻）在龙身上没效果"：
     * 那些升级的判据是 {@code entity.getModifiers().containsKey(mgdp 的那条)}，而客户端这张表是
     * {@code writeSpawnData / readSpawnData} → {@code updateAttributes} 填出来的，
     * <b>不走</b> {@code SynchedEntityData}。两行日志一比就知道是"客户端表里没有"还是"表里有但画不出来"。
     *
     * <p><b>默认关闭</b>；排查时再打开。
     */
    public static final boolean RENDER = false;

    /**
     * 打开后，数据包每次重载完都会打一行 {@code [dragon_bodies]}：合并后的身体主题表里有哪几条。
     *
     * <p>整合包作者加完 {@code modulargolems_config/dragon_bodies/*.json} 之后，看这行就知道
     * 自己的条目有没有被读进来、有没有被别的包顶掉。
     *
     * <p><b>默认关闭</b>；排查数据包时再打开。
     */
    public static final boolean CONFIG = false;

    private DragonDebug() {
    }
}
