package io.github.khaledx5.kalteh.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.dayReport
import io.github.khaledx5.kalteh.domain.weekReport
import java.time.LocalDate

@Composable
fun ReportScreen(diary: Diary, date: LocalDate, today: LocalDate, onDate: (LocalDate) -> Unit) {
    val texts = LocalTexts.current
    val context = LocalContext.current
    var kind by rememberSaveable { mutableStateOf(0) }
    val text = when (kind) {
        0 -> dayReport(diary, date)
        1 -> weekReport(diary, date, today)
        else -> weekReport(diary, date.minusDays(7), today)
    }
    Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
        DateBar(date, today, onDate)
        Choices(listOf(texts.thisDay, texts.week, texts.weekBefore), kind) { kind = it }
        Section(null, Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { Text(text.replace("*", "")) }
        }
        Button(
            {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.startActivity(Intent.createChooser(send, texts.shareReport))
            },
            Modifier.fillMaxWidth(),
        ) { Text(texts.shareReport) }
    }
}
