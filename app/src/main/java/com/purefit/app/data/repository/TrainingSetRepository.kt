package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.AddBlockRequest
import com.purefit.app.data.api.models.AddExerciseEntryRequest
import com.purefit.app.data.api.models.CreateSetRequest
import com.purefit.app.data.api.models.UpdateBlockRequest
import com.purefit.app.data.api.models.UpdateEntryRequest
import com.purefit.app.data.api.models.UpdateTrainingSetRequest
import com.purefit.app.data.api.models.VoteSetRequest
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.api.models.TrainingSetPagedResult
import com.purefit.app.data.api.models.SetPickerDto
import com.purefit.app.data.local.TokenDataStore

class TrainingSetRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun getSets(
        onlyMine: Boolean? = null,
        searchQuery: String? = null,
        trainingType: String? = null,
        bodyPartFocus: String? = null,
        sortByPopularity: Boolean? = null,
        page: Int = 1,
        pageSize: Int = 20
    ): TrainingSetPagedResult? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.trainingSetApi.getSets(
                bearer = token,
                onlyMine = onlyMine,
                searchQuery = searchQuery.takeIf { it?.isNotBlank() == true },
                trainingType = trainingType,
                bodyPartFocus = bodyPartFocus,
                sortByPopularity = sortByPopularity,
                page = page,
                pageSize = pageSize
            )
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getPickerSets(ids: List<String>? = null): List<SetPickerDto>? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.trainingSetApi.getPickerSets(token, ids)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getSetById(setId: String): TrainingSetDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.trainingSetApi.getSetById(token, setId)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun voteSet(setId: String, isLike: Boolean): Boolean = try {
        val token = bearer() ?: return false
        ApiClient.trainingSetApi.voteSet(token, setId, VoteSetRequest(isLike)).isSuccessful
    } catch (e: Exception) { false }

    suspend fun unvoteSet(setId: String): Boolean = try {
        val token = bearer() ?: return false
        ApiClient.trainingSetApi.unvoteSet(token, setId).isSuccessful
    } catch (e: Exception) { false }

    /** Fork a public workout into the current user's collection. Returns the forked set or null on failure. */
    suspend fun forkSet(setId: String): TrainingSetDto? = try {
        val token = bearer() ?: return null
        val response = ApiClient.trainingSetApi.forkSet(token, setId)
        if (response.isSuccessful) response.body()?.data else null
    } catch (e: Exception) { null }

    suspend fun createSet(request: CreateSetRequest): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.createSet(token, request).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun updateSet(setId: String, request: UpdateTrainingSetRequest): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.updateSet(token, setId, request).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun deleteSet(setId: String): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.deleteSet(token, setId).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun addBlock(setId: String, request: AddBlockRequest): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.addBlock(token, setId, request).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun updateBlock(setId: String, blockId: String, request: UpdateBlockRequest): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.updateBlock(token, setId, blockId, request).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun deleteBlock(setId: String, blockId: String): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.deleteBlock(token, setId, blockId).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun addEntry(setId: String, blockId: String, request: AddExerciseEntryRequest): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.addEntry(token, setId, blockId, request).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun updateEntry(setId: String, blockId: String, entryId: String, request: UpdateEntryRequest): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.updateEntry(token, setId, blockId, entryId, request).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun deleteEntry(setId: String, blockId: String, entryId: String): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.trainingSetApi.deleteEntry(token, setId, blockId, entryId).isSuccessful
        } catch (e: Exception) { false }
    }
}
