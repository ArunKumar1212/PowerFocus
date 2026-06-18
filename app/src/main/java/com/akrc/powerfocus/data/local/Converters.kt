package com.akrc.powerfocus.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromList(list: List<String>): String {
        return list.joinToString(",")
    }

    @TypeConverter
    fun toList(data: String): List<String> {
        return if (data.isEmpty()) emptyList() else data.split(",")
    }

    @TypeConverter
    fun fromFocusType(type: com.akrc.powerfocus.data.local.entity.FocusType): String {
        return type.name
    }

    @TypeConverter
    fun toFocusType(value: String): com.akrc.powerfocus.data.local.entity.FocusType {
        return try {
            com.akrc.powerfocus.data.local.entity.FocusType.valueOf(value)
        } catch (e: Exception) {
            com.akrc.powerfocus.data.local.entity.FocusType.SHIELD
        }
    }
}

