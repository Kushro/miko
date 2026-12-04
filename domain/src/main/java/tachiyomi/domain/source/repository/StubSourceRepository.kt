package tachiyomi.domain.source.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.source.model.StubSource

interface StubSourceRepository {
    fun subscribeAll(): Flow<List<StubSource>>

    suspend fun getStubSource(id: Long): StubSource?

    suspend fun upsertStubSource(id: Long, lang: String, name: String)

    // MIKO -->
    /** Upserts every source in a single transaction. */
    suspend fun upsertStubSources(sources: List<StubSource>)
    // MIKO <--
}
