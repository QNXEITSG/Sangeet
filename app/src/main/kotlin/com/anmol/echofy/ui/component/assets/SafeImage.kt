package com.anmol.echofy.ui.component.assets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.anmol.echofy.services.assets.AssetError
import com.anmol.echofy.services.assets.AssetPipeline
import com.anmol.echofy.services.assets.AssetPriority
import com.anmol.echofy.services.assets.AssetRequest
import com.anmol.echofy.services.assets.AssetResult
import kotlinx.coroutines.CancellationException

sealed interface SafeImageState {
    data object Placeholder : SafeImageState
    data object Loading : SafeImageState
    data class Loaded(val bitmap: ImageBitmap) : SafeImageState
    data class Failed(val error: AssetError) : SafeImageState
}

/**
 * Cover image wrapper with aspect-ratio reservation, off-screen cancellation,
 * fade-in transition, and deterministic [FallbackArt] on any load/decode failure.
 *
 * // TODO(integrate): Inject AssetPipeline via CompositionLocal (e.g. LocalAssetPipeline) when wiring Phase 1/3.
 */
@Composable
fun SafeImage(
    url: String?,
    title: String,
    modifier: Modifier = Modifier,
    pipeline: AssetPipeline? = LocalAssetPipeline.current,
    contentDescription: String? = title,
    shape: Shape = RoundedCornerShape(8.dp),
    aspectRatio: Float? = 1f,
    contentScale: ContentScale = ContentScale.Crop,
    priority: AssetPriority = AssetPriority.NORMAL,
    fallbackUrl: String? = null,
) {
    val request = remember(url, priority, fallbackUrl) {
        AssetRequest(url = url, priority = priority, fallbackUrl = fallbackUrl)
    }

    var state by remember(request) { mutableStateOf<SafeImageState>(SafeImageState.Placeholder) }

    LaunchedEffect(request, pipeline) {
        if (pipeline == null || url.isNullOrBlank()) {
            state = SafeImageState.Failed(AssetError.InvalidUrl(url))
            return@LaunchedEffect
        }
        state = SafeImageState.Loading
        state = try {
            when (val result = pipeline.load(request)) {
                is AssetResult.Success -> SafeImageState.Loaded(result.bitmap)
                is AssetResult.Failure -> SafeImageState.Failed(result.error)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            SafeImageState.Failed(AssetError.DecodeFailure(url, t))
        }
    }

    DisposableEffect(request, pipeline) {
        onDispose {
            pipeline?.cancel(request)
        }
    }

    val sizedModifier = if (aspectRatio != null) {
        modifier.aspectRatio(aspectRatio).clip(shape)
    } else {
        modifier.clip(shape)
    }

    Box(modifier = sizedModifier) {
        when (val current = state) {
            is SafeImageState.Placeholder,
            is SafeImageState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF282828)),
                )
            }
            is SafeImageState.Loaded -> {
                val alpha by animateFloatAsState(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 180),
                    label = "SafeImageFadeIn",
                )
                Image(
                    bitmap = current.bitmap,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(alpha),
                )
            }
            is SafeImageState.Failed -> {
                FallbackArt(
                    title = title,
                    shape = shape,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
