/*
 * MIT License Copyright (c) 2021. Tarek Bohdima
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies
 * of the Software, and to permit persons to whom the Software is furnished to do
 * so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 *
 * This project was submitted by Tarek Bohdima as part of the Android Kotlin
 * Developer Nanodegree At Udacity. As part of Udacity Honor code, your
 * submissions must be your own work, hence submitting this project as yours will
 * cause you to break the Udacity Honor Code and the suspension of your account.
 * I, the author of the project, allow you to check the code as a reference, but
 * if you submit it, it's your own responsibility if you get expelled.
 */
package com.tarek.asteroidradar.repository

import com.tarek.asteroidradar.BuildConfig
import com.tarek.asteroidradar.database.AsteroidDao
import com.tarek.asteroidradar.database.PictureOfDayDao
import com.tarek.asteroidradar.database.asDomainModel
import com.tarek.asteroidradar.domain.Asteroid
import com.tarek.asteroidradar.domain.PictureOfDay
import com.tarek.asteroidradar.log.LogEvent
import com.tarek.asteroidradar.log.Logger
import com.tarek.asteroidradar.network.ApodService
import com.tarek.asteroidradar.network.AsteroidService
import com.tarek.asteroidradar.network.asDatabaseModel
import com.tarek.asteroidradar.network.parseAsteroidsJsonResult
import com.tarek.asteroidradar.network.toImageOfTheDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

class AsteroidRepository(
    private val asteroidDao: AsteroidDao,
    private val pictureOfDayDao: PictureOfDayDao,
    private val asteroidService: AsteroidService,
    private val apodService: ApodService,
    private val logger: Logger,
) {
    sealed class AsteroidsFilter {
        data object TODAY : AsteroidsFilter()

        data object WEEK : AsteroidsFilter()

        data object STORED : AsteroidsFilter()
    }

    companion object {
        const val API_KEY = BuildConfig.NASA_API_KEY
    }

    private val startDate = LocalDate.now().toString()

    private val endDate = LocalDate.now().plusDays(7).toString()

    fun getAsteroidSelection(filter: AsteroidsFilter): Flow<List<Asteroid>> =
        when (filter) {
            AsteroidsFilter.STORED -> {
                asteroidDao.getAsteroids().map {
                    it.asDomainModel()
                }
            }

            AsteroidsFilter.WEEK -> {
                asteroidDao.getWeeklyAsteroids(startDate, endDate).map {
                    it.asDomainModel()
                }
            }

            AsteroidsFilter.TODAY -> {
                asteroidDao.getTodayAsteroids(startDate).map {
                    it.asDomainModel()
                }
            }
        }

    // Issue #116: Room is the single source of truth for the APOD too.
    // The UI subscribes to this Flow, so the cached row paints immediately on
    // cold start while refreshPictureOfDay() runs in parallel — Coil's disk
    // cache hits the same URL and the asteroid list no longer beats the
    // image to first paint.
    fun getPictureOfDay(): Flow<PictureOfDay?> = pictureOfDayDao.getPictureOfDay().map { it?.asDomainModel() }

    suspend fun refreshPictureOfDay() {
        withContext(Dispatchers.IO) {
            try {
                // Issue #346: APOD now comes from the science.nasa.gov endpoint,
                // which returns an array (newest first) — take the first item.
                // A successful but empty response leaves the cache untouched.
                apodService.getImageOfDay().firstOrNull()?.let { item ->
                    pictureOfDayDao.insertPictureOfDay(item.toImageOfTheDay().asDatabaseModel())
                }
            } catch (e: Exception) {
                logger.log(LogEvent.Network.RefreshPictureOfDayFailed(e))
            }
        }
    }

    suspend fun refreshAsteroids() {
        withContext(Dispatchers.IO) {
            try {
                val asteroidsJson = asteroidService.getAsteroids(API_KEY)
                asteroidDao.insertAll(
                    *parseAsteroidsJsonResult(JSONObject(asteroidsJson))
                        .asDatabaseModel(),
                )
            } catch (e: Exception) {
                logger.log(LogEvent.Network.RefreshAsteroidsFailed(e))
            }
        }
    }

    suspend fun deletePastAsteroids() {
        asteroidDao.deletePreviousAsteroid(startDate)
    }
}
