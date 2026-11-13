package com.neonnoir.domain.usecase

import com.neonnoir.Data.discovery.DiscoveryRepository
import com.neonnoir.domain.discovery.DiscoveryResult
import com.neonnoir.util.Resource
import javax.inject.Inject

class DiscoverMoviesUseCase @Inject constructor(
    private val repository: DiscoveryRepository
) {

    // Ranks the curated catalog against a natural-language request
    suspend operator fun invoke(query: String): Resource<DiscoveryResult> = repository.discover(query.trim())
}
