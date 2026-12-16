package com.dideat.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.dideat.app.MainActivity
import com.dideat.app.app
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** Today's three meals; tapping opens the app to log. */
class TodayWidget : GlanceAppWidget() {
  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val day = LocalDate.now().toEpochDay()
    val today = context.app.repository.logs.first().filter { it.date == day }.associate { it.type to it.status }
    provideContent { GlanceTheme { Content(today) } }
  }

  @Composable
  private fun Content(today: Map<MealType, MealStatus>) {
    Column(
      GlanceModifier
        .fillMaxSize()
        .background(GlanceTheme.colors.widgetBackground)
        .cornerRadius(24.dp)
        .padding(14.dp)
        .clickable(actionStartActivity<MainActivity>()),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        "Did I eat? · ${today.size}/3",
        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
      )
      Spacer(GlanceModifier.height(8.dp))
      MealType.entries.forEach { type ->
        val status = today[type]
        Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(GlanceModifier.size(10.dp).cornerRadius(5.dp).background(ColorProvider(dot(status)))) {}
          Spacer(GlanceModifier.width(8.dp))
          Text(type.label, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp), modifier = GlanceModifier.defaultWeight())
          Text(
            status?.label ?: "—",
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp),
          )
        }
      }
    }
  }

  private fun dot(status: MealStatus?) = when (status) {
    MealStatus.HOME -> Color(0xFF3E9B4F)
    MealStatus.OUTSIDE -> Color(0xFFF0624D)
    MealStatus.SKIPPED -> Color(0xFF5E6B7A)
    null -> Color(0xFFBDB4AC)
  }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget = TodayWidget()
}
