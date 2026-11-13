package com.neonnoir.discovery

import com.neonnoir.Data.discovery.CatalogSource
import com.neonnoir.Data.discovery.DiscoveryRepositoryImpl
import com.neonnoir.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DiscoveryRepositoryTest {

    // Reports a catalog read failure as an error, then recovers on the next call
    @Test
    fun failureIsReportedAndRetried() = runBlocking {
        var calls = 0
        val flaky = CatalogSource {
            calls++
            if (calls == 1) throw IOException("asset missing") else TestCatalog.catalog
        }
        val repo = DiscoveryRepositoryImpl(flaky, Dispatchers.Unconfined)
        val first = repo.discover("snowy mystery")
        assertTrue(first is Resource.Error)
        assertEquals("asset missing", (first as Resource.Error).message)
        val second = repo.discover("snowy mystery")
        assertTrue(second is Resource.Success)
    }

    // Loads the snapshot once and serves later searches from memory
    @Test
    fun catalogIsLoadedOnce() = runBlocking {
        var loads = 0
        val source = CatalogSource { loads++; TestCatalog.catalog }
        val repo = DiscoveryRepositoryImpl(source, Dispatchers.Unconfined)
        repeat(5) { repo.discover("rainy noir") }
        assertEquals(1, loads)
    }

    // Reports a malformed snapshot as an error instead of crashing
    @Test
    fun malformedCatalogIsAnError() = runBlocking {
        val broken = CatalogSource {
            com.neonnoir.Data.discovery.CatalogJsonParser.parse("{\"movies\": []}".reader())
        }
        val result = DiscoveryRepositoryImpl(broken, Dispatchers.Unconfined).discover("noir")
        assertTrue(result is Resource.Error)
    }
}
