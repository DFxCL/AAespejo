// SPDX-License-Identifier: GPL-3.0-or-later
package com.orionweb.app.ui

import androidx.compose.runtime.compositionLocalOf
import com.orionweb.app.car.SidebarColors

/** I colori delle sidebar della Main (gli stessi della Wide); li dà MainScreen, che conosce il tema dello schermo. */
internal val LocalSidebarColors = compositionLocalOf { SidebarColors.DARK }
