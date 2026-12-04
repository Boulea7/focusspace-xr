package io.github.boulea7.focusspace.tokens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * FocusSpace 唯一视觉令牌源（SPEC §4.1）。
 *
 * 落地白色液态玻璃 Glass v1 配方（`pico-design-lab/glass/v1/compose/GlassTokens.kt`），
 * 并按 FocusSpace 规格替换为：暖奶白玻璃底、专注蓝主色 `#2E5BFF`、原创暖木木鱼色与
 * 暖金光效。所有屏幕只允许从本对象取色 / 圆角 / 间距 / 字号 / 反光边，禁止在 UI 代码里
 * 新写字面量颜色（语义渐变刷子除外，且必须引用这里的色值）。
 *
 * 硬门禁：全工程禁止纯黑 / 近黑深灰实色描边；玻璃边一律是 1–1.5 dp、
 * 138° 渐变反光边 [RimLight]，分隔线用暖灰低透明发丝线 [Hairline]。
 */
object FocusTokens {

    // ------------------------------------------------------------------
    // 1. 玻璃材质（ARGB 由 Glass v1 CSS rgba 1:1 转换；暖奶白）
    // ------------------------------------------------------------------
    /** 主窗暖奶白玻璃 rgba(252,250,245,.86)。 */
    val GlassWindow: Color = Color(0xDBFCFAF5)

    /** 更高白度的模态 / 完成卡面 rgba(253,251,247,.94)。 */
    val GlassWindowStrong: Color = Color(0xF0FDFBF7)

    /** 内卡 / 行卡 rgba(255,253,248,.72)：靠白度差与发丝线区分，no glass-on-glass。 */
    val GlassCard: Color = Color(0xB8FFFDF8)

    /** 胶囊 / 铬件 rgba(255,255,255,.80)。 */
    val GlassPill: Color = Color(0xCCFFFFFF)

    /** 输入 / 滑块轨道底 rgba(255,255,255,.66)。 */
    val GlassInput: Color = Color(0xA8FFFFFF)

    /** 实底高对比模式（设置「降低透明度」开启）下的不透明暖白表面。 */
    val SolidSurface: Color = Color(0xFFFCFAF5)
    val SolidCard: Color = Color(0xFFFFFDF8)

    // ------------------------------------------------------------------
    // 2. 文字（暖墨色；在 86% 奶白玻璃压最暗房间底色上对比 ≥ 4.5:1）
    // ------------------------------------------------------------------
    val TextPrimary: Color = Color(0xFF23201A)   // #23201A
    val TextSecondary: Color = Color(0xFF4C463C) // #4C463C
    val TextMuted: Color = Color(0xFF6B6354)   // #6B6354
    val TextOnAccent: Color = Color(0xFFFFFFFF)

    /** 暖灰发丝线 rgba(94,82,64,.14)。 */
    val Hairline: Color = Color(0x245E5240)
    val HairlineStrong: Color = Color(0x385E5240)
    /** 滑块 / 进度轨道暖灰 rgba(94,82,64,.13)。 */
    val Track: Color = Color(0x215E5240)

    /**
     * Themed PICO [com.pico.spatial.ui.design.Slider] rail: a stronger warm
     * hairline than the 13% separator so an 8 dp track keeps its boundary on
     * the warm glass at store-screenshot / 1–1.5 m viewing distance.
     */
    val SliderTrack: Color = Color(0x4D5E5240)

    /**
     * Disabled-slider fill (e.g. a sound channel switched off): a muted warm
     * grey that stays legible against the milk card (>= 3:1 for the control
     * boundary) while clearly not the brand-blue active fill.
     */
    val SliderDisabledFill: Color = Color(0xFF8E8471)
    /** Disabled thumb stays near-white with the library soft shadow. */
    val SliderDisabledThumb: Color = Color(0xFFFBF8F1)

    // ------------------------------------------------------------------
    // 3. 专注主色（蓝）与语义色
    // ------------------------------------------------------------------
    val Accent: Color = Color(0xFF2E5BFF)
    val AccentPressed: Color = Color(0xFF1F47D6)
    val AccentSoft: Color = Color(0xFFE8EEFF)
    val AccentSoftInk: Color = Color(0xFF1F47D6)

    val Success: Color = Color(0xFF3F7A5B)
    val SuccessSoft: Color = Color(0xFFE3F2E8)
    val SuccessInk: Color = Color(0xFF2F6B45)

    val Danger: Color = Color(0xFFB2402F)
    val DangerPressed: Color = Color(0xFF96392F)
    val DangerSoft: Color = Color(0xFFF7E7E3)
    val DangerInk: Color = Color(0xFF96392F)

    // ------------------------------------------------------------------
    // 4. 木鱼专属暖木色与暖金光效（光效色不用于小字与边框）
    // ------------------------------------------------------------------
    val WoodLight: Color = Color(0xFFD9A066)   // 亮木渐变上端
    val WoodMain: Color = Color(0xFFC98A4B)   // 主木
    val WoodDark: Color = Color(0xFF8F5E33)    // 暗木纹
    val WoodDeep: Color = Color(0xFF6E4525)    // 最深木纹 / 刻缝
    val WoodSlit: Color = Color(0xFF5E3A1E)    // 木鱼开口

    val Gold: Color = Color(0xFFE8A94E)       // 敲击光环
    val GoldLight: Color = Color(0xFFFFC46B)   // 光粒 / 高光
    val GoldSoft: Color = Color(0x66E8A94E)    // 光环低透明底

    /** 木鱼本体竖向暖木渐变（原创造型用）。 */
    val WoodBrush: Brush = Brush.verticalGradient(
        0.00f to WoodLight,
        0.46f to WoodMain,
        1.00f to WoodDark,
    )

    /** 木鱼受光面斜向微渐变。 */
    val WoodFaceBrush: Brush = Brush.linearGradient(
        0.00f to Color(0x66FFFFFF),
        0.35f to Color(0x14FFFFFF),
        1.00f to Color(0x336E4525),
    )

    /** 敲击暖金光环渐变。 */
    val GoldRingBrush: Brush = Brush.linearGradient(
        0f to GoldLight,
        0.5f to Gold,
        1f to Color(0xFFC9822E),
    )

    // ------------------------------------------------------------------
    // 5. 反光边 / 柔光箱 / 暖投影（边是光不是框）
    // ------------------------------------------------------------------
    /** 左上柔光箱 + 右下暖反弹。 */
    val FaceLight: Brush = Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.90f),
        0.42f to Color.White.copy(alpha = 0.10f),
        0.56f to Color.Transparent,
        1.00f to Color(0x40FFF0DB),
    )

    /** 138° 渐变反光边：左上近白硬高光 → 中段近透明 → 右下暖反弹。 */
    val RimLight: Brush = Brush.linearGradient(
        0.00f to Color(0xFAFFFFFF),
        0.14f to Color(0xB8FFFFFF),
        0.38f to Color(0x2EFFFFFF),
        0.52f to Color(0x0DFFFFFF),
        0.74f to Color(0x4DFFFFFF),
        1.00f to Color(0xD1FFFFFF),
    )

    val RimWidth: Dp = 1.5.dp
    val HairlineWidth: Dp = 1.dp

    /** 暖调浅投影（ambient + spot 同色）。 */
    val ShadowTint: Color = Color(0x4D423626)
    val ShadowPanelElevation: Dp = 12.dp
    val ShadowCardElevation: Dp = 4.dp
    val ShadowChromeElevation: Dp = 10.dp

    // ------------------------------------------------------------------
    // 6. 同心圆角几何（窗 32 / 面板 22 / 控件 16 / 胶囊 999）
    // ------------------------------------------------------------------
    val RadiusWindow: Dp = 32.dp
    val RadiusPanel: Dp = 22.dp
    val RadiusRow: Dp = 18.dp
    val RadiusControl: Dp = 16.dp
    val RadiusIcon: Dp = 14.dp
    val RadiusPill: Dp = 999.dp

    // ------------------------------------------------------------------
    // 7. 间距与眼手几何（所有可点命中区 ≥ 60 dp）
    // ------------------------------------------------------------------
    val HitMin: Dp = 60.dp
    val GapMin: Dp = 16.dp
    val DestructiveGap: Dp = 24.dp
    val SectionGap: Dp = 24.dp
    val WindowPadding: Dp = 24.dp
    val CardPadding: Dp = 20.dp
    val SubwindowWidth: Dp = 360.dp

    val Space2: Dp = 8.dp
    val Space3: Dp = 12.dp
    val Space4: Dp = 16.dp
    val Space5: Dp = 20.dp
    val Space6: Dp = 24.dp
    val Space8: Dp = 32.dp

    val ButtonMinHeight: Dp = 60.dp
    val SliderMinHeight: Dp = 60.dp
    val SliderTrackHeight: Dp = 8.dp

    // ------------------------------------------------------------------
    // 8. 字号（正文 ≥17 sp Medium、元信息 ≥15 sp、大数字 ≥34 sp）。
    //    大字号档通过 LocalDensity.fontScale = textScale(1.0/1.15) 整体缩放。
    // ------------------------------------------------------------------
    val DisplaySize = 34.sp   // 计时环 / W2 四大数字
    val HeroNumberSize = 44.sp
    val TitleSize = 22.sp
    val TitleSmSize = 19.sp
    val BodySize = 17.sp
    val MetaSize = 15.sp
    val CaptionSize = 13.sp
    /** Strong caption for the W2 chart axis / calendar numerals / legend (14 sp). */
    val CaptionStrongSize = 14.sp

    val WeightRegular: FontWeight = FontWeight.Normal
    val WeightMedium: FontWeight = FontWeight.Medium
    val WeightSemibold: FontWeight = FontWeight.SemiBold
    val WeightBold: FontWeight = FontWeight.Bold

    // ------------------------------------------------------------------
    // 9. 动效（克制弹簧；木鱼回弹 180 ms；光环约 500 ms；淡入淡出 800 ms）
    // ------------------------------------------------------------------
    val FishReboundMs: Int = 180
    val FishReboundReducedMs: Int = 80
    val HaloLifetimeMs: Int = 500
    val AudioFadeMs: Int = 800
    val StageTickMs: Long = 200L
    val ComboWindowMs: Long = 2_000L

    /** 无过冲内容弹簧（SPEC §4.1：DampingRatioNoBouncy + StiffnessMediumLow）。 */
    fun <T> contentSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** 木鱼回弹弹簧性格（用于缩放动画的弹簧备选；实际回弹用分段 tween 精确 180 ms）。 */
    fun <T> fishSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
}

/** 强制 60 dp × 60 dp 眼动注视 + 捏合最小命中区。 */
fun Modifier.focusHitTarget(): Modifier =
    this.sizeIn(minWidth = FocusTokens.HitMin, minHeight = FocusTokens.HitMin)

/**
 * FocusSpace 白色液态玻璃面：暖调投影 + 裁剪 + 玻璃填充 + 左上柔光箱 +
 * 1.5 dp 138° 渐变反光边。[opaque]（设置「降低透明度」）时退化为不透明实底，
 * 仅保留暖发丝线，形成实底高对比面板。
 */
fun Modifier.focusGlassSurface(
    shape: Shape = RoundedCornerShape(FocusTokens.RadiusPanel),
    fill: Color = FocusTokens.GlassWindow,
    opaque: Boolean = false,
    rim: Brush = FocusTokens.RimLight,
    faceLight: Brush = FocusTokens.FaceLight,
    elevation: Dp = FocusTokens.ShadowPanelElevation,
    hairline: Color = FocusTokens.Hairline,
): Modifier {
    if (opaque) {
        return this
            .clip(shape)
            .background(FocusTokens.SolidSurface)
            .border(width = FocusTokens.HairlineWidth, color = FocusTokens.HairlineStrong, shape = shape)
    }
    return this
        .shadow(elevation, shape, clip = false, ambientColor = FocusTokens.ShadowTint, spotColor = FocusTokens.ShadowTint)
        .clip(shape)
        .background(fill)
        .background(faceLight)
        .border(width = FocusTokens.RimWidth, brush = rim, shape = shape)
        // 暖发丝线叠在反光边内侧，保证高对比下仍有层级。
        .border(width = FocusTokens.HairlineWidth, color = hairline, shape = shape)
}

/** 内卡玻璃（更高白度、更低投影），用于面板内的卡片 / 行。 */
fun Modifier.focusCardSurface(
    shape: Shape = RoundedCornerShape(FocusTokens.RadiusPanel),
    opaque: Boolean = false,
): Modifier = focusGlassSurface(
    shape = shape,
    fill = FocusTokens.GlassCard,
    opaque = opaque,
    elevation = FocusTokens.ShadowCardElevation,
)
