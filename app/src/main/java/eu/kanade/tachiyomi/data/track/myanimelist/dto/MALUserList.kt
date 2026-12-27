package eu.kanade.tachiyomi.data.track.myanimelist.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MALUserList(
    val data: List<MALUserListNode>,
    val paging: MALSearchPaging,
)

@Serializable
data class MALUserListNode(
    val node: MALUserListEntry,
    @SerialName("list_status")
    val listStatus: MALListItemStatus,
)

@Serializable
data class MALUserListEntry(
    val id: Long,
)
