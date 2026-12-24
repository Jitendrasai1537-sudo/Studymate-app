package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PlanTier
import com.example.data.model.UiState
import com.example.ui.StudyMateViewModel
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily

private data class PlanCardData(
    val tier: PlanTier,
    val badge: String?,
    val features: List<String>,
)

private val plans = listOf(
    PlanCardData(
        tier = PlanTier.FREE,
        badge = null,
        features = listOf(
            "Pomodoro Timer & Stopwatch",
            "Basic reminders & streak tracking",
            "Standard AI Tutor questions",
            "Core weekly analytics",
        ),
    ),
    PlanCardData(
        tier = PlanTier.PRO,
        badge = "MOST POPULAR",
        features = listOf(
            "Higher AI Study Assistant limits",
            "PDF & Text Document AI summaries",
            "AI-generated weekly study timetables",
            "Detailed analytics & flashcard decks",
        ),
    ),
    PlanCardData(
        tier = PlanTier.PLUS,
        badge = "BEST VALUE",
        features = listOf(
            "Highest Gemini AI tutor throughput",
            "Priority document Q&A & MCQ generation",
            "Bilingual Telugu + English exam coach",
            "All future premium productivity tools",
        ),
    ),
)

@Composable
fun SubscriptionScreen(studyVm: StudyMateViewModel) {
    val profileState by studyVm.profileState.collectAsStateWithLifecycle()
    val activePlan = PlanTier.fromWire((profileState as? UiState.Success)?.data?.selectedPlan)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 780.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SectionHeader(
                    title = "Choose Your StudyMate Plan",
                    subtitle = "Flexible student pricing built for consistent results",
                )
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Preview mode: live payment checkout is not yet configured. Selecting a plan saves your preferred tier without charging you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            plans.forEach { card ->
                item {
                    val isCurrent = activePlan == card.tier
                    SaaSCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isCurrent) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                                else Modifier,
                            ),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(card.tier.title, style = MaterialTheme.typography.titleLarge)
                                if (isCurrent) {
                                    StatusBadge("Current Tier", EmeraldContainer, EmeraldSuccess)
                                } else if (card.badge != null) {
                                    StatusBadge(
                                        card.badge,
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                card.tier.priceLabel,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(12.dp))
                            card.features.forEach { f ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 3.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(f, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            if (isCurrent) {
                                OutlinedButton(
                                    onClick = {},
                                    enabled = false,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text("Active Selection") }
                            } else {
                                Button(
                                    onClick = { studyVm.selectPlanPreview(card.tier) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text("Select ${card.tier.title}") }
                            }
                        }
                    }
                }
            }
        }
    }
}
