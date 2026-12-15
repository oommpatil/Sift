package com.sift.assist

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.widget.ImageView
import android.widget.TextView

val INK = Color.rgb(12, 13, 18)
val CARD = Color.rgb(24, 26, 34)
val EDGE = Color.rgb(40, 43, 55)
val MUTED = Color.rgb(139, 144, 163)
val ACCENT = Color.rgb(110, 139, 255)

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.shape(color: Int, radius: Int, edge: Int = 0) = GradientDrawable().apply {
    setColor(color); cornerRadius = dp(radius).toFloat()
    if (edge != 0) setStroke(dp(1), edge)
}

fun Context.gradient(radius: Int) = GradientDrawable(GradientDrawable.Orientation.TL_BR,
    intArrayOf(Color.rgb(10, 132, 255), Color.rgb(94, 92, 230))).apply { cornerRadius = dp(radius).toFloat() }

fun press(d: GradientDrawable) = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), d, d)

fun Context.text(t: String, size: Int, color: Int = Color.WHITE, medium: Boolean = false) = TextView(this).apply {
    text = t; textSize = size.toFloat(); setTextColor(color)
    if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}

fun Context.icon(name: String, pad: Int) = ImageView(this).apply {
    setImageResource(resources.getIdentifier(name, "drawable", packageName))
    setPadding(dp(pad), dp(pad), dp(pad), dp(pad)); contentDescription = name
}
