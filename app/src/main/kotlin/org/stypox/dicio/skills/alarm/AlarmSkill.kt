package org.stypox.dicio.skills.alarm

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.util.Log
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardRecognizerSkill
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences.Alarm
import org.stypox.dicio.util.getString
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

class AlarmSkill(
    correspondingSkillInfo: SkillInfo,
    data: StandardRecognizerData<Alarm>,
) : StandardRecognizerSkill<Alarm>(correspondingSkillInfo, data) {

    override suspend fun generateOutput(ctx: SkillContext, inputData: Alarm): SkillOutput {
        return when (inputData) {
            is Alarm.Set -> {
                val label = inputData.name?.trim()?.trim('.', ',', '!', '?')?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.replaceFirstChar { it.uppercaseChar() }
                val time = inputData.time?.let { timeOfDay(it, LocalDateTime.now()) }
                if (time == null) {
                    AlarmOutput.AskTime { askedTime ->
                        val askedTimeOfDay = timeOfDay(askedTime, LocalDateTime.now())
                        if (askedTimeOfDay == null) {
                            AlarmOutput.Message(ctx.getString(R.string.skill_alarm_failed))
                        } else {
                            setAlarm(ctx, askedTimeOfDay, label)
                        }
                    }
                } else {
                    setAlarm(ctx, time, label)
                }
            }
        }
    }

    companion object {
        private val TAG = AlarmSkill::class.simpleName

        /** The Clock app by BlackyHawky (github.com/BlackyHawky/Clock). */
        const val CLOCK_PACKAGE = "com.best.deskclock"

        /**
         * Returns the time of day to set the alarm at, or null if only a day was said (e.g.
         * "tomorrow"), in which case the parsed time of day is just the current one.
         */
        fun timeOfDay(parsed: LocalDateTime, now: LocalDateTime): LocalTime? {
            val sameTimeOfDayAsNow = parsed.nano != 0 && Duration.between(
                now.toLocalTime(), parsed.toLocalTime()
            ).abs() < Duration.ofMinutes(1)
            if (sameTimeOfDayAsNow && parsed.toLocalDate().isAfter(now.toLocalDate())) {
                return null
            }
            return parsed.toLocalTime().withSecond(0).withNano(0)
        }

        sealed interface Result {
            data object Set : Result
            data object NotInstalled : Result
            data object Failed : Result
        }

        /** Sets the alarm in the Clock app, without opening it. */
        fun startSetAlarm(context: Context, time: LocalTime, label: String?): Result {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM)
                .setPackage(CLOCK_PACKAGE)
                .putExtra(AlarmClock.EXTRA_HOUR, time.hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, time.minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (label != null) {
                intent.putExtra(AlarmClock.EXTRA_MESSAGE, label)
            }

            if (intent.resolveActivity(context.packageManager) == null) {
                return Result.NotInstalled
            }
            return try {
                context.startActivity(intent)
                Result.Set
            } catch (e: Exception) {
                Log.e(TAG, "Could not set alarm", e)
                Result.Failed
            }
        }

        fun setAlarm(ctx: SkillContext, time: LocalTime, label: String?): SkillOutput {
            return when (startSetAlarm(ctx.android, time, label)) {
                Result.Set -> AlarmOutput.Set(time, label)
                Result.NotInstalled ->
                    AlarmOutput.Message(ctx.getString(R.string.skill_alarm_not_installed))
                Result.Failed ->
                    AlarmOutput.Message(ctx.getString(R.string.skill_alarm_failed))
            }
        }
    }
}
