package com.henrisusanto.creativeislandhub.data.repository

import com.henrisusanto.creativeislandhub.data.ContentFixtures
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.data.remote.ContentApi
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory

class ContentRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ContentRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        repository = ContentRepository(
            api = api(server.url("/").toString()),
            contentUrl = server.url("/data.json").toString(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun api(baseUrl: String): ContentApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(ScalarsConverterFactory.create())
            .build()
            .create(ContentApi::class.java)
    }

    @Test
    fun `loads and parses the catalog`() = runBlocking {
        server.enqueue(jsonResponse(ContentFixtures.responseJson()))

        val result = repository.loadContent()

        val success = result as ContentResult.Success
        assertEquals(1, success.content.galleries.size)
        assertEquals(2, success.content.galleries.first().videos.size)
        assertEquals("2026-12-09", success.content.updatedAt)
        assertEquals("/data.json", server.takeRequest().path)
    }

    @Test
    fun `reports network error on http 500`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))

        val error = (repository.loadContent() as ContentResult.Failure).error

        assertTrue(error is ContentError.Network)
    }

    @Test
    fun `reports network error when the host is unreachable`() = runBlocking {
        server.shutdown()

        val error = (repository.loadContent() as ContentResult.Failure).error

        assertTrue(error is ContentError.Network)
    }

    @Test
    fun `reports parse error on broken json`() = runBlocking {
        server.enqueue(jsonResponse("{ \"galleries\": [ { \"id\": "))

        val error = (repository.loadContent() as ContentResult.Failure).error

        assertTrue(error is ContentError.Parse)
    }

    @Test
    fun `reports parse error when the root shape is wrong`() = runBlocking {
        server.enqueue(jsonResponse("[1, 2, 3]"))

        val error = (repository.loadContent() as ContentResult.Failure).error

        assertTrue(error is ContentError.Parse)
    }

    @Test
    fun `reports empty when there are no usable galleries`() = runBlocking {
        server.enqueue(jsonResponse(ContentFixtures.responseJson(ContentFixtures.response(emptyList()))))

        val error = (repository.loadContent() as ContentResult.Failure).error

        assertEquals(ContentError.Empty, error)
    }

    @Test
    fun `reports unsupported schema version`() = runBlocking {
        val newer = ContentFixtures.responseJson(
            ContentFixtures.response().copy(version = 2),
        )
        server.enqueue(jsonResponse(newer))

        val error = (repository.loadContent() as ContentResult.Failure).error

        assertEquals(ContentError.UnsupportedVersion(2), error)
    }

    @Test
    fun `drops invalid videos and empty galleries`() = runBlocking {
        val brokenVideo = Video(id = "x", title = "Broken", youtubeUrl = "https://example.com/x")
        val validVideo = ContentFixtures.video()
        val body = ContentFixtures.responseJson(
            ContentFixtures.response(
                listOf(
                    Gallery(id = "full", title = "Full", videos = listOf(brokenVideo, validVideo)),
                    Gallery(id = "empty", title = "Empty", videos = listOf(brokenVideo)),
                    Gallery(id = " ", title = "No id", videos = listOf(validVideo)),
                ),
            ),
        )
        server.enqueue(jsonResponse(body))

        val success = repository.loadContent() as ContentResult.Success

        assertEquals(1, success.content.galleries.size)
        assertEquals("full", success.content.galleries.first().id)
        assertEquals(1, success.content.galleries.first().videos.size)
    }

    @Test
    fun `uses the url id when the json id differs`() = runBlocking {
        val video = Video(
            id = "wrong-id-value",
            title = "Title",
            youtubeUrl = "https://youtu.be/25O9SeZcbJg",
        )
        server.enqueue(
            jsonResponse(
                ContentFixtures.responseJson(
                    ContentFixtures.response(listOf(Gallery(id = "g", title = "G", videos = listOf(video)))),
                ),
            ),
        )

        val success = repository.loadContent() as ContentResult.Success

        assertEquals("25O9SeZcbJg", success.content.galleries.first().videos.first().id)
    }

    @Test
    fun `writes a successful payload to the cache`() = runBlocking {
        val cache = FakeContentCache()
        val repository = ContentRepository(
            api = api(server.url("/").toString()),
            contentUrl = server.url("/data.json").toString(),
            cache = cache,
        )
        val body = ContentFixtures.responseJson()
        server.enqueue(jsonResponse(body))

        val success = repository.loadContent() as ContentResult.Success

        assertFalse(success.isFromCache)
        assertEquals(body, cache.payload)
    }

    @Test
    fun `marks a successful load as cached when the device is offline`() = runBlocking {
        val repository = ContentRepository(
            api = api(server.url("/").toString()),
            contentUrl = server.url("/data.json").toString(),
            networkAvailable = { false },
        )
        server.enqueue(jsonResponse(ContentFixtures.responseJson()))

        val success = repository.loadContent() as ContentResult.Success

        assertTrue(success.isFromCache)
    }

    @Test
    fun `falls back to the cached payload when the network fails`() = runBlocking {
        val cache = FakeContentCache(ContentFixtures.responseJson())
        val baseUrl = server.url("/").toString()
        val contentUrl = server.url("/data.json").toString()
        server.shutdown()

        val repository = ContentRepository(
            api = api(baseUrl),
            contentUrl = contentUrl,
            cache = cache,
        )

        val success = repository.loadContent() as ContentResult.Success

        assertTrue(success.isFromCache)
        assertEquals(1, success.content.galleries.size)
    }

    @Test
    fun `does not use an invalid cached payload`() = runBlocking {
        val cache = FakeContentCache("{ not json")
        val baseUrl = server.url("/").toString()
        val contentUrl = server.url("/data.json").toString()
        server.shutdown()

        val repository = ContentRepository(
            api = api(baseUrl),
            contentUrl = contentUrl,
            cache = cache,
        )

        val error = (repository.loadContent() as ContentResult.Failure).error

        assertTrue(error is ContentError.Network)
    }

    @Test
    fun `reads the generated fixture json`() {
        val content = Json { ignoreUnknownKeys = true }
            .decodeFromString(
                com.henrisusanto.creativeislandhub.data.model.GalleryResponse.serializer(),
                ContentFixtures.responseJson(),
            )
        assertEquals("rezeki-kerja-kehidupan", content.galleries.first().id)
    }

    private fun jsonResponse(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private class FakeContentCache(var payload: String? = null) : ContentCache {
        override fun read(): String? = payload

        override fun write(payload: String) {
            this.payload = payload
        }
    }
}
