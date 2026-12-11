package com.portativ.app.data.remote

import com.portativ.app.data.model.*
import retrofit2.http.GET
import retrofit2.http.Path

interface PortativApi {
    @GET("devices") suspend fun devices(): DevicesResp
    @GET("prices/{id}") suspend fun prices(@Path("id") id: String): PricesResp
    @GET("prices/{id}/history") suspend fun history(@Path("id") id: String): HistoryResp
    @GET("deals") suspend fun deals(): DealsResp
    @GET("news") suspend fun news(): NewsResp
    @GET("rates") suspend fun rates(): RatesResp
    @GET("stores") suspend fun stores(): StoresFile
    @GET("meta") suspend fun meta(): MetaResp
}
