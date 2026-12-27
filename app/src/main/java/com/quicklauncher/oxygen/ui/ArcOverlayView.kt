package com.quicklauncher.oxygen.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.quicklauncher.oxygen.apps.ArcAppEntry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Native overlay rendering a single upward-facing semicircular arc of 1 to 5 real app icons
 * emerging smoothly from the fingerprint anchor with swipe-to-select and release-to-launch
 * (releasing outside any icon dismisses straight to the unlocked home screen).
 */
class ArcOverlayView(
    context: Context,
    private val entries: List<ArcAppEntry>,
    private val arcRadiusDp: Int,
    private val onLaunch: (String) -> Unit,
    private val onDismiss: () -> Unit
) : FrameLayout(context) {

    private data class IconSlot(
        val entry: ArcAppEntry,
        val container: FrameLayout,
        var cx: Float = 0f,
        var cy: Float = 0f
    )

    private val slots = mutableListOf<IconSlot>()
    private val labelPill: TextView
    private var hoveredIndex = -1
    private var hasAnimatedIn = false
    private val density = resources.displayMetrics.density

    init {
        setBackgroundColor(Color.argb(150, 10, 14, 22))

        labelPill = TextView(context).apply {
            text = "Swipe to app • Release to unlock"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding((16 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                setColor(Color.argb(215, 28, 34, 48))
                cornerRadius = 999f
            }
        }
        addView(labelPill, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = ((arcRadiusDp + 145) * density).toInt()
        })

        val iconSize = (56 * density).toInt()
        entries.forEach { entry ->
            val container = FrameLayout(context)
            val iv = ImageView(context).apply {
                setImageDrawable(entry.app.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            container.addView(iv, LayoutParams(iconSize, iconSize))

            if (entry.isRecentNotification) {
                val dotSize = (12 * density).toInt()
                val dot = View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#EB0028"))
                        setStroke((2 * density).toInt(), Color.parseColor("#0E131F"))
                    }
                }
                container.addView(dot, LayoutParams(dotSize, dotSize).apply {
                    gravity = Gravity.TOP or Gravity.END
                })
            }

            addView(container, LayoutParams(iconSize, iconSize))
            slots.add(IconSlot(entry, container))
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val w = (right - left).toFloat()
        val h = (bottom - top).toFloat()
        val anchorX = w / 2f
        val anchorY = h - 110f * density
        val radiusPx = (arcRadiusDp * density).coerceAtMost(w / 2f - 48f * density)

        val angles = when (slots.size) {
            1 -> listOf(-90.0)
            2 -> listOf(-122.0, -58.0)
            3 -> listOf(-142.0, -90.0, -38.0)
            4 -> listOf(-152.0, -111.0, -69.0, -28.0)
            else -> listOf(-160.0, -125.0, -90.0, -55.0, -20.0)
        }

        val half = 28f * density
        val midIdx = (slots.size - 1) / 2f

        slots.forEachIndexed { i, slot ->
            val rad = Math.toRadians(angles[i])
            val dx = (cos(rad) * radiusPx).toFloat()
            val dy = (sin(rad) * radiusPx).toFloat()
            slot.cx = anchorX + dx
            slot.cy = anchorY + dy

            slot.container.layout(
                (slot.cx - half).toInt(),
                (slot.cy - half).toInt(),
                (slot.cx + half).toInt(),
                (slot.cy + half).toInt()
            )

            if (!hasAnimatedIn) {
                slot.container.translationX = -dx
                slot.container.translationY = -dy
                slot.container.scaleX = 0.2f
                slot.container.scaleY = 0.2f
                slot.container.alpha = 0f

                val stagger = (abs(i - midIdx) * 32f).toLong()
                slot.container.animate()
                    .translationX(0f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setStartDelay(stagger)
                    .setDuration(380L)
                    .setInterpolator(OvershootInterpolator(1.1f))
                    .start()
            }
        }
        hasAnimatedIn = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                var best = -1
                var bestDist = 56f * density
                slots.forEachIndexed { idx, slot ->
                    val d = hypot(event.x - slot.cx, event.y - slot.cy)
                    if (d < bestDist) {
                        bestDist = d
                        best = idx
                    }
                }
                hoveredIndex = best
                slots.forEachIndexed { idx, slot ->
                    val scale = if (idx == hoveredIndex) 1.28f else 1.0f
                    slot.container.animate().scaleX(scale).scaleY(scale).setDuration(110).start()
                }
                labelPill.text = if (hoveredIndex != -1) {
                    val item = slots[hoveredIndex].entry
                    val suffix = if (item.isRecentNotification) " (Recent)" else ""
                    "Release to open ${item.app.label}$suffix"
                } else {
                    "Swipe to app • Release to unlock"
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (hoveredIndex in slots.indices) {
                    onLaunch(slots[hoveredIndex].entry.app.packageName)
                } else {
                    onDismiss()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                onDismiss()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
