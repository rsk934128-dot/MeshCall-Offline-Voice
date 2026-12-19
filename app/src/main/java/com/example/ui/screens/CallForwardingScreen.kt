package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallMissedOutgoing
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneForwarded
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SimCallState
import com.example.ui.theme.CallCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SimAmber

private data class ForwardingRuleSpec(
    val id: String,
    val titleRes: Int,
    val descRes: Int,
    val activatePrefix: String,
    val deactivateCode: String,
    val statusCode: String
)

@Composable
fun CallForwardingScreen(
    simState: SimCallState,
    onBack: () -> Unit,
    onSelectSim: (Int) -> Unit,
    onDialMmiCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var targetNumber by remember { mutableStateOf("") }

    val rules = remember {
        listOf(
            ForwardingRuleSpec(
                id = "always",
                titleRes = R.string.fwd_always_title,
                descRes = R.string.fwd_always_desc,
                activatePrefix = "*21*",
                deactivateCode = "#21#",
                statusCode = "*#21#"
            ),
            ForwardingRuleSpec(
                id = "busy",
                titleRes = R.string.fwd_busy_title,
                descRes = R.string.fwd_busy_desc,
                activatePrefix = "*67*",
                deactivateCode = "#67#",
                statusCode = "*#67#"
            ),
            ForwardingRuleSpec(
                id = "unanswered",
                titleRes = R.string.fwd_unanswered_title,
                descRes = R.string.fwd_unanswered_desc,
                activatePrefix = "*61*",
                deactivateCode = "#61#",
                statusCode = "*#61#"
            ),
            ForwardingRuleSpec(
                id = "unreachable",
                titleRes = R.string.fwd_unreachable_title,
                descRes = R.string.fwd_unreachable_desc,
                activatePrefix = "*62*",
                deactivateCode = "#62#",
                statusCode = "*#62#"
            )
        )
    }

    val cleanedTarget = targetNumber.trim().replace(" ", "")

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("fwd_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.btn_close)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.fwd_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.fwd_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // SIM selector + Target Number Input Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, SimAmber.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (simState.sims.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                simState.sims.forEachIndexed { idx, slot ->
                                    FilterChip(
                                        selected = idx == simState.selectedSimIndex,
                                        onClick = { onSelectSim(idx) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.SimCard,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "${stringResource(R.string.sim_slot_prefix)} ${idx + 1} • ${slot.carrierName}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = targetNumber,
                            onValueChange = { targetNumber = it },
                            label = { Text(stringResource(R.string.fwd_target_number_label)) },
                            placeholder = { Text("01XXXXXXXXX") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fwd_target_number_input")
                        )
                    }
                }
            }

            // Carrier Standard MMI Rules
            rules.forEach { rule ->
                item(key = rule.id) {
                    val activateCode = "${rule.activatePrefix}${cleanedTarget}#"
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(SimAmber.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhoneForwarded,
                                        contentDescription = null,
                                        tint = SimAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(rule.titleRes),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(rule.descRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (cleanedTarget.isNotEmpty()) activateCode else "${rule.activatePrefix}…#",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = SimAmber
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onDialMmiCode(activateCode) },
                                    enabled = cleanedTarget.length >= 3,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SignalMint,
                                        contentColor = Color(0xFF002117)
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .height(48.dp)
                                        .testTag("fwd_enable_${rule.id}")
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.fwd_enable_btn), maxLines = 1)
                                }

                                FilledTonalButton(
                                    onClick = { onDialMmiCode(rule.statusCode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("fwd_status_${rule.id}")
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.fwd_status_btn), maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { onDialMmiCode(rule.deactivateCode) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("fwd_disable_${rule.id}")
                                ) {
                                    Text(stringResource(R.string.fwd_disable_btn), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Cancel All Forwarding Button (##002#)
            item {
                Button(
                    onClick = { onDialMmiCode("##002#") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CallCrimson,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("fwd_cancel_all_button")
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${stringResource(R.string.fwd_cancel_all_btn)} (##002#)")
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = SimAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.fwd_carrier_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
