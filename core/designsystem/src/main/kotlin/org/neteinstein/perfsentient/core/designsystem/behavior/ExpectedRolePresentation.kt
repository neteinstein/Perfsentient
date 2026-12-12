package org.neteinstein.perfsentient.core.designsystem.behavior

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.neteinstein.perfsentient.core.designsystem.R
import org.neteinstein.perfsentient.core.model.ExpectedRole

/** "Normal for an SMS app": why a behaviour of a well-known app is suggested to ignore. */
@get:StringRes
val ExpectedRole.reason: Int
    get() = when (this) {
        ExpectedRole.SMS_APP -> R.string.expected_role_sms_app
        ExpectedRole.WATCH_COMPANION -> R.string.expected_role_watch_companion
        ExpectedRole.PHONE_LINK -> R.string.expected_role_phone_link
        ExpectedRole.PASSWORD_MANAGER -> R.string.expected_role_password_manager
        ExpectedRole.AUTOMATION -> R.string.expected_role_automation
    }

/** The suggestion under a finding: why it looks normal, and a reminder to check it is the real app. */
@Composable
fun ExpectedRoleHint(role: ExpectedRole, modifier: Modifier = Modifier) {
    Row(modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Rounded.Lightbulb,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp).padding(top = 2.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(stringResource(role.reason), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text(
                stringResource(R.string.expected_role_check),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
