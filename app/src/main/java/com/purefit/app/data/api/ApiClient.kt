package com.purefit.app.data.api

import android.content.Context
import com.purefit.app.data.local.TokenDataStore
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {

    private val BASE_URL = AppConfig.baseUrl

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    // Base retrofit without authenticator — used only for auth endpoints (login, refresh)
    private val baseRetrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(
            OkHttpClient.Builder()
                .addInterceptor(loggingInterceptor)
                .build()
        )
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val authApi: AuthApi = baseRetrofit.create(AuthApi::class.java)

    // Authenticated retrofit — initialized once with context
    private var _profileApi: ProfileApi? = null
    private var _exerciseApi: ExerciseApi? = null
    private var _muscleApi: MuscleApi? = null
    private var _trainingSetApi: TrainingSetApi? = null
    private var _planApi: PlanApi? = null
    private var _sessionApi: SessionApi? = null
    private var _achievementApi: AchievementApi? = null
    private var _socialApi: SocialApi? = null
    private var _mediaApi: MediaApi? = null
    private var _aiChatApi: AiChatApi? = null
    private var _subscriptionApi: SubscriptionApi? = null
    private var _exerciseRecordApi: ExerciseRecordApi? = null
    private var _workoutLoadApi: WorkoutLoadApi? = null
    private var _recoveryApi: RecoveryApi? = null

    val profileApi: ProfileApi get() = _profileApi!!
    val exerciseApi: ExerciseApi get() = _exerciseApi!!
    val muscleApi: MuscleApi get() = _muscleApi!!
    val trainingSetApi: TrainingSetApi get() = _trainingSetApi!!
    val planApi: PlanApi get() = _planApi!!
    val sessionApi: SessionApi get() = _sessionApi!!
    val achievementApi: AchievementApi get() = _achievementApi!!
    val socialApi: SocialApi get() = _socialApi!!
    val mediaApi: MediaApi get() = _mediaApi!!
    val aiChatApi: AiChatApi get() = _aiChatApi!!
    val subscriptionApi: SubscriptionApi get() = _subscriptionApi!!
    val exerciseRecordApi: ExerciseRecordApi get() = _exerciseRecordApi!!
    val workoutLoadApi: WorkoutLoadApi get() = _workoutLoadApi!!
    val recoveryApi: RecoveryApi get() = _recoveryApi!!

    fun init(context: Context) {
        if (_profileApi != null) return

        val tokenDataStore = TokenDataStore(context)
        val authenticatedClient = OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .authenticator(TokenAuthenticator(tokenDataStore))
            .build()

        val authenticatedRetrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(authenticatedClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        _profileApi      = authenticatedRetrofit.create(ProfileApi::class.java)
        _exerciseApi     = authenticatedRetrofit.create(ExerciseApi::class.java)
        _muscleApi       = authenticatedRetrofit.create(MuscleApi::class.java)
        _trainingSetApi  = authenticatedRetrofit.create(TrainingSetApi::class.java)
        _planApi         = authenticatedRetrofit.create(PlanApi::class.java)
        _sessionApi      = authenticatedRetrofit.create(SessionApi::class.java)
        _achievementApi  = authenticatedRetrofit.create(AchievementApi::class.java)
        _socialApi       = authenticatedRetrofit.create(SocialApi::class.java)
        _mediaApi        = authenticatedRetrofit.create(MediaApi::class.java)
        _aiChatApi       = authenticatedRetrofit.create(AiChatApi::class.java)
        _subscriptionApi      = authenticatedRetrofit.create(SubscriptionApi::class.java)
        _exerciseRecordApi   = authenticatedRetrofit.create(ExerciseRecordApi::class.java)
        _workoutLoadApi      = authenticatedRetrofit.create(WorkoutLoadApi::class.java)
        _recoveryApi         = authenticatedRetrofit.create(RecoveryApi::class.java)
    }
}
