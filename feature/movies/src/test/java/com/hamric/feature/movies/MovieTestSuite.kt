package com.hamric.feature.movies

import com.hamric.feature.movies.data.paging.MoviesDeduplicatingPagingSourceTest
import com.hamric.feature.movies.data.paging.MoviesPagingSourceTest
import com.hamric.feature.movies.domain.usecase.GetMoviesUseCaseTest
import com.hamric.feature.movies.presentation.viewmodel.MoviesViewModelTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

@RunWith(Suite::class)
@Suite.SuiteClasses(
    MoviesDeduplicatingPagingSourceTest::class,
    GetMoviesUseCaseTest::class,
    MoviesViewModelTest::class,
    MoviesPagingSourceTest::class
)
class MoviesTestSuite