package com.neonnoir.discovery

import com.neonnoir.Data.discovery.CatalogJsonParser
import com.neonnoir.domain.discovery.DiscoveryCatalog
import java.io.File

object TestCatalog {

    // Finds the repository root whether tests run from the module or the root directory
    val repoRoot: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }
    }

    // Loads the same bundled snapshot the app ships in assets/discovery/catalog.json
    val catalog: DiscoveryCatalog by lazy {
        File(repoRoot, "app/src/main/assets/discovery/catalog.json")
            .bufferedReader(Charsets.UTF_8).use { CatalogJsonParser.parse(it) }
    }
}
