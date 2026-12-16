package org.droidflow.protocol

import kotlinx.serialization.Serializable

// Reserved payload models only. These capabilities are not implemented or advertised.

@Serializable
data class NotificationAction(
    val id: String,
    val title: String,
    val inlineReply: Boolean,
)

@Serializable
data class NotificationPayload(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val body: String,
    val group: String? = null,
    val postedAt: Long,
    val actions: List<NotificationAction>,
)

@Serializable
data class NotificationControl(
    val key: String,
    val actionId: String? = null,
    val reply: String? = null,
)

@Serializable
data class SMSMessage(
    val id: String,
    val threadId: String,
    val address: String,
    val body: String,
    val status: String,
    val date: Long,
    val incoming: Boolean,
    val read: Boolean,
    val subscriptionId: Int? = null,
)

@Serializable
data class SMSPage(
    val messages: List<SMSMessage>,
    val cursor: String? = null,
)

@Serializable
data class SMSSend(
    val address: String,
    val body: String,
    val subscriptionId: Int? = null,
)

@Serializable
data class PageRequest(
    val cursor: String? = null,
    val limit: Int,
)

@Serializable
data class Contact(
    val id: String,
    val name: String,
    val avatarTransferId: String? = null,
    val numbers: List<String>,
)

@Serializable
data class ContactPage(
    val contacts: List<Contact>,
    val cursor: String? = null,
    val revision: String,
)

@Serializable
data class CallState(
    val id: String,
    val state: String,
    val number: String? = null,
    val name: String? = null,
    val audioRoute: String,
    val startedAt: Long? = null,
    val controls: List<String>,
)

@Serializable
data class CallControl(
    val callId: String? = null,
    val action: String,
    val number: String? = null,
)

@Serializable
data class ClipboardPayload(
    val text: String,
    val originId: String,
    val sensitive: Boolean,
)

@Serializable
data class FileOffer(
    val transferId: String,
    val filename: String,
    val sha256: String,
    val mimeType: String,
    val size: Long,
)

@Serializable
data class FileProgress(
    val transferId: String,
    val offset: Long,
)

@Serializable
data class BatteryStatus(
    val percent: Int,
    val charging: Boolean,
)

@Serializable
data class NetworkStatus(
    val type: String,
    val metered: Boolean,
)
