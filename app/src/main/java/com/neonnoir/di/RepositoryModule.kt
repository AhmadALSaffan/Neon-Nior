package com.neonnoir.di

import com.neonnoir.Data.discovery.AssetCatalogSource
import com.neonnoir.Data.discovery.CatalogSource
import com.neonnoir.Data.discovery.DiscoveryRepository
import com.neonnoir.Data.discovery.DiscoveryRepositoryImpl
import com.neonnoir.Data.onboarding.PrefsOnboardingRepository
import com.neonnoir.Data.onboarding.OnboardingRepository
import com.neonnoir.Data.repository.MovieRepository
import com.neonnoir.Data.repository.MovieRepositoryImpl
import com.neonnoir.Data.repository.ReviewRepository
import com.neonnoir.Data.repository.ReviewRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    // Binds MovieRepositoryImpl as the concrete implementation of MovieRepository
    @Binds
    @Singleton
    abstract fun bindMovieRepository(impl: MovieRepositoryImpl): MovieRepository

    // Binds ReviewRepositoryImpl as the concrete implementation of ReviewRepository
    @Binds
    @Singleton
    abstract fun bindReviewRepository(impl: ReviewRepositoryImpl): ReviewRepository

    // Binds the on-device mood-discovery index
    @Binds
    @Singleton
    abstract fun bindDiscoveryRepository(impl: DiscoveryRepositoryImpl): DiscoveryRepository

    // Binds the bundled asset snapshot as the discovery catalog source
    @Binds
    abstract fun bindCatalogSource(impl: AssetCatalogSource): CatalogSource

    // Binds the flag that records whether the onboarding was completed
    @Binds
    @Singleton
    abstract fun bindOnboardingRepository(impl: PrefsOnboardingRepository): OnboardingRepository
}