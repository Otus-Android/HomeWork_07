package otus.homework.customview

import android.annotation.SuppressLint

object NumberFormatter {
    @SuppressLint("DefaultLocale")
    fun format(value: Int): String {
        return when {
            value < 1_000 -> value.toString()
            value < 1_000_000 -> {
                val number = (value / 1_000f)
                String.format("%.1f", number) + "K"
            }
            value < 1_000_000_000 -> {
                val number = (value / 1_000_000f)
                String.format("%.1f", number) + "M"
            }
            else -> "..."
        }
    }
}