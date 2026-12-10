package cn.mfn233.rdsprint;

/**
 * 疾跑状态机。
 *
 * <p>这里刻意不引用任何 Minecraft / LWJGL 的类型，方便脱离游戏做单元验证
 * （见 {@code src/test/java/.../SprintControllerTest}）。</p>
 *
 * <p>一个 tick 调用一次 {@link #tick}，随后 {@link #applySpeed} 决定这一 tick 的移动加速度。</p>
 */
public final class SprintController {

    /** 上一 tick 前进键是否按下，用于识别“按下”边沿。 */
    private static boolean forwardHeld;
    /** 上一次“按下前进键”的时刻（毫秒）；-1 表示还没按过。 */
    private static long lastPressMillis = -1L;
    /** 双击前进键是否已经成立（一直保持到松开前进键）。 */
    private static boolean doubleTapArmed;
    /** 当前是否处于疾跑。 */
    private static boolean sprinting;

    private SprintController() {
    }

    /**
     * 推进一个 tick 的疾跑状态。
     *
     * @param forwardNow      这一 tick 前进键（W / 上箭头）是否按下
     * @param holdKeyNow      这一 tick 疾跑键是否按下
     * @param doubleTapEnabled 是否启用双击前进键起跑
     * @param onGround        上一 tick 是否站在地面上（空中不允许起跑，但允许保持）
     * @param nowMillis       当前时刻（毫秒）
     * @param windowMillis    双击判定窗口（毫秒）
     */
    public static void tick(boolean forwardNow,
                            boolean holdKeyNow,
                            boolean doubleTapEnabled,
                            boolean onGround,
                            long nowMillis,
                            int windowMillis) {
        boolean pressed = forwardNow && !forwardHeld;
        if (pressed) {
            // 两次“按下”的间隔在窗口内才算双击；长按之后再点一下不算。
            if (doubleTapEnabled && lastPressMillis >= 0L
                    && nowMillis - lastPressMillis >= 0L
                    && nowMillis - lastPressMillis <= (long) windowMillis) {
                doubleTapArmed = true;
            }
            lastPressMillis = nowMillis;
        }
        if (!forwardNow) {
            doubleTapArmed = false;
        }
        forwardHeld = forwardNow;

        boolean wanted = forwardNow && (holdKeyNow || doubleTapArmed);
        // 原版（现代版本）也不允许空中起跑，只能在落地后起跑；已在疾跑中则允许滞空保持。
        if (wanted && !sprinting && !onGround) {
            wanted = false;
        }
        sprinting = wanted;
    }

    public static boolean isSprinting() {
        return sprinting;
    }

    /**
     * 疾跑时把原版的移动加速度乘以倍数。原版 speed 是“每 tick 加速度”，
     * 乘倍数等价于把最高速度乘同样倍数（摩擦项固定）。
     */
    public static float applySpeed(float speed, float multiplier) {
        return sprinting ? speed * multiplier : speed;
    }

    /** 清空状态（测试用；游戏内不需要调用）。 */
    public static void reset() {
        forwardHeld = false;
        lastPressMillis = -1L;
        doubleTapArmed = false;
        sprinting = false;
    }
}
