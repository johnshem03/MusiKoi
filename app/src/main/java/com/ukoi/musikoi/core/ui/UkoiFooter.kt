package com.ukoi.musikoi.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import java.time.Year

/**
 * Mandatory uKoi branding footer for the Sliding Glass Sidebar and About section.
 * Styles "uKoi" in Hot Rod Red (#D90429) and computes the copyright year dynamically.
 */
@Composable
fun UkoiFooter(
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors
    val currentYear = remember { Year.now().value }

    val engineeredByText = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = colors.textSecondary,
                fontWeight = FontWeight.Normal
            )
        ) {
            append("Engineered by ")
        }
        withStyle(
            SpanStyle(
                color = colors.accent,
                fontWeight = FontWeight.Bold
            )
        ) {
            append("uKoi")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = colors.hairline
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = engineeredByText,
                style = MusiKoiTypography.subtitleCompact.copy(fontSize = 12.sp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "All Rights Reserved $currentYear",
                style = MusiKoiTypography.timestampMono.copy(fontSize = 10.sp),
                color = colors.textInactive
            )
        }
    }
}
