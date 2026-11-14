package com.neonnoir.Data.discovery

import android.content.Context
import com.neonnoir.domain.discovery.DiscoveryCatalog
import com.neonnoir.domain.discovery.DiscoveryEngine
import com.neonnoir.domain.discovery.DiscoveryResult
import com.neonnoir.util.Resource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

fun interface CatalogSource {

    // Loads the curated catalog snapshot
    fun load(): DiscoveryCatalog
}

class AssetCatalogSource @Inject constructor(
    @ApplicationContext private val context: Context
) : CatalogSource {

    // Reads assets/discovery/catalog.json bundled with the app (no network)
    override fun load(): DiscoveryCatalog =
        context.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { CatalogJsonParser.parse(it) }

    companion object {
        const val ASSET_PATH = "discovery/catalog.json"
    }
}

interface DiscoveryRepository {
    suspend fun discover(query: String): Resource<DiscoveryResult>
    suspend fun catalog(): Resource<DiscoveryCatalog>
}

@Singleton
class DiscoveryRepositoryImpl(
    private val source: CatalogSource,
    private val dispatcher: CoroutineDispatcher
) : DiscoveryRepository {

    @Inject constructor(source: CatalogSource) : this(source, Dispatchers.Default)

    private val mutex = Mutex()

    @Volatile
    private var engine: DiscoveryEngine? = null

    // Ranks the in-memory index off the main thread; a failed load is reported and retried next call
    override suspend fun discover(query: String): Resource<DiscoveryResult> = withContext(dispatcher) {
        try {
            Resource.Success(engine().discover(query))
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Could not load the movie catalog")
        }
    }

    // Returns the curated catalog snapshot from the same in-memory cache
    override suspend fun catalog(): Resource<DiscoveryCatalog> = withContext(dispatcher) {
        try {
            Resource.Success(catalogCache())
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Could not load the movie catalog")
        }
    }

    // Builds the index once per process and reuses it, like the movie repository's in-memory cache
    private suspend fun engine(): DiscoveryEngine =
        engine ?: mutex.withLock { engine ?: DiscoveryEngine(catalogUnlocked()).also { engine = it } }

    @Volatile
    private var catalog: DiscoveryCatalog? = null

    // Loads the snapshot once and keeps it for every later call
    private suspend fun catalogCache(): DiscoveryCatalog = catalog ?: mutex.withLock { catalogUnlocked() }

    // Reads the snapshot when the caller already holds the lock
    private fun catalogUnlocked(): DiscoveryCatalog = catalog ?: source.load().also { catalog = it }
}
