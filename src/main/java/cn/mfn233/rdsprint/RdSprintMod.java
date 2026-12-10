package cn.mfn233.rdsprint;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/**
 * rd-132211 的疾跑模组。
 *
 * <p>两种起跑方式，可单独开关：</p>
 * <ol>
 *   <li>按住疾跑键（默认左/右 Ctrl，可在 {@code config/rdsprint.json} 里改）；</li>
 *   <li>双击前进键（W 或上箭头）。</li>
 * </ol>
 *
 * <p>配置读取沿用本版本其它模组的习惯：相对游戏目录的 {@code config/rdsprint.json}。</p>
 */
public class RdSprintMod implements ModInitializer {

    public static final Logger LOGGER = LogManager.getLogger("RDSprint");
    public static final File CONFIG_FILE = new File("config/rdsprint.json");

    /** LWJGL 2 键码：29 = 左 Ctrl，157 = 右 Ctrl。 */
    private static int[] sprintKeys = new int[]{Keyboard.KEY_LCONTROL, Keyboard.KEY_RCONTROL};
    private static boolean doubleTapForward = true;
    private static int doubleTapWindowMs = 300;
    private static float speedMultiplier = 1.3F;

    private static boolean hookLogged;

    @Override
    public void onInitialize() {
        loadConfig();
        LOGGER.info("[RDSprint] sprint-keys={} double-tap={} ({} ms) speed-multiplier={}x",
                Arrays.toString(sprintKeys), doubleTapForward, doubleTapWindowMs, speedMultiplier);
    }

    /** 第一次成功注入 Player.tick 时记一行，方便排查 mixin 是否生效。 */
    public static void markHookActive() {
        if (!hookLogged) {
            hookLogged = true;
            LOGGER.info("[RDSprint] Player.tick hook active");
        }
    }

    /** 每 tick 由 {@code PlayerMixin} 在 {@code Player.tick()} 开头调用一次。 */
    public static void updateSprintState(boolean onGround) {
        boolean forward = Keyboard.isKeyDown(Keyboard.KEY_W) || Keyboard.isKeyDown(Keyboard.KEY_UP);
        boolean holdKey = false;
        for (int key : sprintKeys) {
            if (key >= 0 && Keyboard.isKeyDown(key)) {
                holdKey = true;
                break;
            }
        }
        SprintController.tick(forward, holdKey, doubleTapForward, onGround,
                System.currentTimeMillis(), doubleTapWindowMs);
    }

    /** 由 {@code PlayerMixin} 替换 {@code Player.tick()} 里 moveRelative 的 speed 参数。 */
    public static float modifySpeed(float speed) {
        return SprintController.applySpeed(speed, speedMultiplier);
    }

    // ---------------------------------------------------------------- config

    private static void loadConfig() {
        try {
            if (!CONFIG_FILE.isFile()) {
                saveConfig();
                return;
            }
            String text = new String(Files.readAllBytes(CONFIG_FILE.toPath()), StandardCharsets.UTF_8);
            if (text.trim().isEmpty()) {
                saveConfig();
                return;
            }
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();

            JsonElement keys = json.get("sprint-keys");
            if (keys != null && keys.isJsonArray()) {
                JsonArray array = keys.getAsJsonArray();
                int[] parsed = new int[array.size()];
                int count = 0;
                for (JsonElement element : array) {
                    int key = element.getAsInt();
                    if (key >= 0) {
                        parsed[count++] = key;
                    }
                }
                sprintKeys = Arrays.copyOf(parsed, count);
            } else if (keys != null && keys.isJsonPrimitive()) {
                // 兼容“单键”写法，也接受 -1 表示关闭按住起跑
                int key = keys.getAsInt();
                sprintKeys = key < 0 ? new int[0] : new int[]{key};
            } else if (json.has("sprint-key")) {
                int key = json.get("sprint-key").getAsInt();
                sprintKeys = key < 0 ? new int[0] : new int[]{key};
            }

            if (json.has("double-tap-forward")) {
                doubleTapForward = json.get("double-tap-forward").getAsBoolean();
            }
            if (json.has("double-tap-window-ms")) {
                doubleTapWindowMs = clamp(json.get("double-tap-window-ms").getAsInt(), 50, 2000);
            }
            if (json.has("speed-multiplier")) {
                speedMultiplier = clamp(json.get("speed-multiplier").getAsFloat(), 1.0F, 10.0F);
            }

            // 把缺省项补回去，方便手改
            saveConfig();
        } catch (Throwable t) {
            LOGGER.error("[RDSprint] 读取 config/rdsprint.json 失败，使用默认值", t);
        }
    }

    private static void saveConfig() {
        try {
            File parent = CONFIG_FILE.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                throw new IOException("cannot create " + parent);
            }
            JsonObject json = new JsonObject();
            JsonArray array = new JsonArray();
            for (int key : sprintKeys) {
                array.add(key);
            }
            json.add("sprint-keys", array);
            json.addProperty("double-tap-forward", doubleTapForward);
            json.addProperty("double-tap-window-ms", doubleTapWindowMs);
            json.addProperty("speed-multiplier", speedMultiplier);
            String text = new GsonBuilder().setPrettyPrinting().create().toJson(json);
            Files.write(CONFIG_FILE.toPath(), text.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) {
            LOGGER.error("[RDSprint] 写入 config/rdsprint.json 失败", t);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
