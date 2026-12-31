package com.zarchive.ios.glass

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.zarchive.ios.R

data class LiquidAction(
    val label: String,
    val iconRes: Int = 0,
    val isDestructive: Boolean = false
)

object LiquidDialogHelper {

    fun showActionList(
        context: Context,
        title: String,
        actions: List<LiquidAction>,
        onSelect: (Int) -> Unit
    ) {
        val cfg = LiquidGlassConfig.load(context)
        val dialog = createBaseDialog(context, cfg)
        val root = LayoutInflater.from(context).inflate(R.layout.dialog_liquid_list, null)
        root.background = LiquidGlassHelper.createDialogGlass(context, cfg)

        root.findViewById<TextView>(R.id.tvDialogTitle).text = title
        val container = root.findViewById<LinearLayout>(R.id.dialogItemsContainer)
        actions.forEachIndexed { idx, action ->
            val row = LayoutInflater.from(context).inflate(R.layout.item_liquid_dialog, container, false)
            val iv = row.findViewById<ImageView>(R.id.ivRowIcon)
            val tv = row.findViewById<TextView>(R.id.tvRowLabel)
            if (action.iconRes != 0) {
                iv.visibility = View.VISIBLE
                iv.setImageResource(action.iconRes)
            } else {
                iv.visibility = View.GONE
            }
            tv.text = action.label
            if (action.isDestructive) {
                tv.setTextColor(Color.parseColor("#FF453A"))
            }
            LiquidAnimationHelper.attachClickAnimation(row, cfg)
            row.setOnClickListener {
                dialog.dismiss()
                onSelect(idx)
            }
            container.addView(row)
        }

        dialog.setContentView(root)
        dialog.show()
        applyWidth(dialog, context)
    }

    fun showCustom(
        context: Context,
        title: String,
        bodyView: View? = null,
        message: String? = null,
        positiveText: String = "OK",
        negativeText: String? = null,
        neutralText: String? = null,
        onPositive: (() -> Unit)? = null,
        onNegative: (() -> Unit)? = null,
        onNeutral: (() -> Unit)? = null
    ): Dialog {
        val cfg = LiquidGlassConfig.load(context)
        val dialog = createBaseDialog(context, cfg)
        val root = LayoutInflater.from(context).inflate(R.layout.dialog_liquid_list, null)
        root.background = LiquidGlassHelper.createDialogGlass(context, cfg)

        root.findViewById<TextView>(R.id.tvDialogTitle).text = title
        val body = root.findViewById<LinearLayout>(R.id.dialogBodyContainer)
        if (message != null || bodyView != null) {
            body.visibility = View.VISIBLE
            if (message != null) {
                val tv = TextView(context).apply {
                    text = message
                    textSize = 13.5f
                    setLineSpacing(6f, 1f)
                    setTextColor(context.getColor(R.color.text_secondary))
                    setPadding(0, 6, 0, 12)
                }
                body.addView(tv)
            }
            if (bodyView != null) body.addView(bodyView)
        }

        val btnRow = root.findViewById<LinearLayout>(R.id.dialogButtonsRow)
        btnRow.visibility = View.VISIBLE
        val btnNeg = root.findViewById<Button>(R.id.btnDialogNegative)
        val btnPos = root.findViewById<Button>(R.id.btnDialogPositive)

        if (negativeText != null) {
            btnNeg.visibility = View.VISIBLE
            btnNeg.text = negativeText
            btnNeg.setOnClickListener {
                dialog.dismiss()
                onNegative?.invoke()
            }
        } else if (neutralText != null) {
            btnNeg.visibility = View.VISIBLE
            btnNeg.text = neutralText
            btnNeg.setOnClickListener {
                dialog.dismiss()
                onNeutral?.invoke()
            }
        } else {
            btnNeg.visibility = View.GONE
        }

        btnPos.text = positiveText
        btnPos.setTextColor(Color.WHITE)
        btnPos.backgroundTintList = android.content.res.ColorStateList.valueOf(cfg.accentColor)
        LiquidAnimationHelper.attachClickAnimation(btnPos, cfg)
        btnPos.setOnClickListener {
            dialog.dismiss()
            onPositive?.invoke()
        }

        dialog.setContentView(root)
        dialog.show()
        applyWidth(dialog, context)
        return dialog
    }

    private fun createBaseDialog(context: Context, cfg: LiquidGlassConfig): Dialog {
        return Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window?.setDimAmount(0.45f)
            if (cfg.dialogAnim) {
                window?.setWindowAnimations(R.style.LiquidDialogAnimation)
            }
        }
    }

    private fun applyWidth(dialog: Dialog, context: Context) {
        val width = (context.resources.displayMetrics.widthPixels * 0.90f).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}
