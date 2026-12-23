// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.extensions

import android.content.Context
import android.graphics.Color
import be.scri.R
import be.scri.helpers.BaseConfig
import be.scri.helpers.PreferencesHelper

/**
 * Lazily retrieves the [BaseConfig] object scoped to the application context.
 */
val Context.config: BaseConfig get() = BaseConfig.newInstance(applicationContext)

/**
 * Determines the stroke color based on the current theme and user preferences.
 *
 * @return A color integer suitable for use in outlining UI elements.
 */
fun Context.getStrokeColor(): Int =
    if (PreferencesHelper.getIsDarkModeOrNot(this)) {
        resources.getColor(R.color.grey_stroke_dark, theme)
    } else if (config.isUsingSystemTheme) {
        resources.getColor(R.color.grey_stroke_light, theme)
    } else {
        val lighterColor = getProperBackgroundColor().lightenColor()
        if (lighterColor == Color.WHITE || lighterColor == Color.BLACK) {
            resources.getColor(R.color.divider_grey, theme)
        } else {
            lighterColor
        }
    }
