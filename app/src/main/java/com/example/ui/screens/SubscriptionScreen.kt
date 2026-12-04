package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.ProductDetails
import com.example.R
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionStatusState
import com.example.ui.components.formatTimestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    subscriptionState: SubscriptionStatusState,
    productDetails: Map<String, ProductDetails>,
    billingMessage: String?,
    onSelectSubscribe: (Activity, SubscriptionPlan) -> Unit,
    onRestorePurchases: () -> Unit,
    onManageSubscriptions: (String?) -> Unit,
    onDismissBillingMessage: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var selectedPlan by remember { mutableStateOf(SubscriptionPlan.YEARLY) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sub_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("OffChat Plus") },
                actions = {
                    TextButton(onClick = onRestorePurchases, modifier = Modifier.testTag("sub_restore_button")) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_mesh_banner_1796376251569),
                        contentDescription = "OffChat Plus banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    )
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("OffChat Plus", style = MaterialTheme.typography.headlineSmall)
                        }
                        Text(
                            "Unlock extended 7-day relay retention, 512 MB transit cache, multi-hop priority forwarding, and custom group admin policies.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Google Play Billing status card (never faked)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (subscriptionState) {
                        is SubscriptionStatusState.Checking -> {
                            Text("Verifying Google Play subscription status...", style = MaterialTheme.typography.titleSmall)
                        }
                        is SubscriptionStatusState.FreePreview -> {
                            Text("Current Plan: Free Offline Preview", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Core local Bluetooth, Wi-Fi Direct, and QR pairing are active. Subscribe via Google Play for OffChat Plus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is SubscriptionStatusState.Pending -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text("Transaction Pending (${subscriptionState.productId})", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "Entitlement activates automatically once Google Play confirms payment.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        is SubscriptionStatusState.Active -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Active: ${subscriptionState.productId}", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "Auto-renew: ${if (subscriptionState.isAutoRenewing) "Enabled" else "Cancelled"} • Purchased ${formatTimestamp(subscriptionState.purchaseTimeMillis)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(onClick = { onManageSubscriptions(subscriptionState.productId) }) {
                                Text("Manage in Google Play")
                            }
                        }
                        is SubscriptionStatusState.GracePeriodOrHold -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text("Grace Period / Hold", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(subscriptionState.reason, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { onManageSubscriptions(subscriptionState.productId) }) {
                                Text("Fix Payment in Google Play")
                            }
                        }
                        is SubscriptionStatusState.BillingUnavailable -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text("Google Play Billing Status", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(subscriptionState.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (!billingMessage.isNullOrBlank()) {
                        Text(
                            billingMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onDismissBillingMessage() }
                        )
                    }
                }
            }

            listOf(
                "Extended 7-day encrypted store-and-forward TTL",
                "Up to 512 MB relay packet storage quota",
                "Up to 10 intermediate mesh relay hops",
                "Advanced group admin permissions & priority dispatch"
            ).forEach { feature ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(feature, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Plan Selector Cards
            SubscriptionPlan.entries.forEach { plan ->
                val details = productDetails[plan.productId]
                val formattedPrice = details?.subscriptionOfferDetails?.firstOrNull()
                    ?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
                    ?: plan.fallbackPrice
                val isSelected = selectedPlan == plan

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { selectedPlan = plan }
                        .testTag("sub_plan_${plan.productId}")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (plan == SubscriptionPlan.YEARLY) "Yearly" else "Monthly",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (plan == SubscriptionPlan.YEARLY) {
                                    Badge { Text("SAVE 37%") }
                                }
                            }
                            Text(
                                "Product ID: ${plan.productId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formattedPrice,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("per ${plan.periodLabel}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (activity != null) {
                        onSelectSubscribe(activity, selectedPlan)
                    }
                },
                enabled = subscriptionState !is SubscriptionStatusState.Active,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sub_subscribe_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    if (subscriptionState is SubscriptionStatusState.Active) "Subscription Active"
                    else "Subscribe via Google Play"
                )
            }

            OutlinedButton(
                onClick = { onManageSubscriptions(null) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Manage Subscriptions on Google Play")
            }
        }
    }
}
