package protect.card_locker.shiroikuma

import android.app.Activity
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.TextView
import protect.card_locker.R

/**
 * shiroikuma-nekokan fork — the hint a long press shows on an icon of a bar.
 *
 * The platform draws its tooltip from theme attributes an app cannot set — a light box under
 * our yellow text — so every view that carries one hands its text over to a small panel of
 * ours, in the toast roles: ground, frame and text.
 *
 * The views come and go (a menu is rebuilt, an action mode opens), so the window is looked
 * through again after every layout pass. A view with a long-press action of its own keeps it
 * and shows no hint. Only from Android 11 on, where a view can be asked for that; older
 * systems keep the platform's tooltip.
 */
object SkTooltips {
    private const val SHOWN_MS = 2500L

    @JvmStatic
    fun watch(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val decor = activity.window?.decorView ?: return
        decor.viewTreeObserver.addOnGlobalLayoutListener { adopt(decor) }
    }

    private fun adopt(view: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val text = view.tooltipText
        if (text != null) {
            view.tooltipText = null
            val ours = view.getTag(R.id.sk_tooltip_text) != null
            if (ours || !view.hasOnLongClickListeners()) {
                view.setTag(R.id.sk_tooltip_text, text)
                if (!ours) {
                    view.setOnLongClickListener {
                        (it.getTag(R.id.sk_tooltip_text) as? CharSequence)?.let { hint -> show(it, hint) }
                        true
                    }
                }
            }
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) adopt(view.getChildAt(index))
        }
    }

    private fun show(anchor: View, text: CharSequence) {
        val context = anchor.context
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val hint = TextView(context).apply {
            this.text = text
            maxLines = 1
            setTextColor(SkTheme.color(context, SkSlot.TOAST_TEXT))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPaddingRelative(dp(12), dp(6), dp(12), dp(6))
            background = SkPill.panel(
                context,
                SkTheme.color(context, SkSlot.TOAST_GROUND),
                SkTheme.color(context, SkSlot.TOAST_FRAME),
                8f,
            )
        }
        hint.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        // A pure overlay: it takes no touches, and the platform keeps it on the screen.
        val popup = PopupWindow(
            hint, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        popup.isTouchable = false
        val shown = runCatching {
            popup.showAsDropDown(anchor, (anchor.width - hint.measuredWidth) / 2, dp(4))
        }
        if (shown.isSuccess) {
            anchor.postDelayed({ if (popup.isShowing) runCatching { popup.dismiss() } }, SHOWN_MS)
        }
    }
}
