package cn.mfn233.rdsprint;

/**
 * 不依赖游戏运行时的状态机测试：{@code java -cp build/classes/java/test:build/classes/java/main cn.mfn233.rdsprint.SprintControllerTest}
 * （Gradle 里由 {@code gradle test} 触发，没有 test framework 时也可以用上面的命令直接跑）。
 */
public final class SprintControllerTest {

    private static int checks;

    public static void main(String[] args) {
        holdsKey();
        doubleTap();
        slowDoubleTapDoesNotSprint();
        cannotStartInAirButKeepsInAir();
        releaseForwardStopsSprint();
        doubleTapCanBeDisabled();
        speedIsOnlyMultipliedWhileSprinting();
        System.out.println("SprintControllerTest: " + checks + " checks OK");
    }

    private static void holdsKey() {
        SprintController.reset();
        tick(true, true, true, true, 0L);
        check("按住疾跑键 + 前进 = 疾跑", SprintController.isSprinting(), true);
        tick(true, false, true, true, 16L);
        check("松开疾跑键 = 停止", SprintController.isSprinting(), false);
    }

    private static void doubleTap() {
        SprintController.reset();
        tick(true, false, true, true, 0L);      // 第一次按下
        check("单击不疾跑", SprintController.isSprinting(), false);
        tick(false, false, true, true, 80L);    // 松开
        tick(true, false, true, true, 160L);    // 窗口内第二次按下
        check("双击前进 = 疾跑", SprintController.isSprinting(), true);
    }

    private static void slowDoubleTapDoesNotSprint() {
        SprintController.reset();
        tick(true, false, true, true, 0L);
        tick(false, false, true, true, 100L);
        tick(true, false, true, true, 1000L);   // 超过 300ms 窗口
        check("慢双击不疾跑", SprintController.isSprinting(), false);
    }

    private static void cannotStartInAirButKeepsInAir() {
        SprintController.reset();
        tick(true, true, true, false, 0L);
        check("空中不能起跑", SprintController.isSprinting(), false);
        tick(true, true, true, true, 16L);
        check("落地后起跑", SprintController.isSprinting(), true);
        tick(true, true, true, false, 32L);
        check("起跑后滞空保持", SprintController.isSprinting(), true);
    }

    private static void releaseForwardStopsSprint() {
        SprintController.reset();
        tick(true, true, true, true, 0L);
        tick(false, true, true, true, 16L);
        check("松开前进 = 停止", SprintController.isSprinting(), false);
        tick(true, true, true, true, 32L);
        check("再按前进（按住键仍在）= 疾跑", SprintController.isSprinting(), true);
    }

    private static void doubleTapCanBeDisabled() {
        SprintController.reset();
        tick(true, false, false, true, 0L);
        tick(false, false, false, true, 50L);
        tick(true, false, false, true, 100L);
        check("关闭双击后双击无效", SprintController.isSprinting(), false);
    }

    private static void speedIsOnlyMultipliedWhileSprinting() {
        SprintController.reset();
        check("未疾跑时速度不变", SprintController.applySpeed(0.02F, 1.3F), 0.02F);
        tick(true, true, true, true, 0L);
        check("疾跑时速度乘 1.3", SprintController.applySpeed(0.02F, 1.3F), 0.026F);
    }

    private static void tick(boolean forward, boolean hold, boolean doubleTap, boolean ground, long now) {
        SprintController.tick(forward, hold, doubleTap, ground, now, 300);
    }

    private static void check(String name, boolean actual, boolean expected) {
        checks++;
        if (actual != expected) {
            throw new AssertionError(name + ": expected " + expected + " but was " + actual);
        }
    }

    private static void check(String name, float actual, float expected) {
        checks++;
        if (Math.abs(actual - expected) > 1.0E-6F) {
            throw new AssertionError(name + ": expected " + expected + " but was " + actual);
        }
    }
}
