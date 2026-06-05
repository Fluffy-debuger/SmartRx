package com.example.aihealthcareassistant
import okhttp3.MultipartBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit


data class Medicine(val name: String, val dosage: String, val duration_days: Int?, val instructions: String?)
data class PrescriptionData(val diagnosis: String?, val medicines: List<Medicine>?, val advice: List<String>?, val follow_up_date: String?)
data class UploadResponse(val status: String, val data: PrescriptionData?)

data class HistoryItem(val _id: String, val timestamp: String, val prescription_data: PrescriptionData)
data class HistoryResponse(val status: String, val data: List<HistoryItem>)

data class TranslationRequest(val prescription_text: String, val target_language: String)
data class TranslationResponse(val status: String, val translation: String)

data class ScheduleRequest(val dosage_string: String, val duration_days: Int)
data class ScheduleResponse(val status: String, val total_alarms: Int, val timestamps: List<String>)


interface ApiService {
    @Multipart
    @POST("api/upload")
    suspend fun uploadPrescription(
        @Part file: MultipartBody.Part,
        @Part user_id: MultipartBody.Part
    ): UploadResponse

    @GET("api/history/{user_id}")
    suspend fun getHistory(@Path("user_id") userId: String): HistoryResponse

    @POST("api/translate")
    suspend fun translatePrescription(@Body request: TranslationRequest): TranslationResponse

    @POST("api/schedule")
    suspend fun calculateSchedule(@Body request: ScheduleRequest): ScheduleResponse
}


object RetrofitClient {
    private const val BASE_URL = "http://10.0.2.2:8000"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
    val instance: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}