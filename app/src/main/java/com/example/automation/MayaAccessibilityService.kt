package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.core.ScreenNodeSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "MayaAccessibility"

class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        refreshScreenSnapshot()
        Log.i(TAG, "MAYA Accessibility Service connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName) {
            _activePackageName.value = pkg
        }
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            refreshScreenSnapshot()
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "MAYA Accessibility Service interrupted.")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun performRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    fun openQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    fun refreshScreenSnapshot(): List<ScreenNodeSummary> {
        val root = try {
            rootInActiveWindow
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read active window", e)
            null
        } ?: return _screenNodes.value

        val collected = mutableListOf<ScreenNodeSummary>()
        collectNodes(root, collected, maxNodes = 48)
        _screenNodes.value = collected
        return collected
    }

    fun readScreenSummaryText(maxItems: Int = 20): String {
        val nodes = refreshScreenSnapshot()
        if (nodes.isEmpty()) {
            return "Screen content is currently empty or protected."
        }
        return nodes.take(maxItems).mapIndexed { index, node ->
            val tags = buildList {
                if (node.isClickable) add("clickable")
                if (node.isEditable) add("input")
            }.joinToString(",")
            val suffix = if (tags.isNotEmpty()) " [$tags]" else ""
            "${index + 1}. ${node.displayLabel}$suffix"
        }.joinToString("\n")
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val root = try {
            rootInActiveWindow
        } catch (e: Exception) {
            null
        }

        if (root != null) {
            val action = if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            val scrollable = findFirstScrollable(root)
            if (scrollable != null && scrollable.performAction(action)) {
                return true
            }
        }

        // Gesture swipe fallback for screens using Compose/WebView/custom scroll containers
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = if (forward) metrics.heightPixels * 0.74f else metrics.heightPixels * 0.28f
        val endY = if (forward) metrics.heightPixels * 0.26f else metrics.heightPixels * 0.74f
        return dispatchSwipe(x, startY, x, endY, durationMs = 360L)
    }

    fun tapByText(query: String): Pair<Boolean, String> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return false to "No target text specified."

        val root = try {
            rootInActiveWindow
        } catch (e: Exception) {
            null
        } ?: return false to "Active window unavailable."

        val matched = findNodeByQuery(root, needle)
            ?: return false to "Could not find '$query' on the current screen."

        // Prefer clicking the node itself or its nearest clickable ancestor
        var candidate: AccessibilityNodeInfo? = matched
        while (candidate != null) {
            if (candidate.isClickable && candidate.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true to "Tapped '${matched.text ?: matched.contentDescription ?: query}'."
            }
            candidate = candidate.parent
        }

        val bounds = Rect()
        matched.getBoundsInScreen(bounds)
        return if (!bounds.isEmpty) {
            val tapped = dispatchTap(bounds.exactCenterX(), bounds.exactCenterY())
            tapped to if (tapped) "Tapped '$query' via gesture." else "Tap gesture failed."
        } else {
            false to "Found '$query', but its screen bounds are unavailable."
        }
    }

    fun tapAtCoordinates(x: Float, y: Float): Boolean = dispatchTap(x, y)

    fun typeText(fieldHint: String?, textToType: String): Pair<Boolean, String> {
        val root = try {
            rootInActiveWindow
        } catch (e: Exception) {
            null
        } ?: return false to "Active window unavailable."

        val targetNode = findEditableNode(root, fieldHint?.trim()?.lowercase())
            ?: return false to "No editable text field found on screen."

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        val args = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                textToType
            )
        }
        val ok = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return ok to if (ok) "Typed '$textToType'." else "Could not enter text into field."
    }

    private fun dispatchTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        output: MutableList<ScreenNodeSummary>,
        maxNodes: Int
    ) {
        if (node == null || output.size >= maxNodes) return

        val label = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val isEditable = node.isEditable
        val isClickable = node.isClickable

        if (label.isNotEmpty() || desc.isNotEmpty() || isEditable) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            output.add(
                ScreenNodeSummary(
                    text = label.take(80),
                    contentDescription = desc.take(80),
                    className = node.className?.toString().orEmpty(),
                    isClickable = isClickable,
                    isEditable = isEditable,
                    centerX = rect.centerX(),
                    centerY = rect.centerY()
                )
            )
        }

        for (i in 0 until node.childCount) {
            if (output.size >= maxNodes) break
            collectNodes(node.getChild(i), output, maxNodes)
        }
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val result = findFirstScrollable(node.getChild(i))
            if (result != null) return result
        }
        return null
    }

    private fun findNodeByQuery(node: AccessibilityNodeInfo?, needle: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        if (text.contains(needle) || desc.contains(needle)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val hit = findNodeByQuery(node.getChild(i), needle)
            if (hit != null) return hit
        }
        return null
    }

    private fun findEditableNode(
        node: AccessibilityNodeInfo?,
        hintLower: String?
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val editables = mutableListOf<AccessibilityNodeInfo>()
        collectEditables(node, editables)
        if (editables.isEmpty()) return null

        // 1. Match hint if given
        if (!hintLower.isNullOrBlank()) {
            val byHint = editables.firstOrNull { ed ->
                val text = ed.text?.toString()?.lowercase().orEmpty()
                val desc = ed.contentDescription?.toString()?.lowercase().orEmpty()
                val viewId = ed.viewIdResourceName?.lowercase().orEmpty()
                text.contains(hintLower) || desc.contains(hintLower) || viewId.contains(hintLower)
            }
            if (byHint != null) return byHint
        }

        // 2. Prefer currently focused editable field
        return editables.firstOrNull { it.isFocused } ?: editables.first()
    }

    private fun collectEditables(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>
    ) {
        if (node == null) return
        if (node.isEditable) out.add(node)
        for (i in 0 until node.childCount) {
            collectEditables(node.getChild(i), out)
        }
    }

    companion object {
        @Volatile
        var instance: MayaAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _screenNodes = MutableStateFlow<List<ScreenNodeSummary>>(emptyList())
        val screenNodes: StateFlow<List<ScreenNodeSummary>> = _screenNodes.asStateFlow()

        private val _activePackageName = MutableStateFlow("")
        val activePackageName: StateFlow<String> = _activePackageName.asStateFlow()

        fun isServiceEnabledInSettings(context: Context): Boolean {
            return try {
                val expected = "${context.packageName}/${MayaAccessibilityService::class.java.name}"
                val enabledServices = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                val splitter = TextUtils.SimpleStringSplitter(':')
                splitter.setString(enabledServices)
                while (splitter.hasNext()) {
                    val component = splitter.next()
                    if (component.equals(expected, ignoreCase = true) ||
                        component.endsWith("/.automation.MayaAccessibilityService", ignoreCase = true)
                    ) {
                        return true
                    }
                }
                false
            } catch (e: Exception) {
                false
            }
        }
    }
}
