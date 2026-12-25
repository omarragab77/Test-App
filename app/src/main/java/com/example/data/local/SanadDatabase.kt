package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        DeviceEntity::class,
        CourseEntity::class,
        UnitEntity::class,
        LessonEntity::class,
        BookEntity::class,
        LessonProgressEntity::class,
        LessonFeedbackEntity::class,
        LessonCommentEntity::class,
        LessonReportEntity::class,
        SubscriptionEntity::class,
        PaymentEntity::class,
        ActivationCodeEntity::class,
        ExamEntity::class,
        ExamQuestionEntity::class,
        ExamAttemptEntity::class,
        NotificationEntity::class,
    ],
    version = 2,
    exportSchema = false
)
abstract class SanadDatabase : RoomDatabase() {
    abstract fun sanadDao(): SanadDao

    companion object {
        @Volatile
        private var INSTANCE: SanadDatabase? = null

        fun getInstance(context: Context): SanadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SanadDatabase::class.java,
                    "sanad_platform.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
