package com.divinemaginmc.zovex.ui.pages.chat

import com.divinemaginmc.zovex.ui.components.ui.GlassPlateSpec
import com.divinemaginmc.zovex.ui.components.ui.glassPlateSpec

/*
 * 抽屉里的玻璃卡片（顶部身份/搜索卡、底部助手卡、备份提醒）。
 *
 * The drawer panel is now one Liquid Glass surface, and these cards are glass inside it. The tint
 * stays lighter than the global plate (see [glassPlateSpec]) so a card does not read as a solid
 * block sitting on the panel: the material does the separating, the hairline outline finishes it.
 * The global constant is untouched, so the title pill and the usage lines keep their own value.
 */

/** 深色主题下抽屉卡片的叠色透明度。 */
internal const val DRAWER_GLASS_TINT_ALPHA_DARK = 0.18f

/** 浅色主题下抽屉卡片的叠色透明度。 */
internal const val DRAWER_GLASS_TINT_ALPHA_LIGHT = 0.22f

/** The drawer panel itself: one chrome-glass sheet behind the cards. */
internal const val DRAWER_PANEL_TINT_ALPHA = 0.22f

/** 玻璃卡片描边（outlineVariant）的透明度。 */
internal const val DRAWER_GLASS_OUTLINE_ALPHA = 0.5f

/** 抽屉卡片的玻璃参数：判定规则与 [glassPlateSpec] 相同，只是叠色更淡；不铺玻璃时为 null。 */
internal fun drawerGlassPlateSpec(photoShown: Boolean, darkTheme: Boolean): GlassPlateSpec? =
    glassPlateSpec(photoShown = photoShown)?.copy(
        tintAlpha = if (darkTheme) DRAWER_GLASS_TINT_ALPHA_DARK else DRAWER_GLASS_TINT_ALPHA_LIGHT,
    )
