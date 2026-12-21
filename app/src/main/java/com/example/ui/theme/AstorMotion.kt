package com.example.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import com.example.ROUTE_DASHBOARD
import com.example.ROUTE_HISTORY
import com.example.ROUTE_LEDGER

val LocalReducedMotion = staticCompositionLocalOf { false }

private fun readReducedMotionSetting(context: Context): Boolean = runCatching {
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    scale <= 0f
}.getOrDefault(defaultValue = false)

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    var reducedMotion by remember(context) { mutableStateOf(readReducedMotionSetting(context)) }

    DisposableEffect(context) {
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reducedMotion = readReducedMotionSetting(context)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(uri, false, observer)
        }
        reducedMotion = readReducedMotionSetting(context)
        onDispose {
            runCatching {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }
    }

    return reducedMotion
}

/** Keeps the last non-null text visible while an error banner animates out. */
@Composable
fun rememberLastNonNullText(text: String?): String {
    var lastText by remember { mutableStateOf("") }
    if (text != null) {
        lastText = text
    }
    return lastText
}

object AstorMotion {
    const val DURATION_FAST = 180
    const val DURATION_STANDARD = 240
    const val DURATION_EMPHASIZED = 280
    const val DURATION_DETAIL = 300

    fun topLevelTabIndex(route: String?): Int = when (route) {
        ROUTE_DASHBOARD -> 0
        ROUTE_LEDGER -> 1
        ROUTE_HISTORY -> 2
        else -> -1
    }

    private fun tabSlideDirection(initialRoute: String?, targetRoute: String?): Int? {
        val fromTab = topLevelTabIndex(initialRoute)
        val toTab = topLevelTabIndex(targetRoute)
        return if ((fromTab >= 0) && (toTab >= 0)) {
            if (toTab >= fromTab) 1 else -1
        } else {
            null
        }
    }

    fun astorNavEnterTransition(
        initialRoute: String?,
        targetRoute: String?,
        reducedMotion: Boolean,
    ): EnterTransition {
        if (reducedMotion) return EnterTransition.None
        val dir = tabSlideDirection(initialRoute, targetRoute)
        return if (dir != null) {
            fadeIn(tween(DURATION_STANDARD, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { fullWidth ->
                    dir * (fullWidth / 10)
                }
        } else {
            fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(DURATION_DETAIL, easing = FastOutSlowInEasing)) { it / 8 } +
                scaleIn(tween(DURATION_DETAIL, easing = FastOutSlowInEasing), initialScale = 0.97f)
        }
    }

    fun astorNavExitTransition(
        initialRoute: String?,
        targetRoute: String?,
        reducedMotion: Boolean,
    ): ExitTransition {
        if (reducedMotion) return ExitTransition.None
        val dir = tabSlideDirection(initialRoute, targetRoute)
        return if (dir != null) {
            fadeOut(tween(DURATION_FAST, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(DURATION_STANDARD, easing = FastOutSlowInEasing)) { fullWidth ->
                    -dir * (fullWidth / 12)
                }
        } else {
            fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                scaleOut(tween(260, easing = FastOutSlowInEasing), targetScale = 0.98f)
        }
    }

    fun astorNavPopEnterTransition(
        initialRoute: String?,
        targetRoute: String?,
        reducedMotion: Boolean,
    ): EnterTransition {
        if (reducedMotion) return EnterTransition.None
        val dir = tabSlideDirection(initialRoute, targetRoute)
        return if (dir != null) {
            fadeIn(tween(DURATION_STANDARD, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { fullWidth ->
                    dir * (fullWidth / 10)
                }
        } else {
            fadeIn(tween(DURATION_STANDARD, easing = FastOutSlowInEasing)) +
                scaleIn(tween(DURATION_EMPHASIZED, easing = FastOutSlowInEasing), initialScale = 0.98f)
        }
    }

    fun astorNavPopExitTransition(
        initialRoute: String?,
        targetRoute: String?,
        reducedMotion: Boolean,
    ): ExitTransition {
        if (reducedMotion) return ExitTransition.None
        val dir = tabSlideDirection(initialRoute, targetRoute)
        return if (dir != null) {
            fadeOut(tween(DURATION_FAST, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(DURATION_STANDARD, easing = FastOutSlowInEasing)) { fullWidth ->
                    -dir * (fullWidth / 12)
                }
        } else {
            fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 8 } +
                scaleOut(tween(260, easing = FastOutSlowInEasing), targetScale = 0.97f)
        }
    }

    fun vaultContentTransform(reducedMotion: Boolean): ContentTransform =
        if (reducedMotion) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            (fadeIn(tween(DURATION_EMPHASIZED, easing = FastOutSlowInEasing)) +
                scaleIn(tween(DURATION_EMPHASIZED, easing = FastOutSlowInEasing), initialScale = 0.97f)) togetherWith
                (fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                    scaleOut(tween(200, easing = FastOutSlowInEasing), targetScale = 0.98f))
        }

    fun stateContentTransform(reducedMotion: Boolean): ContentTransform =
        if (reducedMotion) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(160, easing = FastOutSlowInEasing))
        }

    fun balanceRollTransform(reducedMotion: Boolean): ContentTransform =
        if (reducedMotion) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            ContentTransform(
                targetContentEnter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 4 },
                initialContentExit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                    slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -it / 4 },
                sizeTransform = SizeTransform(clip = false),
            )
        }

    fun fabEnterTransition(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            EnterTransition.None
        } else {
            scaleIn(tween(DURATION_FAST, easing = FastOutSlowInEasing), initialScale = 0.85f) +
                fadeIn(tween(DURATION_FAST, easing = FastOutSlowInEasing))
        }

    fun fabExitTransition(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            ExitTransition.None
        } else {
            scaleOut(tween(150, easing = FastOutSlowInEasing), targetScale = 0.85f) +
                fadeOut(tween(150, easing = FastOutSlowInEasing))
        }

    fun expandableSectionEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            EnterTransition.None
        } else {
            expandVertically(tween(220, easing = FastOutSlowInEasing)) +
                fadeIn(tween(200, easing = FastOutSlowInEasing))
        }

    fun expandableSectionExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            ExitTransition.None
        } else {
            shrinkVertically(tween(180, easing = FastOutSlowInEasing)) +
                fadeOut(tween(140, easing = FastOutSlowInEasing))
        }
}
