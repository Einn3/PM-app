package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.CipherType

fun cipherTypeIcon(type: CipherType): ImageVector = when (type) {
    CipherType.LOGIN -> Icons.Rounded.Key
    CipherType.SECURE_NOTE -> Icons.Rounded.Description
    CipherType.CARD -> Icons.Rounded.CreditCard
    CipherType.IDENTITY -> Icons.Rounded.Badge
    CipherType.SSH_KEY -> Icons.Rounded.Terminal
    CipherType.WIFI -> Icons.Rounded.Wifi
    CipherType.API_KEY -> Icons.Rounded.Code
    CipherType.DATABASE -> Icons.Rounded.Storage
    CipherType.SOFTWARE_LICENSE -> Icons.Rounded.WorkspacePremium
    CipherType.CRYPTO_WALLET -> Icons.Rounded.AccountBalanceWallet
    CipherType.DOCUMENT -> Icons.AutoMirrored.Rounded.Article
}
