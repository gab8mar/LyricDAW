package com.lyricdaw.core.database.entity

import androidx.room.TypeConverter
import com.lyricdaw.core.database.model.LyricTag

class Converters {
    @TypeConverter
    fun fromLyricTag(tag: LyricTag?): String? = tag?.name

    @TypeConverter
    fun toLyricTag(value: String?): LyricTag? = LyricTag.fromString(value)
}
