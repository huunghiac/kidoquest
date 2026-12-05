package com.example.kidoquest.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.kidoquest.R
import com.example.kidoquest.auth.AuthBackdrop
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoCreamDark
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoQuestTheme

@Composable
fun ProfileScreen(
    displayName: String,
    email: String,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    isConnected: Boolean = false,
    isLoggingOut: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val visibleName = displayName.ifBlank {
        email.substringBefore("@").takeIf { it.isNotBlank() } ?: stringResource(R.string.default_profile_name)
    }
    val visibleEmail = email.ifBlank { stringResource(R.string.default_profile_email) }

    AuthBackdrop(modifier) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back_button), color = KidoBlueDark)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = KidoCream.copy(alpha = 0.97f),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.goal_courage_lion),
                        contentDescription = null,
                        modifier = Modifier.size(92.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.profile),
                            color = KidoBlue,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(R.string.profile_welcome, visibleName),
                            color = KidoInk,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(R.string.profile_adventurer_label),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProfileInfoRow(
                            label = R.string.display_name_label,
                            value = visibleName,
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(1.dp),
                            color = KidoCreamDark,
                        ) {}
                        ProfileInfoRow(
                            label = R.string.email_label,
                            value = visibleEmail,
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = KidoCreamDark.copy(alpha = 0.72f),
                ) {
                    Text(
                        stringResource(
                            if (isConnected) R.string.auth_connected_notice
                            else R.string.profile_demo_notice,
                        ),
                        modifier = Modifier.padding(14.dp),
                        color = KidoBlueDark,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Button(
                    onClick = onLogout,
                    enabled = !isLoggingOut,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KidoCreamDark,
                        contentColor = KidoInk,
                    ),
                ) {
                    Text(
                        stringResource(
                            if (isLoggingOut) R.string.logging_out else R.string.logout,
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(label: Int, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(label),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            value,
            color = KidoInk,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
internal fun ProfileScreenPreview() {
    KidoQuestTheme {
        ProfileScreen(
            displayName = "Bé Na",
            email = "be.na@example.com",
            isConnected = true,
            onBack = {},
            onLogout = {},
        )
    }
}
