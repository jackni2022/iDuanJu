package app.iduanju.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

/**
 * AVBox 上游 (lwang1997/AVBox) 的主题，照搬它的主题页：
 * 主题模式（自动/浅色/深色）+ 8 个预设种子色卡片 + 自定义颜色 + 9 种配色风格。
 *
 * 种子色经 MaterialKolor 生成整套 Material 3 配色；种子 0 表示「默认」，保持 iDuanJu 原生深/浅色不变。
 * 入口在「我的 → 外观」，存在 SharedPreferences "idj" 里，与玻璃质感同一份配置。
 */

/** 一个 AVBox 种子色；argb == 0 表示「默认」，不启用种子色。 */
data class AvboxSeed(val label: String, val argb: Int) {
    val color: Color get() = Color(argb)
}

object AvboxSeeds {
    val DEFAULT = AvboxSeed("默认", 0)

    /** 与 AVBox PresetSeeds 同值同顺序：红（默认种子）、橙、黄、绿、青、蓝、紫、粉。 */
    val ALL: List<AvboxSeed> = listOf(
        DEFAULT,
        AvboxSeed("红色", 0xFFD02020.toInt()),
        AvboxSeed("橙色", 0xFFE07A00.toInt()),
        AvboxSeed("黄色", 0xFFB08000.toInt()),
        AvboxSeed("绿色", 0xFF208040.toInt()),
        AvboxSeed("青色", 0xFF008080.toInt()),
        AvboxSeed("蓝色", 0xFF1B6EF3.toInt()),
        AvboxSeed("紫色", 0xFF6750A4.toInt()),
        AvboxSeed("粉色", 0xFFB04080.toInt()),
    )

    fun fromArgb(argb: Int): AvboxSeed =
        ALL.firstOrNull { it.argb == argb } ?: if (argb == 0) DEFAULT else AvboxSeed("自定义", argb)
}

/** 一种 AVBox 配色风格（MaterialKolor PaletteStyle），名字取自 AVBox 的中文文案。 */
data class AvboxStyle(val label: String, val style: PaletteStyle)

object AvboxStyles {
    val DEFAULT = AvboxStyle("柔和", PaletteStyle.TonalSpot)

    val ALL: List<AvboxStyle> = listOf(
        DEFAULT,
        AvboxStyle("鲜艳", PaletteStyle.Vibrant),
        AvboxStyle("表现力", PaletteStyle.Expressive),
        AvboxStyle("中性", PaletteStyle.Neutral),
        AvboxStyle("单色", PaletteStyle.Monochrome),
        AvboxStyle("保真", PaletteStyle.Fidelity),
        AvboxStyle("内容", PaletteStyle.Content),
        AvboxStyle("彩虹", PaletteStyle.Rainbow),
        AvboxStyle("水果沙拉", PaletteStyle.FruitSalad),
    )

    fun fromName(name: String?): AvboxStyle = ALL.firstOrNull { it.style.name == name } ?: DEFAULT
}

/** 主题模式，与 AVBox ThemeMode 对应：跟随系统 / 浅色 / 深色。 */
enum class AvboxThemeMode(val label: String) {
    SYSTEM("自动"),
    LIGHT("浅色"),
    DARK("深色"),
}

/** 全局主题配色，SharedPreferences 持久化，改了立即生效（与 GlassStylePref 同一模式）。 */
object AvboxThemePref {
    private const val PREFS = "idj"
    private const val KEY_SEED = "ui.theme.avbox.seed"
    private const val KEY_STYLE = "ui.theme.avbox.style"
    private const val KEY_MODE = "ui.theme.avbox.mode"

    private val prefs by lazy {
        runCatching { app.iduanju.IdjApp.instance.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE) }.getOrNull()
    }

    /** 当前种子色 ARGB；0 = 默认（iDuanJu 原生深/浅色）。 */
    var seedArgb: Int by mutableStateOf(prefs?.getInt(KEY_SEED, 0) ?: 0)
        private set

    val seed: AvboxSeed get() = AvboxSeeds.fromArgb(seedArgb)

    val isDefault: Boolean get() = seedArgb == 0

    fun updateSeed(argb: Int) {
        if (seedArgb == argb) return
        seedArgb = argb
        prefs?.edit()?.putInt(KEY_SEED, argb)?.apply()
    }

    var style: AvboxStyle by mutableStateOf(AvboxStyles.fromName(prefs?.getString(KEY_STYLE, null)))
        private set

    fun updateStyle(newStyle: AvboxStyle) {
        if (style == newStyle) return
        style = newStyle
        prefs?.edit()?.putString(KEY_STYLE, newStyle.style.name)?.apply()
    }

    var mode: AvboxThemeMode by mutableStateOf(
        prefs?.getString(KEY_MODE, null)?.let { n -> AvboxThemeMode.entries.firstOrNull { it.name == n } } ?: AvboxThemeMode.SYSTEM,
    )
        private set

    fun updateMode(newMode: AvboxThemeMode) {
        if (mode == newMode) return
        mode = newMode
        prefs?.edit()?.putString(KEY_MODE, newMode.name)?.apply()
    }

    /** 按当前模式决定深浅；播放器/电视页显式传 dark=true，不受模式影响。 */
    @Composable
    fun resolveDark(): Boolean = when (mode) {
        AvboxThemeMode.LIGHT -> false
        AvboxThemeMode.DARK -> true
        AvboxThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    /**
     * MaterialKolor 由当前种子色 + 风格生成的配色；默认主题返回 null（用 iDuanJu 原生配色）。
     * 与 AVBox 的 AppThemeState.customScheme 同一个调用（2.1.0 里 isAmoled 是必传参数）。
     */
    fun dynamicScheme(isDark: Boolean): ColorScheme? {
        if (isDefault) return null
        return dynamicColorScheme(seedColor = seed.color, isDark = isDark, isAmoled = false, style = style.style)
    }

    /**
     * 预览配色：某一种子色按当前风格生成的浅色方案，给种子卡片画预览条用。
     * 与 AVBox 的 AppThemeState.previewScheme 一致（预览固定用浅色）。
     */
    fun previewScheme(seedArgb: Int, style: PaletteStyle): ColorScheme =
        dynamicColorScheme(seedColor = Color(seedArgb), isDark = false, isAmoled = false, style = style)
}

/**
 * 把 [IdjColors] 的强调色一族换成种子色配色里的主色/辅色/第三色，其余 token
 * （背景、表面、文字、玻璃、描边）保持 iDuanJu 原生值，玻璃质感不受影响。
 * 透明度沿用原生深/浅色板里同一 token 的比例。
 */
internal fun IdjColors.withAvboxAccent(scheme: ColorScheme): IdjColors {
    val soft = if (dark) 0.15f else 0.11f
    val line = if (dark) 0.44f else 0.36f
    return copy(
        accent = scheme.primary,
        accentWarm = scheme.tertiary,
        onAccent = scheme.onPrimary,
        accentSoft = scheme.primary.copy(alpha = soft),
        accentLine = scheme.primary.copy(alpha = line),
        warmSoft = scheme.tertiary.copy(alpha = soft),
        ambientWarm = listOf(scheme.primary.copy(alpha = 0.14f), scheme.tertiary.copy(alpha = 0.05f)),
        ambientCool = listOf(scheme.secondary.copy(alpha = 0.12f), scheme.tertiary.copy(alpha = 0.04f)),
    )
}
