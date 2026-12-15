package com.anmol.echofy.ui.component.assets

import androidx.compose.runtime.staticCompositionLocalOf
import com.anmol.echofy.services.assets.AssetPipeline

/**
 * CompositionLocal providing [AssetPipeline] to [SafeImage] across the Compose tree.
 * Provide at the root of [com.anmol.echofy.MainActivity] via CompositionLocalProvider.
 */
val LocalAssetPipeline = staticCompositionLocalOf<AssetPipeline?> { null }
