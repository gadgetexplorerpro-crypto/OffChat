package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.domain.model.CallDirection
import com.example.domain.model.CallStatus
import com.example.domain.model.CallType
import com.example.domain.model.GroupRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.MessageType
import com.example.domain.model.PacketType
import com.example.domain.model.TransportType

class OffChatTypeConverters {
    @TypeConverter fun fromMessageType(v: MessageType): String = v.name
    @TypeConverter fun toMessageType(v: String): MessageType = enumValueOf(v)

    @TypeConverter fun fromMessageStatus(v: MessageStatus?): String? = v?.name
    @TypeConverter fun toMessageStatus(v: String?): MessageStatus? = v?.let { enumValueOf<MessageStatus>(it) }

    @TypeConverter fun fromTransportType(v: TransportType): String = v.name
    @TypeConverter fun toTransportType(v: String): TransportType = enumValueOf(v)

    @TypeConverter fun fromGroupRole(v: GroupRole): String = v.name
    @TypeConverter fun toGroupRole(v: String): GroupRole = enumValueOf(v)

    @TypeConverter fun fromPacketType(v: PacketType): String = v.name
    @TypeConverter fun toPacketType(v: String): PacketType = enumValueOf(v)

    @TypeConverter fun fromCallType(v: CallType): String = v.name
    @TypeConverter fun toCallType(v: String): CallType = enumValueOf(v)

    @TypeConverter fun fromCallDirection(v: CallDirection): String = v.name
    @TypeConverter fun toCallDirection(v: String): CallDirection = enumValueOf(v)

    @TypeConverter fun fromCallStatus(v: CallStatus): String = v.name
    @TypeConverter fun toCallStatus(v: String): CallStatus = enumValueOf(v)
}

@Database(
    entities = [
        UserProfileEntity::class,
        ContactEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        GroupEntity::class,
        GroupMemberEntity::class,
        RelayPacketEntity::class,
        CallLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(OffChatTypeConverters::class)
abstract class OffChatDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun contactDao(): ContactDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun groupDao(): GroupDao
    abstract fun relayPacketDao(): RelayPacketDao
    abstract fun callLogDao(): CallLogDao

    companion object {
        @Volatile
        private var INSTANCE: OffChatDatabase? = null

        fun getInstance(context: Context): OffChatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OffChatDatabase::class.java,
                    "offchat_local_mesh.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
