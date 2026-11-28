package org.stypox.dicio.skills.alarm

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysBestScore
import org.dicio.skill.skill.AlwaysWorstScore
import org.dicio.skill.skill.InteractionPlan
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.Body
import org.stypox.dicio.io.graphical.Headline
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.util.getString
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

sealed interface AlarmOutput : SkillOutput {

    class AskTime(
        private val onGotTime: suspend (LocalDateTime) -> SkillOutput,
    ) : AlarmOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_alarm_ask_time)

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan {
            val timeSkill = object : Skill<LocalDateTime?>(AlarmInfo, Specificity.HIGH) {
                override fun score(
                    ctx: SkillContext,
                    input: String
                ): Pair<Score, LocalDateTime?> {
                    val time = ctx.parserFormatter
                        ?.extractDateTime(input)
                        ?.now(LocalDateTime.now())
                        ?.parseFirst()
                    return Pair(if (time == null) AlwaysWorstScore else AlwaysBestScore, time)
                }

                override suspend fun generateOutput(
                    ctx: SkillContext,
                    inputData: LocalDateTime?
                ): SkillOutput {
                    return if (inputData == null) {
                        Message(ctx.getString(R.string.skill_alarm_failed))
                    } else {
                        onGotTime(inputData)
                    }
                }
            }
            return InteractionPlan.StartSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(timeSkill),
            )
        }
    }

    class Set(
        private val time: LocalTime,
        private val label: String?,
    ) : AlarmOutput {
        override fun getSpeechOutput(ctx: SkillContext): String {
            val spokenTime = ctx.parserFormatter
                ?.niceTime(time)
                ?.use24Hour(DateFormat.is24HourFormat(ctx.android))
                ?.showAmPm(true)
                ?.get()
                ?: shownTime()
            return if (label == null) {
                ctx.getString(R.string.skill_alarm_set, spokenTime)
            } else {
                ctx.getString(R.string.skill_alarm_set_named, spokenTime, label)
            }
        }

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) {
            Column {
                Headline(text = ctx.getString(R.string.skill_alarm_set, shownTime()))
                if (label != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Body(text = label)
                }
            }
        }

        private fun shownTime(): String =
            time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    }

    class Message(
        private val speech: String,
    ) : AlarmOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = speech
    }
}
