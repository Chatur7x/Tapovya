package com.tapovya.app.core.data.db

import androidx.room.TypeConverter
import com.tapovya.app.core.model.CoachAction
import com.tapovya.app.core.model.Citation
import com.tapovya.app.core.model.GroundedStatement
import com.tapovya.app.core.model.GroundingSource
import com.tapovya.app.core.model.IngredientFinding
import com.tapovya.app.core.model.ProductAlternative
import com.tapovya.app.core.model.ProductAnalysisResult
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** JSON converters for list/object columns. */
class Converters {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @TypeConverter
    fun stringsToJson(value: List<String>): String = json.encodeToString(ListSerializer(String.serializer()), value)

    @TypeConverter
    fun jsonToStrings(value: String): List<String> =
        runCatching { json.decodeFromString(ListSerializer(String.serializer()), value) }.getOrDefault(emptyList())

    @TypeConverter
    fun analysisToJson(value: ProductAnalysisResult?): String? =
        value?.let { json.encodeToString(ProductAnalysisResult.serializer(), it) }

    @TypeConverter
    fun jsonToAnalysis(value: String?): ProductAnalysisResult? =
        value?.let { runCatching { json.decodeFromString(ProductAnalysisResult.serializer(), it) }.getOrNull() }

    @TypeConverter
    fun groundingToJson(value: List<GroundedStatement>): String =
        json.encodeToString(ListSerializer(GroundedStatement.serializer()), value)

    @TypeConverter
    fun jsonToGrounding(value: String): List<GroundedStatement> =
        runCatching { json.decodeFromString(ListSerializer(GroundedStatement.serializer()), value) }.getOrDefault(emptyList())

    @TypeConverter
    fun actionsToJson(value: List<CoachAction>): String =
        json.encodeToString(ListSerializer(CoachAction.serializer()), value)

    @TypeConverter
    fun jsonToActions(value: String): List<CoachAction> =
        runCatching { json.decodeFromString(ListSerializer(CoachAction.serializer()), value) }.getOrDefault(emptyList())
}

// Serializers for ProductAnalysisResult's nested types (needed by kotlinx.serialization
// because the domain models are plain data classes with default values).
// kotlinx handles them automatically; these aliases keep the converter code readable.
private val analysisSerializer = ProductAnalysisResult.serializer()
