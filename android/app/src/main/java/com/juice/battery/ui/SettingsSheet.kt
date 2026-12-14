package com.juice.battery.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.materialswitch.MaterialSwitch
import com.juice.battery.prefs.JuicePreferences
import kotlin.math.roundToInt

object SettingsSheet {
    fun show(
        context: Context,
        initial: JuicePreferences,
        onChanged: (JuicePreferences) -> Unit
    ) {
        var current = initial
        val dialog = BottomSheetDialog(context)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 36, 48, 48)
            setBackgroundColor(Color.parseColor("#141821"))
        }

        val title = TextView(context).apply {
            text = "JUICE Settings"
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 24)
        }
        root.addView(title)

        // Color Presets
        root.addView(sectionLabel(context, "Liquid Color"))
        val presetRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 16)
        }

        val swatchViews = mutableListOf<Pair<Int, View>>()
        fun refreshSwatches() {
            for ((argb, view) in swatchViews) {
                val selected = argb == current.liquidColorArgb
                view.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(argb)
                    setStroke(if (selected) 8 else 2, if (selected) Color.WHITE else Color.DKGRAY)
                }
            }
        }

        for ((name, argb) in JuicePreferences.PRESETS) {
            val swatch = View(context).apply {
                contentDescription = name
                val lp = LinearLayout.LayoutParams(92, 92).apply {
                    marginEnd = 20
                }
                layoutParams = lp
                setOnClickListener {
                    current = current.copy(liquidColorArgb = argb)
                    refreshSwatches()
                    onChanged(current)
                }
            }
            swatchViews.add(argb to swatch)
            presetRow.addView(swatch)
        }
        root.addView(presetRow)
        refreshSwatches()

        // Custom Hue slider for full custom color selection
        val hsv = FloatArray(3)
        Color.colorToHSV(current.liquidColorArgb, hsv)
        root.addView(
            sliderRow(
                context = context,
                label = "Custom Hue",
                initial = hsv[0] / 360f,
                lowLabel = "0°",
                highLabel = "360°"
            ) { frac ->
                val customColor = Color.HSVToColor(floatArrayOf(frac * 360f, 0.85f, 0.96f))
                current = current.copy(liquidColorArgb = customColor)
                refreshSwatches()
                onChanged(current)
            }
        )

        root.addView(sectionLabel(context, "Physics & Bubbles"))
        root.addView(
            sliderRow(context, "Viscosity", current.viscosity, "Watery", "Syrup") { v ->
                current = current.copy(viscosity = v)
                onChanged(current)
            }
        )
        root.addView(
            sliderRow(context, "Wave Intensity", current.waveIntensity, "Calm", "Lively") { v ->
                current = current.copy(waveIntensity = v)
                onChanged(current)
            }
        )
        root.addView(
            sliderRow(context, "Bubble Density", current.bubbleDensity, "Sparse", "Dense") { v ->
                current = current.copy(bubbleDensity = v)
                onChanged(current)
            }
        )
        root.addView(
            sliderRow(context, "Bubble Size", current.bubbleSize, "Fine", "Large") { v ->
                current = current.copy(bubbleSize = v)
                onChanged(current)
            }
        )

        // Audio toggle
        root.addView(sectionLabel(context, "Audio"))
        val audioRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 12, 0, 8)
        }
        val audioLabel = TextView(context).apply {
            text = "Subtle Bubble Sounds"
            textSize = 16f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val audioSwitch = MaterialSwitch(context).apply {
            isChecked = current.audioEnabled
            setOnCheckedChangeListener { _, checked ->
                current = current.copy(audioEnabled = checked)
                onChanged(current)
            }
        }
        audioRow.addView(audioLabel)
        audioRow.addView(audioSwitch)
        root.addView(audioRow)

        val audioNote = TextView(context).apply {
            text = "Plays soft chimes when plugged in, bubbling while charging, and a gentle bloop when unplugged. Respects silent mode."
            textSize = 12f
            setTextColor(Color.parseColor("#9AA4B2"))
        }
        root.addView(audioNote)

        val scroll = ScrollView(context).apply {
            addView(root)
        }
        dialog.setContentView(scroll)
        dialog.show()
    }

    private fun sectionLabel(context: Context, text: String): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = 13f
            setTextColor(Color.parseColor("#8AB4F8"))
            setPadding(0, 20, 0, 6)
        }
    }

    private fun sliderRow(
        context: Context,
        label: String,
        initial: Float,
        lowLabel: String,
        highLabel: String,
        onChange: (Float) -> Unit
    ): View {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 10)
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val titleView = TextView(context).apply {
            text = label
            textSize = 15f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val valueView = TextView(context).apply {
            text = "${(initial * 100).roundToInt()}%"
            textSize = 13f
            setTextColor(Color.parseColor("#9AA4B2"))
        }
        header.addView(titleView)
        header.addView(valueView)
        container.addView(header)

        val seek = SeekBar(context).apply {
            max = 100
            progress = (initial.coerceIn(0f, 1f) * 100).roundToInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        valueView.text = "$progress%"
                        onChange(progress / 100f)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(seek)

        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val lo = TextView(context).apply {
            text = lowLabel
            textSize = 11f
            setTextColor(Color.parseColor("#7D8794"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val hi = TextView(context).apply {
            text = highLabel
            textSize = 11f
            setTextColor(Color.parseColor("#7D8794"))
        }
        footer.addView(lo)
        footer.addView(hi)
        container.addView(footer)

        return container
    }
}
