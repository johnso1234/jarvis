package com.jarvis.assistant.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.jarvis.assistant.core.FloatingBarStyle
import com.jarvis.assistant.core.JarvisPermissions
import com.jarvis.assistant.core.JarvisThemeStyle
import com.jarvis.assistant.core.JarvisState
import com.jarvis.assistant.ui.theme.JarvisTheme

/**
 * Manages the WindowManager TYPE_APPLICATION_OVERLAY floating bottom bar
 * with proper Lifecycle/ViewModel/SavedState owners required by Jetpack Compose.
 */
class FloatingOverlayController(
    private val context: Context,
    private val onTapListen: () -> Unit,
    private val onSubmitText: (String) -> Unit,
    private val onDismissed: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var autoDismissRunnable: Runnable? = null
    private var expanded = false
    private val expandedFlow = kotlinx.coroutines.flow.MutableStateFlow(false)

    private val styleFlow = kotlinx.coroutines.flow.MutableStateFlow(FloatingBarStyle.ARC_GLOW)
    private val glowFlow = kotlinx.coroutines.flow.MutableStateFlow(0.85f)
    private val themeFlow = kotlinx.coroutines.flow.MutableStateFlow(JarvisThemeStyle.DARK)
    private val glassOpacityFlow = kotlinx.coroutines.flow.MutableStateFlow(0.88f)
    private val expandedChatHeightFlow = kotlinx.coroutines.flow.MutableStateFlow(0.5f)

    fun updateAppearance(
        style: FloatingBarStyle,
        glowIntensity: Float,
        themeStyle: JarvisThemeStyle,
        glassOpacity: Float,
        expandedChatHeightFraction: Float
    ) {
        styleFlow.value = style
        glowFlow.value = glowIntensity
        themeFlow.value = themeStyle
        glassOpacityFlow.value = glassOpacity
        expandedChatHeightFlow.value = expandedChatHeightFraction.coerceIn(0.35f, 0.75f)
        if (expanded) setExpanded(true)
    }

    fun show() {
        mainHandler.post {
            cancelAutoDismiss()
            if (!JarvisPermissions.hasOverlay(context)) {
                JarvisState.setOverlayVisible(false)
                return@post
            }

            if (composeView == null) {
                attachView()
            }
            lifecycleOwner?.moveToState(Lifecycle.State.RESUMED)
            JarvisState.setOverlayVisible(true)
        }
    }

    fun hide() {
        mainHandler.post {
            cancelAutoDismiss()
            expanded = false
            expandedFlow.value = false
            JarvisState.setOverlayVisible(false)
            // Allow exit animation to play before detaching window
            mainHandler.postDelayed({
                if (!JarvisState.state.value.isOverlayVisible) {
                    detachView()
                }
            }, 260L)
        }
    }

    fun scheduleAutoDismiss(timeoutMs: Long) {
        mainHandler.post {
            if (expanded) return@post
            cancelAutoDismiss()
            val runnable = Runnable {
                hide()
                onDismissed()
            }
            autoDismissRunnable = runnable
            mainHandler.postDelayed(runnable, timeoutMs.coerceAtLeast(1500L))
        }
    }

    fun cancelAutoDismiss() {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
    }

    fun setExpanded(value: Boolean) {
        mainHandler.post {
            expanded = value
            expandedFlow.value = value
            cancelAutoDismiss()
            val view = composeView ?: return@post
            val params = view.layoutParams as? WindowManager.LayoutParams ?: return@post
            params.height = if (value) {
                (context.resources.displayMetrics.heightPixels * expandedChatHeightFlow.value).toInt()
            } else {
                WindowManager.LayoutParams.WRAP_CONTENT
            }
            params.flags = if (value) {
                params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            } else {
                params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            runCatching { windowManager.updateViewLayout(view, params) }
                .onFailure {
                    expanded = false
                    expandedFlow.value = false
                    JarvisState.setError("Couldn't resize the Jarvis chat overlay.")
                }
        }
    }

    fun destroy() {
        mainHandler.post {
            cancelAutoDismiss()
            JarvisState.setOverlayVisible(false)
            detachView()
        }
    }

    private fun attachView() {
        val owner = OverlayLifecycleOwner()
        owner.performCreate()
        lifecycleOwner = owner

        val view = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val runtime by JarvisState.state.collectAsState()
                val style by styleFlow.collectAsState()
                val glow by glowFlow.collectAsState()
                val theme by themeFlow.collectAsState()
                val glassOpacity by glassOpacityFlow.collectAsState()
                val chatHeight by expandedChatHeightFlow.collectAsState()
                val isExpanded by expandedFlow.collectAsState()
                JarvisTheme(style = theme, glassOpacity = glassOpacity) {
                    FloatingAssistantBar(
                        visible = runtime.isOverlayVisible,
                        expanded = isExpanded,
                        style = style,
                        phase = runtime.phase,
                        transcript = runtime.liveTranscript,
                        responseMessage = runtime.jarvisMessage,
                        history = runtime.history,
                        audioLevel = runtime.audioLevel,
                        glowIntensity = glow,
                        expandedChatHeightFraction = chatHeight,
                        onExpand = { setExpanded(true) },
                        onCollapse = { setExpanded(false) },
                        onTapListen = {
                            cancelAutoDismiss()
                            onTapListen()
                        },
                        onSubmitText = { text ->
                            cancelAutoDismiss()
                            onSubmitText(text)
                        },
                        onDismiss = {
                            hide()
                            onDismissed()
                        }
                    )
                }
            }
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            if (expanded) {
                (context.resources.displayMetrics.heightPixels * expandedChatHeightFlow.value).toInt()
            } else {
                WindowManager.LayoutParams.WRAP_CONTENT
            },
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 12
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        runCatching {
            windowManager.addView(view, params)
            composeView = view
        }.onFailure {
            owner.performDestroy()
            lifecycleOwner = null
            composeView = null
        }
    }

    private fun detachView() {
        composeView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        composeView = null
        lifecycleOwner?.performDestroy()
        lifecycleOwner = null
    }
}

private class OverlayLifecycleOwner :
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    fun performCreate() {
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    fun moveToState(state: Lifecycle.State) {
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.currentState = state
        }
    }

    fun performDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}
