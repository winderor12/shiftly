package com.example.shiftly.data

import retrofit2.http.GET
import retrofit2.http.Query

interface HebcalService {
    @GET("shabbat")
    suspend fun getShabbatTimes(
        @Query("cfg") cfg: String = "json",
        @Query("latitude") lat: Double,
        @Query("longitude") lon: Double,
        @Query("tzid") tzid: String = "UTC",
        @Query("M") m: String = "on"
    ): ShabbatResponse
}
