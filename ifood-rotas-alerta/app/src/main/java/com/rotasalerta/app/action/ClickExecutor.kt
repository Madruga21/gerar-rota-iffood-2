package com.rotasalerta.app.action

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

enum class ClickMethod { NODE_ACTION, GESTURE, FAILED }

class ClickExecutor(private val service: AccessibilityService) {

    companion object {
        private const val MAX_CLIMB = 5
        private const val TAP_DURATION_MS = 25L
    }

    /** 1º ACTION_CLICK no botão ou ancestral clicável; 2º toque por gesto nas coordenadas. */
    fun click(button: AccessibilityNodeInfo): ClickMethod {
        var node: AccessibilityNodeInfo? = button
        var depth = 0
        while (node != null && depth <= MAX_CLIMB) {
            if (node.isClickable && node.isEnabled && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return ClickMethod.NODE_ACTION
            }
            node = node.parent
            depth++
        }
        return if (tap(button)) ClickMethod.GESTURE else ClickMethod.FAILED
    }

    fun tap(button: AccessibilityNodeInfo): Boolean {
        button.refresh()
        val r = Rect()
        button.getBoundsInScreen(r)
        if (r.isEmpty) return false
        val path = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, TAP_DURATION_MS))
            .build()
        return service.dispatchGesture(gesture, null, null)
    }
}
