package com.purefit.app.data.api

import com.purefit.app.data.api.models.AddBlockRequest
import com.purefit.app.data.api.models.AddExerciseEntryRequest
import com.purefit.app.data.api.models.UpdateBlockRequest
import com.purefit.app.data.api.models.UpdateEntryRequest
import com.purefit.app.data.api.models.UpdateTrainingSetRequest
import com.purefit.app.data.api.models.BaseResponse
import com.purefit.app.data.api.models.CreateSetRequest
import com.purefit.app.data.api.models.VoteSetRequest
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.api.models.TrainingSetPagedResult
import com.purefit.app.data.api.models.SetPickerDto
import retrofit2.Response
import retrofit2.http.*

interface TrainingSetApi {

    @GET("api/sets/{setId}")
    suspend fun getSetById(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String
    ): Response<BaseResponse<TrainingSetDto>>

    @GET("api/sets/picker")
    suspend fun getPickerSets(
        @Header("Authorization") bearer: String,
        @Query("ids") ids: List<String>? = null
    ): Response<BaseResponse<List<SetPickerDto>>>

    @GET("api/sets")
    suspend fun getSets(
        @Header("Authorization") bearer: String,
        @Query("onlyMine") onlyMine: Boolean? = null,
        @Query("searchQuery") searchQuery: String? = null,
        @Query("trainingType") trainingType: String? = null,
        @Query("bodyPartFocus") bodyPartFocus: String? = null,
        @Query("sortByPopularity") sortByPopularity: Boolean? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): Response<BaseResponse<TrainingSetPagedResult>>

    @POST("api/sets")
    suspend fun createSet(
        @Header("Authorization") bearer: String,
        @Body request: CreateSetRequest
    ): Response<BaseResponse<Boolean>>

    @PATCH("api/sets/{setId}")
    suspend fun updateSet(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Body request: UpdateTrainingSetRequest
    ): Response<BaseResponse<Boolean>>

    @DELETE("api/sets/{setId}")
    suspend fun deleteSet(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String
    ): Response<BaseResponse<Boolean>>

    @POST("api/sets/{setId}/fork")
    suspend fun forkSet(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String
    ): Response<BaseResponse<TrainingSetDto>>

    @POST("api/sets/{setId}/like")
    suspend fun voteSet(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Body request: VoteSetRequest
    ): Response<BaseResponse<Boolean>>

    @DELETE("api/sets/{setId}/like")
    suspend fun unvoteSet(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String
    ): Response<BaseResponse<Boolean>>

    @POST("api/sets/{setId}/blocks")
    suspend fun addBlock(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Body request: AddBlockRequest
    ): Response<BaseResponse<Boolean>>

    @PATCH("api/sets/{setId}/blocks/{blockId}")
    suspend fun updateBlock(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Path("blockId") blockId: String,
        @Body request: UpdateBlockRequest
    ): Response<BaseResponse<Boolean>>

    @DELETE("api/sets/{setId}/blocks/{blockId}")
    suspend fun deleteBlock(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Path("blockId") blockId: String
    ): Response<BaseResponse<Boolean>>

    @POST("api/sets/{setId}/blocks/{blockId}/entries")
    suspend fun addEntry(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Path("blockId") blockId: String,
        @Body request: AddExerciseEntryRequest
    ): Response<BaseResponse<Boolean>>

    @PATCH("api/sets/{setId}/blocks/{blockId}/entries/{entryId}")
    suspend fun updateEntry(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Path("blockId") blockId: String,
        @Path("entryId") entryId: String,
        @Body request: UpdateEntryRequest
    ): Response<BaseResponse<Boolean>>

    @DELETE("api/sets/{setId}/blocks/{blockId}/entries/{entryId}")
    suspend fun deleteEntry(
        @Header("Authorization") bearer: String,
        @Path("setId") setId: String,
        @Path("blockId") blockId: String,
        @Path("entryId") entryId: String
    ): Response<BaseResponse<Boolean>>
}
