package com.gymapp.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryGymPendingFeedbackStore : PendingFeedbackStore {
    private val items = mutableListOf<PendingFeedbackItem>()

    override fun getAll(): List<PendingFeedbackItem> = items.toList()

    override fun enqueue(item: PendingFeedbackItem) {
        items.removeAll { it.id == item.id }
        items.add(item)
    }

    override fun remove(id: String) {
        items.removeAll { it.id == id }
    }

    override fun updateError(id: String, error: String?) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            items[index] = items[index].copy(lastError = error)
        }
    }
}

private class FakeGymFeedbackTransport(
    private val handler: (FeedbackPayload) -> FeedbackTransportResult,
) : FeedbackTransport {
    val sentPayloads = mutableListOf<FeedbackPayload>()

    override suspend fun send(payload: FeedbackPayload): FeedbackTransportResult {
        sentPayloads.add(payload)
        return handler(payload)
    }
}

class FeedbackRepositoryTest {

    private val defaultDeviceInfo = FeedbackDeviceInfo(
        appVersion = "0.3.8",
        versionCode = 308,
        deviceModel = "Pixel 8",
        androidVersion = "15",
        locale = "es_AR",
    )

    private fun createRepo(
        endpoint: String = "https://gym-app-feedback.franbichir.workers.dev/feedback",
        transport: FeedbackTransport,
        store: PendingFeedbackStore = InMemoryGymPendingFeedbackStore(),
        ids: Iterator<String> = listOf("id-1", "id-2", "id-3").iterator(),
        attachmentFileReader: (String) -> String? = { null },
        attachmentFileDeleter: (String) -> Unit = {},
    ): FeedbackRepository = FeedbackRepository(
        endpoint = endpoint,
        transport = transport,
        store = store,
        deviceInfoProvider = { defaultDeviceInfo },
        idProvider = { ids.next() },
        clock = { 1_700_000_000_000L },
        attachmentFileReader = attachmentFileReader,
        attachmentFileDeleter = attachmentFileDeleter,
    )

    @Test
    fun `successful submit returns Sent with usageStats and leaves queue empty`() = runTest {
        val store = InMemoryGymPendingFeedbackStore()
        val transport = FakeGymFeedbackTransport {
            FeedbackTransportResult.Success(issueNumber = 42, issueUrl = "https://github.com/issues/42")
        }
        val repo = createRepo(transport = transport, store = store)

        val outcome = repo.submit(
            kind = "bug",
            title = "Timer congelado",
            message = "El timer se frena al bloquear la pantalla.",
            contact = "@fran",
            usageStats = "[level=full] workouts=12",
            includeDeviceInfo = true,
        )

        assertEquals(FeedbackOutcome.Sent(42, "https://github.com/issues/42"), outcome)
        assertTrue(store.getAll().isEmpty())
        val payload = transport.sentPayloads.single()
        assertEquals("Pixel 8", payload.deviceModel)
        assertEquals("[level=full] workouts=12", payload.usageStats)
    }

    @Test
    fun `retryable offline failure queues item locally`() = runTest {
        val store = InMemoryGymPendingFeedbackStore()
        val transport = FakeGymFeedbackTransport {
            FeedbackTransportResult.RetryableFailure("Sin conexión a Internet")
        }
        val repo = createRepo(transport = transport, store = store)

        val outcome = repo.submit(
            kind = "idea",
            title = "Modo compacto",
            message = "Agregar vista compacta en rutina.",
            contact = "",
            usageStats = "",
            includeDeviceInfo = true,
        )

        assertEquals(FeedbackOutcome.QueuedOffline("id-1", "Sin conexión a Internet"), outcome)
        val pending = store.getAll()
        assertEquals(1, pending.size)
        assertEquals("id-1", pending[0].id)
        assertEquals("Sin conexión a Internet", pending[0].lastError)
    }

    @Test
    fun `retryPending sends FIFO and stops early on RetryableFailure`() = runTest {
        val store = InMemoryGymPendingFeedbackStore()
        var calls = 0
        val transport = FakeGymFeedbackTransport { payload ->
            calls += 1
            if (payload.clientId == "id-1") {
                FeedbackTransportResult.Success(issueNumber = 10, issueUrl = "https://github.com/issues/10")
            } else {
                FeedbackTransportResult.RetryableFailure("Tiempo de espera agotado")
            }
        }
        val repo = createRepo(transport = transport, store = store)

        store.enqueue(
            PendingFeedbackItem(
                id = "id-1",
                kind = "bug",
                title = "Uno",
                message = "Mensaje uno suficiente.",
                contact = "",
                includeDeviceInfo = true,
                appVersion = "0.3.8",
                versionCode = 308,
                deviceModel = "Pixel 8",
                androidVersion = "15",
                locale = "es_AR",
                usageStats = "",
                createdAtEpochMillis = 1L,
            )
        )
        store.enqueue(
            PendingFeedbackItem(
                id = "id-2",
                kind = "idea",
                title = "Dos",
                message = "Mensaje dos suficiente.",
                contact = "",
                includeDeviceInfo = true,
                appVersion = "0.3.8",
                versionCode = 308,
                deviceModel = "Pixel 8",
                androidVersion = "15",
                locale = "es_AR",
                usageStats = "",
                createdAtEpochMillis = 2L,
            )
        )

        val summary = repo.retryPending()

        assertEquals(1, summary.sentCount)
        assertEquals(1, summary.remainingCount)
        assertEquals(10, summary.lastIssueNumber)
        assertEquals("Tiempo de espera agotado", summary.lastError)
        assertEquals(2, calls)
        assertEquals(listOf("id-2"), store.getAll().map { it.id })
    }

    @Test
    fun `deletePending removes item and validation rejects short message`() = runTest {
        val store = InMemoryGymPendingFeedbackStore()
        val transport = FakeGymFeedbackTransport {
            FeedbackTransportResult.RetryableFailure("Offline")
        }
        val repo = createRepo(transport = transport, store = store)

        val invalid = repo.submit("bug", "", "hola", "", "", true)
        assertTrue(invalid is FeedbackOutcome.Error)
        assertTrue(transport.sentPayloads.isEmpty())

        repo.submit("other", "", "Consulta válida de prueba.", "", "", false)
        assertEquals(1, store.getAll().size)
        repo.deletePending("id-1")
        assertTrue(store.getAll().isEmpty())
    }

    @Test
    fun `includeDeviceInfo false blanks device metadata in payload`() = runTest {
        val store = InMemoryGymPendingFeedbackStore()
        val transport = FakeGymFeedbackTransport {
            FeedbackTransportResult.Success(issueNumber = 5, issueUrl = null)
        }
        val repo = createRepo(transport = transport, store = store)

        repo.submit(
            kind = "idea",
            title = "Curl en polea",
            message = "Ejercicio personalizado: Curl en polea.",
            contact = "",
            usageStats = "",
            includeDeviceInfo = false,
        )

        val payload = transport.sentPayloads.single()
        assertEquals("", payload.deviceModel)
        assertEquals("", payload.androidVersion)
        assertEquals("", payload.locale)
    }

    @Test
    fun `submit with attachment sends base64 and deletes temp file on Sent`() = runTest {
        val store = InMemoryGymPendingFeedbackStore()
        val deleted = mutableListOf<String>()
        val transport = FakeGymFeedbackTransport {
            FeedbackTransportResult.Success(issueNumber = 74, issueUrl = null)
        }
        val repo = createRepo(
            transport = transport,
            store = store,
            attachmentFileReader = { path -> if (path == "/tmp/draft.jpg") "QUJD" else null },
            attachmentFileDeleter = { deleted.add(it) }
        )

        val outcome = repo.submit(
            kind = "bug",
            title = "Botón tapado",
            message = "El botón queda cortado arriba.",
            contact = "",
            attachmentPath = "/tmp/draft.jpg",
            attachmentCaption = "Acá se corta",
            attachmentGenericScreen = "workout",
            attachmentZoneSummary = "Sesión activa · 1 zona (10%,20%–50%,40%)",
        )

        assertEquals(FeedbackOutcome.Sent(74, null), outcome)
        assertEquals(listOf("/tmp/draft.jpg"), deleted)
        val att = transport.sentPayloads.single().attachment!!
        assertEquals("image/jpeg", att.mimeType)
        assertEquals("QUJD", att.dataBase64)
        assertEquals("workout", att.genericScreen)
        assertEquals("Acá se corta", att.caption)
        assertEquals("Sesión activa · 1 zona (10%,20%–50%,40%)", att.zoneSummary)
    }

    @Test
    fun `offline queue keeps attachment file until retryPending succeeds and falls back on 413`() = runTest {
        val store = InMemoryGymPendingFeedbackStore()
        val deleted = mutableListOf<String>()
        var phase = "offline"
        val transport = FakeGymFeedbackTransport { payload ->
            when {
                phase == "offline" -> FeedbackTransportResult.RetryableFailure("Sin conexión")
                payload.attachment != null -> FeedbackTransportResult.PermanentFailure("Payload too large", isPayloadTooLarge = true)
                else -> FeedbackTransportResult.Success(issueNumber = 75, issueUrl = null)
            }
        }
        val repo = createRepo(
            transport = transport,
            store = store,
            attachmentFileReader = { path -> if (path == "/tmp/draft2.jpg") "WFla" else null },
            attachmentFileDeleter = { deleted.add(it) }
        )

        val queued = repo.submit(
            kind = "bug",
            title = "",
            message = "Falla en historial con captura.",
            contact = "",
            attachmentPath = "/tmp/draft2.jpg",
            attachmentZoneSummary = "Historial · 1 zona (10%,10%–40%,40%)",
        )
        assertTrue(queued is FeedbackOutcome.QueuedOffline)
        assertTrue(deleted.isEmpty())

        phase = "413"
        val summary = repo.retryPending()
        assertEquals(1, summary.sentCount)
        assertEquals(0, summary.remainingCount)
        assertEquals(listOf("/tmp/draft2.jpg"), deleted)
        val fallbackPayload = transport.sentPayloads.last()
        assertEquals(null, fallbackPayload.attachment)
        assertTrue(fallbackPayload.message.contains("Historial · 1 zona"))
    }
}
