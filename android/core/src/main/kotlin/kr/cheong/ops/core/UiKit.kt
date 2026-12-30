package kr.cheong.ops.core

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kr.cheong.ops.domain.DataStatus

object UiKit {
    const val BG = 0xFFF4F1EA.toInt()
    const val CARD = 0xFFFFFFFF.toInt()
    const val INK = 0xFF1C1917.toInt()
    const val MUTED = 0xFF57534E.toInt()
    const val WARN = 0xFF9A3412.toInt()
    const val OK = 0xFF166534.toInt()
    const val BRAND = 0xFF1F2937.toInt()

    fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()

    fun columns(context: Context): Int {
        val cfg = context.resources.configuration
        val width = cfg.screenWidthDp
        val scale = cfg.fontScale.coerceAtLeast(1f)
        return when {
            width >= 840 && width >= 660 * scale -> 3
            width >= 600 && width >= 440 * scale -> 2
            else -> 1
        }
    }

    fun text(context: Context, value: String, size: Float, color: Int, bold: Boolean = false): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size.coerceAtLeast(14f))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(context, 4), 0, dp(context, 4))
        }
    }

    fun card(context: Context): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            background = GradientDrawable().apply {
                setColor(CARD)
                cornerRadius = dp(context, 12).toFloat()
                setStroke(dp(context, 1), 0xFFE7E5E4.toInt())
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(context, 10)
            layoutParams = lp
        }
    }

    fun button(context: Context, label: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            minHeight = dp(context, 48)
            setOnClickListener { onClick() }
        }
    }

    fun statusBar(context: Context, status: DataStatus): TextView {
        val color = when (status.badge) {
            "확인 완료" -> OK
            "오래된 자료", "미확인" -> WARN
            else -> MUTED
        }
        return text(context, status.badge + " · " + status.updatedLabel, 13f, color, true)
    }

    fun section(parent: LinearLayout, title: String, body: String) {
        val card = card(parent.context)
        card.addView(text(parent.context, title, 18f, INK, true))
        card.addView(text(parent.context, body, 15f, MUTED))
        parent.addView(card)
    }
}
