package com.henrisusanto.creativeislandhub.data.remote

import retrofit2.http.GET
import retrofit2.http.Url

/** Fetches the raw JSON catalog. Parsing happens in the repository. */
interface ContentApi {

    @GET
    suspend fun getContent(@Url url: String): String
}
