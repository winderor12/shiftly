package com.example.shiftly.data

import com.squareup.moshi.JsonClass
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@JsonClass(generateAdapter = true)
data class Shift(
    val id: String = java.util.UUID.randomUUID().toString(),
    val startTime: Long,
    val endTime: Long? = null,
    val hourlyRate: Double,
    val weekendBonusPercent: Double = 0.0,
    val extraHoursBonusPercent: Double = 0.0,
    val isShabbatBonusApplied: Boolean = false,
    val shabbatStart: Long? = null,
    val shabbatEnd: Long? = null
) {
    val duration: Duration
        get() = Duration.between(
            Instant.ofEpochMilli(startTime),
            Instant.ofEpochMilli(endTime ?: System.currentTimeMillis())
        )

    val earnings: Double
        get() {
            val end = endTime ?: System.currentTimeMillis()
            val baseHours = duration.toMinutes() / 60.0
            
            // If it's a Shabbat shift, simple 150% for the whole duration
            // based on your previous requirement "even if it was 1 minute"
            if (isShabbatBonusApplied) {
                return baseHours * hourlyRate * 1.5
            }

            var multiplier = 1.0
            if (weekendBonusPercent > 0) multiplier += (weekendBonusPercent / 100.0)
            
            if (baseHours > 8.5 && extraHoursBonusPercent > 0) {
                val normalHours = 8.5
                val extraHours = baseHours - 8.5
                val baseEarnings = normalHours * hourlyRate * multiplier
                val extraEarnings = extraHours * hourlyRate * (multiplier + extraHoursBonusPercent / 100.0)
                return baseEarnings + extraEarnings
            }

            return baseHours * hourlyRate * multiplier
        }

    fun getBonusDescription(): String? {
        if (!isShabbatBonusApplied || shabbatStart == null || shabbatEnd == null) return null
        
        val formatter = DateTimeFormatter.ofPattern("HH:mm")
        val sStart = Instant.ofEpochMilli(shabbatStart).atZone(ZoneId.systemDefault()).toLocalTime().format(formatter)
        val sEnd = Instant.ofEpochMilli(shabbatEnd).atZone(ZoneId.systemDefault()).toLocalTime().format(formatter)
        
        val end = endTime ?: System.currentTimeMillis()
        
        // Calculate overlap
        val overlapStart = maxOf(startTime, shabbatStart)
        val overlapEnd = minOf(end, shabbatEnd)
        
        if (overlapEnd > overlapStart) {
            val oStart = Instant.ofEpochMilli(overlapStart).atZone(ZoneId.systemDefault()).toLocalTime().format(formatter)
            val oEnd = Instant.ofEpochMilli(overlapEnd).atZone(ZoneId.systemDefault()).toLocalTime().format(formatter)
            return "Shabbat Bonus (150%) applied. Shabbat: $sStart-$sEnd. Your bonus hours: $oStart-$oEnd"
        }
        
        return "Shabbat Bonus (150%) applied."
    }
}
