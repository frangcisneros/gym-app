package com.gymapp.data

import androidx.room.TypeConverter

class GymTypeConverters {
    @TypeConverter
    fun fromAppLanguage(value: AppLanguage): String = value.name

    @TypeConverter
    fun toAppLanguage(value: String): AppLanguage =
        AppLanguage.entries.firstOrNull { it.name == value } ?: AppLanguage.ES

    @TypeConverter
    fun fromSetType(value: SetType): String = value.name

    @TypeConverter
    fun toSetType(value: String): SetType =
        SetType.entries.firstOrNull { it.name == value } ?: SetType.WORKING

    @TypeConverter
    fun fromOverrideType(value: OverrideType): String = value.name

    @TypeConverter
    fun toOverrideType(value: String): OverrideType =
        OverrideType.entries.firstOrNull { it.name == value } ?: OverrideType.REST_MANUAL

    @TypeConverter
    fun fromGoalTargetScope(value: GoalTargetScope): String = value.name

    @TypeConverter
    fun toGoalTargetScope(value: String): GoalTargetScope =
        GoalTargetScope.entries.firstOrNull { it.name == value } ?: GoalTargetScope.EXERCISE

    @TypeConverter
    fun fromGoalType(value: GoalType): String = value.name

    @TypeConverter
    fun toGoalType(value: String): GoalType =
        GoalType.entries.firstOrNull { it.name == value } ?: GoalType.REP_BASED
}
