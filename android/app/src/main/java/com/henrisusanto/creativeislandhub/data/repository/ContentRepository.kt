package com.henrisusanto.creativeislandhub.data.repository

import com.henrisusanto.creativeislandhub.analytics.AnalyticsLogger
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.GalleryResponse
import com.henrisusanto.creativeislandhub.data.model.SUPPORTED_SCHEMA_VERSION
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.model.YouTubeUrlParser
import com.henrisusanto.creativeislandhub.data.remote.ContentApi
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

/**
 * Loads and validates the remote catalog.
 */
interface ContentRepository {
    suspend fun loadContent(): ContentResult
}

fun ContentRepository(
    api: ContentApi,
    contentUrl: String,
    json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    },
    cache: ContentCache? = null,
    networkAvailable: () -> Boolean = { true },
): ContentRepository = RemoteContentRepository(api, contentUrl, json, cache, networkAvailable)

/**
 * Default [ContentRepository] implementation backed by [ContentApi].
 *
 * Invalid galleries and videos are dropped instead of failing the whole load.
 * A load fails only when nothing usable remains.
 *
 * Successful payloads are written to [ContentCache]; when the network fails,
 * the last cached payload is returned with [ContentResult.Success.isFromCache].
 */
class RemoteContentRepository(
    private val api: ContentApi,
    private val contentUrl: String,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    },
    private val cache: ContentCache? = null,
    private val networkAvailable: () -> Boolean = { true },
) : ContentRepository {

    override suspend fun loadContent(): ContentResult = withContext(Dispatchers.IO) {
        val payload = try {
            api.getContent(contentUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            return@withContext cachedOrFailure(e)
        } catch (e: HttpException) {
            return@withContext cachedOrFailure(e)
        } catch (e: RuntimeException) {
            return@withContext cachedOrFailure(e)
        }

        val result = parse(payload)
        if (result is ContentResult.Success) {
            cache?.write(payload)
            // OkHttp may serve a still-fresh HTTP cache entry while the device is offline.
            if (!networkAvailable()) return@withContext result.copy(isFromCache = true)
        }
        result
    }

    private fun cachedOrFailure(cause: Throwable): ContentResult {
        // Sanitized non-fatal: the class name only, never the URL (TD-18).
        AnalyticsLogger.recordNonFatal("content_network", cause.javaClass.simpleName)
        val cachedPayload = cache?.read() ?: return ContentResult.Failure(ContentError.Network(cause))
        val cached = parse(cachedPayload)
        return if (cached is ContentResult.Success) {
            cached.copy(isFromCache = true)
        } else {
            ContentResult.Failure(ContentError.Network(cause))
        }
    }

    private fun parse(payload: String): ContentResult {
        val response = try {
            json.decodeFromString(GalleryResponse.serializer(), payload)
        } catch (e: SerializationException) {
            AnalyticsLogger.recordNonFatal("content_parse", e.message)
            return ContentResult.Failure(ContentError.Parse(e))
        } catch (e: IllegalArgumentException) {
            AnalyticsLogger.recordNonFatal("content_parse", e.message)
            return ContentResult.Failure(ContentError.Parse(e))
        }

        if (response.version > SUPPORTED_SCHEMA_VERSION) {
            return ContentResult.Failure(ContentError.UnsupportedVersion(response.version))
        }

        val galleries = response.galleries
            .mapNotNull { it.sanitized() }
            .distinctBy { it.id }

        if (galleries.isEmpty()) {
            return ContentResult.Failure(ContentError.Empty)
        }

        return ContentResult.Success(response.copy(galleries = galleries))
    }

    private fun Gallery.sanitized(): Gallery? {
        val cleanId = id.trim()
        val cleanTitle = title.trim()
        if (cleanId.isEmpty() || cleanTitle.isEmpty()) return null

        val cleanVideos = videos.mapNotNull { it.sanitized() }.distinctBy { it.id }
        if (cleanVideos.isEmpty()) return null

        return copy(
            id = cleanId,
            title = cleanTitle,
            thumbnail = thumbnail?.trim()?.takeIf { it.isNotEmpty() },
            videos = cleanVideos,
        )
    }

    private fun Video.sanitized(): Video? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null

        val videoId = YouTubeUrlParser.parseId(youtubeUrl)
            ?: id.trim().takeIf { YouTubeUrlParser.isValidId(it) }
            ?: return null

        return copy(
            id = videoId,
            title = cleanTitle,
            durationSeconds = durationSeconds?.takeIf { it > 0 },
        )
    }
}
