package dev.hossain.highlight.engine.internal

import android.content.Context
import android.net.Uri
import android.net.http.SslError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import dev.hossain.highlight.engine.HighlightEngine
import dev.hossain.highlight.engine.HighlightException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayInputStream

/**
 * Robolectric tests for bounded WebView bridge initialization and page-load failure propagation
 * in [WebViewManager] and [HighlightEngine].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class WebViewManagerPageLoadErrorTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val bridgeUrl = "https://appassets.androidplatform.net/assets/compose-highlight/bridge.html"

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createRequest(isMainFrame: Boolean): WebResourceRequest =
        object : WebResourceRequest {
            override fun getUrl(): Uri = Uri.parse(bridgeUrl)

            override fun isForMainFrame(): Boolean = isMainFrame

            override fun isRedirect(): Boolean = false

            override fun hasGesture(): Boolean = false

            override fun getMethod(): String = "GET"

            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

    @Test
    fun `main-frame error fails all waiters and allows clean retry`() =
        runTest {
            val manager = WebViewManager(context)
            manager.initialize()
            ShadowLooper.idleMainLooper()

            val webView = manager.webViewForTest() ?: error("WebView was not created")
            val generation = manager.currentGenerationForTest()

            val waiter1 =
                async(start = CoroutineStart.UNDISPATCHED) {
                    runCatching { manager.getReadyWebView() }
                }
            val waiter2 =
                async(start = CoroutineStart.UNDISPATCHED) {
                    runCatching { manager.getReadyWebView() }
                }

            manager.handleReceivedError(
                view = webView,
                targetGeneration = generation,
                isForMainFrame = true,
                errorCode = -6,
                description = "ERR_CONNECTION_REFUSED",
            )

            assertThat(waiter1.await().exceptionOrNull()).isInstanceOf(HighlightException.WebViewInitFailed::class.java)
            assertThat(waiter2.await().exceptionOrNull()).isInstanceOf(HighlightException.WebViewInitFailed::class.java)
            assertThat(manager.isInitialized.value).isFalse()
            assertThat(manager.webViewForTest()).isNull()

            // Retry should create a fresh WebView and succeed once onPageFinished fires.
            manager.initialize()
            ShadowLooper.idleMainLooper()
            val retryWebView = manager.webViewForTest() ?: error("Retry WebView was not created")
            val retryClient = Shadows.shadowOf(retryWebView).webViewClient ?: error("Retry WebViewClient is null")
            assertThat(retryWebView).isNotSameInstanceAs(webView)

            retryClient.onPageFinished(retryWebView, bridgeUrl)
            assertThat(manager.getReadyWebView()).isSameInstanceAs(retryWebView)
            assertThat(manager.isInitialized.value).isTrue()

            manager.destroy()
        }

    @Test
    fun `subresource error is ignored`() =
        runTest {
            val manager = WebViewManager(context)
            manager.initialize()
            ShadowLooper.idleMainLooper()

            val webView = manager.webViewForTest() ?: error("WebView was not created")
            val client = Shadows.shadowOf(webView).webViewClient ?: error("WebViewClient is null")
            val generation = manager.currentGenerationForTest()

            manager.handleReceivedError(
                view = webView,
                targetGeneration = generation,
                isForMainFrame = false,
                errorCode = -2,
                description = "subresource failed",
            )
            assertThat(manager.webViewForTest()).isSameInstanceAs(webView)

            client.onPageFinished(webView, bridgeUrl)
            assertThat(manager.getReadyWebView()).isSameInstanceAs(webView)
            assertThat(manager.isInitialized.value).isTrue()

            manager.destroy()
        }

    @Test
    fun `main-frame onReceivedHttpError fails waiter with WebViewInitFailed while subresource is ignored`() =
        runTest {
            val manager = WebViewManager(context)
            manager.initialize()
            ShadowLooper.idleMainLooper()

            val webView = manager.webViewForTest() ?: error("WebView was not created")
            val client = Shadows.shadowOf(webView).webViewClient ?: error("WebViewClient is null")

            val notFound = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            // Subresource 404 should be ignored via real WebViewClient callback.
            client.onReceivedHttpError(webView, createRequest(isMainFrame = false), notFound)
            assertThat(manager.webViewForTest()).isSameInstanceAs(webView)

            val waiter =
                async(start = CoroutineStart.UNDISPATCHED) {
                    runCatching { manager.getReadyWebView() }
                }

            client.onReceivedHttpError(webView, createRequest(isMainFrame = true), notFound)
            assertThat(waiter.await().exceptionOrNull()).isInstanceOf(HighlightException.WebViewInitFailed::class.java)
            assertThat(manager.isInitialized.value).isFalse()
            assertThat(manager.webViewForTest()).isNull()

            manager.destroy()
        }

    @Test
    fun `ssl error cancels handler and fails waiter with WebViewInitFailed`() =
        runTest {
            val manager = WebViewManager(context)
            manager.initialize()
            ShadowLooper.idleMainLooper()

            val webView = manager.webViewForTest() ?: error("WebView was not created")
            val generation = manager.currentGenerationForTest()
            var cancelled = false

            val waiter =
                async(start = CoroutineStart.UNDISPATCHED) {
                    runCatching { manager.getReadyWebView() }
                }

            manager.handleReceivedSslError(
                view = webView,
                targetGeneration = generation,
                primaryError = SslError.SSL_UNTRUSTED,
                cancelHandler = { cancelled = true },
            )
            assertThat(cancelled).isTrue()
            assertThat(waiter.await().exceptionOrNull()).isInstanceOf(HighlightException.WebViewInitFailed::class.java)
            assertThat(manager.isInitialized.value).isFalse()
            assertThat(manager.webViewForTest()).isNull()

            manager.destroy()
        }

    @Test
    fun `highlightToHtml times out when onPageFinished never fires and resets hung WebView`() =
        runTest {
            val engine = HighlightEngine(context)
            // Never invoke onPageFinished: readiness wait must time out instead of hanging forever.
            val result = engine.highlightToHtml("val x = 1", "kotlin")

            assertThat(result.isFailure).isTrue()
            assertThat(result.exceptionOrNull()).isInstanceOf(HighlightException.Timeout::class.java)
            assertThat(engine.isInitialized.value).isFalse()
            assertThat(engine.webViewForTest()).isNull()

            engine.destroy()
        }
}
